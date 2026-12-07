import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { api } from "../api/api";
import type { Medio, Venta } from "../api/types";
import { cantidad, cop, diaCorto, diaHumano, DIGITALES, hora, hoy, idCorto, MEDIO, normalizar, sumarDias } from "../lib/format";
import { useAccion, useCatalogo, useUsuarios } from "../lib/queries";
import { useEsDueno, useSesion } from "../store/sesion";
import { abrirModal, avisar, cerrarModal } from "../store/ui";
import { Cargando, Kpi, Vacio } from "../ui/Comunes";
import { Icono } from "../ui/Icono";
import { cantidadLinea, detalleLinea } from "../lib/venta";
import { abrirRecibo } from "./Recibo";

const sumaMedio = (vs: Venta[], m: Medio) => vs.filter((v) => v.estado === "COMPLETADA").reduce((s, v) => s + v.pagos.filter((p) => p.medio === m).reduce((a, p) => a + p.monto, 0), 0);

export default function Ventas() {
  const dueno = useEsDueno();
  const [dia, setDia] = useState(hoy());
  const [filtro, setFiltro] = useState("");
  const { mapa } = useCatalogo();
  const ventas = useQuery({ queryKey: ["ventas", dia], queryFn: () => api.ventasDelDia(dia) });
  const semana = useQuery({ queryKey: ["reporte", sumarDias(hoy(), -6), hoy()], queryFn: () => api.reporteDiario(sumarDias(hoy(), -6), hoy()), enabled: dueno });
  const delDia = useQuery({ queryKey: ["reporte", dia, dia], queryFn: () => api.reporteDiario(dia, dia), enabled: dueno }).data?.[0];

  const todas = ventas.data ?? [];
  const t = normalizar(filtro);
  const lista = !t ? todas : todas.filter((v) =>
    idCorto(v.id).toLowerCase().includes(t) || v.pagos.some((p) => normalizar(MEDIO[p.medio]).includes(t)) ||
    v.detalles.some((d) => normalizar(d.descripcion || mapa.get(d.productoId)?.nombre).includes(t)) || (t.startsWith("anul") && v.estado === "ANULADA"));
  const ok = todas.filter((v) => v.estado === "COMPLETADA");
  const vendido = ok.reduce((s, v) => s + v.total, 0);
  const efectivo = sumaMedio(todas, "EFECTIVO");
  const digital = DIGITALES.reduce((s, m) => s + sumaMedio(todas, m), 0);
  const dias = Array.from({ length: 7 }, (_, i) => sumarDias(hoy(), -i));
  const max = Math.max(1, ...(semana.data ?? []).map((r) => r.vendido));

  return (
    <div className="space-y-4">
      <div className="flex flex-col gap-3 lg:flex-row lg:items-end lg:justify-between">
        <div>
          <h1 className="text-2xl font-bold text-stone-900">Ventas</h1>
          <p className="text-sm text-stone-500">Las ventas no se borran: {dueno ? "se anulan con motivo y los productos vuelven al inventario" : "solo el dueño puede anularlas"}.</p>
        </div>
        <label className="flex items-center gap-2 rounded-2xl border border-stone-200 bg-white px-3 py-1.5">
          <span className="text-xs font-semibold text-stone-500">Fecha:</span>
          <input type="date" value={dia} max={hoy()} onChange={(e) => e.target.value && setDia(e.target.value)} className="min-h-9 cursor-pointer bg-transparent text-sm font-bold text-stone-900 outline-none" />
        </label>
      </div>

      <div className="flex gap-2 overflow-x-auto pb-1">
        {dias.map((d) => {
          const r = semana.data?.find((x) => x.fecha === d);
          return (
            <button key={d} type="button" onClick={() => setDia(d)} className={`shrink-0 cursor-pointer rounded-2xl border px-3.5 py-2.5 text-left ${d === dia ? "border-zinc-900 bg-zinc-900 text-white" : "border-stone-200 bg-white text-stone-800 hover:border-stone-400"}`}>
              <p className={`text-xs font-semibold ${d === dia ? "text-zinc-300" : "text-stone-500"}`}>{diaHumano(d)}</p>
              {r && <p className="mt-0.5 text-sm font-bold tabular-nums">{cop(r.vendido)}</p>}
            </button>
          );
        })}
      </div>

      <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
        <Kpi oscuro titulo="Vendido" valor={cop(vendido)} detalle={`${ok.length} venta(s)${todas.length > ok.length ? ` · ${todas.length - ok.length} anulada(s)` : ""}`} />
        <Kpi titulo="Efectivo + digital" valor={cop(efectivo + digital)} detalle={`Efec. ${cop(efectivo)} · Digital ${cop(digital)}`} />
        <Kpi titulo="Fiado del día" valor={cop(sumaMedio(todas, "FIADO"))} detalle="Lo que quedó debiendo la gente" color="text-amber-800" />
        {dueno && delDia ? <Kpi titulo="Ganancia" valor={cop(delDia.ganancia)} detalle={`Costo de lo vendido ${cop(delDia.costo)}`} color={delDia.ganancia < 0 ? "text-red-600" : undefined} />
          : <Kpi titulo="Promedio por venta" valor={cop(ok.length ? Math.round(vendido / ok.length) : 0)} />}
      </div>

      {dueno && semana.data && (
        <div className="tarjeta p-5">
          <h2 className="mb-3 text-base font-bold text-stone-900">Últimos 7 días</h2>
          <div className="grid h-40 grid-cols-7 items-end gap-2 sm:gap-4">
            {semana.data.map((b) => (
              <button key={b.fecha} type="button" onClick={() => setDia(b.fecha)} title={`Ganancia ${cop(b.ganancia)}`} className="group flex h-full cursor-pointer flex-col items-center justify-end gap-1.5">
                <span className={`max-w-full truncate text-[11px] font-bold tabular-nums ${b.fecha === dia ? "text-zinc-900" : "text-stone-500"}`}>{b.vendido ? cop(b.vendido).replace("$ ", "$") : "—"}</span>
                <div className="flex min-h-0 w-full flex-1 items-end justify-center">
                  <div className={`w-full max-w-[3.25rem] rounded-t-xl ${b.fecha === dia ? "bg-zinc-900" : "bg-stone-200 group-hover:bg-stone-400"}`} style={{ height: `${b.vendido ? Math.max(8, Math.round((b.vendido / max) * 100)) : 3}%` }} />
                </div>
                <span className={`text-[11px] font-semibold ${b.fecha === dia ? "text-zinc-900 underline" : "text-stone-500"}`}>{b.fecha === hoy() ? "Hoy" : diaCorto(b.fecha)}</span>
              </button>
            ))}
          </div>
        </div>
      )}

      <div className="grid grid-cols-1 items-start gap-4 lg:grid-cols-12">
        <div className="space-y-3 lg:col-span-8">
          <div className="flex flex-col justify-between gap-2 sm:flex-row sm:items-center">
            <h2 className="text-lg font-bold text-stone-900">{diaHumano(dia)} ({lista.length})</h2>
            <input type="search" aria-label="Filtrar ventas" className="campo py-2 text-sm sm:w-64" placeholder="Filtrar: #, producto, pago…" value={filtro} onChange={(e) => setFiltro(e.target.value)} />
          </div>
          {ventas.isLoading ? <Cargando /> : lista.length === 0 ? <Vacio titulo={`No hay ventas ${t ? "con ese filtro" : "este día"}`} /> : lista.map((v) => <TarjetaVenta key={v.id} v={v} />)}
        </div>
        <div className="tarjeta space-y-2 p-5 lg:col-span-4">
          <h3 className="text-base font-bold text-stone-900">Por medio de pago</h3>
          <div className="divide-y divide-stone-100 text-sm">
            {(Object.keys(MEDIO) as Medio[]).map((m) => <div key={m} className="flex justify-between py-2"><span className="text-stone-600">{MEDIO[m]}</span><span className={`font-semibold tabular-nums ${m === "FIADO" ? "text-amber-800" : ""}`}>{cop(sumaMedio(todas, m))}</span></div>)}
            <div className="flex justify-between pt-2.5 text-base font-bold"><span>Total vendido</span><span className="tabular-nums">{cop(vendido)}</span></div>
          </div>
        </div>
      </div>
    </div>
  );
}

