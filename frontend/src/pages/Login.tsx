import { type FormEvent, useEffect, useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { api } from "../api/api";
import { ApiError, despertarServidor } from "../api/client";
import logo from "../assets/logo.jpg";
import { TIENDA } from "../lib/tienda";
import { useSesion } from "../store/sesion";
import { useUi } from "../store/ui";

export default function Login() {
  const entrar = useSesion((s) => s.entrar);
  const qc = useQueryClient();
  const [usuario, setUsuario] = useState("");
  const [clave, setClave] = useState("");
  const [error, setError] = useState("");
  const [enviando, setEnviando] = useState(false);
  const [lento, setLento] = useState(false);

  // Apenas abre el login se despierta el servidor: cuando termine de escribir ya está listo.
  useEffect(() => { despertarServidor(); }, []);
  // Si tarda, decir por qué en vez de dejar a la persona mirando «Entrando…».
  useEffect(() => {
    if (!enviando) { setLento(false); return; }
    const t = setTimeout(() => setLento(true), 4000);
    return () => clearTimeout(t);
  }, [enviando]);

  async function enviar(e: FormEvent) {
    e.preventDefault();
    setEnviando(true); setError("");
    try {
      const s = await api.login({ username: usuario.trim(), password: clave });
      qc.clear(); // sin datos de otra sesión
      useUi.getState().ir(s.rol === "DUENO" ? "inicio" : "caja");
      entrar(s);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "No se pudo entrar");
    } finally { setEnviando(false); }
  }

  return (
    <div className="flex min-h-dvh items-center justify-center px-4 py-10">
      <form onSubmit={enviar} className="tarjeta w-full max-w-sm space-y-5 p-6 shadow-sm">
        <div className="flex flex-col items-center gap-3 text-center">
          <img src={logo} alt="" className="size-20 rounded-full border border-stone-200 object-cover" />
          <div>
            <h1 className="text-xl font-bold text-stone-900">{TIENDA.nombre}</h1>
            <p className="text-sm text-stone-500">Entre con su usuario y contraseña</p>
          </div>
        </div>
        <div>
          <label className="etiqueta" htmlFor="usuario">Usuario</label>
          <input id="usuario" className="campo" autoComplete="username" autoCapitalize="none" required value={usuario} onChange={(e) => setUsuario(e.target.value)} autoFocus />
        </div>
        <div>
          <label className="etiqueta" htmlFor="clave">Contraseña</label>
          <input id="clave" type="password" className="campo" autoComplete="current-password" required value={clave} onChange={(e) => setClave(e.target.value)} />
        </div>
        {lento && !error && (
          <p role="status" className="rounded-xl bg-amber-50 px-3 py-2 text-sm text-amber-900">
            El servidor se está despertando (pasa cuando lleva un rato sin uso). Puede tardar hasta un minuto; no cierre la página.
          </p>
        )}
        {error && <p role="alert" className="rounded-xl bg-red-50 px-3 py-2 text-sm font-medium text-red-700">{error}</p>}
        <button type="submit" disabled={enviando} className="boton-primario w-full">{enviando ? "Entrando…" : "Entrar"}</button>
      </form>
    </div>
  );
}
