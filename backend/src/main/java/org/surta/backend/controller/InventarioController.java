package org.surta.backend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.surta.backend.dto.request.EntradaMercanciaRequest;
import org.surta.backend.dto.response.EntradaMercanciaResponse;
import org.surta.backend.dto.response.PedidoSugeridoResponse;
import org.surta.backend.dto.response.ProductoResponse;
import org.surta.backend.dto.response.ProductoSinMovimientoResponse;
import org.surta.backend.service.InventarioService;

import java.util.List;
import java.util.UUID;

/** Inventario. Las alertas las ve cualquiera; lo que muestra costos o los cambia es solo del dueño. */
@RestController
@RequestMapping("/api/inventario")
@RequiredArgsConstructor
public class InventarioController {

    private final InventarioService inventarioService;

    @PostMapping("/entradas")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('DUENO')")
    public EntradaMercanciaResponse registrarEntrada(@AuthenticationPrincipal Jwt jwt,
                                                     @Valid @RequestBody EntradaMercanciaRequest request) {
        return inventarioService.registrarEntrada(UUID.fromString(jwt.getSubject()), request);
    }

    @GetMapping("/alertas")
    public List<ProductoResponse> alertas() {
        return inventarioService.alertas();
    }

    @GetMapping("/sin-movimiento")
    @PreAuthorize("hasRole('DUENO')")
    public List<ProductoSinMovimientoResponse> sinMovimiento(@RequestParam(defaultValue = "30") int dias) {
        return inventarioService.sinMovimiento(dias);
    }

    @GetMapping("/pedido-sugerido")
    @PreAuthorize("hasRole('DUENO')")
    public List<PedidoSugeridoResponse> pedidoSugerido(@RequestParam(required = false) UUID proveedorId) {
        return inventarioService.pedidoSugerido(proveedorId);
    }
}
