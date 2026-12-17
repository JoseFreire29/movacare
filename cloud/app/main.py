"""MovaCare Cloud: backend en Huawei Cloud (ECS / Flexus).

- La app Android envía el resumen de cada sesión a POST /api/sessions
  (solo números: nunca video ni imágenes).
- El fisioterapeuta ve el progreso de cada paciente en el panel web (/).

Configuración por variables de entorno (ver deploy/install.sh):
  MOVACARE_API_KEY             clave que manda la app en la cabecera X-API-Key
  MOVACARE_DASHBOARD_USER      usuario del panel web (por defecto "fisio")
  MOVACARE_DASHBOARD_PASSWORD  contraseña del panel web
  MOVACARE_DB_PATH             archivo SQLite (por defecto ./movacare.db)
"""

from __future__ import annotations

import json
import os
import secrets
import sqlite3
import time
from contextlib import asynccontextmanager, contextmanager
from pathlib import Path
from typing import Iterator

from fastapi import Depends, FastAPI, Header, HTTPException, status
from fastapi.responses import FileResponse
from fastapi.security import HTTPBasic, HTTPBasicCredentials
from pydantic import BaseModel, Field

API_KEY = os.environ.get("MOVACARE_API_KEY", "")
DASHBOARD_USER = os.environ.get("MOVACARE_DASHBOARD_USER", "fisio")
DASHBOARD_PASSWORD = os.environ.get("MOVACARE_DASHBOARD_PASSWORD", "")
DB_PATH = os.environ.get("MOVACARE_DB_PATH", str(Path(__file__).resolve().parent.parent / "movacare.db"))
STATIC_DIR = Path(__file__).resolve().parent / "static"

basic = HTTPBasic(realm="MovaCare - Panel del fisioterapeuta")


# ---------------------------------------------------------------- base de datos

SCHEMA = """
CREATE TABLE IF NOT EXISTS patients (
    device_id   TEXT PRIMARY KEY,
    name        TEXT NOT NULL,
    created_at  INTEGER NOT NULL,
    last_seen   INTEGER NOT NULL
);
CREATE TABLE IF NOT EXISTS sessions (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    device_id       TEXT NOT NULL REFERENCES patients(device_id),
    started_at      INTEGER NOT NULL,
    exercise        TEXT NOT NULL,
    level           TEXT NOT NULL,
    target_reps     INTEGER NOT NULL,
    reps            INTEGER NOT NULL,
    duration_ms     INTEGER NOT NULL,
    score           INTEGER NOT NULL,
    consistency     REAL,
    order_accuracy  REAL,
    hand_visible    REAL,
    wrong_touches   INTEGER,
    cycles_ms       TEXT NOT NULL,
    finger_ms       TEXT,
    received_at     INTEGER NOT NULL,
    UNIQUE (device_id, started_at)
);
CREATE INDEX IF NOT EXISTS idx_sessions_device ON sessions (device_id, started_at);
"""


@contextmanager
def db() -> Iterator[sqlite3.Connection]:
    conn = sqlite3.connect(DB_PATH)
    conn.row_factory = sqlite3.Row
    try:
        yield conn
        conn.commit()
    finally:
        conn.close()


@asynccontextmanager
async def lifespan(_app: FastAPI):
    Path(DB_PATH).parent.mkdir(parents=True, exist_ok=True)
    with db() as conn:
        conn.executescript(SCHEMA)
    yield


app = FastAPI(title="MovaCare Cloud", version="1.0.0", docs_url=None, redoc_url=None, lifespan=lifespan)


# ---------------------------------------------------------------- seguridad

def require_api_key(x_api_key: str = Header(default="")) -> None:
    if not API_KEY or not secrets.compare_digest(x_api_key, API_KEY):
        raise HTTPException(status.HTTP_401_UNAUTHORIZED, "API key inválida")


def require_dashboard(credentials: HTTPBasicCredentials = Depends(basic)) -> None:
    ok_user = secrets.compare_digest(credentials.username, DASHBOARD_USER)
    ok_pass = bool(DASHBOARD_PASSWORD) and secrets.compare_digest(credentials.password, DASHBOARD_PASSWORD)
    if not (ok_user and ok_pass):
        raise HTTPException(
            status.HTTP_401_UNAUTHORIZED,
            "Credenciales incorrectas",
            headers={"WWW-Authenticate": 'Basic realm="MovaCare"'},
        )


