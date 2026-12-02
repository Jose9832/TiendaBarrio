package org.surta.backend.service;

import org.surta.backend.dto.request.LoginRequest;
import org.surta.backend.dto.response.LoginResponse;

import java.util.UUID;

public interface AuthService {

    /** Lanza CredencialesInvalidasException si el usuario no existe, está inactivo o la clave no coincide. */
    LoginResponse login(LoginRequest request);

    /**
     * Comprueba que las credenciales son de un dueño activo (para autorizar un fiado en la caja).
     * Devuelve su id; lanza AutorizacionRequeridaException si no lo son.
     */
    UUID verificarDueno(LoginRequest request);
}
