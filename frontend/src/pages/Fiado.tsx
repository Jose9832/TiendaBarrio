import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { api } from "../api/api";
import type { Cliente, Medio } from "../api/types";
import { cop, DIGITALES, fechaHora, idCorto, MEDIO, uuid } from "../lib/format";
import { useAccion, useCaja } from "../lib/queries";
import { useEsDueno } from "../store/sesion";
import { abrirModal, avisar, cerrarModal } from "../store/ui";
import { BotonesRapidos, Cargando, Segmentos, Vacio } from "../ui/Comunes";
import { abrirRecibo } from "./Recibo";

const DIAS_MORA = 30; // pos.fiado.dias-mora
type Filtro = "deben" | "atrasados";

export default function Fiado() {
  const dueno = useEsDueno();
  const [texto, setTexto] = useState("");
  const [filtro, setFiltro] = useState<Filtro>("deben");
  // Sin texto el backend devuelve solo los que deben; con texto busca entre todos los vecinos.
  const lista = useQuery({ queryKey: ["clientes", texto.trim()], queryFn: () => api.clientes(texto) });
  const deben = useQuery({ queryKey: ["clientes", ""], queryFn: () => api.clientes() }).data ?? [];
  const atrasados = deben.filter((c) => c.atrasado);
  const cartera = deben.reduce((s, c) => s + c.saldo, 0);
  const vecinos = (lista.data ?? []).filter((c) => texto.trim() || filtro === "deben" || c.atrasado)
    .sort((a, b) => Number(b.atrasado) - Number(a.atrasado) || b.saldo - a.saldo);

  return (
    <div className="space-y-4">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold text-stone-900">Fiado</h1>
          <p className="text-sm text-stone-500">{deben.length} vecino(s) deben · En la calle: <strong className="text-stone-900 tabular-nums">{cop(cartera)}</strong></p>
        </div>
        {dueno && <button type="button" onClick={() => abrirVecino(null)} className="boton-primario">Nuevo vecino</button>}
      </div>
      {atrasados.length > 0 && (
        <button type="button" onClick={() => { setTexto(""); setFiltro("atrasados"); }} className="w-full cursor-pointer rounded-2xl border border-red-200 bg-red-50 p-4 text-left text-sm text-red-800">
          <strong>{atrasados.length} vecino(s) llevan más de {DIAS_MORA} días sin abonar.</strong> Para fiarles de nuevo hace falta autorización del dueño.
        </button>
      )}
      <div className="flex flex-col gap-3 md:flex-row md:items-center">
        <input type="search" aria-label="Buscar vecino" className="campo h-12 flex-1 rounded-2xl text-base" placeholder="Buscar a cualquier vecino por nombre, apodo o celular…" value={texto} onChange={(e) => setTexto(e.target.value)} />
        {!texto.trim() && <Segmentos opciones={[["deben", `Deben (${deben.length})`], ["atrasados", `Atrasados (${atrasados.length})`]]} valor={filtro} cambiar={setFiltro} />}
      </div>
      {lista.isLoading ? <Cargando /> : vecinos.length === 0 ? (
        <Vacio titulo={texto.trim() ? "No se encontró ese vecino" : "Nadie debe por ahora"}>{dueno && texto.trim() ? "Puede registrarlo con «Nuevo vecino»." : null}</Vacio>
      ) : (
        <div className="grid grid-cols-1 gap-3 md:grid-cols-2">{vecinos.map((c) => <TarjetaVecino key={c.id} c={c} />)}</div>
      )}
    </div>
  );
}

