import { useEffect, useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import logo from "./assets/logo.jpg";
import { TIENDA } from "./lib/tienda";
import { fechaHora, fechaLocal, hoy, hora } from "./lib/format";
import { useCaja } from "./lib/queries";
import { useTema } from "./lib/tema";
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
            <button type="button" onClick={cambiarTema} title={tema === "oscuro" ? "Cambiar a fondo blanco" : "Cambiar a fondo negro"} aria-label={tema === "oscuro" ? "Cambiar a fondo blanco" : "Cambiar a fondo negro"} className="cursor-pointer rounded-full bg-white/10 p-1.5 text-zinc-200 hover:bg-white/20">
              <Icono nombre={tema === "oscuro" ? "sol" : "luna"} className="size-4" />
            </button>
            <button type="button" onClick={() => { nuevaVenta(); useUi.getState().cerrar(); salir(); qc.clear(); /* que no queden datos del usuario anterior */ }} className="cursor-pointer rounded-full bg-white/10 px-3 py-1 text-xs font-semibold text-zinc-200 hover:bg-white/20">Salir</button>
          </div>
        </div>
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

      <nav className="fixed inset-x-0 bottom-0 z-40 grid border-t border-stone-200 bg-white pb-[env(safe-area-inset-bottom)] md:hidden" style={{ gridTemplateColumns: `repeat(${visibles.length}, minmax(0, 1fr))` }}>
        {visibles.map((p) => (
          <button key={p.id} type="button" onClick={() => ir(p.id)} className={`flex cursor-pointer flex-col items-center gap-0.5 py-2.5 text-[11px] font-semibold ${pestana === p.id ? "text-zinc-900" : "text-stone-500"}`}>
            <Icono nombre={p.id} />{p.texto}
          </button>
        ))}
      </nav>
      <Modal />
      <Avisos />
    </div>
  );
}
