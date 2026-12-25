import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { api } from "../api/api";
import type { Cliente, Medio, PagoRequest } from "../api/types";
import { cop, DIGITALES, MEDIO } from "../lib/format";
import { TIENDA } from "../lib/tienda";
import { useAccion, useCatalogo } from "../lib/queries";
import { cotizar } from "../lib/venta";
import { useEsDueno } from "../store/sesion";
import { useTicket } from "../store/ticket";
import { abrirModal, avisar, cerrarModal } from "../store/ui";
import { abrirRecibo } from "./Recibo";

type Tab = "efectivo" | "digital" | "mixto" | "fiado";

export function abrirCobro(tab: Tab) {
  abrirModal({ titulo: "Cobrar", ancho: "max-w-lg", contenido: <Cobro inicial={tab} /> });
}

/** Lo que pasa si se le fía este monto (misma regla que FiadoServiceImpl.cargar). */
export function motivoFiado(c: Cliente, monto: number): string | null {
  if (monto > c.disponible) return `El fiado pasa el límite de ${c.nombre} (debe ${cop(c.saldo)}, límite ${cop(c.limiteFiado)})`;
  if (c.atrasado) return `${c.nombre} lleva ${c.diasSinAbonar} días sin abonar`;
  return null;
}

function Cobro({ inicial }: { inicial: Tab }) {
  const { mapa } = useCatalogo();
  const ticket = useTicket();
  const dueno = useEsDueno();
  const cot = cotizar(ticket.lineas, mapa);
  const total = cot.total;

  const [tab, setTab] = useState<Tab>(inicial);
  const [recibido, setRecibido] = useState(String(total));
  const [medioDigital, setMedioDigital] = useState<Medio>("NEQUI");
  const [digitalOk, setDigitalOk] = useState(false);
  const [partes, setPartes] = useState<{ medio: Medio; monto: number }[]>([]);
  const [nuevoMedio, setNuevoMedio] = useState<Medio>("EFECTIVO");
  const [nuevoMonto, setNuevoMonto] = useState("");
  const [cliente, setCliente] = useState<Cliente | null>(null);
  const [auth, setAuth] = useState({ username: "", password: "" });
  const [pedirAuth, setPedirAuth] = useState(false);

  const pagos: PagoRequest[] =
    tab === "efectivo" ? [{ medio: "EFECTIVO", monto: total, recibido: Math.round(Number(recibido) || 0) }]
    : tab === "digital" ? [{ medio: medioDigital, monto: total }]
    : tab === "fiado" ? [{ medio: "FIADO", monto: total }]
    : partes.map((p) => ({ ...p }));
  const fiado = pagos.filter((p) => p.medio === "FIADO").reduce((s, p) => s + p.monto, 0);
  const pagado = partes.reduce((s, p) => s + p.monto, 0);
  const falta = Math.max(0, total - pagado);
  const hayDigital = pagos.some((p) => DIGITALES.includes(p.medio));
  const motivo = fiado > 0 && cliente ? motivoFiado(cliente, fiado) : null;
  const necesitaClave = !dueno && fiado > 0 && (!!motivo || pedirAuth);

  let listo = true;
  if (tab === "efectivo") listo = (Number(recibido) || 0) >= total;
  if (tab === "mixto") listo = pagado === total;
  if (hayDigital && !digitalOk) listo = false;
  if (fiado > 0 && (!cliente || cliente.bloqueado)) listo = false;
  if (necesitaClave && (!auth.username.trim() || !auth.password)) listo = false;

  const vender = useAccion(api.vender, {
    ok: (v) => { useTicket.getState().nueva(); abrirRecibo(v); },
    onError: (e) => {
      if (e.requiereAutorizacion) { setPedirAuth(true); avisar(e.message, "error"); return true; }
      if (e.status === 0) { avisar("Sigue sin conexión. La venta NO se perdió: sigue en pantalla. Cobre otra vez cuando vuelva (no se cobra doble).", "error"); return true; }
    },
    // La venta lleva su propio id: si se reenvía y ya había llegado, el backend devuelve la misma, no la duplica.
    reintentarSinConexion: true
  });

  function confirmar() {
    vender.mutate({
      id: ticket.id,
      lineas: ticket.lineas,
      pagos,
      clienteId: cliente?.id ?? null, // en cualquier venta: queda en el historial del cliente
      autorizacion: necesitaClave ? { username: auth.username.trim(), password: auth.password } : null
    });
  }

  function sumarParte() {
    const m = Math.round(Number(nuevoMonto) || falta);
    if (m <= 0 || m > falta) return avisar("Monto inválido o mayor a lo que falta", "aviso");
    setPartes((ps) => { // un solo pago por medio (y uno solo de fiado, como exige el backend)
      const i = ps.findIndex((p) => p.medio === nuevoMedio);
      if (i === -1) return [...ps, { medio: nuevoMedio, monto: m }];
      return ps.map((p, j) => (j === i ? { ...p, monto: p.monto + m } : p));
    });
    setNuevoMonto("");
  }

  const cambio = (Number(recibido) || 0) - total;

  return (
    <div className="space-y-4">
      <div className="flex items-baseline justify-between rounded-2xl bg-zinc-900 px-4 py-3 text-white">
        <span className="text-sm font-semibold text-zinc-400 uppercase">Total</span>
        <span className="text-3xl font-bold tabular-nums">{cop(total)}</span>
      </div>
      {cot.redondeo !== 0 && <p className="-mt-2 text-xs text-stone-500">Subtotal {cop(cot.subtotal)} · {cot.redondeo > 0 ? "mínimo a cobrar" : "redondeo"} {cop(cot.redondeo)}</p>}

      <div className="grid grid-cols-4 gap-1 rounded-xl bg-stone-200 p-1">
        {([["efectivo", "Efectivo"], ["digital", "Nequi / QR"], ["mixto", "Mixto"], ["fiado", "Fiado"]] as [Tab, string][]).map(([id, t]) => (
          <button key={id} type="button" onClick={() => { setTab(id); setDigitalOk(false); }} className={`min-h-10 cursor-pointer rounded-lg text-xs font-semibold sm:text-sm ${tab === id ? "bg-white text-stone-900 shadow" : "text-stone-600"}`}>{t}</button>
        ))}
      </div>

      {cot.advertencias.length > 0 && (
        <div className="space-y-0.5 rounded-xl border border-amber-200 bg-amber-50 p-3 text-xs text-amber-900">{cot.advertencias.map((a) => <p key={a}>• {a}</p>)}</div>
      )}

      {tab === "efectivo" && (
        <div className="space-y-3">
          <label className="etiqueta" htmlFor="recibido">¿Con cuánto paga?</label>
          <input id="recibido" type="number" min={0} step={1} inputMode="numeric" autoFocus className="campo text-2xl font-bold tabular-nums" value={recibido} onChange={(e) => setRecibido(e.target.value)} />
          <div className="grid grid-cols-4 gap-2">
            <button type="button" onClick={() => setRecibido(String(total))} className="min-h-10 cursor-pointer rounded-lg bg-zinc-900 text-xs font-semibold text-white">Exacto</button>
            {[2000, 5000, 10000, 20000, 50000, 100000].map((b) => (
              <button key={b} type="button" onClick={() => setRecibido(String(b))} className="min-h-10 cursor-pointer rounded-lg border border-stone-200 bg-stone-50 text-xs font-semibold tabular-nums hover:bg-stone-100">{cop(b)}</button>
            ))}
            <button type="button" onClick={() => setRecibido(String((Number(recibido) || 0) + 1000))} className="min-h-10 cursor-pointer rounded-lg border border-stone-200 bg-stone-50 text-xs font-semibold hover:bg-stone-100">+ $1.000</button>
          </div>
          <div className={`flex items-center justify-between rounded-2xl border p-4 ${cambio >= 0 ? "border-stone-200 bg-stone-50 text-stone-900" : "border-red-200 bg-red-50 text-red-700"}`}>
            <span className="font-semibold">{cambio >= 0 ? "Devuelta" : "Falta"}</span>
            <span className="text-3xl font-bold tabular-nums">{cop(Math.abs(cambio))}</span>
          </div>
        </div>
      )}

      {tab === "digital" && (
        <div className="space-y-3">
          <div className="grid grid-cols-3 gap-2">
            {DIGITALES.map((m) => (
              <button key={m} type="button" onClick={() => { setMedioDigital(m); setDigitalOk(false); }} className={`min-h-11 cursor-pointer rounded-xl border text-sm font-bold ${medioDigital === m ? "border-zinc-900 bg-zinc-900 text-white" : "border-stone-300 bg-white text-stone-700"}`}>{MEDIO[m]}</button>
            ))}
          </div>
          <div className="rounded-2xl border border-stone-200 bg-stone-50 p-4 text-sm">
            <p className="font-bold text-stone-900">{MEDIO[medioDigital]} · {TIENDA.nombre}</p>
            <p className="text-lg font-bold text-stone-900 tabular-nums">{TIENDA.nequi}</p>
            <p className="text-stone-600">Valor exacto: <strong className="tabular-nums">{cop(total)}</strong></p>
          </div>
        </div>
      )}

      {tab === "mixto" && (
        <div className="space-y-3">
          <div className="flex items-center justify-between rounded-xl bg-stone-100 px-3.5 py-2.5">
            <span className="text-sm font-medium text-stone-600">Falta por cubrir</span>
            <span className={`text-lg font-bold tabular-nums ${falta === 0 ? "text-stone-900" : "text-amber-700"}`}>{cop(falta)}</span>
          </div>
          {falta > 0 && (
            <div className="grid grid-cols-12 gap-2">
              <select aria-label="Medio" className="campo col-span-5 py-2 text-sm" value={nuevoMedio} onChange={(e) => setNuevoMedio(e.target.value as Medio)}>
                {(Object.keys(MEDIO) as Medio[]).map((m) => <option key={m} value={m}>{MEDIO[m]}</option>)}
              </select>
              <input aria-label="Monto" type="number" min={50} step={1} inputMode="numeric" placeholder={String(falta)} className="campo col-span-4 py-2 text-sm font-bold tabular-nums" value={nuevoMonto} onChange={(e) => setNuevoMonto(e.target.value)} />
              <button type="button" onClick={sumarParte} className="col-span-3 min-h-10 cursor-pointer rounded-xl bg-zinc-900 text-xs font-semibold text-white hover:bg-zinc-800">+ Sumar</button>
            </div>
          )}
          <div className="space-y-1.5">
            {partes.map((p, i) => (
              <div key={p.medio} className="flex items-center justify-between rounded-xl border border-stone-200 px-3 py-2 text-sm">
                <span className="font-semibold">{MEDIO[p.medio]}</span>
                <span className="flex items-center gap-2"><span className="font-bold tabular-nums">{cop(p.monto)}</span>
                  <button type="button" aria-label="Quitar" onClick={() => setPartes(partes.filter((_, j) => j !== i))} className="size-8 cursor-pointer rounded-lg font-bold text-red-600 hover:bg-red-50">✕</button></span>
              </div>
            ))}
          </div>
        </div>
      )}

      {hayDigital && (
        <label className="flex min-h-11 cursor-pointer items-center gap-2.5 rounded-xl border border-stone-200 bg-white p-3">
          <input type="checkbox" className="size-5 accent-zinc-900" checked={digitalOk} onChange={(e) => setDigitalOk(e.target.checked)} />
          <span className="text-sm font-medium text-stone-800">Confirmé en el celular que llegó el dinero</span>
        </label>
      )}

      {fiado > 0 ? <ElegirVecino elegido={cliente} elegir={(c) => { setCliente(c); setPedirAuth(false); }} monto={fiado} />
        : <ClienteOpcional elegido={cliente} elegir={setCliente} />}

      {fiado > 0 && cliente && (
        cliente.bloqueado ? (
          <div className="rounded-2xl border border-red-200 bg-red-50 p-3 text-sm text-red-800"><strong>{cliente.nombre} tiene el fiado bloqueado.</strong> {dueno ? "Puede desbloquearlo en Fiado." : "Solo el dueño puede desbloquearlo."}</div>
        ) : motivo || pedirAuth ? (
          <div className="space-y-2.5 rounded-2xl border border-amber-300 bg-amber-50 p-3.5 text-sm text-amber-900">
            <p className="font-bold">{motivo ?? "Este fiado"}{dueno ? "" : ". Necesita autorización del dueño"}</p>
            {dueno ? <p className="text-xs">Como usted es el dueño, el fiado queda autorizado a su nombre.</p> : (
              <div className="grid grid-cols-2 gap-2">
                <div><label className="mb-1 block text-xs font-semibold" htmlFor="au-u">Usuario del dueño</label>
                  <input id="au-u" autoComplete="off" autoCapitalize="none" className="campo py-2" value={auth.username} onChange={(e) => setAuth({ ...auth, username: e.target.value })} /></div>
                <div><label className="mb-1 block text-xs font-semibold" htmlFor="au-p">Contraseña</label>
                  <input id="au-p" type="password" autoComplete="off" className="campo py-2" value={auth.password} onChange={(e) => setAuth({ ...auth, password: e.target.value })} /></div>
              </div>
            )}
          </div>
        ) : (
          <p className="rounded-xl bg-stone-100 px-3 py-2 text-xs text-stone-600">Después de esta venta, {cliente.nombre} quedará debiendo <strong className="tabular-nums">{cop(cliente.saldo + fiado)}</strong>.</p>
        )
      )}

      {vender.isPending && vender.failureCount > 0 && (
        <p role="status" className="rounded-xl border border-amber-300 bg-amber-50 px-3 py-2 text-sm text-amber-900">
          <strong>Sin conexión con el programa.</strong> La venta no se ha perdido: se guarda sola apenas vuelva (intento {vender.failureCount + 1}). No la cobre dos veces.
        </p>
      )}
      <div className="flex gap-3 border-t border-stone-200 pt-3">
        <button type="button" onClick={cerrarModal} disabled={vender.isPending && vender.failureCount > 0} className="boton-secundario">Cancelar</button>
        <button type="button" disabled={!listo || vender.isPending} onClick={confirmar} className="boton-primario flex-1">{vender.isPending ? (vender.failureCount > 0 ? "Esperando conexión…" : "Guardando…") : "Confirmar venta"}</button>
      </div>
    </div>
  );
}

