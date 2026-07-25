import { onMounted, onUnmounted } from 'vue'
import { useSettings } from '@/composables/useSettings'

/**
 * Global keyboard shortcut handler.
 * Reads shortcuts from settings. Callbacks receive the matched action key.
 */
export function useShortcuts(handlers = {}) {
  const { settings } = useSettings()

  function keyString(e) {
    const parts = []
    if (e.ctrlKey || e.metaKey) parts.push('Ctrl')
    if (e.shiftKey) parts.push('Shift')
    if (e.altKey) parts.push('Alt')
    // Normalize key name
    let k = e.key
    if (k === 'Control' || k === 'Shift' || k === 'Alt' || k === 'Meta') return null
    if (k === ' ') k = 'Space'
    if (k.length === 1) k = k.toUpperCase()
    parts.push(k)
    return parts
  }

  function match(a, b) {
    if (a.length !== b.length) return false
    const sa = [...a].sort()
    const sb = [...b].sort()
    return sa.every((v, i) => sb[i] === v)
  }

  function onKeyDown(e) {
    const pressed = keyString(e)
    if (!pressed) return

    const shortcuts = settings.shortcuts
    for (const [action, keys] of Object.entries(shortcuts)) {
      if (match(pressed, keys)) {
        if (handlers[action]) {
          e.preventDefault()
          handlers[action]()
          return
        }
      }
    }
  }

  onMounted(() => document.addEventListener('keydown', onKeyDown))
  onUnmounted(() => document.removeEventListener('keydown', onKeyDown))
}
