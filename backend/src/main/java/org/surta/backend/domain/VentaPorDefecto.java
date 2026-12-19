package org.surta.backend.domain;

/** Cómo entra a la caja un producto que se vende por empaque y suelto. */
public enum VentaPorDefecto {
    /** Abre la ventana para elegir suelto o empaque. */
    PREGUNTAR,
    /** Suma una unidad suelta. */
    UNIDAD,
    /** Suma un empaque completo. */
    EMPAQUE
}
