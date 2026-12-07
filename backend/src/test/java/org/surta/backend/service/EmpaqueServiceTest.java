package org.surta.backend.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.surta.backend.domain.*;
import org.surta.backend.dto.request.*;
import org.surta.backend.dto.response.VentaResponse;
import org.surta.backend.exception.ReglaNegocioException;
import org.surta.backend.support.IntegrationTest;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Venta por empaque y menudeo: el stock siempre va en unidades. */
class EmpaqueServiceTest extends IntegrationTest {

    @Autowired VentaService ventaService;
    @Autowired CajaService cajaService;
    @Autowired InventarioService inventarioService;
    @Autowired org.surta.backend.repository.VentaRepository ventas;

    private Usuario dueno;
    private Usuario cajero;
    private UUID huevo; // 600 la unidad, cubeta de 30 a 16.500, costo 450 la unidad

    @BeforeEach
    void datos() {
        dueno = usuario(Rol.DUENO);
        cajero = usuario(Rol.CAJERO);
        huevo = productoService.crear(huevoRequest(UUID.randomUUID(), "7701234567890")).id();
        cajaService.abrir(cajero.getId(), new AbrirCajaRequest(20_000));
        // 2 cubetas = 60 huevos, a 13.500 la cubeta (450 c/u)
        inventarioService.registrarEntrada(dueno.getId(), new EntradaMercanciaRequest(UUID.randomUUID(), null,
                List.of(new EntradaMercanciaRequest.Item(huevo, new BigDecimal("2"), 13_500, true)), null));
    }

    private static ProductoRequest huevoRequest(UUID id, String codigo) {
        return new ProductoRequest(id, "Huevo AA", null, null, null, 600, 450, BigDecimal.TEN, UnidadMedida.UND,
                true, false, codigo, true, "Cubeta", 30, 16_500L);
    }

    private VentaResponse vender(String cantidad, ModalidadVenta modalidad, long total) {
        return ventaService.registrar(cajero.getId(), new VentaRequest(UUID.randomUUID(),
                List.of(new VentaRequest.Linea(huevo, new BigDecimal(cantidad), null, null, modalidad)),
                List.of(new VentaRequest.PagoRequest(MedioPago.NEQUI, total, null)), null, null));
    }

    private BigDecimal stock() {
        return productoService.obtener(huevo).stock();
    }

    @Test
    void la_entrada_por_empaque_suma_unidades_y_deja_el_costo_por_unidad() {
        assertEquals(0, new BigDecimal("60").compareTo(stock()));
        var ficha = productoService.fichas().stream().filter(f -> f.id().equals(huevo)).findFirst().orElseThrow();
        assertEquals(450, ficha.costo());
        assertTrue(ficha.permiteMenudeo());
        assertEquals("Cubeta", ficha.nombreEmpaque());
        assertEquals(30, ficha.unidadesPorEmpaque());
        assertEquals(16_500L, ficha.precioEmpaque());
    }

    @Test
    void vender_suelto_cobra_precio_por_unidad_y_descuenta_una_por_una() {
        VentaResponse r = vender("2", ModalidadVenta.UNIDAD, 1_200);
        assertEquals(1_200, r.total());
        assertEquals(ModalidadVenta.UNIDAD, r.detalles().getFirst().modalidad());
        assertEquals(0, new BigDecimal("58").compareTo(stock()));
    }

    @Test
    void sin_modalidad_se_vende_suelto() {
        vender("1", null, 600);
        assertEquals(0, new BigDecimal("59").compareTo(stock()));
    }

    @Test
    void vender_un_empaque_cobra_su_precio_y_descuenta_todas_sus_unidades() {
        VentaResponse r = vender("1", ModalidadVenta.EMPAQUE, 16_500);

        var d = r.detalles().getFirst();
        assertEquals(16_500, d.precioUnitario());
        assertEquals(ModalidadVenta.EMPAQUE, d.modalidad());
        assertEquals(30, d.unidadesPorEmpaque());
        assertEquals("Cubeta", d.nombreEmpaque());
        assertEquals(0, new BigDecimal("30").compareTo(stock()));
    }

