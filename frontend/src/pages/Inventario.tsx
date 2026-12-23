import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { api } from "../api/api";
import type { MovimientoProducto, Producto, ProductoFicha, Proveedor, VentaPorDefecto } from "../api/types";
import { cantidad, cop, fechaHora, GANANCIA_SUGERIDA_PCT, gananciaSobreCosto, normalizar, precioSugerido, UNIDAD, uuid } from "../lib/format";
import { useLectorCodigo } from "../lib/lector";
import { useAccion, useBodega, useCatalogo, useFichas, useProveedores } from "../lib/queries";
import { useEsDueno } from "../store/sesion";
import { abrirModal, avisar, cerrarModal } from "../store/ui";
import { Cargando, Segmentos, Vacio } from "../ui/Comunes";
import { Icono } from "../ui/Icono";
import { abrirImportar } from "./Importar";
import { ElegirProducto } from "../ui/ElegirProducto";
import { abrirRecibo } from "./Recibo";
import { enEmpaques } from "../lib/venta";

type Sub = "productos" | "pedido" | "proveedores";
type Filtro = "todos" | "acaban" | "sinmov";
const DIAS_SIN_MOV = 30;

export default function Inventario() {
  const dueno = useEsDueno();
  const [sub, setSub] = useState<Sub>("productos");
  const { productos } = useCatalogo();
  const fichas = useFichas().data;
  const acaban = productos.filter((p) => p.seEstaAcabando);
  const valor = (fichas ?? []).filter((p) => !p.precioLibre).reduce((s, p) => s + Math.max(0, p.stock) * p.costo, 0);
  const subs: [Sub, string][] = [["productos", "Productos"], ["pedido", `Pedido sugerido${acaban.length ? ` (${acaban.length})` : ""}`], ["proveedores", "Proveedores"]];

  return (
    <div className="space-y-4">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold text-stone-900">Inventario</h1>
          <p className="text-sm text-stone-500">{productos.length} productos{dueno ? ` · Mercancía a costo: ${cop(valor)}` : " · Solo consulta (el dueño cambia precios y registra entradas)"}</p>
        </div>
        {dueno && (
          <div className="grid grid-cols-1 gap-2 sm:flex">
            <button type="button" onClick={abrirImportar} className="boton-secundario">Importar desde Excel/CSV</button>
            <button type="button" onClick={() => abrirEntrada()} className="boton-secundario">Entrada de mercancía</button>
            <button type="button" onClick={() => abrirProducto(null)} className="boton-primario">Nuevo producto</button>
          </div>
        )}
      </div>

      {acaban.length > 0 && (
        <button type="button" onClick={() => setSub(dueno ? "pedido" : "productos")} className="flex w-full cursor-pointer items-center gap-3 rounded-2xl border border-amber-200 bg-amber-50 p-4 text-left text-amber-900 hover:bg-amber-100">
          <strong className="shrink-0">{acaban.length === 1 ? "1 producto se está acabando" : `${acaban.length} productos se están acabando`}:</strong>
          <span className="truncate">{acaban.slice(0, 4).map((p) => p.nombre).join(", ")}{acaban.length > 4 ? "…" : ""}</span>
        </button>
      )}

      {dueno && (
        <div className="flex gap-1 overflow-x-auto border-b border-stone-300">
          {subs.map(([id, t]) => <button key={id} type="button" onClick={() => setSub(id)} className={`-mb-px cursor-pointer border-b-2 px-4 py-2.5 font-semibold whitespace-nowrap ${sub === id ? "border-zinc-900 text-zinc-900" : "border-transparent text-stone-500 hover:text-stone-800"}`}>{t}</button>)}
        </div>
      )}

      {sub === "pedido" && dueno ? <Pedido /> : sub === "proveedores" && dueno ? <Proveedores /> : <Productos />}
    </div>
  );
}

