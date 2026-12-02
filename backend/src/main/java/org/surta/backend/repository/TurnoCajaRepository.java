package org.surta.backend.repository;

import org.surta.backend.domain.*;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface TurnoCajaRepository extends JpaRepository<TurnoCaja, UUID> {

    /** Turno abierto (solo puede haber uno). Sin turno abierto no se puede vender. */
    Optional<TurnoCaja> findByCerradoEnIsNull();

    /**
     * Turno abierto con bloqueo, para todo lo que mueve efectivo (vender, salidas, abonos) y para cerrar.
     * Así una venta no se cuela en un turno mientras se está cerrando: espera, y al seguir ya no lo
     * encuentra abierto. Orden de bloqueo: primero el turno, después productos y vecino.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TurnoCaja t where t.cerradoEn is null")
    Optional<TurnoCaja> findAbiertoForUpdate();
}
