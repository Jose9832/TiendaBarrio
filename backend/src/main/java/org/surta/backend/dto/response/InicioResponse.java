package org.surta.backend.dto.response;

import java.time.LocalDate;
import java.util.List;

/**
 * Pantalla de inicio del dueño. caja es null si está cerrada (si no, efectivoEsperado = efectivo en el cajón ahora).
 * paraAtender solo trae avisos con algo pendiente; el detalle está en /api/clientes/atrasados e /api/inventario/alertas.
 */
public record InicioResponse(LocalDate fecha, ReporteDiaResponse hoy, ReporteDiaResponse ayer,
                             TurnoCajaResponse caja, List<Pendiente> paraAtender) {

    public enum TipoPendiente { CAJA_CERRADA, CAJA_SIN_CERRAR, FIADO_ATRASADO, SE_ESTA_ACABANDO }

    public record Pendiente(TipoPendiente tipo, String mensaje, int cantidad) {}
}
