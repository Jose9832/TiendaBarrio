import { useSesion } from "../store/sesion";
import { marcarConexion } from "../store/conexion";

// En desarrollo se deja vacío: Vite reenvía /api al backend. En producción, la URL del backend.
const BASE = String(import.meta.env.VITE_API_URL ?? "").replace(/\/$/, "");

/** Error del backend (ProblemDetail): detail trae el mensaje para la persona. */
export class ApiError extends Error {
  constructor(
    public status: number,
    message: string,
    public requiereAutorizacion = false,
    public errores: Record<string, string> = {}
  ) { super(message); }
}

const MENSAJE_POR_ESTADO: Record<number, string> = {
  400: "Datos inválidos",
  401: "Su sesión terminó. Vuelva a entrar",
  403: "No tiene permiso para esto",
  404: "No se encontró",
  409: "Otra persona cambió este dato al mismo tiempo. Recargue e intente de nuevo",
  500: "Error en el servidor"
};

interface Opciones {
  /** Un 401 aquí no cierra la sesión (p. ej. la clave del dueño estaba mal). */
  sin401Global?: boolean;
}

/**
 * Toca el backend sin esperar respuesta (no lleva token ni usa la base). En el plan gratis de Render
 * el servidor se duerme a los 15 min sin uso: así se despierta mientras la persona escribe su clave.
 */
export function despertarServidor() {
  fetch(`${BASE}/api/salud`).catch(() => { /* si no responde, el login lo dirá */ });
}

export async function http<T>(metodo: string, ruta: string, cuerpo?: unknown, op: Opciones = {}): Promise<T> {
  const token = useSesion.getState().sesion?.token;
  const headers: Record<string, string> = {};
  if (cuerpo !== undefined) headers["Content-Type"] = "application/json";
  if (token) headers.Authorization = `Bearer ${token}`;

  let res: Response;
  try {
    res = await fetch(`${BASE}/api${ruta}`, { method: metodo, headers, body: cuerpo === undefined ? undefined : JSON.stringify(cuerpo) });
  } catch {
    marcarConexion(false);
    throw new ApiError(0, "No hay conexión con el programa. Se reintenta solo en cuanto vuelva");
  }
  marcarConexion(true);

  if (!res.ok) {
    let pd: { detail?: string; requiereAutorizacion?: boolean; errores?: Record<string, string> } = {};
    try { pd = await res.json(); } catch { /* sin cuerpo */ }
    if (res.status === 401 && token && !op.sin401Global && ruta !== "/auth/login") useSesion.getState().salir();
    const errores = pd.errores ?? {};
    let mensaje = pd.detail || MENSAJE_POR_ESTADO[res.status] || `Error ${res.status}`;
    const primero = Object.entries(errores)[0];
    if (primero) mensaje = `${mensaje}: ${primero[0]} ${primero[1]}`;
    throw new ApiError(res.status, mensaje, !!pd.requiereAutorizacion, errores);
  }
  if (res.status === 204) return undefined as T;
  const texto = await res.text();
  return (texto ? JSON.parse(texto) : undefined) as T;
}
