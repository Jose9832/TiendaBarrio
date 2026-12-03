// Tipos de la API: copian los records de backend/src/main/java/org/surta/backend/dto.
// Los montos son COP sin decimales (long). Las cantidades (BigDecimal) llegan como número.

export type Rol = "DUENO" | "CAJERO";
export type Unidad = "UND" | "LB" | "POR_VALOR";
export type Medio = "EFECTIVO" | "NEQUI" | "DAVIPLATA" | "BREB" | "FIADO";
export type EstadoVenta = "COMPLETADA" | "ANULADA";

export interface LoginResponse { token: string; expiraEn: string; usuarioId: string; nombre: string; rol: Rol }
export interface Credenciales { username: string; password: string }

/** ProductoResponse: sin costo (el cajero no ve la ganancia). */
export interface Producto {
  id: string; nombre: string; alias: string | null; categoriaId: string | null;
  precioVenta: number; unidad: Unidad; favorito: boolean; precioLibre: boolean;
  stock: number; seEstaAcabando: boolean;
}
/** ProductoFichaResponse: solo dueño. */
export interface ProductoFicha extends Producto { proveedorId: string | null; costo: number; stockMinimo: number }
export interface ProductoRequest {
  id: string; nombre: string; alias: string | null; categoriaId: string | null; proveedorId: string | null;
  precioVenta: number; costo: number; stockMinimo: number; unidad: Unidad; favorito: boolean; precioLibre: boolean;
}

export interface LineaVenta { productoId: string; cantidad: number; precioUnitario?: number | null; descripcion?: string | null }
export interface PagoRequest { medio: Medio; monto: number; recibido?: number | null }
export interface VentaRequest {
  id: string; lineas: LineaVenta[]; pagos: PagoRequest[];
  clienteId?: string | null; autorizacion?: Credenciales | null;
}
export interface Venta {
  id: string; fecha: string; usuarioId: string; clienteId: string | null;
  subtotal: number; redondeo: number; total: number; cambio: number;
  estado: EstadoVenta; motivoAnulacion: string | null; anuladaEn: string | null;
  detalles: { productoId: string; descripcion: string | null; cantidad: number; precioUnitario: number; subtotal: number }[];
  pagos: { medio: Medio; monto: number; recibido: number | null; cambio: number | null }[];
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

export interface EntradaRequest { id: string; proveedorId: string | null; items: { productoId: string; cantidad: number; costoUnitario: number }[]; nota: string | null }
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
