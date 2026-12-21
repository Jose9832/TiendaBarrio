package org.surta.backend.controller;

import org.junit.jupiter.api.Test;
import org.surta.backend.support.ApiTest;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BodegaControllerTest extends ApiTest {

    private static String movimiento(UUID id, UUID productoId, int cantidad) {
        return """
                {"id":"%s","items":[{"productoId":"%s","cantidad":%d}],"nota":"camión"}""".formatted(id, productoId, cantidad);
    }

    private static String ajuste(UUID productoId, int real) {
        return """
                {"id":"%s","productoId":"%s","stockReal":%d}""".formatted(UUID.randomUUID(), productoId, real);
    }

    @Test
    void entrada_sube_la_bodega_y_no_toca_la_tienda() throws Exception {
        UUID pan = producto("Pan", 500, 300);
        enviar(post("/api/bodega/entradas"), dueno, movimiento(UUID.randomUUID(), pan, 40))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].stockBodega").value(40))
                .andExpect(jsonPath("$[0].stockTienda").value(0));
        enviar(get("/api/productos/" + pan), cajero).andExpect(jsonPath("$.stock").value(0));
    }

    @Test
    void entrada_repetida_con_el_mismo_id_no_duplica() throws Exception {
        UUID pan = producto("Pan", 500, 300);
        String cuerpo = movimiento(UUID.randomUUID(), pan, 10);
        enviar(post("/api/bodega/entradas"), dueno, cuerpo).andExpect(status().isCreated());
        enviar(post("/api/bodega/entradas"), dueno, cuerpo)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].stockBodega").value(10));
    }

    @Test
    void traslado_pasa_de_bodega_a_tienda() throws Exception {
        UUID pan = producto("Pan", 500, 300);
        enviar(post("/api/bodega/entradas"), dueno, movimiento(UUID.randomUUID(), pan, 40)).andExpect(status().isCreated());

        enviar(post("/api/bodega/traslados"), dueno, movimiento(UUID.randomUUID(), pan, 15))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].stockBodega").value(25))
                .andExpect(jsonPath("$[0].stockTienda").value(15));
        enviar(get("/api/productos/" + pan), cajero).andExpect(jsonPath("$.stock").value(15));
    }

    @Test
    void traslado_repetido_con_el_mismo_id_no_duplica() throws Exception {
        UUID pan = producto("Pan", 500, 300);
        enviar(post("/api/bodega/entradas"), dueno, movimiento(UUID.randomUUID(), pan, 40)).andExpect(status().isCreated());
        String cuerpo = movimiento(UUID.randomUUID(), pan, 15);
        enviar(post("/api/bodega/traslados"), dueno, cuerpo).andExpect(status().isCreated());
        enviar(post("/api/bodega/traslados"), dueno, cuerpo)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].stockBodega").value(25))
                .andExpect(jsonPath("$[0].stockTienda").value(15));
    }

    @Test
    void traslado_de_mas_de_lo_que_hay_en_bodega_responde_422_y_no_cambia_nada() throws Exception {
        UUID pan = producto("Pan", 500, 300);
        enviar(post("/api/bodega/entradas"), dueno, movimiento(UUID.randomUUID(), pan, 5)).andExpect(status().isCreated());
        enviar(post("/api/bodega/traslados"), dueno, movimiento(UUID.randomUUID(), pan, 6))
                .andExpect(status().isUnprocessableContent());
        enviar(get("/api/productos/" + pan), cajero).andExpect(jsonPath("$.stock").value(0));
    }

    @Test
    void traslado_con_el_producto_repetido_valida_la_suma_contra_la_bodega() throws Exception {
        UUID pan = producto("Pan", 500, 300);
        enviar(post("/api/bodega/entradas"), dueno, movimiento(UUID.randomUUID(), pan, 5)).andExpect(status().isCreated());
        enviar(post("/api/bodega/traslados"), dueno, """
                {"id":"%s","items":[{"productoId":"%s","cantidad":3},{"productoId":"%s","cantidad":3}]}"""
                .formatted(UUID.randomUUID(), pan, pan))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void ajuste_fija_el_stock_al_conteo() throws Exception {
        UUID pan = producto("Pan", 500, 300);
        enviar(post("/api/bodega/entradas"), dueno, movimiento(UUID.randomUUID(), pan, 10)).andExpect(status().isCreated());
        enviar(post("/api/bodega/ajustes"), dueno, ajuste(pan, 7))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stockBodega").value(7));
        enviar(post("/api/bodega/ajustes"), dueno, ajuste(pan, 12))
                .andExpect(jsonPath("$.stockBodega").value(12));
    }

    @Test
    void cajero_ve_la_bodega_sin_costos_pero_no_la_modifica() throws Exception {
        UUID pan = producto("Pan", 500, 300);
        enviar(get("/api/bodega"), cajero)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.productoId == '%s')]".formatted(pan)).exists())
                .andExpect(jsonPath("$[0].costo").doesNotExist());
        enviar(post("/api/bodega/entradas"), cajero, movimiento(UUID.randomUUID(), pan, 1)).andExpect(status().isForbidden());
        enviar(post("/api/bodega/traslados"), cajero, movimiento(UUID.randomUUID(), pan, 1)).andExpect(status().isForbidden());
        enviar(post("/api/bodega/ajustes"), cajero, ajuste(pan, 1)).andExpect(status().isForbidden());
    }

    @Test
    void producto_eliminado_ya_no_aparece_ni_acepta_movimientos() throws Exception {
        UUID pan = producto("Pan", 500, 300);
        productoService.eliminar(pan);
        enviar(get("/api/bodega"), cajero).andExpect(jsonPath("$[?(@.productoId == '%s')]".formatted(pan)).doesNotExist());
        enviar(post("/api/bodega/entradas"), dueno, movimiento(UUID.randomUUID(), pan, 1)).andExpect(status().isNotFound());
    }

    @Test
    void sin_token_responde_401() throws Exception {
        enviar(get("/api/bodega"), null).andExpect(status().isUnauthorized());
    }
}
