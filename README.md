# POS Renacer

Punto de venta (POS) para **Renacer**, una tienda de barrio en Colombia. Está pensado para vender rápido, saber cuánto se ganó y llevar con confianza las cuentas de los vecinos (fiado). Debe ser más fácil que el cuaderno donde hoy se anota todo.

> Estado: en construcción. Por ahora existen el modelo de datos y la capa de persistencia del backend.

## Usuarios y roles

| Rol | Puede |
|---|---|
| **Dueño/a** | Ver todo (ventas, ganancia, fiado, inventario, caja), cambiar precios, anular ventas y autorizar fiados que pasan el límite. |
| **Cajero/a** | Vender, cobrar y registrar fiados y abonos. No ve la ganancia, no cambia precios y no anula ventas. |

## Alcance del MVP

- **Venta:** búsqueda con alias, favoritos, producto «Varios» con precio libre, billetes rápidos con cálculo del cambio, pagos digitales, fiado y pago mixto.
- **Fiado:** vecinos, saldo, límite, abonos, historial, días sin abonar y lista de atrasados.
- **Inventario:** productos, entrada de mercancía, alertas de «se está acabando», productos sin movimiento y pedido sugerido por proveedor.
- **Caja:** apertura, salidas de dinero y cierre (esperado frente a contado).
- **Inicio del dueño:** vendido hoy, ganancia estimada, efectivo en caja y lista de «Para atender».
- **Login** con roles y respaldo automático.

Para V2: estado de cuenta y pedidos por WhatsApp, reportes, proveedores, mermas, venta en espera e impresora térmica.

## Reglas de negocio clave

- Moneda COP sin decimales, guardada como `long`. El redondeo del total es configurable (por defecto, hacia abajo a $50).
- Medios de pago: Efectivo, Nequi, Daviplata, Bre-B y Fiado, con pago mixto. Los pagos digitales no se integran con bancos: el cajero confirma manualmente.
- Se puede vender sin stock (con advertencia); el stock puede quedar negativo.
- Un fiado que pasa el límite, o de un vecino con más de 30 días sin abonar, requiere autorización del dueño.
- Las ventas no se borran: se anulan (solo el dueño, con motivo) y el stock vuelve con un movimiento inverso.
- No se vende sin abrir la caja.
- El backend calcula siempre el total válido; el frontend solo lo muestra.

## Principio de datos: «Nada se edita, todo se registra»

- Ventas, abonos, entradas de mercancía y ajustes son registros que se agregan, nunca se sobrescriben.
- El **stock** y el **saldo de fiado** se calculan a partir de los movimientos.
- Los IDs son UUID generados en el cliente, para soportar trabajo sin conexión y evitar duplicados.
- El precio se copia al detalle de la venta, para que el historial no cambie cuando cambian los precios.

## Stack

- **Backend:** Java 21, Spring Boot (Web, Data JPA, Validation), PostgreSQL y Flyway. Pruebas con Testcontainers.
- **Frontend (pendiente):** React, Vite y TypeScript, con Zustand y TanStack Query.
- **Por agregar:** Spring Security con JWT.

## Estructura del repositorio

```
SistemaPOS/
├─ backend/
│  ├─ src/main/java/org/surta/backend/
│  │  ├─ domain/       Entidades JPA y enums (Producto, Venta, Cliente, TurnoCaja...)
│  │  └─ repository/   Repositorios Spring Data (uno por entidad)
│  └─ src/main/resources/
│     ├─ application.properties
│     └─ db/migration/  Migraciones Flyway (V1__esquema_inicial.sql)
└─ README.md
```

### Modelo de datos

`usuario`, `categoria`, `proveedor`, `producto`, `cliente`, `turno_caja`, `salida_caja`, `venta`, `detalle_venta`, `pago`, `movimiento_inventario`, `movimiento_fiado`.

Los movimientos de inventario y de fiado y las salidas de caja son inmutables (`@Immutable`). El esquema lo gestiona solo Flyway; Hibernate únicamente valida (`ddl-auto=validate`).

## Cómo ejecutar el backend

Requisitos: JDK 21 y, para las pruebas, Docker (Testcontainers).

```bash
cd backend
./mvnw compile      # compilar
./mvnw test         # pruebas (requiere Docker)
```

Para ejecutar la aplicación hace falta una base PostgreSQL y configurar `spring.datasource.url`, `spring.datasource.username` y `spring.datasource.password` en `application.properties` (o con variables de entorno). Flyway aplica las migraciones al arrancar.

## Diseño

Estilo minimalista: tarjetas planas, fuente Figtree, números tabulares, zonas táctiles de al menos 44 px y contraste mínimo 4,5:1. La pantalla de venta ocupa toda la pantalla, con búsqueda grande arriba y la venta actual a la derecha. Lenguaje del barrio: «Fiado», «Lo que debe», «¿Con cuánto paga?».

## Próximos pasos

1. Prueba de integración con Testcontainers que levante `V1` y valide el mapeo.
2. Esqueleto de punta a punta: buscar → agregar → cobrar en efectivo → guardar → bajar stock.
3. Fiado, caja, inventario y reportes, una funcionalidad completa a la vez.
