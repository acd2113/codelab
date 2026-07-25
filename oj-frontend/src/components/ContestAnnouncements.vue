<template>
  <div class="cann-wrap">
    <div v-if="announcements.length === 0" class="cann-empty">暂无公告</div>
    <div v-for="a in announcements" :key="a.id" class="cann-card">
      <div class="cann-head">
        <h3 class="cann-title">{{ a.title }}</h3>
        <span class="cann-time">{{ fmtTime(a.createTime) }}</span>
      </div>
      <p class="cann-body">{{ a.content }}</p>
    </div>
  </div>
</template>

<script setup>
defineProps({ announcements: Array })

function fmtTime(t) { return t ? new Date(t).toLocaleString('zh-CN') : '-' }
</script>

<style scoped>
.cann-wrap { flex: 1; overflow-y: auto; padding: 16px; }
.cann-card {
  padding: 16px;
  border: 1px solid var(--color-border);
  border-radius: 8px;
  margin-bottom: 12px;
  background: var(--color-card);
}
.cann-head { display: flex; justify-content: space-between; align-items: baseline; margin-bottom: 8px; }
.cann-title { font-size: 14px; font-weight: 600; margin: 0; color: var(--color-text); }
.cann-time { font-size: 12px; color: var(--color-muted); flex-shrink: 0; }
.cann-body { font-size: 14px; color: var(--color-text-secondary); margin: 0; line-height: 1.6; white-space: pre-wrap; }
.cann-empty { padding: 48px; text-align: center; color: var(--color-muted); font-size: 14px; }
</style>
