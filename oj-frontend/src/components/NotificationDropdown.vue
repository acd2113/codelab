<template>
  <el-popover
    ref="popperRef"
    placement="bottom-end"
    :width="360"
    trigger="click"
    @show="loadMessages"
    popper-class="notif-popover"
  >
    <template #reference>
      <span class="bell-trigger" :class="{ 'has-unread': badge > 0 }">
        <el-icon :size="20"><Bell /></el-icon>
        <span v-if="badge > 0" class="bell-badge">{{ badge > 99 ? '99+' : badge }}</span>
      </span>
    </template>

    <div class="notif-head">
      <span>消息</span>
      <div>
        <el-button link size="small" @click="pollCount">刷新</el-button>
        <el-button v-if="badge > 0" link size="small" @click="handleMarkAll">全部已读</el-button>
      </div>
    </div>

    <div v-if="loading" class="notif-loading">
      <div v-for="i in 3" :key="i" class="skeleton" style="height:48px;margin-bottom:8px"></div>
    </div>

    <div v-else-if="messages.length === 0" class="notif-empty">暂无消息</div>

    <div v-else class="notif-list">
      <div
        v-for="m in messages"
        :key="m.id"
        class="notif-item"
        :class="{ unread: !m.isRead }"
        @click="handleClick(m)"
      >
        <span class="notif-dot" v-if="!m.isRead"></span>
        <div class="notif-body">
          <p class="notif-text">
            <strong v-if="m.senderUsername">{{ m.senderUsername }}</strong>
            <span v-else-if="m.category === 'SYSTEM'">系统</span>
            {{ typeLabel(m) }}
          </p>
          <p class="notif-snippet" v-if="m.content">{{ m.content }}</p>
          <span class="notif-time">{{ formatTime(m.createTime) }}</span>
        </div>
      </div>
    </div>

    <div class="notif-foot">
      <router-link to="/notifications" @click="closePopover">查看全部消息 →</router-link>
    </div>
  </el-popover>
</template>

<script setup>
import { ref, watch, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { Bell } from '@element-plus/icons-vue'
import { fetchMessages, markRead, markAllRead, fetchUnreadCount } from '@/api/message'
import { useUserStore } from '@/stores/user'
import { useWebSocket } from '@/composables/useWebSocket'

const userStore = useUserStore()
const router = useRouter()

const messages = ref([])
const loading = ref(false)
const badge = ref(0)
let wsSub = null

// 实时监听 store 中的未读数变化（App.vue WebSocket 推送）
watch(() => userStore.unreadCount, (v) => { if (v > 0) badge.value = v })

const popperRef = ref(null)
function closePopover() { popperRef.value?.hide() }
function typeLabel(m) {
  if (m.category === 'SYSTEM') return m.content
  return { REPLY: '回复了你的帖子', LIKE: '赞了你', MENTION: '在评论中提到了你' }[m.type] || m.type
}

function formatTime(t) { return t ? new Date(t).toLocaleString('zh-CN') : '' }

async function loadMessages() {
  if (!userStore.isLoggedIn) return
  loading.value = true
  try {
    const res = await fetchMessages(null, 1, 10)
    messages.value = (res.messages || []).filter(m => !m.isRead).slice(0, 3)
    badge.value = (res.notifUnread || 0) + (res.systemUnread || 0) + (res.privateUnread || 0)
  } catch (e) { console.error('加载消息失败', e) }
  loading.value = false
}

let pollTimer = null
async function pollCount() {
  if (!userStore.isLoggedIn) return
  try {
    const res = await fetchUnreadCount()
    badge.value = (res.notifUnread || 0) + (res.systemUnread || 0) + (res.privateUnread || 0)
  } catch (e) { console.error('获取未读数失败', e) }
}

onMounted(() => {
  if (userStore.isLoggedIn) {
    pollCount()
    pollTimer = setInterval(pollCount, 30000)
    const { subscribeNotification } = useWebSocket()
    wsSub = subscribeNotification(Number(userStore.userId), () => { pollCount() })
  }
})

onUnmounted(() => {
  if (pollTimer) clearInterval(pollTimer)
  if (wsSub) { wsSub.unsubscribe(); wsSub = null }
})

async function handleClick(m) {
  try {
    if (!m.isRead) {
      await markRead(m.id)
      m.isRead = true
      badge.value = Math.max(0, badge.value - 1)
    }
    // 根据消息类型跳转
    if (m.postId) {
      router.push(`/discussion/${m.postId}`)
    } else if (m.category === 'SYSTEM') {
      router.push('/notifications?tab=SYSTEM')
    } else if (m.category === 'NOTIFICATION') {
      router.push('/notifications?tab=NOTIFICATION')
    } else if (m.senderUserId && m.senderUserId > 0) {
      router.push(`/notifications?with=${m.senderUserId}`)
    } else {
      router.push('/notifications')
    }
    closePopover()
  } catch (e) { console.error('操作失败', e) }
}

async function handleMarkAll() {
  try {
    await markAllRead()
    messages.value.forEach(m => m.isRead = true)
    badge.value = 0
  } catch (e) { console.error('全部已读失败', e) }
}
</script>

<style scoped>
.bell-trigger {
  position: relative; cursor: pointer; color: var(--color-text-secondary);
  display: flex; align-items: center; padding: 4px;
}
.bell-trigger:hover { color: var(--color-accent); }
.bell-trigger.has-unread { color: var(--color-text); }
.bell-badge {
  position: absolute; top: -2px; right: -4px;
  background: var(--color-accent); color: #fff; font-size: 10px; font-weight: 600;
  min-width: 16px; height: 16px; border-radius: 8px;
  display: flex; align-items: center; justify-content: center; padding: 0 4px;
}
.notif-head {
  display: flex; justify-content: space-between; align-items: center;
  padding: 8px 4px 8px; border-bottom: 1px solid var(--color-border);
  font-weight: 600; font-size: 14px;
}
.notif-list { max-height: 360px; overflow-y: auto; }
.notif-item {
  display: flex; align-items: flex-start; gap: 8px; padding: 10px 4px;
  border-bottom: 1px solid var(--color-border-light); cursor: pointer;
  transition: background var(--duration-fast);
}
.notif-item:hover { background: var(--color-bg); }
.notif-item.unread { background: var(--color-accent-light); }
.notif-dot { width: 8px; height: 8px; border-radius: 50%; background: var(--color-accent); margin-top: 6px; flex-shrink: 0; }
.notif-body { flex: 1; min-width: 0; }
.notif-text { font-size: 13px; margin: 0 0 2px; color: var(--color-text); }
.notif-snippet { font-size: 12px; color: var(--color-muted); margin: 0 0 2px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.notif-time { font-size: 11px; color: var(--color-muted); }
.notif-foot { padding: 8px 4px 0; text-align: center; font-size: 13px; }
.notif-foot a { color: var(--color-accent); }
.notif-loading { padding: 8px 4px; }
.notif-empty { padding: 24px; text-align: center; color: var(--color-muted); font-size: 13px; }
</style>