function TarjetaVecino({ c }: { c: Cliente }) {
  const dueno = useEsDueno();
  const pct = c.limiteFiado > 0 ? Math.min(100, Math.round((c.saldo / c.limiteFiado) * 100)) : c.saldo > 0 ? 100 : 0;
  return (
    <div className={`flex flex-col justify-between gap-4 rounded-3xl border bg-white p-5 ${c.bloqueado ? "border-red-200" : "border-stone-200"}`}>
      <div className="space-y-3">
        <div className="flex items-start justify-between gap-3">
          <div className="min-w-0"><p className="text-base font-bold text-stone-900">{c.nombre}</p><p className="truncate text-sm text-stone-500">{c.apodo || "Vecino"} · {c.telefono || "Sin celular"}</p></div>
          <span className={`shrink-0 rounded-full px-3 py-1 text-sm font-bold tabular-nums ${c.saldo > 0 ? "bg-amber-100 text-amber-900" : "bg-stone-100 text-stone-600"}`}>{c.saldo > 0 ? `Debe ${cop(c.saldo)}` : "Al día"}</span>
        </div>
        <div className="flex flex-wrap gap-1.5">
          {c.bloqueado && <span className="chip bg-red-100 font-bold text-red-700">Fiado bloqueado</span>}
          {c.atrasado ? <span className="chip bg-red-100 font-bold text-red-700">{c.diasSinAbonar} días sin abonar</span> : c.saldo > 0 && <span className="chip bg-stone-100 text-stone-600">{c.diasSinAbonar} día(s) sin abonar</span>}
          {c.saldo > c.limiteFiado && <span className="chip bg-amber-100 font-bold text-amber-800">Pasó el límite</span>}
        </div>
        <div>
          <div className="mb-1 flex justify-between text-xs text-stone-500 tabular-nums"><span>Límite {cop(c.limiteFiado)}</span><span>Le quedan {cop(c.disponible)}</span></div>
          <div className="h-2 w-full overflow-hidden rounded-full bg-stone-200"><div className={`h-full ${pct >= 100 ? "bg-red-500" : pct > 75 ? "bg-amber-500" : "bg-zinc-800"}`} style={{ width: `${pct}%` }} /></div>
        </div>
      </div>
      <div className="flex gap-2 border-t border-stone-100 pt-3">
        <button type="button" onClick={() => abrirModal({ titulo: "Historial de fiado", subtitulo: `${c.nombre} · Debe ${cop(c.saldo)}`, contenido: <Historial c={c} /> })} className="boton-secundario flex-1 text-sm">Historial</button>
        {dueno && <button type="button" onClick={() => abrirVecino(c)} className="boton-secundario text-sm">Editar</button>}
        <button type="button" disabled={c.saldo <= 0} onClick={() => abrirModal({ titulo: "Registrar abono", subtitulo: `${c.nombre} · Debe ${cop(c.saldo)}`, ancho: "max-w-md", contenido: <Abono c={c} /> })} className="boton-primario flex-1 text-sm">Abonar</button>
      </div>
    </div>
  );
}

export function abrirVecino(c: Cliente | null, limiteInicial = 80000, titulo = "vecino") {
  abrirModal({ titulo: c ? `Editar ${titulo}` : `Nuevo ${titulo}`, subtitulo: "Con límite $0, todo fiado necesita autorización del dueño", ancho: "max-w-md", contenido: <FormVecino c={c} limiteInicial={limiteInicial} /> });
}
function FormVecino({ c, limiteInicial }: { c: Cliente | null; limiteInicial: number }) {
  const [f, setF] = useState({ nombre: c?.nombre ?? "", apodo: c?.apodo ?? "", telefono: c?.telefono ?? "", limite: String(c?.limiteFiado ?? limiteInicial), bloqueado: c?.bloqueado ?? false });
  const guardar = useAccion(() => {
    const req = { id: c?.id ?? uuid(), nombre: f.nombre.trim(), apodo: f.apodo.trim() || null, telefono: f.telefono.trim() || null, limiteFiado: Math.round(Number(f.limite) || 0), bloqueado: f.bloqueado };
    return c ? api.editarCliente(req) : api.crearCliente(req);
  }, { ok: (r) => { cerrarModal(); avisar(`${r.nombre} guardado`); } });
  return (
    <form onSubmit={(e) => { e.preventDefault(); guardar.mutate(undefined); }} className="space-y-4">
      <div><label className="etiqueta" htmlFor="v-n">Nombre *</label><input id="v-n" required maxLength={120} className="campo" placeholder="Ej: Don Pedro Gómez" value={f.nombre} onChange={(e) => setF({ ...f, nombre: e.target.value })} /></div>
      <div className="grid grid-cols-2 gap-3">
        <div><label className="etiqueta" htmlFor="v-a">Apodo</label><input id="v-a" maxLength={120} className="campo" placeholder="El del taller" value={f.apodo} onChange={(e) => setF({ ...f, apodo: e.target.value })} /></div>
        <div><label className="etiqueta" htmlFor="v-t">Celular</label><input id="v-t" type="tel" maxLength={30} className="campo tabular-nums" placeholder="310…" value={f.telefono} onChange={(e) => setF({ ...f, telefono: e.target.value })} /></div>
      </div>
      <div><label className="etiqueta" htmlFor="v-l">Límite de fiado ($)</label><input id="v-l" type="number" min={0} step={1} className="campo text-lg font-bold tabular-nums" value={f.limite} onChange={(e) => setF({ ...f, limite: e.target.value })} /></div>
      <label className="flex min-h-11 cursor-pointer items-center gap-2.5 rounded-xl border border-stone-200 p-3"><input type="checkbox" className="size-5 accent-red-700" checked={f.bloqueado} onChange={(e) => setF({ ...f, bloqueado: e.target.checked })} /><span className="text-sm font-medium">Bloquear el fiado: no se le fía más</span></label>
      <div className="flex gap-3 pt-2"><button type="button" onClick={cerrarModal} className="boton-secundario flex-1">Cancelar</button><button type="submit" disabled={guardar.isPending} className="boton-primario flex-1">Guardar</button></div>
    </form>
  );
}

