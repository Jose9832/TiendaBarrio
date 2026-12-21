package org.surta.backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.surta.backend.domain.HistorialPrecio;

import java.util.List;
import java.util.UUID;

public interface HistorialPrecioRepository extends JpaRepository<HistorialPrecio, UUID> {

    List<HistorialPrecio> findByProductoIdOrderByFechaDesc(UUID productoId);
}
