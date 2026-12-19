package org.surta.backend.repository;

import org.surta.backend.domain.*;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface MovimientoInventarioRepository extends JpaRepository<MovimientoInventario, UUID> {

    /** Stock actual = suma de todos los movimientos del producto. */
    @Query("select coalesce(sum(m.cantidad), 0) from MovimientoInventario m where m.productoId = :productoId")
    BigDecimal stockActual(@Param("productoId") UUID productoId);

    /** [productoId, stock] de todos los productos con movimientos, en una sola consulta. */
    @Query("select m.productoId, sum(m.cantidad) from MovimientoInventario m group by m.productoId")
    List<Object[]> stockPorProducto();

    /** [productoId, fecha de la última venta]. */
    @Query("""
            select m.productoId, max(m.fecha) from MovimientoInventario m
            where m.tipo = org.surta.backend.domain.TipoMovimiento.VENTA
            group by m.productoId
            """)
    List<Object[]> ultimaVentaPorProducto();

    /** [productoId, cantidad vendida desde una fecha], descontando lo devuelto por ventas anuladas. */
    @Query("""
            select m.productoId, -sum(m.cantidad) from MovimientoInventario m
            where m.fecha >= :desde
              and (m.tipo = org.surta.backend.domain.TipoMovimiento.VENTA
                   or (m.tipo = org.surta.backend.domain.TipoMovimiento.AJUSTE and m.referencia like 'anulacion:%'))
            group by m.productoId
            """)
    List<Object[]> vendidoPorProductoDesde(@Param("desde") Instant desde);

    List<MovimientoInventario> findByReferencia(String referencia);

    /** Los últimos movimientos de un producto, para su ficha. */
    List<MovimientoInventario> findTop300ByProductoIdOrderByFechaDesc(UUID productoId);
}
