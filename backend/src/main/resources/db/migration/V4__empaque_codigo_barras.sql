-- Venta por empaque y menudeo (huevos por cubeta o sueltos, pastillas por blíster o sueltas…),
-- código de barras y movimiento INICIAL para el importador de catálogo.
-- El stock sigue en la unidad mínima: un empaque vendido descuenta unidades_por_empaque.

ALTER TABLE producto
    ADD COLUMN codigo_barras        varchar(60),
    ADD COLUMN permite_menudeo      boolean NOT NULL DEFAULT false,
    ADD COLUMN nombre_empaque       varchar(30),
    ADD COLUMN unidades_por_empaque integer CHECK (unidades_por_empaque >= 2),
    ADD COLUMN precio_empaque       bigint  CHECK (precio_empaque >= 0),
    ADD CONSTRAINT producto_empaque_completo CHECK (
        NOT permite_menudeo
        OR (nombre_empaque IS NOT NULL AND unidades_por_empaque IS NOT NULL AND precio_empaque IS NOT NULL));
-- Un código no puede ser de dos productos (sin código no cuenta).
CREATE UNIQUE INDEX uq_producto_codigo_barras ON producto (codigo_barras) WHERE codigo_barras IS NOT NULL;

-- Cada línea guarda cómo se vendió. Se copian unidades y nombre del empaque: el historial
-- no cambia si mañana la cubeta trae otra cantidad.
ALTER TABLE detalle_venta
    ADD COLUMN modalidad            varchar(8) NOT NULL DEFAULT 'UNIDAD' CHECK (modalidad IN ('UNIDAD', 'EMPAQUE')),
    ADD COLUMN unidades_por_empaque integer,
    ADD COLUMN nombre_empaque       varchar(30);

-- INICIAL: existencias con las que llega un producto importado de otro sistema.
ALTER TABLE movimiento_inventario DROP CONSTRAINT movimiento_inventario_tipo_check;
ALTER TABLE movimiento_inventario ADD CONSTRAINT movimiento_inventario_tipo_check
    CHECK (tipo IN ('VENTA', 'COMPRA', 'AJUSTE', 'MERMA', 'INICIAL'));
