import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5300,
    proxy: {
      '/flow-jet': {
        target: 'http://127.0.0.1:9040',
        changeOrigin: true
      },
      '/flow_jet': {
        target: 'http://127.0.0.1:9040',
        changeOrigin: true
      }
    }
  }
})
