#!/usr/bin/env bash
# Restaura un respaldo de backup_bd.sh: base de datos (pg_restore) y, si existe, las evidencias.
# Uso: ./scripts/restaurar_bd.sh <ruta/bd-AAAAMMDD-HHMMSS.dump>
# Detener antes el backend (systemctl stop minesentinel) para que nadie escriba durante la restauración.
set -euo pipefail

dump="${1:?Uso: $0 <archivo bd-*.dump>}"
[ -f "$dump" ] || { echo "No existe $dump"; exit 1; }
: "${DB_HOST:?Falta DB_HOST}" "${DB_USERNAME:?Falta DB_USERNAME}" "${DB_PASSWORD:?Falta DB_PASSWORD}"
DB_PORT="${DB_PORT:-5432}"
DB_NAME="${DB_NAME:-postgres}"
SNAPSHOTS_DIR="${SNAPSHOTS_DIR:-./uploads/snapshots}"

"${PG_RESTORE:-pg_restore}" --list "$dump" > /dev/null   # falla aquí si el archivo está dañado, antes de tocar la BD

inicio=$(date +%s)
# Usar pg_restore de la MISMA versión mayor que el servidor (PG_RESTORE=/ruta/pg_restore):
# un cliente más nuevo genera SET que el servidor no reconoce y la restauración se cancela.
PGPASSWORD="$DB_PASSWORD" PGSSLMODE="${PGSSLMODE:-require}" "${PG_RESTORE:-pg_restore}" \
  -h "$DB_HOST" -p "$DB_PORT" -U "$DB_USERNAME" -d "$DB_NAME" \
  --clean --if-exists --no-owner --single-transaction "$dump"

evidencias="${dump/bd-/snapshots-}"; evidencias="${evidencias%.dump}.tar.gz"
if [ -f "$evidencias" ]; then
  mkdir -p "$SNAPSHOTS_DIR"
  tar -xzf "$evidencias" -C "$SNAPSHOTS_DIR"
fi

echo "$(date '+%F %T') restauración OK desde $dump en $(( $(date +%s) - inicio )) s"
