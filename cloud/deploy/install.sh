#!/usr/bin/env bash
# Instala o actualiza MovaCare Cloud en un servidor Ubuntu de Huawei Cloud (ECS / Flexus).
# Uso (como root, dentro de la carpeta "cloud" copiada al servidor):
#   bash deploy/install.sh
set -euo pipefail

APP_DIR=/opt/movacare
ENV_FILE=/etc/movacare.env
SRC_DIR="$(cd "$(dirname "$0")/.." && pwd)"

if [ "$(id -u)" -ne 0 ]; then echo "Ejecuta este script como root (sudo bash deploy/install.sh)"; exit 1; fi

echo "==> Instalando Python y dependencias del sistema"
apt-get update -y
apt-get install -y python3 python3-venv openssl curl

python3 - <<'PY'
import sys
if sys.version_info < (3, 10):
    sys.exit("Se necesita Python 3.10 o superior (usa una imagen Ubuntu 22.04 o 24.04).")
PY

echo "==> Copiando la aplicación a $APP_DIR"
id -u movacare >/dev/null 2>&1 || useradd --system --home "$APP_DIR" --shell /usr/sbin/nologin movacare
mkdir -p "$APP_DIR/data"
rm -rf "$APP_DIR/app"
cp -r "$SRC_DIR/app" "$SRC_DIR/requirements.txt" "$APP_DIR/"

echo "==> Creando entorno virtual e instalando FastAPI"
[ -d "$APP_DIR/venv" ] || python3 -m venv "$APP_DIR/venv"
"$APP_DIR/venv/bin/pip" install --upgrade pip -q
"$APP_DIR/venv/bin/pip" install -r "$APP_DIR/requirements.txt" -q

if [ ! -f "$ENV_FILE" ]; then
  echo "==> Generando claves (solo la primera vez)"
  cat > "$ENV_FILE" <<ENV
MOVACARE_API_KEY=$(openssl rand -hex 24)
MOVACARE_DASHBOARD_USER=fisio
MOVACARE_DASHBOARD_PASSWORD=$(openssl rand -hex 8)
MOVACARE_DB_PATH=$APP_DIR/data/movacare.db
ENV
  chmod 600 "$ENV_FILE"
fi

chown -R movacare:movacare "$APP_DIR"

echo "==> Activando el servicio"
cp "$SRC_DIR/deploy/movacare.service" /etc/systemd/system/movacare.service
systemctl daemon-reload
systemctl enable movacare >/dev/null
systemctl restart movacare
sleep 2

if curl -fsS http://127.0.0.1/api/health >/dev/null; then
  IP=$(curl -fsS --max-time 3 https://ifconfig.me 2>/dev/null || hostname -I | awk '{print $1}')
  . "$ENV_FILE"
  echo
  echo "=============================================================="
  echo " MovaCare Cloud está funcionando"
  echo "   Panel web:   http://$IP/"
  echo "   Usuario:     $MOVACARE_DASHBOARD_USER"
  echo "   Contraseña:  $MOVACARE_DASHBOARD_PASSWORD"
  echo
  echo " Para la app (android/local.properties):"
  echo "   movacare.cloudUrl=http://$IP"
  echo "   movacare.cloudApiKey=$MOVACARE_API_KEY"
  echo "=============================================================="
else
  echo "El servicio no respondió. Revisa: journalctl -u movacare -n 50"
  exit 1
fi
