package org.surta.backend.mapper;

import org.surta.backend.domain.Categoria;
import org.surta.backend.domain.Producto;
import org.surta.backend.domain.VentaPorDefecto;
import org.surta.backend.dto.request.ProductoRequest;
import org.surta.backend.dto.response.ProductoFichaResponse;
import org.surta.backend.dto.response.ProductoResponse;

import java.math.BigDecimal;

public final class ProductoMapper {

    private ProductoMapper() {}

    /** La categoría la carga el servicio (puede ser null); el mapper no consulta la base. */
    public static Producto toEntity(ProductoRequest r, Categoria categoria) {
        Producto p = new Producto();
        p.setId(r.id());
        actualizar(p, r, categoria);
        return p;
    }

    /** Copia los campos editables; no toca id, activo ni version. */
    public static void actualizar(Producto p, ProductoRequest r, Categoria categoria) {
        p.setNombre(r.nombre().trim());
        p.setAlias(r.alias());
        p.setCategoria(categoria);
        p.setProveedorId(r.proveedorId());
        p.setPrecioVenta(r.precioVenta());
        if (p.getCosto() != r.costo()) p.setCosto(r.costo());
        p.setStockMinimo(r.stockMinimo());
        p.setUnidad(r.unidad());
        p.setFavorito(r.favorito());
        p.setPrecioLibre(Boolean.TRUE.equals(r.precioLibre()));
        p.setCodigoBarras(r.codigoBarras() == null || r.codigoBarras().isBlank() ? null : r.codigoBarras().trim());
        // Sin menudeo no se guardan datos de empaque sueltos: así la base no queda a medias.
        boolean menudeo = Boolean.TRUE.equals(r.permiteMenudeo());
        p.setPermiteMenudeo(menudeo);
        p.setNombreEmpaque(menudeo ? r.nombreEmpaque().trim() : null);
        p.setUnidadesPorEmpaque(menudeo ? r.unidadesPorEmpaque() : null);
        p.setPrecioEmpaque(menudeo ? r.precioEmpaque() : null);
        p.setVentaPorDefecto(menudeo && r.ventaPorDefecto() != null ? r.ventaPorDefecto() : VentaPorDefecto.PREGUNTAR);
    }

    /** Solo para el dueño: incluye costo, stock mínimo y proveedor. */
    public static ProductoFichaResponse toFicha(Producto p, BigDecimal stock) {
        return new ProductoFichaResponse(
                p.getId(),
                p.getNombre(),
                p.getAlias(),
                p.getCategoria() == null ? null : p.getCategoria().getId(),
                p.getProveedorId(),
                p.getPrecioVenta(),
                p.getCosto(),
                p.getStockMinimo(),
                p.getUnidad(),
                p.isFavorito(),
                p.isPrecioLibre(),
                stock,
                !p.isPrecioLibre() && stock.compareTo(p.getStockMinimo()) <= 0,
                p.getCodigoBarras(), p.isPermiteMenudeo(), p.getNombreEmpaque(), p.getUnidadesPorEmpaque(),
                p.getPrecioEmpaque(), p.getVentaPorDefecto());
    }

    /** El stock viene de MovimientoInventarioRepository.stockActual. */
    public static ProductoResponse toResponse(Producto p, BigDecimal stock) {
        return new ProductoResponse(
                p.getId(),
                p.getNombre(),
                p.getAlias(),
                p.getCategoria() == null ? null : p.getCategoria().getId(),
                p.getPrecioVenta(),
                p.getUnidad(),
                p.isFavorito(),
                p.isPrecioLibre(),
                stock,
                !p.isPrecioLibre() && stock.compareTo(p.getStockMinimo()) <= 0, // «Varios» no lleva inventario
                p.getCodigoBarras(), p.isPermiteMenudeo(), p.getNombreEmpaque(), p.getUnidadesPorEmpaque(),
                p.getPrecioEmpaque(), p.getVentaPorDefecto());
    }
}
