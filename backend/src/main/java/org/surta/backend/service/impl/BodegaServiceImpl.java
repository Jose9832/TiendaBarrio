package org.surta.backend.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.surta.backend.domain.*;
import org.surta.backend.dto.request.AjusteBodegaRequest;
import org.surta.backend.dto.request.MovimientoBodegaRequest;
import org.surta.backend.dto.response.BodegaItemResponse;
import org.surta.backend.exception.RecursoNoEncontradoException;
import org.surta.backend.exception.ReglaNegocioException;
import org.surta.backend.repository.MovimientoBodegaRepository;
import org.surta.backend.repository.MovimientoInventarioRepository;
import org.surta.backend.repository.ProductoRepository;
import org.surta.backend.service.BodegaService;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BodegaServiceImpl implements BodegaService {

    private final MovimientoBodegaRepository bodega;
    private final MovimientoInventarioRepository tienda;
    private final ProductoRepository productos;

    @Override
    public List<BodegaItemResponse> listar() {
        Map<UUID, BigDecimal> enBodega = stockPorProducto(bodega.stockPorProducto());
        Map<UUID, BigDecimal> enTienda = stockPorProducto(tienda.stockPorProducto());
        return productos.findByActivoTrueAndPrecioLibreFalseOrderByNombre().stream()
                .map(p -> item(p, enBodega.getOrDefault(p.getId(), BigDecimal.ZERO),
                        enTienda.getOrDefault(p.getId(), BigDecimal.ZERO)))
                .toList();
    }

    @Override
    @Transactional
    public List<BodegaItemResponse> registrarEntrada(UUID usuarioId, MovimientoBodegaRequest request) {
        String referencia = "entrada-bodega:" + request.id();
        if (!bodega.findByReferencia(referencia).isEmpty()) return respuesta(request);

        Instant ahora = Instant.now();
        for (var e : agrupar(request).entrySet()) {
            Producto p = productoQueLlevaInventario(e.getKey());
            bodega.save(new MovimientoBodega(UUID.randomUUID(), p.getId(), usuarioId, TipoMovimientoBodega.ENTRADA,
                    e.getValue(), ahora, referencia, request.nota()));
        }
        bodega.flush();
        return respuesta(request);
    }

    @Override
    @Transactional
    public BodegaItemResponse ajustar(UUID usuarioId, AjusteBodegaRequest request) {
        String referencia = "ajuste-bodega:" + request.id();
        Producto p = productoQueLlevaInventario(request.productoId());
        if (bodega.findByReferencia(referencia).isEmpty()) {
            BigDecimal diferencia = request.stockReal().subtract(bodega.stockActual(p.getId()));
            if (diferencia.signum() != 0) {
                bodega.saveAndFlush(new MovimientoBodega(UUID.randomUUID(), p.getId(), usuarioId,
                        TipoMovimientoBodega.AJUSTE, diferencia, Instant.now(), referencia, request.nota()));
            }
        }
        return item(p, bodega.stockActual(p.getId()), tienda.stockActual(p.getId()));
    }

    @Override
    @Transactional
    public List<BodegaItemResponse> trasladar(UUID usuarioId, MovimientoBodegaRequest request) {
        String referencia = "traslado:" + request.id();
        if (!bodega.findByReferencia(referencia).isEmpty()) return respuesta(request);

        Instant ahora = Instant.now();
        for (var e : agrupar(request).entrySet()) {
            Producto p = productoQueLlevaInventario(e.getKey()); // bloquea el producto: dos traslados no se pisan
            BigDecimal hay = bodega.stockActual(p.getId());
            if (hay.compareTo(e.getValue()) < 0)
                throw new ReglaNegocioException("En bodega hay " + hay.stripTrailingZeros().toPlainString()
                        + " de «" + p.getNombre() + "» y se quieren trasladar " + e.getValue().stripTrailingZeros().toPlainString());
            bodega.save(new MovimientoBodega(UUID.randomUUID(), p.getId(), usuarioId, TipoMovimientoBodega.TRASLADO,
                    e.getValue().negate(), ahora, referencia, request.nota()));
            tienda.save(new MovimientoInventario(UUID.randomUUID(), p.getId(), null, usuarioId, TipoMovimiento.TRASLADO,
                    e.getValue(), p.getCosto(), ahora, referencia, request.nota()));
        }
        bodega.flush();
        tienda.flush();
        return respuesta(request);
    }

    /** Suma las cantidades si un mismo producto viene repetido, respetando el orden de llegada. */
    private static Map<UUID, BigDecimal> agrupar(MovimientoBodegaRequest request) {
        Map<UUID, BigDecimal> porProducto = new LinkedHashMap<>();
        for (var i : request.items()) porProducto.merge(i.productoId(), i.cantidad(), BigDecimal::add);
        return porProducto;
    }

    private Producto productoQueLlevaInventario(UUID id) {
        Producto p = productos.findByIdForUpdate(id)
                .filter(Producto::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto", id));
        if (p.isPrecioLibre())
            throw new ReglaNegocioException("«" + p.getNombre() + "» es de precio libre y no lleva inventario");
        return p;
    }

    private List<BodegaItemResponse> respuesta(MovimientoBodegaRequest request) {
        return agrupar(request).keySet().stream()
                .map(id -> productos.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Producto", id)))
                .map(p -> item(p, bodega.stockActual(p.getId()), tienda.stockActual(p.getId())))
                .toList();
    }

    private static BodegaItemResponse item(Producto p, BigDecimal enBodega, BigDecimal enTienda) {
        return new BodegaItemResponse(p.getId(), p.getNombre(), p.getAlias(), p.getCodigoBarras(), p.getUnidad(),
                enBodega, enTienda);
    }

    private static Map<UUID, BigDecimal> stockPorProducto(List<Object[]> filas) {
        Map<UUID, BigDecimal> stock = new HashMap<>();
        for (Object[] f : filas) stock.put((UUID) f[0], (BigDecimal) f[1]);
        return stock;
    }
}
