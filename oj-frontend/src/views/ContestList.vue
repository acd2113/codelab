<template>
  <div class="page-container">
    <h1>竞赛</h1>

    <div class="contest-layout" v-loading="loading">
      <!-- 左侧主内容 -->
      <section class="contest-main">
        <!-- 进行中 / 即将开始 -->
        <section class="contest-section">
          <h2 class="section-title">进行中 / 即将开始</h2>
          <div class="card table-card" v-if="active.length">
            <table class="contest-table">
              <thead>
                <tr>
                  <th>竞赛名称</th>
                  <th>赛制</th>
                  <th>状态</th>
                  <th>倒计时</th>
                  <th>开始时间</th>
                  <th>结束时间</th>
                  <th>时长</th>
                  <th>报名</th>
                </tr>
              </thead>
              <tbody>
                <tr
                  v-for="c in active" :key="c.id"
                  class="contest-row"
                  :class="{ running: c.status === 'RUNNING', far: c.status === 'UPCOMING' && daysAway(c.startTime) > 2 }"
                  @click="$router.push(`/contest/${c.id}`)"
                >
                  <td class="col-title">{{ c.title }}</td>
                  <td><span class="cc-format">{{ c.format || 'ACM' }}</span></td>
                  <td>
                    <span class="cc-status" :class="[c.status, { far: daysAway(c.startTime) > 2 }]">
                      <span class="cc-dot" :class="'dot-'+c.status"></span>
                      {{ c.status === 'RUNNING' ? '进行中' : (daysAway(c.startTime) > 2 ? '未开始' : '即将开始') }}
                    </span>
                  </td>
                  <td>
                    <span class="cc-countdown" :class="{ far: c.status === 'UPCOMING' && daysAway(c.startTime) > 2 }" v-if="c.status === 'UPCOMING'">{{ countdownForCard(c.startTime) }}</span>
                    <span class="cc-countdown cc-countdown-live" v-if="c.status === 'RUNNING'">{{ countdownForCard(c.endTime) }}</span>
                  </td>
                  <td>{{ fmt(c.startTime) }}</td>
                  <td>{{ fmt(c.endTime) }}</td>
                  <td class="col-dur">{{ duration(c) }}</td>
                  <td><span class="cc-reg" v-if="joinedIds.has(c.id)">已报名</span></td>
                </tr>
              </tbody>
            </table>
          </div>
          <div v-else class="card" style="text-align:center;padding:32px;color:var(--color-muted)">比赛正在研究中，敬请期待</div>
        </section>

        <!-- 已结束 -->
        <section class="contest-section">
          <h2 class="section-title">已结束</h2>
          <div class="card table-card">
            <table class="contest-table">
              <thead>
                <tr>
                  <th>竞赛名称</th>
                  <th>状态</th>
                  <th>开始时间</th>
                  <th>结束时间</th>
                </tr>
              </thead>
              <tbody>
                <tr v-if="filteredEnded.length === 0">
                  <td colspan="4" class="empty-cell">比赛正在研究中，敬请期待</td>
                </tr>
                <tr
                  v-for="c in filteredEnded" :key="c.id"
                  class="contest-row ended"
                  @click="$router.push(`/contest/${c.id}`)"
                >
                  <td class="col-title">{{ c.title }}</td>
                  <td><el-tag type="info" size="small">已结束</el-tag></td>
                  <td>{{ fmt(c.startTime) }}</td>
                  <td>{{ fmt(c.endTime) }}</td>
                </tr>
              </tbody>
            </table>
          </div>
        </section>
      </section>

      <!-- 右侧栏 -->
      <aside class="contest-side">
        <div class="card side-card">
          <!-- 即将开始 -->
          <div class="side-section">
            <div class="side-label-row">
              <span class="side-label">即将开始</span>
              <span class="side-countdown" v-if="nearestUpcoming.length">{{ countdownHMS(nearestUpcoming[0].startTime) }}</span>
            </div>
            <div class="upcoming-list" v-if="nearestUpcoming.length">
              <div
                v-for="c in nearestUpcoming" :key="c.id"
                class="upcoming-item"
                @click="$router.push(`/contest/${c.id}`)"
              >
                <span class="upcoming-title">{{ c.title }}</span>
                <span class="upcoming-reg" :class="{ registered: joinedIds.has(c.id) }" v-if="userStore.isLoggedIn">
                  {{ joinedIds.has(c.id) ? '已报名' : '未报名' }}
                </span>
                <span class="upcoming-time">{{ fmt(c.startTime) }}</span>
              </div>
            </div>
            <p v-else class="side-empty">比赛正在研究中，敬请期待</p>
          </div>

          <!-- 筛选 -->
          <div class="side-section">
            <div class="side-label">筛选</div>
            <div class="filter-row">
              <div class="filter-item">
                <label class="filter-label">赛制</label>
                <select v-model="filterFormat" class="filter-select">
                  <option value="">全部</option>
                  <option value="ACM">ACM</option>
                  <option value="OI">OI</option>
                </select>
              </div>
              <div class="filter-item">
                <label class="filter-label">时间</label>
                <select v-model="filterFrom" class="filter-select">
                  <option value="">全部</option>
                  <option v-for="m in availableMonths" :key="m.value" :value="m.value">{{ m.label }}</option>
                </select>
              </div>
              <div class="filter-item" v-if="userStore.isLoggedIn">
                <label class="filter-label">状态</label>
                <select v-model="filterJoined" class="filter-select">
                  <option value="">全部</option>
                  <option value="yes">已报名</option>
                  <option value="no">未报名</option>
                </select>
              </div>
            </div>
          </div>
        </div>
      </aside>
    </div>

  </div>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { useUserStore } from '@/stores/user'