function TarjetaVenta({ v }: { v: Venta }) {
  const dueno = useEsDueno();
  const { mapa } = useCatalogo();
  const sesion = useSesion((s) => s.sesion);
  const usuarios = useUsuarios().data;
  const [abierta, setAbierta] = useState(false);
  const anulada = v.estado === "ANULADA";
  const quien = v.usuarioId === sesion?.usuarioId ? sesion.nombre : usuarios?.find((u) => u.id === v.usuarioId)?.nombre;
  const nombres = v.detalles.map((d) => `${d.modalidad === "EMPAQUE" ? cantidadLinea(d, mapa.get(d.productoId)) : `${cantidad(d.cantidad)}×`} ${d.descripcion || mapa.get(d.productoId)?.nombre || "Producto"}`);
  return (
    <div className={`space-y-3 rounded-2xl border border-stone-200 p-4 ${anulada ? "bg-stone-50 opacity-80" : "bg-white"}`}>
      <div className="flex flex-col justify-between gap-2 sm:flex-row sm:items-center">
        <div className="min-w-0 space-y-1">
          <div className="flex flex-wrap items-center gap-2">
            <span className={`rounded-lg px-2.5 py-0.5 text-xs font-bold text-white tabular-nums ${anulada ? "bg-stone-400" : "bg-zinc-900"}`}>#{idCorto(v.id)}</span>
            <span className="text-xs font-semibold text-stone-500 tabular-nums">{hora(v.fecha)}{quien ? ` · ${quien}` : ""}</span>
            {anulada ? <span className="chip bg-red-100 text-red-700">ANULADA</span> : v.pagos.map((p) => (
              <span key={p.medio} className={`chip ${p.medio === "FIADO" ? "bg-amber-100 text-amber-900" : p.medio === "EFECTIVO" ? "bg-stone-100 text-stone-700" : "border border-emerald-200 bg-emerald-50 text-emerald-800"}`}>{MEDIO[p.medio]}</span>
            ))}
          </div>
          <p className="truncate text-xs text-stone-600">{nombres.slice(0, 3).join(", ")}{nombres.length > 3 ? ` (+${nombres.length - 3})` : ""}</p>
          {anulada && <p className="text-xs text-red-700">Anulada{v.anuladaEn ? ` a las ${hora(v.anuladaEn)}` : ""} · «{v.motivoAnulacion}»</p>}
        </div>
        <div className="flex shrink-0 items-center justify-between gap-2 border-t border-stone-100 pt-2 sm:justify-end sm:border-t-0 sm:pt-0">
          <span className={`text-lg font-bold tabular-nums ${anulada ? "text-stone-400 line-through" : "text-stone-900"}`}>{cop(v.total)}</span>
          <button type="button" onClick={() => setAbierta(!abierta)} className="min-h-9 cursor-pointer rounded-xl border border-stone-200 bg-stone-50 px-2.5 text-xs font-semibold text-stone-700 hover:bg-stone-100">{abierta ? "Ocultar" : "Detalle"}</button>
          <button type="button" title="Reimprimir tirilla" aria-label={`Imprimir recibo #${idCorto(v.id)}`} onClick={() => abrirRecibo(v, true)} className="inline-flex min-h-9 cursor-pointer items-center rounded-xl border border-stone-200 bg-white px-2.5 text-stone-700 hover:bg-stone-100"><Icono nombre="imprimir" className="size-4" /></button>
          <button type="button" onClick={() => abrirRecibo(v)} className="min-h-9 cursor-pointer rounded-xl bg-emerald-600 px-3 text-xs font-semibold text-white hover:bg-emerald-700">Recibo</button>
          {dueno && !anulada && <button type="button" onClick={() => abrirModal({ titulo: "Anular venta", subtitulo: `#${idCorto(v.id)} · ${cop(v.total)}`, ancho: "max-w-md", contenido: <Anular v={v} /> })} className="min-h-9 cursor-pointer rounded-xl border border-red-200 px-2.5 text-xs font-semibold text-red-700 hover:bg-red-50">Anular</button>}
        </div>
      </div>
      {abierta && (
        <div className="space-y-1 rounded-xl border border-stone-200 bg-stone-50 p-3 text-xs">
          {v.detalles.map((d, i) => {
            const p = mapa.get(d.productoId);
            return <div key={i} className="flex justify-between py-0.5"><span className="text-stone-800">{d.descripcion || p?.nombre || "Producto"} <span className="text-stone-500">({p?.precioLibre ? "precio libre" : detalleLinea(d, p)})</span></span><span className="font-bold tabular-nums">{cop(d.subtotal)}</span></div>;
          })}
          {v.redondeo !== 0 && <div className="flex justify-between border-t border-stone-200 pt-1 text-stone-500"><span>{v.redondeo > 0 ? "Mínimo a cobrar" : "Redondeo"}</span><span className="tabular-nums">{cop(v.redondeo)}</span></div>}
          {v.cambio > 0 && <div className="flex justify-between text-stone-500"><span>Devuelta</span><span className="tabular-nums">{cop(v.cambio)}</span></div>}
        </div>
      )}
    </div>
  );
}

