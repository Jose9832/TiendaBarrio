package org.surta.backend.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.surta.backend.support.ApiTest;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Punta a punta por HTTP: abrir caja → vender en efectivo → stock baja → anular. */
class VentaControllerTest extends ApiTest {

    private UUID pan; // precio 500

    @BeforeEach
    void datos() {
        pan = producto("Pan", 500, 300);
    }

    private String venta(UUID id) {
        return """
                {"id":"%s","lineas":[{"productoId":"%s","cantidad":3}],
                 "pagos":[{"medio":"EFECTIVO","monto":1500,"recibido":2000}]}""".formatted(id, pan);
    }

    private void abrirCaja() throws Exception {
        enviar(post("/api/caja/abrir"), cajero, "{\"base\":10000}").andExpect(status().isCreated());
    }

    @Test
    void vender_sin_caja_responde_422() throws Exception {
        enviar(post("/api/ventas"), cajero, venta(UUID.randomUUID()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("No se puede vender sin abrir la caja"));
    }

    @Test
    void venta_en_efectivo_devuelve_total_y_cambio_y_baja_stock() throws Exception {
        abrirCaja();
        UUID id = UUID.randomUUID();
        enviar(post("/api/ventas"), cajero, venta(id))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.total").value(1500))
                .andExpect(jsonPath("$.cambio").value(500))
                .andExpect(jsonPath("$.detalles[0].precioUnitario").value(500))
                .andExpect(jsonPath("$.detalles[0].costoUnitario").doesNotExist());

        enviar(get("/api/ventas/" + id), cajero)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("COMPLETADA"));
        enviar(get("/api/productos/" + pan), cajero).andExpect(jsonPath("$.stock").value(-3));
    }

    @Test
    void venta_invalida_responde_400_con_los_campos() throws Exception {
        enviar(post("/api/ventas"), cajero, "{\"lineas\":[],\"pagos\":[]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.id").exists())
                .andExpect(jsonPath("$.errores.lineas").exists())
                .andExpect(jsonPath("$.errores.pagos").exists());
    }

    @Test
    void solo_el_dueno_anula() throws Exception {
        abrirCaja();
        UUID id = UUID.randomUUID();
        enviar(post("/api/ventas"), cajero, venta(id)).andExpect(status().isCreated());

        enviar(post("/api/ventas/" + id + "/anular"), cajero, "{\"motivo\":\"Error\"}")
                .andExpect(status().isForbidden());
        enviar(post("/api/ventas/" + id + "/anular"), dueno, "{\"motivo\":\"Error\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ANULADA"));
        enviar(get("/api/productos/" + pan), cajero).andExpect(jsonPath("$.stock").value(0));
    }

    @Test
    void anular_sin_motivo_responde_400() throws Exception {
        enviar(post("/api/ventas/" + UUID.randomUUID() + "/anular"), dueno, "{\"motivo\":\"\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void venta_inexistente_responde_404() throws Exception {
        enviar(get("/api/ventas/" + UUID.randomUUID()), cajero).andExpect(status().isNotFound());
    }

    @Test
    void ventas_del_dia_incluyen_la_nueva_con_quien_la_hizo() throws Exception {
        abrirCaja();
        UUID id = UUID.randomUUID();
        enviar(post("/api/ventas"), cajero, venta(id)).andExpect(status().isCreated());

        String hoy = java.time.LocalDate.now(java.time.ZoneId.of("America/Bogota")).toString();
        enviar(get("/api/ventas").param("fecha", hoy), cajero)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '%s')].total".formatted(id)).value(1500))
                .andExpect(jsonPath("$[?(@.id == '%s')].usuarioId".formatted(id)).exists());
        enviar(get("/api/ventas").param("fecha", "2020-01-01"), cajero)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
