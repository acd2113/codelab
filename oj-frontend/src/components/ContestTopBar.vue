<template>
  <div class="contest-topbar">
    <button class="tb-back" @click="$emit('exit')">← 退出比赛</button>
    <h1 class="tb-title">{{ title }}</h1>
    <span class="tb-status-dot" :class="'dot-' + status"></span>
    <span class="tb-status-label">{{ statusLabel }}</span>
    <span class="tb-spacer"></span>
    <span class="tb-countdown">{{ remaining }}</span>
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  title: String,
  status: String,
  endTime: String,
  remaining: String,
  waiting: Boolean
})

defineEmits(['exit'])

const statusLabel = computed(() => {
  if (props.waiting) return '等待开始'
  return props.status === 'RUNNING' ? '进行中' : props.status === 'UPCOMING' ? '即将开始' : '已结束'
})
</script>

<style scoped>
.contest-topbar {
  display: flex;
  align-items: center;
  gap: 12px;
  height: 48px;
  padding: 0 16px;
  background: var(--color-card);
  border-bottom: 1px solid var(--color-border);
  flex-shrink: 0;
}
.tb-back {
  background: none;
  border: 1px solid var(--color-border);
  border-radius: 6px;
  padding: 4px 12px;
  font-family: var(--font-ui);
  font-size: 13px;
  color: var(--color-text-secondary);
  cursor: pointer;
  transition: all var(--duration-fast);
}
.tb-back:hover { border-color: var(--color-accent); color: var(--color-accent); }
.tb-title {
  font-size: 15px;
  font-weight: 600;
  margin: 0;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.tb-status-dot {
  width: 8px; height: 8px;
  border-radius: 50%;
  flex-shrink: 0;
}
.dot-RUNNING { background: var(--color-ac); animation: pulse 2s infinite; }
.dot-UPCOMING { background: var(--color-tle); }
.dot-ENDED { background: var(--color-muted); }
@keyframes pulse { 0%,100%{opacity:1} 50%{opacity:.3} }
.tb-status-label { font-size: 13px; color: var(--color-text-secondary); }
.tb-spacer { flex: 1; }
.tb-countdown {
  font-family: var(--font-mono);
  font-size: 20px;
  font-weight: 700;
  color: var(--color-accent);
}
</style>
