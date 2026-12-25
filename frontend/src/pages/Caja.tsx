import { type FormEvent, useEffect, useMemo, useRef, useState } from "react";
import { api } from "../api/api";
import type { Modalidad, Producto, Turno } from "../api/types";
import { cantidad, cop, fechaHora, fechaLocal, hoy, normalizar, redondear3, UNIDAD } from "../lib/format";
import { useLectorCodigo } from "../lib/lector";
import { useAccion, useCaja, useCatalogo, useCategorias } from "../lib/queries";
import { leerMultiplicador } from "../lib/multiplicador";
import { cantidadLinea, cotizar, REDONDEO, unidadesLinea } from "../lib/venta";
import { useTicket } from "../store/ticket";
import { abrirModal, avisar, cerrarModal, useUi } from "../store/ui";
import { BotonesRapidos, Cargando } from "../ui/Comunes";
import { Icono } from "../ui/Icono";
import { abrirCobro } from "./Cobro";
import { abrirProducto } from "./Inventario";
import { useEsDueno } from "../store/sesion";

export default function Caja() {
  const caja = useCaja();
  if (caja.isLoading) return <Cargando />;
  if (!caja.data) return <AbrirCaja />;
  return <PantallaVenta turno={caja.data} />;
}

/** POST /api/caja/abrir. Se usa también en la pestaña Turno. */
export function AbrirCaja() {
  const [base, setBase] = useState("150000");
  const abrir = useAccion((b: number) => api.abrirCaja(b), { ok: (t) => { avisar(`Caja abierta con ${cop(t.base)}`); useUi.getState().ir("caja"); } });
  return (
    <div className="tarjeta mx-auto max-w-lg space-y-4 p-6">
      <div className="flex items-center gap-3">
        <span className="flex size-12 items-center justify-center rounded-2xl bg-amber-100 text-amber-800"><Icono nombre="turno" className="size-6" /></span>
        <div>
          <h1 className="text-xl font-bold text-stone-900">La caja está cerrada</h1>
          <p className="text-sm text-stone-500">No se puede vender sin abrir la caja. Cuente el efectivo con el que arranca.</p>
        </div>
      </div>
      <form onSubmit={(e) => { e.preventDefault(); abrir.mutate(Math.round(Number(base) || 0)); }} className="space-y-3">
        <label className="etiqueta" htmlFor="base">Base (efectivo inicial)</label>
        <input id="base" type="number" min={0} step={1} inputMode="numeric" className="campo text-2xl font-bold tabular-nums" value={base} onChange={(e) => setBase(e.target.value)} />
        <BotonesRapidos valores={[50000, 100000, 150000, 200000]} elegir={(v) => setBase(String(v))} formato={cop} />
        <button type="submit" disabled={abrir.isPending} className="boton-primario w-full">Abrir caja</button>
      </form>
    </div>
  );
}

/** "cat:<id>" filtra por esa categoría. */
type Filtro = "todos" | "libra" | "favoritos" | `cat:${string}`;

