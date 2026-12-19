import { ref } from 'vue'

const STORAGE_KEY = 'jet-current-user'
const stored = typeof localStorage !== 'undefined'
  ? (localStorage.getItem(STORAGE_KEY) || localStorage.getItem('X-User-Id'))
  : ''
export const currentUser = ref(stored || 'smokeUser')

export function setCurrentUser(value) {
  currentUser.value = value || 'smokeUser'
  if (typeof localStorage !== 'undefined') {
    localStorage.setItem(STORAGE_KEY, currentUser.value)
    localStorage.setItem('X-User-Id', currentUser.value)
  }
}