function Productos() {
  const dueno = useEsDueno();
  const [buscar, setBuscar] = useState("");
  const [filtro, setFiltro] = useState<Filtro>("todos");
  const { productos, isLoading } = useCatalogo();
  const fichas = useFichas().data;
  const proveedores = useProveedores().data ?? [];
  const sinMov = useQuery({ queryKey: ["sinMovimiento"], queryFn: () => api.sinMovimiento(DIAS_SIN_MOV), enabled: dueno }).data ?? [];
  // Pistola lectora: el dueño abre el producto del código (o crea uno nuevo con ese código); el cajero lo busca.
  useLectorCodigo((codigo) => {
    setBuscar("");
    const hallado = (fichas ?? []).find((p) => p.codigoBarras === codigo);
    if (!dueno) { setBuscar(codigo); return; }
    if (hallado) abrirProducto(hallado);
    else abrirProducto(null, { codigo });
  });
  const t = normalizar(buscar);
  const filas: (Producto & Partial<ProductoFicha>)[] = (dueno && fichas ? fichas : productos)
    .filter((p) => !t || normalizar(p.nombre).includes(t) || normalizar(p.alias).includes(t) || p.codigoBarras === buscar.trim())
    .filter((p) => filtro !== "acaban" || p.seEstaAcabando);
  const opciones: [Filtro, string][] = [["todos", "Todos"], ["acaban", `Se acaban (${productos.filter((p) => p.seEstaAcabando).length})`], ...(dueno ? [["sinmov", `Sin movimiento (${sinMov.length})`] as [Filtro, string]] : [])];

  if (isLoading) return <Cargando />;
  return (
    <div className="space-y-3">
      <div className="flex flex-col gap-3 md:flex-row md:items-center">
        <input type="search" aria-label="Buscar producto" className="campo h-12 flex-1 rounded-2xl text-base" placeholder="Buscar por nombre o alias, o escanee un código…" value={buscar} onChange={(e) => setBuscar(e.target.value)} />
        <Segmentos opciones={opciones} valor={filtro} cambiar={setFiltro} />
      </div>

      {filtro === "sinmov" ? (
        sinMov.length === 0 ? <Vacio titulo={`Todo se ha vendido en los últimos ${DIAS_SIN_MOV} días`} /> : (
          <div className="tarjeta overflow-hidden">
            <p className="px-4 pt-4 text-xs text-stone-500">Productos con stock que no se venden hace {DIAS_SIN_MOV} días o más. «Plata quieta» = stock × costo.</p>
            <table className="mt-2 w-full text-left">
              <thead className="border-b border-stone-200 bg-stone-50 text-xs font-semibold text-stone-500 uppercase"><tr><th className="px-4 py-3">Producto</th><th className="px-4 py-3 text-right">Hay</th><th className="px-4 py-3">Última venta</th><th className="px-4 py-3 text-right">Plata quieta</th></tr></thead>
              <tbody className="divide-y divide-stone-100">
                {sinMov.filter((x) => !t || normalizar(x.nombre).includes(t)).map((x) => (
                  <tr key={x.productoId}><td className="px-4 py-2.5 font-semibold">{x.nombre}</td><td className="px-4 py-2.5 text-right tabular-nums">{cantidad(x.stock)}</td><td className="px-4 py-2.5 text-sm text-stone-600">{x.ultimaVenta ? fechaHora(x.ultimaVenta) : "Nunca"}</td><td className="px-4 py-2.5 text-right font-bold tabular-nums">{cop(x.costoInmovilizado)}</td></tr>
                ))}
              </tbody>
            </table>
          </div>
        )
      ) : filas.length === 0 ? <Vacio titulo="No hay productos en este filtro" /> : (
        <>
          <div className="tarjeta hidden overflow-hidden md:block">
            <table className="w-full text-left">
              <thead className="border-b border-stone-200 bg-stone-50 text-xs font-semibold tracking-wide text-stone-500 uppercase">
                <tr><th className="px-4 py-3">Producto</th>{dueno && <th className="px-4 py-3">Proveedor</th>}<th className="px-4 py-3 text-right">Precio</th>
                  {dueno && <><th className="px-4 py-3 text-right">Costo</th><th className="px-4 py-3 text-right" title={`Costo + ${GANANCIA_SUGERIDA_PCT} %`}>Sugerido</th><th className="px-4 py-3 text-right" title="Ganancia sobre el costo">Ganancia</th></>}
                  <th className="px-4 py-3 text-right">Hay</th>{dueno && <th className="px-4 py-3" />}</tr>
              </thead>
              <tbody className="divide-y divide-stone-100">
                {filas.map((p) => (
                  <tr key={p.id} className="hover:bg-stone-50">
                    <td className="px-4 py-2"><p className="font-semibold">{dueno ? <button type="button" onClick={() => abrirFicha(p as ProductoFicha)} className="cursor-pointer text-left hover:underline">{p.nombre}</button> : p.nombre} {p.favorito && <span className="text-amber-500" title="Favorito">★</span>}</p>{p.alias && <p className="text-xs text-stone-400">{p.alias}</p>}</td>
                    {dueno && <td className="px-4 py-2 text-sm text-stone-600">{proveedores.find((x) => x.id === p.proveedorId)?.nombre ?? "—"}</td>}
                    <td className="px-4 py-2 text-right font-semibold tabular-nums"><Precio p={p} /></td>
                    {dueno && <>
                      <td className="px-4 py-2 text-right text-stone-600 tabular-nums">{p.precioLibre ? "—" : cop(p.costo)}</td>
                      <td className={`px-4 py-2 text-right text-sm tabular-nums ${!p.precioLibre && (p.costo ?? 0) > 0 && p.precioVenta < precioSugerido(p.costo ?? 0) ? "font-semibold text-amber-700" : "text-stone-600"}`}
                        title={!p.precioLibre && (p.costo ?? 0) > 0 && p.precioVenta < precioSugerido(p.costo ?? 0) ? "El precio actual está por debajo del sugerido" : undefined}>{p.precioLibre || !p.costo ? "—" : cop(precioSugerido(p.costo))}</td>
                      <td className={`px-4 py-2 text-right text-sm tabular-nums ${(gananciaSobreCosto(p.precioVenta, p.costo ?? 0) ?? 0) < 0 ? "font-bold text-red-600" : "text-stone-600"}`}>{p.precioLibre || !p.costo ? "—" : `${gananciaSobreCosto(p.precioVenta, p.costo)} %`}</td>
                    </>}
                    <td className="px-4 py-2 text-right"><Stock p={p} /></td>
                    {dueno && <td className="px-2 py-1 text-right"><BotonEditar p={p as ProductoFicha} /></td>}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <ul className="space-y-2 md:hidden">
            {filas.map((p) => (
              <li key={p.id} className="flex items-center justify-between gap-3 rounded-2xl border border-stone-200 bg-white p-4">
                <div className="min-w-0"><p className="font-semibold">{dueno ? <button type="button" onClick={() => abrirFicha(p as ProductoFicha)} className="cursor-pointer text-left hover:underline">{p.nombre}</button> : p.nombre}</p><p className="text-sm text-stone-500"><Precio p={p} />{dueno && !p.precioLibre ? ` · costo ${cop(p.costo)}${p.costo ? ` · sugerido ${cop(precioSugerido(p.costo))}` : ""}` : ""}</p></div>
                <div className="flex items-center gap-1"><Stock p={p} />{dueno && <BotonEditar p={p as ProductoFicha} />}</div>
              </li>
            ))}
          </ul>
        </>
      )}
    </div>
  );
}

const Precio = ({ p }: { p: Producto }) => p.precioLibre ? <span className="font-normal text-stone-500">Libre</span> : <>{cop(p.precioVenta)}{p.unidad === "LB" && <span className="text-xs font-normal text-stone-500">/lb</span>}
  {p.permiteMenudeo && p.precioEmpaque != null && <span className="block text-xs font-normal text-stone-500">{p.nombreEmpaque} x{p.unidadesPorEmpaque}: {cop(p.precioEmpaque)}</span>}</>;
const Stock = ({ p }: { p: Producto }) => {
  if (p.precioLibre) return <span className="text-xs font-semibold text-stone-400">no lleva</span>;
  const e = enEmpaques(p);
  return (
    <span className={`inline-block rounded-lg px-2 py-0.5 text-right font-bold tabular-nums ${p.stock <= 0 ? "bg-red-100 text-red-700" : p.seEstaAcabando ? "bg-amber-100 text-amber-800" : "text-stone-900"}`}>
      {e ? <>{e.empaques} <span className="text-xs font-medium">{(p.nombreEmpaque ?? "emp.").toLowerCase()}</span>{e.sueltas > 0 && <> + {cantidad(e.sueltas)} <span className="text-xs font-medium">und</span></>}</>
        : <>{cantidad(p.stock)} <span className="text-xs font-medium">{UNIDAD[p.unidad]}</span></>}
    </span>
  );
};
const BotonEditar = ({ p }: { p: ProductoFicha }) => (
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

function abrirFicha(p: ProductoFicha) {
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
  const [f, setF] = useState({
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
      id: p?.id ?? uuid(), nombre: f.nombre.trim(), alias: f.alias.trim() || null, categoriaId: p?.categoriaId ?? null,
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
type ItemEntrada = { productoId: string; cantidad: string; costoUnitario: string; porEmpaque?: boolean };
function abrirEntrada(proveedorId: string | null = null, items: ItemEntrada[] = []) {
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
  function agregar(pid: string) {
    const p = conStock.find((x) => x.id === pid);
    if (!p) return;
    setItems((actual) => actual.some((x) => x.productoId === p.id)
      ? actual.map((x) => (x.productoId === p.id ? { ...x, cantidad: String((Number(x.cantidad) || 0) + 1) } : x))
      : [...actual, { productoId: p.id, cantidad: "1", costoUnitario: String(p.costo), porEmpaque: false }]);
    avisar(`+1 ${p.nombre}`);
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
function Pedido() {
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
function Proveedores() {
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
