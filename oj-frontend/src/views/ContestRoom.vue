<template>
  <div class="cr-room">
    <ContestTopBar
      :title="contest.title || ''"
      :status="virtualWaiting ? 'UPCOMING' : (contest.status || '')"
      :remaining="remaining"
      :waiting="virtualWaiting"
      @exit="handleExit"
    />
    <ContestTabNav
      v-model="tab"
      :tabs="tabsWithBadges"
    />
    <div class="cr-body">
      <div v-if="isVirtual && !virtualStarted" class="cr-virtual-start">
        <div class="cr-virtual-card">
          <h2>{{ contest.title }}</h2>
          <p class="cr-virtual-info">虚拟参赛 — 模拟真实比赛环境</p>
          <div class="cr-virtual-meta">
            <span>题目: {{ problems.length }} 题</span>
            <span>时长: {{ contest.duration || 120 }} 分钟</span>
            <span>赛制: {{ contest.format || 'ACM' }}</span>
          </div>
          <div class="cr-virtual-time">
            <label>开始时间</label>
            <el-date-picker v-model="virtualStart" type="datetime" placeholder="选择开始时间" format="YYYY-MM-DD HH:mm" value-format="YYYY-MM-DDTHH:mm:ss" />
          </div>
          <button class="btn-primary" @click="startVirtual" :disabled="!virtualStart">开始虚拟参赛</button>
        </div>
      </div>

      <div v-if="virtualWaiting" class="cr-virtual-start">
        <div class="cr-virtual-card">
          <h2>{{ contest.title }}</h2>
          <p class="cr-virtual-info">{{ isVirtual ? '虚拟比赛即将开始' : '比赛即将开始，请耐心等待' }}</p>
          <div class="cr-virtual-countdown">{{ remaining }}</div>
          <div class="cr-virtual-meta">
            <span>题目: {{ problems.length }} 题</span>
            <span>时长: {{ contest.duration || 120 }} 分钟</span>
            <span>赛制: {{ contest.format || 'ACM' }}</span>
          </div>
          <div class="cr-virtual-meta" style="margin-top:8px">
            <span>开始时间: {{ formatTimeStr(virtualStartTime || contest.startTime) }}</span>
            <span>结束时间: {{ formatTimeStr(virtualEndTime || contest.endTime) }}</span>
          </div>
          <p v-if="!isVirtual && !isRegistered" style="margin-top:12px;color:var(--color-tle)">您尚未报名此比赛</p>
          <p v-else-if="!isVirtual && isRegistered" style="margin-top:12px;color:var(--color-ac)">已报名 ✓</p>
          <el-button v-if="isVirtual" @click="handleExit" size="small" style="margin-top:16px">取消</el-button>
        </div>
      </div>

      <template v-if="!virtualWaiting && (!isVirtual || virtualStarted)">
      <!-- 题目列表 -->
      <template v-if="tab === 'problems'">
        <ContestProblemList
          v-if="!activeProblemData && (isRegistered || isVirtual || contest.status === 'ENDED')"
          :problems="enrichedProblems"
          :showStatus="battleMode"
          @select="openProblem"
        />
        <p v-if="!activeProblemData && !isRegistered && !isVirtual && contest.status && contest.status !== 'ENDED'" style="padding:40px;text-align:center;color:var(--color-tle)">请先报名以查看题目列表</p>
        <ContestProblemView
          v-if="activeProblemData"
          :problem="activeProblemData"
          :samples="samples"
          :language="language"
          :code="code"
          :submitting="submitting"
          @back="goBackToProblemList"
          @submit="handleSubmit"
          @update:language="language = $event"
          @update:code="code = $event"
        />
      </template>

      <!-- 排名 -->
      <div v-if="tab === 'ranking'" class="cr-panel">
        <div v-loading="rankLoading" class="cr-panel-inner">
          <template v-if="contest.format === 'OI' && contest.status === 'RUNNING'">
            <div class="cr-empty">比赛结束后公布排名</div>
          </template>
          <template v-else>
            <div class="cr-scroll" v-if="rankData.length">
              <table class="standings">
                <thead>
                  <tr>
                    <th class="title" style="width:3rem">排名</th>
                    <th class="title" style="width:14rem">组织</th>
                    <th class="title" style="width:25rem">用户</th>
                    <th class="title" style="width:3rem">解题</th>
                    <th class="title" style="width:4rem">罚时</th>
                    <th
                      v-for="p in problems" :key="p.problemId"
                      class="success"
                      :style="{ width:'3rem', backgroundColor: probColor(p.alias), color: probTextColor(p.alias) }"
                    >
                      <div class="prob-hd">{{ p.alias }}</div>
                      <div class="prob-ac">{{ probAC(p.problemId) }}</div>
                    </th>
                  </tr>
                </thead>
                <tbody>
                  <tr
                    v-for="(r, i) in rankData" :key="r.userId"
                    :class="[rowMedal(i), i % 2 === 0 ? 'stand00' : 'stand01', { 'rank-mine': r.userId === userId }]"
                  >
                    <td :class="['stnd', rowMedal(i)]">{{ i + 1 }}</td>
                    <td :class="['stnd', i % 2 === 0 ? 'stand00' : 'stand01']">
                      <div class="org-cell">{{ r.team || 'NO Team' }}</div>
                    </td>
                    <td :class="['stnd', i % 2 === 0 ? 'stand00' : 'stand01']">
                      <span class="team-name">{{ r.username || '用户' + r.userId }}</span>
                    </td>
                    <td :class="['stnd', i % 2 === 0 ? 'stand00' : 'stand01']">{{ r.solved }}</td>
                    <td :class="['stnd', i % 2 === 0 ? 'stand00' : 'stand01']">{{ r.penalty }}</td>
                    <td
                      v-for="p in problems" :key="p.problemId"
                      :class="cellClass(r, p.problemId)"
                    >
                      <template v-if="cellData(r, p.problemId).show">
                        <div class="cell-sign">{{ cellData(r, p.problemId).sign }}</div>
                        <div class="cell-info">{{ cellData(r, p.problemId).info }}</div>
                      </template>
                    </td>
                  </tr>
                  <tr class="stat-row stat-0">
                    <td class="empty" colspan="4"></td>
                    <td class="stnd"><b>提交</b></td>
                    <td v-for="p in problems" :key="p.problemId" class="stnd"><b>{{ probTotal(p.problemId) }}</b></td>
                  </tr>
                  <tr class="stat-row stat-1">
                    <td class="empty" colspan="4"></td>
                    <td class="stnd"><b>尝试</b></td>
                    <td v-for="p in problems" :key="p.problemId" class="stnd">
                      <b>{{ probAttempted(p.problemId) }}</b>
                      <br><b>({{ pct(probAttempted(p.problemId), rankData.length) }})</b>
                    </td>
                  </tr>
                  <tr class="stat-row stat-0">
                    <td class="empty" colspan="4"></td>
                    <td class="stnd"><b>通过</b></td>
                    <td v-for="p in problems" :key="p.problemId" class="stnd">
                      <b>{{ probAC(p.problemId) }}</b>
                      <br><b>({{ pct(probAC(p.problemId), rankData.length) }})</b>
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>
            <div v-else class="cr-empty">暂无排名数据</div>
          </template>
        </div>
      </div>

      <!-- 我的提交 -->
      <div v-if="tab === 'mysubs'" class="cr-panel">
        <ContestMySubs
          :submissions="mySubs"
          :getAlias="getAlias"
        />
      </div>

      <!-- 公告 -->
      <div v-if="tab === 'announcements'" class="cr-panel">
        <ContestAnnouncements :announcements="announcements" />
      </div>
      </template>
    </div>
    <div v-if="contestEndedOverlay" class="cr-ended-overlay">
      <div class="cr-ended-card">
        <h2>比赛已结束</h2>
        <p>你的代码已自动提交，请点击下方按钮退出比赛。</p>
        <el-button type="primary" size="large" @click="handleExit">确定</el-button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, watch } from 'vue'
