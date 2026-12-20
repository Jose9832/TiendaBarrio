package org.surta.backend.domain;

public enum TipoMovimientoBodega {
    /** Llega mercancía a la bodega (cantidad positiva). */
    ENTRADA,
    /** Conteo físico: corrige la diferencia entre lo registrado y lo que hay (positivo o negativo). */
    AJUSTE,
    /** Sale hacia la tienda (cantidad negativa); la tienda recibe un movimiento TRASLADO. */
    TRASLADO
}
