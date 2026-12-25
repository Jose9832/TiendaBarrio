import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { api } from "../../api/api";
import type { MovimientoProducto, Producto, ProductoFicha, VentaPorDefecto } from "../../api/types";
import { cantidad, cop, fechaHora, GANANCIA_SUGERIDA_PCT, gananciaSobreCosto, precioSugerido, UNIDAD, uuid } from "../../lib/format";
import { useAccion, useBodega, useCatalogo, useCategorias, useProveedores } from "../../lib/queries";
import { abrirModal, avisar, cerrarModal } from "../../store/ui";
import { Cargando, Segmentos } from "../../ui/Comunes";
import { Icono } from "../../ui/Icono";
import { abrirRecibo } from "../Recibo";
import { enEmpaques } from "../../lib/venta";
import { abrirEntrada } from "./Entrada";

/* Ficha del producto y formulario para crearlo, editarlo o eliminarlo. */
export const Precio = ({ p }: { p: Producto }) => p.precioLibre ? <span className="font-normal text-stone-500">Libre</span> : <>{cop(p.precioVenta)}{p.unidad === "LB" && <span className="text-xs font-normal text-stone-500">/lb</span>}
  {p.permiteMenudeo && p.precioEmpaque != null && <span className="block text-xs font-normal text-stone-500">{p.nombreEmpaque} x{p.unidadesPorEmpaque}: {cop(p.precioEmpaque)}</span>}</>;
export const Stock = ({ p }: { p: Producto }) => {
  if (p.precioLibre) return <span className="text-xs font-semibold text-stone-400">no lleva</span>;
  const e = enEmpaques(p);
  return (
    <span className={`inline-block rounded-lg px-2 py-0.5 text-right font-bold tabular-nums ${p.stock <= 0 ? "bg-red-100 text-red-700" : p.seEstaAcabando ? "bg-amber-100 text-amber-800" : "text-stone-900"}`}>
      {e ? <>{e.empaques} <span className="text-xs font-medium">{(p.nombreEmpaque ?? "emp.").toLowerCase()}</span>{e.sueltas > 0 && <> + {cantidad(e.sueltas)} <span className="text-xs font-medium">und</span></>}</>
        : <>{cantidad(p.stock)} <span className="text-xs font-medium">{UNIDAD[p.unidad]}</span></>}
    </span>
  );
};
export const BotonEditar = ({ p }: { p: ProductoFicha }) => (
  <button type="button" title="Editar" aria-label={`Editar ${p.nombre}`} onClick={() => abrirProducto(p)} className="inline-flex size-10 cursor-pointer items-center justify-center rounded-xl text-stone-500 hover:bg-stone-100 hover:text-stone-900"><Icono nombre="editar" /></button>
);

// ---------------- Ficha del producto ----------------
type PestanaFicha = "detalles" | "compras" | "ventas" | "historial";
const SE_VENDE_POR: Record<VentaPorDefecto, string> = { PREGUNTAR: "Preguntar", UNIDAD: "Unidad suelta", EMPAQUE: "Empaque" };
const TIPO_MOV: Record<MovimientoProducto["tipo"], [string, string]> = {
  COMPRA: ["Compra", "bg-emerald-100 text-emerald-800"], INICIAL: ["Inicial", "bg-sky-100 text-sky-800"],
  VENTA: ["Venta", "bg-zinc-900 text-white"], AJUSTE: ["Ajuste", "bg-violet-100 text-violet-800"], MERMA: ["Merma", "bg-red-100 text-red-700"],
  TRASLADO: ["De bodega", "bg-sky-100 text-sky-800"]
};

export function abrirFicha(p: ProductoFicha) {
  abrirModal({ titulo: p.nombre, subtitulo: p.codigoBarras ? `Código ${p.codigoBarras}` : "Sin código de barras", ancho: "max-w-3xl", contenido: <FichaProducto p={p} /> });
}

