// Lectura de catálogos exportados de otro sistema (Tiendatek u otro) en Excel (.xlsx) o CSV.
// Todo pasa en el navegador: al backend solo llegan las filas ya separadas en columnas.
import type { FilaImportacion } from "../api/types";
import { normalizar } from "./format";

export type Campo = "codigoBarras" | "nombre" | "categoria" | "unidad" | "precioVenta" | "costo" | "stock";
export type Mapeo = Record<Campo, number | null>;

export const CAMPOS: { campo: Campo; titulo: string; obligatorio?: boolean }[] = [
  { campo: "codigoBarras", titulo: "Código" },
  { campo: "nombre", titulo: "Nombre", obligatorio: true },
  { campo: "categoria", titulo: "Categoría" },
  { campo: "unidad", titulo: "Unidad (UND / KG / LB)" },
  { campo: "precioVenta", titulo: "Precio venta", obligatorio: true },
  { campo: "costo", titulo: "Costo" },
  { campo: "stock", titulo: "Existencia" }
];

/** Encabezados típicos de las exportaciones (Tiendatek y otros POS), ya normalizados. */
const ALIAS: Record<Campo, string[]> = {
  codigoBarras: ["codigo de barras", "codigo barras", "cod barras", "codigo", "cod", "ean", "barcode", "plu", "sku", "referencia", "ref"],
  nombre: ["descripcion", "nombre del producto", "nombre producto", "nombre", "articulo", "producto", "item", "detalle"],
  categoria: ["categoria", "linea", "grupo", "familia", "departamento", "seccion"],
  unidad: ["unidad de medida", "unidad", "um", "medida", "presentacion"],
  precioVenta: ["precio venta", "precio de venta", "pvp", "precio publico", "valor venta", "precio unitario", "precio", "venta"],
  costo: ["costo", "costo unitario", "costo promedio", "precio compra", "precio de compra", "valor compra", "compra"],
  stock: ["existencia", "existencias", "stock", "inventario", "cantidad", "saldo", "disponible", "unidades"]
};

const limpio = (s: unknown) => normalizar(String(s ?? "")).replace(/[^a-z0-9 ]/g, " ").replace(/\s+/g, " ").trim();

/** Lee .xlsx o .csv y devuelve las filas como texto. */
export async function leerArchivo(archivo: File): Promise<string[][]> {
  const nombre = archivo.name.toLowerCase();
  if (nombre.endsWith(".xls")) throw new Error("Los archivos .xls (Excel 97-2003) no se pueden leer. Ábralo en Excel y guárdelo como .xlsx o .csv.");
  if (nombre.endsWith(".xlsx")) {
    const { readSheet } = await import("read-excel-file/browser");
    const filas = await readSheet(archivo);
    return filas.map((f) => f.map((c) => (c == null ? "" : c instanceof Date ? c.toISOString().slice(0, 10) : String(c))));
  }
  const bytes = await archivo.arrayBuffer();
  let texto = new TextDecoder("utf-8").decode(bytes);
  if (texto.includes("�")) texto = new TextDecoder("windows-1252").decode(bytes); // CSV guardado por Excel en Windows
  return leerCsv(texto.replace(/^﻿/, ""));
}

/** CSV con comillas; el separador (; , o tabulador) es el que más aparece en una de las primeras líneas. */
export function leerCsv(texto: string): string[][] {
  const primeras = texto.split(/\r?\n/, 15);
  const veces = (sep: string) => Math.max(...primeras.map((l) => l.split(sep).length - 1));
  const sep = [";", "\t", ","].map((s) => ({ s, n: veces(s) })).sort((a, b) => b.n - a.n)[0].s;
  const filas: string[][] = [];
  let fila: string[] = [], celda = "", comillas = false;
  for (let i = 0; i < texto.length; i++) {
    const c = texto[i];
    if (comillas) {
      if (c === '"' && texto[i + 1] === '"') { celda += '"'; i++; }
      else if (c === '"') comillas = false;
      else celda += c;
    } else if (c === '"') comillas = true;
    else if (c === sep) { fila.push(celda); celda = ""; }
    else if (c === "\n" || c === "\r") {
      if (c === "\r" && texto[i + 1] === "\n") i++;
      fila.push(celda); filas.push(fila); fila = []; celda = "";
    } else celda += c;
  }
  if (celda || fila.length) { fila.push(celda); filas.push(fila); }
  return filas.filter((f) => f.some((c) => c.trim() !== ""));
}

