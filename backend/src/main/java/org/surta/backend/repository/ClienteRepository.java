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

public interface ClienteRepository extends JpaRepository<Cliente, UUID> {

    /** Bloqueo al cargar fiado, para que dos ventas no pasen el límite a la vez. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cliente c where c.id = :id")
    Optional<Cliente> findByIdForUpdate(@Param("id") UUID id);

    @Query("""
            select c from Cliente c
            where lower(c.nombre) like lower(concat('%', :texto, '%'))
               or lower(c.apodo) like lower(concat('%', :texto, '%'))
            order by c.nombre
            """)
    List<Cliente> buscar(@Param("texto") String texto);
}
