import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { api } from "../api/api";
import type { TipoPendiente, Usuario } from "../api/types";
import { bytes, cop, diaHumano, fechaHora, hora } from "../lib/format";
import { useAccion, useUsuarios } from "../lib/queries";
import { abrirModal, avisar, cerrarModal, type Pestana, useUi } from "../store/ui";
import { Cargando, Kpi } from "../ui/Comunes";
import { PrimerosPasos, ProductosTop, SemanaVentas } from "./InicioExtras";

const DESTINO: Record<TipoPendiente, Pestana> = { CAJA_CERRADA: "turno", CAJA_SIN_CERRAR: "turno", FIADO_ATRASADO: "fiado", SE_ESTA_ACABANDO: "inventario" };
const COLOR: Record<TipoPendiente, string> = {
  CAJA_CERRADA: "border-amber-200 bg-amber-50 text-amber-900", CAJA_SIN_CERRAR: "border-red-200 bg-red-50 text-red-800",
  FIADO_ATRASADO: "border-red-200 bg-red-50 text-red-800", SE_ESTA_ACABANDO: "border-amber-200 bg-amber-50 text-amber-900"
};

export default function Inicio() {
  const ir = useUi((s) => s.ir);
  const inicio = useQuery({ queryKey: ["inicio"], queryFn: api.inicio });
  const deudores = useQuery({ queryKey: ["clientes", ""], queryFn: () => api.clientes() }).data ?? [];
  const usuarios = useUsuarios().data ?? [];
  const respaldos = useQuery({ queryKey: ["respaldos"], queryFn: api.respaldos }).data ?? [];
  const respaldar = useAccion(() => api.respaldar(), { ok: (r) => avisar(`Respaldo listo: ${r.archivo}`) });
  if (!inicio.data) return <Cargando />;
  const { hoy, ayer, caja, paraAtender, fecha } = inicio.data;
  const dif = hoy.vendido - ayer.vendido;
  const cartera = deudores.reduce((s, c) => s + c.saldo, 0);

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-2xl font-bold text-stone-900">Inicio</h1>
        <p className="text-sm text-stone-500">{diaHumano(fecha)} · Resumen del día</p>
      </div>
      <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
        <Kpi oscuro titulo="Vendido hoy" valor={cop(hoy.vendido)} detalle={<>{hoy.ventas} venta(s){ayer.vendido > 0 && <> · <span className={dif >= 0 ? "text-emerald-400" : "text-red-400"}>{dif >= 0 ? "▲" : "▼"} {cop(Math.abs(dif))}</span> vs ayer</>}</>} />
        <Kpi titulo="Ganancia de hoy" valor={cop(hoy.ganancia)} detalle={`Vendido − costo de lo vendido · ayer ${cop(ayer.ganancia)}`} color={hoy.ganancia < 0 ? "text-red-600" : undefined} />
        <Kpi titulo="Efectivo en caja" valor={caja ? cop(caja.efectivoEsperado) : "—"} detalle={caja ? `Abierta ${hora(caja.abiertoEn)} · base ${cop(caja.base)}` : "Caja cerrada"} />
        <Kpi titulo="Fiado en la calle" valor={cop(cartera)} detalle={`${deudores.length} vecino(s) deben`} color="text-amber-800" />
      </div>

      <PrimerosPasos ventasHoy={hoy.ventas} respaldos={respaldos.length} />

      <div className="tarjeta space-y-3 p-5">
        <h2 className="text-lg font-bold text-stone-900">Para atender</h2>
        {paraAtender.length === 0 ? <p className="py-4 text-sm text-stone-500">Todo en orden por ahora.</p> : (
          <div className="space-y-2">
            {paraAtender.map((p) => (
              <button key={p.tipo} type="button" onClick={() => ir(DESTINO[p.tipo])} className={`flex w-full cursor-pointer items-center justify-between gap-3 rounded-2xl border p-3.5 text-left hover:shadow-sm ${COLOR[p.tipo]}`}>
                <strong className="text-sm">{p.mensaje}</strong><span className="shrink-0 text-sm font-bold">›</span>
              </button>
            ))}
          </div>
        )}
      </div>

      <div className="grid grid-cols-1 items-start gap-4 lg:grid-cols-2">
        <SemanaVentas />
        <ProductosTop />
      </div>

      <div className="grid grid-cols-1 items-start gap-4 lg:grid-cols-2">
        <div id="equipo" className="tarjeta scroll-mt-24 space-y-3 p-5">
          <div className="flex items-center justify-between">
            <h2 className="text-lg font-bold text-stone-900">Equipo</h2>
            <button type="button" onClick={() => abrirModal({ titulo: "Nuevo cajero", subtitulo: "Podrá vender, cobrar, registrar fiados y abonos, y manejar la caja", ancho: "max-w-md", contenido: <NuevoCajero /> })} className="boton-secundario min-h-10 text-sm">Nuevo cajero</button>
          </div>
          <div className="divide-y divide-stone-100">
            {usuarios.map((u) => (
              <div key={u.id} className="flex items-center justify-between gap-3 py-2.5">
                <div className="min-w-0"><p className="font-semibold text-stone-900">{u.nombre} <span className="chip ml-1 bg-stone-100 text-[11px] font-bold text-stone-600">{u.rol === "DUENO" ? "DUEÑO" : "CAJERO"}</span></p>
                  <p className="text-xs text-stone-500">Usuario: {u.username}</p></div>
                <button type="button" onClick={() => abrirModal({ titulo: "Cambiar contraseña", subtitulo: `${u.nombre} (${u.username})`, ancho: "max-w-md", contenido: <CambiarClave u={u} /> })} className="cursor-pointer text-xs font-semibold text-stone-700 underline">Cambiar contraseña</button>
              </div>
            ))}
          </div>
        </div>
        <div id="respaldos" className="tarjeta scroll-mt-24 space-y-3 p-5">
          <div className="flex items-center justify-between gap-2">
            <div><h2 className="text-lg font-bold text-stone-900">Respaldos</h2>
              <p className="text-xs text-stone-500">Automático todos los días a las 10 p. m.</p></div>
            <button type="button" disabled={respaldar.isPending} onClick={() => respaldar.mutate(undefined)} className="boton-secundario min-h-10 shrink-0 text-sm">{respaldar.isPending ? "Respaldando…" : "Respaldar ahora"}</button>
          </div>
          <div className="divide-y divide-stone-100 text-sm">
            {respaldos.length === 0 ? <p className="py-2 text-stone-500">Aún no hay respaldos.</p> : respaldos.slice(0, 5).map((r) => (
              <div key={r.archivo} className="flex justify-between py-2"><span className="text-stone-700">{fechaHora(r.fecha)}</span><span className="text-xs text-stone-500 tabular-nums">{bytes(r.bytes)}</span></div>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}

function NuevoCajero() {
  const [f, setF] = useState({ nombre: "", username: "", password: "" });
  const crear = useAccion(api.crearCajero, { ok: (u) => { cerrarModal(); avisar(`${u.nombre} ya puede entrar como «${u.username}»`); } });
  return (
    <form onSubmit={(e) => { e.preventDefault(); crear.mutate({ nombre: f.nombre.trim(), username: f.username.trim().toLowerCase(), password: f.password }); }} className="space-y-4">
      <div><label className="etiqueta" htmlFor="cj-n">Nombre *</label><input id="cj-n" required maxLength={100} className="campo" value={f.nombre} onChange={(e) => setF({ ...f, nombre: e.target.value })} /></div>
      <div><label className="etiqueta" htmlFor="cj-u">Usuario *</label><input id="cj-u" required maxLength={50} autoComplete="off" autoCapitalize="none" className="campo" value={f.username} onChange={(e) => setF({ ...f, username: e.target.value })} /></div>
      <div><label className="etiqueta" htmlFor="cj-p">Contraseña * <span className="text-xs text-stone-500">(mínimo 8 caracteres)</span></label><input id="cj-p" type="password" required minLength={8} maxLength={72} autoComplete="new-password" className="campo" value={f.password} onChange={(e) => setF({ ...f, password: e.target.value })} /></div>
      <div className="flex gap-3 pt-2"><button type="button" onClick={cerrarModal} className="boton-secundario flex-1">Cancelar</button><button type="submit" disabled={crear.isPending} className="boton-primario flex-1">Crear cajero</button></div>
    </form>
  );
}

function CambiarClave({ u }: { u: Usuario }) {
  const [nueva, setNueva] = useState("");
  const cambiar = useAccion((c: string) => api.cambiarPassword(u.id, c), { ok: () => { cerrarModal(); avisar("Contraseña actualizada"); } });
  return (
    <form onSubmit={(e) => { e.preventDefault(); cambiar.mutate(nueva); }} className="space-y-4">
      <div><label className="etiqueta" htmlFor="pw">Nueva contraseña <span className="text-xs text-stone-500">(mínimo 8 caracteres)</span></label>
        <input id="pw" type="password" required minLength={8} maxLength={72} autoComplete="new-password" className="campo" value={nueva} onChange={(e) => setNueva(e.target.value)} /></div>
      <div className="flex gap-3 pt-2"><button type="button" onClick={cerrarModal} className="boton-secundario flex-1">Cancelar</button><button type="submit" disabled={cambiar.isPending} className="boton-primario flex-1">Guardar</button></div>
    </form>
  );
}
