package org.surta.backend.repository;

import org.surta.backend.domain.*;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface VentaRepository extends JpaRepository<Venta, UUID> {

    List<Venta> findByFechaBetweenOrderByFechaDesc(Instant desde, Instant hasta);

    /** Total vendido (sin anuladas) en un rango, para el inicio del dueño. */
    @Query("""
            select coalesce(sum(v.total), 0) from Venta v
            where v.estado = org.surta.backend.domain.EstadoVenta.COMPLETADA
              and v.fecha >= :desde and v.fecha < :hasta
            """)
    long totalVendido(@Param("desde") Instant desde, @Param("hasta") Instant hasta);

    /** Efectivo cobrado en un turno (el monto ya excluye el cambio devuelto). */
    @Query("""
            select coalesce(sum(p.monto), 0) from Pago p
            where p.venta.turnoCajaId = :turnoId
              and p.venta.estado = org.surta.backend.domain.EstadoVenta.COMPLETADA
              and p.medio = org.surta.backend.domain.MedioPago.EFECTIVO
            """)
    long efectivoCobradoEnTurno(@Param("turnoId") UUID turnoId);
}
