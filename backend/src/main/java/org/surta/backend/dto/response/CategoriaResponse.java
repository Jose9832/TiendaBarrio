package org.surta.backend.dto.response;

import java.util.UUID;

/** Para los filtros por categoría de la caja y el inventario. */
public record CategoriaResponse(UUID id, String nombre) {}
