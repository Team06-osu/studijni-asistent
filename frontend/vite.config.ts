import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// Vse jde pres jeden origin (localhost:5173): React + proxy na Spring Boot (localhost:8080).
// Diky tomu je session cookie i OAuth redirect na stejne adrese.
const backend = 'http://localhost:8080'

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
