package org.surta.backend.domain;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Prueba unitaria del cálculo de la cuenta del vecino: sin Spring ni base de datos. */
class EstadoFiadoTest {

    private static final Instant AHORA = Instant.parse("2026-12-02T15:00:00Z");

    private static Instant haceDias(long dias) {
        return AHORA.minus(Duration.ofDays(dias));
    }

    private static MovimientoFiado cargo(long monto, Instant fecha) {
        return mov(TipoMovimientoFiado.CARGO, monto, null, fecha);
    }

    private static MovimientoFiado abono(long monto, Instant fecha) {
        return mov(TipoMovimientoFiado.ABONO, monto, "EFECTIVO", fecha);
    }

    /** Reversión por anulación: ABONO sin medio. */
    private static MovimientoFiado reversion(long monto, Instant fecha) {
        return mov(TipoMovimientoFiado.ABONO, monto, null, fecha);
    }

    private static MovimientoFiado mov(TipoMovimientoFiado tipo, long monto, String medio, Instant fecha) {
        return new MovimientoFiado(UUID.randomUUID(), UUID.randomUUID(), tipo, monto, medio, null,
                UUID.randomUUID(), null, fecha, null);
    }

    @Test
    void sin_movimientos_no_debe_nada() {
        assertEquals(new EstadoFiado(0, 0), EstadoFiado.calcular(List.of(), AHORA));
    }

    @Test
    void sin_abonos_cuenta_desde_el_primer_cargo() {
        var e = EstadoFiado.calcular(List.of(cargo(10_000, haceDias(10)), cargo(5_000, haceDias(3))), AHORA);
        assertEquals(15_000, e.saldo());
        assertEquals(10, e.diasSinAbonar());
    }

    @Test
    void un_abono_parcial_reinicia_la_cuenta() {
        var e = EstadoFiado.calcular(List.of(cargo(20_000, haceDias(40)), abono(5_000, haceDias(5))), AHORA);
        assertEquals(15_000, e.saldo());
        assertEquals(5, e.diasSinAbonar());
    }

    @Test
    void si_salda_todo_y_vuelve_a_fiar_cuenta_desde_la_nueva_deuda() {
        var e = EstadoFiado.calcular(List.of(
                cargo(10_000, haceDias(90)),
                abono(10_000, haceDias(60)),
                cargo(3_000, haceDias(2))), AHORA);
        assertEquals(3_000, e.saldo());
        assertEquals(2, e.diasSinAbonar(), "no está en mora por un abono viejo que saldó todo");
    }

    @Test
    void la_reversion_por_anulacion_no_cuenta_como_abono() {
        var e = EstadoFiado.calcular(List.of(
                cargo(10_000, haceDias(40)),
                cargo(2_000, haceDias(1)),
                reversion(2_000, haceDias(1))), AHORA);
        assertEquals(10_000, e.saldo());
        assertEquals(40, e.diasSinAbonar());
    }

    @Test
    void sin_deuda_no_hay_dias_ni_mora() {
        var e = EstadoFiado.calcular(List.of(cargo(10_000, haceDias(100)), abono(10_000, haceDias(99))), AHORA);
        assertEquals(new EstadoFiado(0, 0), e);
        assertFalse(e.atrasado(30));
    }

    @Test
    void el_orden_de_la_lista_no_importa() {
        var desordenada = List.of(abono(5_000, haceDias(5)), cargo(20_000, haceDias(40)));
        assertEquals(5, EstadoFiado.calcular(desordenada, AHORA).diasSinAbonar());
    }

    @Test
    void atrasado_es_estrictamente_mas_de_los_dias_de_mora() {
        assertFalse(new EstadoFiado(1_000, 30).atrasado(30));
        assertTrue(new EstadoFiado(1_000, 31).atrasado(30));
    }
}
