import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    // 5173 が使用中のときに、別の番号へ逃げずにエラーにする
    strictPort: true,
    proxy: {
      // /api で始まるリクエストは、Spring Boot に転送する
      '/api': 'http://127.0.0.1:8080',
    },
  },
});
