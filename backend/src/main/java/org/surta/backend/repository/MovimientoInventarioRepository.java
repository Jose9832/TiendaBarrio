package org.surta.backend.repository;

import org.surta.backend.domain.*;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.UUID;

public interface MovimientoInventarioRepository extends JpaRepository<MovimientoInventario, UUID> {

    /** Stock actual = suma de todos los movimientos del producto. */
    @Query("select coalesce(sum(m.cantidad), 0) from MovimientoInventario m where m.productoId = :productoId")
    BigDecimal stockActual(@Param("productoId") UUID productoId);
}
