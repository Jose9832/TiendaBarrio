import { useEffect, useRef, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { api } from "../api/api";
import type { Venta } from "../api/types";
import logo from "../assets/logo.jpg";
import { celularWhatsApp, cop, fechaHora, idCorto, MEDIO } from "../lib/format";
import { cantidadLinea, detalleLinea } from "../lib/venta";
import { type DatosTicket, guardarPapel, type Papel, papelGuardado, ZonaImpresion } from "../ui/ReciboTicket";
import { type DatosRecibo, reciboPng } from "../lib/reciboPng";
import { TIENDA } from "../lib/tienda";
import { useCatalogo, useUsuarios } from "../lib/queries";
import { useSesion } from "../store/sesion";
import { abrirModal, avisar, cerrarModal } from "../store/ui";
import { Icono } from "../ui/Icono";

/** imprimir: manda la tirilla a la impresora apenas abre (reimprimir desde Ventas). */
export function abrirRecibo(venta: Venta, imprimir = false) {
  abrirModal({ titulo: "Recibo", subtitulo: `Venta #${idCorto(venta.id)}`, ancho: "max-w-2xl", contenido: <Recibo venta={venta} imprimir={imprimir} /> });
}

function Recibo({ venta, imprimir }: { venta: Venta; imprimir: boolean }) {
  const { mapa } = useCatalogo();
  const sesion = useSesion((s) => s.sesion);
  const usuarios = useUsuarios().data;
  const consultaCliente = useQuery({ queryKey: ["cliente", venta.clienteId], queryFn: () => api.cliente(venta.clienteId!), enabled: !!venta.clienteId });
  const cliente = consultaCliente.data;
  const [celular, setCelular] = useState<string | null>(null);
  const [pista, setPista] = useState("");
  const [papel, setPapel] = useState<Papel>(papelGuardado);
  const impreso = useRef(false);

  const cajero = venta.usuarioId === sesion?.usuarioId ? sesion.nombre : usuarios?.find((u) => u.id === venta.usuarioId)?.nombre ?? "—";
  const r: DatosRecibo = {
    numero: idCorto(venta.id), fecha: fechaHora(venta.fecha), cajero, anulada: venta.estado === "ANULADA",
    lineas: venta.detalles.map((d) => {
      const p = mapa.get(d.productoId);
      return {
        nombre: d.descripcion || p?.nombre || "Producto",
        detalle: p?.precioLibre ? (d.descripcion ? p.nombre : "Precio libre") : detalleLinea(d, p),
        subtotal: d.subtotal
      };
    }),
    subtotal: venta.subtotal, redondeo: venta.redondeo, total: venta.total,
    pagos: venta.pagos.flatMap((p) => p.medio === "EFECTIVO"
      ? [{ texto: "Efectivo recibido", monto: p.recibido ?? p.monto }, ...(p.cambio ? [{ texto: "Devuelta", monto: p.cambio }] : [])]
      : [{ texto: p.medio === "FIADO" && cliente ? `Fiado (${cliente.nombre})` : MEDIO[p.medio], monto: p.monto }]),
    debeHoy: venta.clienteId && cliente ? cliente.saldo : null
  };
  const tel = celular ?? cliente?.telefono ?? "";

  const ticket: DatosTicket = {
    numero: r.numero, fecha: r.fecha, cajero: r.cajero, anulada: r.anulada,
    lineas: venta.detalles.map((d) => {
      const p = mapa.get(d.productoId);
      return {
        cantidad: p?.precioLibre ? "1" : cantidadLinea(d, p),
        descripcion: d.descripcion || p?.nombre || "Producto",
        precioUnitario: p?.precioLibre ? null : d.precioUnitario, subtotal: d.subtotal
      };
    }),
    subtotal: r.subtotal, redondeo: r.redondeo, total: r.total,
    medio: venta.pagos.length > 1 ? "Mixto" : MEDIO[venta.pagos[0]?.medio ?? "EFECTIVO"],
    pagos: r.pagos, debeHoy: r.debeHoy
  };
  const listo = !venta.clienteId || !!cliente || consultaCliente.isError || consultaCliente.isPaused;
  useEffect(() => {
    if (!imprimir || !listo || impreso.current) return;
    const t = setTimeout(() => {
      if (!impreso.current) {
        impreso.current = true;
        window.print();
      }
    }, 250);
    return () => clearTimeout(t);
  }, [imprimir, listo]);
  const cambiarPapel = (v: Papel) => { setPapel(v); guardarPapel(v); };

  async function png() {
    const img = new Image(); img.src = logo;
    try { await img.decode(); } catch { /* sin logo */ }
    return reciboPng(r, img);
  }
  async function descargar() {
    const p = await png();
    const a = document.createElement("a"); a.href = p.url; a.download = p.nombre; document.body.appendChild(a); a.click(); a.remove();
    avisar(`Descargado: ${p.nombre}`);
  }
  async function whatsapp() {
    const p = await png();
    // En el celular: compartir la imagen directo a WhatsApp
    if (navigator.canShare?.({ files: [p.archivo] })) {
      try { await navigator.share({ files: [p.archivo] }); return; } catch (e) { if ((e as Error).name === "AbortError") return; }
    }
    // En el computador: copiar la imagen y abrir el chat
    let copiada = false;
    try { await navigator.clipboard.write([new ClipboardItem({ "image/png": p.blob })]); copiada = true; } catch { /* no soportado */ }
    if (!copiada) { const a = document.createElement("a"); a.href = p.url; a.download = p.nombre; document.body.appendChild(a); a.click(); a.remove(); }
    setPista(copiada ? "Imagen copiada. En el chat que se abrió, pegue con Ctrl + V." : `Recibo descargado (${p.nombre}). Adjúntelo en el chat que se abrió.`);
    window.open(`https://wa.me/${celularWhatsApp(tel)}`, "_blank", "noopener,noreferrer");
  }

  return (
    <div className="grid grid-cols-1 items-start gap-4 md:grid-cols-2">
      <div className="flex justify-center rounded-2xl bg-stone-100 p-4">
        <div className="recibo w-[268px] border border-stone-300 bg-white p-4 text-xs leading-relaxed text-stone-900 shadow">
          <div className="mb-2 border-b border-dashed border-stone-400 pb-2 text-center">
            <p className="text-sm font-bold">{TIENDA.nombre.toUpperCase()}</p>
            <p>{TIENDA.eslogan}</p>
            <p>Tel / Nequi: {TIENDA.nequi}</p>
            <p className="mt-1 font-bold">VENTA #{r.numero}</p>
            <p>{r.fecha} · Atendió: {r.cajero}</p>
            {r.anulada && <p className="mt-1 font-bold text-red-700">*** VENTA ANULADA ***</p>}
          </div>
          <div className="mb-2 space-y-1.5 border-b border-dashed border-stone-400 pb-2">
            {r.lineas.map((l, i) => (
              <div key={i}><div className="flex justify-between font-bold"><span className="pr-2">{l.nombre}</span><span className="shrink-0 tabular-nums">{cop(l.subtotal)}</span></div>
                <div className="text-stone-600 tabular-nums">{l.detalle}</div></div>
            ))}
          </div>
          <div className="mb-2 space-y-1 border-b border-dashed border-stone-400 pb-2">
            {r.redondeo !== 0 && <>
              <div className="flex justify-between"><span>Subtotal:</span><span className="tabular-nums">{cop(r.subtotal)}</span></div>
              <div className="flex justify-between"><span>{r.redondeo > 0 ? "Mínimo:" : "Redondeo:"}</span><span className="tabular-nums">{cop(r.redondeo)}</span></div>
            </>}
            <div className="flex justify-between text-sm font-bold"><span>TOTAL:</span><span className="tabular-nums">{cop(r.total)}</span></div>
            {r.pagos.map((p, i) => <div key={i} className="flex justify-between"><span>{p.texto}:</span><span className="tabular-nums">{cop(p.monto)}</span></div>)}
            {r.debeHoy !== null && <div className="flex justify-between pt-1 font-bold"><span>Lo que debe hoy:</span><span className="tabular-nums">{cop(r.debeHoy)}</span></div>}
          </div>
          <p className="text-center text-stone-600">{TIENDA.pie}</p>
        </div>
      </div>
      <div className="space-y-3">
        <ZonaImpresion d={ticket} papel={papel} />
        <div className="space-y-2.5 rounded-2xl border border-stone-200 bg-stone-50 p-3.5">
          <p className="text-xs font-bold text-stone-700">Impresora térmica</p>
          <div className="flex gap-1.5" role="group" aria-label="Ancho del papel">
            {([58, 80] as Papel[]).map((v) => (
              <button key={v} type="button" onClick={() => cambiarPapel(v)} className={`flex-1 cursor-pointer rounded-lg border px-2 py-1.5 text-xs font-semibold ${papel === v ? "border-zinc-900 bg-zinc-900 text-white" : "border-stone-300 bg-white text-stone-700"}`}>{v} mm</button>
            ))}
          </div>
          <button type="button" autoFocus onClick={() => { impreso.current = true; window.print(); }} className="boton-primario w-full text-base">
            <Icono nombre="imprimir" className="size-5" /> Imprimir recibo
          </button>
        </div>
        <div className="space-y-2.5 rounded-2xl border border-stone-200 bg-stone-50 p-3.5">
          <p className="text-xs font-bold text-stone-700">Recibo en imagen</p>
          <div><label className="mb-1 block text-[11px] font-semibold text-stone-600" htmlFor="wa">Celular WhatsApp (opcional)</label>
            <input id="wa" type="tel" className="campo py-1.5 text-sm tabular-nums" placeholder="Ej: 3101234567" value={tel} onChange={(e) => setCelular(e.target.value)} /></div>
          <button type="button" onClick={whatsapp} className="boton-primario w-full bg-emerald-600 text-sm hover:bg-emerald-700">Enviar por WhatsApp</button>
          <button type="button" onClick={descargar} className="boton-secundario min-h-10 w-full py-1.5 text-xs">Descargar imagen</button>
          {pista && <p className="rounded-xl border border-amber-200 bg-amber-50 p-2.5 text-xs text-amber-900">{pista}</p>}
        </div>
        <button type="button" onClick={cerrarModal} className="boton-primario w-full text-sm">Listo</button>
      </div>
    </div>
  );
}
