package org.surta.backend.support;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.surta.backend.TestcontainersConfiguration;
import org.surta.backend.domain.Rol;
import org.surta.backend.domain.UnidadMedida;
import org.surta.backend.domain.Usuario;
import org.surta.backend.dto.request.ProductoRequest;
import org.surta.backend.repository.UsuarioRepository;
import org.surta.backend.service.ProductoService;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Base de las pruebas con PostgreSQL real (Testcontainers) y Flyway.
 * Todas comparten el mismo contexto de Spring (arranca una vez) y cada prueba
 * corre en una transacción que se deshace al terminar.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
public abstract class IntegrationTest {

    public static final String CLAVE = "clave-segura";

    @Autowired protected UsuarioRepository usuarios;
    @Autowired protected PasswordEncoder passwordEncoder;
    @Autowired protected ProductoService productoService;

    /** Usuario activo con contraseña {@link #CLAVE}. */
    protected Usuario usuario(Rol rol) {
        Usuario u = new Usuario();
        u.setId(UUID.randomUUID());
        u.setNombre(rol.name());
        u.setUsername(rol.name().toLowerCase() + "-" + u.getId());
        u.setPasswordHash(passwordEncoder.encode(CLAVE));
        u.setRol(rol);
        return usuarios.saveAndFlush(u);
    }

    protected ProductoRequest productoRequest(UUID id, String nombre, long precio, long costo) {
        return new ProductoRequest(id, nombre, null, null, null, precio, costo, BigDecimal.ONE, UnidadMedida.UND, true, false);
    }

    protected UUID producto(String nombre, long precio, long costo) {
        return productoService.crear(productoRequest(UUID.randomUUID(), nombre, precio, costo)).id();
    }
}
