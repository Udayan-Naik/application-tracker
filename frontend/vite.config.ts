import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import tailwindcss from "@tailwindcss/vite";

// The app is served by Spring Boot at /app/ from src/main/resources/static/app/.
// In dev, Vite serves it at /app/ and proxies API calls to the backend.
const API_PATHS = ["/profile", "/search-preferences", "/feed", "/applications"];

export default defineConfig({
  base: "/app/",
  plugins: [react(), tailwindcss()],
  build: {
    outDir: "../src/main/resources/static/app",
    emptyOutDir: true,
  },
  server: {
    port: 5173,
    proxy: Object.fromEntries(
      API_PATHS.map((p) => [p, { target: "http://localhost:8080", changeOrigin: false }])
    ),
  },
});
