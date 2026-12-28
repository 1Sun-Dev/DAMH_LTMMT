import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

const ROOT_DIR = path.dirname(fileURLToPath(import.meta.url));

// Một index.html, chuyển trang bằng React Router (src/App.jsx). Build ra ../web-dist để server Java phục vụ như file tĩnh.
export default defineConfig({
  plugins: [react()],
  resolve: { alias: { '~': path.resolve(ROOT_DIR, './src') } },
  // Bản dev ở cổng 5173 chuyển WebSocket, tải file lên và xem file sang server Java ở cổng 8080
  server: {
    proxy: {
      '/ws': { target: 'ws://localhost:8080', ws: true },
      '/upload': 'http://localhost:8080',
      '/files': 'http://localhost:8080',
    },
  },
  build: {
    outDir: '../web-dist',
    emptyOutDir: true,
    assetsInlineLimit: 0, // CSP của server chặn data: nên không nhúng file vào CSS
  },
});
