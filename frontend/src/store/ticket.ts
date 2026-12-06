import { create } from "zustand";
import { persist } from "zustand/middleware";
import type { LineaVenta, Modalidad } from "../api/types";
import { uuid } from "../lib/format";

interface TicketState {
  /** Id de la venta, generado aquí: si se reintenta el cobro, el backend no la duplica. */
  id: string;
  lineas: LineaVenta[];
  /** Suma o resta en la línea del producto con esa modalidad (suelto o por empaque). */
  sumar: (productoId: string, delta: number, modalidad?: Modalidad) => void;
  poner: (linea: LineaVenta, indice?: number | null) => void;
  quitar: (indice: number) => void;
  nueva: () => void;
}

/** La venta que se está armando. Sobrevive a recargar la página. */
export const useTicket = create<TicketState>()(
  persist(
    (set) => ({
      id: uuid(),
      lineas: [],
      sumar: (productoId, delta, modalidad = "UNIDAD") => set((s) => {
        const lineas = s.lineas.map((l) => ({ ...l }));
        const i = lineas.findIndex((l) => l.productoId === productoId && l.precioUnitario == null && (l.modalidad ?? "UNIDAD") === modalidad);
        if (i === -1) { if (delta > 0) lineas.push(modalidad === "EMPAQUE" ? { productoId, cantidad: delta, modalidad } : { productoId, cantidad: delta }); }
        else {
          lineas[i].cantidad += delta;
          if (lineas[i].cantidad <= 0) lineas.splice(i, 1);
        }
        return { lineas };
      }),
      poner: (linea, indice) => set((s) => {
        const lineas = [...s.lineas];
        if (indice != null) lineas[indice] = linea; else lineas.push(linea);
        return { lineas };
      }),
      quitar: (indice) => set((s) => ({ lineas: s.lineas.filter((_, i) => i !== indice) })),
      nueva: () => set({ id: uuid(), lineas: [] })
    }),
    { name: "pos-ticket" }
  )
);
