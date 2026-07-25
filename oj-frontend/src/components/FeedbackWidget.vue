<template>
  <div ref="rootRef" class="feedback-widget" :class="{ expanded }">
    <div class="capsule-toast" v-if="toast">{{ toast }}</div>

    <div class="capsule" @click.stop="toggle" v-if="!expanded">
      <svg class="capsule-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
        <path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/>
      </svg>
      <span class="capsule-text">{{ $t('feedback.placeholder') }}</span>
    </div>

    <div class="capsule expanded-capsule" v-else>
      <input
        ref="inputRef"
        v-model="text"
        class="capsule-input"
        :placeholder="$t('feedback.placeholder')"
        @keydown.enter.prevent="submit"
      />
      <button class="capsule-send" @click.stop="submit" :disabled="!text.trim()">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" width="18" height="18">
          <line x1="22" y1="2" x2="11" y2="13"/>
          <polygon points="22 2 15 22 11 13 2 9 22 2"/>
        </svg>
      </button>
    </div>
  </div>
</template>

<script setup>
import { ref, nextTick, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import api from '@/api/index'

const router = useRouter()
const userStore = useUserStore()

const rootRef = ref(null)
const expanded = ref(false)
const text = ref('')
const toast = ref('')
const inputRef = ref(null)

function toggle() {
  expanded.value = !expanded.value
  if (expanded.value) {
    nextTick(() => inputRef.value?.focus())
  }
}

function collapse() {
  expanded.value = false
  text.value = ''
}

function onClickOutside(e) {
  if (expanded.value && rootRef.value && !rootRef.value.contains(e.target)) {
    collapse()
  }
}

onMounted(() => document.addEventListener('click', onClickOutside))
onUnmounted(() => document.removeEventListener('click', onClickOutside))

let toastTimer = null
async function submit() {
  const msg = text.value.trim()
  if (!msg) return
  if (!userStore.isLoggedIn) {
    const from = window.location.pathname + window.location.search
    router.push('/login?redirect=' + encodeURIComponent(from))
    return
  }
  try {
    await api.post('/feedback', { content: msg })
    text.value = ''
    expanded.value = false
    showToast('谢谢反馈！')
  } catch {
    showToast('发送失败，请重试')
  }
}

function showToast(msg) {
  toast.value = msg
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => { toast.value = '' }, 2500)
}
</script>

<style scoped>
.feedback-widget {
  position: fixed;
  bottom: 32px;
  right: 32px;
  z-index: 999;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 10px;
}

/* 收起状态 — 胶囊 */
.capsule {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 20px;
  border-radius: 999px;
  background: var(--color-card);
  border: 1px solid var(--color-border);
  box-shadow: var(--shadow-card);
  cursor: pointer;
  transition: all var(--duration-normal) var(--ease-out);
  user-select: none;
}
.capsule:hover {
  box-shadow: var(--shadow-hover);
  border-color: var(--color-accent);
  transform: translateY(-1px);
}

.capsule-icon {
  width: 18px;
  height: 18px;
  color: var(--color-accent);
  flex-shrink: 0;
}

.capsule-text {
  font-size: 13px;
  color: var(--color-text-secondary);
  white-space: nowrap;
}

/* 展开状态 */
.expanded-capsule {
  display: flex;
  align-items: center;
  gap: 0;
  padding: 2px;
  padding-left: 18px;
  cursor: default;
  width: 320px;
}
.expanded-capsule:hover {
  border-color: var(--color-border);
  transform: none;
  box-shadow: var(--shadow-lg);
}

.capsule-input {
  flex: 1;
  border: none;
  outline: none;
  background: transparent;
  font-size: 14px;
  color: var(--color-text);
  padding: 10px 0;
  font-family: var(--font-ui);
}
.capsule-input::placeholder {
  color: var(--color-muted);
}

.capsule-send {
  flex-shrink: 0;
  width: 36px;
  height: 36px;
  border-radius: 50%;
  border: none;
  background: var(--gradient-brand);
  color: #fff;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: all var(--duration-fast) var(--ease-out);
}
.capsule-send:hover {
  transform: scale(1.08);
}
.capsule-send:disabled {
  opacity: 0.4;
  cursor: not-allowed;
  transform: none;
}

/* toast */
.capsule-toast {
  font-size: 12px;
  color: var(--color-text-secondary);
  background: var(--color-card);
  border: 1px solid var(--color-border);
  padding: 6px 14px;
  border-radius: 999px;
  box-shadow: var(--shadow-sm);
  animation: toastIn 0.25s var(--ease-out);
}
@keyframes toastIn {
  from { opacity: 0; transform: translateY(6px); }
  to { opacity: 1; transform: translateY(0); }
}
</style>
