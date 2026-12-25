import { create } from "zustand";

/**
 * Si el programa (backend) responde. Lo actualiza cada llamada a la API: una que no llega lo marca caído
 * y cualquier respuesta (aunque sea un error) lo marca de vuelta. App muestra el aviso y lo vigila.
 */
export const useConexion = create<{ caido: boolean; desde: number | null }>()(() => ({ caido: false, desde: null }));

export function marcarConexion(ok: boolean) {
  const { caido } = useConexion.getState();
  if (ok && caido) useConexion.setState({ caido: false, desde: null });
  if (!ok && !caido) useConexion.setState({ caido: true, desde: Date.now() });
}
