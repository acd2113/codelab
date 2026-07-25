import { ref } from 'vue'

const STORAGE_KEY = 'codelab-theme'
const isDark = ref(localStorage.getItem(STORAGE_KEY) === 'dark')
let adminOverride = false

function applyTheme() {
  if (adminOverride) {
    document.documentElement.setAttribute('data-theme', 'light')
  } else {
    document.documentElement.setAttribute('data-theme', isDark.value ? 'dark' : 'light')
  }
}
applyTheme()

export function useTheme() {
  function toggle() {
    isDark.value = !isDark.value
    localStorage.setItem(STORAGE_KEY, isDark.value ? 'dark' : 'light')
    applyTheme()
  }

  /** 管理员后台强制亮色，不受全局主题切换影响 */
  function setAdminOverride(on) {
    adminOverride = on
    applyTheme()
  }

  return { isDark, toggle, setAdminOverride }
}
