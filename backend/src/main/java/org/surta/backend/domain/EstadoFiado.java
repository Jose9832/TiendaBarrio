package org.surta.backend.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/**
 * Cuenta de un vecino calculada desde sus movimientos (nada se guarda: «todo se registra»).
 *
 * <p>Los días sin abonar cuentan desde lo más reciente entre el último abono real y el inicio
 * de la deuda actual. Si el vecino quedó en cero y vuelve a fiar, la cuenta arranca de nuevo:
 * no está «en mora» por un abono de hace meses que saldó todo.
 */
public record EstadoFiado(long saldo, long diasSinAbonar) {

    public static EstadoFiado calcular(List<MovimientoFiado> movimientos, Instant ahora) {
        long saldo = 0;
        Instant inicioDeuda = null;
        Instant ultimoAbono = null;
        for (MovimientoFiado m : movimientos.stream().sorted(Comparator.comparing(MovimientoFiado::getFecha)).toList()) {
            if (m.getTipo() == TipoMovimientoFiado.CARGO) {
                if (saldo <= 0) inicioDeuda = m.getFecha();
                saldo += m.getMonto();
            } else {
                saldo -= m.getMonto();
                if (m.getMedio() != null) ultimoAbono = m.getFecha(); // las reversiones por anulación no son abonos
                if (saldo <= 0) inicioDeuda = null;
            }
        }
        if (saldo <= 0 || inicioDeuda == null) return new EstadoFiado(saldo, 0);
        Instant desde = ultimoAbono != null && ultimoAbono.isAfter(inicioDeuda) ? ultimoAbono : inicioDeuda;
        return new EstadoFiado(saldo, Math.max(0, Duration.between(desde, ahora).toDays()));
    }

    public boolean atrasado(long diasMora) {
        return saldo > 0 && diasSinAbonar > diasMora;
    }
}
