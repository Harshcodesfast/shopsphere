import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      '/user-api': { target: 'http://localhost:8081', changeOrigin: true, rewrite: (path) => path.replace(/^\/user-api/, '') },
      '/product-api': { target: 'http://localhost:8082', changeOrigin: true, rewrite: (path) => path.replace(/^\/product-api/, '') },
      '/order-api': { target: 'http://localhost:8083', changeOrigin: true, rewrite: (path) => path.replace(/^\/order-api/, '') },
    },
  },
});
