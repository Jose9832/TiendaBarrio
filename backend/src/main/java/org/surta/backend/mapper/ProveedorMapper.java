package org.surta.backend.mapper;

import org.surta.backend.domain.Proveedor;
import org.surta.backend.dto.request.ProveedorRequest;
import org.surta.backend.dto.response.ProveedorResponse;

public final class ProveedorMapper {

    private ProveedorMapper() {}

    public static Proveedor toEntity(ProveedorRequest r) {
        Proveedor p = new Proveedor();
        p.setId(r.id());
        actualizar(p, r);
        return p;
    }

    public static void actualizar(Proveedor p, ProveedorRequest r) {
        p.setNombre(r.nombre().trim());
        p.setTelefono(r.telefono());
        p.setDireccion(r.direccion());
        p.setActivo(r.activo());
    }

    public static ProveedorResponse toResponse(Proveedor p) {
        return new ProveedorResponse(p.getId(), p.getNombre(), p.getTelefono(), p.getDireccion(), p.isActivo());
    }
}
