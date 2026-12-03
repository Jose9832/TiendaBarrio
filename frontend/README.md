# Frontend · POS Renacer

Pantallas de la caja para la tienda, conectadas a la API de Spring Boot del backend (`../backend`).

**Stack:** React 19, Vite, TypeScript, Tailwind CSS 4, TanStack Query (datos del servidor) y Zustand (sesión y venta en curso). La fuente Figtree y los estilos van incluidos en el proyecto: no depende de ningún CDN.

## Cómo ejecutarlo

Requisitos: Node 20 o más nuevo, y el backend corriendo (por defecto en `http://localhost:8080`).

```bash
cd frontend
npm install
npm run dev        # http://localhost:5173
```

En desarrollo, Vite reenvía `/api` al backend, así que no hace falta configurar CORS. Para abrirlo desde el celular en la misma red Wi-Fi: `http://<ip-del-computador>:5173`.

Otros comandos:

```bash
npm run typecheck  # revisa los tipos
npm run build      # genera dist/ para producción
npm run preview    # sirve dist/ para probarlo
```

La configuración (URL del backend, nombre de la tienda, Nequi del recibo) está en `.env.example`. Cópielo como `.env.local` y ajústelo.

## Pantallas

| Pantalla | Quién | Qué hace |
|---|---|---|
| Entrar | Todos | Usuario y contraseña (`POST /auth/login`). La sesión dura lo que diga `pos.jwt.horas` |
| Inicio | Dueño | Vendido y ganancia de hoy contra ayer, efectivo en caja, fiado en la calle, «Para atender», equipo (crear cajeros, cambiar contraseñas) y respaldos |
| Caja | Todos | Búsqueda por nombre o alias, favoritos, venta por libra (por valor o por peso), productos de precio libre («Varios»), cobro en efectivo con devuelta, Nequi/Daviplata/Bre-B, mixto y fiado |
| Ventas | Todos | Ventas del día y recibo. El dueño ve la ganancia, los últimos 7 días y puede anular con motivo |
| Inventario | Todos (el cajero solo consulta) | Stock y alertas. El dueño ve costo y margen, edita productos, registra entradas de mercancía y ve el pedido sugerido, los productos sin movimiento y los proveedores |
| Fiado | Todos (el dueño crea y edita vecinos) | Vecinos que deben, atrasados, historial y abonos |
| Turno | Todos | Abrir caja, salidas de dinero, conteo por billetes y cierre |

## Reglas que respeta

- **El backend manda.** La caja muestra el total con la misma cuenta del backend (cantidad × precio, total hacia abajo a múltiplos de `VITE_REDONDEO`, mínimo uno), pero lo que vale es lo que devuelve `POST /ventas`.
- **Ids generados aquí.** Ventas, abonos, salidas, entradas, productos, vecinos y proveedores llevan un UUID creado en el navegador: si se reintenta por una falla de red, el backend no los duplica.
- **Se puede vender sin stock**: solo aparece un aviso.
- **Fiado:** si pasa el límite o el vecino está en mora, un cajero tiene que escribir el usuario y la contraseña del dueño. Si vende el dueño, queda autorizado a su nombre.
- **Errores:** se muestra el `detail` del `ProblemDetail` que responde el backend. Un 401 cierra la sesión, salvo cuando lo que estaba mal era la clave del dueño al autorizar un fiado.

## Estructura

```
src/
├─ api/        types.ts (los DTO de Java), client.ts (fetch + JWT + errores), api.ts (un método por endpoint)
├─ store/      sesion.ts (token), ticket.ts (venta en curso), ui.ts (pestaña, ventana y avisos)
├─ lib/        formatos, cálculo del total, consultas de TanStack Query y recibo en imagen
├─ ui/         componentes comunes (ventana, avisos, tarjetas de números)
└─ pages/      Login, Inicio, Caja, Cobro, Recibo, Ventas, Inventario, Fiado, Turno
```
