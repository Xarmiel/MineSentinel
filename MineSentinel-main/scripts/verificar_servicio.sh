#!/usr/bin/env bash
# Monitoreo de MineSentinel: disponibilidad, tiempo de respuesta y métricas de Actuator,
# cada una clasificada en NORMAL / ADVERTENCIA / CRITICO según los umbrales de abajo.
# Código de salida: 0 todo normal, 1 alguna advertencia, 2 algo crítico (cron/MAILTO o systemd lo notifican).
# Requiere curl y jq. Las métricas (no /health) necesitan MINESENTINEL_API_KEY si la API está protegida.
set -uo pipefail

BASE_URL="${BASE_URL:-http://localhost:8080}"
VERIFICAR_VISION="${VERIFICAR_VISION:-1}"
AUTH=()
[ -n "${MINESENTINEL_API_KEY:-}" ] && AUTH=(-H "X-API-Key: $MINESENTINEL_API_KEY")

peor=0
ahora() { date '+%F %T'; }
# reportar <nombre> <valor> <unidad> <advertencia> <critico>: valores mayores son peores.
reportar() {
  local nivel=NORMAL cod=0
  if (( $(echo "$2 >= $5" | bc -l) )); then nivel=CRITICO; cod=2
  elif (( $(echo "$2 >= $4" | bc -l) )); then nivel=ADVERTENCIA; cod=1; fi
  (( cod > peor )) && peor=$cod
  echo "$(ahora) $nivel $1=$2$3 (adv>=$4 crit>=$5)"
}
metrica() {  # metrica <nombre> [tag] -> primer valor de la medición
  curl -fsS --max-time 5 "${AUTH[@]}" "$BASE_URL/actuator/metrics/$1${2:+?tag=$2}" 2>/dev/null \
    | jq -r '.measurements[0].value // empty'
}

# 1-2. Disponibilidad y tiempo de respuesta
# 25 s: con la BD caída el health espera el timeout de conexión de Hikari (20 s) antes de responder 503.
salida=$(curl -s --max-time 25 -o /tmp/ms-health.$$ -w '%{http_code} %{time_total}' "$BASE_URL/actuator/health")
codigo=${salida%% *}; segundos=${salida##* }
[ "$codigo" = "000" ] && codigo="sin respuesta"
estado=$(jq -r '.status // "?"' /tmp/ms-health.$$ 2>/dev/null || echo "?")
bd=$(jq -r '.components.db.status // "?"' /tmp/ms-health.$$ 2>/dev/null || echo "?")
libre=$(jq -r '.components.diskSpace.details.free // 0' /tmp/ms-health.$$ 2>/dev/null || echo 0)
total=$(jq -r '.components.diskSpace.details.total // 1' /tmp/ms-health.$$ 2>/dev/null || echo 1)
rm -f /tmp/ms-health.$$

if [ "$codigo" != "200" ] || [ "$estado" != "UP" ]; then
  echo "$(ahora) CRITICO disponibilidad: HTTP $codigo estado=$estado bd=$bd en ${segundos}s ($BASE_URL)"
  exit 2
fi
echo "$(ahora) NORMAL disponibilidad: HTTP 200 estado=UP bd=$bd"
reportar tiempo_respuesta "$(echo "$segundos * 1000 / 1" | bc)" ms 500 2000

# 3. Disco usado (%)
reportar disco_usado "$(echo "100 - $libre * 100 / $total" | bc)" % 80 90

# 4-7. Métricas de Actuator (si están accesibles)
heap_usado=$(metrica jvm.memory.used area:heap)
heap_max=$(metrica jvm.memory.max area:heap)
if [ -z "$heap_usado" ]; then
  echo "$(ahora) ADVERTENCIA métricas no accesibles (¿falta MINESENTINEL_API_KEY?)"
  (( peor < 1 )) && peor=1
else
  reportar heap_usado "$(echo "$heap_usado * 100 / $heap_max" | bc)" % 70 85
  reportar cpu_proceso "$(echo "$(metrica process.cpu.usage) * 100 / 1" | bc)" % 60 85
  reportar conexiones_bd_activas "$(metrica hikaricp.connections.active | cut -d. -f1)" "/15" 10 14
  reportar errores_5xx_acumulados "$(metrica http.server.requests outcome:SERVER_ERROR | cut -d. -f1 | grep . || echo 0)" "" 1 10
fi

# 8. Cliente de visión (YOLO) enviando frames
if [ "$VERIFICAR_VISION" = "1" ]; then
  ms=$(curl -fsS --max-time 5 "${AUTH[@]}" "$BASE_URL/api/v1/vision/estado" | jq -r '.msDesdeUltimoFrameStream // -1')
  if [ -z "$ms" ] || [ "$ms" -lt 0 ]; then
    echo "$(ahora) ADVERTENCIA vision: el cliente aún no envió frames"; (( peor < 1 )) && peor=1
  else
    reportar vision_sin_frames "$ms" ms 5000 30000
  fi
fi
exit $peor
