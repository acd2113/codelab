<template>
  <div class="page-container">
    <div class="cr-head">
      <el-button link @click="$router.back()">← 返回</el-button>
      <span class="cr-head-spacer"></span>
      <span v-if="contest.format === 'OI' && contest.status === 'RUNNING'" class="cr-oi-hint">比赛结束后公布排名</span>
      <span class="cr-count" v-else-if="!loading">共 {{ ranking.length }} 人 · {{ lastRefresh ? '刷新于 ' + lastRefresh : '' }}</span>
    </div>
    <h1 style="text-align:center;margin-bottom:4px;">竞赛排名</h1>

    <div v-if="contest.format === 'OI' && contest.status === 'RUNNING'" class="card cr-wait-card">
      <div class="cr-wait-msg">OI 赛制排行榜将在比赛结束后自动公布</div>
    </div>

    <div v-else v-loading="loading">
      <div v-if="!loading && ranking.length" class="cr-scroll">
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
              v-for="(r, i) in ranking" :key="r.userId"
              :class="[rowMedal(i), i % 2 === 0 ? 'stand00' : 'stand01', { 'rank-mine': r.userId === currentUserId }]"
            >
              <td :class="['stnd', rowMedal(i)]">{{ i + 1 }}</td>
              <td :class="['stnd', i % 2 === 0 ? 'stand00' : 'stand01']">
                <div class="org-cell">{{ r.team || 'NO Team' }}</div>
              </td>
              <td :class="['stnd', i % 2 === 0 ? 'stand00' : 'stand01']">
                <span class="team-name">{{ r.username || '用户' + r.userId }}</span>
              </td>
              <td :class="['stnd', i % 2 === 0 ? 'stand00' : 'stand01']">{{ r.solved }}</td>
              <td :class="['stnd', i % 2 === 0 ? 'stand00' : 'stand01']">{{ r.penaltyDisplay || r.penalty }}</td>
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

            <!-- Statistics -->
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
                <br><b>({{ pct(probAttempted(p.problemId), ranking.length) }})</b>
              </td>
            </tr>
            <tr class="stat-row stat-0">
              <td class="empty" colspan="4"></td>
              <td class="stnd"><b>通过</b></td>
              <td v-for="p in problems" :key="p.problemId" class="stnd">
                <b>{{ probAC(p.problemId) }}</b>
                <br><b>({{ pct(probAC(p.problemId), ranking.length) }})</b>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <div v-if="!loading && ranking.length === 0" class="cr-empty">暂无排名数据</div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRoute } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { getContest, getRanking } from '@/api/contest'

const route = useRoute()
const userStore = useUserStore()
const ranking = ref([])
const stats = ref({})
const loading = ref(true)
const contest = ref({})
const problems = ref([])
const lastRefresh = ref('')
let pollTimer = null
const currentUserId = computed(() => userStore.userId)

const PROB_COLORS = ['#d23da2','#8d0fc8','#177ab1','#c86e14','#b52d85','#05dd24','#fa0909','#366507','#eb8c0e','#231cdf','#f1fa0a','#070202','#edece8']
function probColor(alias) { const idx = Math.max(0, (alias.charCodeAt(0)-65)) % PROB_COLORS.length; return PROB_COLORS[idx] }
function probTextColor(alias) { return ['#f1fa0a','#edece8','#05dd24'].includes(probColor(alias)) ? '#000' : '#fff' }
function probAC(pid) { return stats.value[pid]?.ac || 0 }
function probTotal(pid) { return stats.value[pid]?.total || 0 }
function probAttempted(pid) { return stats.value[pid]?.attempted || 0 }
function pct(a, b) { if (!b || b === 0) return '0%'; return Math.round(a / b * 100) + '%' }

