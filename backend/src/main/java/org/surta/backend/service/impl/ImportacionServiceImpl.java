package org.surta.backend.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.surta.backend.domain.*;
import org.surta.backend.dto.request.ImportarProductosRequest;
import org.surta.backend.dto.response.ImportacionResponse;
import org.surta.backend.repository.CategoriaRepository;
import org.surta.backend.repository.MovimientoInventarioRepository;
import org.surta.backend.repository.ProductoRepository;
import org.surta.backend.service.ImportacionService;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

/**
 * Importa el catálogo de otro sistema (Tiendatek u otro que exporte a Excel/CSV).
 * Busca cada fila por código de barras y, si no, por nombre exacto (sin mayúsculas ni espacios de los lados):
 * - si existe, actualiza precio de venta y costo (no toca el stock: eso es de las entradas);
 * - si no, crea el producto (por libra si la unidad es de peso), la categoría si hace falta y el stock
 *   con un movimiento INICIAL.
 * Repetir la misma importación no duplica nada: la segunda vez todos los productos ya existen.
 */
@Service
@RequiredArgsConstructor
public class ImportacionServiceImpl implements ImportacionService {

    private static final int MAX_NOMBRE = 120;
    private static final int MAX_CODIGO = 60;
    private static final int MAX_CATEGORIA = 80;

    private final ProductoRepository productos;
    private final CategoriaRepository categorias;
    private final MovimientoInventarioRepository movimientos;

    @Override
    @Transactional
    public ImportacionResponse importar(UUID usuarioId, ImportarProductosRequest request) {
        Instant ahora = Instant.now();
        String referencia = "importacion:" + request.id();
        Map<String, Categoria> categoriasPorNombre = new HashMap<>();
        // Filas repetidas en el mismo archivo apuntan al producto ya visto (no se crea dos veces).
        Map<String, Producto> vistos = new HashMap<>();

        int creados = 0, actualizados = 0, sinCambios = 0;
        List<ImportacionResponse.Error> errores = new ArrayList<>();

        for (ImportarProductosRequest.Fila f : request.filas()) {
            String nombre = limpiar(f.nombre());
            String codigo = limpiar(f.codigoBarras());
            String error = validar(f, nombre, codigo);
            if (error != null) {
                errores.add(new ImportacionResponse.Error(f.fila(), nombre, error));
                continue;
            }

            Producto p = buscar(codigo, nombre, vistos);
            if (p == null && codigo == null && nombre != null) {
                List<Producto> mismos = productos.findByNombreNormalizado(nombre);
                if (mismos.size() > 1) {
                    errores.add(new ImportacionResponse.Error(f.fila(), nombre,
                            "Hay " + mismos.size() + " productos con este nombre; agregue el código de barras"));
                    continue;
                }
            }

            if (p != null) {
                boolean cambio = false;
                if (p.getPrecioVenta() != f.precioVenta()) { p.setPrecioVenta(f.precioVenta()); cambio = true; }
                if (f.costo() != null && f.costo() > 0 && p.getCosto() != f.costo()) { p.setCosto(f.costo()); cambio = true; }
                if (codigo != null && p.getCodigoBarras() == null) { p.setCodigoBarras(codigo); cambio = true; }
                if (!p.isActivo()) { p.setActivo(true); cambio = true; }
                if (cambio) actualizados++; else sinCambios++;
            } else {
                if (nombre == null) {
                    errores.add(new ImportacionResponse.Error(f.fila(), codigo, "Producto nuevo sin nombre"));
                    continue;
                }
                p = new Producto();
                p.setId(UUID.randomUUID());
                p.setNombre(nombre);
                p.setCodigoBarras(codigo);
                p.setPrecioVenta(f.precioVenta());
                p.setCosto(f.costo() == null ? 0 : f.costo());
                p.setCategoria(categoria(limpiar(f.categoria()), categoriasPorNombre));
                p.setUnidad(unidad(f.unidad()));
                productos.save(p);
                if (f.stock() != null && f.stock().signum() > 0) {
                    movimientos.save(new MovimientoInventario(UUID.randomUUID(), p.getId(), null, usuarioId,
                            TipoMovimiento.INICIAL, f.stock(), p.getCosto(), ahora, referencia, "Importado"));
                }
                creados++;
            }
            if (codigo != null) vistos.put("c:" + codigo, p);
            vistos.put("n:" + p.getNombre().trim().toLowerCase(Locale.ROOT), p);
        }
        return new ImportacionResponse(creados, actualizados, sinCambios, errores);
    }

    private static String validar(ImportarProductosRequest.Fila f, String nombre, String codigo) {
        if (nombre == null && codigo == null) return "Sin nombre ni código";
        if (nombre != null && nombre.length() > MAX_NOMBRE) return "El nombre pasa de " + MAX_NOMBRE + " letras";
        if (codigo != null && codigo.length() > MAX_CODIGO) return "El código pasa de " + MAX_CODIGO + " caracteres";
        if (f.precioVenta() == null || f.precioVenta() <= 0) return "Precio de venta en $0 o inválido";
        if (f.costo() != null && f.costo() < 0) return "Costo negativo";
        if (f.stock() != null && f.stock().signum() < 0) return "Existencia negativa";
        if (f.stock() != null && f.stock().scale() > 3) return "Existencia con más de 3 decimales";
        return null;
    }

    private Producto buscar(String codigo, String nombre, Map<String, Producto> vistos) {
        if (codigo != null) {
            Producto p = vistos.get("c:" + codigo);
            if (p != null) return p;
            Optional<Producto> porCodigo = productos.findByCodigoBarras(codigo);
            if (porCodigo.isPresent()) return porCodigo.get();
        }
        if (nombre == null) return null;
        Producto p = vistos.get("n:" + nombre.toLowerCase(Locale.ROOT));
        if (p != null) return p;
        List<Producto> mismos = productos.findByNombreNormalizado(nombre);
        if (mismos.size() != 1) return null;
        Producto unico = mismos.getFirst();
        // Con código en el archivo, solo se toma por nombre si el producto aún no tiene otro código.
        if (codigo != null && unico.getCodigoBarras() != null && !unico.getCodigoBarras().equals(codigo)) return null;
        return unico;
    }

    private Categoria categoria(String nombre, Map<String, Categoria> cache) {
        if (nombre == null) return null;
        String recortado = nombre.length() > MAX_CATEGORIA ? nombre.substring(0, MAX_CATEGORIA) : nombre;
        return cache.computeIfAbsent(recortado.toLowerCase(Locale.ROOT), k -> categorias.findByNombreIgnoreCase(recortado)
                .orElseGet(() -> {
                    Categoria c = new Categoria();
                    c.setId(UUID.randomUUID());
                    c.setNombre(recortado);
                    return categorias.save(c);
                }));
    }

    /** Lo que se vende al peso (KG, gramos, «GRAMAJE», libra) entra por libra; lo demás por unidad. */
    static UnidadMedida unidad(String texto) {
        String t = limpiar(texto);
        if (t == null) return UnidadMedida.UND;
        String u = t.toUpperCase(Locale.ROOT).replaceAll("[^A-Z]", "");
        return switch (u) {
            case "LB", "LIBRA", "LIBRAS", "KG", "KILO", "KILOS", "KILOGRAMO", "G", "GR", "GRAMO", "GRAMOS", "GRAMAJE", "PESO", "ALPESO" -> UnidadMedida.LB;
            default -> UnidadMedida.UND;
        };
    }

    private static String limpiar(String s) {
        if (s == null) return null;
        String t = s.trim().replaceAll("\\s+", " ");
        return t.isEmpty() ? null : t;
    }
}
