import { useState } from "react";
import { api } from "../../api/api";
import { cop, uuid } from "../../lib/format";
import { useAccion, useFichas, useProveedores } from "../../lib/queries";
import { abrirModal, avisar, cerrarModal } from "../../store/ui";
import { ElegirProducto } from "../../ui/ElegirProducto";
import { abrirProducto } from "./Producto";

/* Entrada de mercancía: lo que llega del proveedor (escaneando o buscando). */
type ItemEntrada = { productoId: string; cantidad: string; costoUnitario: string; porEmpaque?: boolean };
export function abrirEntrada(proveedorId: string | null = null, items: ItemEntrada[] = []) {
  abrirModal({ titulo: "Entrada de mercancía", subtitulo: "Lo que llegó. El costo de cada producto queda actualizado con el de esta compra.", ancho: "max-w-3xl", contenido: <FormEntrada proveedorInicial={proveedorId} itemsIniciales={items} /> });
}

function FormEntrada({ proveedorInicial, itemsIniciales }: { proveedorInicial: string | null; itemsIniciales: ItemEntrada[] }) {
  const fichas = useFichas().data ?? [];
  const proveedores = useProveedores().data ?? [];
  const conStock = fichas.filter((p) => !p.precioLibre);
  const [id] = useState(uuid); // si se reintenta, el backend no duplica la entrada
  const [proveedorId, setProveedorId] = useState(proveedorInicial ?? "");
  const [nota, setNota] = useState("");
  const [items, setItems] = useState<ItemEntrada[]>(itemsIniciales);
  const total = items.reduce((s, i) => s + Math.round((Number(i.cantidad) || 0) * (Number(i.costoUnitario) || 0)), 0);
  const nombre = (pid: string) => fichas.find((p) => p.id === pid)?.nombre ?? "Producto";
  const registrar = useAccion(() => api.entrada({
    id, proveedorId: proveedorId || null, nota: nota.trim() || null,
    items: items.filter((i) => Number(i.cantidad) > 0).map((i) => ({ productoId: i.productoId, cantidad: Number(i.cantidad), costoUnitario: Math.round(Number(i.costoUnitario) || 0), porEmpaque: !!i.porEmpaque }))
  }), { ok: (r) => { cerrarModal(); avisar(`Entrada registrada por ${cop(r.costoTotal)}`); } });

  /** Escaneado o elegido: si ya está en la lista suma 1, si no lo agrega con su costo actual. */
  function agregar(pid: string, n = 1) {
    const p = conStock.find((x) => x.id === pid);
    if (!p) return;
    setItems((actual) => actual.some((x) => x.productoId === p.id)
      ? actual.map((x) => (x.productoId === p.id ? { ...x, cantidad: String((Number(x.cantidad) || 0) + n) } : x))
      : [...actual, { productoId: p.id, cantidad: String(n), costoUnitario: String(p.costo), porEmpaque: false }]);
    avisar(`+${n} ${p.nombre}`);
  }
  /** Código que no existe: se crea el producto y se vuelve a esta entrada con todo lo que ya llevaba. */
  function codigoNuevo(codigo: string) {
    abrirProducto(null, { codigo, alCrear: (p) => abrirEntrada(proveedorId || null, [...items, { productoId: p.id, cantidad: "1", costoUnitario: "0" }]) });
  }
  const cambiar = (i: number, campo: "cantidad" | "costoUnitario", v: string) => setItems(items.map((x, j) => (j === i ? { ...x, [campo]: v } : x)));
  /** Cambia entre unidades y empaques: el costo se pasa al del empaque o al de la unidad. */
  const alternarEmpaque = (i: number) => setItems(items.map((x, j) => {
    if (j !== i) return x;
    const u = fichas.find((p) => p.id === x.productoId)?.unidadesPorEmpaque ?? 1;
    const costo = Number(x.costoUnitario) || 0;
    return { ...x, porEmpaque: !x.porEmpaque, costoUnitario: String(x.porEmpaque ? Math.round(costo / u) : costo * u) };
  }));

  return (
    <div className="space-y-4">
      <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
        <div><label className="mb-1 block text-xs font-semibold text-stone-600" htmlFor="en-p">Proveedor</label>
          <select id="en-p" className="campo" value={proveedorId} onChange={(e) => setProveedorId(e.target.value)}><option value="">Sin proveedor</option>{proveedores.filter((p) => p.activo).map((p) => <option key={p.id} value={p.id}>{p.nombre}</option>)}</select></div>
        <div><label className="mb-1 block text-xs font-semibold text-stone-600" htmlFor="en-n">Nota</label>
          <input id="en-n" maxLength={500} className="campo" placeholder="Ej: factura 1234, pagada al camión" value={nota} onChange={(e) => setNota(e.target.value)} /></div>
      </div>
      <ElegirProducto opciones={conStock.map((p) => ({ id: p.id, nombre: p.nombre, codigoBarras: p.codigoBarras, alias: p.alias, detalle: `costo ${cop(p.costo)}` }))}
        elegir={agregar} codigoNuevo={codigoNuevo} />
      {items.length ? (
        <div className="divide-y divide-stone-200 rounded-2xl border border-stone-200">
          <div className="grid grid-cols-12 gap-2 px-3 py-2 text-[11px] font-semibold text-stone-500 uppercase"><span className="col-span-5">Producto</span><span className="col-span-2 text-center">Cantidad</span><span className="col-span-3 text-right">Costo unit.</span><span className="col-span-2" /></div>
          {items.map((it, i) => (
            <div key={it.productoId} className="grid grid-cols-12 items-center gap-2 p-3 text-sm">
              <span className="col-span-5 min-w-0"><span className="block truncate font-semibold">{nombre(it.productoId)}</span>
                {(() => { const fp = fichas.find((p) => p.id === it.productoId); return fp?.permiteMenudeo ? (
                  <button type="button" onClick={() => alternarEmpaque(i)} className="cursor-pointer text-xs font-semibold text-stone-600 underline">
                    {it.porEmpaque ? `Por ${fp.nombreEmpaque} (x${fp.unidadesPorEmpaque}) · cambiar a unidades` : `Por unidades · cambiar a ${fp.nombreEmpaque}`}
                  </button>) : null; })()}</span>
              <input aria-label="Cantidad" type="number" min={0.001} step="any" className="campo col-span-2 py-1.5 text-center tabular-nums" value={it.cantidad} onChange={(e) => cambiar(i, "cantidad", e.target.value)} />
              <input aria-label="Costo unitario" type="number" min={0} step={1} className="campo col-span-3 py-1.5 text-right tabular-nums" value={it.costoUnitario} onChange={(e) => cambiar(i, "costoUnitario", e.target.value)} />
              <button type="button" onClick={() => setItems(items.filter((_, j) => j !== i))} className="col-span-2 cursor-pointer text-xs font-semibold text-red-600 hover:underline">Quitar</button>
            </div>
          ))}
        </div>
      ) : <p className="rounded-2xl border border-dashed border-stone-200 py-6 text-center text-sm text-stone-400">Escanee los productos que llegaron (cada lectura suma 1) o búsquelos por nombre.</p>}
      <div className="flex items-center justify-between border-t border-stone-200 pt-2">
        <span className="text-sm font-semibold text-stone-600">Total: <strong className="text-xl text-stone-900 tabular-nums">{cop(total)}</strong></span>
        <div className="flex gap-2"><button type="button" onClick={cerrarModal} className="boton-secundario">Cancelar</button>
          <button type="button" disabled={!items.length || registrar.isPending} onClick={() => registrar.mutate(undefined)} className="boton-primario">Registrar entrada</button></div>
      </div>
    </div>
  );
}

// ---------------- Pedido sugerido ----------------
