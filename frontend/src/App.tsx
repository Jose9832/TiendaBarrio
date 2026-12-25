import { useEffect, useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import logo from "./assets/logo.jpg";
import { TIENDA } from "./lib/tienda";
import { fechaHora, fechaLocal, hoy, hora } from "./lib/format";
import { useCaja } from "./lib/queries";
import { useLetra, useTema } from "./lib/tema";
import { despertarServidor } from "./api/client";
import { marcarConexion, useConexion } from "./store/conexion";
import { useEsDueno, useSesion } from "./store/sesion";
import { useTicket } from "./store/ticket";
import { type Pestana, useUi } from "./store/ui";
import { Avisos, Modal } from "./ui/Comunes";
import { Icono } from "./ui/Icono";
import Login from "./pages/Login";
import Inicio from "./pages/Inicio";
import Caja from "./pages/Caja";
import Ventas from "./pages/Ventas";
import Inventario from "./pages/Inventario";
import Bodega from "./pages/Bodega";
import Fiado from "./pages/Fiado";
import Clientes from "./pages/Clientes";
import Turno from "./pages/Turno";

const PESTANAS: { id: Pestana; texto: string; soloDueno?: boolean }[] = [
  { id: "inicio", texto: "Inicio", soloDueno: true },
  { id: "caja", texto: "Caja" },
  { id: "ventas", texto: "Ventas" },
  { id: "inventario", texto: "Inventario" },
  { id: "bodega", texto: "Bodega" },
  { id: "clientes", texto: "Clientes" },
  { id: "fiado", texto: "Fiado" },
  { id: "turno", texto: "Turno" }
];

export default function App() {
  const sesion = useSesion((s) => s.sesion);
  if (!sesion) return (<><Login /><Avisos /></>);
  return <Tienda key={sesion.usuarioId} />;
}

function Tienda() {
  const dueno = useEsDueno();
  const sesion = useSesion((s) => s.sesion)!;
  const salir = useSesion((s) => s.salir);
  const { pestana, ir } = useUi();
  const caja = useCaja().data;
  const nuevaVenta = useTicket((s) => s.nueva);
  const qc = useQueryClient();
  const [enLinea, setEnLinea] = useState(navigator.onLine);
  const visibles = PESTANAS.filter((p) => !p.soloDueno || dueno);
  const { tema, cambiar: cambiarTema } = useTema();
  const { grande, cambiar: cambiarLetra } = useLetra();
  const caido = useConexion((c) => c.caido);
  const [menuMas, setMenuMas] = useState(false);
  // En el celular caben 4 pestañas cómodas; el resto va en «Más».
  const principales: Pestana[] = dueno ? ["inicio", "caja", "inventario", "fiado"] : ["caja", "ventas", "fiado", "clientes"];
  const abajo = visibles.filter((p) => principales.includes(p.id));
  const enMas = visibles.filter((p) => !principales.includes(p.id));

  // Mientras el programa no responda, se le pregunta cada 4 s. Cuando vuelve, se refresca todo.
  useEffect(() => {
    if (!caido) return;
    const t = setInterval(async () => {
      try {
        const r = await fetch(`${String(import.meta.env.VITE_API_URL ?? "").replace(/\/$/, "")}/api/salud`, { cache: "no-store" });
        if (r.ok) { marcarConexion(true); qc.invalidateQueries(); }
      } catch { despertarServidor(); }
    }, 4000);
    return () => clearInterval(t);
  }, [caido, qc]);

  useEffect(() => {
    const on = () => setEnLinea(true), off = () => setEnLinea(false);
    window.addEventListener("online", on); window.addEventListener("offline", off);
    return () => { window.removeEventListener("online", on); window.removeEventListener("offline", off); };
  }, []);
  useEffect(() => { if (!visibles.some((p) => p.id === pestana)) ir(dueno ? "inicio" : "caja"); }, [dueno]); // eslint-disable-line react-hooks/exhaustive-deps

  const textoCaja = caja ? `Caja abierta · ${fechaLocal(caja.abiertoEn) === hoy() ? hora(caja.abiertoEn) : fechaHora(caja.abiertoEn)}` : "Caja cerrada";

  return (
    <div className="flex min-h-dvh flex-col pb-40 md:pb-8">
      <header className="sticky top-0 z-40 bg-zinc-900 text-white shadow">
        <div className="mx-auto flex max-w-7xl items-center gap-4 px-4 py-3">
          <div className="flex min-w-0 shrink-0 items-center gap-2.5">
            <img src={logo} alt={`Logo ${TIENDA.nombre}`} className="size-10 shrink-0 rounded-full border border-zinc-700 bg-white object-cover" />
            {/* Con 8 pestañas no cabe todo: en pantallas medianas queda solo el logo (el nombre sigue en la pestaña del navegador). */}
            <div className="min-w-0 md:hidden min-[1700px]:block">
              <p className="truncate text-base leading-tight font-bold sm:text-lg">{TIENDA.nombre}</p>
              <p className="hidden truncate text-xs text-zinc-400 sm:block md:hidden 2xl:block">{TIENDA.eslogan}</p>
            </div>
          </div>
          <nav className="ml-2 hidden gap-1 md:flex">
            {visibles.map((p) => (
              <button key={p.id} type="button" title={p.texto} onClick={() => ir(p.id)} className={`flex cursor-pointer items-center gap-2 rounded-xl px-2.5 py-2 text-sm font-semibold transition ${pestana === p.id ? "bg-white/15 text-white" : "text-zinc-400 hover:bg-white/10 hover:text-white"}`}>
                <Icono nombre={p.id} /><span className="hidden lg:inline">{p.texto}</span>
              </button>
            ))}
          </nav>
          <div className="ml-auto flex shrink-0 items-center gap-2">
            <button type="button" onClick={() => ir("turno")} className={`hidden cursor-pointer items-center rounded-full px-3 py-1 text-xs font-semibold xl:inline-flex ${caja ? "bg-white/10 text-zinc-200" : "bg-amber-500 text-zinc-950"}`}>{textoCaja}</button>
            <span className="hidden items-center gap-1.5 rounded-full bg-white/10 px-3 py-1 text-xs font-medium text-zinc-200 sm:inline-flex md:hidden xl:inline-flex">
              {sesion.nombre} <span className="rounded-full bg-white/15 px-1.5 text-[10px] font-bold">{dueno ? "DUEÑO" : "CAJERO"}</span>
            </span>
            <span className="hidden items-center gap-1.5 rounded-full bg-white/10 px-3 py-1 text-xs font-medium 2xl:flex">
              <span className={`size-2 rounded-full ${enLinea ? "bg-emerald-400" : "bg-red-400"}`} />{enLinea ? "En línea" : "Sin internet"}
            </span>
            <button type="button" onClick={cambiarLetra} title={grande ? "Letra normal" : "Letra grande"} aria-label={grande ? "Letra normal" : "Letra grande"} aria-pressed={grande} className={`hidden cursor-pointer rounded-full p-1.5 hover:bg-white/20 md:block ${grande ? "bg-white text-zinc-900" : "bg-white/10 text-zinc-200"}`}>
              <Icono nombre="letra" className="size-4" />
            </button>
            <button type="button" onClick={cambiarTema} title={tema === "oscuro" ? "Cambiar a fondo blanco" : "Cambiar a fondo negro"} aria-label={tema === "oscuro" ? "Cambiar a fondo blanco" : "Cambiar a fondo negro"} className="cursor-pointer rounded-full bg-white/10 p-1.5 text-zinc-200 hover:bg-white/20">
              <Icono nombre={tema === "oscuro" ? "sol" : "luna"} className="size-4" />
            </button>
            <button type="button" onClick={() => { nuevaVenta(); useUi.getState().cerrar(); salir(); qc.clear(); /* que no queden datos del usuario anterior */ }} className="cursor-pointer rounded-full bg-white/10 px-3 py-1 text-xs font-semibold text-zinc-200 hover:bg-white/20">Salir</button>
          </div>
        </div>
        {caido && (
          <div role="alert" className="flex items-center justify-center gap-2 bg-amber-500 px-4 py-1.5 text-center text-sm font-semibold text-zinc-950">
            <span className="size-2 animate-pulse rounded-full bg-zinc-950" />
            Sin conexión con el programa. Reintentando… Lo que tenga en la venta no se pierde.
          </div>
        )}
      </header>

      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-6">
        {pestana === "inicio" && dueno && <Inicio />}
        {pestana === "caja" && <Caja />}
        {pestana === "ventas" && <Ventas />}
        {pestana === "inventario" && <Inventario />}
        {pestana === "bodega" && <Bodega />}
        {pestana === "clientes" && <Clientes />}
        {pestana === "fiado" && <Fiado />}
        {pestana === "turno" && <Turno />}
      </main>

      {menuMas && (
        <div className="fixed inset-0 z-40 md:hidden" onClick={() => setMenuMas(false)}>
          <div className="absolute inset-0 bg-black/40" />
          <div role="menu" className="absolute inset-x-0 bottom-[3.75rem] space-y-1 rounded-t-3xl border-t border-stone-200 bg-white p-3 pb-4 shadow-xl" onClick={(e) => e.stopPropagation()}>
            <div className="grid grid-cols-3 gap-2">
              {enMas.map((p) => (
                <button key={p.id} type="button" role="menuitem" onClick={() => { ir(p.id); setMenuMas(false); }} className={`flex cursor-pointer flex-col items-center gap-1 rounded-2xl border py-3 text-xs font-semibold ${pestana === p.id ? "border-zinc-900 bg-stone-100 text-zinc-900" : "border-stone-200 text-stone-600"}`}>
                  <Icono nombre={p.id} />{p.texto}
                </button>
              ))}
            </div>
            <div className="grid grid-cols-2 gap-2 pt-2">
              <button type="button" onClick={cambiarLetra} className="boton-secundario text-sm"><Icono nombre="letra" className="size-4" /> {grande ? "Letra normal" : "Letra grande"}</button>
              <button type="button" onClick={cambiarTema} className="boton-secundario text-sm"><Icono nombre={tema === "oscuro" ? "sol" : "luna"} className="size-4" /> {tema === "oscuro" ? "Fondo blanco" : "Fondo negro"}</button>
            </div>
            <p className="pt-1 text-center text-xs text-stone-500">{sesion.nombre} · {dueno ? "Dueño" : "Cajero"} · {textoCaja}</p>
          </div>
        </div>
      )}
      <nav className="fixed inset-x-0 bottom-0 z-50 grid grid-cols-5 border-t border-stone-200 bg-white pb-[env(safe-area-inset-bottom)] md:hidden">
        {abajo.map((p) => (
          <button key={p.id} type="button" onClick={() => { ir(p.id); setMenuMas(false); }} className={`flex cursor-pointer flex-col items-center gap-0.5 py-2.5 text-[11px] font-semibold ${pestana === p.id && !menuMas ? "text-zinc-900" : "text-stone-500"}`}>
            <Icono nombre={p.id} />{p.texto}
          </button>
        ))}
        <button type="button" aria-expanded={menuMas} onClick={() => setMenuMas((m) => !m)} className={`flex cursor-pointer flex-col items-center gap-0.5 py-2.5 text-[11px] font-semibold ${menuMas || enMas.some((p) => p.id === pestana) ? "text-zinc-900" : "text-stone-500"}`}>
          <Icono nombre="mas3" />{enMas.some((p) => p.id === pestana) ? enMas.find((p) => p.id === pestana)!.texto : "Más"}
        </button>
      </nav>
      <Modal />
      <Avisos />
    </div>
  );
}
