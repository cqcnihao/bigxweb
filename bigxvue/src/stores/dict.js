import { defineStore } from 'pinia'
import { getDictItems, getAllDict, refreshDictCache } from '@/api/dict'

const STORAGE_KEY = 'lang'

function detectLang() {
  return localStorage.getItem(STORAGE_KEY) || navigator.language || 'zh-CN'
}

export const useDictStore = defineStore('dict', {
  state: () => ({
    lang: detectLang(),
    items: {},
    loadedAt: {}
  }),
  getters: {
    getItems: (state) => (dictCode) => state.items[dictCode] || [],
    getLabel: (state) => (dictCode, itemCode, fallback = '-') => {
      const list = state.items[dictCode]
      if (!list || !list.length) return fallback
      const found = list.find(i => String(i.itemCode) === String(itemCode))
      return found ? found.label : fallback
    },
    isLoaded: (state) => (dictCode) => !!state.items[dictCode]
  },
  actions: {
    setLang(lang) {
      this.lang = lang
      localStorage.setItem(STORAGE_KEY, lang)
      this.clearCache()
    },
    async loadItems(dictCode, force = false) {
      if (!force && this.items[dictCode]) return this.items[dictCode]
      const res = await getDictItems(dictCode)
      const list = res.data || []
      this.items[dictCode] = list
      this.loadedAt[dictCode] = Date.now()
      return list
    },
    async loadAll(force = false) {
      if (!force && Object.keys(this.items).length > 0) return this.items
      const res = await getAllDict()
      const map = res.data || {}
      this.items = map
      const now = Date.now()
      Object.keys(map).forEach(k => { this.loadedAt[k] = now })
      return map
    },
    async refresh(dictCode) {
      await refreshDictCache(dictCode)
      if (dictCode) {
        delete this.items[dictCode]
        delete this.loadedAt[dictCode]
      } else {
        this.clearCache()
      }
    },
    clearCache() {
      this.items = {}
      this.loadedAt = {}
    }
  }
})