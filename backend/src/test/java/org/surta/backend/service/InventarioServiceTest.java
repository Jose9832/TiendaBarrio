package org.surta.backend.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.surta.backend.domain.*;
import org.surta.backend.dto.request.*;
import org.surta.backend.dto.response.EntradaMercanciaResponse;
import org.surta.backend.dto.response.PedidoSugeridoResponse;
import org.surta.backend.dto.response.ProductoSinMovimientoResponse;
import org.surta.backend.exception.RecursoNoEncontradoException;
import org.surta.backend.exception.ReglaNegocioException;
import org.surta.backend.repository.MovimientoInventarioRepository;
import org.surta.backend.repository.ProductoRepository;
import org.surta.backend.support.IntegrationTest;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class InventarioServiceTest extends IntegrationTest {

    @Autowired InventarioService inventarioService;
    @Autowired ProveedorService proveedorService;
    @Autowired VentaService ventaService;
    @Autowired CajaService cajaService;
    @Autowired MovimientoInventarioRepository movimientos;
    @Autowired ProductoRepository productos;

    private Usuario dueno;

    @BeforeEach
    void datos() {
        dueno = usuario(Rol.DUENO);
    }

    private UUID proveedor(String nombre) {
        return proveedorService.crear(new ProveedorRequest(UUID.randomUUID(), nombre, "3001112233", null, true)).id();
    }

    /** Producto con mínimo y proveedor (null = sin proveedor). */
    private UUID producto(String nombre, long costo, String minimo, UUID proveedorId) {
        return productoService.crear(new ProductoRequest(UUID.randomUUID(), nombre, null, null, proveedorId,
                costo * 2, costo, new BigDecimal(minimo), UnidadMedida.UND, false, false)).id();
    }

    private EntradaMercanciaResponse entrada(UUID proveedorId, UUID productoId, String cantidad, long costo) {
        return inventarioService.registrarEntrada(dueno.getId(), new EntradaMercanciaRequest(UUID.randomUUID(),
                proveedorId, List.of(new EntradaMercanciaRequest.Item(productoId, new BigDecimal(cantidad), costo)), null));
    }

    /** Movimiento escrito directo, para simular ventas o compras de otros días. */
    private void movimiento(UUID productoId, TipoMovimiento tipo, String cantidad, long haceDias, String referencia) {
        movimientos.saveAndFlush(new MovimientoInventario(UUID.randomUUID(), productoId, null, dueno.getId(), tipo,
                new BigDecimal(cantidad), null, Instant.now().minus(Duration.ofDays(haceDias)), referencia, null));
    }

    private BigDecimal stock(UUID productoId) {
        return productoService.obtener(productoId).stock();
    }

    // --- Entrada de mercancía ---

    @Test
    void entrada_sube_el_stock_y_actualiza_el_costo() {
        UUID prov = proveedor("Distribuidora La 14");
        UUID arroz = producto("Arroz", 3_000, "5", prov);

        EntradaMercanciaResponse r = entrada(prov, arroz, "24", 3_200);

        assertEquals(0, new BigDecimal("24").compareTo(stock(arroz)));
        assertEquals(0, new BigDecimal("24").compareTo(r.items().getFirst().stock()));
        assertEquals("Arroz", r.items().getFirst().nombre());
        assertEquals(24 * 3_200, r.costoTotal());
        assertEquals(prov, r.proveedorId());
        assertEquals(3_200, productos.findById(arroz).orElseThrow().getCosto());
        assertEquals(6_000, productoService.obtener(arroz).precioVenta(), "el precio de venta no cambia con la entrada");
    }

    @Test
    void entrada_con_varios_items_y_reintento_idempotente() {
        UUID arroz = producto("Arroz", 3_000, "0", null);
        UUID panela = producto("Panela", 2_000, "0", null);
        var req = new EntradaMercanciaRequest(UUID.randomUUID(), null, List.of(
                new EntradaMercanciaRequest.Item(arroz, new BigDecimal("10"), 3_000),
                new EntradaMercanciaRequest.Item(panela, new BigDecimal("5"), 2_100)), "Factura 123");

        EntradaMercanciaResponse r1 = inventarioService.registrarEntrada(dueno.getId(), req);
        EntradaMercanciaResponse r2 = inventarioService.registrarEntrada(dueno.getId(), req);

        assertEquals(2, r1.items().size());
        assertEquals(30_000 + 10_500, r1.costoTotal());
        assertEquals(r1.costoTotal(), r2.costoTotal());
        assertEquals(0, new BigDecimal("10").compareTo(stock(arroz)), "el reintento no vuelve a sumar");
    }

    @Test
    void la_ganancia_de_ventas_nuevas_usa_el_costo_de_la_ultima_entrada() {
        UUID arroz = producto("Arroz", 3_000, "0", null);
        entrada(null, arroz, "10", 3_500);
        Usuario cajero = usuario(Rol.CAJERO);
        cajaService.abrir(cajero.getId(), new AbrirCajaRequest(0));
        UUID venta = ventaService.registrar(cajero.getId(), new VentaRequest(UUID.randomUUID(),
                List.of(new VentaRequest.Linea(arroz, BigDecimal.ONE, null, null)),
                List.of(new VentaRequest.PagoRequest(MedioPago.NEQUI, 6_000, null)), null, null)).id();

        MovimientoInventario mov = movimientos.findByReferencia("venta:" + venta).getFirst();
        assertEquals(3_500L, mov.getCostoUnitario());
    }

    @Test
    void entrada_con_proveedor_o_producto_inexistente_da_no_encontrado() {
        UUID arroz = producto("Arroz", 3_000, "0", null);
        assertThrows(RecursoNoEncontradoException.class, () -> entrada(UUID.randomUUID(), arroz, "1", 1));
        assertThrows(RecursoNoEncontradoException.class, () -> entrada(null, UUID.randomUUID(), "1", 1));
    }

    // --- Alertas ---

    @Test
    void alertas_muestra_lo_que_llego_al_minimo() {
        UUID poco = producto("Poco", 1_000, "5", null);
        UUID justo = producto("Justo", 1_000, "5", null);
        UUID sobra = producto("Sobra", 1_000, "5", null);
        entrada(null, poco, "2", 1_000);
        entrada(null, justo, "5", 1_000);
        entrada(null, sobra, "6", 1_000);

        List<UUID> alertas = inventarioService.alertas().stream().map(p -> p.id())
                .filter(id -> id.equals(poco) || id.equals(justo) || id.equals(sobra)).toList();
        assertEquals(List.of(justo, poco), alertas, "ordenadas por nombre, sin el que sobra");
    }

    // --- Sin movimiento ---

    @Test
    void sin_movimiento_muestra_lo_que_tiene_stock_y_no_se_vende() {
        UUID quieto = producto("Quieto", 2_000, "0", null);
        UUID nunca = producto("Nunca vendido", 1_000, "0", null);
        UUID vendeBien = producto("Se vende", 1_000, "0", null);
        UUID agotado = producto("Agotado", 1_000, "0", null);
        movimiento(quieto, TipoMovimiento.COMPRA, "10", 60, null);
        movimiento(quieto, TipoMovimiento.VENTA, "-1", 45, null);
        movimiento(nunca, TipoMovimiento.COMPRA, "3", 60, null);
        movimiento(vendeBien, TipoMovimiento.COMPRA, "10", 60, null);
        movimiento(vendeBien, TipoMovimiento.VENTA, "-1", 2, null);
        movimiento(agotado, TipoMovimiento.COMPRA, "1", 60, null);
        movimiento(agotado, TipoMovimiento.VENTA, "-1", 50, null);

        List<ProductoSinMovimientoResponse> lista = inventarioService.sinMovimiento(30).stream()
                .filter(p -> List.of(quieto, nunca, vendeBien, agotado).contains(p.productoId())).toList();

        assertEquals(List.of(quieto, nunca), lista.stream().map(ProductoSinMovimientoResponse::productoId).toList(),
                "primero el de más plata quieta");
        assertEquals(9 * 2_000, lista.get(0).costoInmovilizado());
        assertNotNull(lista.get(0).ultimaVenta());
        assertNull(lista.get(1).ultimaVenta());
    }

    @Test
    void sin_movimiento_con_dias_fuera_de_rango_se_rechaza() {
        assertThrows(ReglaNegocioException.class, () -> inventarioService.sinMovimiento(0));
        assertThrows(ReglaNegocioException.class, () -> inventarioService.sinMovimiento(366));
    }

    // --- Pedido sugerido ---

    @Test
    void pedido_sugerido_agrupa_por_proveedor_y_calcula_cantidad_y_costo() {
        UUID la14 = proveedor("Distribuidora La 14");
        UUID arroz = producto("Arroz", 3_000, "5", la14);   // stock 2 → pedir 8
        UUID sobra = producto("Aceite", 8_000, "2", la14);  // stock 10 → no se pide
        UUID huevos = producto("Huevos", 500, "30", null);  // stock 0, vendió 40 en la semana → pedir 40
        movimiento(arroz, TipoMovimiento.COMPRA, "2", 10, null);
        movimiento(sobra, TipoMovimiento.COMPRA, "10", 10, null);
        movimiento(huevos, TipoMovimiento.COMPRA, "40", 10, null);
        movimiento(huevos, TipoMovimiento.VENTA, "-40", 3, null);

        List<PedidoSugeridoResponse> pedido = inventarioService.pedidoSugerido(null).stream()
                .filter(p -> la14.equals(p.proveedorId()) || p.proveedorId() == null).toList();

        PedidoSugeridoResponse de14 = pedido.stream().filter(p -> la14.equals(p.proveedorId())).findFirst().orElseThrow();
        assertEquals("Distribuidora La 14", de14.proveedor());
        assertEquals("3001112233", de14.telefono());
        assertEquals(1, de14.items().size());
        assertEquals(new BigDecimal("8"), de14.items().getFirst().sugerido());
        assertEquals(8 * 3_000, de14.costoEstimado());

        PedidoSugeridoResponse sinProv = pedido.stream().filter(p -> p.proveedorId() == null).findFirst().orElseThrow();
        assertEquals("Sin proveedor", sinProv.proveedor());
        var huevosItem = sinProv.items().stream().filter(i -> i.productoId().equals(huevos)).findFirst().orElseThrow();
        assertEquals(0, new BigDecimal("40").compareTo(huevosItem.vendidoReciente()));
        assertEquals(new BigDecimal("60"), huevosItem.sugerido(), "objetivo = max(2×30, 40) = 60");
    }

    @Test
    void pedido_sugerido_descuenta_las_ventas_anuladas() {
        UUID huevos = producto("Huevos", 500, "5", null);
        movimiento(huevos, TipoMovimiento.VENTA, "-40", 2, "venta:x");
        movimiento(huevos, TipoMovimiento.AJUSTE, "40", 1, "anulacion:x");

        var item = inventarioService.pedidoSugerido(null).stream().flatMap(p -> p.items().stream())
                .filter(i -> i.productoId().equals(huevos)).findFirst().orElseThrow();
        assertEquals(0, BigDecimal.ZERO.compareTo(item.vendidoReciente()));
        assertEquals(new BigDecimal("10"), item.sugerido());
    }

    @Test
    void pedido_sugerido_filtrado_por_proveedor() {
        UUID la14 = proveedor("La 14");
        UUID otro = proveedor("Otro");
        producto("Arroz", 3_000, "5", la14);
        producto("Gaseosa", 2_000, "5", otro);

        List<PedidoSugeridoResponse> pedido = inventarioService.pedidoSugerido(la14);
        assertEquals(1, pedido.size());
        assertEquals(la14, pedido.getFirst().proveedorId());
    }

    // --- «Varios» (precio libre) no lleva inventario ---

    private UUID varios() {
        return productoService.crear(new ProductoRequest(UUID.randomUUID(), "Varios", null, null, null,
                0, 0, new BigDecimal("5"), UnidadMedida.UND, true, true)).id();
    }

    @Test
    void varios_no_sale_en_alertas_ni_en_pedido_sugerido() {
        UUID v = varios(); // mínimo 5 y stock 0: sería alerta si llevara inventario
        assertTrue(inventarioService.alertas().stream().noneMatch(p -> p.id().equals(v)));
        assertTrue(inventarioService.pedidoSugerido(null).stream().flatMap(p -> p.items().stream())
                .noneMatch(i -> i.productoId().equals(v)));
    }

    @Test
    void varios_no_admite_entrada_de_mercancia() {
        UUID v = varios();
        var e = assertThrows(ReglaNegocioException.class, () -> entrada(null, v, "1", 100));
        assertTrue(e.getMessage().contains("precio libre"));
    }
}
