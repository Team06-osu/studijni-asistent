import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import { VitePWA } from 'vite-plugin-pwa'

const backend = { target: 'http://localhost:8080', changeOrigin: false }

export default defineConfig({
  plugins: [
    react(),
    VitePWA({
      registerType: 'autoUpdate',
      manifest: {
        name: 'Studijní asistent',
        short_name: 'Asistent',
        description: 'Přehled důležitých školních e-mailů',
        lang: 'cs',
        start_url: '/',
        scope: '/',
        display: 'standalone',
        background_color: '#ffffff',
        theme_color: '#1f4ed8',
        icons: [
          { src: 'icon-192.png', sizes: '192x192', type: 'image/png' },
          { src: 'icon-512.png', sizes: '512x512', type: 'image/png' },
          { src: 'icon-maskable-512.png', sizes: '512x512', type: 'image/png', purpose: 'maskable' },
        ],
      },
      workbox: {
        // do cache jen samotná aplikace
        globPatterns: ['**/*.{html,js,css,png,svg,ico,woff2}'],
        // tyto cesty service worker nikdy nenahradí index.html
        navigateFallback: '/index.html',
        navigateFallbackDenylist: [/^\/api/, /^\/oauth2/, /^\/login/],
        cleanupOutdatedCaches: true,
        clientsClaim: true,
        skipWaiting: true,
        // záměrně žádné runtimeCaching → odpovědi z /api se nikdy neukládají
      },
    }),
  ],
  server: {
    port: 5173,
    strictPort: true,
    proxy: {
      '/api': backend,
      '/oauth2': backend,
      '/login/oauth2': backend,
    },
  },
  // preview na stejném portu, který máte povolený v Google Cloudu (OAuth redirect URI)
  preview: {
    port: 5173,
    strictPort: true,
  },
})