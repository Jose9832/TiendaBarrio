# POS Renacer

Punto de venta (POS) para **Renacer**, una tienda de barrio en Colombia. Está pensado para vender rápido, saber cuánto se ganó y llevar con confianza las cuentas de los vecinos (fiado). Debe ser más fácil que el cuaderno donde hoy se anota todo.

> Estado: el **backend del MVP está completo** (API REST con login, venta, fiado, caja, inventario, inicio del dueño y respaldo automático). El **frontend** (React) ya está conectado a la API: venta, cobro, fiado, caja, inventario, ventas del día e inicio del dueño.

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

Para V2: estado de cuenta y pedidos por WhatsApp, más reportes, mermas, venta en espera e impresora térmica.

## Reglas de negocio clave

- Moneda COP sin decimales, guardada como `long`. El redondeo del total es configurable (por defecto, hacia abajo a $50); una venta de menos de $50 se cobra en $50, nunca en $0.
- Medios de pago: Efectivo, Nequi, Daviplata, Bre-B y Fiado, con pago mixto. Los pagos digitales no se integran con bancos: el cajero confirma manualmente.
- Se puede vender sin stock; el stock puede quedar negativo.
- Un fiado que pasa el límite, o de un vecino con más de 30 días sin abonar, requiere autorización del dueño (su clave en la caja, o que venda él mismo). Un vecino bloqueado no puede fiar.
- Los abonos no pueden superar lo que debe el vecino. Los abonos en efectivo entran al cierre de caja.
- Las ventas no se borran: se anulan (solo el dueño, con motivo); el stock y el fiado vuelven con movimientos inversos.
- No se vende sin abrir la caja, y no se puede sacar de la caja más efectivo del que hay.
- El backend calcula siempre el total válido; el frontend solo lo muestra. El precio solo lo escribe la caja en productos de precio libre («Varios»), que además no llevan inventario.
- La entrada de mercancía actualiza el costo del producto al de la última compra.

## Principio de datos: «Nada se edita, todo se registra»

- Ventas, abonos, entradas de mercancía y ajustes son registros que se agregan, nunca se sobrescriben.
- El **stock** y el **saldo de fiado** se calculan a partir de los movimientos.
- Los IDs son UUID generados en el cliente, para soportar trabajo sin conexión y evitar duplicados: reintentar una venta, abono, entrada o salida con el mismo id no la duplica.
- El precio y el costo se copian al detalle de la venta, para que el historial y la ganancia no cambien cuando cambian los precios.

## Stack

- **Backend:** Java 21, Spring Boot 4 (Web MVC, Data JPA, Validation, Security con JWT), PostgreSQL 17 y Flyway. Pruebas con JUnit y Testcontainers.
- **Frontend:** React, Vite y TypeScript, con Zustand, TanStack Query y Tailwind CSS (en `frontend/`, ver su README).

## Estructura del repositorio

```
SistemaPOS/
├─ backend/
│  ├─ src/main/java/org/surta/backend/
│  │  ├─ config/       Seguridad (JWT, CORS) y creación del primer dueño
│  │  ├─ controller/   Endpoints REST (/api/...)
│  │  ├─ service/      Interfaces de servicio; impl/ con las implementaciones
│  │  ├─ dto/          request/ y response/ (records con validación)
│  │  ├─ mapper/       Conversión entidad ↔ DTO
│  │  ├─ exception/    Excepciones del negocio y manejador global (ProblemDetail)
│  │  ├─ domain/       Entidades JPA, enums y EstadoFiado
│  │  └─ repository/   Repositorios Spring Data
│  ├─ src/main/resources/
│  │  ├─ application.properties
│  │  └─ db/migration/  Migraciones Flyway (V1 esquema, V2 costo en detalle, V3 precio libre)
│  └─ src/test/java/org/surta/backend/   Mismos paquetes; support/ tiene las clases base
├─ frontend/
│  ├─ src/api/      Tipos de los DTO, cliente HTTP con JWT y un método por endpoint
│  ├─ src/pages/    Login, Inicio, Caja, Cobro, Recibo, Ventas, Inventario, Fiado, Turno
│  └─ README.md     Cómo correrlo y qué hace cada pantalla
└─ README.md
```

