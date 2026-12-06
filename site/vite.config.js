import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// relative paths: the site is served from the artifact's own files
export default defineConfig({
  base: "./",
  plugins: [react()],
  // Monolith on the web (../web) lives inside the site at #app: one copy of React for both
  resolve: { dedupe: ["react", "react-dom"] },
  server: { fs: { allow: [".."] } },
  build: {
    outDir: "dist", assetsInlineLimit: 0, chunkSizeWarningLimit: 2000,
    // fixed names: a republish replaces the same files; the web app stays in the same file
    rollupOptions: { output: { entryFileNames: "assets/app.js", chunkFileNames: "assets/[name].js", assetFileNames: "assets/[name][extname]", inlineDynamicImports: true } },
  },
});
