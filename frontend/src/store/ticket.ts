import { create } from "zustand";
import { persist } from "zustand/middleware";
import type { LineaVenta } from "../api/types";
import { uuid } from "../lib/format";

interface TicketState {
  /** Id de la venta, generado aquí: si se reintenta el cobro, el backend no la duplica. */
  id: string;
  lineas: LineaVenta[];
  sumar: (productoId: string, delta: number) => void;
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
      sumar: (productoId, delta) => set((s) => {
        const lineas = s.lineas.map((l) => ({ ...l }));
        const i = lineas.findIndex((l) => l.productoId === productoId && l.precioUnitario == null);
        if (i === -1) { if (delta > 0) lineas.push({ productoId, cantidad: delta }); }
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
