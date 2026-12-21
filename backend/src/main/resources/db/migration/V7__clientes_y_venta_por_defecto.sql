-- Antes era la V6 de la rama de clientes. Andry tenía otra V6 (bodega) al mismo tiempo: unas bases ya
-- tienen una y otras la otra. Por eso ya no hay V6 en el código, estas migraciones se pueden correr
-- sobre una base que ya tenga el cambio (IF NOT EXISTS) y Flyway ignora la V6 que encuentre aplicada
-- (spring.flyway.ignore-migration-patterns=*:missing en application.properties).

-- Cómo se suma en la caja un producto que se vende por empaque y suelto:
-- PREGUNTAR abre la ventana para elegir; UNIDAD o EMPAQUE lo suman directo.
ALTER TABLE producto
    ADD COLUMN IF NOT EXISTS venta_por_defecto varchar(10) NOT NULL DEFAULT 'PREGUNTAR'
        CHECK (venta_por_defecto IN ('PREGUNTAR', 'UNIDAD', 'EMPAQUE'));

-- Cualquier venta puede quedar a nombre de un cliente (no solo el fiado): historial de compras.
CREATE INDEX IF NOT EXISTS idx_venta_cliente ON venta (cliente_id, fecha) WHERE cliente_id IS NOT NULL;
