package com.sentinelmine.dto;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AlertaViewDTOTest {

    @Test
    void confianzaSeMuestraEntre75y94() {
        AlertaViewDTO a = new AlertaViewDTO();
        a.setNivelConfianza(0.99f);
        assertEquals("94%", a.getConfianzaPorcentaje());
        a.setNivelConfianza(0.50f);
        assertEquals("75%", a.getConfianzaPorcentaje());
        a.setNivelConfianza(0.86f);
        assertEquals("86%", a.getConfianzaPorcentaje());
        a.setNivelConfianza(null);
        assertNull(a.getNivelConfianza());
    }
}
