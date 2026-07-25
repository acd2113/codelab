<template>
  <div class="page-container" v-loading="loading">
    <!-- Hero Banner -->
    <div class="cd-banner" v-if="contest.id">
      <div class="cd-banner-top">
        <div>
          <h1 class="cd-title">{{ contest.title }}</h1>
          <div class="cd-meta">
            <el-tag :type="statusType" size="default">{{ statusLabel }}</el-tag>
            <span>{{ formatTime(contest.startTime) }} ~ {{ formatTime(contest.endTime) }}</span>
            <span v-if="contest.status === 'RUNNING'" class="cd-countdown">{{ remaining }}</span>
            <span>已报名 {{ regCount }} 人</span>
          </div>
        </div>
        <div class="cd-actions">
          <router-link :to="`/contest/${contest.id}/ranking`" class="btn-secondary">排名</router-link>
          <button
            v-if="contest.status === 'RUNNING' || soonToStart"
            class="btn-primary"
            @click="enterContest"
          >{{ soonToStart ? '进入等待' : '进入比赛' }}</button>
          <template v-if="contest.status === 'ENDED'">
            <button class="btn-primary" @click="enterContest">回顾比赛</button>
            <button class="btn-secondary" @click="enterVirtual">虚拟参赛</button>
          </template>
          <el-button @click="startDiscussion" type="primary" size="small">发起讨论</el-button>
        </div>
      </div>
    </div>

    <!-- Two-col layout -->
    <div class="cd-layout" v-if="contest.id">
      <section class="cd-left">
        <div class="card">
          <div class="cd-section-label">竞赛介绍</div>
          <MarkdownViewer :text="contest.description" />
        </div>
      </section>
      <aside class="cd-right">
        <div class="card cd-side-card">
          <div class="cd-side-label">当前状态</div>
          <div class="cd-status-badge">
            <span class="status-dot" :class="'dot-' + contest.status"></span>
            {{ statusLabel }}
          </div>
          <div class="cd-reg-actions">
            <button v-if="canRegister && userStore.isLoggedIn && !registered" class="btn-primary btn-full" @click="handleRegister" :disabled="regLoading">
              {{ regLoading ? '报名中...' : '立即报名' }}
            </button>
            <el-tag v-if="registered" type="success" size="large" class="cd-registered-tag">已报名</el-tag>
            <p v-if="!userStore.isLoggedIn" class="cd-login-hint">请先<router-link to="/login">登录</router-link></p>
          </div>
        </div>
        <div class="card cd-side-card">
          <div class="cd-side-label">比赛信息</div>
          <table class="cd-info-table"><tbody>
            <tr><td>编号</td><td>#{{ contest.id }}</td></tr>
            <tr><td>赛制</td><td>{{ contest.format || 'ACM' }}</td></tr>
            <tr><td>类型</td><td>{{ contest.type === 'PUBLIC' ? '公开赛' : '私有赛' }}</td></tr>
            <tr><td>开始</td><td>{{ formatTime(contest.startTime) }}</td></tr>
            <tr><td>结束</td><td>{{ formatTime(contest.endTime) }}</td></tr>
            <tr><td>时长</td><td>{{ duration }}</td></tr>
            <tr><td>报名</td><td>{{ regCount }} 人</td></tr>
          </tbody></table>
        </div>
        <div class="card cd-side-card" v-if="problems.length">
          <div class="cd-side-label">题目列表</div>
          <div class="cd-prob-list">
            <router-link v-for="p in problems" :key="p.problemId" :to="`/problem/${p.problemId}`" class="cd-prob-item">
              <span class="cd-prob-alias">{{ p.alias }}</span>
              <span class="cd-prob-title">{{ p.title }}</span>
            </router-link>
          </div>
        </div>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { getContest, registerContest, checkRegistration } from '@/api/contest'
import MarkdownViewer from '@/components/MarkdownViewer.vue'
import { ElMessage } from 'element-plus'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const contest = ref({})
const problems = ref([])
const loading = ref(true)
const registered = ref(false)
const regLoading = ref(false)
const regCount = ref(0)
const remaining = ref('')
let timer = null

const statusType = computed(() => contest.value.status === 'RUNNING' ? 'success' : contest.value.status === 'UPCOMING' ? 'warning' : 'info')
const statusLabel = computed(() => contest.value.status === 'RUNNING' ? '进行中' : contest.value.status === 'UPCOMING' ? '即将开始' : '已结束')
const soonToStart = computed(() => {
  return contest.value.status === 'UPCOMING' && !!contest.value.startTime
})
const canRegister = computed(() => {
  if (!contest.value.startTime) return false
  if (contest.value.status === 'UPCOMING') return true
  if (contest.value.status === 'RUNNING') {
    const elapsed = Date.now() - new Date(contest.value.startTime).getTime()
    return elapsed < 30 * 60 * 1000
  }
  return false
})
const duration = computed(() => {
  if (!contest.value.startTime || !contest.value.endTime) return '-'
  const h = (new Date(contest.value.endTime) - new Date(contest.value.startTime)) / 3600000
  return h >= 24 ? `${Math.floor(h / 24)}天${Math.round(h % 24)}小时` : `${Math.round(h)}小时`
})

function formatTime(t) { return t ? new Date(t).toLocaleString('zh-CN') : '-' }