function PantallaVenta({ turno }: { turno: Turno }) {
  const { productos, mapa, isLoading } = useCatalogo();
  const ticket = useTicket();
  const [buscar, setBuscar] = useState("");
  const [filtro, setFiltro] = useState<Filtro>("todos");
  const buscador = useRef<HTMLInputElement>(null);
  const cot = cotizar(ticket.lineas, mapa);
  const libres = productos.filter((p) => p.precioLibre);
  const favoritos = productos.filter((p) => p.favorito);
  const viejo = fechaLocal(turno.abiertoEn) !== hoy();
  const esDueno = useEsDueno();
  const categorias = useCategorias().data ?? [];
  // Solo las categorías que tienen productos a la venta, en orden alfabético.
  const conProductos = categorias.filter((c) => productos.some((p) => p.categoriaId === c.id));
  // «6*» + producto: entran 6 de una. Se gasta con el siguiente producto.
  const [multi, setMulti] = useState(1);
  const multiRef = useRef(1);
  multiRef.current = multi;
  const [confirmarVaciar, setConfirmarVaciar] = useState(false);
  useEffect(() => { if (!confirmarVaciar) return; const t = setTimeout(() => setConfirmarVaciar(false), 4000); return () => clearTimeout(t); }, [confirmarVaciar]);

  const lista = useMemo(() => {
    const t = normalizar(buscar);
    return productos
      .filter((p) => !t || normalizar(p.nombre).includes(t) || normalizar(p.alias).includes(t) || (!!p.codigoBarras && p.codigoBarras === buscar.trim()))
      .filter((p) => filtro === "todos" || (filtro === "libra" ? p.unidad === "LB" : filtro === "favoritos" ? p.favorito : p.categoriaId === filtro.slice(4)))
      .sort((a, b) => Number(a.precioLibre) - Number(b.precioLibre) || a.nombre.localeCompare(b.nombre, "es"));
  }, [productos, buscar, filtro]);

  // Atajos: F1 buscar · F2 cobrar · F4 fiado (la pistola lectora la atiende useLectorCodigo, más abajo)
  useEffect(() => {
    const tecla = (e: KeyboardEvent) => {
      if (useUi.getState().modal) { if (e.key === "Escape") cerrarModal(); return; }
      if (e.key === "F1") { e.preventDefault(); buscador.current?.focus(); }
      // Escribir «6*» sin tener el cursor en el buscador: el número va al buscador.
      const el = e.target as HTMLElement | null;
      const enCampo = !!el && (el.tagName === "INPUT" || el.tagName === "TEXTAREA" || el.tagName === "SELECT");
      if (!enCampo && /^[0-9*]$/.test(e.key) && !e.ctrlKey && !e.altKey && !e.metaKey) buscador.current?.focus();
      if (e.key === "F2" && useTicket.getState().lineas.length) { e.preventDefault(); abrirCobro("efectivo"); }
      if (e.key === "F4" && useTicket.getState().lineas.length) { e.preventDefault(); abrirCobro("fiado"); }
    };
    window.addEventListener("keydown", tecla);
    return () => window.removeEventListener("keydown", tecla);
  }, []);

  function tocar(p: Producto) {
    const n = multiRef.current;
    if (n !== 1) setMulti(1);
    if (n > 1 && !p.precioLibre && p.unidad !== "LB") {
      // Con cantidad rápida no se pregunta suelto/empaque: va como esté configurado, o suelto.
      sumarConAviso(p, n, p.permiteMenudeo && p.ventaPorDefecto === "EMPAQUE" ? "EMPAQUE" : "UNIDAD");
      return avisar(`+${n} ${p.nombre}`);
    }
    if (p.precioLibre) return abrirModal({ titulo: `${p.nombre} (precio libre)`, subtitulo: "Para lo que no está en el catálogo", ancho: "max-w-md", contenido: <ModalPrecioLibre producto={p} /> });
    if (p.unidad === "LB") return abrirModal({ titulo: p.nombre, subtitulo: `${cop(p.precioVenta)} la libra · Hay ${cantidad(p.stock)} lb`, ancho: "max-w-md", contenido: <ModalLibra producto={p} /> });
    if (p.permiteMenudeo && p.ventaPorDefecto === "EMPAQUE") return sumarConAviso(p, 1, "EMPAQUE");
    if (p.permiteMenudeo && p.ventaPorDefecto === "UNIDAD") return sumarConAviso(p, 1, "UNIDAD");
    if (p.permiteMenudeo) return abrirModal({ titulo: p.nombre, subtitulo: `¿Suelto o por ${p.nombreEmpaque?.toLowerCase()}? · Hay ${cantidad(p.stock)} und`, ancho: "max-w-md", contenido: <ModalEmpaque producto={p} /> });
    sumarConAviso(p, 1, "UNIDAD");
  }

  /** Lector de código de barras o QR: escribe el código y manda Enter. */
  function porCodigo(codigo: string) {
    const c = codigo.trim();
    return c ? productos.find((p) => p.codigoBarras === c) : undefined;
  }

  /** Parece un código (sin espacios, 6 o más caracteres, con números) y no es de ningún producto. */
  const pareceCodigo = (c: string) => /^[0-9A-Za-z.\-_/]{6,}$/.test(c) && /\d/.test(c);

  function codigoNuevo(c: string) {
    if (!esDueno) return avisar(`El código ${c} no está registrado. Pídale al dueño que cree el producto.`, "error");
    abrirProducto(null, { codigo: c, alCrear: tocar });
  }

  // Pistola lectora (de Andry): suma el producto aunque el buscador no tenga el foco.
  // Si el código no existe, el dueño lo crea ahí mismo y queda en la venta.
  useLectorCodigo((codigo) => {
    setBuscar("");
    const p = porCodigo(codigo);
    if (p) tocar(p); else codigoNuevo(codigo.trim());
  });

  if (isLoading) return <Cargando texto="Cargando productos…" />;

  return (
    <div className="space-y-4">
      {viejo && (
        <button type="button" onClick={() => useUi.getState().ir("turno")} className="w-full cursor-pointer rounded-2xl border border-red-200 bg-red-50 p-3 text-left text-sm text-red-800">
          <strong>La caja sigue abierta desde el {fechaHora(turno.abiertoEn)}.</strong> Haga el cierre y abra una nueva para que las cuentas del día cuadren.
        </button>
      )}
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold text-stone-900">Caja</h1>
          <p className="text-sm text-stone-500">Toque un producto para sumarlo · busque por nombre o como lo llama el barrio</p>
        </div>
        <div className="flex flex-wrap gap-2">
          {libres.map((p) => <button key={p.id} type="button" onClick={() => tocar(p)} className="boton-secundario"><Icono nombre="mas" className="size-4" /> {p.nombre} ($)</button>)}
        </div>
      </div>

      <div className="grid grid-cols-1 items-start gap-4 lg:grid-cols-12">
        <div className="space-y-3 lg:col-span-7">
          <div className="relative">
            <span className="pointer-events-none absolute top-4 left-4 text-stone-400"><Icono nombre="buscar" /></span>
            <input ref={buscador} type="search" autoComplete="off" className="campo h-14 rounded-2xl pr-14 pl-12 text-base sm:text-lg" placeholder="Buscar o escanear: arroz, pola, queso…" value={buscar}
              onChange={(e) => {
                const n = leerMultiplicador(e.target.value);
                if (n) { setMulti(n); setBuscar(""); } else setBuscar(e.target.value);
              }}
              onKeyDown={(e) => {
                if (e.key === "Escape") { setBuscar(""); setMulti(1); }
                if (e.key === "Enter") {
                  const escaneado = porCodigo(buscar);
                  if (escaneado || lista.length === 1) { e.preventDefault(); setBuscar(""); tocar(escaneado ?? lista[0]); }
                  else if (lista.length === 0 && pareceCodigo(buscar.trim())) { e.preventDefault(); const c = buscar.trim(); setBuscar(""); codigoNuevo(c); }
                }
              }} />
            <kbd className="tecla pointer-events-none absolute top-4 right-4 hidden text-stone-500 lg:inline">F1</kbd>
          </div>
          {multi > 1 ? (
            <div className="flex items-center justify-between rounded-xl border border-emerald-300 bg-emerald-50 px-3 py-2 text-sm text-emerald-900">
              <span><strong className="text-base tabular-nums">× {multi}</strong> · escanee o toque el producto y entran {multi} de una</span>
              <button type="button" onClick={() => setMulti(1)} className="cursor-pointer rounded-lg px-2 py-1 text-xs font-semibold hover:bg-emerald-100">Cancelar</button>
            </div>
          ) : (
            <p className="hidden text-xs text-stone-400 lg:block">Truco: escriba <kbd className="tecla">6*</kbd> y escanee para sumar 6 iguales de una.</p>
          )}

          {favoritos.length > 0 && (
            <div className="rounded-2xl border border-stone-200 bg-white p-3">
              <p className="mb-2 text-xs font-semibold tracking-wide text-stone-500 uppercase">Favoritos</p>
              <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
                {favoritos.map((p) => (
                  <button key={p.id} type="button" onClick={() => tocar(p)} className="flex min-h-11 cursor-pointer items-center justify-between gap-2 rounded-xl border border-stone-200 bg-stone-50 px-3 py-2 text-left transition hover:border-stone-400 hover:bg-stone-100">
                    <span className="min-w-0"><span className="block truncate text-xs font-bold text-stone-900">{p.nombre}</span>
                      <span className="block text-xs font-semibold text-stone-600 tabular-nums">{p.precioLibre ? "Precio libre" : cop(p.precioVenta)}</span></span>
                    <span className="flex size-6 shrink-0 items-center justify-center rounded-lg bg-zinc-900 text-sm font-bold text-white">+</span>
                  </button>
                ))}
              </div>
            </div>
          )}

          <div className="-mx-1 flex gap-1.5 overflow-x-auto px-1 pb-1">
            {([["todos", "Todos"], ["libra", "Por libra"], ["favoritos", "Favoritos"], ...conProductos.map((c) => [`cat:${c.id}`, c.nombre])] as [Filtro, string][]).map(([id, t]) => (
              <button key={id} type="button" onClick={() => setFiltro(filtro === id && id !== "todos" ? "todos" : id)} className={`shrink-0 cursor-pointer rounded-xl border px-3.5 py-2 text-sm font-semibold whitespace-nowrap transition ${filtro === id ? "border-zinc-900 bg-zinc-900 text-white" : "border-stone-200 bg-white text-stone-600 hover:border-stone-400"}`}>{t}</button>
            ))}
          </div>

          <div className="grid grid-cols-2 gap-2.5 sm:grid-cols-3">
            {lista.length === 0 ? (
              <div className="tarjeta col-span-full py-14 text-center text-stone-500">
                <p className="font-semibold text-stone-700">No se encontró ese producto</p>
                {libres[0] && <p className="mt-1 text-xs">Pruebe otro nombre o use <strong>{libres[0].nombre} ($)</strong>.</p>}
              </div>
            ) : lista.map((p) => <TarjetaProducto key={p.id} p={p} tocar={tocar} />)}
          </div>
        </div>

        <aside id="venta-actual" className="flex scroll-mt-20 flex-col overflow-hidden rounded-3xl border border-stone-200 bg-white shadow-sm lg:sticky lg:top-20 lg:col-span-5">
          <div className="flex items-center justify-between border-b border-stone-200 bg-stone-50 px-5 py-3.5">
            <div><h2 className="text-base font-bold text-stone-900">Venta actual</h2><p className="text-xs text-stone-500">{ticket.lineas.length} línea(s)</p></div>
            {/* Dos toques para vaciar: un clic sin querer no borra la cuenta. */}
            <button type="button" disabled={!ticket.lineas.length}
              onClick={() => { if (!confirmarVaciar) return setConfirmarVaciar(true); setConfirmarVaciar(false); ticket.nueva(); avisar("Venta vaciada", "aviso"); }}
              className={`cursor-pointer rounded-lg px-2.5 py-1.5 text-xs font-semibold disabled:opacity-40 ${confirmarVaciar ? "bg-red-600 text-white hover:bg-red-700" : "text-red-600 hover:bg-red-50"}`}>
              {confirmarVaciar ? "¿Seguro? Toque otra vez" : "Vaciar"}
            </button>
          </div>
          <div className="max-h-[380px] divide-y divide-stone-100 overflow-y-auto">
            {cot.lineas.length === 0 ? (
              <div className="px-6 py-14 text-center text-stone-400">
                <Icono nombre="caja" className="mx-auto mb-2 size-10 text-stone-300" />
                <p className="text-sm font-semibold text-stone-600">Venta vacía</p>
                <p className="mt-1 text-xs">Toque productos para armar la cuenta.</p>
              </div>
            ) : cot.lineas.map((l) => {
              const p = l.producto;
              const sinStock = p && !p.precioLibre && cantidadEnTicket(p) > p.stock;
              const conEmpaque = p?.permiteMenudeo || l.modalidad === "EMPAQUE";
              return (
                <div key={l.indice} className="flex items-center justify-between gap-2 px-4 py-3 hover:bg-stone-50">
                  <div className="min-w-0 flex-1">
                    <p className="truncate text-sm font-semibold text-stone-900">{l.descripcion || l.nombre}</p>
                    <p className="text-xs text-stone-500 tabular-nums">
                      {p?.precioLibre ? `${l.nombre} · precio libre` : p?.unidad === "LB" ? `${cantidad(l.cantidad)} lb × ${cop(l.precio)}/lb`
                        : conEmpaque ? `${cantidadLinea({ cantidad: l.cantidad, precioUnitario: l.precio, modalidad: l.modalidad }, p)} · ${cop(l.precio)} c/u` : `${cop(l.precio)} c/u`}
                      {sinStock && <span className="ml-1 font-semibold text-amber-700">· sin stock suficiente</span>}
                    </p>
                    {p?.permiteMenudeo && (
                      <button type="button" onClick={() => sumarConAviso(p, 1, l.modalidad === "EMPAQUE" ? "UNIDAD" : "EMPAQUE")} className="mt-0.5 cursor-pointer text-xs font-semibold text-emerald-700 hover:underline">
                        + 1 {l.modalidad === "EMPAQUE" ? "suelta" : (p.nombreEmpaque ?? "empaque").toLowerCase()}
                      </button>
                    )}
                  </div>
                  <div className="flex shrink-0 items-center gap-2">
                    {p && !p.precioLibre && p.unidad !== "LB" ? (
                      <div className="flex items-center rounded-lg border border-stone-300 bg-white">
                        <button type="button" aria-label="Menos" onClick={() => ticket.sumar(p.id, -1, l.modalidad)} className="flex size-9 cursor-pointer items-center justify-center rounded-l-lg font-bold text-stone-700 hover:bg-stone-100">-</button>
                        <span className="px-2 text-sm font-bold tabular-nums">{cantidad(l.cantidad)}</span>
                        <button type="button" aria-label="Más" onClick={() => sumarConAviso(p, 1, l.modalidad)} className="flex size-9 cursor-pointer items-center justify-center rounded-r-lg font-bold text-stone-700 hover:bg-stone-100">+</button>
                      </div>
                    ) : p && (
                      <button type="button" onClick={() => abrirModal(p.precioLibre
                        ? { titulo: `${p.nombre} (precio libre)`, ancho: "max-w-md", contenido: <ModalPrecioLibre producto={p} indice={l.indice} /> }
                        : { titulo: p.nombre, subtitulo: `${cop(p.precioVenta)} la libra · Hay ${cantidad(p.stock)} lb`, ancho: "max-w-md", contenido: <ModalLibra producto={p} indice={l.indice} /> })}
                        className="cursor-pointer rounded-lg border border-stone-300 bg-stone-100 px-2.5 py-1.5 text-xs font-semibold text-stone-800 hover:bg-stone-200">Cambiar</button>
                    )}
                    <span className="w-20 text-right text-sm font-bold text-stone-900 tabular-nums">{cop(l.subtotal)}</span>
                    <button type="button" title="Quitar" aria-label="Quitar" onClick={() => ticket.quitar(l.indice)} className="cursor-pointer rounded-lg p-1.5 text-stone-400 hover:bg-red-50 hover:text-red-600"><Icono nombre="cerrar" className="size-4" /></button>
                  </div>
                </div>
              );
            })}
          </div>
          <div className="space-y-3 border-t border-stone-200 bg-stone-50 p-5">
            {cot.redondeo !== 0 && (
              <div className="space-y-0.5 text-sm text-stone-600 tabular-nums">
                <div className="flex justify-between"><span>Subtotal</span><span>{cop(cot.subtotal)}</span></div>
                <div className="flex justify-between"><span>{cot.redondeo > 0 ? `Mínimo a cobrar ($${REDONDEO})` : `Redondeo (a $${REDONDEO})`}</span><span>{cop(cot.redondeo)}</span></div>
              </div>
            )}
            <div className="flex items-baseline justify-between">
              <span className="text-sm font-semibold tracking-wide text-stone-600 uppercase">Total</span>
              <span className="text-3xl font-bold text-stone-900 tabular-nums">{cop(cot.total)}</span>
            </div>
            <div className="grid grid-cols-3 gap-2">
              <button type="button" disabled={!ticket.lineas.length} onClick={() => abrirCobro("fiado")} className="boton-secundario text-sm">Fiado <kbd className="tecla hidden lg:inline">F4</kbd></button>
              <button type="button" disabled={!ticket.lineas.length} onClick={() => abrirCobro("efectivo")} className="boton-primario col-span-2 text-base">Cobrar <kbd className="tecla hidden border-white/40 text-white lg:inline">F2</kbd></button>
            </div>
          </div>
        </aside>
      </div>

      {/* En el celular, el total y el botón de cobrar siempre a la vista */}
      {ticket.lineas.length > 0 && (
        <div className="fixed inset-x-0 bottom-[3.75rem] z-30 border-t border-stone-200 bg-white px-4 py-2.5 md:hidden">
          <div className="flex items-center gap-3">
            <button type="button" onClick={() => document.getElementById("venta-actual")?.scrollIntoView({ behavior: "smooth" })} className="min-w-0 flex-1 cursor-pointer text-left">
              <p className="text-xs text-stone-500">{ticket.lineas.length} producto(s) · ver venta</p>
              <p className="text-xl font-bold text-stone-900 tabular-nums">{cop(cot.total)}</p>
            </button>
            <button type="button" onClick={() => abrirCobro("fiado")} className="boton-secundario">Fiado</button>
            <button type="button" onClick={() => abrirCobro("efectivo")} className="boton-primario px-6">Cobrar</button>
          </div>
        </div>
      )}
    </div>
  );
}

