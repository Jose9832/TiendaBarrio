package org.surta.backend.repository;

import org.surta.backend.domain.*;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductoRepository extends JpaRepository<Producto, UUID> {

    /** Bloqueo pesimista: úsese dentro de la transacción de registrar la venta. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Producto p where p.id = :id")
    Optional<Producto> findByIdForUpdate(@Param("id") UUID id);

    List<Producto> findByFavoritoTrueAndActivoTrueOrderByNombre();

    /** Catálogo completo de la caja (incluye los de precio libre como «Varios»). */
    List<Producto> findByActivoTrueOrderByNombre();

    /** Productos que llevan inventario (sin los de precio libre como «Varios»). */
    List<Producto> findByActivoTrueAndPrecioLibreFalseOrderByNombre();

    Optional<Producto> findByCodigoBarras(String codigoBarras);

    /** Para el importador: mismo nombre sin importar mayúsculas ni espacios de los lados. */
    @Query("select p from Producto p where lower(trim(p.nombre)) = lower(trim(:nombre))")
    List<Producto> findByNombreNormalizado(@Param("nombre") String nombre);

    /** Búsqueda simple por nombre o alias (la tolerancia a errores se afina luego). */
    @Query("""
            select p from Producto p
            where p.activo = true
              and (lower(p.nombre) like lower(concat('%', :texto, '%'))
                   or lower(p.alias) like lower(concat('%', :texto, '%'))
                   or p.codigoBarras = :texto)
            order by p.nombre
            """)
    List<Producto> buscar(@Param("texto") String texto);
}