function FichaProducto({ p }: { p: ProductoFicha }) {
  const [pestana, setPestana] = useState<PestanaFicha>("detalles");
  const movs = useQuery({ queryKey: ["movProducto", p.id], queryFn: () => api.movimientosProducto(p.id), enabled: pestana !== "detalles" });
  const lista = movs.data ?? [];
  const visibles = pestana === "compras" ? lista.filter((m) => m.tipo === "COMPRA" || m.tipo === "INICIAL" || m.tipo === "TRASLADO")
    : pestana === "ventas" ? lista.filter((m) => m.tipo === "VENTA" || (m.tipo === "AJUSTE" && m.ventaId))
    : lista;
  const n = p.unidadesPorEmpaque ?? 0;
  const empaque = p.permiteMenudeo && n >= 2;
  const nombreEmp = (p.nombreEmpaque ?? "Empaque");
  /** Cantidad en unidades → «2 cajetillas + 3 und» cuando el producto tiene empaque. */
  const cuanto = (u: number) => {
    const abs = Math.abs(u);
    if (!empaque || abs < n) return `${cantidad(abs)} ${UNIDAD[p.unidad]}`;
    const e = Math.floor(abs / n), r = Math.round((abs - e * n) * 1000) / 1000;
    return `${e} ${nombreEmp.toLowerCase()}${r > 0 ? ` + ${cantidad(r)} und` : ""}`;
  };
  const e = enEmpaques(p);

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center gap-2 text-sm">
        {p.precioLibre ? <span className="chip bg-stone-100 text-stone-700">Precio libre</span> : (
          <span className="chip bg-stone-100 text-stone-700">Se vende por: <strong className="ml-1">{empaque ? (p.ventaPorDefecto === "EMPAQUE" ? nombreEmp : SE_VENDE_POR[p.ventaPorDefecto]) : p.unidad === "LB" ? "Libra" : "Unidad"}</strong></span>
        )}
        {p.favorito && <span className="chip bg-amber-100 text-amber-800">★ Favorito</span>}
        {p.seEstaAcabando && <span className="chip bg-amber-100 font-bold text-amber-800">Se está acabando</span>}
      </div>

      <Segmentos opciones={[["detalles", "Detalles"], ["compras", "Compras"], ["ventas", "Ventas"], ["historial", "Historial"]]} valor={pestana} cambiar={setPestana} />

      {pestana === "detalles" ? (
        <div className="space-y-3">
          {!p.precioLibre && (
            <section className="rounded-2xl border border-stone-200 p-4">
              <h3 className="mb-3 text-sm font-bold text-stone-900">Existencias</h3>
              <div className="grid grid-cols-3 gap-3 text-center">
                {empaque ? <>
                  <Dato titulo={nombreEmp + "s"} valor={e ? String(e.empaques) : "0"} />
                  <Dato titulo="Sueltas" valor={e ? cantidad(e.sueltas) : cantidad(p.stock)} rojo={p.stock < 0} />
                </> : <>
                  <Dato titulo={p.unidad === "LB" ? "Libras" : "Unidades"} valor={cantidad(p.stock)} rojo={p.stock < 0} />
                  <span />
                </>}
                <Dato titulo="Avisar con" valor={`${cantidad(p.stockMinimo)} ${UNIDAD[p.unidad]}`} />
              </div>
              {empaque && <p className="mt-2 text-center text-xs text-stone-500">En total {cantidad(p.stock)} unidades ({n} por {nombreEmp.toLowerCase()})</p>}
            </section>
          )}
          {empaque && p.precioEmpaque != null && (
            <section className="rounded-2xl border border-stone-200 p-4">
              <h3 className="mb-3 text-sm font-bold text-stone-900">Por {nombreEmp.toLowerCase()} ({n} und)</h3>
              <div className="grid grid-cols-3 gap-3 text-center">
                <Dato titulo="Precio" valor={cop(p.precioEmpaque)} />
                <Dato titulo="Costo" valor={cop(p.costo * n)} />
                <Dato titulo="Ganancia" valor={pct(gananciaSobreCosto(p.precioEmpaque, p.costo * n))} rojo={(gananciaSobreCosto(p.precioEmpaque, p.costo * n) ?? 0) < 0} />
              </div>
            </section>
          )}
          {!p.precioLibre && (
            <section className="rounded-2xl border border-stone-200 p-4">
              <h3 className="mb-3 text-sm font-bold text-stone-900">{empaque ? "Por unidad suelta" : p.unidad === "LB" ? "Por libra" : "Por unidad"}</h3>
              <div className="grid grid-cols-3 gap-3 text-center">
                <Dato titulo="Precio" valor={cop(p.precioVenta)} />
                <Dato titulo="Costo" valor={cop(p.costo)} />
                <Dato titulo="Ganancia" valor={pct(gananciaSobreCosto(p.precioVenta, p.costo))} rojo={(gananciaSobreCosto(p.precioVenta, p.costo) ?? 0) < 0} />
              </div>
            </section>
          )}
        </div>
      ) : movs.isLoading ? <Cargando /> : visibles.length === 0 ? (
        <p className="py-8 text-center text-stone-500">{pestana === "compras" ? "Todavía no hay compras de este producto." : pestana === "ventas" ? "Todavía no se ha vendido." : "Sin movimientos."}</p>
      ) : (
        <ul className="max-h-96 divide-y divide-stone-200 overflow-y-auto">
          {visibles.map((m) => {
            const [etiqueta, color] = m.tipo === "AJUSTE" && m.ventaId ? ["Anulación", "bg-violet-100 text-violet-800"] : TIPO_MOV[m.tipo];
            const total = m.costoTotalCompra ?? (m.costoUnitario != null ? Math.round(m.costoUnitario * m.cantidad) : null);
            return (
              <li key={m.id} className="flex items-center justify-between gap-3 py-2.5">
                <div className="min-w-0">
                  <span className={`chip ${color}`}>{etiqueta}</span>
                  <p className="mt-1 text-sm text-stone-700">
                    {fechaHora(m.fecha)}{m.usuario ? ` · ${m.usuario}` : ""}{m.proveedor ? ` · ${m.proveedor}` : ""}
                  </p>
                  {m.nota && <p className="truncate text-xs text-stone-400">{m.nota}</p>}
                </div>
                <div className="shrink-0 text-right">
                  <p className={`font-bold tabular-nums ${m.cantidad < 0 ? "text-stone-900" : "text-emerald-700"}`}>{m.cantidad < 0 ? "−" : "+"}{cuanto(m.cantidad)}</p>
                  {(m.tipo === "COMPRA" || m.tipo === "INICIAL") && total != null && <p className="text-xs text-stone-500 tabular-nums">{cop(total)} · {cop(m.costoUnitario ?? 0)} c/u</p>}
                  {m.ventaId && <button type="button" onClick={async () => { try { abrirRecibo(await api.venta(m.ventaId!)); } catch { avisar("No se pudo abrir el recibo", "error"); } }} className="cursor-pointer text-xs font-semibold text-emerald-700 hover:underline">Ver recibo</button>}
                </div>
              </li>
            );
          })}
        </ul>
      )}

      <div className="flex flex-wrap gap-2 border-t border-stone-200 pt-3">
        <button type="button" onClick={() => abrirProducto(p)} className="boton-secundario flex-1">Editar</button>
        {!p.precioLibre && <button type="button" onClick={() => abrirEntrada(p.proveedorId, [{ productoId: p.id, cantidad: "", costoUnitario: String(empaque ? p.costo * n : p.costo), porEmpaque: empaque }])} className="boton-secundario flex-1">Entrada de mercancía</button>}
        <button type="button" onClick={cerrarModal} className="boton-primario flex-1">Cerrar</button>
      </div>
    </div>
  );
}

