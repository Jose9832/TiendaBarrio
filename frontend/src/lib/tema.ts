import { useState } from "react";

/** Fondo blanco u oscuro. Se guarda en este navegador (cada computador recuerda el suyo). */
export type Tema = "claro" | "oscuro";
const CLAVE = "pos-tema";

export function temaGuardado(): Tema {
  try { return localStorage.getItem(CLAVE) === "oscuro" ? "oscuro" : "claro"; } catch { return "claro"; }
}

export function aplicarTema(t: Tema = temaGuardado()) {
  document.documentElement.classList.toggle("oscuro", t === "oscuro");
}

export function useTema() {
  const [tema, setTema] = useState<Tema>(temaGuardado);
  const cambiar = () => {
    const nuevo: Tema = tema === "oscuro" ? "claro" : "oscuro";
    try { localStorage.setItem(CLAVE, nuevo); } catch { /* sin almacenamiento: dura hasta recargar */ }
    aplicarTema(nuevo);
    setTema(nuevo);
  };
  return { tema, cambiar };
}

/** Letra grande: para quien ve de lejos la pantalla del mostrador. También se recuerda en este navegador. */
const CLAVE_LETRA = "pos-letra";

export function letraGuardada(): boolean {
  try { return localStorage.getItem(CLAVE_LETRA) === "grande"; } catch { return false; }
}

export function aplicarLetra(grande: boolean = letraGuardada()) {
  document.documentElement.classList.toggle("letra-grande", grande);
}

export function useLetra() {
  const [grande, setGrande] = useState(letraGuardada);
  const cambiar = () => {
    const nuevo = !grande;
    try { localStorage.setItem(CLAVE_LETRA, nuevo ? "grande" : "normal"); } catch { /* dura hasta recargar */ }
    aplicarLetra(nuevo);
    setGrande(nuevo);
  };
  return { grande, cambiar };
}
