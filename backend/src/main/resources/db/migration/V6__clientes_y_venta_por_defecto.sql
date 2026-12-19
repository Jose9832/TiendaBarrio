-- Cómo se suma en la caja un producto que se vende por empaque y suelto:
-- PREGUNTAR abre la ventana para elegir; UNIDAD o EMPAQUE lo suman directo.
ALTER TABLE producto
    ADD COLUMN venta_por_defecto varchar(10) NOT NULL DEFAULT 'PREGUNTAR'
        CHECK (venta_por_defecto IN ('PREGUNTAR', 'UNIDAD', 'EMPAQUE'));

-- Cualquier venta puede quedar a nombre de un cliente (no solo el fiado): historial de compras.
CREATE INDEX idx_venta_cliente ON venta (cliente_id, fecha) WHERE cliente_id IS NOT NULL;
