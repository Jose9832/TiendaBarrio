package org.surta.backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.surta.backend.domain.MovimientoBodega;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface MovimientoBodegaRepository extends JpaRepository<MovimientoBodega, UUID> {

    @Query("select coalesce(sum(m.cantidad), 0) from MovimientoBodega m where m.productoId = :productoId")
    BigDecimal stockActual(@Param("productoId") UUID productoId);

    /** [productoId, stock] de todos los productos con movimientos en bodega, en una sola consulta. */
    @Query("select m.productoId, sum(m.cantidad) from MovimientoBodega m group by m.productoId")
    List<Object[]> stockPorProducto();

    List<MovimientoBodega> findByReferencia(String referencia);
}
