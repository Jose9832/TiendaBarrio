package org.surta.backend.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.surta.backend.domain.*;
import org.surta.backend.dto.request.*;
import org.surta.backend.dto.response.MovimientoFiadoResponse;
import org.surta.backend.dto.response.VentaResponse;
import org.surta.backend.exception.AutorizacionRequeridaException;
import org.surta.backend.exception.RecursoNoEncontradoException;
import org.surta.backend.exception.ReglaNegocioException;
import org.surta.backend.repository.MovimientoFiadoRepository;
import org.surta.backend.support.IntegrationTest;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Fiado de punta a punta con PostgreSQL real. Las pruebas que esperan un error lo dejan
 * para el final: la transacción de la prueba queda marcada para deshacerse.
 */
class FiadoServiceTest extends IntegrationTest {

    @Autowired FiadoService fiadoService;
    @Autowired ClienteService clienteService;
    @Autowired VentaService ventaService;
    @Autowired CajaService cajaService;
    @Autowired MovimientoFiadoRepository movimientosFiado;

    private Usuario dueno;
    private Usuario cajero;
    private UUID arroz;   // precio 10.000
    private UUID carlos;  // límite 30.000

    @BeforeEach
    void datos() {
        dueno = usuario(Rol.DUENO);
        cajero = usuario(Rol.CAJERO);
        arroz = producto("Arroz", 10_000, 7_000);
        carlos = vecino("Carlos", 30_000, false);
        cajaService.abrir(cajero.getId(), new AbrirCajaRequest(0));
    }

    private UUID vecino(String nombre, long limite, boolean bloqueado) {
        return clienteService.crear(new ClienteRequest(UUID.randomUUID(), nombre, "el del taller", null,
                limite, bloqueado)).id();
    }

    private VentaResponse venderFiado(Usuario vendedor, UUID cliente, int unidades, LoginRequest autorizacion,
                                      VentaRequest.PagoRequest... otros) {
        long total = 10_000L * unidades;
        long contado = 0;
        for (var o : otros) contado += o.monto();
        var pagos = new java.util.ArrayList<>(List.of(otros));
        pagos.add(new VentaRequest.PagoRequest(MedioPago.FIADO, total - contado, null));
        return ventaService.registrar(vendedor.getId(), new VentaRequest(UUID.randomUUID(),
                List.of(new VentaRequest.Linea(arroz, BigDecimal.valueOf(unidades), null, null)), pagos, cliente, autorizacion));
    }

    private long saldo(UUID cliente) {
        return clienteService.obtener(cliente).saldo();
    }

    private LoginRequest claveDueno() {
        return new LoginRequest(dueno.getUsername(), CLAVE);
    }

    /** Cargo viejo escrito directo, para simular mora. */
    private void cargoDeHace(UUID cliente, long monto, long dias) {
        movimientosFiado.saveAndFlush(new MovimientoFiado(UUID.randomUUID(), cliente, TipoMovimientoFiado.CARGO,
                monto, null, null, dueno.getId(), null, Instant.now().minus(Duration.ofDays(dias)), null));
    }

    // --- Venta fiada ---

    @Test
    void venta_fiada_dentro_del_limite_carga_la_cuenta_sin_autorizacion() {
        VentaResponse v = venderFiado(cajero, carlos, 2, null);

        assertEquals(carlos, v.clienteId());
        assertEquals(20_000, saldo(carlos));
        assertEquals(10_000, clienteService.obtener(carlos).disponible());
        MovimientoFiadoResponse cargo = fiadoService.movimientos(carlos).getFirst();
        assertEquals(TipoMovimientoFiado.CARGO, cargo.tipo());
        assertEquals(v.id(), cargo.ventaId());
        assertFalse(cargo.autorizadoPorDueno());
    }

    @Test
    void pago_mixto_solo_carga_la_parte_fiada() {
        venderFiado(cajero, carlos, 2, null, new VentaRequest.PagoRequest(MedioPago.EFECTIVO, 5_000, 5_000L));
        assertEquals(15_000, saldo(carlos));
    }