const pct = (g: number | null) => (g === null ? "—" : `${g} %`);
const Dato = ({ titulo, valor, rojo = false }: { titulo: string; valor: string; rojo?: boolean }) => (
  <div><p className="text-xs text-stone-500">{titulo}</p><p className={`text-lg font-bold tabular-nums ${rojo ? "text-red-600" : "text-stone-900"}`}>{valor}</p></div>
);

// ---------------- Producto ----------------
type OpcionesProducto = {
  /** Código que se escaneó y no existe: el producto nuevo lo trae puesto. */
  codigo?: string;
  /** Al crear desde la caja: se suma al ticket de una vez. */
  alCrear?: (p: Producto) => void;
};

export function abrirProducto(p: ProductoFicha | null, op: OpcionesProducto = {}) {
  abrirModal({
    titulo: p ? "Editar producto" : "Crear nuevo producto",
    subtitulo: p ? "Cambiar el precio no afecta ventas pasadas: el precio y el costo se copian en cada venta"
      : op.codigo ? `El código ${op.codigo} no está registrado. Llene los datos y quedará guardado.` : "El stock entra con una entrada de mercancía",
    contenido: <FormProducto p={p} op={op} />
  });
}

/** Borrado lógico: el producto desaparece de caja, inventario y bodega; las ventas pasadas se conservan. */
export function confirmarEliminar(p: { id: string; nombre: string }) {
  abrirModal({ titulo: "Eliminar producto", ancho: "max-w-md", contenido: <ConfirmarEliminar p={p} /> });
}

