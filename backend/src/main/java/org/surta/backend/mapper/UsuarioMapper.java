package org.surta.backend.mapper;

import org.surta.backend.domain.Usuario;
import org.surta.backend.dto.response.UsuarioResponse;

public final class UsuarioMapper {

    private UsuarioMapper() {}

    public static UsuarioResponse toResponse(Usuario u) {
        return new UsuarioResponse(u.getId(), u.getNombre(), u.getUsername(), u.getRol(), u.isActivo(), u.getCreadoEn());
    }
}
