import { cop } from "./format";
import { TIENDA } from "./tienda";

export interface DatosRecibo {
  numero: string; fecha: string; cajero: string; anulada: boolean;
  lineas: { nombre: string; detalle: string; subtotal: number }[];
  subtotal: number; redondeo: number; total: number;
  pagos: { texto: string; monto: number }[];
  debeHoy: number | null;
}

const MONO = 'ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, "Liberation Mono", monospace';

function partir(ctx: CanvasRenderingContext2D, texto: string, ancho: number) {
  const palabras = texto.split(/\s+/); const lineas: string[] = []; let actual = "";
  for (const p of palabras) {
    const prueba = actual ? `${actual} ${p}` : p;
    if (ctx.measureText(prueba).width <= ancho) actual = prueba; else { if (actual) lineas.push(actual); actual = p; }
  }
  if (actual) lineas.push(actual);
  return lineas.length ? lineas : [""];
}

/** Dibuja el recibo como imagen PNG (para compartir por WhatsApp). */
export async function reciboPng(r: DatosRecibo, logo?: HTMLImageElement | null): Promise<{ blob: Blob; url: string; archivo: File; nombre: string }> {
  const escala = 3, W = 300, px = 16, anchoUtil = W - px * 2;
  const conLogo = !!(logo && logo.complete && logo.naturalWidth > 0), tamLogo = 42;
  const medir = document.createElement("canvas").getContext("2d")!;
  medir.font = `bold 11.5px ${MONO}`;
  const items = r.lineas.map((l) => ({ nombre: partir(medir, l.nombre, anchoUtil - medir.measureText(cop(l.subtotal)).width - 8), sub: cop(l.subtotal), det: l.detalle }));
  let H = 18 + (conLogo ? tamLogo + 8 : 0) + 18 + 14 + 16 + 16 + 16 + (r.anulada ? 16 : 0) + 10;
  items.forEach((it) => { H += it.nombre.length * 14 + 18; });
  H += 6 + (r.redondeo ? 30 : 0) + 20 + r.pagos.length * 15 + (r.debeHoy !== null ? 18 : 0) + 14 + 18 + 20;

  const canvas = document.createElement("canvas");
  canvas.width = W * escala; canvas.height = Math.ceil(H) * escala;
  const ctx = canvas.getContext("2d")!;
  ctx.scale(escala, escala);
  ctx.fillStyle = "#fff"; ctx.fillRect(0, 0, W, H);
  let y = 18; const cx = W / 2;
  if (conLogo && logo) {
    ctx.save(); ctx.beginPath(); ctx.arc(cx, y + tamLogo / 2, tamLogo / 2, 0, Math.PI * 2); ctx.clip();
    ctx.drawImage(logo, cx - tamLogo / 2, y, tamLogo, tamLogo); ctx.restore();
    y += tamLogo + 8;
  }
  const t = (s: string, x: number, fuente: string, color: string, alin: CanvasTextAlign) => {
    ctx.font = `${fuente} ${MONO}`; ctx.fillStyle = color; ctx.textAlign = alin; ctx.textBaseline = "top"; ctx.fillText(s, x, y);
  };
  const raya = (yy: number) => { ctx.save(); ctx.strokeStyle = "#a8a29e"; ctx.setLineDash([4, 3]); ctx.beginPath(); ctx.moveTo(px, yy); ctx.lineTo(W - px, yy); ctx.stroke(); ctx.restore(); };
  const fila = (izq: string, der: string, fuente = "11px", color = "#292524") => { t(izq, px, fuente, color, "left"); t(der, W - px, fuente, color, "right"); };

  t(TIENDA.nombre.toUpperCase(), cx, "bold 13px", "#18181b", "center"); y += 18;
  t(TIENDA.eslogan, cx, "10.5px", "#57534e", "center"); y += 14;
  t(`Tel / Nequi: ${TIENDA.nequi}`, cx, "10.5px", "#57534e", "center"); y += 16;
  t(`VENTA #${r.numero}`, cx, "bold 12px", "#18181b", "center"); y += 16;
  t(`${r.fecha} · ${r.cajero}`, cx, "10.5px", "#44403c", "center"); y += 16;
  if (r.anulada) { t("*** VENTA ANULADA ***", cx, "bold 11px", "#b91c1c", "center"); y += 16; }
  raya(y); y += 10;
  items.forEach((it) => {
    it.nombre.forEach((ln, i) => { t(ln, px, "bold 11.5px", "#18181b", "left"); if (i === 0) t(it.sub, W - px, "bold 11.5px", "#18181b", "right"); y += 14; });
    t(it.det, px, "10.5px", "#57534e", "left"); y += 18;
  });
  raya(y - 4); y += 6;
  if (r.redondeo) { fila("Subtotal:", cop(r.subtotal)); y += 15; fila(r.redondeo > 0 ? "Mínimo:" : "Redondeo:", cop(r.redondeo)); y += 15; }
  fila("TOTAL:", cop(r.total), "bold 13.5px", "#18181b"); y += 20;
  r.pagos.forEach((p) => { fila(`${p.texto}:`, cop(p.monto)); y += 15; });
  if (r.debeHoy !== null) { y += 2; fila("Lo que debe hoy:", cop(r.debeHoy), "bold 11.5px", "#18181b"); y += 16; }
  raya(y + 2); y += 12;
  t("¡Gracias por su compra, vecino!", cx, "11px", "#57534e", "center");

  const blob = await new Promise<Blob>((ok) => canvas.toBlob((b) => ok(b!), "image/png"));
  const nombre = `Recibo-${r.numero}.png`;
  return { blob, url: canvas.toDataURL("image/png"), archivo: new File([blob], nombre, { type: "image/png" }), nombre };
}
