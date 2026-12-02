package org.surta.backend.dto.response;

import java.time.Instant;

/** Un archivo de respaldo (formato custom de pg_dump; se restaura con pg_restore). */
public record RespaldoResponse(String archivo, long bytes, Instant fecha) {}
