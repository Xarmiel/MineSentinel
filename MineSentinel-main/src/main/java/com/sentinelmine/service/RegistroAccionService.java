package com.sentinelmine.service;

import com.sentinelmine.entity.RegistroAccion;
import com.sentinelmine.repository.RegistroAccionRepository;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

/** Guarda quién hizo qué y cuándo (tabla registro_acciones) y lo deja también en el log de la app. */
@Service
public class RegistroAccionService {

    private static final Logger log = LoggerFactory.getLogger(RegistroAccionService.class);

    private final RegistroAccionRepository repository;

    public RegistroAccionService(RegistroAccionRepository repository) {
        this.repository = repository;
    }

    public void registrar(String usuario, String accion, String detalle) {
        String quien = (usuario == null || usuario.isBlank()) ? "desconocido"
                : usuario.length() > 50 ? usuario.substring(0, 50) : usuario;
        String texto = detalle != null && detalle.length() > 500 ? detalle.substring(0, 500) : detalle;
        log.info("AUDITORIA usuario={} accion={} detalle={}", quien, accion, texto);
        try {
            repository.save(new RegistroAccion(quien, accion, texto));
        } catch (RuntimeException e) {
            // La acción del usuario ya ocurrió: un fallo de auditoría no debe revertirla.
            log.error("No se pudo guardar el registro de acción {}", accion, e);
        }
    }

    /** Usuario de la sesión web, o "API" cuando llama el cliente Python con X-API-Key. */
    public void registrar(HttpSession session, String accion, String detalle) {
        Object usuario = session != null ? session.getAttribute("usuario") : null;
        registrar(usuario != null ? usuario.toString() : "API", accion, detalle);
    }

    public List<RegistroAccion> recientes() {
        return repository.findTop200ByOrderByFechaHoraDesc();
    }
}
