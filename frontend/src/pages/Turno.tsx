import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { api } from "../api/api";
import { cop, fechaHora, hora, uuid } from "../lib/format";
import { useAccion, useCaja, useUsuarios } from "../lib/queries";
import { useSesion } from "../store/sesion";
import { useTicket } from "../store/ticket";
import { abrirModal, avisar, cerrarModal } from "../store/ui";
import { Cargando, Kpi } from "../ui/Comunes";
import { AbrirCaja } from "./Caja";

const BILLETES = [100000, 50000, 20000, 10000, 5000, 2000, 1000];
const CERO: Record<string, number> = Object.fromEntries([...BILLETES.map((b) => [String(b), 0]), ["monedas", 0]]);

export default function Turno() {
  const caja = useCaja();
  if (caja.isLoading) return <Cargando />;
  if (!caja.data) return <AbrirCaja />;
  return <TurnoAbierto />;
}

function TurnoAbierto() {
  const turno = useCaja().data!;
  const sesion = useSesion((s) => s.sesion);
  const usuarios = useUsuarios().data;
  const salidas = useQuery({ queryKey: ["salidas"], queryFn: api.salidas }).data ?? [];
  const [conteo, setConteo] = useState(CERO);
  const [monto, setMonto] = useState("");
  const [motivo, setMotivo] = useState("");
  const [idSalida, setIdSalida] = useState(() => uuid());
  const salida = useAccion(() => api.salida(idSalida, Math.round(Number(monto) || 0), motivo.trim()), {
    ok: (s) => { avisar(`Salida de ${cop(s.monto)} registrada`); setMonto(""); setMotivo(""); setIdSalida(uuid()); }
  });

  const esperado = turno.efectivoEsperado ?? 0;
  const totalSalidas = salidas.reduce((s, x) => s + x.monto, 0);
  const entradas = esperado - turno.base + totalSalidas; // ventas en efectivo + abonos en efectivo
  const contado = BILLETES.reduce((s, b) => s + (conteo[String(b)] || 0) * b, 0) + (conteo.monedas || 0);
  const diferencia = contado - esperado;
  const nombre = (id: string) => (id === sesion?.usuarioId ? sesion.nombre : usuarios?.find((u) => u.id === id)?.nombre ?? "—");

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-2xl font-bold text-stone-900">Turno de caja</h1>
        <p className="text-sm text-stone-500">Abierta por {nombre(turno.usuarioId)} · {fechaHora(turno.abiertoEn)}</p>
      </div>
      <div className="grid grid-cols-2 gap-3 md:grid-cols-4">
        <Kpi titulo="Base" valor={cop(turno.base)} />
        <Kpi titulo="Entró en efectivo" valor={cop(entradas)} detalle="Ventas y abonos en efectivo" />
        <Kpi titulo="Salidas" valor={cop(-totalSalidas)} color={totalSalidas ? "text-red-600" : undefined} />
        <Kpi oscuro titulo="Debe haber en el cajón" valor={cop(esperado)} />
      </div>

      <div className="grid grid-cols-1 items-start gap-4 lg:grid-cols-12">
        <div className="tarjeta space-y-4 p-5 lg:col-span-7">
          <div className="flex items-center justify-between">
            <div><h2 className="text-lg font-bold text-stone-900">Cierre: conteo del cajón</h2><p className="text-xs text-stone-500">¿Cuántos billetes hay de cada uno?</p></div>
            <button type="button" onClick={() => setConteo(CERO)} className="cursor-pointer text-xs font-semibold text-stone-500 hover:text-stone-900">Limpiar</button>
          </div>
          <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
            {BILLETES.map((b) => (
              <label key={b} className="rounded-xl border border-stone-200 bg-stone-50 p-2.5">
                <span className="mb-1 block text-xs font-bold text-stone-700 tabular-nums">{cop(b)}</span>
                <input type="number" min={0} inputMode="numeric" className="campo py-1.5 text-center font-bold tabular-nums" value={conteo[String(b)] || ""} placeholder="0"
                  onChange={(e) => setConteo({ ...conteo, [String(b)]: Math.max(0, Math.floor(Number(e.target.value) || 0)) })} />
              </label>
            ))}
            <label className="rounded-xl border border-stone-200 bg-stone-50 p-2.5">
              <span className="mb-1 block text-xs font-bold text-stone-700">Monedas ($)</span>
              <input type="number" min={0} step={1} inputMode="numeric" className="campo py-1.5 text-center font-bold tabular-nums" value={conteo.monedas || ""} placeholder="0"
                onChange={(e) => setConteo({ ...conteo, monedas: Math.max(0, Math.round(Number(e.target.value) || 0)) })} />
            </label>
          </div>
          <div className={`flex flex-col gap-2 rounded-2xl border p-4 sm:flex-row sm:items-center sm:justify-between ${diferencia === 0 ? "border-stone-300 bg-stone-100" : diferencia > 0 ? "border-amber-200 bg-amber-50 text-amber-900" : "border-red-200 bg-red-50 text-red-700"}`}>
            <div><p className="text-xs font-semibold uppercase">Contado: <strong className="tabular-nums">{cop(contado)}</strong></p>
              <p className="mt-0.5 text-sm font-bold">{diferencia === 0 ? "La caja cuadra" : diferencia > 0 ? `Sobran ${cop(diferencia)}` : `Faltan ${cop(-diferencia)}`}</p></div>
            <span className="text-2xl font-bold tabular-nums">{diferencia > 0 ? "+" : ""}{cop(diferencia)}</span>
          </div>
          <button type="button" onClick={() => abrirModal({ titulo: "Cerrar caja", subtitulo: "Después de cerrar no se puede vender hasta abrir otra", ancho: "max-w-md", contenido: <Cerrar contado={contado} esperado={esperado} limpiar={() => setConteo(CERO)} /> })} className="boton-primario w-full">Cerrar caja</button>
        </div>

        <div className="tarjeta space-y-3 p-5 lg:col-span-5">
          <h2 className="text-lg font-bold text-stone-900">Salidas de dinero</h2>
          <form onSubmit={(e) => { e.preventDefault(); salida.mutate(undefined); }} className="grid grid-cols-12 gap-2">
            <input aria-label="Monto" type="number" min={1} step={1} inputMode="numeric" required placeholder="$" className="campo col-span-4 py-2 tabular-nums" value={monto} onChange={(e) => setMonto(e.target.value)} />
            <input aria-label="Motivo" required maxLength={200} placeholder="Motivo (ej: pago al proveedor)" className="campo col-span-8 py-2" value={motivo} onChange={(e) => setMotivo(e.target.value)} />
            <button type="submit" disabled={salida.isPending} className="boton-secundario col-span-12 min-h-10 text-sm">Registrar salida</button>
          </form>
          {salidas.length ? (
            <div className="divide-y divide-stone-100 text-sm">
              {salidas.map((s) => (
                <div key={s.id} className="flex justify-between py-2"><span className="min-w-0"><span className="block truncate">{s.motivo}</span><span className="text-xs text-stone-400">{hora(s.fecha)} · {nombre(s.usuarioId)}</span></span><span className="font-semibold text-red-600 tabular-nums">−{cop(s.monto)}</span></div>
              ))}
            </div>
          ) : <p className="text-xs text-stone-400">Sin salidas en este turno.</p>}
        </div>
      </div>
    </div>
  );
}

