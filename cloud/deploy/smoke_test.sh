#!/usr/bin/env bash
# Prueba rápida desde el servidor: sube una sesión de ejemplo y la lee de vuelta.
# Uso: sudo bash deploy/smoke_test.sh
set -euo pipefail
. /etc/movacare.env
BASE=http://127.0.0.1
NOW=$(($(date +%s) * 1000))

echo "1) Salud:"; curl -fsS $BASE/api/health; echo
echo "2) Sin API key debe dar 401:"; curl -s -o /dev/null -w "%{http_code}\n" -X POST $BASE/api/sessions -H 'Content-Type: application/json' -d '{}'
BODY="{\"deviceId\":\"prueba-0000-0001\",\"patientName\":\"Paciente de prueba\",\"startedAt\":$NOW,\"exercise\":\"Oposición secuencial del pulgar\",\"level\":\"FACIL\",\"targetReps\":10,\"reps\":8,\"durationMs\":95000,\"score\":74,\"consistency\":0.81,\"orderAccuracy\":0.9,\"handVisibleRatio\":0.97,\"wrongTouches\":3,\"cycles\":[9000,8700,9400,10100,9900,11000,12000,12500],\"avgFingerMs\":[2100,2300,2600,3100]}"
echo "3) Subir sesión:"; curl -fsS -X POST $BASE/api/sessions -H "X-API-Key: $MOVACARE_API_KEY" -H 'Content-Type: application/json' -d "$BODY"; echo
echo "4) Subirla otra vez (no debe duplicar, stored=false):"; curl -fsS -X POST $BASE/api/sessions -H "X-API-Key: $MOVACARE_API_KEY" -H 'Content-Type: application/json' -d "$BODY"; echo
echo "5) Panel sin contraseña debe dar 401:"; curl -s -o /dev/null -w "%{http_code}\n" $BASE/
echo "6) Pacientes:"; curl -fsS -u "$MOVACARE_DASHBOARD_USER:$MOVACARE_DASHBOARD_PASSWORD" $BASE/api/dashboard/patients; echo
echo "7) Borrando el paciente de prueba:"
sudo -u movacare /opt/movacare/venv/bin/python - "$MOVACARE_DB_PATH" <<'PY'
import sqlite3, sys
c = sqlite3.connect(sys.argv[1])
c.execute("DELETE FROM sessions WHERE device_id = 'prueba-0000-0001'")
c.execute("DELETE FROM patients WHERE device_id = 'prueba-0000-0001'")
c.commit()
print("ok")
PY
echo "Todo bien: el backend funciona."
