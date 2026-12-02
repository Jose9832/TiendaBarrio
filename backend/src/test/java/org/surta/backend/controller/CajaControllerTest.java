package org.surta.backend.controller;

import org.junit.jupiter.api.Test;
import org.surta.backend.support.ApiTest;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CajaControllerTest extends ApiTest {

    @Test
    void abrir_consultar_y_cerrar() throws Exception {
        enviar(post("/api/caja/abrir"), cajero, "{\"base\":10000}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.abierto").value(true))
                .andExpect(jsonPath("$.base").value(10000));

        enviar(get("/api/caja/actual"), cajero)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.abierto").value(true));

        enviar(post("/api/caja/cerrar"), cajero, "{\"efectivoContado\":9500}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.abierto").value(false))
                .andExpect(jsonPath("$.efectivoEsperado").value(10000))
                .andExpect(jsonPath("$.diferencia").value(-500));
    }

    @Test
    void abrir_dos_veces_responde_422() throws Exception {
        enviar(post("/api/caja/abrir"), cajero, "{\"base\":0}").andExpect(status().isCreated());
        enviar(post("/api/caja/abrir"), dueno, "{\"base\":0}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Ya hay una caja abierta"));
    }

    @Test
    void sin_caja_abierta_actual_responde_422() throws Exception {
        enviar(get("/api/caja/actual"), cajero).andExpect(status().isUnprocessableContent());
    }

    @Test
    void base_negativa_responde_400() throws Exception {
        enviar(post("/api/caja/abrir"), cajero, "{\"base\":-1}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.base").exists());
    }
}
