package org.surta.backend.repository;

import org.surta.backend.domain.*;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ProveedorRepository extends JpaRepository<Proveedor, UUID> {

    List<Proveedor> findAllByOrderByNombre();
}
