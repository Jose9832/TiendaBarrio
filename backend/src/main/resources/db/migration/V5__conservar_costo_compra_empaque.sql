ALTER TABLE producto
    ADD COLUMN costo_empaque_compra bigint CHECK (costo_empaque_compra >= 0),
    ADD COLUMN unidades_costo_empaque integer CHECK (unidades_costo_empaque >= 2),
    ADD CONSTRAINT producto_costo_empaque_completo CHECK (
        (costo_empaque_compra IS NULL) = (unidades_costo_empaque IS NULL));

ALTER TABLE movimiento_inventario
    ADD COLUMN costo_total_compra bigint CHECK (costo_total_compra >= 0);