import { useRoute, useRouter, onBeforeRouteLeave } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { getContest, getAnnouncements, getSubmissionStats, getRanking, checkRegistration } from '@/api/contest'
import { getProblem, getSampleIO } from '@/api/problem'
import { submit } from '@/api/submission'
import ContestTopBar from '@/components/ContestTopBar.vue'
import ContestTabNav from '@/components/ContestTabNav.vue'
import ContestProblemList from '@/components/ContestProblemList.vue'
import ContestProblemView from '@/components/ContestProblemView.vue'
import ContestMySubs from '@/components/ContestMySubs.vue'
import ContestAnnouncements from '@/components/ContestAnnouncements.vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '@/api/index'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const contest = ref({})
const problems = ref([])
const tab = ref(route.query.tab || 'problems')
const remaining = ref('')
const announceCount = ref(0)
let timer = null

// Virtual contest
const isVirtual = ref(route.query.virtual === '1')
const virtualStarted = ref(false)
const virtualWaiting = ref(false)
const virtualStartTime = ref(null)
const virtualEndTime = ref(null)
const virtualStart = ref(formatLocalISO(next5Min()))
const contestEndedOverlay = ref(false)
function next5Min() {
  const d = new Date(); d.setSeconds(0); d.setMilliseconds(0)
  const m = d.getMinutes(); d.setMinutes(Math.ceil(m / 5) * 5)
  return d
}
function formatTimeStr(t) { if (!t) return ''; return new Date(t).toLocaleString('zh-CN') }
function formatLocalISO(d) {
  const pad = n => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth()+1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}:00`
}

// Stats
const stats = ref({})

// Problem detail
const activeProblemData = ref(null)
const samples = ref([])
const code = ref('')
const language = ref('java')
const submitting = ref(false)

// My subs
const mySubs = ref([])
const contestSubs = ref([])

// Ranking
const rankData = ref([])
const rankLoading = ref(false)

// Announcements
const announcements = ref([])
let announceTimer = null
const lastAnnounceCount = ref(0)

const battleMode = computed(() => contest.value.status === 'RUNNING' && registered.value)
const userId = computed(() => userStore.userId)

const tabsWithBadges = computed(() => [
  { key: 'problems', label: '题目列表' },
  { key: 'ranking', label: '排名' },
  { key: 'mysubs', label: '我的提交', badge: 0 },
  { key: 'announcements', label: '公告', badge: announceCount.value }
])

const enrichedProblems = computed(() =>
  problems.value.map(p => {
    const s = stats.value[p.problemId] || {}
    const status = probStatus(p.problemId)
    return { ...p, _acCount: s.ac || 0, _totalSubs: s.total || 0, _status: status }
  })
)

const registered = ref(false)

// Problem status
const probStatusMap = computed(() => {
  const map = {}
  for (const p of problems.value) {
    const subs = contestSubs.value.filter(s => s.problemId === p.problemId)
    if (subs.length === 0) { map[p.problemId] = 'none'; continue }
    if (subs.some(s => s.status === 'AC')) { map[p.problemId] = 'ac'; continue }
    map[p.problemId] = 'wa'
  }
  return map
})
function probStatus(pid) { return probStatusMap.value[pid] || 'none' }
function getAlias(pid) { return problems.value.find(p => p.problemId === pid)?.alias || '#' + pid }

// Countdown
function startVirtual() {
  if (!virtualStart.value) return
  const start = new Date(virtualStart.value)
  virtualStartTime.value = start.toISOString()
  const mins = contest.value.duration || 120
  const now = Date.now()
  if (start.getTime() <= now) {
    // Past time: start immediately
    virtualEndTime.value = new Date(now + mins * 60000).toISOString()
    virtualWaiting.value = false
  } else {
    // Future time: show countdown
    virtualEndTime.value = new Date(start.getTime() + mins * 60000).toISOString()
    virtualWaiting.value = true
  }
  virtualStarted.value = true
  updateRemaining()
  timer = setInterval(updateRemaining, 1000)
}
function updateRemaining() {
  let targetTime
  if (virtualWaiting.value && virtualStartTime.value) {
    // Waiting phase: countdown to start
    const startTime = new Date(virtualStartTime.value)
    if (Date.now() < startTime.getTime()) {
      targetTime = startTime
      remaining.value = hms(startTime.getTime() - Date.now())
      return
    }
    // Start time reached, begin contest
    virtualWaiting.value = false
    contest.value.status = 'RUNNING'
    targetTime = new Date(virtualEndTime.value || contest.value.endTime)
  } else if (virtualEndTime.value) {
    targetTime = new Date(virtualEndTime.value)
  } else if (contest.value.endTime) {
    targetTime = new Date(contest.value.endTime)
  }
  if (!targetTime) return
  const diff = targetTime.getTime() - Date.now()
  if (diff <= 0) { remaining.value = '已结束'; if (timer) clearInterval(timer); if (battleMode.value && !contestEndedOverlay.value) { contestEndedOverlay.value = true } return }
  remaining.value = hms(diff)
}
function hms(diff) {
  const h = Math.floor(diff / 3600000)
  const m = Math.floor((diff % 3600000) / 60000)
  const s = Math.floor((diff % 60000) / 1000)
  return `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
}

