import { reactive, watch } from 'vue'

const STORAGE_KEY = 'oj-settings'

const DEFAULT_SETTINGS = {
  editor: {
    fontSize: 14,
    editorTheme: 'auto',   // 'auto' | 'vs' | 'vs-dark'
    tabSize: 4,
    wordWrap: 'on'
  },
  notification: {
    // F85 通知偏好
    notifyOnReply: true,
    notifyOnLike: true,
    notifyOnFollow: true
  },
  privacy: {
    // F86 隐私设置
    showOnlineStatus: true,
    showSubmissionCode: true,
  },
  timezone: {
    // F87 时区设置
    timezone: 'Asia/Shanghai'
  },
  appearance: {
    // F88 外观设置
    particleBg: true,
    particleSpeed: 1.0,
    particleCount: 1.0,
    gridOpacity: 1.0,
    pageTransition: 'algo'  // algo | binary | flip | zoom | slide | fade
  },
  shortcuts: {
    save: ['Ctrl', 'S'],
    undo: ['Ctrl', 'Z'],
    redo: ['Ctrl', 'Shift', 'Z'],
    bold: ['Ctrl', 'B'],
    italic: ['Ctrl', 'I'],
    underline: ['Ctrl', 'U'],
    link: ['Ctrl', 'K'],
    contest1: ['Ctrl', '1'],
    contest2: ['Ctrl', '2'],
    contest3: ['Ctrl', '3'],
    contest4: ['Ctrl', '4'],
    contest5: ['Ctrl', '5'],
    contest6: ['Ctrl', '6'],
    contest7: ['Ctrl', '7'],
    contest8: ['Ctrl', '8'],
    contest9: ['Ctrl', '9'],
    submit: ['Ctrl', 'Enter'],
    esc: ['Escape'],
    tabProb: ['Ctrl', 'P'],
    tabAnn: ['Ctrl', 'A'],
    search: ['Enter']
  }
}

function loadSettings() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (raw) {
      const parsed = JSON.parse(raw)
      return deepMerge(DEFAULT_SETTINGS, parsed)
    }
  } catch (e) {
    console.warn('无法解析 oj-settings，使用默认值', e)
  }
  return JSON.parse(JSON.stringify(DEFAULT_SETTINGS))
}

function deepMerge(defaults, saved) {
  const result = JSON.parse(JSON.stringify(defaults))
  for (const key of Object.keys(result)) {
    if (saved[key] && typeof saved[key] === 'object') {
      if (Array.isArray(result[key])) {
        // arrays: replace entirely
        result[key] = JSON.parse(JSON.stringify(saved[key]))
      } else if (!Array.isArray(result[key])) {
        for (const subKey of Object.keys(result[key])) {
          if (saved[key][subKey] !== undefined) {
            result[key][subKey] = JSON.parse(JSON.stringify(saved[key][subKey]))
          }
        }
      }
    }
  }
  return result
}

const settings = reactive(loadSettings())

// 自动持久化
watch(settings, (val) => {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(val))
}, { deep: true })

let instance = null

export function useSettings() {
  if (instance) return instance

  function resetSection(section) {
    if (DEFAULT_SETTINGS[section]) {
      settings[section] = JSON.parse(JSON.stringify(DEFAULT_SETTINGS[section]))
    }
  }

  function resetAll() {
    const defaults = JSON.parse(JSON.stringify(DEFAULT_SETTINGS))
    Object.keys(defaults).forEach(key => {
      settings[key] = defaults[key]
    })
  }

  function getEditorTheme(isDark) {
    const theme = settings.editor.editorTheme
    if (theme === 'auto') {
      return isDark ? 'vs-dark' : 'vs'
    }
    return theme
  }

  instance = { settings, resetSection, resetAll, getEditorTheme, STORAGE_KEY, DEFAULT_SETTINGS }
  return instance
}
