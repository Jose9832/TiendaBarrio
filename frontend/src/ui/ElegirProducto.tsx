import { useEffect, useMemo, useRef, useState } from "react";
import { normalizar } from "../lib/format";
import { leerMultiplicador } from "../lib/multiplicador";

export type Opcion = { id: string; nombre: string; codigoBarras?: string | null; alias?: string | null; detalle?: string };

/**
 * Para armar listas de mercancía (entradas, traslados): se escanea el código o se escribe el nombre.
 * - Código exacto o un solo producto con ese nombre + Enter: se agrega.
 * - Varios parecidos: se muestran para tocar el que es.
 * - Código que no existe: avisa (onCodigoNuevo), p. ej. para crear el producto.
 * Si el cursor quedó en un botón (no en un campo), lo que se escanee entra igual en este buscador.
 */
export function ElegirProducto({ opciones, elegir, codigoNuevo, placeholder = "Escanee el código o escriba el nombre…" }: {
  opciones: Opcion[];
  /** cantidad: 1, o la que se escribió antes con «6*». */
  elegir: (id: string, cantidad: number) => void;
  codigoNuevo?: (codigo: string) => void;
  placeholder?: string;
}) {
  const [texto, setTexto] = useState("");
  const [multi, setMulti] = useState(1);
  const campo = useRef<HTMLInputElement>(null);
  const t = normalizar(texto.trim());

  const parecidos = useMemo(() => {
    if (!t) return [];
    return opciones.filter((o) => normalizar(o.nombre).includes(t) || normalizar(o.alias).includes(t) || (o.codigoBarras ?? "") === texto.trim()).slice(0, 8);
  }, [opciones, t, texto]);

  // Lo que se escanee con el cursor en un botón o en la ventana (no en un campo) entra en el buscador.
  useEffect(() => {
    const tecla = (e: KeyboardEvent) => {
      const el = e.target as HTMLElement | null;
      const enCampo = !!el && (el.tagName === "INPUT" || el.tagName === "TEXTAREA" || el.tagName === "SELECT" || el.isContentEditable);
      if (!enCampo && e.key.length === 1 && !e.ctrlKey && !e.altKey && !e.metaKey) campo.current?.focus();
    };
    window.addEventListener("keydown", tecla, true);
    return () => window.removeEventListener("keydown", tecla, true);
  }, []);

  function tomar(id: string) {
    elegir(id, multi);
    setMulti(1);
    setTexto("");
    campo.current?.focus(); // listo para el siguiente
  }

  function enter() {
    const c = texto.trim();
    if (!c) return;
    const porCodigo = opciones.find((o) => o.codigoBarras && o.codigoBarras === c);
    if (porCodigo) return tomar(porCodigo.id);
    if (parecidos.length === 1) return tomar(parecidos[0].id);
    // Sin coincidencias y con cara de código (números, sin espacios): no está registrado.
    if (parecidos.length === 0 && /^[0-9A-Za-z.\-_/]{4,}$/.test(c) && /\d/.test(c)) {
      setTexto("");
      codigoNuevo?.(c);
    }
  }

  return (
    <div className="relative">
      <input ref={campo} aria-label="Buscar o escanear producto" autoFocus autoComplete="off" className="campo" placeholder={placeholder}
        value={texto} onChange={(e) => {
          const n = leerMultiplicador(e.target.value);
          if (n) { setMulti(n); setTexto(""); } else setTexto(e.target.value);
        }}
        onKeyDown={(e) => {
          if (e.key === "Enter") { e.preventDefault(); enter(); }
          if (e.key === "Escape" && (texto || multi > 1)) { e.preventDefault(); e.stopPropagation(); setTexto(""); setMulti(1); }
        }} />
      {multi > 1 ? (
        <p className="mt-1 text-xs font-semibold text-emerald-700">× {multi}: el próximo producto entra con {multi} <button type="button" onClick={() => setMulti(1)} className="ml-1 cursor-pointer underline">cancelar</button></p>
      ) : <p className="mt-1 text-[11px] text-stone-400">Escriba <strong>12*</strong> y escanee para sumar 12 de una.</p>}
      {texto.trim() && (
        <div className="absolute inset-x-0 top-full z-10 mt-1 max-h-64 overflow-y-auto rounded-xl border border-stone-200 bg-white shadow-lg">
          {parecidos.length === 0 ? (
            <p className="px-3 py-2 text-sm text-stone-500">Nada con «{texto.trim()}». {codigoNuevo ? "Si es un código, presione Enter para crear el producto." : ""}</p>
          ) : parecidos.map((o) => (
            <button key={o.id} type="button" onClick={() => tomar(o.id)} className="flex w-full cursor-pointer items-center justify-between gap-3 px-3 py-2 text-left text-sm hover:bg-stone-100">
              <span className="min-w-0 truncate font-medium text-stone-900">{o.nombre}</span>
              <span className="shrink-0 text-xs text-stone-500 tabular-nums">{o.detalle}</span>
            </button>
          ))}
        </div>
      )}
    </div>
  );
}
