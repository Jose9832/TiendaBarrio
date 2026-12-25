package org.surta.backend.repository;

import org.surta.backend.domain.*;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VentaRepository extends JpaRepository<Venta, UUID> {

    /** Con bloqueo, para anular: dos anulaciones a la vez no devuelven el stock ni el fiado dos veces. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Venta v where v.id = :id")
    Optional<Venta> findByIdForUpdate(@Param("id") UUID id);

    List<Venta> findByFechaBetweenOrderByFechaDesc(Instant desde, Instant hasta);

    /** Compras de un cliente, la más reciente primero. */
    List<Venta> findTop200ByClienteIdOrderByFechaDesc(UUID clienteId);

    /** Total vendido (sin anuladas) en un rango, para el inicio del dueño. */
    @Query("""
            select coalesce(sum(v.total), 0) from Venta v
            where v.estado = org.surta.backend.domain.EstadoVenta.COMPLETADA
              and v.fecha >= :desde and v.fecha < :hasta
            """)
    long totalVendido(@Param("desde") Instant desde, @Param("hasta") Instant hasta);

    /**
     * Por día (en la zona horaria dada): [fecha 'YYYY-MM-DD', número de ventas, vendido, costo].
     * Solo ventas completadas. El costo usa el costo copiado en el detalle al vender.
     */
    @Query(nativeQuery = true, value = """
            select to_char(x.dia, 'YYYY-MM-DD'), count(*),
                   cast(coalesce(sum(x.total), 0) as bigint), cast(coalesce(sum(x.costo), 0) as bigint)
            from (select cast(v.fecha at time zone :zona as date) as dia,
                         v.total,
                         (select coalesce(sum(round(d.cantidad * d.costo_unitario)), 0)
                          from detalle_venta d where d.venta_id = v.id) as costo
                  from venta v
                  where v.estado = 'COMPLETADA' and v.fecha >= :desde and v.fecha < :hasta) x
            group by x.dia
            order by x.dia
            """)
    List<Object[]> resumenPorDia(@Param("desde") Instant desde, @Param("hasta") Instant hasta,
                                 @Param("zona") String zona);

    /** Efectivo cobrado en un turno (el monto ya excluye el cambio devuelto). */
    @Query("""
            select coalesce(sum(p.monto), 0) from Pago p
            where p.venta.turnoCajaId = :turnoId
              and p.venta.estado = org.surta.backend.domain.EstadoVenta.COMPLETADA
              and p.medio = org.surta.backend.domain.MedioPago.EFECTIVO
            """)
    long efectivoCobradoEnTurno(@Param("turnoId") UUID turnoId);

    /** [producto_id, nombre, ventas, vendido, costo] de los más vendidos (en plata), solo ventas completadas. */
    @Query(nativeQuery = true, value = """
            select d.producto_id, p.nombre, count(distinct d.venta_id),
                   cast(coalesce(sum(d.subtotal), 0) as bigint),
                   cast(coalesce(sum(round(d.cantidad * d.costo_unitario)), 0) as bigint)
            from detalle_venta d
            join venta v on v.id = d.venta_id
            join producto p on p.id = d.producto_id
            where v.estado = 'COMPLETADA' and v.fecha >= :desde and v.fecha < :hasta
            group by d.producto_id, p.nombre
            order by 4 desc
            limit :limite
            """)
    List<Object[]> rankingProductos(@Param("desde") Instant desde, @Param("hasta") Instant hasta,
                                    @Param("limite") int limite);
}
