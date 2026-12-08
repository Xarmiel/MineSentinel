package com.sentinelmine.controller;

import com.sentinelmine.service.AforoService;
import com.sentinelmine.service.AlertaService;
import com.sentinelmine.dto.HistorialFiltro;
import com.sentinelmine.repository.MovimientoAforoRepository;
import com.sentinelmine.service.EventoTurnoService;
import com.sentinelmine.service.RegistroAccionService;
import com.sentinelmine.service.ReporteExportService;
import jakarta.servlet.http.HttpSession;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class DashboardController {

    private final AforoService aforoService;
    private final AlertaService alertaService;
    private final EventoTurnoService eventoTurnoService;
    private final ReporteExportService reporteExportService;
    private final MovimientoAforoRepository movimientoAforoRepository;
    private final RegistroAccionService registroAccionService;

    public DashboardController(AforoService aforoService,
                               AlertaService alertaService,
                               EventoTurnoService eventoTurnoService,
                               ReporteExportService reporteExportService,
                               MovimientoAforoRepository movimientoAforoRepository,
                               RegistroAccionService registroAccionService) {
        this.aforoService = aforoService;
        this.alertaService = alertaService;
        this.eventoTurnoService = eventoTurnoService;
        this.reporteExportService = reporteExportService;
        this.movimientoAforoRepository = movimientoAforoRepository;
        this.registroAccionService = registroAccionService;
    }

    @GetMapping("/")
    public String dashboard(HttpSession session, Model model) {
        if (session.getAttribute("usuario") == null) {
            return "redirect:/login";
        }

        String turnoDescripcion = eventoTurnoService.obtenerTurnoTopbar();
        model.addAttribute("turno", turnoDescripcion);
        model.addAttribute("aforo", aforoService.toDTO());
        model.addAttribute("alertas", alertaService.getAlertasRecientes(3));
        return "dashboard";
    }

    @GetMapping("/reporte/excel")
    public ResponseEntity<byte[]> descargarExcel(HttpSession session) throws java.io.IOException {
        byte[] excel = reporteExportService.generarExcelDashboard(
                aforoService.toDTO(),
                eventoTurnoService.obtenerTurnoTopbar(),
                alertaService.getHistorialParaExportar(new HistorialFiltro().sinPaginacion()),
                movimientoAforoRepository.findUltimosMovimientos(PageRequest.of(0, 10_000)));
        registroAccionService.registrar(session, "EXPORTAR_EXCEL", "Dashboard");
        String nombre = "dashboard_minesentinel_" + java.time.LocalDate.now() + ".xlsx";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + nombre)
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(excel);
    }
}