# ---------------------------------------------------------------- API de la app

class SessionIn(BaseModel):
    deviceId: str = Field(min_length=8, max_length=64)
    patientName: str = Field(min_length=1, max_length=80)
    startedAt: int = Field(gt=0)
    exercise: str = Field(max_length=120)
    level: str = Field(max_length=20)
    targetReps: int = Field(ge=0, le=10_000)
    reps: int = Field(ge=0, le=10_000)
    durationMs: int = Field(ge=0)
    score: int = Field(ge=0, le=100)
    consistency: float | None = Field(default=None, ge=0, le=1)
    orderAccuracy: float | None = Field(default=None, ge=0, le=1)
    handVisibleRatio: float | None = Field(default=None, ge=0, le=1)
    wrongTouches: int | None = Field(default=None, ge=0)
    cycles: list[int] = Field(default_factory=list, max_length=10_000)
    avgFingerMs: list[int] | None = Field(default=None, max_length=4)


@app.get("/api/health")
def health() -> dict:
    return {"status": "ok", "service": "MovaCare Cloud"}


@app.post("/api/sessions", dependencies=[Depends(require_api_key)])
def upload_session(s: SessionIn) -> dict:
    now = int(time.time() * 1000)
    with db() as conn:
        conn.execute(
            """INSERT INTO patients (device_id, name, created_at, last_seen) VALUES (?, ?, ?, ?)
               ON CONFLICT(device_id) DO UPDATE SET name = excluded.name, last_seen = excluded.last_seen""",
            (s.deviceId, s.patientName.strip(), now, now),
        )
        cur = conn.execute(
            """INSERT OR IGNORE INTO sessions
               (device_id, started_at, exercise, level, target_reps, reps, duration_ms, score,
                consistency, order_accuracy, hand_visible, wrong_touches, cycles_ms, finger_ms, received_at)
               VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
            (
                s.deviceId, s.startedAt, s.exercise, s.level, s.targetReps, s.reps, s.durationMs, s.score,
                s.consistency, s.orderAccuracy, s.handVisibleRatio, s.wrongTouches,
                json.dumps(s.cycles), json.dumps(s.avgFingerMs) if s.avgFingerMs is not None else None, now,
            ),
        )
        stored = cur.rowcount == 1
    # stored = False cuando la sesión ya estaba (la app reintenta sin duplicar).
    return {"stored": stored}


# ---------------------------------------------------------------- panel del fisioterapeuta

@app.get("/", dependencies=[Depends(require_dashboard)])
def dashboard() -> FileResponse:
    return FileResponse(STATIC_DIR / "index.html")


@app.get("/api/dashboard/patients", dependencies=[Depends(require_dashboard)])
def list_patients() -> list[dict]:
    with db() as conn:
        rows = conn.execute(
            """SELECT p.device_id, p.name, p.last_seen,
                      COUNT(s.id)        AS sessions,
                      COALESCE(SUM(s.reps), 0) AS total_reps,
                      ROUND(AVG(s.score), 1)   AS avg_score,
                      MAX(s.started_at)  AS last_session_at,
                      (SELECT score FROM sessions s2 WHERE s2.device_id = p.device_id
                        ORDER BY started_at DESC LIMIT 1) AS last_score
               FROM patients p LEFT JOIN sessions s ON s.device_id = p.device_id
               GROUP BY p.device_id ORDER BY last_session_at DESC"""
        ).fetchall()
    return [dict(r) for r in rows]


@app.get("/api/dashboard/patients/{device_id}/sessions", dependencies=[Depends(require_dashboard)])
def patient_sessions(device_id: str) -> list[dict]:
    with db() as conn:
        rows = conn.execute(
            """SELECT started_at, exercise, level, target_reps, reps, duration_ms, score, consistency,
                      order_accuracy, hand_visible, wrong_touches, cycles_ms, finger_ms, received_at
               FROM sessions WHERE device_id = ? ORDER BY started_at ASC""",
            (device_id,),
        ).fetchall()
    out = []
    for r in rows:
        d = dict(r)
        d["cycles_ms"] = json.loads(d["cycles_ms"] or "[]")
        d["finger_ms"] = json.loads(d["finger_ms"]) if d["finger_ms"] else None
        out.append(d)
    return out