### Modelo de datos

`usuario`, `categoria`, `proveedor`, `producto`, `cliente`, `turno_caja`, `salida_caja`, `venta`, `detalle_venta`, `pago`, `movimiento_inventario`, `movimiento_fiado`.

Los movimientos de inventario y de fiado y las salidas de caja son inmutables (`@Immutable`). El esquema lo gestiona solo Flyway; Hibernate únicamente valida (`ddl-auto=validate`).

## Cómo ejecutar el backend

Requisitos: JDK 21, PostgreSQL 17 y, para las pruebas, Docker (Testcontainers).

```bash
cd backend
./mvnw test             # pruebas (requiere Docker)
./mvnw spring-boot:run  # ejecutar
```

Flyway aplica las migraciones al arrancar. La configuración va por variables de entorno:

| Variable | Para qué | Obligatoria |
|---|---|---|
| `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` | Conexión a PostgreSQL, p. ej. `jdbc:postgresql://localhost:5432/pos` | Sí |
| `POS_JWT_SECRET` | Firma de los tokens, mínimo 32 caracteres. Si falta, se usa una clave aleatoria y las sesiones se pierden al reiniciar | Recomendada |
| `POS_DUENO_USUARIO`, `POS_DUENO_PASSWORD` | Crean el primer dueño, solo si la base no tiene usuarios (clave de mínimo 8 caracteres) | Solo el primer arranque |
| `POS_PG_DUMP` | Ruta de `pg_dump` si no está en el PATH, p. ej. `C:\Program Files\PostgreSQL\17\bin\pg_dump.exe` | Para el respaldo |
| `POS_RESPALDO_DIR` | Carpeta de los respaldos (por defecto `respaldos/`). Mejor una carpeta sincronizada (OneDrive, Google Drive) | No |
| `POS_CORS_ORIGENES` | Orígenes del frontend, separados por coma (por defecto `http://localhost:5173`) | No |
| `POS_RESPALDO_CRON` | Hora del respaldo automático (por defecto `0 0 22 * * *`); `-` lo apaga | No |
| `PORT` | Puerto HTTP (por defecto 8080; Render lo pone solo) | No |

Otros ajustes en `application.properties`: redondeo (`pos.redondeo`), días de mora del fiado (`pos.fiado.dias-mora`), zona horaria (`pos.zona`), horario y cantidad de respaldos (`pos.respaldo.cron`, `pos.respaldo.conservar`).

**Primer arranque:** con la base vacía y `POS_DUENO_USUARIO`/`POS_DUENO_PASSWORD` definidas, se crea el dueño. Él crea los cajeros desde la API (`POST /api/usuarios/cajeros`); después esas dos variables ya no se usan y se pueden borrar.

### Respaldo y restauración

La app hace un respaldo diario a las 10 p. m. (hora de Colombia) con `pg_dump` y conserva los últimos 14. El dueño también puede pedir uno con `POST /api/respaldos`. Restaurar se hace fuera de la app, a propósito:

```bash
pg_restore --clean --if-exists -d pos respaldos/pos-AAAA-MM-DD_HHmmss.dump
```

`pg_dump` debe ser de la misma versión que el servidor PostgreSQL o más nueva.

## Cómo ejecutar el frontend

Con el backend corriendo en `http://localhost:8080`:

```bash
cd frontend
npm install
npm run dev   # http://localhost:5173 (Vite reenvía /api al backend)
```

## API