import { listContests, checkRegistration } from '@/api/contest'

const userStore = useUserStore()
const contests = ref([])
const loading = ref(true)
const filterFrom = ref('')
const filterFormat = ref('')
const filterJoined = ref('')
const joinedIds = ref(new Set())
const now = ref(Date.now())
let countdownTimer = null
const fmt = t => t ? new Date(t).toLocaleString('zh-CN') : '-'
function duration(c) {
  if (!c.startTime || !c.endTime) return ''
  const h = (new Date(c.endTime) - new Date(c.startTime)) / 3600000
  return h >= 24 ? `${Math.floor(h/24)}天` : `${Math.round(h)}h`
}

function daysAway(t) { if (!t) return 99; return (new Date(t).getTime() - Date.now()) / 86400000 }
function countdownForCard(t) {
  if (!t) return ''
  const diff = new Date(t).getTime() - now.value
  if (diff <= 0) return '已开始'
  const totalHours = diff / 3600000
  if (totalHours >= 48) return Math.floor(totalHours / 24) + ' 天'
  const h = Math.floor(diff / 3600000)
  const m = Math.floor((diff % 3600000) / 60000)
  const s = Math.floor((diff % 60000) / 1000)
  return `${String(h).padStart(2,'0')}:${String(m).padStart(2,'0')}:${String(s).padStart(2,'0')}`
}
function countdownHMS(t) {
  if (!t) return ''
  const diff = new Date(t) - now.value
  if (diff <= 0) return '00:00:00'
  const h = Math.floor(diff / 3600000)
  const m = Math.floor((diff % 3600000) / 60000)
  const s = Math.floor((diff % 60000) / 1000)
  return `${String(h).padStart(2,'0')}:${String(m).padStart(2,'0')}:${String(s).padStart(2,'0')}`
}

const active = computed(() => contests.value.filter(c => c.status === 'RUNNING' || c.status === 'UPCOMING'))
const upcoming = computed(() => contests.value.filter(c => c.status === 'UPCOMING').sort((a, b) => new Date(a.startTime) - new Date(b.startTime)))
const nearestUpcoming = computed(() => {
  if (!upcoming.value.length) return []
  const first = upcoming.value[0].startTime
  return upcoming.value.filter(c => c.startTime === first)
})
const ended = computed(() => contests.value.filter(c => c.status === 'ENDED'))

const filteredEnded = computed(() => {
  let list = ended.value
  if (filterFrom.value) {
    list = list.filter(c => {
      const d = new Date(c.startTime)
      const key = `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}`
      if (filterFrom.value && key < filterFrom.value) return false
      return true
    })
  }
  if (filterFormat.value) {
    list = list.filter(c => (c.format || 'ACM') === filterFormat.value)
  }
  if (filterJoined.value === 'yes') {
    list = list.filter(c => joinedIds.value.has(c.id))
  }
  if (filterJoined.value === 'no') {
    list = list.filter(c => !joinedIds.value.has(c.id))
  }
  return list
})

