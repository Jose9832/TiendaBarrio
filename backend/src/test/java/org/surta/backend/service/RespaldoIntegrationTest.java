package org.surta.backend.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.surta.backend.dto.response.RespaldoResponse;
import org.surta.backend.service.impl.RespaldoServiceImpl;
import org.surta.backend.support.IntegrationTest;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Respaldo real con pg_dump contra el PostgreSQL de Testcontainers. Se salta si no encuentra
 * pg_dump: defina POS_PG_DUMP con su ruta (debe ser de la misma versión que la imagen, postgres:17).
 */
class RespaldoIntegrationTest extends IntegrationTest {

    @Autowired JdbcConnectionDetails conexion;
    @TempDir Path dir;

    private static Optional<String> pgDump() {
        return Stream.of(System.getenv("POS_PG_DUMP"), "C:\\Program Files\\PostgreSQL\\17\\bin\\pg_dump.exe",
                        "/usr/lib/postgresql/17/bin/pg_dump", "/usr/bin/pg_dump")
                .filter(p -> p != null && Files.isExecutable(Path.of(p)))
                .findFirst();
    }

    @Test
    void respaldo_real_crea_un_archivo_valido_de_pg_dump() throws IOException {
        Optional<String> pgDump = pgDump();
        assumeTrue(pgDump.isPresent(), "pg_dump no está disponible: se salta el respaldo real");

        var servicio = new RespaldoServiceImpl(conexion, dir, 14, pgDump.get(), "America/Bogota");
        RespaldoResponse r = servicio.respaldar();

        Path archivo = dir.resolve(r.archivo());
        assertTrue(r.archivo().matches("pos-\\d{4}-\\d{2}-\\d{2}_\\d{6}\\.dump"));
        assertTrue(r.bytes() > 0);
        try (InputStream in = Files.newInputStream(archivo)) {
            assertEquals("PGDMP", new String(in.readNBytes(5), StandardCharsets.US_ASCII),
                    "cabecera del formato custom de pg_dump");
        }
        assertEquals(List.of(r.archivo()), servicio.listar().stream().map(RespaldoResponse::archivo).toList());
    }
}
