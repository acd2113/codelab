import { createI18n } from 'vue-i18n'
import zh from './locales/zh'
import en from './locales/en'

const STORAGE_KEY = 'oj-lang'

function getSavedLocale() {
  try {
    const saved = localStorage.getItem(STORAGE_KEY)
    if (saved && (saved === 'zh' || saved === 'en')) return saved
  } catch (e) { /* localStorage 不可用 */ }
  return 'zh'
}

function saveLocale(locale) {
  try {
    localStorage.setItem(STORAGE_KEY, locale)
  } catch (e) { /* localStorage 不可用 */ }
}

const i18n = createI18n({
  legacy: false,
  locale: getSavedLocale(),
  fallbackLocale: 'zh',
  messages: { zh, en },
  silentTranslationWarn: true
})

export { STORAGE_KEY, saveLocale }
export default i18n
