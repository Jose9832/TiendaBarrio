import type { Medio, Unidad } from "../api/types";

export const uuid = (): string =>
  typeof crypto !== "undefined" && "randomUUID" in crypto
    ? crypto.randomUUID()
    : "xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx".replace(/[xy]/g, (c) => {
        const r = (Math.random() * 16) | 0;
        return (c === "x" ? r : (r & 0x3) | 0x8).toString(16);
      });

export const cop = (n: number | null | undefined) =>
  (Number(n) < 0 ? "- $ " : "$ ") + Math.abs(Math.round(Number(n) || 0)).toLocaleString("es-CO");

export const cantidad = (n: number) => {
  const v = Math.round((Number(n) || 0) * 1000) / 1000 + 0;
  return Number.isInteger(v) ? String(v) : v.toFixed(3).replace(/\.?0+$/, "");
};

/** numeric(12,3) */
export const redondear3 = (n: number) => Math.round(Number(n) * 1000) / 1000;

export const MEDIO: Record<Medio, string> = { EFECTIVO: "Efectivo", NEQUI: "Nequi", DAVIPLATA: "Daviplata", BREB: "Bre-B", FIADO: "Fiado" };
export const DIGITALES: Medio[] = ["NEQUI", "DAVIPLATA", "BREB"];
export const UNIDAD: Record<Unidad, string> = { UND: "und", LB: "lb", POR_VALOR: "und" };

export const normalizar = (s: string | null | undefined) =>
  String(s ?? "").normalize("NFD").replace(/[̀-ͯ]/g, "").toLowerCase().trim();

export const idCorto = (id: string) => id.replace(/-/g, "").slice(0, 6).toUpperCase();

/** AAAA-MM-DD en la hora local del equipo (Colombia). */
export const fechaLocal = (d: Date | string = new Date()) => {
  const x = typeof d === "string" ? new Date(d) : d;
  return `${x.getFullYear()}-${String(x.getMonth() + 1).padStart(2, "0")}-${String(x.getDate()).padStart(2, "0")}`;
};
export const hoy = () => fechaLocal(new Date());
export const sumarDias = (f: string, n: number) => {
  const [y, m, d] = f.split("-").map(Number);
  return fechaLocal(new Date(y, m - 1, d + n, 12));
};
const aFecha = (f: string) => { const [y, m, d] = f.split("-").map(Number); return new Date(y, m - 1, d, 12); };

export const fechaHora = (iso: string) => new Date(iso).toLocaleString("es-CO", { dateStyle: "short", timeStyle: "short" });
export const hora = (iso: string) => new Date(iso).toLocaleTimeString("es-CO", { hour: "2-digit", minute: "2-digit" });
export const diaCorto = (f: string) => aFecha(f).toLocaleDateString("es-CO", { weekday: "short" });
export function diaHumano(f: string) {
  const txt = aFecha(f).toLocaleDateString("es-CO", { weekday: "short", day: "numeric", month: "short" });
  if (f === hoy()) return `Hoy · ${txt}`;
  if (f === sumarDias(hoy(), -1)) return `Ayer · ${txt}`;
  return txt.charAt(0).toUpperCase() + txt.slice(1);
}
export const bytes = (b: number) => (b > 1048576 ? `${(b / 1048576).toFixed(1)} MB` : `${Math.round(b / 1024)} KB`);
/** Ganancia que el tendero busca sobre el costo al proveedor: 30 %. */
export const GANANCIA_SUGERIDA_PCT = 30;
/** Costo + 30 %, exacto (en pesos enteros; sin redondear a centenas). */
export const precioSugerido = (costo: number) => Math.round((costo * (100 + GANANCIA_SUGERIDA_PCT)) / 100);
/** Ganancia sobre el costo, en %. null si no hay costo con el que comparar. */
export const gananciaSobreCosto = (precio: number, costo: number) => (costo > 0 ? Math.round(((precio - costo) / costo) * 100) : null);

/** Celular de Colombia (10 dígitos que empiezan por 3) → 57XXXXXXXXXX para wa.me */
export function celularWhatsApp(raw: string | null | undefined) {
  const d = String(raw ?? "").replace(/\D/g, "");
  if (d.length === 10 && d.startsWith("3")) return `57${d}`;
  return d;
}
