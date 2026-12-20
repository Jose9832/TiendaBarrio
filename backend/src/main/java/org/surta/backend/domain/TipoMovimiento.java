package org.surta.backend.domain;

public enum TipoMovimiento {
    VENTA,
    COMPRA,
    AJUSTE,
    MERMA,
    /** Existencias con las que llega un producto importado de otro sistema. */
    INICIAL,
    /** Mercancía que pasa de la bodega a la tienda. */
    TRASLADO
}