    @Test
    void cajero_que_pasa_el_limite_necesita_la_clave_del_dueno() {
        var e = assertThrows(AutorizacionRequeridaException.class, () -> venderFiado(cajero, carlos, 4, null));
        assertTrue(e.getMessage().contains("límite"));
    }

    @Test
    void con_la_clave_del_dueno_se_puede_pasar_el_limite() {
        venderFiado(cajero, carlos, 4, claveDueno());
        assertEquals(40_000, saldo(carlos));
        assertTrue(fiadoService.movimientos(carlos).getFirst().autorizadoPorDueno());
    }

    @Test
    void clave_equivocada_o_de_cajero_no_autoriza() {
        assertThrows(AutorizacionRequeridaException.class,
                () -> venderFiado(cajero, carlos, 4, new LoginRequest(cajero.getUsername(), CLAVE)));
    }

    @Test
    void clave_del_dueno_equivocada_no_autoriza() {
        assertThrows(AutorizacionRequeridaException.class,
                () -> venderFiado(cajero, carlos, 4, new LoginRequest(dueno.getUsername(), "otra")));
    }

    @Test
    void el_dueno_vendiendo_se_autoriza_solo() {
        venderFiado(dueno, carlos, 4, null);
        assertTrue(fiadoService.movimientos(carlos).getFirst().autorizadoPorDueno());
    }

    @Test
    void vecino_en_mora_necesita_autorizacion_aunque_no_pase_el_limite() {
        cargoDeHace(carlos, 5_000, 40);
        var e = assertThrows(AutorizacionRequeridaException.class, () -> venderFiado(cajero, carlos, 1, null));
        assertTrue(e.getMessage().contains("días sin abonar"));
    }

    @Test
    void vecino_bloqueado_no_puede_fiar_ni_con_autorizacion() {
        UUID bloqueado = vecino("Moroso", 100_000, true);
        assertThrows(ReglaNegocioException.class, () -> venderFiado(dueno, bloqueado, 1, null));
    }

    @Test
    void vecino_inexistente_da_no_encontrado() {
        assertThrows(RecursoNoEncontradoException.class, () -> venderFiado(cajero, UUID.randomUUID(), 1, null));
    }

    @Test
    void anular_la_venta_devuelve_la_deuda_sin_contar_como_abono() {
        UUID venta = venderFiado(cajero, carlos, 2, null).id();
        ventaService.anular(dueno.getId(), venta, new AnularVentaRequest("Error"));

        assertEquals(0, saldo(carlos));
        MovimientoFiadoResponse reversion = fiadoService.movimientos(carlos).stream()
                .filter(m -> m.tipo() == TipoMovimientoFiado.ABONO).findFirst().orElseThrow();
        assertNull(reversion.medio());
        assertEquals(venta, reversion.ventaId());
    }

    @Test
    void anular_un_fiado_ya_abonado_en_parte_solo_devuelve_lo_que_aun_debe() {
        UUID venta = venderFiado(cajero, carlos, 2, null).id(); // debe 20.000
        fiadoService.abonar(carlos, cajero.getId(), new AbonoRequest(UUID.randomUUID(), 5_000, MedioPago.NEQUI, null));

        ventaService.anular(dueno.getId(), venta, new AnularVentaRequest("Devolvió el mercado"));

        assertEquals(0, saldo(carlos), "nunca queda en negativo");
        assertEquals(30_000, clienteService.obtener(carlos).disponible(), "el disponible no pasa del límite");
        MovimientoFiadoResponse reversion = fiadoService.movimientos(carlos).stream()
                .filter(m -> m.tipo() == TipoMovimientoFiado.ABONO && m.medio() == null).findFirst().orElseThrow();
        assertEquals(15_000, reversion.monto());
        assertTrue(reversion.nota().contains("ya había abonado $5000"));
    }

