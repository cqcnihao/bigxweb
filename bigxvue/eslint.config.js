// F13：ESLint 扁平配置（ESLint 9 + eslint-plugin-vue，Vue3 基础推荐规则集）
import js from '@eslint/js'
import pluginVue from 'eslint-plugin-vue'
import globals from 'globals'
import { readFileSync } from 'node:fs'

// unplugin-auto-import 生成的全局标识符声明（vite.config.js 中 eslintrc.enabled），
// 构建后自动更新；文件不存在时降级为空集合
let autoImportGlobals = {}
try {
  autoImportGlobals = JSON.parse(
    readFileSync(new URL('./.eslintrc-auto-import.json', import.meta.url), 'utf-8')
  ).globals || {}
} catch {
  // ignore
}

export default [
  {
    ignores: ['dist/**', 'node_modules/**']
  },
  js.configs.recommended,
  ...pluginVue.configs['flat/essential'],
  {
    languageOptions: {
      ecmaVersion: 'latest',
      sourceType: 'module',
      globals: {
        ...globals.browser,
        ...globals.node,
        ...autoImportGlobals
      }
    },
    rules: {
      // 存量代码多为单词组件名（Login/Dashboard 等），放开避免一次性超范围整改
      'vue/multi-word-component-names': 'off',
      // 存量代码大量使用 `catch (e) { /* 忽略 */ }` 语义化空捕获，放开避免一次性超范围整改
      'no-empty': ['error', { allowEmptyCatch: true }],
      // 恢复 ESLint 8 默认行为：未使用的 catch 参数不报错；`_` 前缀参数表示有意占位（存量代码普遍存在）
      'no-unused-vars': ['error', { caughtErrors: 'none', argsIgnorePattern: '^_' }],
      // 存量 computed 存在副作用（BpmnDiagram），标记为警告待后续整改
      'vue/no-side-effects-in-computed-properties': 'warn'
    }
  }
]
