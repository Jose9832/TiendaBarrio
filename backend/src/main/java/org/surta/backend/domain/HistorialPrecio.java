package org.surta.backend.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

import java.time.Instant;
import java.util.UUID;

/** Un cambio de precio o costo de un producto. Inmutable: solo se agregan registros. */
@Entity
@Immutable
@Table(name = "historial_precio")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class HistorialPrecio {

    public static final String EDICION = "EDICION";
    public static final String IMPORTACION = "IMPORTACION";

    @Id
    private UUID id;

    @Column(name = "producto_id", nullable = false)
    private UUID productoId;

    @Column(name = "usuario_id")
    private UUID usuarioId;

    @Column(nullable = false)
    private Instant fecha;

    @Column(nullable = false)
    private String origen;

    @Column(name = "precio_venta_antes", nullable = false)
    private long precioVentaAntes;

    @Column(name = "precio_venta_despues", nullable = false)
    private long precioVentaDespues;

    @Column(name = "costo_antes", nullable = false)
    private long costoAntes;

    @Column(name = "costo_despues", nullable = false)
    private long costoDespues;

    @Column(name = "precio_empaque_antes")
    private Long precioEmpaqueAntes;

    @Column(name = "precio_empaque_despues")
    private Long precioEmpaqueDespues;
}
