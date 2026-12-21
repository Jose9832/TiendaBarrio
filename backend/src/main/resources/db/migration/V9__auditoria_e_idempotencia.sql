-- Historial de cambios de precio y costo de los productos (quién, cuándo, antes y después).
CREATE TABLE IF NOT EXISTS historial_precio (
    id                    uuid PRIMARY KEY,
    producto_id           uuid        NOT NULL REFERENCES producto (id),
    usuario_id            uuid        REFERENCES usuario (id),
    fecha                 timestamptz NOT NULL,
    origen                varchar(20) NOT NULL CHECK (origen IN ('EDICION', 'IMPORTACION')),
    precio_venta_antes    bigint      NOT NULL,
    precio_venta_despues  bigint      NOT NULL,
    costo_antes           bigint      NOT NULL,
    costo_despues         bigint      NOT NULL,
    precio_empaque_antes  bigint,
    precio_empaque_despues bigint
);
CREATE INDEX IF NOT EXISTS idx_historial_precio_producto ON historial_precio (producto_id, fecha);

-- Operaciones que se mandan con un id para poder reintentarlas sin duplicar (p. ej. una entrada de mercancía).
-- La llave primaria hace que dos envíos simultáneos del mismo id no pasen los dos.
CREATE TABLE IF NOT EXISTS operacion_registrada (
    clave     varchar(80) PRIMARY KEY,
    creada_en timestamptz NOT NULL
);
