package org.surta.backend.controller;

import org.junit.jupiter.api.Test;
import org.surta.backend.support.ApiTest;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class InicioControllerTest extends ApiTest {

    @Test
    void dueno_ve_el_resumen_del_dia() throws Exception {
        enviar(get("/api/inicio"), dueno)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fecha").exists())
                .andExpect(jsonPath("$.hoy.ganancia").exists())
                .andExpect(jsonPath("$.ayer.vendido").exists())
                .andExpect(jsonPath("$.caja").doesNotExist())
                .andExpect(jsonPath("$.paraAtender[0].tipo").value("CAJA_CERRADA"));
    }

    @Test
    void cajero_no_ve_el_inicio_del_dueno() throws Exception {
        enviar(get("/api/inicio"), cajero).andExpect(status().isForbidden());
    }

    @Test
    void sin_token_responde_401() throws Exception {
        enviar(get("/api/inicio"), null).andExpect(status().isUnauthorized());
    }
}