    @Test
    void anular_un_fiado_ya_pagado_del_todo_no_deja_la_cuenta_en_negativo() {
        UUID venta = venderFiado(cajero, carlos, 2, null).id();
        fiadoService.abonar(carlos, cajero.getId(), new AbonoRequest(UUID.randomUUID(), 20_000, MedioPago.NEQUI, null));

        ventaService.anular(dueno.getId(), venta, new AnularVentaRequest("Error"));

        assertEquals(0, saldo(carlos));
        assertEquals(2, fiadoService.movimientos(carlos).size(), "no hay nada que revertir: solo el cargo y el abono");
    }

    // --- Abonos ---

    @Test
    void abono_baja_la_deuda_y_es_idempotente() {
        venderFiado(cajero, carlos, 2, null);
        var abono = new AbonoRequest(UUID.randomUUID(), 5_000, MedioPago.NEQUI, "Abono quincena");

        MovimientoFiadoResponse r = fiadoService.abonar(carlos, cajero.getId(), abono);
        fiadoService.abonar(carlos, cajero.getId(), abono);

        assertEquals(15_000, saldo(carlos));
        assertEquals("NEQUI", r.medio());
        assertEquals("Abono quincena", r.nota());
    }

    @Test
    void abono_reinicia_los_dias_sin_abonar() {
        cargoDeHace(carlos, 20_000, 40);
        assertTrue(clienteService.obtener(carlos).atrasado());

        fiadoService.abonar(carlos, cajero.getId(), new AbonoRequest(UUID.randomUUID(), 5_000, MedioPago.EFECTIVO, null));

        assertFalse(clienteService.obtener(carlos).atrasado());
        assertEquals(0, clienteService.obtener(carlos).diasSinAbonar());
    }

    @Test
    void abono_en_efectivo_entra_al_cierre_de_caja() {
        venderFiado(cajero, carlos, 2, null);
        fiadoService.abonar(carlos, cajero.getId(), new AbonoRequest(UUID.randomUUID(), 8_000, MedioPago.EFECTIVO, null));
        fiadoService.abonar(carlos, cajero.getId(), new AbonoRequest(UUID.randomUUID(), 2_000, MedioPago.NEQUI, null));

        assertEquals(8_000L, cajaService.cerrar(new CerrarCajaRequest(8_000)).efectivoEsperado());
    }

    @Test
    void abono_mayor_a_la_deuda_se_rechaza() {
        venderFiado(cajero, carlos, 1, null);
        assertThrows(ReglaNegocioException.class, () -> fiadoService.abonar(carlos, cajero.getId(),
                new AbonoRequest(UUID.randomUUID(), 10_001, MedioPago.EFECTIVO, null)));
    }

    @Test
    void abono_con_fiado_se_rechaza() {
        venderFiado(cajero, carlos, 1, null);
        assertThrows(ReglaNegocioException.class, () -> fiadoService.abonar(carlos, cajero.getId(),
                new AbonoRequest(UUID.randomUUID(), 1_000, MedioPago.FIADO, null)));
    }

    @Test
    void abono_en_efectivo_sin_caja_abierta_se_rechaza() {
        venderFiado(cajero, carlos, 1, null);
        cajaService.cerrar(new CerrarCajaRequest(0));
        var e = assertThrows(ReglaNegocioException.class, () -> fiadoService.abonar(carlos, cajero.getId(),
                new AbonoRequest(UUID.randomUUID(), 1_000, MedioPago.EFECTIVO, null)));
        assertTrue(e.getMessage().contains("abrir la caja"));
    }

    @Test
    void movimientos_salen_del_mas_reciente_al_mas_viejo() {
        cargoDeHace(carlos, 5_000, 3);
        venderFiado(cajero, carlos, 1, null);

        List<MovimientoFiadoResponse> historial = fiadoService.movimientos(carlos);
        assertEquals(2, historial.size());
        assertTrue(historial.get(0).fecha().isAfter(historial.get(1).fecha()));
    }

    @Test
    void movimientos_de_vecino_inexistente_da_no_encontrado() {
        assertThrows(RecursoNoEncontradoException.class, () -> fiadoService.movimientos(UUID.randomUUID()));
    }
}
