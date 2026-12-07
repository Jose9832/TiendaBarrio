package org.surta.backend.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Registro inmutable: nunca se edita, solo se agregan movimientos nuevos.
 * La cantidad lleva signo (VENTA y MERMA negativas, COMPRA positiva, AJUSTE ambos).
 * Anular una venta genera un movimiento inverso.
 */
@Entity
@Immutable
@Table(name = "movimiento_inventario")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class MovimientoInventario {

    @Id
    private UUID id;

    @Column(name = "producto_id", nullable = false)
    private UUID productoId;

    @Column(name = "proveedor_id")
    private UUID proveedorId;

    @Column(name = "usuario_id")
    private UUID usuarioId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoMovimiento tipo;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal cantidad;

    @Column(name = "costo_unitario")
    private Long costoUnitario;

    @Column(nullable = false)
    private Instant fecha;

    private String referencia;

    private String nota;

    /** Total en COP de una compra por empaque, antes de redondear el costo unitario. */
    @Column(name = "costo_total_compra")
    private Long costoTotalCompra;

    public MovimientoInventario(UUID id, UUID productoId, UUID proveedorId, UUID usuarioId, TipoMovimiento tipo,
                                BigDecimal cantidad, Long costoUnitario, Instant fecha, String referencia, String nota) {
        this(id, productoId, proveedorId, usuarioId, tipo, cantidad, costoUnitario, fecha, referencia, nota, null);
    }
}
