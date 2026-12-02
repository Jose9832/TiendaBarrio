package org.surta.backend.mapper;

import org.surta.backend.domain.Cliente;
import org.surta.backend.domain.EstadoFiado;
import org.surta.backend.dto.request.ClienteRequest;
import org.surta.backend.dto.response.ClienteResponse;

public final class ClienteMapper {

    private ClienteMapper() {}

    public static Cliente toEntity(ClienteRequest r) {
        Cliente c = new Cliente();
        c.setId(r.id());
        actualizar(c, r);
        return c;
    }

    /** Copia los campos editables; no toca id, creadoEn ni version. */
    public static void actualizar(Cliente c, ClienteRequest r) {
        c.setNombre(r.nombre().trim());
        c.setApodo(r.apodo());
        c.setTelefono(r.telefono());
        c.setLimiteFiado(r.limiteFiado());
        c.setBloqueado(r.bloqueado());
    }

    public static ClienteResponse toResponse(Cliente c, EstadoFiado e, long diasMora) {
        return new ClienteResponse(c.getId(), c.getNombre(), c.getApodo(), c.getTelefono(), c.getLimiteFiado(),
                c.isBloqueado(), e.saldo(), Math.max(0, c.getLimiteFiado() - e.saldo()), e.diasSinAbonar(),
                e.atrasado(diasMora));
    }
}
