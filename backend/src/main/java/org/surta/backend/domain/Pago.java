package org.surta.backend.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "pago")
@Getter
@Setter
@NoArgsConstructor
public class Pago {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "venta_id")
    private Venta venta;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MedioPago medio;

    @Column(nullable = false)
    private long monto;

    /** Solo efectivo: lo que entregó el cliente. */
    private Long recibido;

    /** Solo efectivo: lo que se devolvió. */
    private Long cambio;
}