/** Sin búsqueda muestra a los que deben (GET /clientes); para los demás hay que buscarlos por nombre. */
function ElegirVecino({ elegido, elegir, monto }: { elegido: Cliente | null; elegir: (c: Cliente) => void; monto: number }) {
  const [texto, setTexto] = useState("");
  const { data = [], isFetching } = useQuery({ queryKey: ["clientes", texto.trim()], queryFn: () => api.clientes(texto) });
  return (
    <div className="space-y-2">
      <input type="search" aria-label="Buscar vecino" className="campo py-2 text-sm" placeholder="Buscar vecino por nombre, apodo o celular…" value={texto} onChange={(e) => setTexto(e.target.value)} />
      {!texto && <p className="text-xs text-stone-500">Se muestran los que deben. Busque por nombre para ver a los demás.</p>}
      <div className="max-h-64 space-y-2 overflow-y-auto">
        {data.length === 0 && !isFetching && <p className="py-4 text-center text-sm text-stone-500">No se encontró. El dueño lo registra en Fiado.</p>}
        {data.map((c) => {
          const problema = c.bloqueado ? "Fiado bloqueado" : monto > c.disponible ? "Pasa el límite" : c.atrasado ? `${c.diasSinAbonar} días sin abonar` : null;
          return (
            <button key={c.id} type="button" onClick={() => elegir(c)} className={`w-full cursor-pointer rounded-2xl border p-3 text-left transition ${elegido?.id === c.id ? "border-zinc-900 bg-stone-50 ring-2 ring-zinc-900/10" : "border-stone-200 bg-white hover:border-stone-400"}`}>
              <span className="flex justify-between gap-2">
                <span className="min-w-0"><span className="block truncate text-sm font-bold text-stone-900">{c.nombre}</span>
                  <span className="block truncate text-xs text-stone-500">{c.apodo}{c.telefono ? ` · ${c.telefono}` : ""}</span></span>
                <span className="shrink-0 text-right text-xs tabular-nums"><span className="block text-stone-500">Debe {cop(c.saldo)}</span>
                  <span className={`block font-bold ${c.disponible >= monto ? "text-stone-900" : "text-red-600"}`}>Le quedan {cop(c.disponible)}</span></span>
              </span>
              {problema && <span className={`chip mt-1 ${c.bloqueado ? "bg-red-100 text-red-700" : "bg-amber-100 text-amber-800"}`}>{problema}</span>}
            </button>
          );
        })}
      </div>
    </div>
  );
}

