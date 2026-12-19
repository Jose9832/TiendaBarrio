import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { api } from "../api/api";
import type { Cliente } from "../api/types";
import { cop, fechaHora, idCorto, MEDIO, normalizar } from "../lib/format";
import { useCatalogo } from "../lib/queries";
import { useEsDueno } from "../store/sesion";
import { abrirModal, avisar } from "../store/ui";
import { Cargando, Vacio } from "../ui/Comunes";
import { abrirVecino } from "./Fiado";
import { abrirRecibo } from "./Recibo";

/** Todos los clientes de la tienda: los que compran fiado y los que solo quedan registrados en sus compras. */
export default function Clientes() {
  const dueno = useEsDueno();
  const [texto, setTexto] = useState("");
  const { data = [], isLoading } = useQuery({ queryKey: ["clientes", "todos"], queryFn: api.todosLosClientes });
  const t = normalizar(texto);
  const lista = data.filter((c) => !t || normalizar(c.nombre).includes(t) || normalizar(c.apodo).includes(t) || (c.telefono ?? "").includes(texto.trim()));

  return (
    <div className="space-y-4">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold text-stone-900">Clientes</h1>
          <p className="text-sm text-stone-500">{data.length} cliente(s) · Al cobrar, elija el cliente para que la compra quede en su historial</p>
        </div>
        {dueno && <button type="button" onClick={() => abrirVecino(null, 0, "cliente")} className="boton-primario">Nuevo cliente</button>}
      </div>
      <input type="search" aria-label="Buscar cliente" className="campo h-12 rounded-2xl text-base" placeholder="Buscar por nombre, apodo o celular…" value={texto} onChange={(e) => setTexto(e.target.value)} />
      {isLoading ? <Cargando /> : lista.length === 0 ? (
        <Vacio titulo={texto.trim() ? "No se encontró ese cliente" : "Todavía no hay clientes"}>{dueno ? "Regístrelo con «Nuevo cliente»." : "El dueño los registra aquí."}</Vacio>
      ) : (
        <div className="grid grid-cols-1 gap-3 md:grid-cols-2 xl:grid-cols-3">
          {lista.map((c) => (
            <div key={c.id} className="flex flex-col justify-between gap-3 rounded-3xl border border-stone-200 bg-white p-5">
              <div className="flex items-start justify-between gap-3">
                <div className="min-w-0"><p className="truncate text-base font-bold text-stone-900">{c.nombre}</p><p className="truncate text-sm text-stone-500">{c.apodo || "Cliente"} · {c.telefono || "Sin celular"}</p></div>
                {c.saldo > 0 && <span className="shrink-0 rounded-full bg-amber-100 px-3 py-1 text-xs font-bold text-amber-900 tabular-nums">Debe {cop(c.saldo)}</span>}
              </div>
              <div className="flex gap-2 border-t border-stone-100 pt-3">
                <button type="button" onClick={() => abrirCompras(c)} className="boton-primario flex-1 text-sm">Compras</button>
                {dueno && <button type="button" onClick={() => abrirVecino(c, 0, "cliente")} className="boton-secundario text-sm">Editar</button>}
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}

function abrirCompras(c: Cliente) {
  abrirModal({ titulo: `Compras de ${c.nombre}`, subtitulo: [c.apodo, c.telefono].filter(Boolean).join(" · ") || undefined, ancho: "max-w-2xl", contenido: <Compras c={c} /> });
}

function Compras({ c }: { c: Cliente }) {
  const { mapa } = useCatalogo();
  const q = useQuery({ queryKey: ["comprasCliente", c.id], queryFn: () => api.comprasCliente(c.id) });
  if (q.isLoading) return <Cargando />;
  if (!q.data) return <p className="py-8 text-center text-stone-500">No se pudo cargar el historial.</p>;
  const { numeroCompras, totalGastado, ultimaCompra, ventas } = q.data;
  return (
    <div className="space-y-4">
      <div className="grid grid-cols-3 gap-3 text-center">
        <Dato titulo="Compras" valor={String(numeroCompras)} />
        <Dato titulo="Ha gastado" valor={cop(totalGastado)} />
        <Dato titulo="Última compra" valor={ultimaCompra ? fechaHora(ultimaCompra) : "—"} />
      </div>
      {numeroCompras > 0 && <p className="text-center text-xs text-stone-500">Promedio por compra: <strong className="tabular-nums">{cop(Math.round(totalGastado / numeroCompras))}</strong></p>}
      {ventas.length === 0 ? <p className="py-6 text-center text-stone-500">Todavía no tiene compras a su nombre.</p> : (
        <ul className="max-h-96 divide-y divide-stone-200 overflow-y-auto">
          {ventas.map((v) => {
            const productos = v.detalles.map((d) => d.descripcion || mapa.get(d.productoId)?.nombre || "Producto");
            const anulada = v.estado === "ANULADA";
            return (
              <li key={v.id} className="flex items-center justify-between gap-3 py-2.5">
                <div className="min-w-0">
                  <p className="text-sm font-semibold text-stone-900">{fechaHora(v.fecha)} <span className="font-normal text-stone-400">· #{idCorto(v.id)}</span>
                    {anulada && <span className="chip ml-2 bg-red-100 text-red-700">Anulada</span>}</p>
                  <p className="truncate text-xs text-stone-500">{productos.slice(0, 3).join(", ")}{productos.length > 3 ? ` y ${productos.length - 3} más` : ""}</p>
                  <p className="text-xs text-stone-400">{v.pagos.map((p) => MEDIO[p.medio]).join(" + ")}</p>
                </div>
                <div className="shrink-0 text-right">
                  <p className={`font-bold tabular-nums ${anulada ? "text-stone-400 line-through" : "text-stone-900"}`}>{cop(v.total)}</p>
                  <button type="button" onClick={() => { try { abrirRecibo(v); } catch { avisar("No se pudo abrir el recibo", "error"); } }} className="cursor-pointer text-xs font-semibold text-emerald-700 hover:underline">Ver recibo</button>
                </div>
              </li>
            );
          })}
        </ul>
      )}
    </div>
  );
}

const Dato = ({ titulo, valor }: { titulo: string; valor: string }) => (
  <div className="rounded-2xl bg-stone-50 p-3"><p className="text-xs text-stone-500">{titulo}</p><p className="text-base font-bold text-stone-900 tabular-nums">{valor}</p></div>
);
