<template>
  <div class="not-found">
    <div class="not-found-card">
      <p class="not-found-equation">&#x222E; f(x) dx = <span class="not-found-zero">0</span></p>
      <h1>4<span class="not-found-accent">0</span>4</h1>
      <p class="not-found-message">此页如 NP 完备之题，虽可遍历而不可得。</p>
      <p class="not-found-hint">路径不在已知的集合中。</p>
      <el-button type="primary" @click="$router.push('/')">返回首页</el-button>
    </div>
  </div>
</template>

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
.not-found-zero {
  color: var(--color-accent);
  font-weight: 700;
  font-size: 22px;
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
