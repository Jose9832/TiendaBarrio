-- El costo se copia al vender, igual que el precio: la ganancia de ayer no cambia si mañana cambia el costo.
ALTER TABLE detalle_venta ADD COLUMN costo_unitario bigint;

-- Ventas anteriores: el costo quedó en el movimiento de inventario de la venta; si no, el costo actual del producto.
UPDATE detalle_venta d
SET costo_unitario = COALESCE(
        (SELECT m.costo_unitario
         FROM movimiento_inventario m
         WHERE m.referencia = 'venta:' || d.venta_id
           AND m.producto_id = d.producto_id
           AND m.tipo = 'VENTA'
           AND m.costo_unitario IS NOT NULL
         LIMIT 1),
        (SELECT p.costo FROM producto p WHERE p.id = d.producto_id));

ALTER TABLE detalle_venta
    ALTER COLUMN costo_unitario SET NOT NULL,
    ADD CONSTRAINT detalle_venta_costo_unitario_check CHECK (costo_unitario >= 0);
