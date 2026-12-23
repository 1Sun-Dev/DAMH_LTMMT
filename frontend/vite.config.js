import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

const ROOT_DIR = path.dirname(fileURLToPath(import.meta.url));

// Một index.html, chuyển trang bằng React Router (src/App.jsx). Build ra ../web-dist để server Java phục vụ như file tĩnh.
export default defineConfig({
  plugins: [react()],
  resolve: { alias: { '~': path.resolve(ROOT_DIR, './src') } },
  server: { proxy: { '/ws': { target: 'ws://localhost:8080', ws: true } } },
  build: {
    outDir: '../web-dist',
    emptyOutDir: true,
    assetsInlineLimit: 0, // CSP của server chặn data: nên không nhúng file vào CSS
  },
});
