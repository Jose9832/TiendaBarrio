package org.surta.backend.domain;

public enum TipoMovimiento {
    VENTA,
    COMPRA,
    AJUSTE,
    MERMA,
    /** Existencias con las que llega un producto importado de otro sistema. */
    INICIAL
}
