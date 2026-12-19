package org.surta.backend.dto.response;

import org.surta.backend.domain.UnidadMedida;
import org.surta.backend.domain.VentaPorDefecto;

import java.math.BigDecimal;
import java.util.UUID;

/** Sin costo: el cajero no ve la ganancia. El stock se calcula de los movimientos. */
public record ProductoResponse(
        UUID id,
        String nombre,
        String alias,
        UUID categoriaId,
        long precioVenta,
        UnidadMedida unidad,
        boolean favorito,
        /** true para «Varios»: la caja debe pedir el precio (y opcionalmente una descripción) al vender. */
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
