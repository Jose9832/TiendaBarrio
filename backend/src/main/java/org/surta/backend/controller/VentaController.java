package org.surta.backend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.surta.backend.dto.request.AnularVentaRequest;
import org.surta.backend.dto.request.VentaRequest;
import org.surta.backend.dto.response.VentaResponse;
import org.surta.backend.service.VentaService;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/ventas")
@RequiredArgsConstructor
public class VentaController {

    private final VentaService ventaService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VentaResponse registrar(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody VentaRequest request) {
        return ventaService.registrar(UUID.fromString(jwt.getSubject()), request);
    }

    /** Ventas de un día, p. ej. GET /api/ventas?fecha=2026-12-02 */
    @GetMapping
    public List<VentaResponse> delDia(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return ventaService.delDia(fecha);
    }

    @GetMapping("/{id}")
    public VentaResponse obtener(@PathVariable UUID id) {
        return ventaService.obtener(id);
    }

    @PostMapping("/{id}/anular")
    @PreAuthorize("hasRole('DUENO')")
    public VentaResponse anular(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                @Valid @RequestBody AnularVentaRequest request) {
        return ventaService.anular(UUID.fromString(jwt.getSubject()), id, request);
    }
}
