package org.surta.backend.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

/**
 * Producto de la tienda. El stock NO vive aquí: se calcula sumando los
 * movimientos de inventario. El proveedor se guarda solo como id (módulo inventario).
 */
@Entity
@Table(name = "producto")
@Getter
@Setter
@NoArgsConstructor
public class Producto {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String nombre;

    /** Palabras con las que el barrio lo llama, p. ej. "pola, cerveza". */
    private String alias;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "categoria_id")
    private Categoria categoria;

    @Column(name = "proveedor_id")
    private UUID proveedorId;

    /** COP sin decimales. */
    @Column(name = "precio_venta", nullable = false)
    private long precioVenta;

    @Column(nullable = false)
    private long costo;

    /** Último costo de compra, conservado como cociente cuando se recibió por empaque. */
    @Column(name = "costo_empaque_compra")
    @Setter(AccessLevel.NONE)
    private Long costoEmpaqueCompra;

    @Column(name = "unidades_costo_empaque")
    @Setter(AccessLevel.NONE)
    private Integer unidadesCostoEmpaque;

    @Column(name = "stock_minimo", nullable = false, precision = 12, scale = 3)
    private BigDecimal stockMinimo = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UnidadMedida unidad = UnidadMedida.UND;

    @Column(nullable = false)
    private boolean favorito;

    /** «Varios» y similares: el precio se escribe al vender y no lleva inventario. */
    @Column(name = "precio_libre", nullable = false)
    private boolean precioLibre;

    /** Código de barras del empaque o de la unidad (opcional, único). */
    @Column(name = "codigo_barras")
    private String codigoBarras;

    /**
     * Se vende suelto (precioVenta por unidad) y también por empaque completo (precioEmpaque).
     * El stock siempre va en unidades: un empaque descuenta unidadesPorEmpaque.
     */
    @Column(name = "permite_menudeo", nullable = false)
    private boolean permiteMenudeo;

    /** «Cubeta», «Blíster», «Cartón»… */
    @Column(name = "nombre_empaque")
    private String nombreEmpaque;

    @Column(name = "unidades_por_empaque")
    private Integer unidadesPorEmpaque;

    /** COP del empaque completo. */
    @Column(name = "precio_empaque")
    private Long precioEmpaque;

    /** En la caja: preguntar, o sumar directo suelto o por empaque. Solo aplica con permiteMenudeo. */
    @Enumerated(EnumType.STRING)
    @Column(name = "venta_por_defecto", nullable = false)
    private VentaPorDefecto ventaPorDefecto = VentaPorDefecto.PREGUNTAR;

    @Column(nullable = false)
    private boolean activo = true;

    @Version
    private Long version;

    public void setCosto(long costo) {
        this.costo = costo;
        costoEmpaqueCompra = null;
        unidadesCostoEmpaque = null;
    }

    public void registrarCostoPorEmpaque(long costoEmpaque, int unidades) {
        costoEmpaqueCompra = costoEmpaque;
        unidadesCostoEmpaque = unidades;
        costo = costoParaCantidad(BigDecimal.ONE);
    }

    public long costoParaCantidad(BigDecimal cantidad) {
        if (costoEmpaqueCompra == null)
            return cantidad.multiply(BigDecimal.valueOf(costo)).setScale(0, RoundingMode.HALF_UP).longValueExact();
        return cantidad.multiply(BigDecimal.valueOf(costoEmpaqueCompra))
                .divide(BigDecimal.valueOf(unidadesCostoEmpaque), 0, RoundingMode.HALF_UP).longValueExact();
    }
}
