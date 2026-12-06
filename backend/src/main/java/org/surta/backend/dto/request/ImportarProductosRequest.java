package org.surta.backend.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Catálogo leído de otro sistema (p. ej. el Excel que exporta Tiendatek). El frontend lee el archivo
 * y manda las filas ya separadas en columnas. Las filas no se validan con anotaciones: cada fila mala
 * se informa en el resumen y las demás sí se importan.
 * id: lo genera el cliente; repetir la misma importación no vuelve a sumar las existencias iniciales.
 */
public record ImportarProductosRequest(
        @NotNull UUID id,
        @NotEmpty @Size(max = 5000) List<Fila> filas
) {
    /**
     * fila: número de la fila en el archivo, para que el resumen diga dónde está el error.
     * unidad: como venga en el archivo (UND, PZA, KG, GRAMAJE, LB…). Lo que se pesa entra por libra (LB).
     */
    public record Fila(Integer fila, String codigoBarras, String nombre, String categoria,
                       Long precioVenta, Long costo, BigDecimal stock, String unidad) {

        public Fila(Integer fila, String codigoBarras, String nombre, String categoria,
                    Long precioVenta, Long costo, BigDecimal stock) {
            this(fila, codigoBarras, nombre, categoria, precioVenta, costo, stock, null);
        }
    }
}