function updateRemaining() {
  if (contest.value.status !== 'RUNNING' || !contest.value.endTime) return
  const diff = new Date(contest.value.endTime).getTime() - Date.now()
  if (diff <= 0) { remaining.value = '已结束'; return }
  const h = Math.floor(diff / 3600000), m = Math.floor((diff % 3600000) / 60000), s = Math.floor((diff % 60000) / 1000)
  remaining.value = `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
}

async function handleRegister() {
  regLoading.value = true
  try {
    const res = await registerContest(contest.value.id, userStore.userId)
    if (res.ok) { registered.value = true; regCount.value = res.count || regCount.value + 1; ElMessage.success(res.msg) } else { ElMessage.warning(res.msg) }
  } catch (e) { console.error('报名失败:', e) }
  regLoading.value = false
}

function enterContest() {
  router.push(`/contest/${contest.value.id}/room`)
}
function enterVirtual() {
  router.push(`/contest/${contest.value.id}/room?virtual=1`)
}
function startDiscussion() {
  router.push({ path: '/discussion', query: { contestId: route.params.id, contestName: contest.value?.title } })
}

onMounted(async () => {
  try {
    const data = await getContest(route.params.id)
    contest.value = data.contest
    problems.value = data.problems
    if (userStore.isLoggedIn) {
      const reg = await checkRegistration(contest.value.id, userStore.userId)
      registered.value = reg.registered
      regCount.value = reg.count
    } else {
      try {
        const reg = await checkRegistration(contest.value.id, 0)
        regCount.value = reg.count
      } catch (e) { console.error('检查报名人数失败:', e) }
    }
  } catch (e) { console.error('加载比赛详情失败:', e) }
  loading.value = false
  updateRemaining()
  timer = setInterval(updateRemaining, 1000)
})

onUnmounted(() => { if (timer) clearInterval(timer) })
</script>

<style scoped>
.cd-banner {
  margin-bottom: var(--spacing-gap);
  padding: var(--spacing-card);
  background: linear-gradient(135deg, var(--color-card) 0%, var(--color-accent-light) 100%);
  border: 1px solid var(--color-border);
  border-radius: 12px;
}
.cd-banner-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
}
.cd-title { margin: 0 0 8px; font-size: 24px; }
.cd-meta {
  display: flex;
  align-items: center;
  gap: 12px;
  font-family: var(--font-ui);
  font-size: 13px;
  color: var(--color-text-secondary);
  flex-wrap: wrap;
}
.cd-countdown {
  font-family: var(--font-mono);
  font-size: 20px;
  font-weight: 700;
  color: var(--color-accent);
}
.cd-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}
.btn-secondary {
  padding: 8px 20px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  font-family: var(--font-ui);
  font-size: 14px;
  font-weight: 500;
  color: var(--color-text-secondary);
  background: var(--color-card);
  cursor: pointer;
  text-decoration: none;
  display: inline-flex;
  align-items: center;
  transition: all var(--duration-fast);
}
.btn-secondary:hover { border-color: var(--color-accent); color: var(--color-accent); }

.cd-layout { display: grid; grid-template-columns: 1fr 280px; gap: var(--spacing-gap); }
.cd-section-label {
  font-family: var(--font-ui);
  font-size: 15px;
  font-weight: 700;
  color: var(--color-accent);
  margin-bottom: 12px;
}
.cd-side-card { padding: 18px 20px; border-radius: 10px; }
.cd-side-label {
  font-family: var(--font-ui);
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 1px;
  text-transform: uppercase;
  color: var(--color-accent);
  margin-bottom: 12px;
}
.cd-status-badge {
  display: flex; align-items: center; gap: 8px;
  font-size: 15px; font-weight: 600; color: var(--color-text);
  margin-bottom: 14px;
}
.status-dot { width: 10px; height: 10px; border-radius: 50%; flex-shrink: 0; }
.dot-RUNNING { background: var(--color-ac); animation: pulse 2s infinite; }
.dot-UPCOMING { background: var(--color-tle); }
.dot-ENDED { background: var(--color-muted); }
@keyframes pulse { 0%,100%{opacity:1} 50%{opacity:.3} }
.cd-reg-actions { display: flex; flex-direction: column; gap: 8px; }
.btn-full { width: 100%; padding: 10px 0; }
.cd-registered-tag { width: 100%; text-align: center; padding: 10px 0; }
.cd-login-hint { text-align: center; font-size: 13px; color: var(--color-muted); margin: 0; }
.cd-info-table { width: 100%; border-collapse: collapse; }
.cd-info-table td { padding: 8px 0; border-bottom: 1px solid var(--color-border-light); font-size: 13px; }
.cd-info-table td:first-child { color: var(--color-muted); width: 50px; }
.cd-info-table tr:last-child td { border-bottom: none; }
.cd-prob-list { display: flex; flex-direction: column; }
.cd-prob-item {
  display: flex; align-items: center; gap: 10px;
  padding: 8px 0; border-bottom: 1px solid var(--color-border-light);
}
.cd-prob-item:last-child { border-bottom: none; }
.cd-prob-alias {
  font-family: var(--font-mono); font-size: 13px; font-weight: 700;
  color: var(--color-accent); flex-shrink: 0; width: 24px;
}
.cd-prob-title {
  font-size: 13px; color: var(--color-text-secondary);
  white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
}

@media (max-width: 768px) {
  .cd-layout { grid-template-columns: 1fr; }
  .cd-banner-top { flex-direction: column; align-items: flex-start; }
}
</style>
