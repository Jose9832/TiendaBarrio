package org.surta.backend.controller;

import org.junit.jupiter.api.Test;
import org.surta.backend.support.ApiTest;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ReporteControllerTest extends ApiTest {

    @Test
    void dueno_ve_ayer_y_hoy() throws Exception {
        enviar(get("/api/reportes/diario").param("desde", "2026-12-01").param("hasta", "2026-12-02"), dueno)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].fecha").value("2026-12-01"))
                .andExpect(jsonPath("$[1].fecha").value("2026-12-02"))
                .andExpect(jsonPath("$[0].ganancia").exists());
    }

    @Test
    void cajero_no_ve_ganancias() throws Exception {
        enviar(get("/api/reportes/diario").param("desde", "2026-12-01").param("hasta", "2026-12-02"), cajero)
                .andExpect(status().isForbidden());
    }

    @Test
    void fechas_faltantes_o_mal_escritas_responden_400() throws Exception {
        enviar(get("/api/reportes/diario"), dueno).andExpect(status().isBadRequest());
        enviar(get("/api/reportes/diario").param("desde", "ayer").param("hasta", "2026-12-02"), dueno)
                .andExpect(status().isBadRequest());
    }

    @Test
    void rango_al_reves_responde_422() throws Exception {
        enviar(get("/api/reportes/diario").param("desde", "2026-12-02").param("hasta", "2026-12-01"), dueno)
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void dueno_ve_los_productos_mas_vendidos() throws Exception {
        enviar(get("/api/reportes/productos").param("desde", "2026-12-01").param("hasta", "2026-12-07"), dueno)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void ranking_con_limite_invalido_responde_422_y_cajero_403() throws Exception {
        enviar(get("/api/reportes/productos").param("desde", "2026-12-01").param("hasta", "2026-12-07")
                .param("limite", "0"), dueno).andExpect(status().isUnprocessableContent());
        enviar(get("/api/reportes/productos").param("desde", "2026-12-01").param("hasta", "2026-12-07"), cajero)
                .andExpect(status().isForbidden());
    }

    @Test
    void cajero_y_dueno_ven_las_categorias() throws Exception {
        enviar(get("/api/categorias"), cajero).andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
        enviar(get("/api/categorias"), dueno).andExpect(status().isOk());
    }
}
