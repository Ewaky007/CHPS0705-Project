import { defineConfig, loadEnv } from 'vite'
import react from '@vitejs/plugin-react'

// Les appels du frontend vers /api/... sont relayés vers l'API Kapture (Spring Boot).
// Pour viser une autre adresse : créer un fichier .env.local contenant
//   KAPTURE_API_URL=http://autre-machine:8080
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, '.', '')
  const proxy = {
    '/api': { target: env.KAPTURE_API_URL || 'http://localhost:8080', changeOrigin: true },
  }
  return {
    plugins: [react()],
    server: { proxy },
    preview: { proxy },
  }
})
