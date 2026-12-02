package org.surta.backend.config;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.surta.backend.support.ApiTest;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** CORS con la cadena de seguridad real: el preflight del navegador no lleva token. */
class CorsTest extends ApiTest {

    private static final String FRONTEND = "http://localhost:5173";

    @Test
    void preflight_del_frontend_se_acepta_sin_token() throws Exception {
        mvc.perform(options("/api/ventas")
                        .header(HttpHeaders.ORIGIN, FRONTEND)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONTEND))
                .andExpect(header().exists(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS));
    }

    @Test
    void respuesta_normal_lleva_el_encabezado_cors() throws Exception {
        mvc.perform(get("/api/productos").header(HttpHeaders.ORIGIN, FRONTEND).header(HttpHeaders.AUTHORIZATION, cajero))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONTEND));
    }

    @Test
    void otro_origen_se_rechaza() throws Exception {
        mvc.perform(options("/api/ventas")
                        .header(HttpHeaders.ORIGIN, "https://sitio-malicioso.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }
}
