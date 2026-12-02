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

    /** Fecha del último abono, para calcular los días sin abonar. */
    @Query("""
            select max(m.fecha) from MovimientoFiado m
            where m.clienteId = :clienteId
              and m.tipo = org.surta.backend.domain.TipoMovimientoFiado.ABONO
            """)
    Optional<Instant> ultimoAbono(@Param("clienteId") UUID clienteId);

    List<MovimientoFiado> findByClienteIdOrderByFechaDesc(UUID clienteId);
}
