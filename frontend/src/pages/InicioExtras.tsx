import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { api } from "../api/api";
import type { ReporteProducto } from "../api/types";
import { cop, hoy, sumarDias } from "../lib/format";
import { useCaja, useCatalogo, useUsuarios } from "../lib/queries";
import { useUi } from "../store/ui";
import { abrirImportar } from "./Importar";

const DIAS = ["dom", "lun", "mar", "mié", "jue", "vie", "sáb"];
const diaCorto = (f: string) => { const [y, m, d] = f.split("-").map(Number); return DIAS[new Date(y, m - 1, d, 12).getDay()]; };

/** Barras de lo vendido en los últimos 7 días, con la ganancia de cada día debajo. */
export function SemanaVentas() {
  const hasta = hoy(), desde = sumarDias(hasta, -6);
  const dias = useQuery({ queryKey: ["reporte", desde, hasta], queryFn: () => api.reporteDiario(desde, hasta) }).data;
  if (!dias) return <div className="tarjeta h-64 animate-pulse p-5" />;
  const max = Math.max(1, ...dias.map((d) => d.vendido));
  const total = dias.reduce((s, d) => s + d.vendido, 0);
  const ganancia = dias.reduce((s, d) => s + d.ganancia, 0);
  return (
    <div className="tarjeta space-y-4 p-5">
      <div className="flex flex-wrap items-baseline justify-between gap-2">
        <h2 className="text-lg font-bold text-stone-900">Últimos 7 días</h2>
        <p className="text-sm text-stone-500">Vendido <strong className="text-stone-900 tabular-nums">{cop(total)}</strong> · ganancia <strong className="text-stone-900 tabular-nums">{cop(ganancia)}</strong></p>
      </div>
      <div className="grid h-44 grid-cols-7 items-end gap-2" role="img" aria-label={`Ventas por día: ${dias.map((d) => `${diaCorto(d.fecha)} ${cop(d.vendido)}`).join(", ")}`}>
        {dias.map((d) => (
          <div key={d.fecha} className="flex h-full flex-col justify-end gap-1" title={`${d.fecha}: ${d.ventas} venta(s), vendido ${cop(d.vendido)}, ganancia ${cop(d.ganancia)}`}>
            <span className="text-center text-[10px] font-semibold text-stone-500 tabular-nums">{d.vendido ? `${Math.round(d.vendido / 1000)}k` : ""}</span>
            <div className={`w-full rounded-t-lg ${d.fecha === hasta ? "bg-zinc-900" : "bg-stone-300"}`} style={{ height: `${Math.max(2, (d.vendido / max) * 100)}%` }} />
          </div>
        ))}
      </div>
      <div className="grid grid-cols-7 gap-2 border-t border-stone-200 pt-2 text-center">
        {dias.map((d) => (
          <div key={d.fecha}>
            <p className={`text-xs font-semibold ${d.fecha === hasta ? "text-stone-900" : "text-stone-500"}`}>{d.fecha === hasta ? "hoy" : diaCorto(d.fecha)}</p>
            <p className={`text-[10px] tabular-nums ${d.ganancia < 0 ? "text-red-600" : "text-emerald-700"}`}>{d.ganancia ? `+${Math.round(d.ganancia / 1000)}k` : "—"}</p>
          </div>
        ))}
      </div>
    </div>
  );
}

/** Lo que más se vende y lo que más deja en los últimos 30 días. */
export function ProductosTop() {
  const [ver, setVer] = useState<"vendido" | "ganancia">("vendido");
  const hasta = hoy(), desde = sumarDias(hasta, -29);
  const r = useQuery({ queryKey: ["reporteProductos", desde, hasta], queryFn: () => api.reporteProductos(desde, hasta, 50) });
  const lista: ReporteProducto[] = [...(r.data ?? [])].sort((a, b) => b[ver] - a[ver]).slice(0, 8);
  const max = Math.max(1, ...lista.map((x) => x[ver]));
  return (
    <div className="tarjeta space-y-3 p-5">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div><h2 className="text-lg font-bold text-stone-900">Lo que más se mueve</h2><p className="text-xs text-stone-500">Últimos 30 días</p></div>
        <div className="flex rounded-xl bg-stone-200 p-1 text-xs font-semibold">
          {(["vendido", "ganancia"] as const).map((v) => (
            <button key={v} type="button" onClick={() => setVer(v)} className={`cursor-pointer rounded-lg px-3 py-1.5 ${ver === v ? "bg-white text-stone-900 shadow" : "text-stone-600"}`}>{v === "vendido" ? "Más vendidos" : "Más ganancia"}</button>
          ))}
        </div>
      </div>
      {r.isLoading ? <div className="h-40 animate-pulse rounded-xl bg-stone-100" /> : lista.length === 0 ? (
        <p className="py-6 text-center text-sm text-stone-500">Todavía no hay ventas en estos días.</p>
      ) : (
        <ol className="space-y-2">
          {lista.map((x, i) => (
            <li key={x.productoId} className="space-y-1">
              <div className="flex items-baseline justify-between gap-3 text-sm">
                <span className="min-w-0 truncate"><span className="mr-1.5 text-xs font-bold text-stone-400 tabular-nums">{i + 1}</span><span className="font-semibold text-stone-900">{x.nombre}</span></span>
                <span className="shrink-0 font-bold text-stone-900 tabular-nums">{cop(x[ver])}</span>
              </div>
              <div className="h-1.5 overflow-hidden rounded-full bg-stone-100"><div className={`h-full rounded-full ${ver === "vendido" ? "bg-zinc-900" : "bg-emerald-600"}`} style={{ width: `${(x[ver] / max) * 100}%` }} /></div>
              <p className="text-[11px] text-stone-500">en {x.ventas} venta(s){ver === "vendido" ? ` · dejó ${cop(x.ganancia)}` : ` · vendido ${cop(x.vendido)}`}</p>
            </li>
          ))}
        </ol>
      )}
    </div>
  );
}