// Loaders
async function loadContestSubs() {
  try { contestSubs.value = await api.get(`/submission/contest/${contest.value.id}?userId=${userStore.userId}`) } catch (e) { console.error('加载比赛提交失败:', e) }
}

async function loadStats() {
  try { stats.value = await getSubmissionStats(contest.value.id) } catch (e) { console.error('加载提交统计失败:', e) }
}

async function loadMySubs() {
  await loadContestSubs()
  mySubs.value = [...contestSubs.value].sort((a, b) => new Date(b.submitTime) - new Date(a.submitTime))
}

async function loadAnnouncements() {
  try {
    const data = await getAnnouncements(contest.value.id)
    if (data.length > lastAnnounceCount.value) {
      announceCount.value = data.length - lastAnnounceCount.value
    }
    announcements.value = data
    lastAnnounceCount.value = data.length
  } catch (e) { console.error('加载公告失败:', e) }
}

async function loadRanking() {
  rankLoading.value = true
  try {
    const res = await getRanking(contest.value.id)
    rankData.value = res.ranking || []
    stats.value = res.stats || {}
  } catch (e) { console.error('加载排行榜失败:', e) }
  rankLoading.value = false
}

// Problem detail
async function openProblem(p, skipQuery) {
  try {
    activeProblemData.value = await getProblem(p.problemId)
    samples.value = await getSampleIO(p.problemId)
    code.value = ''
    if (!skipQuery) {
      router.replace({ query: { tab: 'problems', pid: p.problemId } })
    }
  } catch (e) { console.error('选择题目失败:', e) }
}

