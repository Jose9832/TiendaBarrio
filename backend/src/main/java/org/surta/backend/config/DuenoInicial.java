package org.surta.backend.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.surta.backend.domain.Rol;
import org.surta.backend.domain.Usuario;
import org.surta.backend.repository.UsuarioRepository;

import java.util.UUID;

/**
 * Crea el primer dueño si la base no tiene usuarios, con POS_DUENO_USUARIO y POS_DUENO_PASSWORD.
 * Así no hay una contraseña por defecto escrita en el código ni en una migración.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DuenoInicial implements ApplicationRunner {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;

    @Value("${pos.dueno.usuario:}")
    private String username;

    @Value("${pos.dueno.password:}")
    private String password;

    @Override
    public void run(ApplicationArguments args) {
        if (usuarios.count() > 0) return;
        if (username.isBlank() || password.length() < 8) {
            log.warn("No hay usuarios. Defina POS_DUENO_USUARIO y POS_DUENO_PASSWORD (mín. 8 caracteres) para crear el dueño");
            return;
        }
        Usuario u = new Usuario();
        u.setId(UUID.randomUUID());
        u.setNombre("Dueño");
        u.setUsername(username);
        u.setPasswordHash(passwordEncoder.encode(password));
        u.setRol(Rol.DUENO);
        usuarios.save(u);
        log.info("Dueño inicial creado: {}", username);
    }
}
