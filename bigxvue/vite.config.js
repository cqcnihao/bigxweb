import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'
import path from 'path'

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd())
  return {
    plugins: [vue()],
    resolve: {
      alias: {
        '@': path.resolve(__dirname, 'src')
      }
    },
    server: {
      port: 5173,
      open: true,
      proxy: {
        '/auth': {
          target: env.VITE_GATEWAY_URL || 'https://localhost:8443',
          changeOrigin: true,
          secure: false
        },
        '/crypto': {
          target: env.VITE_GATEWAY_URL || 'https://localhost:8443',
          changeOrigin: true,
          secure: false
        },
        '/api': {
          target: env.VITE_GATEWAY_URL || 'https://localhost:8443',
          changeOrigin: true,
          secure: false
        },
        '/quartz': {
          target: env.VITE_GATEWAY_URL || 'https://localhost:8443',
          changeOrigin: true,
          secure: false
        },
        '/flow': {
          target: env.VITE_GATEWAY_URL || 'https://localhost:8443',
          changeOrigin: true,
          secure: false
        }
      }
    }
  }
})