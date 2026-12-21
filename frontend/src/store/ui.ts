import { create } from "zustand";
import type { ReactNode } from "react";

export type Pestana = "inicio" | "caja" | "ventas" | "inventario" | "bodega" | "clientes" | "fiado" | "turno";
type TipoAviso = "ok" | "error" | "aviso";

interface Modal { titulo: string; subtitulo?: string; ancho?: string; contenido: ReactNode }

interface UiState {
  pestana: Pestana;
  ir: (p: Pestana) => void;
  modal: Modal | null;
  abrir: (m: Modal) => void;
  cerrar: () => void;
  avisos: { id: number; texto: string; tipo: TipoAviso }[];
  avisar: (texto: string, tipo?: TipoAviso) => void;
}

let n = 0;
export const useUi = create<UiState>()((set) => ({
  pestana: "caja",
  ir: (pestana) => { set({ pestana }); window.scrollTo({ top: 0 }); },
  modal: null,
  abrir: (modal) => set({ modal }),
  cerrar: () => set({ modal: null }),
  avisos: [],
  avisar: (texto, tipo = "ok") => {
    const id = ++n;
    set((s) => ({ avisos: [...s.avisos, { id, texto, tipo }] }));
    setTimeout(() => set((s) => ({ avisos: s.avisos.filter((a) => a.id !== id) })), tipo === "error" ? 4500 : 3000);
  }
}));

/** Atajos para usar fuera de componentes. */
export const avisar = (texto: string, tipo?: TipoAviso) => useUi.getState().avisar(texto, tipo);
export const abrirModal = (m: Modal) => useUi.getState().abrir(m);
export const cerrarModal = () => useUi.getState().cerrar();
