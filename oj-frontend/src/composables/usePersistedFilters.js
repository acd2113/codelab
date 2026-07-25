import { watch, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

/**
 * Sync filter state to URL query params. Filters persist on refresh.
 * Usage: const { page, keyword, sort } = usePersistedFilters(['page','keyword','sort'])
 */
export function usePersistedFilters(keys) {
  const route = useRoute()
  const router = useRouter()

  const state = {}
  for (const k of keys) {
    state[k] = ref(route.query[k] || '')
  }

  let updating = false
  watch(() => ({ ...route.query }), () => {
    if (updating) return
    for (const k of keys) {
      if (route.query[k] !== undefined) state[k].value = route.query[k]
    }
  })

  function sync() {
    const q = { ...route.query }
    let changed = false
    for (const k of keys) {
      const v = state[k].value
      if (v) { q[k] = v; changed = true }
      else if (q[k]) { delete q[k]; changed = true }
    }
    if (changed) {
      updating = true
      router.replace({ query: q })
      setTimeout(() => { updating = false }, 50)
    }
  }

  return state
}
