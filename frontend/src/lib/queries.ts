import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "../api/api";
import { ApiError } from "../api/client";
import type { Producto } from "../api/types";
import { useEsDueno } from "../store/sesion";
import { avisar } from "../store/ui";

// Claves de TanStack Query. Después de cualquier cambio se refresca todo: es una tienda, no hay tanto dato.
export const useCatalogo = () => {
  const r = useQuery({ queryKey: ["catalogo"], queryFn: api.catalogo });
  const mapa = new Map<string, Producto>((r.data ?? []).map((p) => [p.id, p]));
  return { ...r, productos: r.data ?? [], mapa };
};
export const useFichas = () => {
  const dueno = useEsDueno();
  return useQuery({ queryKey: ["fichas"], queryFn: api.fichas, enabled: dueno });
};
export const useCaja = () => useQuery({ queryKey: ["caja"], queryFn: api.cajaActual });
export const useProveedores = () => {
  const dueno = useEsDueno();
  return useQuery({ queryKey: ["proveedores"], queryFn: api.proveedores, enabled: dueno });
};
export const useUsuarios = () => {
  const dueno = useEsDueno();
  return useQuery({ queryKey: ["usuarios"], queryFn: api.usuarios, enabled: dueno });
};

/**
 * Mutación con manejo de errores estándar: muestra el mensaje del backend y refresca los datos.
 * onError devuelve true si ya manejó el error (para no mostrar el aviso genérico).
 */
export function useAccion<A, R>(fn: (a: A) => Promise<R>, op: { ok?: (r: R, a: A) => void; onError?: (e: ApiError) => boolean | void } = {}) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: fn,
    onSuccess: (r, a) => { qc.invalidateQueries(); op.ok?.(r, a); },
    onError: (e) => {
      const err = e instanceof ApiError ? e : new ApiError(0, String(e));
      if (op.onError?.(err)) return;
      avisar(err.message, "error");
    }
  });
}
export const useBodega = () => useQuery({ queryKey: ["bodega"], queryFn: api.bodega });
