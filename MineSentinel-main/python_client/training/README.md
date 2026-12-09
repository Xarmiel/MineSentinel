# Entrenamiento del modelo de EPP (`epp-mina`)

Entrena un YOLOv8 para detectar **guantes (`gloves`)**, **lentes (`goggles`)**,
casco (`helmet`) y chaleco (`vest`) usando el dataset de Roboflow **`epp-mina`**.

> Este repositorio **no descarga el dataset ni entrena automáticamente**. Los
> comandos de abajo los ejecutas tú. La API key de Roboflow **nunca** va en el
> código: se lee de la variable de entorno `ROBOFLOW_API_KEY`.

## 1. Requisitos

- Python 3.10+ recomendado.
- Para GPU NVIDIA: drivers + CUDA compatibles con la versión de PyTorch que
  instale Ultralytics (`--device 0`). Sin GPU usa `--device cpu` (mucho más lento).

```bash
cd MineSentinel-main/python_client

# Windows (PowerShell)
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt

# Linux / macOS
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
```

`requirements.txt` ya incluye `ultralytics`. Solo si vas a descargar el dataset
por CLI necesitas además:

```bash
pip install roboflow
```

## 2. Exportar el dataset (manual)

**Opción A — desde la web de Roboflow (recomendada):**

1. Entra al proyecto `epp-mina`.
2. Elige la versión del dataset que quieres entrenar.
3. `Download Dataset` → formato **YOLOv8** → descarga el `.zip`.
4. Descomprímelo en una carpeta, por ejemplo:
   `python_client/datasets/epp-mina/`

La estructura esperada es:

```text
epp-mina/
├── train/images/   train/labels/
├── valid/images/   valid/labels/
└── test/images/    test/labels/    (opcional)
```

**Opción B — por CLI (la key va por entorno, nunca en el repo):**

```bash
# Windows (PowerShell, sesión actual)
$env:ROBOFLOW_API_KEY = "TU_API_KEY"

# Linux / macOS
export ROBOFLOW_API_KEY="TU_API_KEY"

# Funciona en PowerShell y en bash. Sustituye <TU_WORKSPACE> y <NUMERO_DE_VERSION>.
python -c "import os; from roboflow import Roboflow; rf=Roboflow(api_key=os.environ['ROBOFLOW_API_KEY']); p=rf.workspace('<TU_WORKSPACE>').project('epp-mina'); d=p.version(<NUMERO_DE_VERSION>).download('yolov8'); print(d.location)"
```

No subas la API key al repositorio ni la escribas en `train.py`, `data.yaml`
ni en scripts versionados.

## 3. Ajustar `data.yaml`

Edita `training/data.yaml` y cambia `path` por la ruta real de la carpeta que
contiene `train/`, `valid/` y `test/`. El orden de `names` **debe** ser:

```yaml
names:
  0: gloves
  1: goggles
  2: helmet
  3: vest
```

Ese es el orden que espera `python_client/epp_config.yaml` (`mapeo_clases`).
Si el export de Roboflow trae otro orden o solo algunas clases:

- reordena/renombra las clases en Roboflow y vuelve a exportar, **o**
- ajusta `mapeo_clases` en `epp_config.yaml` para que coincida con el nuevo
  `names`, antes de usar el modelo.

> Si el dataset `epp-mina` solo tiene guantes y lentes, el modelo entrenado no
> podrá detectar casco/chaleco. En ese caso usa un `data.yaml` de 2 clases y
> actualiza `epp_config.yaml` (`mapeo_clases` y las rutas del modelo) para no
> declarar clases que el modelo no tiene.

## 4. Entrenar

Desde `python_client/`:

```bash
# CPU (lento; útil para probar que todo funciona)
python training/train.py \
  --data training/data.yaml \
  --model yolov8n.pt \
  --epochs 100 \
  --imgsz 640 \
  --batch 16 \
  --device cpu

# GPU (mucho más rápido)
python training/train.py \
  --data training/data.yaml \
  --model yolov8s.pt \
  --epochs 150 \
  --imgsz 640 \
  --batch 16 \
  --device 0
```

Windows PowerShell (una línea):

```powershell
python training/train.py --data training/data.yaml --model yolov8n.pt --epochs 100 --imgsz 640 --batch 16 --device cpu
```

Parámetros útiles:

| Parámetro | Qué controla |
|---|---|
| `--model` | `yolov8n.pt` (rápido), `yolov8s.pt`, `yolov8m.pt` (más preciso) |
| `--epochs` | Épocas de entrenamiento |
| `--batch` | Tamaño de lote (`-1` = AutoBatch) |
| `--imgsz` | Resolución de entrada (el cliente usa 640) |
| `--device` | `cpu` o `0` para la primera GPU |
| `--patience` | Early stopping si no mejora en N épocas (default 30) |
| `--resume` | Reanuda el último run de `--name` |

Los resultados quedan en `python_client/training/runs/epp-mina/`:

```text
runs/epp-mina/
├── weights/best.pt     <-- el modelo a usar
├── weights/last.pt
├── results.csv
└── ...
```

## 5. Usar el modelo en MineSentinel

```bash
# Backup del modelo actual y copia del nuevo
cp python_client/best_sentinel_v2.pt python_client/best_sentinel_v2.pt.bak
cp python_client/training/runs/epp-mina/weights/best.pt python_client/best_sentinel_v2.pt
```

`epp_config.yaml` ya apunta a `best_sentinel_v2.pt` con:

```yaml
principal:
  nombre: "epp-mina"
  ruta: "best_sentinel_v2.pt"
```

Si prefieres no sobrescribir, cambia `ruta` al nuevo `.pt` y arranca el cliente
para validar que las clases se mapean bien:

```bash
python yolo_sentinel_client.py --mode video --src prueba.mp4 --dry-run
```

## 6. Buenas prácticas

- Versiona `data.yaml`, `train.py` y este README; **no** versiones el dataset
  crudo ni `runs/` (ya están ignorados por `.gitignore`).
- Revisa `results.csv` y las matrices de confusión antes de reemplazar el modelo
  en producción. Un `mAP` alto en validación no garantiza buen desempeño con la
  cámara real de la mina.
- Mantén el orden de clases y el `imgsz=640` alineados con `epp_config.yaml`.
- No entrenes en Railway ni en el contenedor de la app: usa una máquina con GPU
  (o CPU potente) y sube solo `best.pt` cuando el resultado te convenza.
