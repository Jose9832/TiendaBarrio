package org.surta.backend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.surta.backend.dto.request.AnularVentaRequest;
import org.surta.backend.dto.request.VentaRequest;
import org.surta.backend.dto.response.VentaResponse;
import org.surta.backend.service.VentaService;

import java.util.UUID;

// shortcut: el usuario llega en el header X-Usuario-Id; tomarlo del JWT cuando entre Spring Security.
@RestController
@RequestMapping("/api/ventas")
@RequiredArgsConstructor
public class VentaController {

    private final VentaService ventaService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VentaResponse registrar(@RequestHeader("X-Usuario-Id") UUID usuarioId,
                                   @Valid @RequestBody VentaRequest request) {
        return ventaService.registrar(usuarioId, request);
    }

    @GetMapping("/{id}")
    public VentaResponse obtener(@PathVariable UUID id) {
        return ventaService.obtener(id);
    }

    @PostMapping("/{id}/anular")
    public VentaResponse anular(@RequestHeader("X-Usuario-Id") UUID usuarioId, @PathVariable UUID id,
                                @Valid @RequestBody AnularVentaRequest request) {
        return ventaService.anular(usuarioId, id, request);
    }
}