function goBackToProblemList() {
  activeProblemData.value = null
  samples.value = []
  router.replace({ query: { tab: 'problems' } })
}

// Submit
async function handleSubmit() {
  if (!code.value.trim()) { ElMessage.warning('请输入代码'); return }
  const pid = activeProblemData.value?.id
  if (!pid) { ElMessage.warning('请选择题目'); return }
  submitting.value = true
  try {
    await submit({ problemId: pid, userId: userStore.userId, language: language.value, code: code.value, contestId: contest.value.id })
    ElMessage.success('提交成功')
    await Promise.all([loadContestSubs(), loadStats()])
    mySubs.value = [...contestSubs.value].sort((a, b) => new Date(b.submitTime) - new Date(a.submitTime))
    tab.value = 'mysubs'
    announceCount.value = 0
  } catch (e) { console.error('提交失败:', e) }
  submitting.value = false
}

// Exit
function handleExit() {
  router.push(`/contest/${contest.value.id}`)
}

// Ranking helpers
const PROB_COLORS = ['#d23da2','#8d0fc8','#177ab1','#c86e14','#b52d85','#05dd24','#fa0909','#366507','#eb8c0e','#231cdf','#f1fa0a','#070202','#edece8']
function probColor(alias) { const idx = Math.max(0, (alias.charCodeAt(0)-65)) % PROB_COLORS.length; return PROB_COLORS[idx] }
function probTextColor(alias) { return ['#f1fa0a','#edece8','#05dd24'].includes(probColor(alias)) ? '#000' : '#fff' }
function probAC(pid) { return stats.value[pid]?.ac || 0 }
function probTotal(pid) { return stats.value[pid]?.total || 0 }
function probAttempted(pid) { return stats.value[pid]?.attempted || 0 }
function pct(a, b) { if (!b || b === 0) return '0%'; return Math.round(a / b * 100) + '%' }
function rowMedal(i) {
  const total = rankData.value.length
  if (total === 0) return ''
  const pct = i / total
  if (pct < 0.1) return 'gold'
  if (pct < 0.3) return 'silver'
  if (pct < 0.6) return 'bronze'
  return ''
}

function cellData(r, pid) {
  if (!r.details) return { show: false }
  const d = r.details[pid]
  if (!d) return { show: false }
  if (d.ac) return { show: true, sign: '+', info: `${d.attempts}/${d.acTime}` }
  if (d.attempts > 0) return { show: true, sign: '−', info: `${d.attempts}/--` }
  return { show: false }
}
function cellClass(r, pid) {
  if (!r.details) return 'stnd unattempted'
  const d = r.details[pid]
  if (!d) return 'stnd unattempted'
  if (d.ac && d.firstSolve) return 'stnd correct first-solve'
  if (d.ac) return 'stnd correct'
  if (d.attempts > 0) return 'stnd incorrect'
  return 'stnd unattempted'
}
function fmtPenalty(m) {
  if (!m && m !== 0) return '-'
  const h = Math.floor(m / 60), min = m % 60
  return h > 0 ? `${h}:${String(min).padStart(2,'0')}` : `${min}`
}