function Cerrar({ contado, esperado, limpiar }: { contado: number; esperado: number; limpiar: () => void }) {
  const ventaEnCurso = useTicket((s) => s.lineas.length > 0);
  const cerrar = useAccion(() => api.cerrarCaja(contado), {
    ok: (t) => { limpiar(); cerrarModal(); avisar(t.diferencia === 0 ? "Caja cerrada · cuadró exacto" : `Caja cerrada · diferencia ${cop(t.diferencia)}`, (t.diferencia ?? 0) < 0 ? "aviso" : "ok"); }
  });
  const dif = contado - esperado;
  return (
    <div className="space-y-4">
      <div className="space-y-1 rounded-2xl bg-stone-100 p-4 text-sm tabular-nums">
        <div className="flex justify-between"><span>Debe haber</span><strong>{cop(esperado)}</strong></div>
        <div className="flex justify-between"><span>Contado</span><strong>{cop(contado)}</strong></div>
        <div className={`flex justify-between border-t border-stone-300 pt-1 ${dif < 0 ? "text-red-700" : dif > 0 ? "text-amber-800" : ""}`}><span>Diferencia</span><strong>{dif > 0 ? "+" : ""}{cop(dif)}</strong></div>
      </div>
      {contado === 0 && <p className="rounded-xl bg-amber-50 p-3 text-xs text-amber-900">No ha contado billetes. Si cierra así, el faltante será de {cop(esperado)}.</p>}
      {ventaEnCurso && <p className="rounded-xl bg-amber-50 p-3 text-xs text-amber-900">Hay una venta en curso sin cobrar en la Caja.</p>}
      <div className="flex gap-3"><button type="button" onClick={cerrarModal} className="boton-secundario flex-1">Volver</button><button type="button" disabled={cerrar.isPending} onClick={() => cerrar.mutate(undefined)} className="boton-primario flex-1">Cerrar caja</button></div>
    </div>
  );
}
