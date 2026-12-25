// Tipos de la API: copian los records de backend/src/main/java/org/surta/backend/dto.
// Los montos son COP sin decimales (long). Las cantidades (BigDecimal) llegan como número.

export type Rol = "DUENO" | "CAJERO";
export type Unidad = "UND" | "LB" | "POR_VALOR";
export type Medio = "EFECTIVO" | "NEQUI" | "DAVIPLATA" | "BREB" | "FIADO";
export type EstadoVenta = "COMPLETADA" | "ANULADA";
/** UNIDAD: suelto a precioVenta. EMPAQUE: el empaque completo a precioEmpaque (descuenta unidadesPorEmpaque). */
export type Modalidad = "UNIDAD" | "EMPAQUE";
/** Con empaque: cómo se suma en la caja al tocarlo o escanearlo. */
export type VentaPorDefecto = "PREGUNTAR" | "UNIDAD" | "EMPAQUE";

export interface LoginResponse { token: string; expiraEn: string; usuarioId: string; nombre: string; rol: Rol }
export interface Credenciales { username: string; password: string }

/** ProductoResponse: sin costo (el cajero no ve la ganancia). */
export interface Producto {
  id: string; nombre: string; alias: string | null; categoriaId: string | null;
  precioVenta: number; unidad: Unidad; favorito: boolean; precioLibre: boolean;
  stock: number; seEstaAcabando: boolean;
  codigoBarras: string | null;
  /** Se vende suelto y también por empaque (cubeta, blíster, cartón…). El stock va en unidades. */
  permiteMenudeo: boolean; nombreEmpaque: string | null; unidadesPorEmpaque: number | null; precioEmpaque: number | null;
  ventaPorDefecto: VentaPorDefecto;
}
/** ProductoFichaResponse: solo dueño. */
export interface ProductoFicha extends Producto { proveedorId: string | null; costo: number; stockMinimo: number }
export interface ProductoRequest {
  id: string; nombre: string; alias: string | null; categoriaId: string | null; proveedorId: string | null;
  precioVenta: number; costo: number; stockMinimo: number; unidad: Unidad; favorito: boolean; precioLibre: boolean;
  codigoBarras: string | null; permiteMenudeo: boolean; nombreEmpaque: string | null;
  unidadesPorEmpaque: number | null; precioEmpaque: number | null; ventaPorDefecto: VentaPorDefecto;
}

export interface LineaVenta { productoId: string; cantidad: number; precioUnitario?: number | null; descripcion?: string | null; modalidad?: Modalidad }
export interface PagoRequest { medio: Medio; monto: number; recibido?: number | null }
export interface VentaRequest {
  id: string; lineas: LineaVenta[]; pagos: PagoRequest[];
  clienteId?: string | null; autorizacion?: Credenciales | null;
}
export interface Venta {
  id: string; fecha: string; usuarioId: string; clienteId: string | null;
  subtotal: number; redondeo: number; total: number; cambio: number;
  estado: EstadoVenta; motivoAnulacion: string | null; anuladaEn: string | null;
  detalles: DetalleVenta[];
  pagos: { medio: Medio; monto: number; recibido: number | null; cambio: number | null }[];
}

export interface DetalleVenta {
  productoId: string; descripcion: string | null; cantidad: number; precioUnitario: number; subtotal: number;
  modalidad: Modalidad | null; unidadesPorEmpaque: number | null; nombreEmpaque: string | null;
}

export interface Turno {
  id: string; usuarioId: string; abiertoEn: string; base: number; abierto: boolean;
  cerradoEn: string | null; efectivoEsperado: number | null; efectivoContado: number | null; diferencia: number | null;
}
export interface Salida { id: string; turnoCajaId: string; usuarioId: string; monto: number; motivo: string; fecha: string }

export interface Cliente {
  id: string; nombre: string; apodo: string | null; telefono: string | null;
  limiteFiado: number; bloqueado: boolean; saldo: number; disponible: number; diasSinAbonar: number; atrasado: boolean;
}
export interface ClienteRequest { id: string; nombre: string; apodo: string | null; telefono: string | null; limiteFiado: number; bloqueado: boolean }
export interface MovimientoFiado {
  id: string; tipo: "CARGO" | "ABONO"; monto: number; medio: Medio | null; ventaId: string | null;
  fecha: string; nota: string | null; autorizadoPorDueno: boolean;
}

