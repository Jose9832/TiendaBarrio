import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { ApiError } from "./api/client";
import App from "./App";
import "./index.css";
import { aplicarLetra, aplicarTema } from "./lib/tema";

aplicarLetra();
aplicarTema(); // antes de pintar: que no se vea un destello blanco al abrir en modo oscuro

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 15_000,
      refetchOnWindowFocus: true,
      // No reintentar errores del negocio ni de permisos; sí los de red
      retry: (n, e) => !(e instanceof ApiError && e.status >= 400 && e.status < 500) && n < 2
    }
  }
});

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <App />
    </QueryClientProvider>
  </StrictMode>
);
