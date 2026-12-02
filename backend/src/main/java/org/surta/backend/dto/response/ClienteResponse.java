package org.surta.backend.dto.response;

import java.util.UUID;

/**
 * Vecino con su cuenta. saldo = lo que debe; disponible = lo que aún puede fiar sin autorización.
 * atrasado = debe y lleva más días sin abonar de los permitidos (pos.fiado.dias-mora).
 */
public record ClienteResponse(
        UUID id,
        String nombre,
        String apodo,
        String telefono,
        long limiteFiado,
        boolean bloqueado,
        long saldo,
        long disponible,
        long diasSinAbonar,
        boolean atrasado
) {}
