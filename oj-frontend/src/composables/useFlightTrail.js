import { ref } from 'vue'

const active = ref(false)
const pos = ref({ x: 0, y: 0 })

export function useFlightTrail() {
  return { active, pos }
}
