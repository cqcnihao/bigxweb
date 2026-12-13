import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'
import AutoImport from 'unplugin-auto-import/vite'
import Components from 'unplugin-vue-components/vite'
import { ElementPlusResolver } from 'unplugin-vue-components/resolvers'
import path from 'path'

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd())
  return {
    plugins: [
      vue(),
      // F1：Element Plus 按需自动引入（模板组件 + JS API），dts 关闭避免生成额外声明文件
      AutoImport({
        resolvers: [ElementPlusResolver()],
        dts: false,
        // 生成 .eslintrc-auto-import.json 供 eslint.config.js 读取，
        // 避免自动注入的 ElMessage 等标识符被 ESLint no-undef 误报
        eslintrc: { enabled: true, globalsPropValue: 'readonly' }
      }),
      Components({
        resolvers: [ElementPlusResolver()],
        dts: false
      })
    ],
    resolve: {
      alias: {
        '@': path.resolve(__dirname, 'src')
      }
    },
    // F6：仅生产构建 drop console/debugger
    // 注意 vite 的 esbuild 配置对 dev 也会生效，必须按 mode 条件应用，否则本地调试看不到日志
    esbuild: mode === 'production' ? { drop: ['console', 'debugger'] } : undefined,
    server: {
      port: 5173,
      open: true,
      // F5：原 5 个重复代理条目改为数组循环生成
      proxy: Object.fromEntries(
        ['/auth', '/crypto', '/api', '/quartz', '/flow', '/ai', '/db-scheduler', '/db-scheduler-api'].map(prefix => [
          prefix,
          {
            target: env.VITE_GATEWAY_URL || 'https://localhost:8443',
            changeOrigin: true,
            secure: false
          }
        ])
      )
    },
    build: {
      rollupOptions: {
        output: {
          // F5：大体积依赖单独分包。注意用函数形式：对象形式会把 'element-plus' 主入口
          // （完整 barrel）强制拉入 chunk，反而破坏 tree-shaking，导致整库被打包
          manualChunks(id) {
            if (id.includes('node_modules')) {
              if (id.includes('element-plus') || id.includes('@element-plus')) return 'element-plus'
              if (id.includes('bpmn-js') || id.includes('@bpmn-io')) return 'bpmn-js'
            }
          }
        }
      }
    }
  }
})
