<template>
  <div class="heatmap">
    <div class="heatmap-wrap">
      <div class="heatmap-main">
        <div class="heatmap-months" :style="{ marginLeft: '24px' }">
          <span v-for="m in monthLabels" :key="m.key" class="hm-label" :style="{ gridColumn: m.col + ' / ' + (m.col + 1) }">{{ m.label }}</span>
        </div>
        <div class="heatmap-body">
          <div class="heatmap-days">
            <span style="grid-row:2">一</span>
            <span style="grid-row:4">三</span>
            <span style="grid-row:6">五</span>
          </div>
          <div class="heatmap-grid" :style="{ gridTemplateColumns: `repeat(${totalCols}, 12px)` }">
            <div v-for="cell in cells" :key="cell.date || Math.random()" class="heatmap-cell"
              :style="{ backgroundColor: cell.color }"
              :title="cell.date ? `${cell.date}: ${cell.count} 次提交` : ''" />
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({ history: { type: Array, default: () => [] }, months: { type: Number, default: 12 } })

const cells = computed(() => {
  const map = {}
  props.history.forEach(h => { map[h.date] = h.count })
  const result = []
  const now = new Date()
  const days = props.months * 30
  // Align to Sunday — fill leading empty cells
  const start = new Date(now); start.setDate(start.getDate() - days + 1)
  const startDow = start.getDay() // 0=Sun
  for (let i = 0; i < startDow; i++) {
    result.push({ date: '', count: 0, color: 'transparent' })
  }
  for (let i = 0; i < days; i++) {
    const d = new Date(now); d.setDate(d.getDate() - days + 1 + i)
    const ds = d.toISOString().split('T')[0]
    const c = map[ds] || 0
    result.push({
      date: ds, count: c,
      color: c === 0 ? '#ebedf0' : c <= 2 ? '#9be9a8' : c <= 5 ? '#40c463' : c <= 10 ? '#30a14e' : '#216e39'
    })
  }
  return result
})

const totalCols = computed(() => Math.ceil(cells.value.length / 7))

const monthLabels = computed(() => {
  const labels = []
  const now = new Date()
  const days = props.months * 30
  let currentMonth = -1
  for (let i = 0; i < days; i++) {
    const d = new Date(now); d.setDate(d.getDate() - days + 1 + i)
    const month = d.getMonth()
    const dom = d.getDate()
    if (month !== currentMonth && dom <= 7) {
      currentMonth = month
      const startDow = new Date(now); startDow.setDate(startDow.getDate() - days + 1)
      const offset = startDow.getDay()
      const col = Math.floor((offset + i) / 7) + 1
      labels.push({ key: `${d.getFullYear()}-${month}`, label: `${month + 1}月`, col })
    }
  }
  return labels
})
</script>

<style scoped>
.heatmap-wrap { overflow-x: auto; }
.heatmap { display: flex; flex-direction: column; align-items: center; }
.heatmap-main { display: inline-block; }
.heatmap-months { display: grid; gap: 2px; margin-bottom: 2px; padding-left: 0; }
.heatmap-body { display: flex; gap: 4px; }
.heatmap-days { display: grid; grid-template-rows: repeat(7, 12px); gap: 2px; font-size: 9px; color: var(--color-muted); flex-shrink: 0; }
.heatmap-days span { display: flex; align-items: center; height: 12px; }
.heatmap-months .hm-label { font-size: 10px; color: var(--color-muted); text-align: left; }
.heatmap-grid { display: grid; grid-auto-flow: column; grid-template-rows: repeat(7, 12px); gap: 2px; }
.heatmap-cell { width: 12px; height: 12px; border-radius: 0; }
.heatmap-legend { display: flex; align-items: center; justify-content: flex-end; gap: 4px; margin-top: 8px; font-family: var(--font-ui); font-size: 11px; color: var(--color-muted); }
.legend-swatch { width: 12px; height: 12px; border-radius: 0; }
</style>
