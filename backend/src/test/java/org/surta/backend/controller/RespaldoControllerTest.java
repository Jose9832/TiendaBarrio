package org.surta.backend.controller;

import org.junit.jupiter.api.Test;
import org.surta.backend.support.ApiTest;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Solo permisos: el respaldo real con pg_dump se prueba en RespaldoIntegrationTest. */
class RespaldoControllerTest extends ApiTest {

    @Test
    void dueno_lista_los_respaldos() throws Exception {
        enviar(get("/api/respaldos"), dueno).andExpect(status().isOk());
    }

    @Test
    void cajero_no_toca_los_respaldos() throws Exception {
        enviar(get("/api/respaldos"), cajero).andExpect(status().isForbidden());
        enviar(post("/api/respaldos"), cajero).andExpect(status().isForbidden());
    }
}