// Tab watchers
watch(tab, async (t) => {
  router.replace({ query: { tab: t } })
  if (!contest.value.id) return
  if (t === 'ranking') { await loadRanking() }
  if (t === 'mysubs') { await loadMySubs() }
  if (t === 'announcements') { announceCount.value = 0; await loadAnnouncements() }
})

// On escape key, exit if showing problem detail
function onKeydown(e) {
  // Ctrl+1..9 → switch problem
  if (e.ctrlKey && e.key >= '1' && e.key <= '9') {
    e.preventDefault()
    const idx = parseInt(e.key) - 1
    if (problems.value[idx]) {
      tab.value = 'problems'
      openProblem(problems.value[idx])
    }
    return
  }
  // Ctrl+Enter → submit
  if (e.ctrlKey && e.key === 'Enter') {
    e.preventDefault()
    if (activeProblemData.value && code.value.trim()) handleSubmit()
    return
  }
  // Escape → back to problem list
  if (e.key === 'Escape' && activeProblemData.value) {
    goBackToProblemList()
    return
  }
  // Ctrl+P → problems tab
  if (e.ctrlKey && e.key === 'p') { e.preventDefault(); tab.value = 'problems'; return }
  // Ctrl+A → announcements tab
  if (e.ctrlKey && e.key === 'a') { e.preventDefault(); tab.value = 'announcements'; return }
}

onMounted(async () => {
  try {
    const data = await getContest(route.params.id)
    contest.value = data.contest
    problems.value = data.problems

    if (data.contest.status === 'UPCOMING') {
      virtualWaiting.value = true
      virtualStartTime.value = data.contest.startTime
      virtualEndTime.value = data.contest.endTime
      isVirtual.value = false
      updateRemaining()
      timer = setInterval(updateRemaining, 1000)
      if (userStore.isLoggedIn) {
        try { const r = await checkRegistration(route.params.id, userStore.userId); registered.value = r?.registered || false } catch (e) { console.error('检查报名状态失败:', e) }
      }
      return
    }

    await Promise.all([
      loadContestSubs(),
      loadStats(),
      loadAnnouncements()
    ])
    mySubs.value = [...contestSubs.value].sort((a, b) => new Date(b.submitTime) - new Date(a.submitTime))
    lastAnnounceCount.value = announcements.value.length
    announceTimer = setInterval(loadAnnouncements, 30000) // 30秒轮询公告

    // Load tab-specific data
    if (tab.value === 'ranking') await loadRanking()
    if (tab.value === 'mysubs') await loadMySubs()

    // Restore problem detail from query
    if (route.query.pid) {
      tab.value = 'problems'
      const p = problems.value.find(x => String(x.problemId) === String(route.query.pid))
      if (p) await openProblem(p, true)
    }

    if (!isVirtual.value) {
      updateRemaining()
      timer = setInterval(updateRemaining, 1000)
    }
  } catch (e) {
    router.replace(`/contest/${route.params.id}`)
  }

  document.addEventListener('keydown', onKeydown)
})

onUnmounted(() => {
  if (timer) clearInterval(timer)
  if (announceTimer) clearInterval(announceTimer)
  document.removeEventListener('keydown', onKeydown)
})

