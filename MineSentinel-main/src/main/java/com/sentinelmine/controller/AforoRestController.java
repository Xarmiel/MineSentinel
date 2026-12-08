package com.sentinelmine.controller;

import com.sentinelmine.dto.AforoDTO;
import com.sentinelmine.dto.AlertaViewDTO;
import com.sentinelmine.dto.request.AnomaliaRequestDTO;
import com.sentinelmine.dto.request.FaltaEPPRequestDTO;
import com.sentinelmine.dto.request.InfraccionResolucionRequestDTO;
import com.sentinelmine.dto.request.MovimientoRequestDTO;
import com.sentinelmine.dto.response.AforoGlobalResponseDTO;
import com.sentinelmine.dto.response.CierreTurnoResponseDTO;
import com.sentinelmine.entity.AnomaliaMovimiento;
import com.sentinelmine.entity.EventoTurno;
import com.sentinelmine.entity.FaltaEPP;
import com.sentinelmine.entity.MovimientoAforo;
import com.sentinelmine.entity.enums.TipoInfraccionEPP;
import com.sentinelmine.service.AforoService;
import com.sentinelmine.service.AlertaService;
import com.sentinelmine.service.EventoTurnoService;
import com.sentinelmine.service.MovimientoAforoService;
import com.sentinelmine.service.RegistroAccionService;
import com.sentinelmine.service.SeguridadInfraccionService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.NonNull;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@CrossOrigin(origins = "*")
public class AforoRestController {

    private final MovimientoAforoService movimientoAforoService;
    private final EventoTurnoService eventoTurnoService;
    private final SeguridadInfraccionService seguridadInfraccionService;
    private final AforoService aforoService;
    private final AlertaService alertaService;
    private final RegistroAccionService registroAccionService;

    public AforoRestController(MovimientoAforoService movimientoAforoService,
                               EventoTurnoService eventoTurnoService,
                               SeguridadInfraccionService seguridadInfraccionService,
                               AforoService aforoService,
                               AlertaService alertaService,
                               RegistroAccionService registroAccionService) {
        this.movimientoAforoService = movimientoAforoService;
        this.eventoTurnoService = eventoTurnoService;
        this.seguridadInfraccionService = seguridadInfraccionService;
        this.aforoService = aforoService;
        this.alertaService = alertaService;
        this.registroAccionService = registroAccionService;
    }


