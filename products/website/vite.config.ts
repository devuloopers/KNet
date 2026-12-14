import react from "@vitejs/plugin-react";
import { defineConfig } from "vite";

/** The web product bundles its own scene assets and projects the shared brand. */
export default defineConfig({
  publicDir: ".generated/public",
  plugins: [
    react(),
    {
      name: "knet-development-entry",
      apply: "serve",
      transformIndexHtml: () => [
        {
          tag: "script",
          attrs: { type: "module", src: "/src/development.tsx" },
          injectTo: "body",
        },
      ],
    },
  ],
  server: { port: 5174, strictPort: true, host: "127.0.0.1" },
  build: { target: "es2022", sourcemap: false },
});