function TarjetaProducto({ p, tocar }: { p: Producto; tocar: (p: Producto) => void }) {
  const badge = p.precioLibre ? "bg-stone-100 text-stone-600" : p.stock <= 0 ? "bg-red-100 text-red-700" : p.seEstaAcabando ? "bg-amber-100 text-amber-800" : "bg-stone-100 text-stone-600";
  return (
    <button type="button" onClick={() => tocar(p)} className="flex min-h-[7.5rem] cursor-pointer flex-col justify-between gap-2.5 rounded-2xl border border-stone-200 bg-white p-3.5 text-left shadow-sm transition hover:border-stone-400">
      <span className="block space-y-1.5">
        <span className="flex items-center justify-between gap-1">
          <span className="truncate rounded-md bg-stone-100 px-2 py-0.5 text-xs font-medium text-stone-600">{p.precioLibre ? "Precio libre" : p.unidad === "LB" ? "Por libra" : p.permiteMenudeo ? `Und · ${p.nombreEmpaque}` : "Unidad"}</span>
          <span className={`shrink-0 rounded-md px-2 py-0.5 text-xs font-semibold tabular-nums ${badge}`}>{p.precioLibre ? "—" : `${cantidad(p.stock)} ${UNIDAD[p.unidad]}`}</span>
        </span>
        <span className="block text-sm leading-snug font-semibold text-stone-900">{p.nombre}</span>
      </span>
      <span className="flex items-center justify-between border-t border-stone-100 pt-1">
        <span className="text-base font-bold text-stone-900 tabular-nums">{p.precioLibre ? "$ ?" : cop(p.precioVenta)}{p.unidad === "LB" && <span className="text-xs font-normal text-stone-500">/lb</span>}
          {p.permiteMenudeo && p.precioEmpaque != null && <span className="block text-xs font-normal text-stone-500">{p.nombreEmpaque} x{p.unidadesPorEmpaque}: {cop(p.precioEmpaque)}</span>}</span>
        <span className="text-xs font-semibold text-stone-600">+ Añadir</span>
      </span>
    </button>
  );
}

