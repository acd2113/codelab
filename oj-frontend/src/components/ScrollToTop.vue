<template>
  <button class="scroll-top" :class="{ visible: show }" @click="scrollTop" title="回到顶部">
    <el-icon :size="16"><CaretTop /></el-icon>
  </button>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { CaretTop } from '@element-plus/icons-vue'

const show = ref(false)

function onScroll() {
  show.value = window.scrollY > 200
}

function scrollTop() {
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

onMounted(() => { window.addEventListener('scroll', onScroll, { passive: true }) })
onUnmounted(() => { window.removeEventListener('scroll', onScroll) })
</script>

<style scoped>
.scroll-top {
  position: fixed;
  bottom: 128px;
  right: 32px;
  z-index: 999;
  width: 40px;
  height: 40px;
  border-radius: 50%;
  border: 1px solid var(--color-border);
  background: var(--color-card);
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  opacity: 0;
  pointer-events: none;
  transition: opacity 0.2s, transform 0.2s;
  box-shadow: var(--shadow-card);
  color: var(--color-text-secondary);
}
.scroll-top.visible {
  opacity: 0.75;
  pointer-events: auto;
}
.scroll-top.visible:hover {
  opacity: 1;
  border-color: var(--color-accent);
  transform: translateY(-2px);
  box-shadow: var(--shadow-hover);
  color: var(--color-accent);
}
<style>
html[data-theme="dark"] .scroll-top {
  background: #1e293b;
  border-color: #334155;
  color: #94a3b8;
}
html[data-theme="dark"] .scroll-top:hover {
  border-color: #60a5fa;
  color: #60a5fa;
}
</style>

