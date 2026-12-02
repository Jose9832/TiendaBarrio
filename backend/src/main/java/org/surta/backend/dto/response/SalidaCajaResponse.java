package org.surta.backend.dto.response;

import java.time.Instant;
import java.util.UUID;

public record SalidaCajaResponse(UUID id, UUID turnoCajaId, UUID usuarioId, long monto, String motivo, Instant fecha) {}