/** Unidades de inventario de ese producto que ya van en el ticket (un empaque cuenta todas sus unidades). */
const cantidadEnTicket = (p: Producto) =>
  useTicket.getState().lineas.filter((l) => l.productoId === p.id).reduce((s, l) => s + unidadesLinea(l, p), 0);

function sumarConAviso(p: Producto, delta: number, modalidad: Modalidad = "UNIDAD") {
  const antes = cantidadEnTicket(p);
  useTicket.getState().sumar(p.id, delta, modalidad);
  avisoStock(p, antes, cantidadEnTicket(p));
}

/** Producto con empaque: suelto (precio por unidad) o el empaque completo (descuenta todas sus unidades). */
function ModalEmpaque({ producto }: { producto: Producto }) {
  const [cuantos, setCuantos] = useState("1");
  const n = Math.max(1, Math.floor(Number(cuantos) || 1));
  const elegir = (m: Modalidad) => { sumarConAviso(producto, n, m); cerrarModal(); };
  return (
    <div className="space-y-4">
      <div><label className="etiqueta" htmlFor="emp-n">Cantidad</label>
        <input id="emp-n" type="number" min={1} step={1} inputMode="numeric" className="campo text-xl font-bold tabular-nums" value={cuantos} onChange={(e) => setCuantos(e.target.value)} />
        <div className="mt-2"><BotonesRapidos valores={[1, 2, 3, 5]} elegir={(v) => setCuantos(String(v))} formato={String} /></div></div>
      <div className="grid grid-cols-2 gap-3">
        <button type="button" autoFocus onClick={() => elegir("UNIDAD")} className="flex cursor-pointer flex-col items-start gap-1 rounded-2xl border-2 border-stone-200 bg-white p-4 text-left hover:border-zinc-900">
          <span className="text-sm font-bold text-stone-900">Suelto</span>
          <span className="text-xs text-stone-500">{n} und</span>
          <span className="text-lg font-bold tabular-nums">{cop(n * producto.precioVenta)}</span>
        </button>
        <button type="button" onClick={() => elegir("EMPAQUE")} className="flex cursor-pointer flex-col items-start gap-1 rounded-2xl border-2 border-stone-200 bg-white p-4 text-left hover:border-zinc-900">
          <span className="text-sm font-bold text-stone-900">Por {producto.nombreEmpaque?.toLowerCase()}</span>
          <span className="text-xs text-stone-500">{n} × {producto.unidadesPorEmpaque} und</span>
          <span className="text-lg font-bold tabular-nums">{cop(n * (producto.precioEmpaque ?? 0))}</span>
        </button>
      </div>
      <button type="button" onClick={cerrarModal} className="boton-secundario w-full">Cancelar</button>
    </div>
  );
}

