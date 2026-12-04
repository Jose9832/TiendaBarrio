/** Datos de la tienda que salen en el encabezado y en el recibo. Se pueden cambiar con variables VITE_*. */
export const TIENDA = {
  nombre: import.meta.env.VITE_TIENDA_NOMBRE ?? "Tienda RENACER de 7 Bocas",
  eslogan: import.meta.env.VITE_TIENDA_ESLOGAN ?? "¡Todo lo que necesitas en un solo lugar!",
  nequi: import.meta.env.VITE_TIENDA_NEQUI ?? "310 555 0192"
};
