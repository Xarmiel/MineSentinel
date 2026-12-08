package com.sentinelmine.integration;

import com.sentinelmine.repository.RegistroAccionRepository;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class LogsYExcelIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RegistroAccionRepository registroAccionRepository;

    private MockHttpSession login(String usuario, String password) throws Exception {
        return (MockHttpSession) mockMvc.perform(post("/login").param("usuario", usuario).param("password", password))
                .andExpect(redirectedUrl("/"))
                .andReturn().getRequest().getSession(false);
    }

    @Test
    void loginQuedaEnRegistroYAdminVeLogs() throws Exception {
        MockHttpSession admin = login("admin", "test-admin-password");

        assertThat(registroAccionRepository.findTop200ByOrderByFechaHoraDesc())
                .anyMatch(r -> r.getUsuario().equals("admin") && r.getAccion().equals("LOGIN"));

        mockMvc.perform(get("/panel-admin/logs").session(admin))
                .andExpect(status().isOk())
                .andExpect(view().name("logs"))
                .andExpect(model().attributeExists("acciones", "lineas"));
    }

    @Test
    void supervisorNoVeLogsPeroDescargaExcel() throws Exception {
        MockHttpSession supervisor = login("supervisor", "test-supervisor-password");

        mockMvc.perform(get("/panel-admin/logs").session(supervisor))
                .andExpect(redirectedUrl("/"));

        byte[] excel = mockMvc.perform(get("/reporte/excel").session(supervisor))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        try (XSSFWorkbook libro = new XSSFWorkbook(new ByteArrayInputStream(excel))) {
            assertThat(libro.getSheetName(0)).isEqualTo("Resumen");
            assertThat(libro.getNumberOfSheets()).isEqualTo(3);
        }
    }
}
