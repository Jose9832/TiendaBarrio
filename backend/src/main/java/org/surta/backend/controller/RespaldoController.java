package org.surta.backend.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.surta.backend.dto.response.RespaldoResponse;
import org.surta.backend.service.RespaldoService;

import java.util.List;

/** Respaldos de la base: solo el dueño. Restaurar se hace fuera de la app, con pg_restore. */
@RestController
@RequestMapping("/api/respaldos")
@RequiredArgsConstructor
@PreAuthorize("hasRole('DUENO')")
public class RespaldoController {

    private final RespaldoService respaldoService;

    /** Respaldo inmediato, p. ej. antes de actualizar el sistema. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RespaldoResponse respaldar() {
        return respaldoService.respaldar();
    }

    @GetMapping
    public List<RespaldoResponse> listar() {
        return respaldoService.listar();
    }
}
