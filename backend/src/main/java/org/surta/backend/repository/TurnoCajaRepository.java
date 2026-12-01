package org.surta.backend.repository;

import org.surta.backend.domain.*;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface TurnoCajaRepository extends JpaRepository<TurnoCaja, UUID> {

    /** Turno abierto (solo puede haber uno). Sin turno abierto no se puede vender. */
    Optional<TurnoCaja> findByCerradoEnIsNull();
}
