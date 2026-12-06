/** Datos de la tienda que salen en el encabezado y en el recibo. Se pueden cambiar con variables VITE_*. */
export const TIENDA = {
  nombre: import.meta.env.VITE_TIENDA_NOMBRE ?? "Tienda RENACER de 7 Bocas",
  eslogan: import.meta.env.VITE_TIENDA_ESLOGAN ?? "¡Todo lo que necesitas en un solo lugar!",
  nequi: import.meta.env.VITE_TIENDA_NEQUI ?? "310 555 0192",
  /** Opcionales: NIT y teléfono salen en la tirilla solo si se configuran. */
  nit: import.meta.env.VITE_TIENDA_NIT ?? "",
  telefono: import.meta.env.VITE_TIENDA_TELEFONO ?? "",
  pie: import.meta.env.VITE_TIENDA_PIE ?? "¡Gracias por su compra, vecino!",
  /** Ancho del papel de la impresora térmica por defecto: 58 u 80 (mm). */
  papel: Number(import.meta.env.VITE_TIENDA_PAPEL ?? 80) === 58 ? 58 : 80
};
