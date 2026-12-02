package org.surta.backend.repository;

import org.surta.backend.domain.*;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface SalidaCajaRepository extends JpaRepository<SalidaCaja, UUID> {

    @Query("select coalesce(sum(s.monto), 0) from SalidaCaja s where s.turnoCajaId = :turnoId")
    long totalSalidas(@Param("turnoId") UUID turnoId);

    List<SalidaCaja> findByTurnoCajaIdOrderByFechaDesc(UUID turnoCajaId);
}