function ConfirmarEliminar({ p }: { p: { id: string; nombre: string } }) {
  const enTienda = useCatalogo().mapa.get(p.id)?.stock ?? 0;
  const enBodega = useBodega().data?.find((b) => b.productoId === p.id)?.stockBodega ?? 0;
  const eliminar = useAccion(() => api.eliminarProducto(p.id), { ok: () => { cerrarModal(); avisar(`«${p.nombre}» eliminado`); } });
  return (
    <div className="space-y-4">
      <p>¿Eliminar <strong>{p.nombre}</strong>? Dejará de aparecer en la caja, el inventario y la bodega. Las ventas anteriores no cambian.</p>
      {(enTienda > 0 || enBodega > 0) && (
        <p className="rounded-xl border border-amber-200 bg-amber-50 p-3 text-sm text-amber-900">
          Todavía tiene existencias: {cantidad(enTienda)} en tienda y {cantidad(enBodega)} en bodega. Esas existencias dejarán de contarse.
        </p>
      )}
      <div className="flex gap-3"><button type="button" onClick={cerrarModal} className="boton-secundario flex-1">Cancelar</button>
        <button type="button" disabled={eliminar.isPending} onClick={() => eliminar.mutate(undefined)} className="boton-peligro flex-1">Eliminar</button></div>
    </div>
  );
}