function rowMedal(i) {
  const total = ranking.value.length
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
async function fetchRanking() {
  try {
    const res = await getRanking(route.params.id)
    ranking.value = res.ranking || []
    stats.value = res.stats || {}
    lastRefresh.value = new Date().toLocaleTimeString('zh-CN')
  } catch (e) { console.error('加载排行榜失败:', e) }
}

onMounted(async () => {
  try {
    const data = await getContest(route.params.id)
    contest.value = data.contest; problems.value = data.problems
    if (!(contest.value.format === 'OI' && contest.value.status === 'RUNNING')) {
      await fetchRanking()
      pollTimer = setInterval(fetchRanking, 30000)
    }
  } catch (e) { console.error('加载比赛排行失败:', e) }
  loading.value = false
})

onUnmounted(() => { if (pollTimer) clearInterval(pollTimer) })
</script>

<style scoped>
.cr-head { display: flex; align-items: center; margin-bottom: 4px; }
.cr-head-spacer { flex: 1; }
.cr-count { font-size: 13px; color: var(--color-muted); }
.cr-oi-hint { font-size: 13px; color: var(--color-tle); font-weight: 500; }
.cr-wait-card { padding: 60px 24px; text-align: center; margin-top: var(--spacing-item); border-radius: 10px; }
.cr-wait-msg { font-size: 16px; color: var(--color-muted); }
.cr-empty { padding: 48px; text-align: center; color: var(--color-muted); font-size: 14px; }

/* === XCPCIO Standings Table === */
.cr-scroll { overflow-x: auto; margin: var(--spacing-item) auto 0; border: 1px solid var(--color-border); border-radius: 6px; padding: 16px; width: fit-content; max-width: 100%; }
.standings {
  border-collapse: collapse;
  font-family: var(--font-mono); font-size: 12px;
}
.standings thead { position: sticky; top: 0; z-index: 99; }
.standings th.title {
  padding: 6px 4px; font-size: 11px; font-weight: 600;
  border-bottom: 2px solid var(--color-border); border-right: 1px solid var(--color-border);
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

/* Body cells */
.stnd {
  padding: 4px 3px; border-bottom: 1px solid #e5e7eb; border-right: 1px solid #e5e7eb;
  text-align: center; vertical-align: middle;
  font-size: 12px;
}
.stnd:last-child { border-right: none; }
.stand00 { background: var(--color-card); }
.stand01 { background: var(--color-bg); }
.stand10 { background: var(--color-card); }
.stand11 { background: var(--color-bg); }

/* Medal rows */
.gold   { background: var(--color-tle-light) !important; }
.silver { background: var(--color-bg) !important; }
.bronze { background: var(--color-wa-light) !important; }
.rank-mine { border-left: 3px solid var(--color-accent); }
.rank-mine td:first-child { padding-left: 1px; }

/* Special columns */
.org-cell { cursor: pointer; line-height: 1.3; max-width: 14rem; overflow: hidden; text-overflow: ellipsis; }
.team-name { display: inline-block; max-width: 25rem; overflow: hidden; text-overflow: ellipsis; cursor: pointer; }

/* Problem cells */
.correct { background: var(--color-ac-light); }
.correct .cell-sign { color: var(--color-ac); }
.correct .cell-info { color: var(--color-accent); }
.incorrect { background: var(--color-wa-light); }
.incorrect .cell-sign { color: var(--color-wa); }
.incorrect .cell-info { color: var(--color-wa); }
.first-solve { background: var(--color-ac-light); }
.first-solve .cell-sign { color: var(--color-ac); }
.unattempted { background: transparent; }
.cell-sign { font-weight: 700; line-height: 1.3; }
.cell-info { font-size: 10px; line-height: 1.3; }

/* Statistics rows */
.stat-row td { border-bottom: 1px solid var(--color-border); padding: 4px 3px; font-weight: 700; }
.stat-0 { background: var(--color-bg); }
.stat-1 { background: var(--color-card); }
.stat-0 .stnd, .stat-1 .stnd { font-size: 10px; line-height: 1.4; }
.empty { text-align: right; padding-right: 12px !important; }

.cr-empty-cell { text-align: center; padding: 40px !important; }

</style>
