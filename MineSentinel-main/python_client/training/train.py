#!/usr/bin/env python3
"""Entrena el modelo de EPP de MineSentinel con Ultralytics YOLOv8.

Clases esperadas por el cliente de vision (python_client/epp_config.yaml):
    0 = gloves, 1 = goggles, 2 = helmet, 3 = vest

Este script NO descarga el dataset ni usa la API key de Roboflow. Exporta el
dataset "epp-mina" antes (ver training/README.md) y pasa --data al data.yaml.

Ejemplos:
    python training/train.py --data training/data.yaml --epochs 100 --device cpu
    python training/train.py --data training/data.yaml --model yolov8s.pt --device 0
"""
from __future__ import annotations

import argparse
import sys
from pathlib import Path


def parse_args(argv=None):
    here = Path(__file__).resolve().parent
    parser = argparse.ArgumentParser(
        description="Entrena YOLOv8 para deteccion de EPP (MineSentinel)."
    )
    parser.add_argument(
        "--data",
        default=str(here / "data.yaml"),
        help="Ruta al data.yaml del dataset exportado (por defecto training/data.yaml).",
    )
    parser.add_argument(
        "--model",
        default="yolov8n.pt",
        help="Pesos base de Ultralytics (yolov8n/s/m.pt) o un .pt propio.",
    )
    parser.add_argument("--epochs", type=int, default=100, help="Numero de epocas.")
    parser.add_argument("--imgsz", type=int, default=640, help="Tamano de imagen.")
    parser.add_argument("--batch", type=int, default=16, help="Batch size (-1 = AutoBatch).")
    parser.add_argument(
        "--device",
        default="",
        help="'cpu', '0' (GPU) o vacio para que Ultralytics elija.",
    )
    parser.add_argument("--workers", type=int, default=4, help="Hilos del DataLoader.")
    parser.add_argument(
        "--patience",
        type=int,
        default=30,
        help="Epocas sin mejora antes de parar (early stopping).",
    )
    parser.add_argument(
        "--project",
        default=str(here / "runs"),
        help="Carpeta raiz de resultados.",
    )
    parser.add_argument("--name", default="epp-mina", help="Nombre del experimento.")
    parser.add_argument("--seed", type=int, default=0, help="Semilla.")
    parser.add_argument(
        "--resume",
        action="store_true",
        help="Reanuda el ultimo entrenamiento de --name.",
    )
    return parser.parse_args(argv)


def main(argv=None) -> int:
    args = parse_args(argv)
    data = Path(args.data).expanduser().resolve()
    if not data.is_file():
        print(f"ERROR: no existe el data.yaml: {data}", file=sys.stderr)
        print(
            "Exporta el dataset desde Roboflow y ajusta --data "
            "(ver python_client/training/README.md).",
            file=sys.stderr,
        )
        return 2

    try:
        from ultralytics import YOLO
    except ImportError:
        print(
            "ERROR: falta ultralytics. Instala con: "
            "pip install -r python_client/requirements.txt",
            file=sys.stderr,
        )
        return 2

    print(f"Dataset: {data}")
    print(f"Modelo base: {args.model}")
    model = YOLO(args.model)

    train_kwargs = dict(
        data=str(data),
        epochs=args.epochs,
        imgsz=args.imgsz,
        batch=args.batch,
        workers=args.workers,
        patience=args.patience,
        project=args.project,
        name=args.name,
        seed=args.seed,
        resume=args.resume,
        exist_ok=True,
    )
    if args.device:
        train_kwargs["device"] = args.device

    model.train(**train_kwargs)

    best = Path(args.project) / args.name / "weights" / "best.pt"
    print("\nEntrenamiento terminado.")
    if best.is_file():
        print(f"Mejor modelo: {best}")
        print(
            "Copialo sobre python_client/best_sentinel_v2.pt o actualiza "
            "la ruta en epp_config.yaml."
        )
    else:
        print(
            f"No encontre {best}. Revisa la carpeta de resultados: "
            f"{Path(args.project) / args.name}"
        )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
