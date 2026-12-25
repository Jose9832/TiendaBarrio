import { type ReactNode, useEffect } from "react";
import { useUi } from "../store/ui";
import { Icono } from "./Icono";

export function Modal() {
  const modal = useUi((s) => s.modal);
  const cerrar = useUi((s) => s.cerrar);
  // Escape cierra la ventana en cualquier pestaña (si un campo no lo usó antes, p. ej. para borrar su texto).
  useEffect(() => {
    if (!modal) return;
    const tecla = (e: KeyboardEvent) => { if (e.key === "Escape" && !e.defaultPrevented) cerrar(); };
    window.addEventListener("keydown", tecla);
    return () => window.removeEventListener("keydown", tecla);
  }, [modal, cerrar]);
  if (!modal) return null;
  return (
    <div className="fixed inset-0 z-50 flex items-end justify-center bg-stone-950/50 sm:items-center sm:p-4" onMouseDown={(e) => { if (e.target === e.currentTarget) cerrar(); }}>
      <div role="dialog" aria-modal="true" aria-labelledby="modal-titulo" className={`flex max-h-[92dvh] w-full flex-col overflow-hidden rounded-t-3xl bg-white shadow-2xl sm:rounded-3xl ${modal.ancho ?? "max-w-lg"}`}>
        <div className="flex items-start justify-between gap-4 border-b border-stone-200 px-5 py-4">
          <div className="min-w-0">
            <h2 id="modal-titulo" className="text-lg font-bold text-stone-900">{modal.titulo}</h2>
            {modal.subtitulo && <p className="text-sm text-stone-500">{modal.subtitulo}</p>}
          </div>
          <button type="button" onClick={cerrar} className="-mr-2 cursor-pointer rounded-xl p-2 text-stone-500 hover:bg-stone-100 hover:text-stone-900" aria-label="Cerrar">
            <Icono nombre="cerrar" />
          </button>
        </div>
        <div className="overflow-y-auto p-5">{modal.contenido}</div>
      </div>
    </div>
  );
}

export function Avisos() {
  const avisos = useUi((s) => s.avisos);
  return (
    <div className="pointer-events-none fixed right-4 bottom-36 z-[60] flex flex-col gap-2 md:bottom-5" aria-live="polite">
      {avisos.map((a) => (
        <div key={a.id} className={`pointer-events-auto max-w-xs rounded-2xl px-4 py-3 text-sm font-semibold shadow-lg ${a.tipo === "error" ? "bg-red-700 text-white" : a.tipo === "aviso" ? "bg-amber-700 text-white" : "bg-zinc-900 text-white"}`}>
          {a.texto}
        </div>
      ))}
    </div>
  );
}

export function Cargando({ texto = "Cargando…" }: { texto?: string }) {
  return <div className="py-16 text-center text-sm text-stone-500">{texto}</div>;
}

export function Vacio({ titulo, children }: { titulo: string; children?: ReactNode }) {
  return (
    <div className="tarjeta px-6 py-14 text-center text-stone-500">
      <p className="font-semibold text-stone-700">{titulo}</p>
      {children && <div className="mt-1 text-xs">{children}</div>}
    </div>
  );
}

export function Kpi({ titulo, valor, detalle, oscuro, color }: { titulo: string; valor: ReactNode; detalle?: ReactNode; oscuro?: boolean; color?: string }) {
  return (
    <div className={`rounded-2xl p-4 ${oscuro ? "bg-zinc-900 text-white" : "border border-stone-200 bg-white"}`}>
      <p className={`text-xs font-semibold uppercase ${oscuro ? "text-zinc-400" : "text-stone-500"}`}>{titulo}</p>
      <p className={`mt-1 text-2xl font-bold tabular-nums ${color ?? (oscuro ? "" : "text-stone-900")}`}>{valor}</p>
      {detalle && <p className={`mt-1 text-xs ${oscuro ? "text-zinc-400" : "text-stone-500"}`}>{detalle}</p>}
    </div>
  );
}

/** Grupo de botones tipo pestaña (segmented control). */
export function Segmentos<T extends string>({ opciones, valor, cambiar }: { opciones: [T, string][]; valor: T; cambiar: (v: T) => void }) {
  return (
    <div className="flex overflow-x-auto rounded-xl bg-stone-200 p-1">
      {opciones.map(([id, texto]) => (
        <button key={id} type="button" onClick={() => cambiar(id)} className={`flex-1 cursor-pointer whitespace-nowrap rounded-lg px-3 py-2 text-sm font-semibold ${valor === id ? "bg-white text-stone-900 shadow" : "text-stone-600"}`}>
          {texto}
        </button>
      ))}
    </div>
  );
}

export function BotonesRapidos({ valores, elegir, formato }: { valores: number[]; elegir: (v: number) => void; formato: (v: number) => string }) {
  return (
    <div className="grid grid-cols-4 gap-2">
      {valores.map((v) => (
        <button key={v} type="button" onClick={() => elegir(v)} className="min-h-10 cursor-pointer rounded-lg border border-stone-200 bg-stone-50 text-xs font-semibold tabular-nums hover:bg-stone-100">{formato(v)}</button>
      ))}
    </div>
  );
}
