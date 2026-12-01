package org.surta.backend.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/** Vecino que compra fiado. El saldo se calcula desde MovimientoFiado. */
@Entity
@Table(name = "cliente")
@Getter
@Setter
@NoArgsConstructor
public class Cliente {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String nombre;

    /** Referencia del barrio, p. ej. «el del taller». */
    private String apodo;

    private String telefono;

    @Column(name = "limite_fiado", nullable = false)
    private long limiteFiado;

    @Column(nullable = false)
    private boolean bloqueado;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn = Instant.now();

    @Version
    private long version;
}
