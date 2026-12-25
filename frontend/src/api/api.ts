import { http } from "./client";
import type {
  AjusteBodegaRequest, BodegaItem, Cliente, ClienteRequest, ComprasCliente, Credenciales, EntradaRequest, EntradaResponse, FilaImportacion,
  ImportacionResponse, Inicio, LoginResponse, Medio, MovimientoBodegaRequest, MovimientoFiado, MovimientoProducto, PedidoSugerido,
  Categoria, Producto, ProductoFicha, ProductoRequest, Proveedor, ReporteDia, ReporteProducto, Respaldo,
  Salida, SinMovimiento, Turno, Usuario, Venta, VentaRequest
} from "./types";

const q = (params: Record<string, string | number | undefined | null>) => {
  const s = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== "") s.set(k, String(v)); });
  const t = s.toString();
  return t ? `?${t}` : "";
};

/** Un endpoint por función, con la misma ruta que los controladores de Spring. */
export const api = {
  login: (c: Credenciales) => http<LoginResponse>("POST", "/auth/login", c),

  // Productos
  catalogo: () => http<Producto[]>("GET", "/productos/catalogo"),
  fichas: () => http<ProductoFicha[]>("GET", "/productos/fichas"),
  crearProducto: (p: ProductoRequest) => http<Producto>("POST", "/productos", p),
  editarProducto: (p: ProductoRequest) => http<Producto>("PUT", `/productos/${p.id}`, p),
  eliminarProducto: (id: string) => http<void>("DELETE", `/productos/${id}`),
  movimientosProducto: (id: string) => http<MovimientoProducto[]>("GET", `/productos/${id}/movimientos`),
  importarProductos: (id: string, filas: FilaImportacion[]) => http<ImportacionResponse>("POST", "/productos/importar", { id, filas }),

  // Ventas
  vender: (v: VentaRequest) => http<Venta>("POST", "/ventas", v, { sin401Global: !!v.autorizacion }),
  venta: (id: string) => http<Venta>("GET", `/ventas/${id}`),
  ventasDelDia: (fecha: string) => http<Venta[]>("GET", `/ventas${q({ fecha })}`),
  anular: (id: string, motivo: string) => http<Venta>("POST", `/ventas/${id}/anular`, { motivo }),

  // Caja
  abrirCaja: (base: number) => http<Turno>("POST", "/caja/abrir", { base }),
  /** null si la caja está cerrada (el backend responde 422). */
  cajaActual: async () => {
    try { return await http<Turno>("GET", "/caja/actual"); }
    catch (e) { if ((e as { status?: number }).status === 422) return null; throw e; }
  },
  cerrarCaja: (efectivoContado: number) => http<Turno>("POST", "/caja/cerrar", { efectivoContado }),
  salida: (id: string, monto: number, motivo: string) => http<Salida>("POST", "/caja/salidas", { id, monto, motivo }),
  salidas: () => http<Salida[]>("GET", "/caja/salidas"),

  // Fiado
  /** Sin texto, el backend devuelve solo los vecinos que deben. */
  clientes: (texto?: string) => http<Cliente[]>("GET", `/clientes${q({ q: texto?.trim() })}`),
  atrasados: () => http<Cliente[]>("GET", "/clientes/atrasados"),
  todosLosClientes: () => http<Cliente[]>("GET", "/clientes/todos"),
  comprasCliente: (id: string) => http<ComprasCliente>("GET", `/clientes/${id}/compras`),
  cliente: (id: string) => http<Cliente>("GET", `/clientes/${id}`),
  crearCliente: (c: ClienteRequest) => http<Cliente>("POST", "/clientes", c),
  editarCliente: (c: ClienteRequest) => http<Cliente>("PUT", `/clientes/${c.id}`, c),
  movimientosFiado: (id: string) => http<MovimientoFiado[]>("GET", `/clientes/${id}/movimientos`),
  abonar: (clienteId: string, a: { id: string; monto: number; medio: Medio; nota: string | null }) =>
    http<MovimientoFiado>("POST", `/clientes/${clienteId}/abonos`, a),

  // Inventario
  entrada: (e: EntradaRequest) => http<EntradaResponse>("POST", "/inventario/entradas", e),
  alertas: () => http<Producto[]>("GET", "/inventario/alertas"),
  sinMovimiento: (dias = 30) => http<SinMovimiento[]>("GET", `/inventario/sin-movimiento${q({ dias })}`),
  pedidoSugerido: () => http<PedidoSugerido[]>("GET", "/inventario/pedido-sugerido"),

  // Bodega
  bodega: () => http<BodegaItem[]>("GET", "/bodega"),
  entradaBodega: (m: MovimientoBodegaRequest) => http<BodegaItem[]>("POST", "/bodega/entradas", m),
  trasladoBodega: (m: MovimientoBodegaRequest) => http<BodegaItem[]>("POST", "/bodega/traslados", m),
  ajusteBodega: (a: AjusteBodegaRequest) => http<BodegaItem>("POST", "/bodega/ajustes", a),

  // Proveedores
  proveedores: () => http<Proveedor[]>("GET", "/proveedores"),
  crearProveedor: (p: Proveedor) => http<Proveedor>("POST", "/proveedores", p),
  editarProveedor: (p: Proveedor) => http<Proveedor>("PUT", `/proveedores/${p.id}`, p),

  // Dueño
  inicio: () => http<Inicio>("GET", "/inicio"),
  reporteDiario: (desde: string, hasta: string) => http<ReporteDia[]>("GET", `/reportes/diario${q({ desde, hasta })}`),
  reporteProductos: (desde: string, hasta: string, limite = 10) => http<ReporteProducto[]>("GET", `/reportes/productos${q({ desde, hasta, limite })}`),
  categorias: () => http<Categoria[]>("GET", "/categorias"),
  usuarios: () => http<Usuario[]>("GET", "/usuarios"),
  crearCajero: (c: { nombre: string; username: string; password: string }) => http<Usuario>("POST", "/usuarios/cajeros", c),
  cambiarPassword: (id: string, nueva: string) => http<void>("PUT", `/usuarios/${id}/password`, { nueva }),
  respaldos: () => http<Respaldo[]>("GET", "/respaldos"),
  respaldar: () => http<Respaldo>("POST", "/respaldos")
};
