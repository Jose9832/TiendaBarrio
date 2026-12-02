package org.surta.backend.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.surta.backend.domain.*;
import org.surta.backend.dto.request.AbrirCajaRequest;
import org.surta.backend.dto.request.AnularVentaRequest;
import org.surta.backend.dto.request.VentaRequest;
import org.surta.backend.dto.response.VentaResponse;
import org.surta.backend.exception.RecursoNoEncontradoException;
import org.surta.backend.exception.ReglaNegocioException;
import org.surta.backend.repository.ProductoRepository;
import org.surta.backend.repository.VentaRepository;
import org.surta.backend.support.IntegrationTest;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class VentaServiceTest extends IntegrationTest {

    @Autowired VentaService ventaService;
    @Autowired CajaService cajaService;
    @Autowired VentaRepository ventas;
    @Autowired ProductoRepository productos;

    private Usuario dueno;
    private Usuario cajero;
    private UUID gaseosa; // precio 2.530, costo 1.800

    @BeforeEach
    void datos() {
        dueno = usuario(Rol.DUENO);
        cajero = usuario(Rol.CAJERO);
        gaseosa = producto("Gaseosa 400", 2_530, 1_800);
    }

    private void abrirCaja() {
        cajaService.abrir(cajero.getId(), new AbrirCajaRequest(20_000));
    }

    private VentaResponse vender(String cantidad, VentaRequest.PagoRequest... pagos) {
        return ventaService.registrar(cajero.getId(), venta(UUID.randomUUID(), cantidad, pagos));
    }

    private VentaRequest venta(UUID id, String cantidad, VentaRequest.PagoRequest... pagos) {
        return new VentaRequest(id, List.of(new VentaRequest.Linea(gaseosa, new BigDecimal(cantidad))),
                List.of(pagos), null, null);
    }

    private static VentaRequest.PagoRequest efectivo(long monto, long recibido) {
        return new VentaRequest.PagoRequest(MedioPago.EFECTIVO, monto, recibido);
    }

    private static VentaRequest.PagoRequest pago(MedioPago medio, long monto) {
        return new VentaRequest.PagoRequest(medio, monto, null);
    }

    private BigDecimal stock() {
        return productoService.obtener(gaseosa).stock();
    }

    @Test
    void no_se_vende_sin_caja_abierta() {
        var e = assertThrows(ReglaNegocioException.class, () -> vender("1", efectivo(2_500, 2_500)));
        assertTrue(e.getMessage().contains("abrir la caja"));
    }

    @Test
    void redondea_a_50_hacia_abajo_y_calcula_el_cambio() {
        abrirCaja();
        // 2 × 2.530 = 5.060 → total 5.050
        VentaResponse v = vender("2", efectivo(5_050, 10_000));

        assertEquals(5_060, v.subtotal());
        assertEquals(-10, v.redondeo());
        assertEquals(5_050, v.total());
        assertEquals(4_950, v.cambio());
        assertEquals(EstadoVenta.COMPLETADA, v.estado());
    }

    @Test
    void cantidad_decimal_redondea_la_linea_al_peso() {
        abrirCaja();
        // 0,5 × 2.530 = 1.265 → total 1.250
        VentaResponse v = vender("0.5", pago(MedioPago.NEQUI, 1_250));
        assertEquals(1_265, v.subtotal());
        assertEquals(1_250, v.total());
    }

    @Test
    void baja_el_stock_aunque_quede_negativo() {
        abrirCaja();
        vender("2", efectivo(5_050, 5_050));
        assertEquals(0, new BigDecimal("-2").compareTo(stock()));
    }

    @Test
    void reintento_con_el_mismo_id_no_duplica_la_venta_ni_el_stock() {
        abrirCaja();
        UUID id = UUID.randomUUID();
        ventaService.registrar(cajero.getId(), venta(id, "2", efectivo(5_050, 5_050)));
        VentaResponse otra = ventaService.registrar(cajero.getId(), venta(id, "2", efectivo(5_050, 5_050)));

        assertEquals(id, otra.id());
        assertEquals(0, new BigDecimal("-2").compareTo(stock()));
    }

    @Test
    void pago_mixto_efectivo_y_nequi() {
        abrirCaja();
        VentaResponse v = vender("2", efectivo(3_000, 5_000), pago(MedioPago.NEQUI, 2_050));
        assertEquals(2, v.pagos().size());
        assertEquals(2_000, v.cambio());
    }

    @Test
    void pagos_que_no_cuadran_se_rechazan() {
        abrirCaja();
        var e = assertThrows(ReglaNegocioException.class, () -> vender("1", efectivo(1_000, 1_000)));
        assertTrue(e.getMessage().contains("no cuadran"));
    }

    @Test
    void efectivo_recibido_menor_al_monto_se_rechaza() {
        abrirCaja();
        assertThrows(ReglaNegocioException.class, () -> vender("1", efectivo(2_500, 2_000)));
    }

    @Test
    void fiado_sin_elegir_vecino_se_rechaza() {
        abrirCaja();
        var e = assertThrows(ReglaNegocioException.class, () -> vender("1", pago(MedioPago.FIADO, 2_500)));
        assertTrue(e.getMessage().contains("vecino"));
    }

    @Test
    void producto_inactivo_o_inexistente_no_se_vende() {
        abrirCaja();
        Producto p = productos.findById(gaseosa).orElseThrow();
        p.setActivo(false);
        productos.saveAndFlush(p);
        assertThrows(RecursoNoEncontradoException.class, () -> vender("1", efectivo(2_500, 2_500)));
    }

    @Test
    void el_detalle_guarda_precio_y_costo_del_momento() {
        abrirCaja();
        UUID id = vender("1", efectivo(2_500, 2_500)).id();
        productoService.actualizar(gaseosa, productoRequest(gaseosa, "Gaseosa 400", 3_000, 2_400));

        assertEquals(2_530, ventaService.obtener(id).detalles().getFirst().precioUnitario());
        assertEquals(1_800, ventas.findById(id).orElseThrow().getDetalles().getFirst().getCostoUnitario());
    }

    @Test
    void obtener_venta_inexistente_da_no_encontrado() {
        assertThrows(RecursoNoEncontradoException.class, () -> ventaService.obtener(UUID.randomUUID()));
    }

    @Test
    void solo_el_dueno_anula_con_motivo_y_el_stock_vuelve() {
        abrirCaja();
        UUID id = vender("1", pago(MedioPago.NEQUI, 2_500)).id();
        var motivo = new AnularVentaRequest("Se equivocó de producto");

        assertThrows(ReglaNegocioException.class, () -> ventaService.anular(cajero.getId(), id, motivo));

        VentaResponse anulada = ventaService.anular(dueno.getId(), id, motivo);
        assertEquals(EstadoVenta.ANULADA, anulada.estado());
        assertEquals("Se equivocó de producto", anulada.motivoAnulacion());
        assertEquals(0, BigDecimal.ZERO.compareTo(stock()));
    }

    @Test
    void no_se_anula_dos_veces() {
        abrirCaja();
        UUID id = vender("1", pago(MedioPago.NEQUI, 2_500)).id();
        var motivo = new AnularVentaRequest("Error");
        ventaService.anular(dueno.getId(), id, motivo);
        assertThrows(ReglaNegocioException.class, () -> ventaService.anular(dueno.getId(), id, motivo));
    }
}
