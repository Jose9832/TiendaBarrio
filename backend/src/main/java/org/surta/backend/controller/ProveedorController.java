package org.surta.backend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.surta.backend.dto.request.ProveedorRequest;
import org.surta.backend.dto.response.ProveedorResponse;
import org.surta.backend.exception.ReglaNegocioException;
import org.surta.backend.service.ProveedorService;

import java.util.List;
import java.util.UUID;

/** Proveedores: solo el dueño. */
@RestController
@RequestMapping("/api/proveedores")
@RequiredArgsConstructor
@PreAuthorize("hasRole('DUENO')")
public class ProveedorController {

    private final ProveedorService proveedorService;

    @GetMapping
    public List<ProveedorResponse> listar() {
        return proveedorService.listar();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProveedorResponse crear(@Valid @RequestBody ProveedorRequest request) {
        return proveedorService.crear(request);
    }

    @PutMapping("/{id}")
    public ProveedorResponse actualizar(@PathVariable UUID id, @Valid @RequestBody ProveedorRequest request) {
        if (!id.equals(request.id())) throw new ReglaNegocioException("El id de la URL no coincide con el del cuerpo");
        return proveedorService.actualizar(id, request);
    }
}
