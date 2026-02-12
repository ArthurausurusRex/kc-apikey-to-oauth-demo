import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

export default defineConfig({
  plugins: [react()],
  server: {
    host: true,       // écoute 0.0.0.0 en conteneur si besoin
    port: 5173,
    strictPort: true
  }
});
