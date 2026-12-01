package org.surta.backend.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Las ventas no se borran: se anulan (solo el dueño, con motivo).
 * El total lo calcula siempre el backend.
 */
@Entity
@Table(name = "venta")
@Getter
@Setter
@NoArgsConstructor
public class Venta {

    @Id
    private UUID id;

    @Column(nullable = false)
    private Instant fecha;

    @Column(name = "usuario_id", nullable = false)
    private UUID usuarioId;

    @Column(name = "turno_caja_id", nullable = false)
    private UUID turnoCajaId;

    /** Solo si parte de la venta quedó fiada. */
    @Column(name = "cliente_id")
    private UUID clienteId;

    @Column(nullable = false)
    private long subtotal;

    /** Ajuste por redondeo (negativo si se redondeó hacia abajo). */
    @Column(nullable = false)
    private long redondeo;

    @Column(nullable = false)
    private long total;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoVenta estado = EstadoVenta.COMPLETADA;

    @Column(name = "motivo_anulacion")
    private String motivoAnulacion;

    @Column(name = "anulada_por")
    private UUID anuladaPor;

    @Column(name = "anulada_en")
    private Instant anuladaEn;

    @OneToMany(mappedBy = "venta", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<DetalleVenta> detalles = new ArrayList<>();

    @OneToMany(mappedBy = "venta", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Pago> pagos = new ArrayList<>();

    public void agregarDetalle(DetalleVenta detalle) {
        detalle.setVenta(this);
        detalles.add(detalle);
    }

    public void agregarPago(Pago pago) {
        pago.setVenta(this);
        pagos.add(pago);
    }

    public void anular(UUID dueno, String motivo, Instant cuando) {
        this.estado = EstadoVenta.ANULADA;
        this.anuladaPor = dueno;
        this.motivoAnulacion = motivo;
        this.anuladaEn = cuando;
    }
}
