package org.surta.backend.controller;

import org.junit.jupiter.api.Test;
import org.surta.backend.domain.Rol;
import org.surta.backend.support.ApiTest;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthControllerTest extends ApiTest {

    @Test
    void login_correcto_devuelve_token_y_rol() throws Exception {
        String username = usuario(Rol.CAJERO).getUsername();
        enviar(post("/api/auth/login"), null, login(username, CLAVE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.expiraEn").isNotEmpty())
                .andExpect(jsonPath("$.rol").value("CAJERO"));
    }

    @Test
    void login_errado_responde_401_con_mensaje() throws Exception {
        enviar(post("/api/auth/login"), null, login("nadie", "x"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Usuario o contraseña incorrectos"));
    }

    @Test
    void login_sin_datos_responde_400() throws Exception {
        enviar(post("/api/auth/login"), null, "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.username").exists())
                .andExpect(jsonPath("$.errores.password").exists());
    }

    @Test
    void sin_token_o_con_token_falso_responde_401() throws Exception {
        enviar(get("/api/productos"), null).andExpect(status().isUnauthorized());
        enviar(get("/api/productos"), "Bearer basura").andExpect(status().isUnauthorized());
    }

    @Test
    void con_token_valido_entra() throws Exception {
        enviar(get("/api/productos"), cajero).andExpect(status().isOk());
    }

    @Test
    void salud_responde_sin_token() throws Exception {
        enviar(get("/api/salud"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ok"));
    }

    @Test
    void lo_que_no_es_api_es_la_pagina_y_no_pide_token() throws Exception {
        // En las pruebas no hay frontend compilado: sin token responde 404, no 401.
        enviar(get("/assets/no-existe.js"), null).andExpect(status().isNotFound());
        enviar(get("/api/ventas"), null).andExpect(status().isUnauthorized());
    }

    @Test
    void cinco_claves_malas_bloquean_y_la_sexta_responde_429_aunque_sea_correcta() throws Exception {
        String username = usuario(Rol.CAJERO).getUsername();
        for (int i = 0; i < 5; i++)
            enviar(post("/api/auth/login"), null, login(username, "mala-" + i)).andExpect(status().isUnauthorized());

        enviar(post("/api/auth/login"), null, login(username, CLAVE))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    void un_acierto_borra_los_fallos_anteriores() throws Exception {
        String username = usuario(Rol.CAJERO).getUsername();
        for (int i = 0; i < 4; i++)
            enviar(post("/api/auth/login"), null, login(username, "mala")).andExpect(status().isUnauthorized());
        enviar(post("/api/auth/login"), null, login(username, CLAVE)).andExpect(status().isOk());
        for (int i = 0; i < 4; i++)
            enviar(post("/api/auth/login"), null, login(username, "mala")).andExpect(status().isUnauthorized());
        enviar(post("/api/auth/login"), null, login(username, CLAVE)).andExpect(status().isOk());
    }

    @Test
    void clave_gigante_responde_400_y_no_500() throws Exception {
        enviar(post("/api/auth/login"), null, login("alguien", "x".repeat(10_000)))
                .andExpect(status().isBadRequest());
    }
}