/** Busca la fila de encabezados en las primeras 15 (algunas exportaciones traen títulos arriba) y adivina las columnas. */
export function detectar(filas: string[][]): { encabezado: number; mapeo: Mapeo } {
  let mejor = { encabezado: 0, mapeo: vacio(), puntos: -1 };
  filas.slice(0, 15).forEach((f, i) => {
    const m = adivinar(f);
    const puntos = Object.values(m).filter((v) => v !== null).length;
    if (puntos > mejor.puntos) mejor = { encabezado: i, mapeo: m, puntos };
  });
  return { encabezado: mejor.encabezado, mapeo: mejor.mapeo };
}

const vacio = (): Mapeo => ({ codigoBarras: null, nombre: null, categoria: null, unidad: null, precioVenta: null, costo: null, stock: null });

function adivinar(encabezados: string[]): Mapeo {
  const m = vacio();
  const usados = new Set<number>();
  const cabs = encabezados.map(limpio);
  // Primero coincidencias exactas, después «contiene»: así «Precio compra» no se toma como precio de venta.
  for (const exacto of [true, false]) {
    for (const campo of Object.keys(ALIAS) as Campo[]) {
      if (m[campo] !== null) continue;
      for (const alias of ALIAS[campo]) {
        const i = cabs.findIndex((c, j) => !usados.has(j) && c !== "" && (exacto ? c === alias : c.includes(alias)));
        if (i >= 0) { m[campo] = i; usados.add(i); break; }
      }
    }
  }
  return m;
}

/**
 * Números como los escribe la gente: «$ 2.400», «2,400.00», «2.400,50», «24».
 * El último separador que aparece es el decimal, salvo que solo agrupe miles (1.250.000).
 */
export function numero(texto: string | null | undefined): number | null {
  let s = String(texto ?? "").replace(/[^\d.,-]/g, "");
  if (!s || s === "-") return null;
  const punto = s.lastIndexOf("."), coma = s.lastIndexOf(",");
  if (punto >= 0 && coma >= 0) {
    const dec = punto > coma ? "." : ",";
    s = s.split(dec === "." ? "," : ".").join("").replace(dec, ".");
  } else if (coma >= 0) {
    s = /^-?\d{1,3}(,\d{3})+$/.test(s) ? s.replace(/,/g, "") : s.replace(",", ".");
  } else if (punto >= 0) {
    s = /^-?\d{1,3}(\.\d{3})+$/.test(s) ? s.replace(/\./g, "") : s;
  }
  const n = Number(s);
  return Number.isFinite(n) ? n : null;
}

const texto = (f: string[], i: number | null) => (i === null ? null : (f[i] ?? "").trim() || null);
const plata = (f: string[], i: number | null) => { const n = i === null ? null : numero(f[i]); return n === null ? null : Math.round(n); };

/** Convierte las filas del archivo (después del encabezado) en filas para el backend. fila = número de fila en el archivo. */
export function aFilas(filas: string[][], encabezado: number, m: Mapeo): FilaImportacion[] {
  return filas.slice(encabezado + 1).map((f, i) => {
    const stock = m.stock === null ? null : numero(f[m.stock]);
    let codigo = texto(f, m.codigoBarras);
    if (codigo && /^\d+(\.0+)?$/.test(codigo)) codigo = codigo.replace(/\.0+$/, ""); // 7702001.0 de Excel → 7702001
    return {
      fila: encabezado + i + 2,
      codigoBarras: codigo, nombre: texto(f, m.nombre), categoria: texto(f, m.categoria), unidad: texto(f, m.unidad),
      precioVenta: plata(f, m.precioVenta), costo: plata(f, m.costo),
      stock: stock === null ? null : Math.round(stock * 1000) / 1000
    };
  }).filter((f) => f.nombre || f.codigoBarras || f.precioVenta);
}

/** Plantilla de ejemplo (CSV con ; y BOM para que Excel en español la abra bien). */
export function descargarPlantilla() {
  const csv = "\uFEFFCódigo;Nombre;Categoría;Unidad;Precio venta;Costo;Existencia\r\n"
    + "7702001000011;Arroz Diana 500 g;Granos;UND;2400;1900;24\r\n"
    + ";Papa pastusa;Verduras;LB;1800;1200;30\r\n";
  const url = URL.createObjectURL(new Blob([csv], { type: "text/csv;charset=utf-8" }));
  const a = document.createElement("a"); a.href = url; a.download = "plantilla-productos.csv";
  document.body.appendChild(a); a.click(); a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
