package org.surta.backend;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;
import org.surta.backend.domain.*;
import org.surta.backend.repository.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Levanta PostgreSQL real, aplica las migraciones de Flyway y comprueba que las
 * entidades coinciden con el esquema (ddl-auto=validate) y que las consultas
 * calculadas (stock, saldo, efectivo) dan los números correctos.
 * Cada prueba corre en una transacción que se deshace al terminar.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class RepositoriosIntegrationTest {

    @Autowired UsuarioRepository usuarios;
    @Autowired ProductoRepository productos;
    @Autowired MovimientoInventarioRepository movimientosInventario;
    @Autowired ClienteRepository clientes;
    @Autowired MovimientoFiadoRepository movimientosFiado;
    @Autowired TurnoCajaRepository turnos;
    @Autowired SalidaCajaRepository salidas;
    @Autowired VentaRepository ventas;

    private Usuario dueno;
    private Producto cerveza;

    @BeforeEach
    void datosBase() {
        dueno = new Usuario();
        dueno.setId(UUID.randomUUID());
        dueno.setNombre("Dueño de prueba");
        dueno.setUsername("dueno-" + dueno.getId());
        dueno.setPasswordHash("hash");
        dueno.setRol(Rol.DUENO);
        usuarios.saveAndFlush(dueno);

        cerveza = new Producto();
        cerveza.setId(UUID.randomUUID());
        cerveza.setNombre("Cerveza");
        cerveza.setAlias("pola, birra");
        cerveza.setPrecioVenta(3500);
        cerveza.setCosto(2600);
        cerveza.setFavorito(true);
        productos.saveAndFlush(cerveza);
    }

    private TurnoCaja abrirTurno(long base) {
        TurnoCaja t = new TurnoCaja();
        t.setId(UUID.randomUUID());
        t.setUsuarioId(dueno.getId());
        t.setAbiertoEn(Instant.now());
        t.setBase(base);
        return turnos.saveAndFlush(t);
    }

    private Cliente nuevoCliente(String nombre, long limite) {
        Cliente c = new Cliente();
        c.setId(UUID.randomUUID());
        c.setNombre(nombre);
        c.setApodo("el del taller");
        c.setLimiteFiado(limite);
        return clientes.saveAndFlush(c);
    }

    @Test
    void producto_se_guarda_se_busca_por_alias_y_aparece_en_favoritos() {
        assertEquals(1, productos.buscar("POLA").size());
        assertTrue(productos.findByFavoritoTrueAndActivoTrueOrderByNombre()
                .stream().anyMatch(p -> p.getId().equals(cerveza.getId())));
    }

    @Test
    void bloqueo_pesimista_devuelve_el_producto() {
        assertTrue(productos.findByIdForUpdate(cerveza.getId()).isPresent());
    }

    @Test
    void stock_se_calcula_sumando_movimientos_y_puede_quedar_negativo() {
        UUID id = cerveza.getId();
        assertEquals(0, BigDecimal.ZERO.compareTo(movimientosInventario.stockActual(id)));

        movimientosInventario.saveAndFlush(mov(id, TipoMovimiento.COMPRA, "24"));
        movimientosInventario.saveAndFlush(mov(id, TipoMovimiento.VENTA, "-2"));
        movimientosInventario.saveAndFlush(mov(id, TipoMovimiento.MERMA, "-1.5"));
        assertEquals(0, new BigDecimal("20.5").compareTo(movimientosInventario.stockActual(id)));

        movimientosInventario.saveAndFlush(mov(id, TipoMovimiento.VENTA, "-30"));
        assertEquals(-1, movimientosInventario.stockActual(id).signum(), "vender sin stock debe permitirse");
    }

    private MovimientoInventario mov(UUID productoId, TipoMovimiento tipo, String cantidad) {
        return new MovimientoInventario(UUID.randomUUID(), productoId, null, dueno.getId(),
                tipo, new BigDecimal(cantidad), null, Instant.now(), null, null);
    }

    @Test
    void saldo_de_fiado_es_cargos_menos_abonos_y_hay_ultimo_abono() {
        Cliente vecino = nuevoCliente("Carlos", 50_000);
        assertEquals(0, movimientosFiado.saldo(vecino.getId()));
        assertTrue(movimientosFiado.ultimoAbono(vecino.getId()).isEmpty());

        movimientosFiado.saveAndFlush(fiado(vecino, TipoMovimientoFiado.CARGO, 30_000, null));
        movimientosFiado.saveAndFlush(fiado(vecino, TipoMovimientoFiado.CARGO, 12_000, null));
        movimientosFiado.saveAndFlush(fiado(vecino, TipoMovimientoFiado.ABONO, 10_000, "EFECTIVO"));

        assertEquals(32_000, movimientosFiado.saldo(vecino.getId()));
        assertTrue(movimientosFiado.ultimoAbono(vecino.getId()).isPresent());
        assertEquals(3, movimientosFiado.findByClienteIdOrderByFechaDesc(vecino.getId()).size());
    }

    private MovimientoFiado fiado(Cliente c, TipoMovimientoFiado tipo, long monto, String medio) {
        return new MovimientoFiado(UUID.randomUUID(), c.getId(), tipo, monto, medio, null,
                dueno.getId(), null, Instant.now(), null);
    }

    @Test
    void venta_se_guarda_con_detalle_y_pagos_en_cascada_y_cuenta_el_efectivo_del_turno() {
        TurnoCaja turno = abrirTurno(50_000);

        Venta venta = ventaBase(turno, 7_000);
        DetalleVenta d = new DetalleVenta();
        d.setId(UUID.randomUUID());
        d.setProductoId(cerveza.getId());
        d.setCantidad(new BigDecimal("2"));
        d.setPrecioUnitario(3_500);
        d.setSubtotal(7_000);
        venta.agregarDetalle(d);

        Pago efectivo = new Pago();
        efectivo.setId(UUID.randomUUID());
        efectivo.setMedio(MedioPago.EFECTIVO);
        efectivo.setMonto(5_000);
        efectivo.setRecibido(10_000L);
        efectivo.setCambio(5_000L);
        venta.agregarPago(efectivo);

        Pago nequi = new Pago();
        nequi.setId(UUID.randomUUID());
        nequi.setMedio(MedioPago.NEQUI);
        nequi.setMonto(2_000);
        venta.agregarPago(nequi);

        ventas.saveAndFlush(venta);

        Venta leida = ventas.findById(venta.getId()).orElseThrow();
        assertEquals(1, leida.getDetalles().size());
        assertEquals(2, leida.getPagos().size());
        assertEquals(5_000, ventas.efectivoCobradoEnTurno(turno.getId()));
        assertEquals(7_000, ventas.totalVendido(Instant.now().minusSeconds(3600), Instant.now().plusSeconds(3600)));
    }

    @Test
    void venta_anulada_no_cuenta_en_totales() {
        TurnoCaja turno = abrirTurno(0);
        Venta venta = ventaBase(turno, 3_500);
        venta.anular(dueno.getId(), "Se equivocó el cajero", Instant.now());
        ventas.saveAndFlush(venta);

        assertEquals(EstadoVenta.ANULADA, ventas.findById(venta.getId()).orElseThrow().getEstado());
        assertEquals(0, ventas.totalVendido(Instant.now().minusSeconds(3600), Instant.now().plusSeconds(3600)));
    }

    private Venta ventaBase(TurnoCaja turno, long total) {
        Venta v = new Venta();
        v.setId(UUID.randomUUID());
        v.setFecha(Instant.now());
        v.setUsuarioId(dueno.getId());
        v.setTurnoCajaId(turno.getId());
        v.setSubtotal(total);
        v.setTotal(total);
        return v;
    }

    @Test
    void caja_cierra_con_diferencia_y_resta_salidas() {
        TurnoCaja turno = abrirTurno(50_000);
        salidas.saveAndFlush(new SalidaCaja(UUID.randomUUID(), turno.getId(), dueno.getId(),
                8_000, "Pago al proveedor de huevos", Instant.now()));
        assertEquals(8_000, salidas.totalSalidas(turno.getId()));

        turno.cerrar(Instant.now(), 42_000, 41_000);
        turnos.saveAndFlush(turno);
        assertEquals(-1_000L, turnos.findById(turno.getId()).orElseThrow().getDiferencia());
        assertTrue(turnos.findByCerradoEnIsNull().isEmpty());
    }

    @Test
    void no_puede_haber_dos_turnos_abiertos_a_la_vez() {
        abrirTurno(10_000);
        assertThrows(DataIntegrityViolationException.class, () -> abrirTurno(20_000));
    }
}
