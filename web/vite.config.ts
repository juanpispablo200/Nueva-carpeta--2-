import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react()],
  build: {
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (id.includes('node_modules/@supabase/')) return 'vendor-supabase'
          if (id.includes('node_modules/react-router')) return 'vendor-router'
          if (id.includes('node_modules/react-dom/') || id.includes('node_modules/react/')) return 'vendor-react'
        },
      },
    },
  },
  server: {
    host: '127.0.0.1',   // fuerza IPv4, evita el error EACCES con ::1
    port: 5173,
  },
})
