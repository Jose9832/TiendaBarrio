package org.surta.backend.service.impl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.surta.backend.exception.RespaldoException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Pruebas unitarias del respaldo que no necesitan pg_dump ni base de datos. */
class RespaldoServiceImplTest {

    @TempDir Path dir;

    private static JdbcConnectionDetails conexion(String url) {
        return new JdbcConnectionDetails() {
            @Override public String getUsername() { return "pos"; }
            @Override public String getPassword() { return "secreta"; }
            @Override public String getJdbcUrl() { return url; }
        };
    }

    @Test
    void la_url_jdbc_se_convierte_a_uri_de_libpq_sin_opciones_del_driver() {
        assertEquals("postgresql://localhost:5432/pos",
                RespaldoServiceImpl.uriLibpq("jdbc:postgresql://localhost:5432/pos"));
        assertEquals("postgresql://db:5433/pos",
                RespaldoServiceImpl.uriLibpq("jdbc:postgresql://db:5433/pos?loggerLevel=OFF&ssl=false"));
    }

    @Test
    void otra_base_de_datos_no_se_puede_respaldar() {
        assertThrows(RespaldoException.class, () -> RespaldoServiceImpl.uriLibpq("jdbc:mysql://localhost/pos"));
        assertThrows(RespaldoException.class, () -> RespaldoServiceImpl.uriLibpq(null));
    }

    @Test
    void podar_deja_solo_los_mas_recientes_y_no_toca_otros_archivos() throws IOException {
        for (String n : List.of("pos-2026-11-28_220000.dump", "pos-2026-11-29_220000.dump",
                "pos-2026-11-30_220000.dump", "pos-2026-12-01_220000.dump", "notas.txt", "pos-a-medias.dump.parcial"))
            Files.writeString(dir.resolve(n), "x");

        RespaldoServiceImpl.podar(dir, 2);

        try (var archivos = Files.list(dir)) {
            assertEquals(List.of("notas.txt", "pos-2026-11-30_220000.dump", "pos-2026-12-01_220000.dump",
                            "pos-a-medias.dump.parcial"),
                    archivos.map(p -> p.getFileName().toString()).sorted().toList());
        }
    }

    @Test
    void sin_pg_dump_falla_con_mensaje_claro_y_sin_dejar_archivos() throws IOException {
        var servicio = new RespaldoServiceImpl(conexion("jdbc:postgresql://localhost:5432/pos"), dir, 14,
                "pg_dump_que_no_existe_" + System.nanoTime(), "America/Bogota");

        var e = assertThrows(RespaldoException.class, servicio::respaldar);
        assertTrue(e.getMessage().contains("no se encontró pg_dump"));
        try (var archivos = Files.list(dir)) {
            assertEquals(0, archivos.count(), "no queda un .parcial que parezca un respaldo");
        }
    }

    @Test
    void listar_sin_carpeta_devuelve_vacio() {
        var servicio = new RespaldoServiceImpl(conexion("jdbc:postgresql://localhost/pos"), dir.resolve("no-existe"),
                14, "pg_dump", "America/Bogota");
        assertEquals(List.of(), servicio.listar());
    }

    @Test
    void conservar_menor_a_uno_es_un_error_de_configuracion() {
        assertThrows(IllegalStateException.class, () -> new RespaldoServiceImpl(
                conexion("jdbc:postgresql://localhost/pos"), dir, 0, "pg_dump", "America/Bogota"));
    }
}
