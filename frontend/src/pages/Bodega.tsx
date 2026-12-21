import { useState } from "react";
import { api } from "../api/api";
import type { BodegaItem } from "../api/types";
import { cantidad, normalizar, UNIDAD, uuid } from "../lib/format";
import { useLectorCodigo } from "../lib/lector";
import { useAccion, useBodega, useFichas } from "../lib/queries";
import { useEsDueno } from "../store/sesion";
import { abrirModal, avisar, cerrarModal } from "../store/ui";
import { Cargando, Segmentos, Vacio } from "../ui/Comunes";
import { Icono } from "../ui/Icono";
import { abrirProducto, confirmarEliminar } from "./Inventario";

type Filtro = "con" | "todos";
type Modo = "entrada" | "traslado";

/**
 * Bodega: inventario aparte del de la tienda, con los mismos productos del catálogo.
 * Todos la ven; solo el dueño mueve mercancía y edita productos.
 */
export default function Bodega() {
  const dueno = useEsDueno();
  const { data, isLoading } = useBodega();
  const fichas = useFichas().data;
  const [buscar, setBuscar] = useState("");
  const [filtro, setFiltro] = useState<Filtro>("con");
  const items = data ?? [];
  const conStock = items.filter((i) => i.stockBodega > 0);
  const t = normalizar(buscar);
  const filas = items
    .filter((i) => filtro === "todos" || i.stockBodega > 0 || !!t)
    .filter((i) => !t || normalizar(i.nombre).includes(t) || normalizar(i.alias).includes(t) || i.codigoBarras === buscar.trim());

  // Pistola lectora: el dueño registra una entrada del producto leído (o lo crea si no existe); el cajero lo busca.
  useLectorCodigo((codigo) => {
    setBuscar("");
    const hallado = items.find((i) => i.codigoBarras === codigo);
    if (!dueno) { if (hallado) setBuscar(codigo); else avisar(`El código ${codigo} no está registrado`, "aviso"); return; }
    if (hallado) abrirMovimiento("entrada", [{ productoId: hallado.productoId, cantidad: "1" }]);
    else abrirProducto(null, { codigo });
  });

  const editar = (i: BodegaItem) => { const f = fichas?.find((x) => x.id === i.productoId); if (f) abrirProducto(f); };

  return (
    <div className="space-y-4">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold text-stone-900">Bodega</h1>
          <p className="text-sm text-stone-500">{conStock.length} productos con existencias{dueno ? "" : " · Solo consulta (el dueño mueve la mercancía)"}</p>
        </div>
        {dueno && (
          <div className="grid grid-cols-1 gap-2 sm:flex">
            <button type="button" onClick={() => abrirProducto(null)} className="boton-secundario">Nuevo producto</button>
            <button type="button" onClick={() => abrirMovimiento("entrada", [])} className="boton-secundario">Entrada a bodega</button>
            <button type="button" onClick={() => abrirMovimiento("traslado", [])} className="boton-primario">Trasladar a tienda</button>
          </div>
        )}
      </div>

      <div className="flex flex-col gap-3 md:flex-row md:items-center">
        <input type="search" aria-label="Buscar en bodega" className="campo h-12 flex-1 rounded-2xl text-base" placeholder="Buscar por nombre o alias, o escanee un código…" value={buscar} onChange={(e) => setBuscar(e.target.value)} />
        <Segmentos opciones={[["con", `En bodega (${conStock.length})`], ["todos", `Todos (${items.length})`]]} valor={filtro} cambiar={setFiltro} />
      </div>

      {isLoading ? <Cargando /> : filas.length === 0 ? <Vacio titulo={filtro === "con" && !t ? "No hay existencias en bodega" : "No hay productos con ese texto"} /> : (
        <>
          <div className="tarjeta hidden overflow-hidden md:block">
            <table className="w-full text-left">
              <thead className="border-b border-stone-200 bg-stone-50 text-xs font-semibold tracking-wide text-stone-500 uppercase">
                <tr><th className="px-4 py-3">Producto</th><th className="px-4 py-3 text-right">En bodega</th><th className="px-4 py-3 text-right">En tienda</th>{dueno && <th className="px-4 py-3" />}</tr>
              </thead>
              <tbody className="divide-y divide-stone-100">
                {filas.map((i) => (
                  <tr key={i.productoId} className="hover:bg-stone-50">
                    <td className="px-4 py-2"><p className="font-semibold">{i.nombre}</p>{(i.alias || i.codigoBarras) && <p className="text-xs text-stone-400">{[i.alias, i.codigoBarras].filter(Boolean).join(" · ")}</p>}</td>
                    <td className="px-4 py-2 text-right"><Cant n={i.stockBodega} unidad={i.unidad} /></td>
                    <td className="px-4 py-2 text-right"><Cant n={i.stockTienda} unidad={i.unidad} /></td>
                    {dueno && <td className="px-2 py-1 text-right whitespace-nowrap"><Acciones i={i} editar={editar} /></td>}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <ul className="space-y-2 md:hidden">
            {filas.map((i) => (
              <li key={i.productoId} className="rounded-2xl border border-stone-200 bg-white p-4">
                <div className="flex items-start justify-between gap-3">
                  <p className="min-w-0 font-semibold">{i.nombre}</p>
                  {dueno && <Acciones i={i} editar={editar} />}
                </div>
                <p className="mt-1 flex gap-4 text-sm text-stone-600">
                  <span>Bodega: <Cant n={i.stockBodega} unidad={i.unidad} /></span><span>Tienda: <Cant n={i.stockTienda} unidad={i.unidad} /></span>
                </p>
              </li>
            ))}
          </ul>
        </>
      )}
    </div>
  );
}

const Cant = ({ n, unidad }: { n: number; unidad: BodegaItem["unidad"] }) => (
  <span className={`inline-block rounded-lg px-2 py-0.5 font-bold tabular-nums ${n <= 0 ? "text-stone-400" : "text-stone-900"}`}>{cantidad(n)} <span className="text-xs font-medium">{UNIDAD[unidad]}</span></span>
);

function Acciones({ i, editar }: { i: BodegaItem; editar: (i: BodegaItem) => void }) {
  const boton = "inline-flex size-10 cursor-pointer items-center justify-center rounded-xl text-stone-500 hover:bg-stone-100 hover:text-stone-900";
  return (
    <>
      <button type="button" title="Contar: fijar lo que hay en bodega" aria-label={`Contar ${i.nombre}`} onClick={() => abrirAjuste(i)} className={boton}><Icono nombre="inventario" /></button>
      <button type="button" title="Editar producto" aria-label={`Editar ${i.nombre}`} onClick={() => editar(i)} className={boton}><Icono nombre="editar" /></button>
      <button type="button" title="Eliminar producto" aria-label={`Eliminar ${i.nombre}`} onClick={() => confirmarEliminar({ id: i.productoId, nombre: i.nombre })} className={`${boton} hover:bg-red-50 hover:text-red-700`}><Icono nombre="cerrar" /></button>
    </>
  );
}

// ---------------- Entrada a bodega y traslado a tienda ----------------
type Item = { productoId: string; cantidad: string };

function abrirMovimiento(modo: Modo, items: Item[]) {
  abrirModal({
    titulo: modo === "entrada" ? "Entrada a bodega" : "Trasladar a tienda",
    subtitulo: modo === "entrada" ? "Mercancía que llega a la bodega. El inventario de la tienda no cambia." : "Lo que sale de la bodega para surtir la tienda: se resta aquí y se suma en la tienda.",
    ancho: "max-w-2xl",
    contenido: <FormMovimiento modo={modo} itemsIniciales={items} />
  });
}

function FormMovimiento({ modo, itemsIniciales }: { modo: Modo; itemsIniciales: Item[] }) {
  const todos = useBodega().data ?? [];
  const disponibles = modo === "traslado" ? todos.filter((i) => i.stockBodega > 0) : todos;
  const [id] = useState(uuid); // si se reintenta, el backend no duplica el movimiento
  const [items, setItems] = useState<Item[]>(itemsIniciales);
  const [elegido, setElegido] = useState("");
  const [codigo, setCodigo] = useState("");
  const [nota, setNota] = useState("");
  const dato = (pid: string) => todos.find((i) => i.productoId === pid);
  const excede = (it: Item) => modo === "traslado" && (Number(it.cantidad) || 0) > (dato(it.productoId)?.stockBodega ?? 0);
  const valido = items.length > 0 && items.every((it) => Number(it.cantidad) > 0 && !excede(it));

  const registrar = useAccion(() => {
    const m = { id, nota: nota.trim() || null, items: items.map((it) => ({ productoId: it.productoId, cantidad: Number(it.cantidad) })) };
    return modo === "entrada" ? api.entradaBodega(m) : api.trasladoBodega(m);
  }, { ok: () => { cerrarModal(); avisar(modo === "entrada" ? "Entrada registrada en la bodega" : "Mercancía trasladada a la tienda"); } });

  function agregar(pid: string) {
    setItems((actual) => actual.some((x) => x.productoId === pid)
      ? actual.map((x) => (x.productoId === pid ? { ...x, cantidad: String((Number(x.cantidad) || 0) + 1) } : x))
      : [...actual, { productoId: pid, cantidad: "1" }]);
  }
  function leerCodigo() {
    const c = codigo.trim();
    if (!c) return;
    const i = disponibles.find((x) => x.codigoBarras === c);
    if (i) agregar(i.productoId);
    else avisar(modo === "traslado" && todos.some((x) => x.codigoBarras === c) ? "Ese producto no tiene existencias en bodega" : `El código ${c} no está registrado`, "aviso");
    setCodigo("");
  }

  return (
    <div className="space-y-4">
      <input aria-label="Escanear código" autoFocus className="campo tabular-nums" placeholder="Escanee el código de barras (o escríbalo y Enter)" value={codigo}
        onChange={(e) => setCodigo(e.target.value)} onKeyDown={(e) => { if (e.key === "Enter") { e.preventDefault(); leerCodigo(); } }} />
      <div className="flex gap-2">
        <select aria-label="Producto" className="campo flex-1" value={elegido} onChange={(e) => setElegido(e.target.value)}>
          {disponibles.map((i) => <option key={i.productoId} value={i.productoId}>{i.nombre}{modo === "traslado" ? ` (bodega ${cantidad(i.stockBodega)})` : ""}</option>)}
        </select>
        <button type="button" onClick={() => { const pid = elegido || disponibles[0]?.productoId; if (pid) agregar(pid); }} className="boton-primario shrink-0">+ Agregar</button>
      </div>
      {items.length ? (
        <div className="divide-y divide-stone-200 rounded-2xl border border-stone-200">
          {items.map((it, i) => {
            const d = dato(it.productoId);
            return (
              <div key={it.productoId} className="grid grid-cols-12 items-center gap-2 p-3 text-sm">
                <span className="col-span-6 min-w-0"><span className="block truncate font-semibold">{d?.nombre ?? "Producto"}</span>
                  <span className={`text-xs ${excede(it) ? "font-semibold text-red-600" : "text-stone-500"}`}>{excede(it) ? `En bodega solo hay ${cantidad(d?.stockBodega ?? 0)}` : `Bodega ${cantidad(d?.stockBodega ?? 0)} · tienda ${cantidad(d?.stockTienda ?? 0)}`}</span></span>
                <input aria-label="Cantidad" type="number" min={0.001} step="any" className="campo col-span-4 py-1.5 text-center tabular-nums" value={it.cantidad}
                  onChange={(e) => setItems(items.map((x, j) => (j === i ? { ...x, cantidad: e.target.value } : x)))} />
                <button type="button" onClick={() => setItems(items.filter((_, j) => j !== i))} className="col-span-2 cursor-pointer text-xs font-semibold text-red-600 hover:underline">Quitar</button>
              </div>
            );
          })}
        </div>
      ) : <p className="rounded-2xl border border-dashed border-stone-200 py-6 text-center text-sm text-stone-400">Escanee o agregue los productos.</p>}
      <div><label className="etiqueta" htmlFor="bd-n">Nota</label><input id="bd-n" maxLength={500} className="campo" placeholder="Ej: pedido del camión del martes" value={nota} onChange={(e) => setNota(e.target.value)} /></div>
      <div className="flex gap-3 border-t border-stone-200 pt-3">
        <button type="button" onClick={cerrarModal} className="boton-secundario flex-1">Cancelar</button>
        <button type="button" disabled={!valido || registrar.isPending} onClick={() => registrar.mutate(undefined)} className="boton-primario flex-1">{modo === "entrada" ? "Registrar entrada" : "Trasladar"}</button>
      </div>
    </div>
  );
}

// ---------------- Conteo (ajuste) ----------------
function abrirAjuste(i: BodegaItem) {
  abrirModal({ titulo: `Contar: ${i.nombre}`, subtitulo: "Escriba lo que realmente hay en la bodega. Se guarda la diferencia con lo registrado.", ancho: "max-w-md", contenido: <FormAjuste i={i} /> });
}

function FormAjuste({ i }: { i: BodegaItem }) {
  const [id] = useState(uuid);
  const [real, setReal] = useState(String(i.stockBodega));
  const [nota, setNota] = useState("");
  const guardar = useAccion(() => api.ajusteBodega({ id, productoId: i.productoId, stockReal: Number(real), nota: nota.trim() || null }),
    { ok: () => { cerrarModal(); avisar("Existencias de bodega actualizadas"); } });
  const diferencia = (Number(real) || 0) - i.stockBodega;
  return (
    <form onSubmit={(e) => { e.preventDefault(); guardar.mutate(undefined); }} className="space-y-4">
      <div><label className="etiqueta" htmlFor="aj-r">Cantidad real en bodega ({UNIDAD[i.unidad]})</label>
        <input id="aj-r" type="number" required min={0} step="any" autoFocus className="campo tabular-nums" value={real} onChange={(e) => setReal(e.target.value)} />
        <p className="mt-1 text-xs text-stone-500">Registrado: {cantidad(i.stockBodega)}{diferencia !== 0 && Number.isFinite(diferencia) ? ` · diferencia ${diferencia > 0 ? "+" : ""}${cantidad(diferencia)}` : ""}</p></div>
      <div><label className="etiqueta" htmlFor="aj-n">Motivo</label><input id="aj-n" maxLength={500} className="campo" placeholder="Ej: conteo del mes, se dañaron 2" value={nota} onChange={(e) => setNota(e.target.value)} /></div>
      <div className="flex gap-3"><button type="button" onClick={cerrarModal} className="boton-secundario flex-1">Cancelar</button><button type="submit" disabled={guardar.isPending || real === ""} className="boton-primario flex-1">Guardar</button></div>
    </form>
  );
}