Todo bajo `/api` y en JSON. Salvo el login, cada petición lleva `Authorization: Bearer <token>`. Los errores salen como [ProblemDetail](https://www.rfc-editor.org/rfc/rfc9457) con un mensaje legible en `detail` (400 datos inválidos con `errores` por campo, 401 sin sesión, 403 sin permiso, 404 no existe, 422 regla del negocio).

| Área | Endpoints | Solo dueño |
|---|---|---|
| Login | `POST /auth/login` | — |
| Productos | `GET /productos?q=` (también por código de barras), `GET /productos/catalogo`, `GET /productos/fichas`, `GET /productos/{id}`, `POST /productos`, `PUT /productos/{id}`, `POST /productos/importar` | crear, editar, fichas (con costo) e importar |
| Ventas | `POST /ventas`, `GET /ventas?fecha=AAAA-MM-DD`, `GET /ventas/{id}`, `POST /ventas/{id}/anular` | anular |
| Caja | `POST /caja/abrir`, `GET /caja/actual`, `POST /caja/cerrar`, `POST /caja/salidas`, `GET /caja/salidas` | — |
| Fiado | `GET /clientes?q=`, `GET /clientes/atrasados`, `GET /clientes/{id}`, `POST /clientes`, `PUT /clientes/{id}`, `GET /clientes/{id}/movimientos`, `POST /clientes/{id}/abonos` | crear y editar vecinos |
| Inventario | `POST /inventario/entradas`, `GET /inventario/alertas`, `GET /inventario/sin-movimiento?dias=`, `GET /inventario/pedido-sugerido?proveedorId=` | todo menos alertas |
| Proveedores | `GET /proveedores`, `POST /proveedores`, `PUT /proveedores/{id}` | sí |
| Inicio del dueño | `GET /inicio` | sí |
| Reportes | `GET /reportes/diario?desde=AAAA-MM-DD&hasta=AAAA-MM-DD` | sí |
| Usuarios | `GET /usuarios`, `POST /usuarios/cajeros`, `PUT /usuarios/{id}/password` | sí |
| Respaldos | `GET /respaldos`, `POST /respaldos` | sí |

Una venta fiada que necesita autorización responde 422 con `requiereAutorizacion: true`; la caja reintenta enviando `"autorizacion": {"username", "password"}` del dueño.

## Venta por empaque y menudeo

Para productos que se venden sueltos y también por empaque completo (huevos por cubeta o sueltos, pastillas por
blíster o sueltas, cigarrillos por cajetilla o sueltos, moñas por cartón…).

- **Configurar (dueña):** Inventario → editar producto → *Habilitar venta por empaque y menudeo*. Se llenan el nombre
  del empaque (Cubeta, Blíster, Cartón…), las unidades que trae y el precio del empaque completo. El *precio* del
  producto pasa a ser el de **una unidad suelta**; el formulario sugiere uno dividiendo el precio del empaque.
- **Vender:** en la Caja, al tocar o escanear el producto se elige *Suelto* o *Por cubeta* y la cantidad. En la venta
  y en el recibo sale `2 und` o `1 Cubeta (x30)`.
- **Inventario:** el stock y el costo van siempre en **unidades**. Un empaque vendido descuenta todas sus unidades
  y, si se anula la venta, las devuelve. En una entrada de mercancía se puede registrar por empaques
  (*cambiar a Cubeta*): la cantidad se multiplica y el costo del empaque se divide entre sus unidades.
- **API:** `VentaRequest.lineas[].modalidad` = `UNIDAD` (por defecto) o `EMPAQUE`; con `EMPAQUE` la cantidad son
  empaques enteros. `EntradaMercanciaRequest.items[].porEmpaque = true` para entradas por empaque.
- **Código de barras:** cada producto puede tener uno (único). En la Caja, el lector escribe el código y Enter
  agrega el producto.

## Imprimir la tirilla (impresora térmica 58 / 80 mm)

Después de cobrar, el recibo trae el botón **Imprimir recibo**; en **Ventas** cada venta tiene un botón de impresora
para reimprimirla. Se imprime solo la tirilla (letra monoespaciada, negro puro, sin márgenes ni botones).

- Elija el ancho del papel (58 u 80 mm) en el recibo; queda guardado en ese equipo.
- En el diálogo de impresión elija la impresora térmica, márgenes **Ninguno** y quite *Encabezados y pies de página*.
- Para imprimir sin diálogo en el PC de la caja: abra Chrome/Edge con `--kiosk-printing` (imprime directo en la
  impresora predeterminada).
- NIT, teléfono y mensaje del pie se configuran con `VITE_TIENDA_NIT`, `VITE_TIENDA_TELEFONO` y `VITE_TIENDA_PIE`
  (ver `frontend/.env.example`).

## Importar el catálogo desde Excel/CSV

Inventario → **Importar desde Excel/CSV** (solo la dueña). Sirve para traer el catálogo de otro sistema (p. ej. Tiendatek) o una lista hecha a mano:

1. **Subir archivo:** el listado de productos/inventario exportado desde Tiendatek en `.xlsx` o `.csv`
   (un `.xls` viejo se abre en Excel y se guarda como `.xlsx`). Hay una plantilla de ejemplo para descargar.
2. **Revisar columnas:** el sistema adivina qué columna es *Código*, *Nombre*, *Categoría*, *Precio venta*, *Costo*
   y *Existencia* (reconoce encabezados como «Descripción», «PVP», «Precio Compra», «Existencia»…) y muestra las
   primeras 10 filas. Avisa las filas con precio en $0 o que no se entiende.
3. **Resultado:** cuántos productos se crearon, cuántos precios se actualizaron y qué filas no se pudieron importar.

Reglas (`POST /api/productos/importar`, JSON con las filas ya leídas en el navegador):

- Se busca cada fila por **código de barras** y luego por **nombre exacto** (sin importar mayúsculas). Un código nuevo
  solo se asigna por nombre cuando hay un único producto con ese nombre y todavía no tiene código.
- Si existe: se actualizan **precio de venta** y **costo** (si viene); el stock **no** se toca.
- Si no existe: se crea el producto (y la categoría si hace falta) y su existencia entra con un movimiento `INICIAL`.
  Para `KG` o `G`, escriba el precio, el costo y la existencia en esa medida. Se convierten a **libras de 500 g**
  (precio y costo al peso colombiano más cercano, existencia a tres decimales). `LB`, `GRAMAJE` y `PESO` se leen
  como valores ya expresados por libra. En CSV, escriba la existencia sin separador de miles, por ejemplo `1,125`
  o `1.125` para una unidad y 125 milésimas.
- Repetir la misma importación no duplica productos ni existencias. Hasta 5.000 filas por envío (el asistente
  divide los archivos más grandes).

## Diseño

Estilo minimalista: tarjetas planas, fuente Figtree, números tabulares, zonas táctiles de al menos 44 px y contraste mínimo 4,5:1. La pantalla de venta ocupa toda la pantalla, con búsqueda grande arriba y la venta actual a la derecha. Lenguaje del barrio: «Fiado», «Lo que debe», «¿Con cuánto paga?».

## Próximos pasos

1. Probar el frontend con usuarios reales en la tienda y ajustar lo que pidan.
2. Búsqueda de productos tolerante a errores de escritura.
3. V2: estado de cuenta y pedidos por WhatsApp, mermas, venta en espera e impresora térmica.

## Seguridad

- **Claves:** BCrypt. Tras 5 claves equivocadas seguidas, ese usuario queda bloqueado 15 minutos desde ese equipo
  (30 fallos bloquean la IP; 50 desde cualquier lado bloquean el usuario). Cada bloqueo nuevo dura el doble, hasta 24 h.
  Responde 429 con `Retry-After`. Aplica al login y a la clave del dueño que autoriza un fiado.
  Se ajusta con `pos.login.max-fallos`, `pos.login.max-fallos-ip`, `pos.login.max-fallos-usuario` y `pos.login.bloqueo-minutos`.
- **Permisos:** denegar por defecto. Toda ruta de `/api` es del dueño salvo la lista explícita del cajero en `SecurityConfig`;
  los `@PreAuthorize` de los controladores aplican encima.
- **Registros (logs):** las líneas `seguridad` (logins, claves equivocadas, bloqueos, accesos negados 401/403/429, errores 5xx)
  y `auditoria` (cambios de precio y costo, eliminación de productos, cajeros creados, cambios de clave, anulaciones)
  llevan usuario, IP y resultado, nunca claves ni tokens. En el PC quedan en `logs/tienda.log` 90 días.
  Los cambios de precio también quedan en la tabla `historial_precio`.
- **Cabeceras:** CSP, `X-Frame-Options`, `Referrer-Policy` (Spring y `frontend/vercel.json`).
- **Render:** `SERVER_FORWARD_HEADERS_STRATEGY=native` para ver la IP real del cliente detrás del proxy.
- **PC de la tienda:** el programa corre con la cuenta limitada LocalService y por defecto solo escucha en el mismo PC;
  el acceso por WiFi es una opción del instalador. Los respaldos pueden copiarse a una segunda carpeta (USB/OneDrive)
  con `pos.respaldo.copia-directorio`, y `probar-respaldo.ps1` comprueba que el último se puede restaurar.

## Instalar en el PC de la tienda (sin internet)

`instalador/empaquetar.ps1` arma `TiendaRenacer-Instalador.exe`: un instalador para Windows con Java y PostgreSQL
por dentro, que deja la tienda funcionando sin internet, con arranque automático y respaldo diario.
Ver [instalador/README.md](instalador/README.md).

## Publicar en internet (Render + Vercel)

**Base de datos en Neon** (gratis y sin vencimiento; Render solo permite una base gratis por cuenta): crear el proyecto en neon.tech y copiar host, base, usuario y clave.

**Backend en Render** (usa `render.yaml` y `backend/Dockerfile`):
1. En Render: **New → Blueprint**, conectar GitHub y elegir este repo y la rama.
2. Llenar `SPRING_DATASOURCE_URL` (`jdbc:postgresql://<host>/<base>?sslmode=require`), `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `POS_DUENO_USUARIO`, `POS_DUENO_PASSWORD` (mínimo 8 caracteres) y, por ahora, `POS_CORS_ORIGENES=http://localhost:5173`.
3. Al terminar, la API queda en `https://tiendabarrio-api.onrender.com` (o el nombre que asigne Render).

**Frontend en Vercel:**
1. **Add New → Project**, importar el repo y en **Root Directory** poner `frontend` (Vercel detecta Vite).
2. Variable de entorno `VITE_API_URL` = la dirección de Render, sin `/` al final.
3. Al publicar, copiar la dirección de Vercel y ponerla en `POS_CORS_ORIGENES` en Render (guardar reinicia el servicio).

Limitaciones del plan gratis: el backend se duerme tras 15 min sin uso (el primer ingreso tarda cerca de un minuto). Para la tienda en uso real conviene un plan pago sin esa espera.

**Que no se duerma:** `.github/workflows/mantener-despierto.yml` toca `GET /api/salud` (público, no usa la base)
cada 10 minutos entre 5 a. m. y 11 p. m. de Colombia. Funciona solo desde `main`; se apaga en GitHub →
Actions → «Mantener despierto» → *Disable*. Las horas gratis de Render (750 al mes) son por cuenta: con este horario
el backend usa unas 560, así que otro servicio gratis en la misma cuenta debe dormir el resto del tiempo.
Además, la pantalla de login llama a `/api/salud` al abrir, para ir despertando el servidor mientras se escribe la clave.
