package org.surta.backend.repository;

import org.surta.backend.domain.*;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MovimientoFiadoRepository extends JpaRepository<MovimientoFiado, UUID> {

    /** Lo que debe el vecino: cargos menos abonos. */
    @Query("""
            select coalesce(sum(case when m.tipo = org.surta.backend.domain.TipoMovimientoFiado.CARGO
                                     then m.monto else -m.monto end), 0)
            from MovimientoFiado m where m.clienteId = :clienteId
            """)
    long saldo(@Param("clienteId") UUID clienteId);

    /** Fecha del último abono real (con medio; las reversiones por anulación no cuentan). */
    @Query("""
            select max(m.fecha) from MovimientoFiado m
            where m.clienteId = :clienteId
              and m.tipo = org.surta.backend.domain.TipoMovimientoFiado.ABONO
              and m.medio is not null
            """)
    Optional<Instant> ultimoAbono(@Param("clienteId") UUID clienteId);

    List<MovimientoFiado> findByClienteIdOrderByFechaDesc(UUID clienteId);

    List<MovimientoFiado> findByClienteIdOrderByFechaAsc(UUID clienteId);

    List<MovimientoFiado> findByVentaIdAndTipo(UUID ventaId, TipoMovimientoFiado tipo);

    /** Efectivo de abonos recibido desde un momento (el turno abierto), para el cierre de caja. */
    @Query("""
            select coalesce(sum(m.monto), 0) from MovimientoFiado m
            where m.tipo = org.surta.backend.domain.TipoMovimientoFiado.ABONO
              and m.medio = 'EFECTIVO'
              and m.fecha >= :desde
            """)
    long efectivoAbonadoDesde(@Param("desde") Instant desde);
}
