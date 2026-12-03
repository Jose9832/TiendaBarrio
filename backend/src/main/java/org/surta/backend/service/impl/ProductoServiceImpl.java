package org.surta.backend.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.surta.backend.domain.Categoria;
import org.surta.backend.domain.Producto;
import org.surta.backend.dto.request.ProductoRequest;
import org.surta.backend.dto.response.ProductoFichaResponse;
import org.surta.backend.dto.response.ProductoResponse;
import org.surta.backend.exception.RecursoNoEncontradoException;
import org.surta.backend.exception.ReglaNegocioException;
import org.surta.backend.mapper.ProductoMapper;
import org.surta.backend.repository.CategoriaRepository;
import org.surta.backend.repository.MovimientoInventarioRepository;
import org.surta.backend.repository.ProductoRepository;
import org.surta.backend.service.ProductoService;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductoServiceImpl implements ProductoService {

    private final ProductoRepository productos;
    private final CategoriaRepository categorias;
    private final MovimientoInventarioRepository movimientos;

    @Override
    @Transactional
    public ProductoResponse crear(ProductoRequest request) {
        Producto p = productos.findById(request.id())
                .orElseGet(() -> productos.save(ProductoMapper.toEntity(request, categoria(request.categoriaId()))));
        return respuesta(p);
    }

    @Override
    @Transactional
    public ProductoResponse actualizar(UUID id, ProductoRequest request) {
        Producto p = buscarEntidad(id);
        // Un producto de precio libre no lleva inventario: si tiene stock, ese stock quedaría congelado y fuera de todo.
        if (Boolean.TRUE.equals(request.precioLibre()) && !p.isPrecioLibre()) {
            BigDecimal stock = movimientos.stockActual(id);
            if (stock.signum() != 0)
                throw new ReglaNegocioException("«" + p.getNombre() + "» tiene " + stock.stripTrailingZeros().toPlainString()
                        + " en inventario y no puede pasar a precio libre. Cree un producto nuevo de precio libre");
        }
        ProductoMapper.actualizar(p, request, categoria(request.categoriaId()));
        return respuesta(p);
    }

    @Override
    public ProductoResponse obtener(UUID id) {
        return respuesta(buscarEntidad(id));
    }

    // shortcut: una consulta de stock por producto; pasar a una sola consulta agrupada si la lista se vuelve lenta.
    @Override
    public List<ProductoResponse> buscar(String texto) {
        var lista = texto == null || texto.isBlank()
                ? productos.findByFavoritoTrueAndActivoTrueOrderByNombre()
                : productos.buscar(texto.trim());
        return lista.stream().map(this::respuesta).toList();
    }

    @Override
    public List<ProductoResponse> catalogo() {
        return productos.findByActivoTrueOrderByNombre().stream().map(this::respuesta).toList();
    }

    @Override
    public List<ProductoFichaResponse> fichas() {
        return productos.findByActivoTrueOrderByNombre().stream()
                .map(p -> ProductoMapper.toFicha(p, movimientos.stockActual(p.getId())))
                .toList();
    }

    private Producto buscarEntidad(UUID id) {
        return productos.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Producto", id));
    }

    private Categoria categoria(UUID id) {
        return id == null ? null
                : categorias.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Categoría", id));
    }

    private ProductoResponse respuesta(Producto p) {
        return ProductoMapper.toResponse(p, movimientos.stockActual(p.getId()));
    }
}