function Abono({ c }: { c: Cliente }) {
  const cajaAbierta = !!useCaja().data;
  const [id] = useState(uuid); // un reintento no duplica el abono
  const [monto, setMonto] = useState(String(Math.min(c.saldo, 20000)));
  const [medio, setMedio] = useState<Medio>(cajaAbierta ? "EFECTIVO" : "NEQUI");
  const [nota, setNota] = useState("");
  const abonar = useAccion(() => api.abonar(c.id, { id, monto: Math.round(Number(monto) || 0), medio, nota: nota.trim() || null }), {
    ok: (m) => { cerrarModal(); avisar(`Abono de ${cop(m.monto)} registrado · ahora debe ${cop(c.saldo - m.monto)}`); }
  });
  return (
    <form onSubmit={(e) => { e.preventDefault(); abonar.mutate(undefined); }} className="space-y-4">
      <div>
        <label className="etiqueta" htmlFor="ab-m">¿Cuánto abona? *</label>
        <input id="ab-m" type="number" min={1} max={c.saldo} step={1} required inputMode="numeric" autoFocus className="campo text-2xl font-bold tabular-nums" value={monto} onChange={(e) => setMonto(e.target.value)} />
        <div className="mt-2"><BotonesRapidos valores={[...[5000, 10000, 20000].filter((v) => v < c.saldo), c.saldo]} elegir={(v) => setMonto(String(v))} formato={(v) => (v === c.saldo ? "Todo" : cop(v))} /></div>
      </div>
      <div>
        <span className="etiqueta">Medio</span>
        <div className="grid grid-cols-4 gap-2">
          {(["EFECTIVO", ...DIGITALES] as Medio[]).map((m) => (
            <button key={m} type="button" onClick={() => setMedio(m)} className={`min-h-11 cursor-pointer rounded-xl border text-xs font-bold ${medio === m ? "border-zinc-900 bg-zinc-900 text-white" : "border-stone-300"}`}>{MEDIO[m]}</button>
          ))}
        </div>
        <p className={`mt-2 text-xs ${cajaAbierta ? "text-stone-500" : "text-amber-800"}`}>{cajaAbierta ? "El efectivo entra al cajón y suma en el cierre." : "Para recibir un abono en efectivo hay que abrir la caja."}</p>
      </div>
      <div><label className="etiqueta" htmlFor="ab-n">Nota (opcional)</label><input id="ab-n" maxLength={200} className="campo" value={nota} onChange={(e) => setNota(e.target.value)} /></div>
      <div className="flex gap-3 pt-2"><button type="button" onClick={cerrarModal} className="boton-secundario flex-1">Cancelar</button><button type="submit" disabled={abonar.isPending} className="boton-primario flex-1">Guardar abono</button></div>
    </form>
  );
}

function Historial({ c }: { c: Cliente }) {
  const movs = useQuery({ queryKey: ["movFiado", c.id], queryFn: () => api.movimientosFiado(c.id) });
  if (movs.isLoading) return <Cargando />;
  if (!movs.data?.length) return <p className="py-8 text-center text-stone-500">Sin movimientos.</p>;
  let corrido = c.saldo;
  return (
    <ul className="divide-y divide-stone-200">
      {movs.data.map((m) => {
        const cargo = m.tipo === "CARGO";
        const etiqueta = cargo ? "Fiado" : m.medio ? "Abono" : "Anulación";
        const titulo = cargo ? (m.ventaId ? `Compra fiada · venta #${idCorto(m.ventaId)}` : m.nota || "Fiado") : m.medio ? `Abono en ${MEDIO[m.medio]}` : m.nota || "Anulación de la venta";
        const quedo = corrido;
        corrido += cargo ? -m.monto : m.monto;
        return (
          <li key={m.id} className="flex items-center justify-between gap-3 py-2.5">
            <div className="min-w-0">
              <span className={`chip ${cargo ? "bg-amber-100 text-amber-800" : m.medio ? "bg-zinc-900 text-white" : "bg-violet-100 text-violet-800"}`}>{etiqueta}</span>
              <p className="mt-1 text-sm text-stone-700">{titulo}{m.medio && m.nota ? ` · ${m.nota}` : ""}</p>
              <p className="text-xs text-stone-400">{fechaHora(m.fecha)}{m.autorizadoPorDueno ? " · autorizado por el dueño" : ""}</p>
            </div>
            <div className="shrink-0 text-right">
              <p className={`font-bold tabular-nums ${cargo ? "text-amber-800" : "text-stone-900"}`}>{cargo ? "+" : "−"}{cop(m.monto)}</p>
              <p className="text-xs text-stone-400 tabular-nums">quedó {cop(quedo)}</p>
              {cargo && m.ventaId && <button type="button" onClick={async () => { try { abrirRecibo(await api.venta(m.ventaId!)); } catch { avisar("No se pudo abrir el recibo", "error"); } }} className="cursor-pointer text-xs font-semibold text-emerald-700 hover:underline">Ver recibo</button>}
            </div>
          </li>
        );
      })}
    </ul>
  );
}