    @PostMapping("/aforo/movimiento")
    public ResponseEntity<MovimientoAforo> registrarMovimiento(@Valid @RequestBody MovimientoRequestDTO request) {
        MovimientoAforo movimiento = movimientoAforoService.registrarMovimiento(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(movimiento);
    }

    @GetMapping("/aforo/tiempo-real")
    public ResponseEntity<AforoGlobalResponseDTO> obtenerAforoTiempoReal() {
        AforoGlobalResponseDTO response = movimientoAforoService.obtenerAforoGlobalEnTiempoReal();
        return ResponseEntity.ok(response);
    }

    @GetMapping("/aforo/movimientos/recientes")
    public ResponseEntity<List<MovimientoAforo>> obtenerMovimientosRecientes(
            @RequestParam(defaultValue = "15") int limit) {
        return ResponseEntity.ok(movimientoAforoService.obtenerUltimosMovimientos(limit));
    }


    @PostMapping("/turnos/abrir")
    public ResponseEntity<EventoTurno> abrirTurno(
            @RequestParam @NonNull Long turnoId,
            @RequestParam(required = false) LocalDateTime fechaInicio,
            HttpSession session) {
        EventoTurno nuevoEvento = eventoTurnoService.abrirTurno(turnoId, fechaInicio);
        registroAccionService.registrar(session, "ABRIR_TURNO", "Evento " + nuevoEvento.getEventoId());
        return ResponseEntity.status(HttpStatus.CREATED).body(nuevoEvento);
    }

    @PostMapping("/turnos/{eventoId}/cerrar")
    public ResponseEntity<CierreTurnoResponseDTO> cerrarTurno(@PathVariable Long eventoId, HttpSession session) {
        CierreTurnoResponseDTO cierre = eventoTurnoService.cerrarTurno(eventoId);
        registroAccionService.registrar(session, "CERRAR_TURNO", "Evento " + eventoId);
        return ResponseEntity.ok(cierre);
    }

    @PostMapping("/turnos/pasar")
    public ResponseEntity<?> pasarTurno(HttpSession session) {
        // El aforo solo suma movimientos del turno ACTIVO: cerrar el turno ya lo deja en 0 sin borrar el historial.
        EventoTurno nuevoTurno = eventoTurnoService.pasarSiguienteTurno();
        registroAccionService.registrar(session, "PASAR_TURNO", "Nuevo turno: " + nuevoTurno.getTurno().getNombre());
        return ResponseEntity.ok(java.util.Map.of(
                "success", true,
                "turnoNombre", nuevoTurno.getTurno().getNombre(),
                "eventoId", nuevoTurno.getEventoId()
        ));
    }

    @GetMapping("/turnos/activos")
    public ResponseEntity<List<EventoTurno>> listarTurnosActivos() {
        return ResponseEntity.ok(eventoTurnoService.listarTurnosActivos());
    }


    @PostMapping("/seguridad/faltas-epp")
    public ResponseEntity<FaltaEPP> reportarFaltaEPP(@Valid @RequestBody FaltaEPPRequestDTO request) {
        FaltaEPP falta = seguridadInfraccionService.registrarFaltaEPP(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(falta);
    }

    @PostMapping("/seguridad/infracciones")
    public ResponseEntity<FaltaEPP> reportarInfraccionEPP(@Valid @RequestBody FaltaEPPRequestDTO request) {
        FaltaEPP falta = seguridadInfraccionService.registrarFaltaEPP(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(falta);
    }

    @PostMapping("/seguridad/infracciones/resolucion")
    public ResponseEntity<FaltaEPP> resolverInfraccionEPP(@Valid @RequestBody InfraccionResolucionRequestDTO request,
                                                          HttpSession session) {
        FaltaEPP falta = seguridadInfraccionService.resolverFaltaEPP(request);
        registroAccionService.registrar(session, "RESOLVER_INFRACCION",
                "Falta " + falta.getFaltaId() + (request.getMotivo() != null ? " · " + request.getMotivo() : ""));
        return ResponseEntity.ok(falta);
    }

    @PostMapping("/seguridad/anomalias")
    public ResponseEntity<AnomaliaMovimiento> reportarAnomalia(@Valid @RequestBody AnomaliaRequestDTO request) {
        AnomaliaMovimiento anomalia = seguridadInfraccionService.registrarAnomalia(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(anomalia);
    }

    @GetMapping("/seguridad/faltas-epp/recientes")
    public ResponseEntity<List<FaltaEPP>> obtenerFaltasRecientes(
            @RequestParam(defaultValue = "10") int limit) {
        return ResponseEntity.ok(seguridadInfraccionService.obtenerUltimasFaltasEPP(limit));
    }

    @GetMapping("/seguridad/infracciones/recientes")
    public ResponseEntity<List<FaltaEPP>> obtenerInfraccionesPorTipo(
            @RequestParam TipoInfraccionEPP tipo,
            @RequestParam(defaultValue = "10") int limit) {
        return ResponseEntity.ok(seguridadInfraccionService.obtenerUltimasFaltasEPPPorTipo(tipo, limit));
    }

    @GetMapping("/seguridad/anomalias/recientes")
    public ResponseEntity<List<AnomaliaMovimiento>> obtenerAnomaliasRecientes(
            @RequestParam(defaultValue = "10") int limit) {
        return ResponseEntity.ok(seguridadInfraccionService.obtenerUltimasAnomalias(limit));
    }

    @GetMapping("/aforo/dashboard")
    public ResponseEntity<AforoDTO> obtenerResumenDashboard() {
        return ResponseEntity.ok(aforoService.toDTO());
    }

    @GetMapping("/seguridad/kpis/turno-actual")
    public ResponseEntity<Map<String, Object>> obtenerKpisTurnoActual() {
        return ResponseEntity.ok(seguridadInfraccionService.obtenerKpisTurnoActivo());
    }

    @GetMapping("/alertas/recientes")
    public ResponseEntity<List<AlertaViewDTO>> obtenerAlertasRecientes(
            @RequestParam(defaultValue = "5") int limit) {
        return ResponseEntity.ok(alertaService.getAlertasRecientes(limit));
    }
}
