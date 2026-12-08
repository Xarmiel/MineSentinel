package com.sentinelmine.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** Lee el archivo de log de la app (logging.file.name) para verlo y descargarlo desde el panel. */
@Service
public class LogAppService {

    private final Path archivo;

    public LogAppService(@Value("${logging.file.name:}") String archivo) {
        this.archivo = archivo.isBlank() ? null : Path.of(archivo);
    }

    public Path getArchivo() {
        return archivo;
    }

    public boolean existe() {
        return archivo != null && Files.isRegularFile(archivo);
    }

    /** Últimas {@code maximo} líneas, más recientes primero; nivel = INFO/WARN/ERROR/DEBUG o vacío para todas. */
    public List<String> ultimasLineas(int maximo, String nivel) throws IOException {
        if (!existe()) {
            return List.of();
        }
        String filtro = (nivel == null || nivel.isBlank()) ? null : " " + nivel.trim().toUpperCase(Locale.ROOT) + " ";
        Deque<String> cola = new ArrayDeque<>(maximo);
        // ISO-8859-1 nunca falla al decodificar: un byte raro en el log no tumba la página.
        try (Stream<String> lineas = Files.lines(archivo, StandardCharsets.ISO_8859_1)) {
            lineas.map(l -> new String(l.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8))
                    .filter(l -> filtro == null || l.contains(filtro))
                    .forEach(l -> {
                        if (cola.size() == maximo) {
                            cola.removeFirst();
                        }
                        cola.addLast(l);
                    });
        }
        List<String> resultado = new ArrayList<>(cola);
        java.util.Collections.reverse(resultado);
        return resultado;
    }
}