function Anular({ v }: { v: Venta }) {
  const [motivo, setMotivo] = useState("");
  const anular = useAccion((m: string) => api.anular(v.id, m), { ok: () => { cerrarModal(); avisar(`Venta #${idCorto(v.id)} anulada`); } });
  const fiado = v.pagos.some((p) => p.medio === "FIADO");
  return (
    <form onSubmit={(e) => { e.preventDefault(); anular.mutate(motivo.trim()); }} className="space-y-4">
      <div className="space-y-1 rounded-2xl bg-stone-100 p-3 text-sm text-stone-700">
        <p>La venta <strong>no se borra</strong>: queda anulada y deja de sumar.</p>
        <p>• Los productos vuelven al inventario.</p>
        {fiado && <p>• Se le descuenta al vecino lo fiado. Si ya había abonado parte, eso se le devuelve aparte.</p>}
        {v.pagos.some((p) => p.medio === "EFECTIVO") && <p>• Si devuelve el efectivo, regístrelo como salida de caja.</p>}
      </div>
      <div><label className="etiqueta" htmlFor="motivo">Motivo *</label>
        <input id="motivo" required maxLength={200} autoFocus className="campo" placeholder="Ej: se cobró dos veces, el cliente devolvió…" value={motivo} onChange={(e) => setMotivo(e.target.value)} /></div>
      <div className="flex gap-3">
        <button type="button" onClick={cerrarModal} className="boton-secundario flex-1">Cancelar</button>
        <button type="submit" disabled={anular.isPending || !motivo.trim()} className="boton-peligro flex-1">Anular venta</button>
      </div>
    </form>
  );
}
