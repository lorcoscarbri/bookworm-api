import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// Em produção a interface é servida pelo Spring Boot em /api/v1/ (mesmo context-path da API).
// Em desenvolvimento (npm run dev) o Vite serve na raiz e encaminha /api/v1 para o backend.
export default defineConfig(({ command }) => ({
  base: command === "build" ? "/api/v1/" : "/",
  plugins: [react()],
  server: {
    port: 5173,
    proxy: { "/api/v1": "http://localhost:8080" },
  },
  build: { outDir: "dist", emptyOutDir: true },
}));