/** Se puede vender sin stock: solo se avisa una vez, cuando la cantidad pasa de lo que hay. */
function avisoStock(p: Producto, antes: number, despues: number) {
  if (despues > p.stock && antes <= p.stock)
    avisar(`Ojo: de ${p.nombre} hay ${cantidad(p.stock)} ${UNIDAD[p.unidad]}. Se puede vender igual; el stock quedará negativo.`, "aviso");
}

function ModalPrecioLibre({ producto, indice = null }: { producto: Producto; indice?: number | null }) {
  const actual = indice != null ? useTicket.getState().lineas[indice] : null;
  const [desc, setDesc] = useState(actual?.descripcion ?? "");
  const [valor, setValor] = useState(actual?.precioUnitario ? String(actual.precioUnitario) : "");
  const poner = useTicket((s) => s.poner);
  function listo(e: FormEvent) {
    e.preventDefault();
    const v = Math.round(Number(valor) || 0);
    if (v <= 0) return avisar(`Escriba el precio de «${producto.nombre}»`, "error");
    poner({ productoId: producto.id, cantidad: 1, precioUnitario: v, descripcion: desc.trim() || null }, indice);
    cerrarModal();
  }
  return (
    <form onSubmit={listo} className="space-y-4">
      <div><label className="etiqueta" htmlFor="pl-desc">¿Qué es? (opcional)</label>
        <input id="pl-desc" className="campo" maxLength={120} placeholder="Ej: hielo, dulces, recarga…" value={desc} onChange={(e) => setDesc(e.target.value)} /></div>
      <div><label className="etiqueta" htmlFor="pl-valor">Valor ($)</label>
        <input id="pl-valor" type="number" min={1} step={1} inputMode="numeric" autoFocus className="campo text-xl font-bold tabular-nums" placeholder="2000" value={valor} onChange={(e) => setValor(e.target.value)} />
        <div className="mt-2"><BotonesRapidos valores={[500, 1000, 2000, 5000]} elegir={(v) => setValor(String(v))} formato={cop} /></div></div>
      <div className="flex gap-3 pt-2">
        <button type="button" onClick={cerrarModal} className="boton-secundario flex-1">Cancelar</button>
        <button type="submit" className="boton-primario flex-1">{actual ? "Guardar" : "Agregar"}</button>
      </div>
    </form>
  );
}

