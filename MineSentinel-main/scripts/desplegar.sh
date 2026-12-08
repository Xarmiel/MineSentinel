#!/usr/bin/env bash
# Despliega un JAR nuevo en el servidor y hace ROLLBACK automático si no queda sano.
#   ./scripts/desplegar.sh target/mine-sentinel-prototype-1.0.0.jar   instala esa versión
#   ./scripts/desplegar.sh --rollback                                  vuelve a la versión anterior
# Estructura en el servidor: $APP_DIR/releases/<jar>, $APP_DIR/app.jar -> enlace a la versión activa,
# $APP_DIR/app.jar.anterior -> enlace a la versión previa. El servicio systemd ejecuta app.jar.
set -euo pipefail

APP_DIR="${APP_DIR:-/opt/minesentinel}"
SERVICIO="${SERVICIO:-minesentinel}"
BASE_URL="${BASE_URL:-http://localhost:8080}"
ESPERA_MAX="${ESPERA_MAX:-120}"   # segundos para que /actuator/health diga UP

REINICIAR="${REINICIAR:-systemctl restart $SERVICIO}"
reiniciar() { $REINICIAR; }
sano() {
  local t=0
  while (( t < ESPERA_MAX )); do
    curl -fsS --max-time 5 "$BASE_URL/actuator/health" 2>/dev/null | grep -q '"status":"UP"' && return 0
    sleep 5; t=$((t + 5))
  done
  return 1
}
activar() { ln -sfn "$1" "$APP_DIR/app.jar"; reiniciar; }

if [ "${1:-}" = "--rollback" ]; then
  anterior=$(readlink "$APP_DIR/app.jar.anterior") || { echo "No hay versión anterior"; exit 1; }
  echo "$(date '+%F %T') rollback manual a $anterior"
  activar "$anterior"
  sano && echo "rollback OK" || { echo "rollback sin salud: revisar logs"; exit 2; }
  exit 0
fi

nuevo="${1:?Uso: $0 <jar> | --rollback}"
[ -f "$nuevo" ] || { echo "No existe $nuevo"; exit 1; }
mkdir -p "$APP_DIR/releases"
destino="$APP_DIR/releases/$(basename "$nuevo")"
# Una versión publicada no se sobrescribe: el proceso en marcha la tiene abierta y el rollback depende de ella.
[ -e "$destino" ] && { echo "$(basename "$nuevo") ya está en releases: compilar con un número de versión nuevo"; exit 1; }
cp "$nuevo" "$destino"

actual=$(readlink "$APP_DIR/app.jar" || true)
[ -n "$actual" ] && ln -sfn "$actual" "$APP_DIR/app.jar.anterior"

echo "$(date '+%F %T') desplegando $(basename "$nuevo") (anterior: ${actual:-ninguna})"
activar "$destino"
if sano; then
  echo "$(date '+%F %T') despliegue OK: $(curl -fsS "$BASE_URL/actuator/health")"
  exit 0
fi

echo "$(date '+%F %T') la versión nueva no respondió UP en ${ESPERA_MAX}s: ROLLBACK"
[ -n "$actual" ] || { echo "No hay versión anterior a la cual volver"; exit 2; }
activar "$actual"
sano && echo "$(date '+%F %T') rollback OK a $(basename "$actual")" || echo "rollback sin salud: revisar logs"
exit 2