onBeforeRouteLeave((to, from, next) => {
  ElMessageBox.confirm('确定要离开比赛吗？', '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(() => next()).catch(() => next(false))
})
</script>

<style scoped>
.cr-room {
  display: flex;
  flex-direction: column;
  height: 100vh;
  background: var(--color-bg);
  position: relative;
}
.cr-ended-overlay {
  position: fixed; inset: 0; z-index: 9999;
  background: rgba(0,0,0,0.5); display: flex;
  align-items: center; justify-content: center;
}
.cr-ended-card {
  background: var(--color-card); border-radius: 12px; padding: 40px;
  text-align: center; max-width: 400px; box-shadow: var(--shadow-lg);
}
.cr-ended-card h2 { margin: 0 0 8px; font-size: 22px; }
.cr-ended-card p { color: var(--color-muted); margin-bottom: 20px; }
.cr-body {
  flex: 1;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.cr-panel {
  flex: 1;
  overflow: hidden;
  display: flex;
  flex-direction: column;
}
.cr-panel-inner {
  flex: 1;
  overflow-y: auto;
}

/* Virtual start */
.cr-virtual-start { display: flex; align-items: center; justify-content: center; flex: 1; }
.cr-virtual-card {
  text-align: center; padding: 48px;
  border: 1px solid var(--color-border); border-radius: 12px;
  background: var(--color-card); max-width: 420px;
}
.cr-virtual-card h2 { margin: 0 0 8px; font-size: 20px; }
.cr-virtual-info { font-size: 14px; color: var(--color-muted); margin-bottom: 20px; }
.cr-virtual-meta { display: flex; gap: 16px; justify-content: center; margin-bottom: 20px; font-size: 13px; color: var(--color-text-secondary); }
.cr-virtual-time { margin-bottom: 20px; }
.cr-virtual-time label { display: block; font-size: 13px; color: var(--color-muted); margin-bottom: 6px; }
.cr-virtual-card .btn-primary { width: 100%; padding: 10px 0; font-size: 15px; }
.cr-virtual-countdown { font-family: var(--font-mono); font-size: 48px; font-weight: 700; color: var(--color-accent); margin: 16px 0; }

.cr-empty {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 200px;
  color: var(--color-muted);
  font-size: 14px;
}

/* Ranking table — same as ContestRanking */
.cr-scroll { overflow-x: auto; margin: 0 auto; border: 1px solid var(--color-border); border-radius: 6px; padding: 16px; width: fit-content; max-width: 100%; }
.standings {
  border-collapse: collapse;
  font-family: var(--font-mono); font-size: 12px;
}
.standings thead { position: sticky; top: 0; z-index: 99; }
.standings th.title {
  padding: 6px 4px; font-size: 11px; font-weight: 600;
  border-bottom: 2px solid var(--color-border); border-right: 1px solid #e5e7eb;
  white-space: nowrap; vertical-align: bottom;
  background: var(--color-bg); text-align: center;
}
.standings th.title:last-child { border-right: none; }
.standings th.success {
  text-align: center; vertical-align: middle; padding: 4px 2px; border-right: 1px solid rgba(255,255,255,0.2);
}
.standings th.success:last-of-type { border-right: none; }
.prob-hd { font-weight: 600; }
.prob-ac { font-size: 10px; opacity: 0.85; }

.stnd {
  padding: 4px 3px; border-bottom: 1px solid #e5e7eb; border-right: 1px solid #e5e7eb;
  text-align: center; vertical-align: middle; font-size: 12px;
}
.stnd:last-child { border-right: none; }
.stand00 { background: #fafbfc; }
.stand01 { background: #fff; }
.gold   { background: #fffdf5 !important; }
.silver { background: #f8fafc !important; }
.bronze { background: #fdf8f0 !important; }
.rank-mine { border-left: 3px solid var(--color-accent); }
.rank-mine td:first-child { padding-left: 1px; }

.org-cell { cursor: pointer; line-height: 1.3; max-width: 14rem; overflow: hidden; text-overflow: ellipsis; }
.team-name { display: inline-block; max-width: 25rem; overflow: hidden; text-overflow: ellipsis; cursor: pointer; }

.correct { background: #e6f7ed; }
.correct .cell-sign { color: #1a7f4b; }
.correct .cell-info { color: #4a9a6a; }
.incorrect { background: #fef0f0; }
.incorrect .cell-sign { color: #cf3c3c; }
.incorrect .cell-info { color: #c06060; }
.first-solve { background: #d4f5e0; }
.first-solve .cell-sign { color: #0d6b35; }
.unattempted { background: transparent; }
.cell-sign { font-weight: 700; line-height: 1.3; }
.cell-info { font-size: 10px; line-height: 1.3; }

.stat-row td { border-bottom: 1px solid #e5e7eb; padding: 4px 3px; font-weight: 700; }
.stat-0 { background: #f5f5f5; }
.stat-1 { background: #fafafa; }
.stat-0 .stnd, .stat-1 .stnd { font-size: 10px; line-height: 1.4; }
.empty { text-align: right; padding-right: 12px !important; }
</style>
