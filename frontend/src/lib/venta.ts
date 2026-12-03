import type { LineaVenta, Producto } from "../api/types";
import { cantidad as fmtCant, redondear3 } from "./format";

/**
 * Debe coincidir con pos.redondeo del backend (application.properties, por defecto 50).
 * El total real lo calcula siempre el backend; esto es solo para mostrarlo mientras se arma la venta.
 */
export const REDONDEO = Number(import.meta.env.VITE_REDONDEO ?? 50);

export interface LineaCalculada {
  indice: number; producto: Producto | undefined; nombre: string; descripcion: string | null;
  cantidad: number; precio: number; subtotal: number;
}

/** Misma cuenta que VentaServiceImpl.registrar: cantidad × precio (al peso), total hacia abajo al múltiplo, mínimo uno. */
export function cotizar(lineas: LineaVenta[], productos: Map<string, Producto>) {
  const calculadas: LineaCalculada[] = lineas.map((l, indice) => {
    const p = productos.get(l.productoId);
    const precio = p?.precioLibre ? Number(l.precioUnitario ?? 0) : p?.precioVenta ?? 0;
    const cant = redondear3(l.cantidad);
    return { indice, producto: p, nombre: p?.nombre ?? "Producto", descripcion: l.descripcion ?? null, cantidad: cant, precio, subtotal: Math.round(cant * precio) };
  });
  const subtotal = calculadas.reduce((s, l) => s + l.subtotal, 0);
  let total = REDONDEO > 1 ? subtotal - (subtotal % REDONDEO) : subtotal;
  if (total === 0 && subtotal > 0) total = REDONDEO;

  const porProducto = new Map<string, number>();
  calculadas.forEach((l) => { if (l.producto && !l.producto.precioLibre) porProducto.set(l.producto.id, redondear3((porProducto.get(l.producto.id) ?? 0) + l.cantidad)); });
  const advertencias: string[] = [];
  porProducto.forEach((q, id) => {
    const p = productos.get(id)!;
    if (q > p.stock) advertencias.push(`${p.nombre}: hay ${fmtCant(p.stock)} y se venden ${fmtCant(q)} (el stock quedará negativo)`);
  });
  return { lineas: calculadas, subtotal, redondeo: total - subtotal, total, advertencias };
}