const availableMonths = computed(() => {
  const months = new Map()
  ended.value.forEach(c => {
    const d = new Date(c.startTime)
    const key = `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}`
    months.set(key, `${d.getFullYear()}年${d.getMonth()+1}月`)
  })
  return Array.from(months, ([value, label]) => ({ value, label }))
})

onMounted(async () => {
  try { contests.value = await listContests() } catch(e){ console.error('加载比赛列表失败:', e) }
  if (userStore.isLoggedIn) {
    for (const c of contests.value) {
      try {
        const r = await checkRegistration(c.id, userStore.userId)
        if (r.registered) joinedIds.value.add(c.id)
      } catch(e){ console.error('检查报名状态失败:', e) }
    }
  }
  loading.value = false
  countdownTimer = setInterval(() => { now.value = Date.now() }, 1000)
})

onBeforeUnmount(() => { if (countdownTimer) clearInterval(countdownTimer) })
</script>

<style scoped>
h1 { font-weight: 700; }

/* Layout */
.contest-layout {
  display: grid;
  grid-template-columns: 1fr 260px;
  gap: var(--spacing-gap);
  margin-top: var(--spacing-item);
}
.contest-main { min-width: 0; }
.contest-side { min-width: 0; display: flex; flex-direction: column; gap: var(--spacing-gap); }

.contest-section { margin-bottom: 24px; }
.contest-section:last-of-type { margin-bottom: 0; }

.section-title {
  font-size: 16px;
  font-weight: 600;
  color: var(--color-text);
  margin-bottom: 12px;
}

/* Shared status styles */
.cc-format {
  font-family: var(--font-mono); font-size: 11px; font-weight: 600;
  padding: 2px 8px; border-radius: 4px; background: var(--color-bg);
  color: var(--color-muted);
}
.cc-status { display: flex; align-items: center; gap: 6px; font-size: 13px; font-weight: 500; white-space: nowrap; }
.cc-status.far { color: var(--color-muted); }
.cc-status.far .dot-UPCOMING { background: var(--color-muted); animation: none; }
.cc-dot { width: 8px; height: 8px; border-radius: 50%; flex-shrink: 0; }
.dot-RUNNING { background: var(--color-ac); animation: pulse 2s infinite; }
.dot-UPCOMING { background: var(--color-tle); }
@keyframes pulse { 0%,100%{opacity:1} 50%{opacity:.3} }
.cc-reg { font-size: 12px; color: var(--color-ac); font-weight: 500; }
.cc-countdown { font-family: var(--font-mono); font-size: 13px; font-weight: 700; color: var(--color-tle); }
.cc-countdown.far { color: var(--color-muted); font-weight: 500; }
.cc-countdown-live { color: var(--color-ac); }

/* Table */
.table-card { padding: 0; border-radius: 10px; overflow: hidden; }
.contest-table { width: 100%; border-collapse: collapse; font-family: var(--font-ui); }
.contest-table thead { background: var(--color-bg); border-bottom: 2px solid var(--color-border); }
.contest-table th {
  text-align: left; padding: 12px 20px;
  font-size: 12px; font-weight: 600; color: var(--color-muted);
  letter-spacing: 0.5px; text-transform: uppercase; white-space: nowrap;
}
.contest-table td {
  padding: 14px 20px; border-bottom: 1px solid var(--color-border);
  font-size: 14px; color: var(--color-text); position: relative;
}
.contest-table td::after {
  content: ''; position: absolute; right: 0; top: 20%; bottom: 20%;
  width: 1px; background: var(--color-border);
}
.contest-table td:last-child::after { display: none; }
.contest-table tbody tr:last-child td { border-bottom: none; }
.contest-table th {
  position: relative;
}
.contest-table th::after {
  content: ''; position: absolute; right: 0; top: 20%; bottom: 20%;
  width: 1px; background: var(--color-border);
}
.contest-table th:last-child::after { display: none; }
.contest-row { cursor: pointer; transition: all var(--duration-fast); }
.contest-row:hover { background: var(--color-accent-light); }
.contest-row.running { background: rgba(16,185,129,0.03); }
.contest-row.far { }
.contest-row.ended { opacity: 0.6; }
.contest-row.ended:hover { opacity: 0.85; background: var(--color-accent-light); }
.col-title { font-weight: 500; }
.col-dur { font-weight: 600; color: var(--color-text-secondary); }
.empty-cell { text-align: center; padding: 32px 16px !important; color: var(--color-muted); font-size: 14px; }

