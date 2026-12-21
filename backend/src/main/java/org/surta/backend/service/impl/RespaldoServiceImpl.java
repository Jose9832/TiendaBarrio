package org.surta.backend.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.surta.backend.dto.response.RespaldoResponse;
import org.surta.backend.exception.RespaldoException;
import org.surta.backend.service.RespaldoService;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Respaldo con pg_dump (formato custom, comprimido). Se escribe primero a un «.parcial» y se
 * renombra solo si pg_dump terminó bien: un respaldo a medias nunca parece bueno.
 * Restaurar: pg_restore --clean --if-exists -d &lt;base&gt; pos-AAAA-MM-DD_HHmmss.dump
 */
@Slf4j
@Service
public class RespaldoServiceImpl implements RespaldoService {

    private static final String PREFIJO = "pos-";
    private static final String EXTENSION = ".dump";
    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss");

    private final JdbcConnectionDetails conexion;
    private final Path directorio;
    private final int conservar;
    private final String pgDump;
    private final ZoneId zona;
    /** Segunda carpeta, fuera de este disco (USB, OneDrive, Google Drive). null = sin copia. */
    private final Path copia;

    @Autowired
    public RespaldoServiceImpl(JdbcConnectionDetails conexion,
                               @Value("${pos.respaldo.directorio:respaldos}") Path directorio,
                               @Value("${pos.respaldo.conservar:14}") int conservar,
                               @Value("${pos.respaldo.pg-dump:pg_dump}") String pgDump,
                               @Value("${pos.zona:America/Bogota}") String zona,
                               @Value("${pos.respaldo.copia-directorio:}") String copia) {
        if (conservar < 1) throw new IllegalStateException("pos.respaldo.conservar debe ser al menos 1");
        this.conexion = conexion;
        this.directorio = directorio;
        this.conservar = conservar;
        this.pgDump = pgDump;
        this.zona = ZoneId.of(zona);
        this.copia = copia == null || copia.isBlank() ? null : Path.of(copia.trim());
    }

    /** Sin copia externa. */
    public RespaldoServiceImpl(JdbcConnectionDetails conexion, Path directorio, int conservar, String pgDump, String zona) {
        this(conexion, directorio, conservar, pgDump, zona, null);
    }

    /** Respaldo automático. Si falla, queda en el log y la app sigue funcionando. */
    @Scheduled(cron = "${pos.respaldo.cron:0 0 22 * * *}", zone = "${pos.zona:America/Bogota}")
    public void respaldoProgramado() {
        try {
            RespaldoResponse r = respaldar();
            log.info("Respaldo automático listo: {} ({} bytes)", r.archivo(), r.bytes());
        } catch (RuntimeException e) {
            log.error("Falló el respaldo automático", e);
        }
    }

    // synchronized: el automático y uno manual al mismo tiempo no se pisan.
    @Override
    public synchronized RespaldoResponse respaldar() {
        String nombre = PREFIJO + LocalDateTime.now(zona).format(FORMATO) + EXTENSION;
        Path destino = directorio.resolve(nombre);
        Path parcial = directorio.resolve(nombre + ".parcial");
        try {
            Files.createDirectories(directorio);
            ProcessBuilder pb = new ProcessBuilder(pgDump, "--format=custom", "--no-owner",
                    "--file=" + parcial, "--dbname=" + uriLibpq(conexion.getJdbcUrl()),
                    "--username=" + conexion.getUsername());
            // La clave va por variable de entorno, nunca en la línea de comandos (se vería en la lista de procesos).
            if (conexion.getPassword() != null) pb.environment().put("PGPASSWORD", conexion.getPassword());
            pb.redirectErrorStream(true);

            Process proceso = pb.start();
            String salida = new String(proceso.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            int codigo = proceso.waitFor();
            if (codigo != 0) {
                Files.deleteIfExists(parcial);
                log.error("pg_dump terminó con código {}: {}", codigo, salida);
                throw new RespaldoException("No se pudo hacer el respaldo: pg_dump terminó con código " + codigo
                        + ". Revise el log del servidor");
            }
            Files.move(parcial, destino, StandardCopyOption.REPLACE_EXISTING);
            podar(directorio, conservar);
            copiarAfuera(destino);
            return respuesta(destino);
        } catch (IOException e) {
            borrarSinFallar(parcial);
            throw new RespaldoException("No se pudo hacer el respaldo: no se encontró pg_dump ('" + pgDump
                    + "') o no se pudo escribir en " + directorio.toAbsolutePath() + ". Configure pos.respaldo.pg-dump", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            borrarSinFallar(parcial);
            throw new RespaldoException("El respaldo se interrumpió", e);
        }
    }

    /**
     * Copia el respaldo a la segunda carpeta (si un ransomware o un daño cifra este disco, queda la otra copia).
     * Si la copia falla (USB desconectada, sin espacio) el respaldo local sigue siendo bueno: solo queda en el log.
     */
    private void copiarAfuera(Path respaldo) {
        if (copia == null) return;
        try {
            Files.createDirectories(copia);
            Path parcialCopia = copia.resolve(respaldo.getFileName() + ".parcial");
            Files.copy(respaldo, parcialCopia, StandardCopyOption.REPLACE_EXISTING);
            Files.move(parcialCopia, copia.resolve(respaldo.getFileName()), StandardCopyOption.REPLACE_EXISTING);
            podar(copia, conservar);
        } catch (IOException e) {
            log.error("seguridad accion=copia_respaldo resultado=fallo carpeta={} error={}", copia, e.toString());
        }
    }

    @Override
    public List<RespaldoResponse> listar() {
        if (!Files.isDirectory(directorio)) return List.of();
        return respaldos(directorio).map(this::respuesta).toList();
    }

    /** jdbc:postgresql://host:puerto/base?opciones → postgresql://host:puerto/base (libpq no entiende las opciones del driver JDBC). */
    static String uriLibpq(String jdbcUrl) {
        if (jdbcUrl == null || !jdbcUrl.startsWith("jdbc:postgresql://"))
            throw new RespaldoException("El respaldo solo funciona con PostgreSQL (url: " + jdbcUrl + ")");
        String uri = jdbcUrl.substring("jdbc:".length());
        int opciones = uri.indexOf('?');
        return opciones < 0 ? uri : uri.substring(0, opciones);
    }

    /** Deja solo los {@code conservar} respaldos más recientes (el nombre lleva la fecha, así que ordena bien). */
    static void podar(Path directorio, int conservar) throws IOException {
        List<Path> viejos = respaldos(directorio).skip(conservar).toList();
        for (Path p : viejos) Files.deleteIfExists(p);
    }

    /** Solo los archivos de respaldo de este sistema, del más reciente al más viejo. */
    private static Stream<Path> respaldos(Path directorio) {
        try (Stream<Path> archivos = Files.list(directorio)) {
            return archivos.filter(p -> {
                        String n = p.getFileName().toString();
                        return n.startsWith(PREFIJO) && n.endsWith(EXTENSION);
                    })
                    .sorted(Comparator.comparing((Path p) -> p.getFileName().toString()).reversed())
                    .toList().stream();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private RespaldoResponse respuesta(Path archivo) {
        try {
            return new RespaldoResponse(archivo.getFileName().toString(), Files.size(archivo),
                    Files.getLastModifiedTime(archivo).toInstant());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void borrarSinFallar(Path p) {
        try {
            Files.deleteIfExists(p);
        } catch (IOException ignorada) {
            // ya se está reportando el error original
        }
    }
}
