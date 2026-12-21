package org.surta.backend.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/** Marca de que una operación con id ya se hizo (la llave primaria frena los envíos simultáneos). */
@Entity
@Table(name = "operacion_registrada")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class OperacionRegistrada {

    @Id
    private String clave;

    @Column(name = "creada_en", nullable = false)
    private Instant creadaEn;
}
