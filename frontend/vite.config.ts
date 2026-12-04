import { defineConfig, loadEnv } from "vite";
import react from "@vitejs/plugin-react";
import tailwindcss from "@tailwindcss/vite";

// En desarrollo, /api se reenvía al backend de Spring Boot (por defecto http://localhost:8080),
// así el navegador no necesita CORS. En producción se usa VITE_API_URL (ver .env.example).
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), "");
  return {
    plugins: [react(), tailwindcss()],
    server: {
      port: 5173,
      host: true, // para abrirla desde el celular en la misma red: http://<ip-del-pc>:5173
      proxy: {
        "/api": { target: env.BACKEND_URL || "http://localhost:8080", changeOrigin: true }
      }
    }
  };
});
