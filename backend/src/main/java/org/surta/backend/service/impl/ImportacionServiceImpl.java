package org.surta.backend.service.impl;

import org.surta.backend.repository.HistorialPrecioRepository;
import org.surta.backend.domain.HistorialPrecio;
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
import java.math.RoundingMode;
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
    private static final BigDecimal MAX_STOCK = new BigDecimal("999999999.999");

    private final ProductoRepository productos;
    private final CategoriaRepository categorias;
    private final MovimientoInventarioRepository movimientos;
    private final HistorialPrecioRepository historial;

    @Override
    @Transactional
    public ImportacionResponse importar(UUID usuarioId, ImportarProductosRequest request) {
        Instant ahora = Instant.now();
        String referencia = "importacion:" + request.id();
        Map<String, Categoria> categoriasPorNombre = new HashMap<>();
        Map<String, Producto> porCodigo = new HashMap<>();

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

            Producto p = codigo == null ? null : porCodigo.get(codigo);
            if (p == null && codigo != null) p = productos.findByCodigoBarras(codigo).orElse(null);
            if (p == null && nombre != null) {
                List<Producto> mismos = productos.findByNombreNormalizado(nombre);
                if (mismos.size() == 1) {
                    Producto unico = mismos.getFirst();
                    if (codigo == null || unico.getCodigoBarras() == null) p = unico;
                } else if (mismos.size() > 1 && codigo == null) {
                    errores.add(new ImportacionResponse.Error(f.fila(), nombre,
                            "Hay " + mismos.size() + " productos con este nombre; agregue el código de barras"));
                    continue;
                }
            }

            MedidaImportada medida = medida(f.unidad());
            if (p != null && medida.unidad == UnidadMedida.LB && p.getUnidad() != UnidadMedida.LB) {
                errores.add(new ImportacionResponse.Error(f.fila(), nombre,
                        "La unidad de peso no coincide con la del producto existente"));
                continue;
            }
            Long precio;
            Long costo;
            BigDecimal stock;
            try {
                precio = medida.importePorUnidad(f.precioVenta());
                costo = medida.importePorUnidad(f.costo());
                stock = medida.existencia(f.stock());
            } catch (ArithmeticException e) {
                errores.add(new ImportacionResponse.Error(f.fila(), nombre, "Precio o costo fuera de rango al convertir la unidad"));
                continue;
            }
            if (precio == 0 || (p == null && stock != null && stock.compareTo(MAX_STOCK) > 0)) {
                errores.add(new ImportacionResponse.Error(f.fila(), nombre,
                        precio == 0 ? "El precio por libra se redondea a $0" : "Existencia fuera de rango"));
                continue;
            }

            if (p != null) {
                boolean cambio = false;
                long precioAntes = p.getPrecioVenta(), costoAntes = p.getCosto();
                if (p.getPrecioVenta() != precio) { p.setPrecioVenta(precio); cambio = true; }
                if (costo != null && costo > 0 && p.getCosto() != costo) { p.setCosto(costo); cambio = true; }
                if (codigo != null && p.getCodigoBarras() == null) { p.setCodigoBarras(codigo); cambio = true; }
                if (!p.isActivo()) { p.setActivo(true); cambio = true; }
                if (precioAntes != p.getPrecioVenta() || costoAntes != p.getCosto())
                    historial.save(new HistorialPrecio(UUID.randomUUID(), p.getId(), usuarioId, ahora,
                            HistorialPrecio.IMPORTACION, precioAntes, p.getPrecioVenta(), costoAntes, p.getCosto(),
                            p.getPrecioEmpaque(), p.getPrecioEmpaque()));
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
                p.setPrecioVenta(precio);
                p.setCosto(costo == null ? 0 : costo);
                p.setCategoria(categoria(limpiar(f.categoria()), categoriasPorNombre));
                p.setUnidad(medida.unidad);
                productos.save(p);
                if (stock != null && stock.signum() > 0) {
                    movimientos.save(new MovimientoInventario(UUID.randomUUID(), p.getId(), null, usuarioId,
                            TipoMovimiento.INICIAL, stock, p.getCosto(), ahora, referencia, "Importado"));
                }
                creados++;
            }
            if (codigo != null) porCodigo.put(codigo, p);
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

    private static MedidaImportada medida(String texto) {
        String t = limpiar(texto);
        if (t == null) return MedidaImportada.UNIDAD;
        String u = t.toUpperCase(Locale.ROOT).replaceAll("[^A-Z]", "");
        return switch (u) {
            case "KG", "KILO", "KILOS", "KILOGRAMO", "KILOGRAMOS" -> MedidaImportada.KILOGRAMO;
            case "G", "GR", "GRAMO", "GRAMOS" -> MedidaImportada.GRAMO;
            case "LB", "LIBRA", "LIBRAS", "GRAMAJE", "PESO", "ALPESO" -> MedidaImportada.LIBRA;
            default -> MedidaImportada.UNIDAD;
        };
    }

    private enum MedidaImportada {
        UNIDAD(UnidadMedida.UND, "1"), LIBRA(UnidadMedida.LB, "1"),
        KILOGRAMO(UnidadMedida.LB, "2"), GRAMO(UnidadMedida.LB, "0.002");

        private final UnidadMedida unidad;
        private final BigDecimal librasPorMedida;

        MedidaImportada(UnidadMedida unidad, String librasPorMedida) {
            this.unidad = unidad;
            this.librasPorMedida = new BigDecimal(librasPorMedida);
        }

        Long importePorUnidad(Long importe) {
            return importe == null ? null
                    : BigDecimal.valueOf(importe).divide(librasPorMedida, 0, RoundingMode.HALF_UP).longValueExact();
        }

        BigDecimal existencia(BigDecimal cantidad) {
            return cantidad == null ? null : cantidad.multiply(librasPorMedida).setScale(3, RoundingMode.HALF_UP);
        }
    }

    private static String limpiar(String s) {
        if (s == null) return null;
        String t = s.trim().replaceAll("\\s+", " ");
        return t.isEmpty() ? null : t;
    }
}
