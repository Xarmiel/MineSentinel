import os
import sys
import unittest
from types import SimpleNamespace

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

from epp_detector import Caja, Deteccion, DetectorEPP, ESTADO_CONFORME, Persona  # noqa: E402
from tests.test_ciclo_vida_epp import _ClienteFalso, _analisis, _infraccion  # noqa: E402
from yolo_sentinel_client import PipelineEPP  # noqa: E402


def _detector():
    # Sin cargar pesos: solo se prueba la regla, no la inferencia.
    d = DetectorEPP.__new__(DetectorEPP)
    d.zona_colocacion = {"CASCO": 0.30}
    d.catalogo_epp = {"CASCO": {"nombre": "Casco", "verificable": True}}
    d._gravedad = {"CASCO": "GRAVE"}
    d.confianza_minima_alerta = 0.30
    d.cfg = {}
    d.anomalias_cfg = {}
    return d


def _casco(y1, y2, conf=0.9):
    return Deteccion(clase="helmet", modelo="m", caja=Caja(40, y1, 60, y2),
                     confianza=conf, estado=ESTADO_CONFORME, clave="CASCO")


PERSONA = Persona(track_id=1, caja=Caja(0, 0, 100, 200), confianza=0.95)


class TestColocacion(unittest.TestCase):

    def test_casco_en_la_cabeza_no_es_infraccion(self):
        self.assertEqual(_detector()._evaluar_hallazgos([_casco(0, 30)], 1, ["CASCO"], PERSONA), [])

    def test_casco_en_la_mano_es_mal_colocado(self):
        [i] = _detector()._evaluar_hallazgos([_casco(100, 130, conf=0.85)], 1, ["CASCO"], PERSONA)
        self.assertIn("mal colocado", i.descripcion)
        self.assertAlmostEqual(i.confianza, 0.85)

    def test_sin_casco_usa_la_confianza_de_la_persona(self):
        [i] = _detector()._evaluar_hallazgos([], 1, ["CASCO"], PERSONA)
        self.assertAlmostEqual(i.confianza, 0.95)


class TestUmbralCaptura(unittest.TestCase):

    def _pipeline(self, **extra):
        det = SimpleNamespace(frames_abrir=2, frames_cerrar=1, confianza_captura=0.80, **extra)
        return PipelineEPP(detector=det, cliente=_ClienteFalso(), rol_id=1, dry_run=True)

    def test_baja_confianza_no_abre(self):
        p = self._pipeline()
        baja = _infraccion(); baja.confianza = 0.5
        for _ in range(5):
            p._sincronizar_episodios(_analisis(infracciones=[baja]))
        self.assertEqual(p.total_infracciones, 0)

    def test_alta_confianza_abre(self):
        p = self._pipeline()
        for _ in range(2):
            p._sincronizar_episodios(_analisis(infracciones=[_infraccion()]))
        self.assertEqual(p.total_infracciones, 1)


class TestCrucesDeLinea(unittest.TestCase):

    def test_izquierda_a_derecha_entra_y_al_reves_sale(self):
        enviados = []
        cliente = SimpleNamespace(enviar_movimiento_aforo=lambda tipo, tid, rol: enviados.append(tipo))
        p = PipelineEPP(detector=SimpleNamespace(), cliente=cliente, rol_id=1, linea=0.5)
        for x1 in (10, 60, 10, 10):  # izquierda, derecha, izquierda, sin moverse
            persona = Persona(track_id=1, caja=Caja(x1, 0, x1 + 20, 80), confianza=0.9)
            p._cruces_de_linea(_analisis(personas=[persona]), 100)
        self.assertEqual(enviados, ["ENTRADA", "SALIDA"])


    def test_quedarse_en_la_linea_no_genera_movimientos(self):
        enviados = []
        cliente = SimpleNamespace(enviar_movimiento_aforo=lambda tipo, tid, rol: enviados.append(tipo))
        p = PipelineEPP(detector=SimpleNamespace(), cliente=cliente, rol_id=1, linea=0.5)
        for x1 in (10, 38, 42, 38, 42, 60):  # centro 20, 48, 52, 48, 52, 70: oscila en la franja y luego cruza
            persona = Persona(track_id=1, caja=Caja(x1, 0, x1 + 20, 80), confianza=0.9)
            p._cruces_de_linea(_analisis(personas=[persona]), 100)
        self.assertEqual(enviados, ["ENTRADA"])

if __name__ == "__main__":
    unittest.main()
