package org.surta.backend.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "turno_caja")
@Getter
@Setter
@NoArgsConstructor
public class TurnoCaja {

    @Id
    private UUID id;

    @Column(name = "usuario_id", nullable = false)
    private UUID usuarioId;

    @Column(name = "abierto_en", nullable = false)
    private Instant abiertoEn;

    /** Efectivo con el que arranca la caja. */
    @Column(nullable = false)
    private long base;

    @Column(name = "cerrado_en")
    private Instant cerradoEn;

    @Column(name = "efectivo_esperado")
    private Long efectivoEsperado;

    @Column(name = "efectivo_contado")
    private Long efectivoContado;

    private Long diferencia;

    public boolean estaAbierto() {
        return cerradoEn == null;
    }

    public void cerrar(Instant cuando, long esperado, long contado) {
        this.cerradoEn = cuando;
        this.efectivoEsperado = esperado;
        this.efectivoContado = contado;
        this.diferencia = contado - esperado;
    }
}
