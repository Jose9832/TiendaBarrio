package org.surta.backend.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.surta.backend.domain.MovimientoFiado;
import org.surta.backend.domain.Rol;
import org.surta.backend.domain.TipoMovimientoFiado;
import org.surta.backend.domain.Usuario;
import org.surta.backend.dto.request.ClienteRequest;
import org.surta.backend.dto.response.ClienteResponse;
import org.surta.backend.exception.RecursoNoEncontradoException;
import org.surta.backend.repository.MovimientoFiadoRepository;
import org.surta.backend.support.IntegrationTest;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ClienteServiceTest extends IntegrationTest {

    @Autowired ClienteService clienteService;
    @Autowired MovimientoFiadoRepository movimientosFiado;

    private ClienteRequest request(UUID id, String nombre, String apodo, long limite) {
        return new ClienteRequest(id, nombre, apodo, "3001234567", limite, false);
    }

    private UUID crear(String nombre, String apodo) {
        return clienteService.crear(request(UUID.randomUUID(), nombre, apodo, 50_000)).id();
    }

    private void cargo(UUID cliente, long monto, long haceDias) {
        Usuario u = usuario(Rol.DUENO);
        movimientosFiado.saveAndFlush(new MovimientoFiado(UUID.randomUUID(), cliente, TipoMovimientoFiado.CARGO,
                monto, null, null, u.getId(), null, Instant.now().minus(Duration.ofDays(haceDias)), null));
    }

    @Test
    void crear_vecino_nuevo_sin_deuda() {
        ClienteResponse c = clienteService.crear(request(UUID.randomUUID(), "  Carlos  ", "el del taller", 50_000));
        assertEquals("Carlos", c.nombre());
        assertEquals(0, c.saldo());
        assertEquals(50_000, c.disponible());
        assertFalse(c.atrasado());
    }

    @Test
    void crear_es_idempotente_por_id() {
        UUID id = UUID.randomUUID();
        clienteService.crear(request(id, "Carlos", null, 50_000));
        assertEquals("Carlos", clienteService.crear(request(id, "Otro", null, 1)).nombre());
    }

    @Test
    void actualizar_cambia_limite_y_bloqueo() {
        UUID id = crear("Carlos", null);
        ClienteResponse c = clienteService.actualizar(id, new ClienteRequest(id, "Carlos", null, null, 80_000, true));
        assertEquals(80_000, c.limiteFiado());
        assertTrue(c.bloqueado());
    }

    @Test
    void obtener_o_actualizar_inexistente_da_no_encontrado() {
        UUID id = UUID.randomUUID();
        assertThrows(RecursoNoEncontradoException.class, () -> clienteService.obtener(id));
        assertThrows(RecursoNoEncontradoException.class, () -> clienteService.actualizar(id, request(id, "X", null, 0)));
    }

    @Test
    void disponible_nunca_es_negativo() {
        UUID id = crear("Carlos", null);
        cargo(id, 70_000, 1);
        ClienteResponse c = clienteService.obtener(id);
        assertEquals(70_000, c.saldo());
        assertEquals(0, c.disponible());
    }

    @Test
    void buscar_por_nombre_o_apodo() {
        UUID id = crear("Carlos Pérez", "el del taller");
        assertTrue(clienteService.buscar("TALLER").stream().anyMatch(c -> c.id().equals(id)));
        assertTrue(clienteService.buscar(" carlos ").stream().anyMatch(c -> c.id().equals(id)));
    }

    @Test
    void buscar_sin_texto_devuelve_solo_los_que_deben() {
        UUID debe = crear("Debe", null);
        UUID alDia = crear("Al día", null);
        cargo(debe, 5_000, 1);

        List<ClienteResponse> lista = clienteService.buscar(null);
        assertTrue(lista.stream().anyMatch(c -> c.id().equals(debe)));
        assertTrue(lista.stream().noneMatch(c -> c.id().equals(alDia)));
    }

    @Test
    void atrasados_del_mas_viejo_al_mas_reciente_y_sin_los_al_dia() {
        UUID poco = crear("Poco atrasado", null);
        UUID mucho = crear("Muy atrasado", null);
        UUID reciente = crear("Reciente", null);
        cargo(poco, 5_000, 35);
        cargo(mucho, 5_000, 90);
        cargo(reciente, 5_000, 10);

        List<UUID> atrasados = clienteService.atrasados().stream().map(ClienteResponse::id)
                .filter(id -> id.equals(poco) || id.equals(mucho) || id.equals(reciente)).toList();
        assertEquals(List.of(mucho, poco), atrasados);
    }
}
