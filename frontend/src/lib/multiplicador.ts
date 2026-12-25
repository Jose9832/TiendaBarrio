/**
 * Cantidad rápida, como en los POS de supermercado: se escribe «6*» y luego se escanea o elige el producto,
 * y entran 6 de una. Devuelve la cantidad si el texto es exactamente «número*» (1 a 9999), si no null.
 */
export function leerMultiplicador(texto: string): number | null {
  const m = /^\s*(\d{1,4})\s*\*\s*$/.exec(texto);
  if (!m) return null;
  const n = Number(m[1]);
  return n >= 1 ? n : null;
}