function FormProducto({ p, op = {} }: { p: ProductoFicha | null; op?: OpcionesProducto }) {
  const proveedores = useProveedores().data ?? [];
  const categorias = useCategorias().data ?? [];
  const [f, setF] = useState({
    categoriaId: p?.categoriaId ?? "",
    nombre: p?.nombre ?? "", alias: p?.alias ?? "", precioLibre: p?.precioLibre ?? false, unidad: p?.unidad ?? "UND",
    proveedorId: p?.proveedorId ?? "", precioVenta: String(p?.precioVenta ?? ""), costo: String(p?.costo ?? 0),
    stockMinimo: String(p?.stockMinimo ?? 5), favorito: p?.favorito ?? false, codigoBarras: p?.codigoBarras ?? op.codigo ?? "",
    permiteMenudeo: p?.permiteMenudeo ?? false, nombreEmpaque: p?.nombreEmpaque ?? "Cartón",
    unidadesPorEmpaque: String(p?.unidadesPorEmpaque ?? 12), precioEmpaque: String(p?.precioEmpaque ?? ""),
    ventaPorDefecto: (p?.ventaPorDefecto ?? "PREGUNTAR") as VentaPorDefecto
  });
  // El precio se rellena solo con costo + 30 % mientras el tendero no lo escriba a mano. Un producto que ya existe conserva su precio.
  const [precioManual, setPrecioManual] = useState(!!p);
  const costoNum = Math.max(0, Math.round(Number(f.costo) || 0));
  const sugeridoCosto = costoNum > 0 ? precioSugerido(costoNum) : null;
  const ganancia = costoNum > 0 && Number(f.precioVenta) > 0 ? gananciaSobreCosto(Number(f.precioVenta), costoNum) : null;
  const cambiarCosto = (costo: string) => {
    const c = Math.max(0, Math.round(Number(costo) || 0));
    setF({ ...f, costo, precioVenta: precioManual ? f.precioVenta : c > 0 ? String(precioSugerido(c)) : "" });
  };
  const menudeo = f.permiteMenudeo && !f.precioLibre && f.unidad === "UND";
  const unidadesEmp = Math.max(0, Math.floor(Number(f.unidadesPorEmpaque) || 0));
  const sugerido = unidadesEmp >= 2 && Number(f.precioEmpaque) > 0 ? Math.ceil(Number(f.precioEmpaque) / unidadesEmp / 50) * 50 : null;
  const bloqueaLibre = !!p && !p.precioLibre && p.stock !== 0;
  const guardar = useAccion((nuevo: boolean) => {
    const req = {
      id: p?.id ?? uuid(), nombre: f.nombre.trim(), alias: f.alias.trim() || null, categoriaId: f.categoriaId || null,
      proveedorId: f.precioLibre ? null : f.proveedorId || null, precioLibre: f.precioLibre,
      unidad: (f.precioLibre ? "UND" : f.unidad) as ProductoFicha["unidad"],
      precioVenta: f.precioLibre ? 0 : Math.round(Number(f.precioVenta) || 0), costo: f.precioLibre ? 0 : Math.round(Number(f.costo) || 0),
      stockMinimo: f.precioLibre ? 0 : Number(f.stockMinimo) || 0, favorito: f.favorito,
      codigoBarras: f.codigoBarras.trim() || null, permiteMenudeo: menudeo,
      nombreEmpaque: menudeo ? f.nombreEmpaque.trim() : null, unidadesPorEmpaque: menudeo ? unidadesEmp : null,
      precioEmpaque: menudeo ? Math.round(Number(f.precioEmpaque) || 0) : null,
      ventaPorDefecto: menudeo ? f.ventaPorDefecto : "PREGUNTAR" as VentaPorDefecto
    };
    return nuevo ? api.crearProducto(req) : api.editarProducto(req);
  }, { ok: (r, nuevo) => {
    cerrarModal(); avisar(`«${r.nombre}» guardado`);
    if (nuevo && op.alCrear) { setTimeout(() => op.alCrear!(r), 50); return; }
    if (nuevo && !r.precioLibre) setTimeout(() => avisar("Registre una entrada de mercancía para cargarle stock"), 400);
  } });

  return (
    <form onSubmit={(e) => { e.preventDefault(); guardar.mutate(!p); }} className="space-y-4">
      <div><label className="etiqueta" htmlFor="pf-n">Nombre *</label><input id="pf-n" required maxLength={120} className="campo" placeholder="Ej: Arroz Diana 500 g" value={f.nombre} onChange={(e) => setF({ ...f, nombre: e.target.value })} /></div>
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
        <div><label className="etiqueta" htmlFor="pf-a">Alias (como lo pide el barrio)</label><input id="pf-a" maxLength={200} className="campo" placeholder="Ej: pola, cerveza" value={f.alias} onChange={(e) => setF({ ...f, alias: e.target.value })} /></div>
        <div><label className="etiqueta" htmlFor="pf-cb">Código de barras</label><input id="pf-cb" maxLength={60} className="campo tabular-nums" placeholder="Escanee o escriba" value={f.codigoBarras}
          onKeyDown={(e) => { if (e.key === "Enter") e.preventDefault(); /* el lector manda Enter: que no guarde el formulario */ }}
          onChange={(e) => setF({ ...f, codigoBarras: e.target.value })} /></div>
      </div>
      <label className="flex min-h-11 cursor-pointer items-start gap-2.5 rounded-xl border border-stone-200 p-3">
        <input type="checkbox" className="mt-0.5 size-5 accent-zinc-900" checked={f.precioLibre} disabled={bloqueaLibre} onChange={(e) => setF({ ...f, precioLibre: e.target.checked })} />
        <span className="text-sm"><span className="font-medium">Precio libre</span> <span className="text-stone-500">(como «Varios»: el precio se escribe al vender y no lleva inventario)</span>
          {bloqueaLibre && <span className="mt-0.5 block text-xs text-amber-700">No disponible: tiene {cantidad(p!.stock)} en inventario.</span>}</span>
      </label>
      {!f.precioLibre && (
        <div className="space-y-4">
          {categorias.length > 0 && (
            <div><label className="etiqueta" htmlFor="pf-cat">Categoría</label>
              <select id="pf-cat" className="campo" value={f.categoriaId} onChange={(e) => setF({ ...f, categoriaId: e.target.value })}>
                <option value="">Sin categoría</option>
                {categorias.map((c) => <option key={c.id} value={c.id}>{c.nombre}</option>)}
              </select></div>
          )}
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div><label className="etiqueta" htmlFor="pf-u">Se vende por</label>
              <select id="pf-u" className="campo" value={f.unidad} onChange={(e) => setF({ ...f, unidad: e.target.value as ProductoFicha["unidad"] })}><option value="UND">Unidad</option><option value="LB">Libra</option></select></div>
            <div><label className="etiqueta" htmlFor="pf-p">Proveedor</label>
              <select id="pf-p" className="campo" value={f.proveedorId} onChange={(e) => setF({ ...f, proveedorId: e.target.value })}>
                <option value="">Sin proveedor</option>
                {proveedores.filter((x) => x.activo || x.id === f.proveedorId).map((x) => <option key={x.id} value={x.id}>{x.nombre}</option>)}
              </select></div>
          </div>
          <div className="grid grid-cols-3 gap-3">
            <div><label className="etiqueta" htmlFor="pf-c">Costo (lo que paga al proveedor)</label><input id="pf-c" type="number" min={0} step={1} className="campo tabular-nums" value={f.costo} onChange={(e) => cambiarCosto(e.target.value)} /></div>
            <div><label className="etiqueta" htmlFor="pf-pv">{menudeo ? "Precio por unidad suelta *" : "Precio de venta *"}</label><input id="pf-pv" type="number" min={0} step={1} required className="campo tabular-nums" value={f.precioVenta} onChange={(e) => { setPrecioManual(true); setF({ ...f, precioVenta: e.target.value }); }} /></div>
            <div><label className="etiqueta" htmlFor="pf-m">Avisar con</label><input id="pf-m" type="number" min={0} step="any" className="campo tabular-nums" value={f.stockMinimo} onChange={(e) => setF({ ...f, stockMinimo: e.target.value })} /></div>
          </div>
          {sugeridoCosto !== null && (
            <div className="flex flex-wrap items-center justify-between gap-x-4 gap-y-1 rounded-xl bg-stone-100 p-3 text-sm">
              <p>Costo <strong className="tabular-nums">{cop(costoNum)}</strong> + {GANANCIA_SUGERIDA_PCT} % = precio sugerido <strong className="tabular-nums">{cop(sugeridoCosto)}</strong></p>
              {Number(f.precioVenta) === sugeridoCosto
                ? <span className="text-xs font-semibold text-emerald-700">Usando el sugerido</span>
                : <button type="button" onClick={() => { setPrecioManual(false); setF({ ...f, precioVenta: String(sugeridoCosto) }); }} className="cursor-pointer text-xs font-semibold text-zinc-900 underline">Usar sugerido</button>}
              {ganancia !== null && <p className={`w-full text-xs ${ganancia < 0 ? "font-semibold text-red-600" : "text-stone-500"}`}>Con el precio de venta actual gana {cop(Number(f.precioVenta) - costoNum)} por unidad ({ganancia} % sobre el costo).</p>}
            </div>
          )}
          {f.unidad === "UND" && (
            <div className="space-y-3 rounded-xl border border-stone-200 p-3">
              <label className="flex cursor-pointer items-start gap-2.5">
                <input type="checkbox" className="mt-0.5 size-5 accent-zinc-900" checked={f.permiteMenudeo} onChange={(e) => setF({ ...f, permiteMenudeo: e.target.checked })} />
                <span className="text-sm"><span className="font-medium">Habilitar venta por empaque y menudeo</span> <span className="text-stone-500">(huevos por cubeta o sueltos, pastillas por blíster o sueltas…)</span></span>
              </label>
              {menudeo && (
                <>
                  <div className="grid grid-cols-3 gap-3">
                    <div><label className="etiqueta" htmlFor="pf-en">Empaque *</label>
                      <input id="pf-en" required list="pf-empaques" maxLength={30} className="campo" value={f.nombreEmpaque} onChange={(e) => setF({ ...f, nombreEmpaque: e.target.value })} />
                      <datalist id="pf-empaques">{["Cartón", "Caja", "Blíster", "Cubeta", "Paca", "Bolsa"].map((x) => <option key={x} value={x} />)}</datalist></div>
                    <div><label className="etiqueta" htmlFor="pf-eu">Unidades que trae *</label>
                      <input id="pf-eu" type="number" required min={2} step={1} className="campo tabular-nums" value={f.unidadesPorEmpaque} onChange={(e) => setF({ ...f, unidadesPorEmpaque: e.target.value })} /></div>
                    <div><label className="etiqueta" htmlFor="pf-ep">Precio del empaque *</label>
                      <input id="pf-ep" type="number" required min={1} step={1} className="campo tabular-nums" value={f.precioEmpaque} onChange={(e) => setF({ ...f, precioEmpaque: e.target.value })} /></div>
                  </div>
                  {sugerido !== null && (
                    <p className="text-xs text-stone-500">Sugerido por unidad suelta (empaque ÷ unidades, redondeado a $50): <strong className="tabular-nums">{cop(sugerido)}</strong>
                      {Number(f.precioVenta) !== sugerido && <button type="button" onClick={() => setF({ ...f, precioVenta: String(sugerido) })} className="ml-2 cursor-pointer font-semibold text-zinc-900 underline">Usar</button>}</p>
                  )}
                  <div>
                    <span className="etiqueta">En la caja se vende por</span>
                    <div className="grid grid-cols-3 gap-2">
                      {([["EMPAQUE", f.nombreEmpaque || "Empaque"], ["UNIDAD", "Unidad suelta"], ["PREGUNTAR", "Preguntar"]] as [VentaPorDefecto, string][]).map(([v, t]) => (
                        <button key={v} type="button" onClick={() => setF({ ...f, ventaPorDefecto: v })} className={`min-h-10 cursor-pointer rounded-xl border text-sm font-semibold ${f.ventaPorDefecto === v ? "border-zinc-900 bg-zinc-900 text-white" : "border-stone-300 bg-white text-stone-700"}`}>{t}</button>
                      ))}
                    </div>
                    <p className="mt-1 text-xs text-stone-500">Al tocarlo o escanearlo: {f.ventaPorDefecto === "PREGUNTAR" ? "pregunta si va suelto o completo" : f.ventaPorDefecto === "EMPAQUE" ? `suma ${f.nombreEmpaque.toLowerCase() || "el empaque"} completo` : "suma una unidad suelta"}. En el ticket hay un botón para sumarlo de la otra forma.</p>
                  </div>
                  <p className="text-xs text-stone-500">El stock y el costo van por unidad. En la caja se elige si lleva sueltas o {f.nombreEmpaque.toLowerCase() || "el empaque"} completo.</p>
                </>
              )}
            </div>
          )}
        </div>
      )}
      <label className="flex min-h-11 cursor-pointer items-center gap-2.5 rounded-xl border border-stone-200 p-3">
        <input type="checkbox" className="size-5 accent-zinc-900" checked={f.favorito} onChange={(e) => setF({ ...f, favorito: e.target.checked })} /><span className="text-sm font-medium">Favorito (aparece arriba en la caja)</span>
      </label>
      <div className="flex gap-3 pt-2">
        {p && <button type="button" onClick={() => confirmarEliminar(p)} className="cursor-pointer rounded-xl px-3 text-sm font-semibold text-red-700 hover:bg-red-50">Eliminar</button>}
        <button type="button" onClick={cerrarModal} className="boton-secundario flex-1">Cancelar</button><button type="submit" disabled={guardar.isPending} className="boton-primario flex-1">Guardar</button></div>
    </form>
  );
}

// ---------------- Entrada de mercancía ----------------
