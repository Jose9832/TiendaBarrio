package org.surta.backend.controller;

import org.junit.jupiter.api.Test;
import org.surta.backend.support.ApiTest;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class InventarioControllerTest extends ApiTest {

    private static String entrada(UUID productoId, int cantidad, long costo) {
        return """
                {"id":"%s","items":[{"productoId":"%s","cantidad":%d,"costoUnitario":%d}],"nota":"Factura 1"}"""
                .formatted(UUID.randomUUID(), productoId, cantidad, costo);
    }

    @Test
    void dueno_registra_entrada_y_sube_el_stock() throws Exception {
        UUID pan = producto("Pan", 500, 300);
        enviar(post("/api/inventario/entradas"), dueno, entrada(pan, 20, 320))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.items[0].stock").value(20))
                .andExpect(jsonPath("$.costoTotal").value(6400));
        enviar(get("/api/productos/" + pan), cajero).andExpect(jsonPath("$.stock").value(20));
    }

    @Test
    void cajero_no_registra_entradas_ni_ve_costos_de_inventario() throws Exception {
        UUID pan = producto("Pan", 500, 300);
        enviar(post("/api/inventario/entradas"), cajero, entrada(pan, 1, 1)).andExpect(status().isForbidden());
        enviar(get("/api/inventario/sin-movimiento"), cajero).andExpect(status().isForbidden());
        enviar(get("/api/inventario/pedido-sugerido"), cajero).andExpect(status().isForbidden());
    }

    @Test
    void cajero_ve_las_alertas() throws Exception {
        UUID pan = producto("Pan", 500, 300); // mínimo 1, stock 0 → se está acabando
        enviar(get("/api/inventario/alertas"), cajero)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '%s')]".formatted(pan)).exists());
    }

    @Test
    void dueno_consulta_sin_movimiento_y_pedido_sugerido() throws Exception {
        enviar(get("/api/inventario/sin-movimiento").param("dias", "15"), dueno).andExpect(status().isOk());
        enviar(get("/api/inventario/pedido-sugerido"), dueno).andExpect(status().isOk());
    }

    @Test
    void dias_invalidos_responden_422_o_400() throws Exception {
        enviar(get("/api/inventario/sin-movimiento").param("dias", "0"), dueno)
                .andExpect(status().isUnprocessableContent());
        enviar(get("/api/inventario/sin-movimiento").param("dias", "muchos"), dueno)
                .andExpect(status().isBadRequest());
    }

    @Test
    void entrada_invalida_responde_400() throws Exception {
        enviar(post("/api/inventario/entradas"), dueno, "{\"items\":[]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.id").exists())
                .andExpect(jsonPath("$.errores.items").exists());
    }
}