const CLAVE_OCULTO = "pos-primeros-pasos-ocultos";

/**
 * Lista de primeros pasos para una tienda recién instalada. Se marca sola con los datos reales
 * y desaparece cuando todo está hecho (o si el dueño la oculta).
 */
export function PrimerosPasos({ ventasHoy, respaldos }: { ventasHoy: number; respaldos: number }) {
  const ir = useUi((s) => s.ir);
  const { productos } = useCatalogo();
  const usuarios = useUsuarios().data ?? [];
  const caja = useCaja().data;
  const [oculto, setOculto] = useState(() => { try { return localStorage.getItem(CLAVE_OCULTO) === "1"; } catch { return false; } });
  const pasos = [
    { hecho: productos.filter((p) => !p.precioLibre).length >= 5, texto: "Cargar los productos", detalle: "Importe el Excel del inventario o créelos uno a uno", accion: () => abrirImportar(), boton: "Importar Excel" },
    { hecho: usuarios.some((u) => u.rol === "CAJERO"), texto: "Crear el usuario del cajero", detalle: "Así cada quien entra con lo suyo y el cajero no ve ganancias", accion: () => document.getElementById("equipo")?.scrollIntoView({ behavior: "smooth" }), boton: "Ir a Equipo" },
    { hecho: !!caja || ventasHoy > 0, texto: "Abrir la caja", detalle: "Con el efectivo con el que arranca el día", accion: () => ir("turno"), boton: "Abrir caja" },
    { hecho: ventasHoy > 0, texto: "Hacer la primera venta e imprimir la tirilla", detalle: "Pruebe la pistola lectora y la impresora", accion: () => ir("caja"), boton: "Ir a la caja" },
    { hecho: respaldos > 0, texto: "Hacer el primer respaldo", detalle: "Después se hace solo cada noche", accion: () => document.getElementById("respaldos")?.scrollIntoView({ behavior: "smooth" }), boton: "Ver respaldos" }
  ];
  const hechos = pasos.filter((p) => p.hecho).length;
  if (oculto || hechos === pasos.length) return null;
  return (
    <div className="tarjeta space-y-3 border-sky-100 p-5">
      <div className="flex items-start justify-between gap-3">
        <div><h2 className="text-lg font-bold text-stone-900">Primeros pasos</h2><p className="text-sm text-stone-500">{hechos} de {pasos.length} listos para dejar la tienda andando</p></div>
        <button type="button" onClick={() => { try { localStorage.setItem(CLAVE_OCULTO, "1"); } catch { /* */ } setOculto(true); }} className="cursor-pointer text-xs font-semibold text-stone-500 underline">Ocultar</button>
      </div>
      <div className="h-2 overflow-hidden rounded-full bg-stone-100"><div className="h-full rounded-full bg-emerald-600 transition-all" style={{ width: `${(hechos / pasos.length) * 100}%` }} /></div>
      <ol className="divide-y divide-stone-100">
        {pasos.map((p, i) => (
          <li key={p.texto} className="flex items-center gap-3 py-2.5">
            <span className={`flex size-7 shrink-0 items-center justify-center rounded-full text-xs font-bold ${p.hecho ? "bg-emerald-600 text-white" : "border border-stone-300 text-stone-500"}`}>{p.hecho ? "✓" : i + 1}</span>
            <div className="min-w-0 flex-1"><p className={`text-sm font-semibold ${p.hecho ? "text-stone-400 line-through" : "text-stone-900"}`}>{p.texto}</p>{!p.hecho && <p className="text-xs text-stone-500">{p.detalle}</p>}</div>
            {!p.hecho && <button type="button" onClick={p.accion} className="boton-secundario min-h-9 shrink-0 px-3 text-xs">{p.boton}</button>}
          </li>
        ))}
      </ol>
    </div>
  );
}