/** Historial de compras de un cliente (sin anuladas en las cuentas). */
export interface ComprasCliente { numeroCompras: number; totalGastado: number; ultimaCompra: string | null; ventas: Venta[] }

/** TRASLADO: mercancía que pasa de la bodega a la tienda. */
export type TipoMovimiento = "VENTA" | "COMPRA" | "AJUSTE" | "MERMA" | "INICIAL" | "TRASLADO";
/** Movimiento de inventario de un producto: cantidad en unidades, con signo. */
export interface MovimientoProducto {
  id: string; fecha: string; tipo: TipoMovimiento; cantidad: number; costoUnitario: number | null; costoTotalCompra: number | null;
  proveedor: string | null; usuario: string | null; ventaId: string | null; nota: string | null;
}

/** porEmpaque: cantidad en empaques y costoUnitario del empaque (el backend lo pasa a unidades). */
export interface EntradaRequest { id: string; proveedorId: string | null; items: { productoId: string; cantidad: number; costoUnitario: number; porEmpaque?: boolean }[]; nota: string | null }
export interface EntradaResponse { id: string; proveedorId: string | null; fecha: string; costoTotal: number; items: { productoId: string; nombre: string; cantidad: number; costoUnitario: number; stock: number }[] }
export interface PedidoSugerido {
  proveedorId: string | null; proveedor: string; telefono: string | null; costoEstimado: number;
  items: { productoId: string; nombre: string; stock: number; stockMinimo: number; vendidoReciente: number; sugerido: number; costoUnitario: number; costoEstimado: number }[];
}
export interface SinMovimiento { productoId: string; nombre: string; stock: number; ultimaVenta: string | null; costoInmovilizado: number }
export interface Proveedor { id: string; nombre: string; telefono: string | null; direccion: string | null; activo: boolean }

export interface ReporteDia { fecha: string; ventas: number; vendido: number; costo: number; ganancia: number }
export type TipoPendiente = "CAJA_CERRADA" | "CAJA_SIN_CERRAR" | "FIADO_ATRASADO" | "SE_ESTA_ACABANDO";
export interface Inicio { fecha: string; hoy: ReporteDia; ayer: ReporteDia; caja: Turno | null; paraAtender: { tipo: TipoPendiente; mensaje: string; cantidad: number }[] }

export interface Usuario { id: string; nombre: string; username: string; rol: Rol; activo: boolean; creadoEn: string }
export interface Respaldo { archivo: string; bytes: number; fecha: string }

/** Importación de catálogo (Tiendatek u otro sistema que exporte Excel/CSV). */
export interface FilaImportacion {
  fila: number; codigoBarras: string | null; nombre: string | null; categoria: string | null;
  precioVenta: number | null; costo: number | null; stock: number | null;
  /** Como viene en el archivo (PZA, KG, GRAMAJE…): el backend pasa lo de peso a libra. */
  unidad: string | null;
}
export interface ImportacionResponse {
  creados: number; actualizados: number; sinCambios: number;
  errores: { fila: number | null; nombre: string | null; mensaje: string }[];
}

/** Bodega: inventario aparte del de la tienda. Sin costos (también lo ve el cajero). */
export interface BodegaItem {
  productoId: string; nombre: string; alias: string | null; codigoBarras: string | null; unidad: Unidad;
  stockBodega: number; stockTienda: number;
}
/** Entrada a bodega o traslado a tienda. */
export interface MovimientoBodegaRequest { id: string; items: { productoId: string; cantidad: number }[]; nota: string | null }
export interface AjusteBodegaRequest { id: string; productoId: string; stockReal: number; nota: string | null }

/** GET /api/categorias */
export interface Categoria { id: string; nombre: string }
/** GET /api/reportes/productos: ranking por plata vendida. */
export interface ReporteProducto { productoId: string; nombre: string; ventas: number; vendido: number; ganancia: number }
