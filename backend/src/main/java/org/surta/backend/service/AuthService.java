package org.surta.backend.service;

import org.surta.backend.dto.request.LoginRequest;
import org.surta.backend.dto.response.LoginResponse;

public interface AuthService {

    /** Lanza CredencialesInvalidasException si el usuario no existe, está inactivo o la clave no coincide. */
    LoginResponse login(LoginRequest request);
}
