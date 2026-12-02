package org.surta.backend.service;

import org.surta.backend.dto.request.CambiarPasswordRequest;
import org.surta.backend.dto.request.CrearCajeroRequest;
import org.surta.backend.dto.response.UsuarioResponse;

import java.util.List;
import java.util.UUID;

public interface UsuarioService {

    List<UsuarioResponse> listar();

    /** Falla con ReglaNegocioException si el username ya existe. */
    UsuarioResponse crearCajero(CrearCajeroRequest request);

    /** Sirve para la clave propia del dueño o para reponer la de un cajero que la olvidó. */
    void cambiarPassword(UUID usuarioId, CambiarPasswordRequest request);
}
