import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  server: {
    // Porta fixa: é a origem liberada no CORS do backend (gametime.cors.allowed-origins).
    port: 5173,
    strictPort: true,
  },
});