/** Por libra: el backend cobra cantidad × precio al peso; la cantidad se guarda con 3 decimales. */
function ModalLibra({ producto, indice = null }: { producto: Producto; indice?: number | null }) {
  const actual = indice != null ? useTicket.getState().lineas[indice] : null;
  const inicial = actual ? actual.cantidad : redondear3(2000 / producto.precioVenta);
  const [peso, setPeso] = useState(String(inicial));
  const [valor, setValor] = useState(String(Math.round(inicial * producto.precioVenta)));
  const poner = useTicket((s) => s.poner);
  const q = redondear3(Number(peso) || 0);
  const porValor = (v: string) => { setValor(v); const c = redondear3((Number(v) || 0) / producto.precioVenta); setPeso(c > 0 ? String(c) : ""); };
  const porPeso = (p: string) => { setPeso(p); const c = redondear3(Number(p) || 0); setValor(c > 0 ? String(Math.round(c * producto.precioVenta)) : ""); };
  function listo() {
    if (q <= 0) return avisar("Escriba un valor o un peso válido", "error");
    const antes = cantidadEnTicket(producto) - (actual?.cantidad ?? 0);
    poner({ productoId: producto.id, cantidad: q }, indice);
    avisoStock(producto, antes, antes + q);
    cerrarModal();
  }
  return (
    <div className="space-y-4">
      <div className="grid grid-cols-2 gap-3">
        <div><label className="etiqueta" htmlFor="lb-valor">Por valor ($)</label>
          <input id="lb-valor" type="number" min={50} step={1} inputMode="numeric" autoFocus className="campo text-lg font-bold tabular-nums" value={valor} onChange={(e) => porValor(e.target.value)} />
          <p className="mt-1 text-xs text-stone-400">«Deme $3.000»</p></div>
        <div><label className="etiqueta" htmlFor="lb-peso">Por peso (lb)</label>
          <input id="lb-peso" type="number" min={0.001} step="any" inputMode="decimal" className="campo text-lg font-bold tabular-nums" value={peso} onChange={(e) => porPeso(e.target.value)} /></div>
      </div>
      <BotonesRapidos valores={[1000, 2000, 5000, 10000]} elegir={(v) => porValor(String(v))} formato={cop} />
      <BotonesRapidos valores={[0.25, 0.5, 1, 2]} elegir={(v) => porPeso(String(v))} formato={(v) => `${v === 0.25 ? "¼" : v === 0.5 ? "½" : v} lb`} />
      <div className="flex justify-between rounded-xl bg-stone-100 px-3 py-2 text-sm"><span className="text-stone-600">Se cobra</span><strong className="tabular-nums">{cop(Math.round(q * producto.precioVenta))}</strong></div>
      {q > producto.stock && <p className="rounded-xl bg-amber-50 px-3 py-2 text-xs font-semibold text-amber-800">Hay {cantidad(producto.stock)} lb registradas. Se puede vender igual; el stock quedará negativo.</p>}
      <div className="flex gap-3 pt-2">
        <button type="button" onClick={cerrarModal} className="boton-secundario flex-1">Cancelar</button>
        <button type="button" onClick={listo} className="boton-primario flex-1">{actual ? "Guardar" : "Agregar"}</button>
      </div>
    </div>
  );
}

