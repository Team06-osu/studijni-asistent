import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// Produkce: `./mvnw package` zabuildi frontend do jaru a vse bezi ze Spring Bootu (localhost:8080).
// Vyvoj (`npm run dev`): React z Vite (localhost:5173) + proxy na Spring Boot (localhost:8080).
// changeOrigin: false = backend vidi Host localhost:5173, takze OAuth redirect i presmerovani
// po prihlaseni zustanou na 5173 a session cookie je na stejne adrese.
const backend = { target: 'http://localhost:8080', changeOrigin: false }

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    strictPort: true,
    proxy: {
      '/api': backend,
      '/oauth2': backend,
      '/login/oauth2': backend,
    },
  },
})
