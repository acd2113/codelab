<template>
  <button
    class="particle-toggle"
    :title="enabled ? '关闭粒子背景' : '开启粒子背景'"
    @click="toggle"
  >
    <span class="toggle-icon">{{ enabled ? '✦' : '◯' }}</span>
  </button>
</template>

<script setup>
import { computed } from 'vue'
import { useSettings } from '@/composables/useSettings'

const { settings } = useSettings()
const enabled = computed(() => settings.appearance.particleBg)

function toggle() {
  settings.appearance.particleBg = !settings.appearance.particleBg
}
</script>

<style scoped>
.particle-toggle {
  position: fixed;
  bottom: 80px;
  right: 32px;
  z-index: 99;
  width: 40px;
  height: 40px;
  border-radius: 50%;
  border: 1px solid var(--color-border);
  background: var(--color-card);
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 16px;
  transition: all 0.2s ease;
  box-shadow: var(--shadow-card);
  opacity: 0.75;
}
.particle-toggle:hover {
  opacity: 1;
  border-color: var(--color-accent);
  box-shadow: var(--shadow-hover);
  transform: scale(1.08);
}
.toggle-icon {
  line-height: 1;
  pointer-events: none;
}
<style>
html[data-theme="dark"] .particle-toggle {
  background: #1e293b;
  border-color: #334155;
  color: #e2e8f0;
}
html[data-theme="dark"] .toggle-icon {
  color: #e2e8f0;
}
html[data-theme="dark"] .particle-toggle:hover {
  border-color: #60a5fa;
  color: #60a5fa;
}
</style>