    @Test
    void anular_un_empaque_devuelve_todas_sus_unidades() {
        UUID id = vender("1", ModalidadVenta.EMPAQUE, 16_500).id();
        ventaService.anular(dueno.getId(), id, new AnularVentaRequest("Se devolvió"));
        assertEquals(0, new BigDecimal("60").compareTo(stock()));
    }

    @Test
    void empaque_en_cantidad_partida_se_rechaza() {
        var e = assertThrows(ReglaNegocioException.class, () -> vender("1.5", ModalidadVenta.EMPAQUE, 24_750));
        assertTrue(e.getMessage().contains("entera"));
    }

    @Test
    void producto_sin_empaque_no_se_vende_por_empaque() {
        UUID pan = producto("Pan", 500, 300);
        var e = assertThrows(ReglaNegocioException.class, () -> ventaService.registrar(cajero.getId(),
                new VentaRequest(UUID.randomUUID(),
                        List.of(new VentaRequest.Linea(pan, BigDecimal.ONE, null, null, ModalidadVenta.EMPAQUE)),
                        List.of(new VentaRequest.PagoRequest(MedioPago.NEQUI, 500, null)), null, null)));
        assertTrue(e.getMessage().contains("no se vende por empaque"));
    }

    @Test
    void menudeo_sin_datos_del_empaque_se_rechaza() {
        var r = new ProductoRequest(UUID.randomUUID(), "Moñas", null, null, null, 200, 100, BigDecimal.ZERO,
                UnidadMedida.UND, false, false, null, true, null, 12, 2_000L);
        var e = assertThrows(ReglaNegocioException.class, () -> productoService.crear(r));
        assertTrue(e.getMessage().contains("nombre del empaque"));
    }

    @Test
    void menudeo_solo_para_productos_por_unidad() {
        var r = new ProductoRequest(UUID.randomUUID(), "Queso", null, null, null, 9_000, 7_000, BigDecimal.ZERO,
                UnidadMedida.LB, false, false, null, true, "Bloque", 5, 40_000L);
        assertThrows(ReglaNegocioException.class, () -> productoService.crear(r));
    }

    @Test
    void codigo_de_barras_repetido_se_rechaza_y_la_busqueda_lo_encuentra() {
        var e = assertThrows(ReglaNegocioException.class,
                () -> productoService.crear(huevoRequest(UUID.randomUUID(), "7701234567890")));
        assertTrue(e.getMessage().contains("Huevo AA"));
        assertEquals(huevo, productoService.buscar("7701234567890").getFirst().id());
    }

    @Test
    void conserva_el_importe_de_una_compra_por_empaque_aunque_el_costo_unitario_se_redondee() {
        var compra = new EntradaMercanciaRequest(UUID.randomUUID(), null,
                List.of(new EntradaMercanciaRequest.Item(huevo, BigDecimal.ONE, 10_000, true)), null);
        var registrada = inventarioService.registrarEntrada(dueno.getId(), compra);
        assertEquals(10_000, registrada.costoTotal());
        assertEquals(333, registrada.items().getFirst().costoUnitario());

        UUID id = vender("1", ModalidadVenta.EMPAQUE, 16_500).id();
        var detalle = ventas.findById(id).orElseThrow().getDetalles().getFirst();
        assertEquals(10_000, detalle.getCostoUnitario());

        inventarioService.registrarEntrada(dueno.getId(), new EntradaMercanciaRequest(UUID.randomUUID(), null,
                List.of(new EntradaMercanciaRequest.Item(huevo, BigDecimal.ONE, 400)), null));
        assertEquals(10_000, inventarioService.registrarEntrada(dueno.getId(), compra).costoTotal());
        var segundaVenta = ventas.findById(vender("1", ModalidadVenta.EMPAQUE, 16_500).id()).orElseThrow();
        assertEquals(12_000, segundaVenta.getDetalles().getFirst().getCostoUnitario());
    }

    @Test
    void la_ganancia_del_empaque_usa_el_costo_de_todas_sus_unidades() {
        UUID id = vender("1", ModalidadVenta.EMPAQUE, 16_500).id();
        var detalle = ventas.findById(id).orElseThrow().getDetalles().getFirst();
        assertEquals(450L * 30, detalle.getCostoUnitario());
    }
}
