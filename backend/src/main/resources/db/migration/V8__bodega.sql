-- Antes era la V6 de Andry (bodega). Ver la nota de V7: se puede correr sobre una base que ya la tenga.

-- Bodega: inventario separado del de la tienda. Mismo catálogo de productos, stock aparte.
-- Como en movimiento_inventario, el stock es la suma de los movimientos (cantidad con signo).

CREATE TABLE IF NOT EXISTS movimiento_bodega (
    id          uuid PRIMARY KEY,
    producto_id uuid NOT NULL REFERENCES producto (id),
    usuario_id  uuid REFERENCES usuario (id),
    -- ENTRADA: llega mercancía (+). AJUSTE: conteo físico (±). TRASLADO: sale hacia la tienda (-).
    tipo        varchar(10) NOT NULL CHECK (tipo IN ('ENTRADA', 'AJUSTE', 'TRASLADO')),
    cantidad    numeric(12, 3) NOT NULL CHECK (cantidad <> 0),
    fecha       timestamptz NOT NULL,
    referencia  varchar(80),
    nota        text
);
CREATE INDEX IF NOT EXISTS idx_mov_bodega_producto ON movimiento_bodega (producto_id, fecha);
CREATE INDEX IF NOT EXISTS idx_mov_bodega_referencia ON movimiento_bodega (referencia);

-- Lo que sale de la bodega entra a la tienda como TRASLADO (no es una compra).
ALTER TABLE movimiento_inventario DROP CONSTRAINT IF EXISTS movimiento_inventario_tipo_check;
ALTER TABLE movimiento_inventario ADD CONSTRAINT movimiento_inventario_tipo_check
    CHECK (tipo IN ('VENTA', 'COMPRA', 'AJUSTE', 'MERMA', 'INICIAL', 'TRASLADO'));
