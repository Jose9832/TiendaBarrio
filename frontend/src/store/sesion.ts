import { create } from "zustand";
import { persist } from "zustand/middleware";
import type { LoginResponse } from "../api/types";

interface SesionState {
  sesion: LoginResponse | null;
  entrar: (s: LoginResponse) => void;
  salir: () => void;
}

/** Token JWT y datos del usuario. Se guarda en el navegador y vence según expiraEn (pos.jwt.horas). */
export const useSesion = create<SesionState>()(
  persist(
    (set) => ({
      sesion: null,
      entrar: (sesion) => set({ sesion }),
      salir: () => set({ sesion: null })
    }),
    {
      name: "pos-sesion",
      onRehydrateStorage: () => (state) => {
        if (state?.sesion && new Date(state.sesion.expiraEn) <= new Date()) state.salir();
      }
    }
  )
);

export const useEsDueno = () => useSesion((s) => s.sesion?.rol === "DUENO");
