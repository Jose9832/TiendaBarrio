package org.surta.backend.dto.response;

import org.surta.backend.domain.UnidadMedida;
import org.surta.backend.domain.VentaPorDefecto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Producto completo para el dueño: lo que necesita la pantalla de inventario para mostrar
 * márgenes y para editar sin perder datos (ProductoResponse no trae costo, mínimo ni proveedor).
 */
public record ProductoFichaResponse(
        UUID id,
        String nombre,
        String alias,
        UUID categoriaId,
        UUID proveedorId,
        long precioVenta,
        long costo,
        BigDecimal stockMinimo,
        UnidadMedida unidad,
        boolean favorito,
        boolean precioLibre,
        BigDecimal stock,
        boolean seEstaAcabando,
        String codigoBarras,
        /** Se vende también por empaque completo (además de suelto a precioVenta). */
        boolean permiteMenudeo,
        String nombreEmpaque,
        Integer unidadesPorEmpaque,
        Long precioEmpaque,
        /** Con empaque: PREGUNTAR, UNIDAD o EMPAQUE (cómo se suma en la caja). */
        VentaPorDefecto ventaPorDefecto
) {}
