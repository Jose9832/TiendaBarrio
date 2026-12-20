package org.surta.backend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.surta.backend.dto.request.AjusteBodegaRequest;
import org.surta.backend.dto.request.MovimientoBodegaRequest;
import org.surta.backend.dto.response.BodegaItemResponse;
import org.surta.backend.service.BodegaService;

import java.util.List;
import java.util.UUID;

/** Bodega. La ve cualquier usuario autenticado (sin costos); solo el dueño mueve mercancía. */
@RestController
@RequestMapping("/api/bodega")
@RequiredArgsConstructor
public class BodegaController {

    private final BodegaService bodegaService;

    @GetMapping
    public List<BodegaItemResponse> listar() {
        return bodegaService.listar();
    }

    @PostMapping("/entradas")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('DUENO')")
    public List<BodegaItemResponse> entrada(@AuthenticationPrincipal Jwt jwt,
                                            @Valid @RequestBody MovimientoBodegaRequest request) {
        return bodegaService.registrarEntrada(UUID.fromString(jwt.getSubject()), request);
    }

    @PostMapping("/ajustes")
    @PreAuthorize("hasRole('DUENO')")
    public BodegaItemResponse ajuste(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AjusteBodegaRequest request) {
        return bodegaService.ajustar(UUID.fromString(jwt.getSubject()), request);
    }

    @PostMapping("/traslados")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('DUENO')")
    public List<BodegaItemResponse> traslado(@AuthenticationPrincipal Jwt jwt,
                                             @Valid @RequestBody MovimientoBodegaRequest request) {
        return bodegaService.trasladar(UUID.fromString(jwt.getSubject()), request);
    }
}
