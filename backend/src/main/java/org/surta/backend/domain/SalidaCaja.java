package org.surta.backend.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

import java.time.Instant;
import java.util.UUID;

/** Dinero que sale de la caja (pago a proveedor, gastos...). Registro inmutable. */
@Entity
@Immutable
@Table(name = "salida_caja")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class SalidaCaja {

    @Id
    private UUID id;

    @Column(name = "turno_caja_id", nullable = false)
    private UUID turnoCajaId;

    @Column(name = "usuario_id", nullable = false)
    private UUID usuarioId;

    @Column(nullable = false)
    private long monto;

    @Column(nullable = false)
    private String motivo;

    @Column(nullable = false)
    private Instant fecha;
}
