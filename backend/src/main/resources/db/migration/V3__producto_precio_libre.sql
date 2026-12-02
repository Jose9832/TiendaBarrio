-- Productos de precio libre (p. ej. «Varios»): el precio se escribe al vender y no llevan inventario.
ALTER TABLE producto ADD COLUMN precio_libre boolean NOT NULL DEFAULT false;
