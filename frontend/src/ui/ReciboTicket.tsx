import { createPortal } from "react-dom";
import { cop } from "../lib/format";
import { TIENDA } from "../lib/tienda";

export type Papel = 58 | 80;

/** Lo que sale en la tirilla. Las cantidades ya vienen escritas («2 und», «1 Cubeta (x30)», «0.5 lb»). */
export interface DatosTicket {
  numero: string; fecha: string; cajero: string; anulada: boolean;
  lineas: { cantidad: string; descripcion: string; precioUnitario: number | null; subtotal: number }[];
  subtotal: number; redondeo: number; total: number;
  /** «Efectivo», «Nequi», «Fiado» o «Mixto» si se pagó con varios medios. */
  medio: string;
  pagos: { texto: string; monto: number }[];
  /** Solo con fiado: lo que el vecino debe después de esta venta. */
  debeHoy: number | null;
}

const PAPEL_KEY = "pos-papel";
export const papelGuardado = (): Papel => {
  try { const v = Number(localStorage.getItem(PAPEL_KEY)); if (v === 58 || v === 80) return v; } catch { /* sin almacenamiento */ }
  return TIENDA.papel as Papel;
};
export const guardarPapel = (p: Papel) => { try { localStorage.setItem(PAPEL_KEY, String(p)); } catch { /* sin almacenamiento */ } };

/** Tirilla de la venta, con estilos para impresora térmica (ver .tirilla en index.css). */
export function ReciboTicket({ d, papel }: { d: DatosTicket; papel: Papel }) {
  return (
    <div className={`tirilla papel-${papel}`}>
      <div className="centro">
        <div className="grande">{TIENDA.nombre.toUpperCase()}</div>
        {TIENDA.nit && <div>NIT {TIENDA.nit}</div>}
        {TIENDA.telefono && <div>Tel. {TIENDA.telefono}</div>}
        {TIENDA.nequi && <div>Nequi {TIENDA.nequi}</div>}
      </div>
      <div className="raya" />
      <div className="fila"><span>Ticket</span><span className="negrita">#{d.numero}</span></div>
      <div className="fila"><span>Fecha</span><span>{d.fecha}</span></div>
      <div className="fila"><span>Atendió</span><span>{d.cajero}</span></div>
      {d.anulada && <div className="centro negrita">*** VENTA ANULADA ***</div>}
      <div className="raya" />
      {d.lineas.map((l, i) => (
        <div key={i} style={{ marginBottom: "1mm" }}>
          <div className="negrita">{l.cantidad} {l.descripcion}</div>
          <div className="fila">
            <span>{l.precioUnitario != null ? `  ${cop(l.precioUnitario)} c/u` : ""}</span>
            <span>{cop(l.subtotal)}</span>
          </div>
        </div>
      ))}
      <div className="raya" />
      <div className="fila"><span>Subtotal</span><span>{cop(d.subtotal)}</span></div>
      {d.redondeo !== 0 && <div className="fila"><span>{d.redondeo < 0 ? "Descuento (redondeo)" : "Mínimo a cobrar"}</span><span>{cop(d.redondeo)}</span></div>}
      <div className="fila grande"><span>TOTAL</span><span>{cop(d.total)}</span></div>
      <div className="raya" />
      <div className="fila"><span>Medio de pago</span><span className="negrita">{d.medio}</span></div>
      {d.pagos.map((p, i) => <div key={i} className="fila"><span>{p.texto}</span><span>{cop(p.monto)}</span></div>)}
      {d.debeHoy !== null && <div className="fila negrita"><span>Saldo pendiente</span><span>{cop(d.debeHoy)}</span></div>}
      <div className="raya" />
      <div className="centro">{TIENDA.pie}</div>
      <div style={{ height: "6mm" }} />
    </div>
  );
}

/** Pone la tirilla en la zona que se imprime (fuera de la app) para usar con window.print(). */
export function ZonaImpresion({ d, papel }: { d: DatosTicket; papel: Papel }) {
  let zona = document.getElementById("zona-impresion");
  if (!zona) { zona = document.createElement("div"); zona.id = "zona-impresion"; document.body.appendChild(zona); }
  return createPortal(<ReciboTicket d={d} papel={papel} />, zona);
}
