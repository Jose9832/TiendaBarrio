package org.surta.backend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.surta.backend.dto.request.CambiarPasswordRequest;
import org.surta.backend.dto.request.CrearCajeroRequest;
import org.surta.backend.dto.response.UsuarioResponse;
import org.surta.backend.service.UsuarioService;

import java.util.List;
import java.util.UUID;

/** Gestión de usuarios: solo el dueño. */
@RestController
@RequestMapping("/api/usuarios")
@RequiredArgsConstructor
@PreAuthorize("hasRole('DUENO')")
public class UsuarioController {

    private final UsuarioService usuarioService;

    @GetMapping
    public List<UsuarioResponse> listar() {
        return usuarioService.listar();
    }

    @PostMapping("/cajeros")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResponse crearCajero(@Valid @RequestBody CrearCajeroRequest request) {
        return usuarioService.crearCajero(request);
    }

    @PutMapping("/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cambiarPassword(@PathVariable UUID id, @Valid @RequestBody CambiarPasswordRequest request) {
        usuarioService.cambiarPassword(id, request);
    }
}
