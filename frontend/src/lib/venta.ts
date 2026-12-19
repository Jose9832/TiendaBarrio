import type { LineaVenta, Modalidad, Producto } from "../api/types";
import { cantidad as fmtCant, cop, redondear3 } from "./format";

/**
 * Debe coincidir con pos.redondeo del backend (application.properties, por defecto 50).
 * El total real lo calcula siempre el backend; esto es solo para mostrarlo mientras se arma la venta.
 */
export const REDONDEO = Number(import.meta.env.VITE_REDONDEO ?? 50);

export interface LineaCalculada {
  indice: number; producto: Producto | undefined; nombre: string; descripcion: string | null;
  cantidad: number; precio: number; subtotal: number; modalidad: Modalidad;
  /** Unidades que salen del inventario (con empaque: cantidad × unidades del empaque). */
  unidades: number;
}

export const esEmpaque = (l: { modalidad?: Modalidad | null }) => l.modalidad === "EMPAQUE";

/** Unidades de inventario que mueve una línea del ticket. */
export function unidadesLinea(l: LineaVenta, p: Producto | undefined) {
  return redondear3(Number(l.cantidad) * (esEmpaque(l) && p?.unidadesPorEmpaque ? p.unidadesPorEmpaque : 1));
}

/** Misma cuenta que VentaServiceImpl.registrar: cantidad × precio (al peso o por empaque), total hacia abajo al múltiplo, mínimo uno. */
export function cotizar(lineas: LineaVenta[], productos: Map<string, Producto>) {
  const calculadas: LineaCalculada[] = lineas.map((l, indice) => {
    const p = productos.get(l.productoId);
    const empaque = esEmpaque(l);
    const precio = p?.precioLibre ? Number(l.precioUnitario ?? 0) : empaque ? p?.precioEmpaque ?? 0 : p?.precioVenta ?? 0;
    const cant = redondear3(l.cantidad);
    return {
      indice, producto: p, nombre: p?.nombre ?? "Producto", descripcion: l.descripcion ?? null, cantidad: cant, precio,
      subtotal: Math.round(cant * precio), modalidad: empaque ? "EMPAQUE" : "UNIDAD", unidades: unidadesLinea(l, p)
    };
  });
  const subtotal = calculadas.reduce((s, l) => s + l.subtotal, 0);
  let total = REDONDEO > 1 ? subtotal - (subtotal % REDONDEO) : subtotal;
  if (total === 0 && subtotal > 0) total = REDONDEO;

  const porProducto = new Map<string, number>();
  calculadas.forEach((l) => { if (l.producto && !l.producto.precioLibre) porProducto.set(l.producto.id, redondear3((porProducto.get(l.producto.id) ?? 0) + l.unidades)); });
  const advertencias: string[] = [];
  porProducto.forEach((q, id) => {
    const p = productos.get(id)!;
    if (q > p.stock) advertencias.push(`${p.nombre}: hay ${fmtCant(p.stock)} y se venden ${fmtCant(q)} (el stock quedará negativo)`);
  });
  return { lineas: calculadas, subtotal, redondeo: total - subtotal, total, advertencias };
}

interface LineaParaTexto {
  cantidad: number; precioUnitario: number; modalidad?: Modalidad | null;
  nombreEmpaque?: string | null; unidadesPorEmpaque?: number | null;
}

/** «2 und» · «1 Cubeta (x30)» · «0.5 lb»: cómo se llevó la línea (caja, ventas y recibo). */
export function cantidadLinea(l: LineaParaTexto, p: Producto | undefined) {
  if (esEmpaque(l)) {
    const nombre = l.nombreEmpaque ?? p?.nombreEmpaque ?? "Empaque";
    const u = l.unidadesPorEmpaque ?? p?.unidadesPorEmpaque;
    return `${fmtCant(l.cantidad)} ${nombre}${u ? ` (x${u})` : ""}`;
  }
  return `${fmtCant(l.cantidad)} ${p?.unidad === "LB" ? "lb" : "und"}`;
}

/** «2 und x $ 600» · «1 Cubeta (x30) x $ 16.500» */
export const detalleLinea = (l: LineaParaTexto, p: Producto | undefined) => `${cantidadLinea(l, p)} x ${cop(l.precioUnitario)}`;

/**
 * Stock de un producto con empaque, partido en empaques completos y sueltas.
 * null si no se vende por empaque o el stock no es positivo (ahí se muestra en unidades).
 */
export function enEmpaques(p: Pick<Producto, "permiteMenudeo" | "unidadesPorEmpaque" | "stock">) {
  const n = p.unidadesPorEmpaque ?? 0;
  if (!p.permiteMenudeo || n < 2 || p.stock <= 0) return null;
  const empaques = Math.floor(p.stock / n);
  return { empaques, sueltas: Math.round((p.stock - empaques * n) * 1000) / 1000 };
}
