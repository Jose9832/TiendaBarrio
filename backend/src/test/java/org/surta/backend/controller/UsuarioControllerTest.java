package org.surta.backend.controller;

import org.junit.jupiter.api.Test;
import org.surta.backend.support.ApiTest;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UsuarioControllerTest extends ApiTest {

    private static String cajeroJson(String username, String password) {
        return "{\"nombre\":\"Luisa\",\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password);
    }

    @Test
    void dueno_crea_cajero_que_luego_puede_entrar() throws Exception {
        enviar(post("/api/usuarios/cajeros"), dueno, cajeroJson("Luisa.Caja", "clave-1234"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rol").value("CAJERO"))
                .andExpect(jsonPath("$.username").value("luisa.caja"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        enviar(post("/api/auth/login"), null, login("LUISA.caja", "clave-1234")).andExpect(status().isOk());
    }

    @Test
    void usuario_repetido_responde_422() throws Exception {
        enviar(post("/api/usuarios/cajeros"), dueno, cajeroJson("luisa", "clave-1234")).andExpect(status().isCreated());
        enviar(post("/api/usuarios/cajeros"), dueno, cajeroJson("LUISA", "clave-1234"))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void clave_corta_responde_400() throws Exception {
        enviar(post("/api/usuarios/cajeros"), dueno, cajeroJson("luisa", "123"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.password").exists());
    }

    @Test
    void dueno_cambia_la_clave_y_la_anterior_deja_de_servir() throws Exception {
        String json = enviar(post("/api/usuarios/cajeros"), dueno, cajeroJson("pedro", "clave-1234"))
                .andReturn().getResponse().getContentAsString();
        String id = campo(json, "id");

        enviar(put("/api/usuarios/" + id + "/password"), dueno, "{\"nueva\":\"otra-clave-123\"}")
                .andExpect(status().isNoContent());

        enviar(post("/api/auth/login"), null, login("pedro", "clave-1234")).andExpect(status().isUnauthorized());
        enviar(post("/api/auth/login"), null, login("pedro", "otra-clave-123")).andExpect(status().isOk());
    }

    @Test
    void cambiar_clave_de_usuario_inexistente_responde_404() throws Exception {
        enviar(put("/api/usuarios/" + UUID.randomUUID() + "/password"), dueno, "{\"nueva\":\"otra-clave-123\"}")
                .andExpect(status().isNotFound());
    }

    @Test
    void dueno_lista_usuarios() throws Exception {
        enviar(get("/api/usuarios"), dueno)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
    }

    @Test
    void cajero_no_gestiona_usuarios() throws Exception {
        enviar(get("/api/usuarios"), cajero).andExpect(status().isForbidden());
        enviar(post("/api/usuarios/cajeros"), cajero, cajeroJson("x", "clave-1234")).andExpect(status().isForbidden());
        enviar(put("/api/usuarios/" + UUID.randomUUID() + "/password"), cajero, "{\"nueva\":\"otra-clave-123\"}")
                .andExpect(status().isForbidden());
    }
}
