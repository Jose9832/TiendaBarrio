package org.surta.backend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.surta.backend.dto.request.ImportarProductosRequest;
import org.surta.backend.dto.request.ProductoRequest;
import org.surta.backend.dto.response.ImportacionResponse;
import org.surta.backend.dto.response.MovimientoProductoResponse;
import org.surta.backend.dto.response.ProductoFichaResponse;
import org.surta.backend.dto.response.ProductoResponse;
import org.surta.backend.exception.ReglaNegocioException;
import org.surta.backend.service.ImportacionService;
import org.surta.backend.service.ProductoService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/productos")
@RequiredArgsConstructor
public class ProductoController {

    private final ProductoService productoService;
    private final ImportacionService importacionService;

    /** Sin q devuelve los favoritos. */
    @GetMapping
    public List<ProductoResponse> buscar(@RequestParam(required = false) String q) {
        return productoService.buscar(q);
    }

    /** Catálogo completo para la caja y el inventario. */
    @GetMapping("/catalogo")
    public List<ProductoResponse> catalogo() {
        return productoService.catalogo();
    }

    /** Con costo, mínimo y proveedor: para editar sin perder datos y ver márgenes. */
    @GetMapping("/fichas")
    @PreAuthorize("hasRole('DUENO')")
    public List<ProductoFichaResponse> fichas() {
        return productoService.fichas();
    }

    @GetMapping("/{id}")
    public ProductoResponse obtener(@PathVariable UUID id) {
        return productoService.obtener(id);
    }

    /** Crear productos y cambiar precios: solo el dueño. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('DUENO')")
    public ProductoResponse crear(@Valid @RequestBody ProductoRequest request) {
        return productoService.crear(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('DUENO')")
    public ProductoResponse actualizar(@PathVariable UUID id, @Valid @RequestBody ProductoRequest request) {
        if (!id.equals(request.id())) throw new ReglaNegocioException("El id de la URL no coincide con el del cuerpo");
        return productoService.actualizar(id, request);
    }

    /** Compras, ventas y demás movimientos del producto, para su ficha. Solo el dueño (trae costos). */
    @GetMapping("/{id}/movimientos")
    @PreAuthorize("hasRole('DUENO')")
    public List<MovimientoProductoResponse> movimientos(@PathVariable UUID id) {
        return productoService.movimientos(id);
    }

    /** Quitar un producto mal creado o que ya no se vende (borrado lógico: las ventas pasadas no cambian). */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('DUENO')")
    public void eliminar(@PathVariable UUID id) {
        productoService.eliminar(id);
    }

    /** Catálogo de otro sistema (Excel/CSV de Tiendatek leído en el navegador): crea o actualiza precios. */
    @PostMapping("/importar")
    @PreAuthorize("hasRole('DUENO')")
    public ImportacionResponse importar(@AuthenticationPrincipal Jwt jwt,
                                        @Valid @RequestBody ImportarProductosRequest request) {
        return importacionService.importar(UUID.fromString(jwt.getSubject()), request);
    }
}
