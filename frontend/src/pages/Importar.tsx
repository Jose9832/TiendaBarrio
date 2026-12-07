import { useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { api } from "../api/api";
import { ApiError } from "../api/client";
import type { FilaImportacion, ImportacionResponse } from "../api/types";
import { cop, uuid } from "../lib/format";
import { aFilas, CAMPOS, type Campo, type CeldaCatalogo, descargarPlantilla, detectar, leerArchivo, type Mapeo } from "../lib/importar";
import { abrirModal, cerrarModal } from "../store/ui";
import { Icono } from "../ui/Icono";

/** El backend acepta hasta 5.000 filas por envío: los archivos más grandes se mandan en partes. */
const POR_ENVIO = 2000;

export function abrirImportar() {
  abrirModal({
    titulo: "Importar desde Excel/CSV",
    subtitulo: "Crea los productos nuevos y actualiza el precio de los que ya existen, sin digitarlos uno por uno",
    ancho: "max-w-4xl",
    contenido: <Importar />
  });
}

type Paso = 1 | 2 | 3;

function Importar() {
  const [paso, setPaso] = useState<Paso>(1);
  const [archivo, setArchivo] = useState("");
  const [filas, setFilas] = useState<CeldaCatalogo[][]>([]);
  const [encabezado, setEncabezado] = useState(0);
  const [mapeo, setMapeo] = useState<Mapeo | null>(null);
  const [error, setError] = useState("");
  const [leyendo, setLeyendo] = useState(false);
  const [resultado, setResultado] = useState<ImportacionResponse | null>(null);

  async function elegir(f: File | undefined) {
    if (!f) return;
    setError(""); setLeyendo(true);
    try {
      const datos = await leerArchivo(f);
      if (datos.length < 2) throw new Error("El archivo no tiene filas de productos");
      const d = detectar(datos);
      setArchivo(f.name); setFilas(datos); setEncabezado(d.encabezado); setMapeo(d.mapeo); setPaso(2);
    } catch (e) {
      setError(e instanceof Error ? e.message : "No se pudo leer el archivo");
    } finally { setLeyendo(false); }
  }

  return (
    <div className="space-y-4">
      <ol className="flex gap-2 text-xs font-semibold">
        {["Subir archivo", "Revisar columnas", "Resultado"].map((t, i) => (
          <li key={t} className={`flex-1 rounded-xl px-3 py-2 ${paso === i + 1 ? "bg-zinc-900 text-white" : paso > i + 1 ? "bg-emerald-100 text-emerald-800" : "bg-stone-100 text-stone-500"}`}>{i + 1}. {t}</li>
        ))}
      </ol>
      {paso === 1 && <PasoSubir elegir={elegir} leyendo={leyendo} error={error} />}
      {paso === 2 && mapeo && <PasoMapeo archivo={archivo} filas={filas} encabezado={encabezado} mapeo={mapeo} setMapeo={setMapeo}
        volver={() => setPaso(1)} terminar={(r) => { setResultado(r); setPaso(3); }} />}
      {paso === 3 && resultado && <PasoResultado r={resultado} />}
    </div>
  );
}

function PasoSubir({ elegir, leyendo, error }: { elegir: (f: File | undefined) => void; leyendo: boolean; error: string }) {
  return (
    <div className="space-y-4">
      <label className="flex cursor-pointer flex-col items-center justify-center gap-2 rounded-2xl border-2 border-dashed border-stone-300 bg-stone-50 px-6 py-10 text-center hover:border-stone-500"
        onDragOver={(e) => e.preventDefault()} onDrop={(e) => { e.preventDefault(); elegir(e.dataTransfer.files[0]); }}>
        <Icono nombre="subir" className="size-10 text-stone-400" />
        <span className="font-semibold text-stone-800">{leyendo ? "Leyendo…" : "Elija o arrastre el archivo exportado"}</span>
        <span className="text-xs text-stone-500">Excel (.xlsx) o CSV. Si tiene un .xls viejo, ábralo en Excel y guárdelo como .xlsx.</span>
        <input type="file" accept=".xlsx,.csv,.txt,.xls" className="sr-only" disabled={leyendo} onChange={(e) => elegir(e.target.files?.[0])} />
      </label>
      {error && <p className="rounded-xl border border-red-200 bg-red-50 p-3 text-sm text-red-800">{error}</p>}
      <div className="rounded-2xl border border-stone-200 p-4 text-sm text-stone-600">
        <p className="font-semibold text-stone-800">¿Qué archivo sirve?</p>
        <p className="mt-1">Un listado de <strong>productos / inventario</strong> en Excel o CSV: exportado de otro sistema (como Tiendatek) o hecho a mano con la plantilla.
          Debe traer al menos el <strong>nombre</strong> y el <strong>precio de venta</strong>; si trae código de barras, costo y existencias, también se usan.</p>
        <button type="button" onClick={descargarPlantilla} className="mt-3 cursor-pointer text-sm font-semibold text-zinc-900 underline">Descargar plantilla de ejemplo</button>
      </div>
      <div className="flex justify-end"><button type="button" onClick={cerrarModal} className="boton-secundario">Cancelar</button></div>
    </div>
  );
}

function PasoMapeo({ archivo, filas, encabezado, mapeo, setMapeo, volver, terminar }: {
  archivo: string; filas: CeldaCatalogo[][]; encabezado: number; mapeo: Mapeo; setMapeo: (m: Mapeo) => void;
  volver: () => void; terminar: (r: ImportacionResponse) => void;
}) {
  const qc = useQueryClient();
  const [ids] = useState(() => Array.from({ length: Math.ceil(filas.length / POR_ENVIO) + 1 }, uuid)); // reintentar no duplica stock
  const [enviando, setEnviando] = useState(false);
  const [avance, setAvance] = useState("");
  const [error, setError] = useState("");
  const cabeceras = filas[encabezado] ?? [];
  const datos = aFilas(filas, encabezado, mapeo);
  const sinPrecio = datos.filter((f) => !f.precioVenta || f.precioVenta <= 0);
  const sinNombre = datos.filter((f) => !f.nombre && !f.codigoBarras);
  const faltan = CAMPOS.filter((c) => c.obligatorio && mapeo[c.campo] === null);

  async function importar() {
    setEnviando(true); setError("");
    const total: ImportacionResponse = { creados: 0, actualizados: 0, sinCambios: 0, errores: [] };
    try {
      for (let i = 0; i * POR_ENVIO < datos.length; i++) {
        const parte: FilaImportacion[] = datos.slice(i * POR_ENVIO, (i + 1) * POR_ENVIO);
        setAvance(datos.length > POR_ENVIO ? `Enviando ${Math.min((i + 1) * POR_ENVIO, datos.length)} de ${datos.length}…` : "Enviando…");
        const r = await api.importarProductos(ids[i], parte);
        total.creados += r.creados; total.actualizados += r.actualizados; total.sinCambios += r.sinCambios;
        total.errores.push(...r.errores);
      }
      qc.invalidateQueries();
      terminar(total);
    } catch (e) {
      setError(e instanceof ApiError ? e.message : "No se pudo enviar. Revise la conexión e intente otra vez.");
    } finally { setEnviando(false); setAvance(""); }
  }

  return (
    <div className="space-y-4">
      <p className="text-sm text-stone-600"><strong>{archivo}</strong> · {datos.length} productos detectados. Confirme qué columna del archivo corresponde a cada dato.</p>
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-3">
        {CAMPOS.map(({ campo, titulo, obligatorio }) => (
          <div key={campo}>
            <label className="etiqueta" htmlFor={`map-${campo}`}>{titulo}{obligatorio ? " *" : ""}</label>
            <select id={`map-${campo}`} className="campo" value={mapeo[campo] ?? ""}
              onChange={(e) => setMapeo({ ...mapeo, [campo]: e.target.value === "" ? null : Number(e.target.value) } as Record<Campo, number | null>)}>
              <option value="">— No está en el archivo —</option>
              {cabeceras.map((c, i) => <option key={i} value={i}>{c || `Columna ${i + 1}`}</option>)}
            </select>
          </div>
        ))}
      </div>

      {faltan.length > 0 && <p className="rounded-xl border border-red-200 bg-red-50 p-3 text-sm text-red-800">Falta elegir: {faltan.map((c) => c.titulo).join(", ")}.</p>}
      {sinPrecio.length > 0 && <p className="rounded-xl border border-amber-200 bg-amber-50 p-3 text-sm text-amber-900">
        {sinPrecio.length} fila(s) tienen el precio en $0 o no se entiende (p. ej. fila {sinPrecio.slice(0, 5).map((f) => f.fila).join(", ")}). Esas no se importan.</p>}
      {sinNombre.length > 0 && <p className="rounded-xl border border-amber-200 bg-amber-50 p-3 text-sm text-amber-900">{sinNombre.length} fila(s) no tienen nombre ni código y se van a saltar.</p>}

      <div className="overflow-x-auto rounded-2xl border border-stone-200">
        <table className="w-full text-left text-sm">
          <thead className="bg-stone-50 text-xs font-semibold text-stone-500 uppercase">
            <tr><th className="px-3 py-2">Fila</th>{CAMPOS.map((c) => <th key={c.campo} className="px-3 py-2">{c.titulo}</th>)}</tr>
          </thead>
          <tbody className="divide-y divide-stone-100">
            {datos.slice(0, 10).map((f) => {
              const malo = !f.precioVenta || f.precioVenta <= 0;
              return (
                <tr key={f.fila} className={malo ? "bg-amber-50" : ""}>
                  <td className="px-3 py-1.5 text-stone-400 tabular-nums">{f.fila}</td>
                  <td className="px-3 py-1.5 tabular-nums">{f.codigoBarras ?? "—"}</td>
                  <td className="px-3 py-1.5 font-semibold">{f.nombre ?? "—"}</td>
                  <td className="px-3 py-1.5">{f.categoria ?? "—"}</td>
                  <td className="px-3 py-1.5">{f.unidad ?? "UND"}</td>
                  <td className={`px-3 py-1.5 tabular-nums ${malo ? "font-bold text-amber-800" : ""}`}>{f.precioVenta == null ? "¿?" : cop(f.precioVenta)}</td>
                  <td className="px-3 py-1.5 tabular-nums">{f.costo == null ? "—" : cop(f.costo)}</td>
                  <td className="px-3 py-1.5 tabular-nums">{f.stock ?? "—"}</td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
      <p className="text-xs text-stone-500">Si el producto ya existe (mismo código de barras o mismo nombre) solo se le actualizan el precio y el costo; su stock no cambia.
        Los productos nuevos entran con la existencia del archivo. Escriba la existencia sin separador de miles. Para KG o G,
        indique precio, costo y existencia en esa misma medida. Se convierten a libras de 500 g.</p>
      {error && <p className="rounded-xl border border-red-200 bg-red-50 p-3 text-sm text-red-800">{error}</p>}
      <div className="flex gap-3">
        <button type="button" onClick={volver} disabled={enviando} className="boton-secundario flex-1">Otro archivo</button>
        <button type="button" onClick={importar} disabled={enviando || faltan.length > 0 || datos.length === 0} className="boton-primario flex-1">
          {enviando ? avance : `Importar ${datos.length} productos`}
        </button>
      </div>
    </div>
  );
}

function PasoResultado({ r }: { r: ImportacionResponse }) {
  return (
    <div className="space-y-4">
      <div className="grid grid-cols-3 gap-3 text-center">
        <div className="rounded-2xl bg-emerald-50 p-4"><p className="text-3xl font-bold text-emerald-800 tabular-nums">{r.creados}</p><p className="text-xs font-semibold text-emerald-900">productos nuevos</p></div>
        <div className="rounded-2xl bg-sky-50 p-4"><p className="text-3xl font-bold text-sky-800 tabular-nums">{r.actualizados}</p><p className="text-xs font-semibold text-sky-900">precios actualizados</p></div>
        <div className="rounded-2xl bg-stone-100 p-4"><p className="text-3xl font-bold text-stone-700 tabular-nums">{r.sinCambios}</p><p className="text-xs font-semibold text-stone-600">ya estaban igual</p></div>
      </div>
      {r.errores.length > 0 && (
        <div className="rounded-2xl border border-amber-200 bg-amber-50 p-3">
          <p className="mb-2 text-sm font-semibold text-amber-900">{r.errores.length} fila(s) no se importaron:</p>
          <ul className="max-h-56 space-y-1 overflow-y-auto text-xs text-amber-900">
            {r.errores.slice(0, 200).map((e, i) => <li key={i}><strong>Fila {e.fila ?? "?"}</strong>{e.nombre ? ` · ${e.nombre}` : ""}: {e.mensaje}</li>)}
          </ul>
        </div>
      )}
      <button type="button" onClick={cerrarModal} className="boton-primario w-full">Listo</button>
    </div>
  );
}
