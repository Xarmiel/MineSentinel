# Tareas programadas (cron) de MineSentinel

Scripts de mantenimiento para una máquina **siempre encendida** (servidor Linux,
VM o equipo de la mina). No están pensados para Railway: allí el proceso es
efímero y el cron debe vivir fuera del contenedor.

| Script | Qué hace | Frecuencia |
|---|---|---|
| `backup_bd.sh` | Vuelca la BD (pg_dump) y empaqueta `uploads/snapshots/` | Diario 02:00 |
| `limpiar_evidencias.sh` | Borra evidencias más antiguas que `RETENCION_DIAS_EVIDENCIAS` | **Domingos 03:00** |
| `verificar_servicio.sh` | Health, tiempo de respuesta, disco, heap, CPU, conexiones y visión | **Cada 5 minutos** |

## 1. Requisitos

```bash
# Debian/Ubuntu
sudo apt-get update
sudo apt-get install -y cron curl jq bc postgresql-client
```

`pg_dump`/`pg_restore` deben ser de la misma versión mayor que el PostgreSQL del
servidor (Supabase). Si no, define `PG_DUMP` y `PG_RESTORE` en el `.env`.

## 2. Configurar credenciales (fuera de git)

```bash
cd /opt/minesentinel/MineSentinel-main
mkdir -p logs
cp scripts/minesentinel.env.ejemplo scripts/minesentinel.env
chmod 600 scripts/minesentinel.env
# Edita scripts/minesentinel.env y completa DB_HOST, DB_USERNAME, DB_PASSWORD,
# MINESENTINEL_API_KEY, etc.
chmod +x scripts/*.sh
```

`scripts/minesentinel.env` y `logs/` están en `.gitignore`: **nunca** se versionan.

## 3. Instalar el crontab

Edita el crontab del usuario que ejecutará las tareas:

```bash
crontab -e
```

Pega estas líneas (ajusta `RUTA` a la ruta real del proyecto):

```cron
RUTA=/opt/minesentinel/MineSentinel-main
MAILTO=""

# Respaldo diario de BD + evidencias a las 02:00
0 2 * * *   cd $RUTA && . ./scripts/minesentinel.env && ./scripts/backup_bd.sh >> logs/mantenimiento.log 2>&1
# Limpieza semanal de evidencias antiguas (domingo 03:00, después del respaldo)
0 3 * * 0   cd $RUTA && . ./scripts/minesentinel.env && ./scripts/limpiar_evidencias.sh >> logs/mantenimiento.log 2>&1
# Monitoreo cada 5 minutos (sale 1 = advertencia, 2 = crítico)
*/5 * * * * cd $RUTA && . ./scripts/minesentinel.env && ./scripts/verificar_servicio.sh >> logs/monitoreo.log 2>&1
```

Las mismas líneas están en `scripts/crontab.ejemplo`.

> `MAILTO` vacío evita correos locales. Si quieres alertas, define `MAILTO` y
> asegúrate de tener un MTA configurado; `verificar_servicio.sh` devuelve 1 o 2
> cuando hay advertencias o fallos, y cron solo envía correo si la salida no está
> redirigida. Como aquí se redirige a un log, usa `MAILTO` solo si además
> monitorizas ese log (o quita la redirección).

## 4. Probar antes de confiar en el cron

```bash
cd /opt/minesentinel/MineSentinel-main
. ./scripts/minesentinel.env
./scripts/backup_bd.sh
./scripts/limpiar_evidencias.sh
./scripts/verificar_servicio.sh; echo "salida=$?"
tail -n 20 logs/mantenimiento.log logs/monitoreo.log
```

## 5. Opcional: dejar la app arrancada con systemd

`scripts/minesentinel.service` es una unidad de ejemplo. Instálala con:

```bash
sudo cp scripts/minesentinel.service /etc/systemd/system/minesentinel.service
sudo systemctl daemon-reload
sudo systemctl enable --now minesentinel
sudo systemctl status minesentinel
```

## Notas

- `verificar_servicio.sh` necesita `jq` y `bc`; si faltan, el script falla.
- `BASE_URL` (en el `.env`) debe apuntar al backend: `http://localhost:8080` si
  corre en la misma máquina, o la URL pública de Railway si monitoreas el deploy.
- Si la API está protegida, `MINESENTINEL_API_KEY` debe estar en el `.env`.
- `limpiar_evidencias.sh` corre **después** del backup diario/semanal: la alerta
  en BD puede seguir apuntando a un snapshot ya borrado, pero queda en el respaldo.
- No ejecutes estos scripts desde el contenedor de Railway: su disco es efímero.