/* Sidebar */
.side-card { padding: 16px; border-radius: 10px; }
.side-section { padding-bottom: 16px; margin-bottom: 16px; border-bottom: 1px solid var(--color-border-light); }
.side-section:last-child { padding-bottom: 0; margin-bottom: 0; border-bottom: none; }
.side-label-row { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
.side-label {
  font-family: var(--font-ui); font-size: 12px; font-weight: 600;
  letter-spacing: 1px; text-transform: uppercase; color: var(--color-accent);
}
.side-countdown {
  font-family: var(--font-mono); font-size: 14px; font-weight: 700;
  color: var(--color-accent);
}

/* Upcoming list */
.upcoming-list { display: flex; flex-direction: column; }
.upcoming-item {
  display: flex; flex-wrap: wrap; align-items: baseline; justify-content: space-between;
  padding: 10px 0; border-bottom: 1px solid var(--color-border-light);
  cursor: pointer;
}
.upcoming-item:last-child { border-bottom: none; }
.upcoming-item:hover .upcoming-title { color: var(--color-accent); }
.upcoming-title { font-size: 14px; font-weight: 500; color: var(--color-text); transition: color var(--duration-fast); flex: 1; }
.upcoming-reg { font-size: 12px; color: var(--color-muted); flex-shrink: 0; margin-left: 8px; }
.upcoming-reg.registered { color: var(--color-ac); }
.upcoming-time { display: block; width: 100%; font-size: 12px; color: var(--color-muted); margin-top: 2px; }
.side-empty { font-size: 13px; color: var(--color-muted); }

/* Filter selects */
.filter-row { display: flex; flex-direction: column; gap: 10px; }
.filter-item { display: flex; align-items: center; gap: 8px; }
.filter-label { font-size: 12px; color: var(--color-muted); flex-shrink: 0; min-width: 32px; }
.filter-select {
  width: 100%; padding: 7px 10px;
  border: 1px solid var(--color-border); border-radius: 8px;
  background: var(--color-card); font-family: var(--font-ui); font-size: 13px;
  color: var(--color-text); outline: none; cursor: pointer;
  appearance: none; background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='12' height='12' viewBox='0 0 12 12'%3E%3Cpath d='M3 5l3 3 3-3' fill='none' stroke='%2394a3b8' stroke-width='1.5'/%3E%3C/svg%3E");
  background-repeat: no-repeat; background-position: right 10px center; padding-right: 30px;
  transition: border-color var(--duration-fast);
}
.filter-select:focus { border-color: var(--color-accent); box-shadow: 0 0 0 2px var(--color-accent-light); }

/* Skeleton loading */
@keyframes shimmer { 0% { background-position: 200% 0; } 100% { background-position: -200% 0; } }
.ct-loading { display: grid; grid-template-columns: 1fr 260px; gap: var(--spacing-gap); margin-top: var(--spacing-item); }
.ct-sk-section { margin-bottom: 24px; }
.ct-sk-section-title { height: 18px; width: 180px; border-radius: 4px; margin-bottom: 14px; animation: shimmer 1.5s infinite; background: linear-gradient(90deg, var(--color-bg) 25%, var(--color-border) 50%, var(--color-bg) 75%); background-size: 200% 100%; }
.ct-sk-row { display: flex; align-items: center; gap: 20px; padding: 14px 20px; border-bottom: 1px solid var(--color-border-light); }
.ct-sk-row-short { gap: 30px; }
.ct-sk-line { height: 14px; border-radius: 4px; animation: shimmer 1.5s infinite; background: linear-gradient(90deg, var(--color-bg) 25%, var(--color-border) 50%, var(--color-bg) 75%); background-size: 200% 100%; }
.ct-sk-name { width: 200px; height: 16px; }
.ct-sk-fmt { width: 50px; }
.ct-sk-status { width: 70px; }
.ct-sk-timer { width: 90px; }
.ct-sk-time { width: 130px; }
.ct-sk-time2 { width: 130px; }
.ct-sk-dur { width: 50px; }
.ct-sk-reg { width: 50px; }
.ct-sk-name2 { width: 280px; height: 16px; }
.ct-sk-status2 { width: 60px; }
.ct-sk-time3 { width: 130px; }
.ct-sk-time4 { width: 130px; }

@media (max-width: 768px) {
  .contest-layout { grid-template-columns: 1fr; }
}
</style>