/** Fuera del fiado el cliente es opcional: solo sirve para que la compra quede en su historial. */
function ClienteOpcional({ elegido, elegir }: { elegido: Cliente | null; elegir: (c: Cliente | null) => void }) {
  const [abierto, setAbierto] = useState(false);
  const [texto, setTexto] = useState("");
  const { data = [], isFetching } = useQuery({ queryKey: ["clientes", texto.trim()], queryFn: () => api.clientes(texto), enabled: abierto && !!texto.trim() });
  if (elegido) return (
    <div className="flex items-center justify-between gap-2 rounded-xl border border-stone-200 bg-stone-50 px-3 py-2 text-sm">
      <span className="min-w-0 truncate">Cliente: <strong>{elegido.nombre}</strong>{elegido.apodo ? ` · ${elegido.apodo}` : ""}</span>
      <button type="button" onClick={() => elegir(null)} className="shrink-0 cursor-pointer text-xs font-semibold text-red-600 hover:underline">Quitar</button>
    </div>
  );
  if (!abierto) return (
    <button type="button" onClick={() => setAbierto(true)} className="w-full cursor-pointer rounded-xl border border-dashed border-stone-300 px-3 py-2 text-left text-sm font-semibold text-stone-600 hover:border-stone-500 hover:text-stone-900">+ Agregar cliente (opcional)</button>
  );
  return (
    <div className="space-y-2">
      <input type="search" autoFocus aria-label="Buscar cliente" className="campo py-2 text-sm" placeholder="Buscar cliente por nombre, apodo o celular…" value={texto} onChange={(e) => setTexto(e.target.value)} />
      {texto.trim() && (
        <div className="max-h-48 space-y-1.5 overflow-y-auto">
          {data.length === 0 && !isFetching && <p className="py-2 text-center text-xs text-stone-500">No se encontró. El dueño lo registra en Clientes.</p>}
          {data.map((c) => (
            <button key={c.id} type="button" onClick={() => { elegir(c); setAbierto(false); setTexto(""); }} className="w-full cursor-pointer rounded-xl border border-stone-200 bg-white px-3 py-2 text-left text-sm hover:border-stone-400">
              <span className="font-semibold text-stone-900">{c.nombre}</span> <span className="text-xs text-stone-500">{c.apodo}{c.telefono ? ` · ${c.telefono}` : ""}</span>
            </button>
          ))}
        </div>
      )}
      <button type="button" onClick={() => { setAbierto(false); setTexto(""); }} className="cursor-pointer text-xs font-semibold text-stone-500 hover:underline">Sin cliente</button>
    </div>
  );
}
