package org.surta.backend.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "detalle_venta")
@Getter
@Setter
@NoArgsConstructor
public class DetalleVenta {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "venta_id")
    private Venta venta;

    @Column(name = "producto_id", nullable = false)
    private UUID productoId;

    /** Texto libre para el producto «Varios». */
    private String descripcion;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal cantidad;

    /** Precio copiado al momento de vender: el historial no cambia si cambia el precio. */
    @Column(name = "precio_unitario", nullable = false)
    private long precioUnitario;

    /** Costo copiado al momento de vender: la ganancia histórica no cambia si cambia el costo. */
    @Column(name = "costo_unitario", nullable = false)
    private long costoUnitario;

    @Column(nullable = false)
    private long subtotal;

    /** UNIDAD: cantidad en unidades. EMPAQUE: cantidad en empaques (precio y costo son del empaque). */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ModalidadVenta modalidad = ModalidadVenta.UNIDAD;

    /** Copiado al vender, solo si modalidad = EMPAQUE. */
    @Column(name = "unidades_por_empaque")
    private Integer unidadesPorEmpaque;

    @Column(name = "nombre_empaque")
    private String nombreEmpaque;
}
