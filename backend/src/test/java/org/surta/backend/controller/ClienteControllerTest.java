package org.surta.backend.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.surta.backend.domain.Rol;
import org.surta.backend.domain.Usuario;
import org.surta.backend.support.ApiTest;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Fiado por HTTP: vecinos, venta fiada con autorización del dueño, abonos e historial. */
class ClienteControllerTest extends ApiTest {

    private Usuario duenoUsuario;
    private String duenoConClave;
    private UUID arroz; // precio 10.000

    @BeforeEach
    void datos() throws Exception {
        duenoUsuario = usuario(Rol.DUENO);
        duenoConClave = duenoUsuario.getUsername();
        arroz = producto("Arroz", 10_000, 7_000);
    }

    private static String cliente(UUID id, long limite) {
        return """
                {"id":"%s","nombre":"Carlos","apodo":"el del taller","telefono":"3001234567",
                 "limiteFiado":%d,"bloqueado":false}""".formatted(id, limite);
    }

    private UUID crearCliente(long limite) throws Exception {
        UUID id = UUID.randomUUID();
        enviar(post("/api/clientes"), dueno, cliente(id, limite)).andExpect(status().isCreated());
        return id;
    }

    private String ventaFiada(UUID cliente, int unidades, String autorizacion) {
        return """
                {"id":"%s","lineas":[{"productoId":"%s","cantidad":%d}],
                 "pagos":[{"medio":"FIADO","monto":%d}],"clienteId":"%s"%s}"""
                .formatted(UUID.randomUUID(), arroz, unidades, unidades * 10_000, cliente,
                        autorizacion == null ? "" : ",\"autorizacion\":" + autorizacion);
    }

    private void abrirCaja() throws Exception {
        enviar(post("/api/caja/abrir"), cajero, "{\"base\":0}").andExpect(status().isCreated());
    }

    @Test
    void dueno_crea_y_edita_vecinos_y_el_cajero_no() throws Exception {
        UUID id = UUID.randomUUID();
        enviar(post("/api/clientes"), dueno, cliente(id, 30_000))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.saldo").value(0))
                .andExpect(jsonPath("$.disponible").value(30_000));
        enviar(put("/api/clientes/" + id), dueno, cliente(id, 50_000))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.limiteFiado").value(50_000));

        enviar(post("/api/clientes"), cajero, cliente(UUID.randomUUID(), 1)).andExpect(status().isForbidden());
        enviar(put("/api/clientes/" + id), cajero, cliente(id, 999_999)).andExpect(status().isForbidden());
    }

    @Test
    void cajero_consulta_y_busca_vecinos() throws Exception {
        UUID id = crearCliente(30_000);
        enviar(get("/api/clientes/" + id), cajero).andExpect(status().isOk());
        enviar(get("/api/clientes").param("q", "taller"), cajero)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '%s')]".formatted(id)).exists());
    }

    @Test
    void fiado_que_pasa_el_limite_pide_la_clave_del_dueno_y_con_ella_se_vende() throws Exception {
        UUID carlos = crearCliente(30_000);
        abrirCaja();

        enviar(post("/api/ventas"), cajero, ventaFiada(carlos, 4, null))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.requiereAutorizacion").value(true));

        String clave = "{\"username\":\"%s\",\"password\":\"%s\"}".formatted(duenoConClave, CLAVE);
        enviar(post("/api/ventas"), cajero, ventaFiada(carlos, 4, clave))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.clienteId").value(carlos.toString()));

        enviar(get("/api/clientes/" + carlos), cajero)
                .andExpect(jsonPath("$.saldo").value(40_000))
                .andExpect(jsonPath("$.disponible").value(0));
    }

    @Test
    void abono_e_historial() throws Exception {
        UUID carlos = crearCliente(30_000);
        abrirCaja();
        enviar(post("/api/ventas"), cajero, ventaFiada(carlos, 2, null)).andExpect(status().isCreated());

        enviar(post("/api/clientes/" + carlos + "/abonos"), cajero,
                "{\"id\":\"%s\",\"monto\":5000,\"medio\":\"EFECTIVO\"}".formatted(UUID.randomUUID()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("ABONO"))
                .andExpect(jsonPath("$.medio").value("EFECTIVO"));

        enviar(get("/api/clientes/" + carlos + "/movimientos"), cajero)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].tipo").value("ABONO"))
                .andExpect(jsonPath("$[1].tipo").value("CARGO"));
        enviar(get("/api/clientes/" + carlos), cajero).andExpect(jsonPath("$.saldo").value(15_000));
    }

    @Test
    void abono_invalido_responde_400() throws Exception {
        UUID carlos = crearCliente(30_000);
        enviar(post("/api/clientes/" + carlos + "/abonos"), cajero, "{\"monto\":0}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.id").exists())
                .andExpect(jsonPath("$.errores.monto").exists())
                .andExpect(jsonPath("$.errores.medio").exists());
    }

    @Test
    void atrasados_responde_lista() throws Exception {
        enviar(get("/api/clientes/atrasados"), cajero).andExpect(status().isOk());
    }

    @Test
    void vecino_inexistente_responde_404() throws Exception {
        enviar(get("/api/clientes/" + UUID.randomUUID()), cajero).andExpect(status().isNotFound());
        enviar(get("/api/clientes/" + UUID.randomUUID() + "/movimientos"), cajero).andExpect(status().isNotFound());
    }

    @Test
    void cliente_invalido_responde_400() throws Exception {
        enviar(post("/api/clientes"), dueno, """
                {"nombre":"","limiteFiado":-1,"bloqueado":false}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.id").exists())
                .andExpect(jsonPath("$.errores.nombre").exists())
                .andExpect(jsonPath("$.errores.limiteFiado").exists());
    }

    @Test
    void venta_en_efectivo_a_nombre_de_un_cliente_queda_en_su_historial() throws Exception {
        UUID carlos = crearCliente(0);
        abrirCaja();
        String venta = """
                {"id":"%s","lineas":[{"productoId":"%s","cantidad":2}],
                 "pagos":[{"medio":"EFECTIVO","monto":20000,"recibido":20000}],"clienteId":"%s"}""";
        enviar(post("/api/ventas"), cajero, venta.formatted(UUID.randomUUID(), arroz, carlos))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.clienteId").value(carlos.toString()));

        enviar(get("/api/clientes/" + carlos + "/compras"), cajero)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numeroCompras").value(1))
                .andExpect(jsonPath("$.totalGastado").value(20_000))
                .andExpect(jsonPath("$.ventas.length()").value(1));
        // Pagó en efectivo: no queda debiendo.
        enviar(get("/api/clientes/" + carlos), cajero).andExpect(jsonPath("$.saldo").value(0));
        enviar(get("/api/clientes/todos"), cajero)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '%s')]".formatted(carlos)).exists());
    }

    @Test
    void venta_con_cliente_que_no_existe_responde_404() throws Exception {
        abrirCaja();
        String venta = """
                {"id":"%s","lineas":[{"productoId":"%s","cantidad":1}],
                 "pagos":[{"medio":"EFECTIVO","monto":10000}],"clienteId":"%s"}""";
        enviar(post("/api/ventas"), cajero, venta.formatted(UUID.randomUUID(), arroz, UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }
}
