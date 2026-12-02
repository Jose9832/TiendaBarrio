package org.surta.backend.controller;

import org.junit.jupiter.api.Test;
import org.surta.backend.support.ApiTest;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProveedorControllerTest extends ApiTest {

    private static String proveedor(UUID id, String telefono) {
        return "{\"id\":\"%s\",\"nombre\":\"La 14\",\"telefono\":\"%s\",\"activo\":true}".formatted(id, telefono);
    }

    @Test
    void dueno_crea_edita_y_lista() throws Exception {
        UUID id = UUID.randomUUID();
        enviar(post("/api/proveedores"), dueno, proveedor(id, "3001112233"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("La 14"));
        enviar(put("/api/proveedores/" + id), dueno, proveedor(id, "3009998877"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.telefono").value("3009998877"));
        enviar(get("/api/proveedores"), dueno)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '%s')]".formatted(id)).exists());
    }

    @Test
    void cajero_no_gestiona_proveedores() throws Exception {
        enviar(get("/api/proveedores"), cajero).andExpect(status().isForbidden());
        enviar(post("/api/proveedores"), cajero, proveedor(UUID.randomUUID(), "1")).andExpect(status().isForbidden());
    }

    @Test
    void id_distinto_responde_422_y_datos_invalidos_400() throws Exception {
        UUID id = UUID.randomUUID();
        enviar(post("/api/proveedores"), dueno, proveedor(id, "1")).andExpect(status().isCreated());
        enviar(put("/api/proveedores/" + id), dueno, proveedor(UUID.randomUUID(), "1"))
                .andExpect(status().isUnprocessableContent());
        enviar(post("/api/proveedores"), dueno, "{\"nombre\":\"\",\"activo\":true}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.nombre").exists());
    }
}
