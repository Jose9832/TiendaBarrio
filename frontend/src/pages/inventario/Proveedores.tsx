import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { api } from "../../api/api";
import type { Proveedor } from "../../api/types";
import { cantidad, cop, UNIDAD, uuid } from "../../lib/format";
import { useAccion, useCatalogo, useFichas, useProveedores } from "../../lib/queries";
import { abrirModal, avisar, cerrarModal } from "../../store/ui";
import { Cargando, Vacio } from "../../ui/Comunes";
import { abrirEntrada } from "./Entrada";

/* Pedido sugerido y proveedores. */
export function Pedido() {
  const pedido = useQuery({ queryKey: ["pedido"], queryFn: api.pedidoSugerido });
  const unidad = new Map(useCatalogo().productos.map((p) => [p.id, UNIDAD[p.unidad]]));
  if (pedido.isLoading) return <Cargando />;
  if (!pedido.data?.length) return <Vacio titulo="Nada por pedir: ningún producto está en el mínimo" />;
  return (
    <div className="space-y-3">
      <p className="text-xs text-stone-500">Se sugiere pedir hasta tener el doble del mínimo, o lo que se vendió en los últimos días si fue más.</p>
      {pedido.data.map((g) => (
        <div key={g.proveedorId ?? "sin"} className="tarjeta space-y-2 p-4">
          <div className="flex items-center justify-between gap-2">
            <div><p className="font-bold text-stone-900">{g.proveedor}</p><p className="text-xs text-stone-500">{g.telefono ? `${g.telefono} · ` : ""}Costo estimado {cop(g.costoEstimado)}</p></div>
            <button type="button" onClick={() => abrirEntrada(g.proveedorId, g.items.map((i) => ({ productoId: i.productoId, cantidad: String(i.sugerido), costoUnitario: String(i.costoUnitario) })))} className="boton-secundario min-h-10 text-xs">Cuando llegue: registrar entrada</button>
          </div>
          <div className="divide-y divide-stone-100 text-sm">
            {g.items.map((i) => (
              <div key={i.productoId} className="flex justify-between gap-3 py-1.5">
                <span>{i.nombre} <span className="text-xs text-stone-500">(hay {cantidad(i.stock)}, mínimo {cantidad(i.stockMinimo)}, vendió {cantidad(i.vendidoReciente)})</span></span>
                <span className="shrink-0 font-bold tabular-nums">Pedir {cantidad(i.sugerido)} {unidad.get(i.productoId) ?? ""}</span>
              </div>
            ))}
          </div>
        </div>
      ))}
    </div>
  );
}

// ---------------- Proveedores ----------------
export function Proveedores() {
  const lista = useProveedores();
  const fichas = useFichas().data ?? [];
  if (lista.isLoading) return <Cargando />;
  return (
    <div className="space-y-3">
      <div className="flex justify-end"><button type="button" onClick={() => abrirProveedor(null)} className="boton-primario">Nuevo proveedor</button></div>
      {(lista.data ?? []).length === 0 ? <Vacio titulo="Aún no hay proveedores" /> : (
        <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
          {(lista.data ?? []).map((p) => (
            <div key={p.id} className={`tarjeta flex items-start justify-between gap-3 p-4 ${p.activo ? "" : "opacity-60"}`}>
              <div className="min-w-0"><p className="font-bold text-stone-900">{p.nombre} {!p.activo && <span className="chip ml-1 bg-stone-200 text-[11px]">Inactivo</span>}</p>
                <p className="text-sm text-stone-500">{p.telefono || "Sin teléfono"}{p.direccion ? ` · ${p.direccion}` : ""}</p>
                <p className="mt-1 text-xs text-stone-400">{fichas.filter((x) => x.proveedorId === p.id).length} producto(s)</p></div>
              <button type="button" onClick={() => abrirProveedor(p)} className="boton-secundario min-h-10 text-sm">Editar</button>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}

function abrirProveedor(p: Proveedor | null) {
  abrirModal({ titulo: p ? "Editar proveedor" : "Nuevo proveedor", ancho: "max-w-md", contenido: <FormProveedor p={p} /> });
}
function FormProveedor({ p }: { p: Proveedor | null }) {
  const [f, setF] = useState<Proveedor>(p ?? { id: uuid(), nombre: "", telefono: "", direccion: "", activo: true });
  const guardar = useAccion((x: Proveedor) => (p ? api.editarProveedor(x) : api.crearProveedor(x)), { ok: (r) => { cerrarModal(); avisar(`${r.nombre} guardado`); } });
  return (
    <form onSubmit={(e) => { e.preventDefault(); guardar.mutate({ ...f, nombre: f.nombre.trim(), telefono: f.telefono?.trim() || null, direccion: f.direccion?.trim() || null }); }} className="space-y-4">
      <div><label className="etiqueta" htmlFor="pv-n">Nombre *</label><input id="pv-n" required maxLength={120} className="campo" value={f.nombre} onChange={(e) => setF({ ...f, nombre: e.target.value })} /></div>
      <div className="grid grid-cols-2 gap-3">
        <div><label className="etiqueta" htmlFor="pv-t">Teléfono</label><input id="pv-t" maxLength={30} className="campo tabular-nums" value={f.telefono ?? ""} onChange={(e) => setF({ ...f, telefono: e.target.value })} /></div>
        <div><label className="etiqueta" htmlFor="pv-d">Dirección</label><input id="pv-d" maxLength={300} className="campo" value={f.direccion ?? ""} onChange={(e) => setF({ ...f, direccion: e.target.value })} /></div>
      </div>
      <label className="flex min-h-11 cursor-pointer items-center gap-2.5 rounded-xl border border-stone-200 p-3"><input type="checkbox" className="size-5 accent-zinc-900" checked={f.activo} onChange={(e) => setF({ ...f, activo: e.target.checked })} /><span className="text-sm font-medium">Activo</span></label>
      <div className="flex gap-3 pt-2"><button type="button" onClick={cerrarModal} className="boton-secundario flex-1">Cancelar</button><button type="submit" disabled={guardar.isPending} className="boton-primario flex-1">Guardar</button></div>
    </form>
  );
}
