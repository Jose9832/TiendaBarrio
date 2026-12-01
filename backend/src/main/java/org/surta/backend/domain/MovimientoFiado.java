package org.surta.backend.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

import java.time.Instant;
import java.util.UUID;

/** Registro inmutable de cargo (fiado) o abono. El saldo = cargos - abonos. */
@Entity
@Immutable
@Table(name = "movimiento_fiado")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class MovimientoFiado {

    @Id
    private UUID id;

    @Column(name = "cliente_id", nullable = false)
    private UUID clienteId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoMovimientoFiado tipo;

    @Column(nullable = false)
    private long monto;

    /** Medio del abono (EFECTIVO, NEQUI, DAVIPLATA, BREB); nulo en los cargos. */
    private String medio;

    @Column(name = "venta_id")
    private UUID ventaId;

    @Column(name = "registrado_por", nullable = false)
    private UUID registradoPor;

    @Column(name = "autorizado_por")
    private UUID autorizadoPor;

    @Column(nullable = false)
    private Instant fecha;

    private String nota;
}
