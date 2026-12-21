package org.surta.backend.service.impl;

import lombok.extern.slf4j.Slf4j;
import java.time.Instant;
import org.surta.backend.security.UsuarioActual;
import org.surta.backend.repository.HistorialPrecioRepository;
import org.surta.backend.domain.HistorialPrecio;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.surta.backend.domain.Categoria;
import org.surta.backend.domain.MovimientoInventario;
import org.surta.backend.domain.Producto;
import org.surta.backend.domain.UnidadMedida;
import org.surta.backend.dto.request.ProductoRequest;
import org.surta.backend.dto.response.MovimientoProductoResponse;
import org.surta.backend.dto.response.ProductoFichaResponse;
import org.surta.backend.dto.response.ProductoResponse;
import org.surta.backend.exception.RecursoNoEncontradoException;
import org.surta.backend.exception.ReglaNegocioException;
import org.surta.backend.mapper.ProductoMapper;
import org.surta.backend.repository.CategoriaRepository;
import org.surta.backend.repository.MovimientoInventarioRepository;
import org.surta.backend.repository.ProductoRepository;
import org.surta.backend.repository.ProveedorRepository;
import org.surta.backend.repository.UsuarioRepository;
import org.surta.backend.service.ProductoService;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductoServiceImpl implements ProductoService {

    private final ProductoRepository productos;
    private final CategoriaRepository categorias;
    private final MovimientoInventarioRepository movimientos;
    private final ProveedorRepository proveedores;
    private final UsuarioRepository usuarios;
    private final HistorialPrecioRepository historial;

    @Override
    @Transactional
    public ProductoResponse crear(ProductoRequest request) {
        var existente = productos.findById(request.id());
        if (existente.isPresent()) return respuesta(existente.get()); // reintento: no se duplica
        validar(request, null);
        return respuesta(productos.save(ProductoMapper.toEntity(request, categoria(request.categoriaId()))));
    }

    @Override
    @Transactional
    public ProductoResponse actualizar(UUID id, ProductoRequest request) {
        Producto p = buscarEntidad(id);
        validar(request, id);
        // Un producto de precio libre no lleva inventario: si tiene stock, ese stock quedaría congelado y fuera de todo.
        if (Boolean.TRUE.equals(request.precioLibre()) && !p.isPrecioLibre()) {
            BigDecimal stock = movimientos.stockActual(id);
            if (stock.signum() != 0)
                throw new ReglaNegocioException("«" + p.getNombre() + "» tiene " + stock.stripTrailingZeros().toPlainString()
                        + " en inventario y no puede pasar a precio libre. Cree un producto nuevo de precio libre");
        }
        long precioAntes = p.getPrecioVenta(), costoAntes = p.getCosto();
        Long empaqueAntes = p.getPrecioEmpaque();
        ProductoMapper.actualizar(p, request, categoria(request.categoriaId()));
        if (precioAntes != p.getPrecioVenta() || costoAntes != p.getCosto() || !Objects.equals(empaqueAntes, p.getPrecioEmpaque())) {
            historial.save(new HistorialPrecio(UUID.randomUUID(), p.getId(), UsuarioActual.id(), Instant.now(),
                    HistorialPrecio.EDICION, precioAntes, p.getPrecioVenta(), costoAntes, p.getCosto(),
                    empaqueAntes, p.getPrecioEmpaque()));
            log.info("auditoria accion=cambio_precio producto={} precio={}->{} costo={}->{} empaque={}->{} usuario={}",
                    p.getId(), precioAntes, p.getPrecioVenta(), costoAntes, p.getCosto(), empaqueAntes, p.getPrecioEmpaque(),
                    UsuarioActual.describir());
        }
        return respuesta(p);
    }

    @Override
    @Transactional
    public void eliminar(UUID id) {
        Producto p = buscarEntidad(id);
        p.setActivo(false);
        p.setFavorito(false);
        p.setCodigoBarras(null); // el índice único no distingue activos: se libera para otro producto
        log.info("auditoria accion=eliminar_producto producto={} nombre=\"{}\" usuario={}", p.getId(),
                p.getNombre().replaceAll("[\\r\\n\"]", " "), UsuarioActual.describir());
    }

    @Override
    public List<MovimientoProductoResponse> movimientos(UUID id) {
        buscarEntidad(id);
        List<MovimientoInventario> lista = movimientos.findTop300ByProductoIdOrderByFechaDesc(id);
        Map<UUID, String> nombresProv = new HashMap<>();
        proveedores.findAllById(lista.stream().map(MovimientoInventario::getProveedorId).filter(Objects::nonNull).distinct().toList())
                .forEach(p -> nombresProv.put(p.getId(), p.getNombre()));
        Map<UUID, String> nombresUsu = new HashMap<>();
        usuarios.findAllById(lista.stream().map(MovimientoInventario::getUsuarioId).filter(Objects::nonNull).distinct().toList())
                .forEach(u -> nombresUsu.put(u.getId(), u.getNombre()));
        return lista.stream().map(m -> new MovimientoProductoResponse(
                m.getId(), m.getFecha(), m.getTipo(), m.getCantidad(), m.getCostoUnitario(), m.getCostoTotalCompra(),
                nombresProv.get(m.getProveedorId()), nombresUsu.get(m.getUsuarioId()), ventaDe(m.getReferencia()), m.getNota()
        )).toList();
    }

    /** La referencia es «venta:<id>» al vender y «anulacion:<id>» al anular. */
    private static UUID ventaDe(String referencia) {
        if (referencia == null) return null;
        int i = referencia.indexOf(':');
        if (i < 0) return null;
        String tipo = referencia.substring(0, i);
        if (!tipo.equals("venta") && !tipo.equals("anulacion")) return null;
        try { return UUID.fromString(referencia.substring(i + 1)); } catch (IllegalArgumentException e) { return null; }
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

    /** Reglas que no caben en las anotaciones del request: empaque completo y código sin repetir. */
    private void validar(ProductoRequest r, UUID idPropio) {
        if (Boolean.TRUE.equals(r.permiteMenudeo())) {
            if (r.unidad() != UnidadMedida.UND || Boolean.TRUE.equals(r.precioLibre()))
                throw new ReglaNegocioException("La venta por empaque es solo para productos que se venden por unidad");
            if (r.nombreEmpaque() == null || r.nombreEmpaque().isBlank())
                throw new ReglaNegocioException("Escriba el nombre del empaque (cubeta, blíster, cartón…)");
            if (r.unidadesPorEmpaque() == null || r.unidadesPorEmpaque() < 2)
                throw new ReglaNegocioException("El empaque debe traer al menos 2 unidades");
            if (r.precioEmpaque() == null || r.precioEmpaque() <= 0)
                throw new ReglaNegocioException("Escriba el precio del empaque completo");
        }
        if (r.codigoBarras() != null && !r.codigoBarras().isBlank()) {
            productos.findByCodigoBarras(r.codigoBarras().trim())
                    .filter(otro -> !otro.getId().equals(idPropio))
                    .ifPresent(otro -> {
                        throw new ReglaNegocioException("El código " + r.codigoBarras().trim()
                                + " ya es de «" + otro.getNombre() + "»");
                    });
        }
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
