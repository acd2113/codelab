<template>
  <div v-if="hasError" class="error-boundary-overlay">
    <div class="error-boundary-card">
      <div class="error-icon">
        <svg viewBox="0 0 24 24" width="64" height="64" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round">
          <circle cx="12" cy="12" r="10" />
          <line x1="12" y1="8" x2="12" y2="12" />
          <line x1="12" y1="16" x2="12.01" y2="16" />
        </svg>
      </div>
      <h2 class="error-title">页面出错了</h2>
      <p class="error-message">{{ displayMessage }}</p>
      <div v-if="isDev && errorStack" class="error-details">
        <pre class="error-stack">{{ errorStack }}</pre>
      </div>
      <button class="retry-button" @click="retry">重新加载</button>
    </div>
  </div>
  <slot v-else />
</template>

<script setup>
import { ref, computed, onErrorCaptured, watch } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const hasError = ref(false)
const errorMessage = ref('')
const errorStack = ref('')
const errorKey = ref(0)

const isDev = computed(() => import.meta.env.DEV)

const displayMessage = computed(() => {
  if (isDev.value && errorMessage.value) {
    return errorMessage.value
  }
  return '页面遇到了意外错误，请尝试重新加载。如果问题持续存在，请联系管理员。'
})

// Reset error on route change so other pages can render
watch(() => route.fullPath, () => {
  hasError.value = false
  errorMessage.value = ''
  errorStack.value = ''
})

onErrorCaptured((err, instance, info) => {
  hasError.value = true
  errorMessage.value = err?.message || String(err)
  errorStack.value = err?.stack || ''
  console.error('[ErrorBoundary] 捕获到错误:', { err, info, component: instance?.$?.type?.__name || instance?.$?.type?.name || 'Unknown' })
  return false // 阻止错误继续向上传播
})

function retry() {
  hasError.value = false
  errorMessage.value = ''
  errorStack.value = ''
  errorKey.value++
}
</script>

<style scoped>
.error-boundary-overlay {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 60vh;
  padding: 2rem;
}

.error-boundary-card {
  background: var(--el-bg-color, #ffffff);
  border-radius: 12px;
  box-shadow: 0 4px 24px rgba(0, 0, 0, 0.08);
  padding: 3rem 2.5rem;
  text-align: center;
  max-width: 520px;
  width: 100%;
}

.error-icon {
  color: var(--el-color-warning, #e6a23c);
  margin-bottom: 1rem;
}

.error-title {
  font-size: 1.5rem;
  font-weight: 600;
  color: var(--el-text-color-primary, #303133);
  margin: 0 0 0.75rem 0;
}

.error-message {
  font-size: 0.95rem;
  color: var(--el-text-color-secondary, #606266);
  margin: 0 0 1.5rem 0;
  line-height: 1.6;
}

.error-details {
  text-align: left;
  margin-bottom: 1.5rem;
}

.error-stack {
  font-size: 0.8rem;
  font-family: 'Consolas', 'Courier New', monospace;
  color: var(--el-color-danger, #f56c6c);
  background: #fef0f0;
  border: 1px solid #fde2e2;
  border-radius: 6px;
  padding: 0.75rem 1rem;
  max-height: 200px;
  overflow-y: auto;
  white-space: pre-wrap;
  word-break: break-all;
  margin: 0;
}

.retry-button {
  display: inline-flex;
  align-items: center;
  gap: 0.4rem;
  padding: 0.6rem 1.8rem;
  font-size: 0.95rem;
  font-weight: 500;
  color: #fff;
  background: var(--el-color-primary, #409eff);
  border: none;
  border-radius: 8px;
  cursor: pointer;
  transition: background 0.2s;
}

.retry-button:hover {
  background: var(--el-color-primary-light-1, #66b1ff);
}

.retry-button:active {
  background: var(--el-color-primary-dark-2, #3a8ee6);
}
</style>
