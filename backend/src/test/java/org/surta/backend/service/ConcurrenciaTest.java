package org.surta.backend.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;
import org.surta.backend.TestcontainersConfiguration;
import org.surta.backend.domain.*;
import org.surta.backend.dto.request.*;
import org.surta.backend.exception.ReglaNegocioException;
import org.surta.backend.repository.MovimientoInventarioRepository;
import org.surta.backend.repository.TurnoCajaRepository;
import org.surta.backend.repository.UsuarioRepository;
import org.surta.backend.repository.VentaRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Carreras reales entre dos transacciones (no hereda la transacción de prueba de IntegrationTest).
 * Un hilo toma el bloqueo y lo retiene medio segundo; el otro intenta lo mismo en ese momento.
 * Sin los bloqueos, el segundo se colaría. Como aquí sí se confirman datos, se borran al final.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class ConcurrenciaTest {

    @Autowired VentaService ventaService;
    @Autowired CajaService cajaService;
    @Autowired ProductoService productoService;
    @Autowired VentaRepository ventas;
    @Autowired TurnoCajaRepository turnos;
    @Autowired MovimientoInventarioRepository movimientos;
    @Autowired UsuarioRepository usuarios;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;

    private Usuario dueno;
    private UUID pan; // precio 2.500

    @BeforeEach
    void datos() {
        dueno = new Usuario();
        dueno.setId(UUID.randomUUID());
        dueno.setNombre("Dueño concurrencia");
        dueno.setUsername("dueno-conc-" + dueno.getId());
        dueno.setPasswordHash(passwordEncoder.encode("x"));
        dueno.setRol(Rol.DUENO);
        usuarios.saveAndFlush(dueno);
        pan = productoService.crear(new ProductoRequest(UUID.randomUUID(), "Pan concurrencia", null, null, null,
                2_500, 1_500, BigDecimal.ZERO, UnidadMedida.UND, false, false)).id();
    }

    @AfterEach
    void limpiar() {
        jdbc.update("delete from movimiento_inventario where producto_id = ?", pan);
        jdbc.update("delete from pago where venta_id in (select id from venta where usuario_id = ?)", dueno.getId());
        jdbc.update("delete from detalle_venta where venta_id in (select id from venta where usuario_id = ?)", dueno.getId());
        jdbc.update("delete from venta where usuario_id = ?", dueno.getId());
        jdbc.update("delete from turno_caja where usuario_id = ?", dueno.getId());
        jdbc.update("delete from producto where id = ?", pan);
        jdbc.update("delete from usuario where id = ?", dueno.getId());
    }

    private UUID venderEfectivo() {
        return ventaService.registrar(dueno.getId(), new VentaRequest(UUID.randomUUID(),
                List.of(new VentaRequest.Linea(pan, BigDecimal.ONE, null, null)),
                List.of(new VentaRequest.PagoRequest(MedioPago.EFECTIVO, 2_500, 2_500L)), null, null)).id();
    }

    /** El hilo A toma el bloqueo, espera a que B arranque y lo retiene medio segundo antes de seguir. */
    private static void retener() {
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Test
    void dos_anulaciones_simultaneas_devuelven_el_stock_una_sola_vez() throws Exception {
        cajaService.abrir(dueno.getId(), new AbrirCajaRequest(0));
        UUID venta = venderEfectivo();

        CompletableFuture<Void> a = CompletableFuture.runAsync(() -> tx.executeWithoutResult(s -> {
            ventas.findByIdForUpdate(venta);
            retener();
            ventaService.anular(dueno.getId(), venta, new AnularVentaRequest("Primera"));
        }));
        Thread.sleep(150); // B arranca mientras A tiene el bloqueo
        CompletableFuture<Void> b = CompletableFuture.runAsync(() ->
                ventaService.anular(dueno.getId(), venta, new AnularVentaRequest("Segunda")));

        a.get(10, TimeUnit.SECONDS);
        var e = assertThrows(Exception.class, () -> b.get(10, TimeUnit.SECONDS));
        assertInstanceOf(ReglaNegocioException.class, e.getCause());
        assertEquals(1, movimientos.findByReferencia("anulacion:" + venta).size(), "el stock vuelve una sola vez");
        assertEquals(0, BigDecimal.ZERO.compareTo(movimientos.stockActual(pan)));
    }

    @Test
    void venta_durante_el_cierre_espera_y_no_queda_en_un_turno_cerrado() throws Exception {
        cajaService.abrir(dueno.getId(), new AbrirCajaRequest(10_000));

        CompletableFuture<Long> a = CompletableFuture.supplyAsync(() -> tx.execute(s -> {
            turnos.findAbiertoForUpdate();
            retener();
            return cajaService.cerrar(new CerrarCajaRequest(10_000)).efectivoEsperado();
        }));
        Thread.sleep(150); // la venta llega mientras se está cerrando
        CompletableFuture<UUID> b = CompletableFuture.supplyAsync(this::venderEfectivo);

        assertEquals(10_000L, a.get(10, TimeUnit.SECONDS), "el esperado del cierre no incluye una venta a medias");
        var e = assertThrows(Exception.class, () -> b.get(10, TimeUnit.SECONDS));
        assertInstanceOf(ReglaNegocioException.class, e.getCause());
        assertTrue(e.getCause().getMessage().contains("sin abrir la caja"));
    }
}
