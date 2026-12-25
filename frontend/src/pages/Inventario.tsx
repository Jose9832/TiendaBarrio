import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { api } from "../api/api";
import type { Producto, ProductoFicha } from "../api/types";
import { cantidad, cop, fechaHora, GANANCIA_SUGERIDA_PCT, gananciaSobreCosto, normalizar, precioSugerido } from "../lib/format";
import { useLectorCodigo } from "../lib/lector";
import { useCatalogo, useCategorias, useFichas, useProveedores } from "../lib/queries";
import { useEsDueno } from "../store/sesion";
import { Cargando, Segmentos, Vacio } from "../ui/Comunes";
import { abrirImportar } from "./Importar";
import { BotonEditar, Precio, Stock, abrirFicha, abrirProducto } from "./inventario/Producto";
import { abrirEntrada } from "./inventario/Entrada";
import { Pedido, Proveedores } from "./inventario/Proveedores";
// Lo usan la caja y la bodega.
export { abrirProducto, confirmarEliminar } from "./inventario/Producto";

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
  const [categoria, setCategoria] = useState("");
  const { productos, isLoading } = useCatalogo();
  const categorias = useCategorias().data ?? [];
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
    .filter((p) => filtro !== "acaban" || p.seEstaAcabando)
    .filter((p) => !categoria || (categoria === "sin" ? !p.categoriaId : p.categoriaId === categoria));
  const opciones: [Filtro, string][] = [["todos", "Todos"], ["acaban", `Se acaban (${productos.filter((p) => p.seEstaAcabando).length})`], ...(dueno ? [["sinmov", `Sin movimiento (${sinMov.length})`] as [Filtro, string]] : [])];

  if (isLoading) return <Cargando />;
  return (
    <div className="space-y-3">
      <div className="flex flex-col gap-3 md:flex-row md:items-center">
        <input type="search" aria-label="Buscar producto" className="campo h-12 flex-1 rounded-2xl text-base" placeholder="Buscar por nombre o alias, o escanee un código…" value={buscar} onChange={(e) => setBuscar(e.target.value)} />
        {categorias.length > 0 && (
          <select aria-label="Categoría" className="campo h-12 rounded-2xl md:w-52" value={categoria} onChange={(e) => setCategoria(e.target.value)}>
            <option value="">Todas las categorías</option>
            {categorias.map((c) => <option key={c.id} value={c.id}>{c.nombre}</option>)}
            <option value="sin">Sin categoría</option>
          </select>
        )}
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

