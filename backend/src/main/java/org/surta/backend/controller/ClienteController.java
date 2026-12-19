package org.surta.backend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.surta.backend.dto.request.AbonoRequest;
import org.surta.backend.dto.request.ClienteRequest;
import org.surta.backend.dto.response.ClienteResponse;
import org.surta.backend.dto.response.ComprasClienteResponse;
import org.surta.backend.dto.response.MovimientoFiadoResponse;
import org.surta.backend.exception.ReglaNegocioException;
import org.surta.backend.service.ClienteService;
import org.surta.backend.service.FiadoService;

import java.util.List;
import java.util.UUID;

/** Vecinos y su cuenta de fiado. Cualquier usuario consulta y recibe abonos; solo el dueño crea y edita (fija el límite). */
@RestController
@RequestMapping("/api/clientes")
@RequiredArgsConstructor
public class ClienteController {

    private final ClienteService clienteService;
    private final FiadoService fiadoService;

    /** Con q busca por nombre o apodo; sin q devuelve los que deben algo. */
    @GetMapping
    public List<ClienteResponse> buscar(@RequestParam(required = false) String q) {
        return clienteService.buscar(q);
    }

    /** Todos los clientes (pestaña Clientes). */
    @GetMapping("/todos")
    public List<ClienteResponse> todos() {
        return clienteService.todos();
    }

    /** Lo que ha comprado: total, número de compras y la lista de ventas. */
    @GetMapping("/{id}/compras")
    public ComprasClienteResponse compras(@PathVariable UUID id) {
        return clienteService.compras(id);
    }

    @GetMapping("/atrasados")
    public List<ClienteResponse> atrasados() {
        return clienteService.atrasados();
    }

    @GetMapping("/{id}")
    public ClienteResponse obtener(@PathVariable UUID id) {
        return clienteService.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('DUENO')")
    public ClienteResponse crear(@Valid @RequestBody ClienteRequest request) {
        return clienteService.crear(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('DUENO')")
    public ClienteResponse actualizar(@PathVariable UUID id, @Valid @RequestBody ClienteRequest request) {
        if (!id.equals(request.id())) throw new ReglaNegocioException("El id de la URL no coincide con el del cuerpo");
        return clienteService.actualizar(id, request);
    }

    @GetMapping("/{id}/movimientos")
    public List<MovimientoFiadoResponse> movimientos(@PathVariable UUID id) {
        return fiadoService.movimientos(id);
    }

    @PostMapping("/{id}/abonos")
    @ResponseStatus(HttpStatus.CREATED)
    public MovimientoFiadoResponse abonar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                          @Valid @RequestBody AbonoRequest request) {
        return fiadoService.abonar(id, UUID.fromString(jwt.getSubject()), request);
    }
}
