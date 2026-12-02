package org.surta.backend.dto.response;

import java.util.UUID;

public record ProveedorResponse(UUID id, String nombre, String telefono, String direccion, boolean activo) {}
