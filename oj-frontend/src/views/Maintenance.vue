<template>
  <div class="not-found">
    <div class="not-found-card">
      <p class="not-found-equation">while (!available) { Paxos.await_consensus(); }</p>
      <h1>5<span class="not-found-accent">0</span>3</h1>
      <p class="not-found-message">服务暂不可用 — CAP 定理向一致性倾斜的瞬间。</p>
      <p class="not-found-hint">节点正在重配置中，共识达成后将自动恢复。</p>
      <el-button type="primary" @click="refresh">刷新页面</el-button>
    </div>
  </div>
</template>

<script setup>
function refresh() {
  window.location.reload()
}
</script>

<style scoped>
.not-found {
  display: flex;
  justify-content: center;
  align-items: center;
  min-height: 60vh;
  padding: var(--spacing-page);
}
.not-found-card {
  text-align: center;
  max-width: 420px;
}
.not-found-equation {
  font-family: var(--font-display);
  font-size: 18px;
  color: var(--color-muted);
  margin-bottom: 16px;
  letter-spacing: 2px;
}
.not-found-card h1 {
  font-family: var(--font-display);
  font-size: 72px;
  font-weight: 700;
  line-height: 1;
  margin-bottom: 16px;
  color: var(--color-text);
}
.not-found-accent {
  color: var(--color-accent);
}
.not-found-message {
  font-size: 15px;
  color: var(--color-text);
  margin-bottom: 8px;
  line-height: 1.8;
}
.not-found-hint {
  font-size: 13px;
  color: var(--color-muted);
  margin-bottom: 24px;
}
</style>
