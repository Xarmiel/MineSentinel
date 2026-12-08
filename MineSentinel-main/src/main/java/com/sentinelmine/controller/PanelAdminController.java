package com.sentinelmine.controller;

import com.sentinelmine.entity.CierreAuditoriaTurno;
import com.sentinelmine.entity.EventoTurno;
import com.sentinelmine.repository.CierreAuditoriaTurnoRepository;
import com.sentinelmine.repository.EventoTurnoRepository;
import com.sentinelmine.service.AforoService;
import com.sentinelmine.service.AlertaService;
import com.sentinelmine.service.EventoTurnoService;
import com.sentinelmine.service.LogAppService;
import com.sentinelmine.service.RegistroAccionService;
import com.sentinelmine.service.ReporteExportService;
import jakarta.servlet.http.HttpSession;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class PanelAdminController {

    private final AforoService aforoService;
    private final AlertaService alertaService;
    private final EventoTurnoService eventoTurnoService;
    private final ReporteExportService reporteExportService;
    private final CierreAuditoriaTurnoRepository cierreAuditoriaTurnoRepository;
    private final EventoTurnoRepository eventoTurnoRepository;
    private final RegistroAccionService registroAccionService;
    private final LogAppService logAppService;

    public PanelAdminController(AforoService aforoService,
                                AlertaService alertaService,
                                EventoTurnoService eventoTurnoService,
                                ReporteExportService reporteExportService,
                                CierreAuditoriaTurnoRepository cierreAuditoriaTurnoRepository,
                                EventoTurnoRepository eventoTurnoRepository,
                                RegistroAccionService registroAccionService,
                                LogAppService logAppService) {
        this.aforoService = aforoService;
        this.alertaService = alertaService;
        this.eventoTurnoService = eventoTurnoService;
        this.reporteExportService = reporteExportService;
        this.cierreAuditoriaTurnoRepository = cierreAuditoriaTurnoRepository;
        this.eventoTurnoRepository = eventoTurnoRepository;
        this.registroAccionService = registroAccionService;
        this.logAppService = logAppService;
    }

    @GetMapping("/panel-admin")
    public String panelAdmin(HttpSession session, Model model) {
        if (session.getAttribute("usuario") == null) {
            return "redirect:/login";
        }
        model.addAttribute("turno", eventoTurnoService.obtenerTurnoTopbar());
        model.addAttribute("aforo", aforoService.toDTO());
        model.addAttribute("alertas", alertaService.getAlertasRecientes(5));
        return "panel-admin";
    }

    @PostMapping("/panel-admin/notificar")
    public String notificarJefeTurno(@RequestParam long idAlerta,
                                     @RequestParam(required = false, defaultValue = "EPP") String tipoAlerta,
                                     HttpSession session) {
        if (session.getAttribute("usuario") == null) {
            return "redirect:/login";
        }
        alertaService.notificarJefeTurno(idAlerta, tipoAlerta);
        registroAccionService.registrar(session, "NOTIFICAR_JEFE", tipoAlerta + " #" + idAlerta);
        return "redirect:/panel-admin";
    }

    @PostMapping("/panel-admin/aforo")
    public String actualizarLimitesAforo(@RequestParam int maximo,
                                         @RequestParam int minimo,
                                         RedirectAttributes flash,
                                         HttpSession session) {
        try {
            aforoService.actualizarLimites(maximo, minimo);
            registroAccionService.registrar(session, "CAMBIAR_AFORO", "Máximo " + maximo + ", mínimo " + minimo);
            flash.addFlashAttribute("mensajeAforo", "Límites de aforo actualizados: máximo " + maximo + ", mínimo " + minimo + ".");
        } catch (IllegalArgumentException e) {
            flash.addFlashAttribute("errorAforo", e.getMessage());
        }
        return "redirect:/panel-admin";
    }

    // Solo ADMIN: AuthInterceptor no deja pasar a SUPERVISOR fuera de dashboard, cámara e historial.
    @GetMapping("/panel-admin/logs")
    public String verLogs(@RequestParam(required = false) String nivel, Model model) throws java.io.IOException {
        model.addAttribute("turno", eventoTurnoService.obtenerTurnoTopbar());
        model.addAttribute("nivel", nivel);
        model.addAttribute("lineas", logAppService.ultimasLineas(300, nivel));
        model.addAttribute("logDisponible", logAppService.existe());
        model.addAttribute("acciones", registroAccionService.recientes());
        return "logs";
    }

    @GetMapping("/panel-admin/logs/descargar")
    public ResponseEntity<Resource> descargarLog(HttpSession session) {
        if (!logAppService.existe()) {
            return ResponseEntity.notFound().build();
        }
        registroAccionService.registrar(session, "DESCARGAR_LOG", null);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=minesentinel.log")
                .contentType(MediaType.TEXT_PLAIN)
                .body(new FileSystemResource(logAppService.getArchivo()));
    }

    @GetMapping(value = "/panel-admin/turnos/{eventoId}/acta", produces = MediaType.TEXT_HTML_VALUE)
    @ResponseBody
    public ResponseEntity<String> verActaCierreTurno(@PathVariable Long eventoId, HttpSession session) {
        if (session.getAttribute("usuario") == null) {
            return ResponseEntity.status(401).body("<h2>Sesión no iniciada</h2>");
        }

        EventoTurno evento = eventoTurnoRepository.findByIdWithTurno(eventoId)
                .orElse(null);
        if (evento == null) {
            return ResponseEntity.notFound().build();
        }

        CierreAuditoriaTurno auditoria = cierreAuditoriaTurnoRepository.findAll().stream()
                .filter(a -> a.getEventoTurno() != null && a.getEventoTurno().getEventoId().equals(eventoId))
                .findFirst()
                .orElseGet(() -> new CierreAuditoriaTurno(evento, 0, 0, 0, java.time.LocalDateTime.now()));

        String html = reporteExportService.generarActaCierreTurnoHtml(auditoria, evento);
        return ResponseEntity.ok(html);
    }
}

