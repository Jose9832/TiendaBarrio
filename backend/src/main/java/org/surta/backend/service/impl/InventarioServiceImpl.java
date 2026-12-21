package org.surta.backend.service.impl;

import org.surta.backend.repository.OperacionRegistradaRepository;
import org.surta.backend.domain.OperacionRegistrada;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.surta.backend.domain.MovimientoInventario;
import org.surta.backend.domain.Producto;
import org.surta.backend.domain.Proveedor;
import org.surta.backend.domain.TipoMovimiento;
import org.surta.backend.dto.request.EntradaMercanciaRequest;
import org.surta.backend.dto.response.EntradaMercanciaResponse;
import org.surta.backend.dto.response.PedidoSugeridoResponse;
import org.surta.backend.dto.response.ProductoResponse;
import org.surta.backend.dto.response.ProductoSinMovimientoResponse;
import org.surta.backend.exception.RecursoNoEncontradoException;
import org.surta.backend.exception.ReglaNegocioException;
import org.surta.backend.mapper.ProductoMapper;
import org.surta.backend.repository.MovimientoInventarioRepository;
import org.surta.backend.repository.ProductoRepository;
import org.surta.backend.repository.ProveedorRepository;
import org.surta.backend.service.InventarioService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InventarioServiceImpl implements InventarioService {

    private final MovimientoInventarioRepository movimientos;
    private final OperacionRegistradaRepository operaciones;
    private final ProductoRepository productos;
    private final ProveedorRepository proveedores;

    /** Días de ventas que se miran para sugerir cuánto pedir. */
    @Value("${pos.inventario.dias-pedido:7}")
    private int diasPedido;

    @Override
    @Transactional
    public EntradaMercanciaResponse registrarEntrada(UUID usuarioId, EntradaMercanciaRequest request) {
        String referencia = "entrada:" + request.id();
        List<MovimientoInventario> previos = movimientos.findByReferencia(referencia);
        if (!previos.isEmpty()) return respuesta(request.id(), previos);
        // Dos envíos simultáneos del mismo id pasan los dos la consulta de arriba: la llave primaria
        // de esta marca hace esperar al segundo y luego lo rechaza (409), así el stock no sube dos veces.
        operaciones.saveAndFlush(new OperacionRegistrada(referencia, Instant.now()));

        if (request.proveedorId() != null && !proveedores.existsById(request.proveedorId()))
            throw new RecursoNoEncontradoException("Proveedor", request.proveedorId());

        Instant ahora = Instant.now();
        List<MovimientoInventario> nuevos = new ArrayList<>();
        for (EntradaMercanciaRequest.Item item : request.items()) {
            Producto p = productos.findByIdForUpdate(item.productoId())
                    .orElseThrow(() -> new RecursoNoEncontradoException("Producto", item.productoId()));
            if (p.isPrecioLibre())
                throw new ReglaNegocioException("«" + p.getNombre() + "» es de precio libre y no lleva inventario");
            // El stock siempre se expresa en unidades. La compra guarda el monto de origen.
            BigDecimal cantidad = item.cantidad();
            Long costoTotal = null;
            if (Boolean.TRUE.equals(item.porEmpaque())) {
                if (!p.isPermiteMenudeo())
                    throw new ReglaNegocioException("«" + p.getNombre() + "» no tiene empaque configurado");
                int u = p.getUnidadesPorEmpaque();
                cantidad = cantidad.multiply(BigDecimal.valueOf(u));
                p.registrarCostoPorEmpaque(item.costoUnitario(), u);
                costoTotal = item.cantidad().multiply(BigDecimal.valueOf(item.costoUnitario()))
                        .setScale(0, RoundingMode.HALF_UP).longValueExact();
            } else {
                p.setCosto(item.costoUnitario());
            }
            nuevos.add(movimientos.save(new MovimientoInventario(UUID.randomUUID(), p.getId(), request.proveedorId(),
                    usuarioId, TipoMovimiento.COMPRA, cantidad, p.getCosto(), ahora, referencia,
                    request.nota(), costoTotal)));
        }
        movimientos.flush(); // el stock que se devuelve debe incluir esta entrada
        return respuesta(request.id(), nuevos);
    }

    private EntradaMercanciaResponse respuesta(UUID id, List<MovimientoInventario> movs) {
        long total = 0;
        List<EntradaMercanciaResponse.Item> items = new ArrayList<>();
        for (MovimientoInventario m : movs) {
            String nombre = productos.findById(m.getProductoId()).map(Producto::getNombre).orElse(null);
            long costo = m.getCostoUnitario() == null ? 0 : m.getCostoUnitario();
            total += m.getCostoTotalCompra() != null ? m.getCostoTotalCompra()
                    : m.getCantidad().multiply(BigDecimal.valueOf(costo)).setScale(0, RoundingMode.HALF_UP).longValueExact();
            items.add(new EntradaMercanciaResponse.Item(m.getProductoId(), nombre, m.getCantidad(), costo,
                    movimientos.stockActual(m.getProductoId())));
        }
        MovimientoInventario primero = movs.getFirst();
        return new EntradaMercanciaResponse(id, primero.getProveedorId(), primero.getFecha(), items, total);
    }

    @Override
    public List<ProductoResponse> alertas() {
        Map<UUID, BigDecimal> stock = stockPorProducto();
        return productos.findByActivoTrueAndPrecioLibreFalseOrderByNombre().stream()
                .map(p -> ProductoMapper.toResponse(p, stock.getOrDefault(p.getId(), BigDecimal.ZERO)))
                .filter(ProductoResponse::seEstaAcabando)
                .toList();
    }

    @Override
    public List<ProductoSinMovimientoResponse> sinMovimiento(int dias) {
        if (dias < 1 || dias > 365) throw new ReglaNegocioException("Los días deben estar entre 1 y 365");
        Instant desde = Instant.now().minus(Duration.ofDays(dias));
        Map<UUID, BigDecimal> stock = stockPorProducto();
        Map<UUID, Instant> ultimaVenta = new HashMap<>();
        for (Object[] f : movimientos.ultimaVentaPorProducto()) ultimaVenta.put((UUID) f[0], (Instant) f[1]);

        return productos.findByActivoTrueAndPrecioLibreFalseOrderByNombre().stream()
                .filter(p -> stock.getOrDefault(p.getId(), BigDecimal.ZERO).signum() > 0)
                .filter(p -> ultimaVenta.get(p.getId()) == null || ultimaVenta.get(p.getId()).isBefore(desde))
                .map(p -> {
                    BigDecimal s = stock.get(p.getId());
                    long quieto = p.costoParaCantidad(s);
                    return new ProductoSinMovimientoResponse(p.getId(), p.getNombre(), s, ultimaVenta.get(p.getId()), quieto);
                })
                .sorted(Comparator.comparingLong(ProductoSinMovimientoResponse::costoInmovilizado).reversed())
                .toList();
    }

    @Override
    public List<PedidoSugeridoResponse> pedidoSugerido(UUID proveedorId) {
        Map<UUID, BigDecimal> stock = stockPorProducto();
        Map<UUID, BigDecimal> vendido = new HashMap<>();
        for (Object[] f : movimientos.vendidoPorProductoDesde(Instant.now().minus(Duration.ofDays(diasPedido))))
            vendido.put((UUID) f[0], (BigDecimal) f[1]);

        // LinkedHashMap: conserva el orden por nombre de producto dentro de cada proveedor.
        Map<Optional<UUID>, List<PedidoSugeridoResponse.Item>> porProveedor = new LinkedHashMap<>();
        for (Producto p : productos.findByActivoTrueAndPrecioLibreFalseOrderByNombre()) {
            if (proveedorId != null && !proveedorId.equals(p.getProveedorId())) continue;
            BigDecimal s = stock.getOrDefault(p.getId(), BigDecimal.ZERO);
            if (s.compareTo(p.getStockMinimo()) > 0) continue; // no se está acabando
            BigDecimal v = vendido.getOrDefault(p.getId(), BigDecimal.ZERO);
            BigDecimal sugerido = cantidadSugerida(s, p.getStockMinimo(), v);
            if (sugerido.signum() <= 0) continue;
            long costo = p.costoParaCantidad(sugerido);
            porProveedor.computeIfAbsent(Optional.ofNullable(p.getProveedorId()), k -> new ArrayList<>())
                    .add(new PedidoSugeridoResponse.Item(p.getId(), p.getNombre(), s, p.getStockMinimo(), v,
                            sugerido, p.getCosto(), costo));
        }

        Map<UUID, Proveedor> nombres = proveedores.findAllById(porProveedor.keySet().stream()
                .flatMap(Optional::stream).toList()).stream().collect(Collectors.toMap(Proveedor::getId, x -> x));
        return porProveedor.entrySet().stream().map(e -> {
            Proveedor prov = e.getKey().map(nombres::get).orElse(null);
            long total = e.getValue().stream().mapToLong(PedidoSugeridoResponse.Item::costoEstimado).sum();
            return new PedidoSugeridoResponse(e.getKey().orElse(null),
                    prov == null ? "Sin proveedor" : prov.getNombre(), prov == null ? null : prov.getTelefono(),
                    e.getValue(), total);
        }).sorted(Comparator.comparing(PedidoSugeridoResponse::proveedor)).toList();
    }

    /**
     * Cuánto pedir: hasta llegar al mayor entre el doble del mínimo y lo vendido en los días de
     * referencia, redondeado hacia arriba a unidades enteras (no se piden 2,3 cajas).
     */
    static BigDecimal cantidadSugerida(BigDecimal stock, BigDecimal minimo, BigDecimal vendidoReciente) {
        BigDecimal objetivo = minimo.multiply(BigDecimal.TWO).max(vendidoReciente);
        return objetivo.subtract(stock).max(BigDecimal.ZERO).setScale(0, RoundingMode.CEILING);
    }

    private Map<UUID, BigDecimal> stockPorProducto() {
        Map<UUID, BigDecimal> stock = new HashMap<>();
        for (Object[] f : movimientos.stockPorProducto()) stock.put((UUID) f[0], (BigDecimal) f[1]);
        return stock;
    }
}
