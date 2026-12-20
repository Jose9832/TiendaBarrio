import { useEffect, useRef } from "react";
import { useUi } from "../store/ui";

/** Una pistola lectora escribe el código como un teclado muy rápido y cierra con Enter. */
const MAX_ENTRE_TECLAS_MS = 50;
const MIN_LARGO = 4;

/**
 * Detecta lecturas de pistola (USB/Bluetooth en modo teclado) en toda la página, aunque ningún campo
 * tenga el foco. Una persona escribiendo no llega a ese ritmo, así que no se confunde con el teclado.
 * Se ignora si hay una ventana abierta: ahí los campos (p. ej. «Código de barras») ya reciben el código.
 * Si el foco estaba en un campo, el código también se escribió allí: onCodigo debe limpiarlo.
 */
export function useLectorCodigo(onCodigo: (codigo: string) => void) {
  const alLeer = useRef(onCodigo);
  alLeer.current = onCodigo;

  useEffect(() => {
    let buffer = "";
    let ultima = 0;
    function tecla(e: KeyboardEvent) {
      if (useUi.getState().modal || e.ctrlKey || e.metaKey || e.altKey) return;
      const ahora = performance.now();
      if (ahora - ultima > MAX_ENTRE_TECLAS_MS) buffer = ""; // pausa: empieza otra lectura
      ultima = ahora;
      if (e.key === "Enter") {
        const codigo = buffer;
        buffer = "";
        if (codigo.length >= MIN_LARGO) {
          // Que ningún campo reaccione al Enter de la pistola (p. ej. el buscador de la caja sumaría el producto dos veces).
          e.preventDefault(); e.stopPropagation();
          alLeer.current(codigo);
        }
      } else if (e.key.length === 1) buffer += e.key;
    }
    window.addEventListener("keydown", tecla, true);
    return () => window.removeEventListener("keydown", tecla, true);
  }, []);
}
