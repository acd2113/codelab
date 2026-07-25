<template>
  <div class="page-container">
    <div class="rank-header">
      <h1>排行榜</h1>
      <el-input v-model="keyword" placeholder="搜索用户 ID 或用户名..." clearable size="small" style="width:260px" @clear="searchRankings" @keyup.enter="searchRankings">
        <template #append><el-button @click="searchRankings">搜索</el-button></template>
      </el-input>
    </div>
    <div class="rank-layout">
      <section class="rank-main">
        <div class="card table-card" v-loading="loading">
          <table class="rank-table">
            <thead>
              <tr>
                <th>#</th>
                <th>用户</th>
                <th>AC 数 <span class="sort-arrows">
                  <span class="sa-up" :class="{ active: sortKey === 'acCount' && sortAsc }" @click.stop="setSort('acCount', true)"></span>
                  <span class="sa-down" :class="{ active: sortKey === 'acCount' && !sortAsc }" @click.stop="setSort('acCount', false)"></span>
                </span></th>
                <th>总提交 <span class="sort-arrows">
                  <span class="sa-up" :class="{ active: sortKey === 'totalSubmissions' && sortAsc }" @click.stop="setSort('totalSubmissions', true)"></span>
                  <span class="sa-down" :class="{ active: sortKey === 'totalSubmissions' && !sortAsc }" @click.stop="setSort('totalSubmissions', false)"></span>
                </span></th>
                <th>通过率 <span class="sort-arrows">
                  <span class="sa-up" :class="{ active: sortKey === 'passRate' && sortAsc }" @click.stop="setSort('passRate', true)"></span>
                  <span class="sa-down" :class="{ active: sortKey === 'passRate' && !sortAsc }" @click.stop="setSort('passRate', false)"></span>
                </span></th>
              </tr>
            </thead>
            <tbody>
              <tr v-if="!loading && sorted.length === 0">
                <td colspan="5" class="empty-cell">暂无排名数据</td>
              </tr>
              <tr v-for="(r, i) in sorted" :key="r.userId"
                  :class="{ 'rank-mine': r.userId === currentUserId }">
                <td class="td-rank">{{ r.rank }}</td>
                <td class="td-user">
                  <el-avatar :size="28" :src="r.avatar">{{ (r.account || '?')[0]?.toUpperCase() }}</el-avatar>
                  <router-link :to="`/profile/${r.userId}`">{{ r.account || '用户'+r.userId }}</router-link>
                </td>
                <td class="td-ac"><strong>{{ r.acCount }}</strong></td>
                <td class="td-total">{{ r.totalSubmissions }}</td>
                <td class="td-rate">{{ r.passRate }}%</td>
              </tr>
            </tbody>
          </table>
        </div>
        <div class="pagination-bar" v-if="total > 0">
          <div class="page-size-selector">
            每页
            <el-select v-model="pageSize" size="small" style="width:80px" @change="page=1;fetchRankings()">
              <el-option :value="10" label="10" />
              <el-option :value="20" label="20" />
              <el-option :value="50" label="50" />
            </el-select>
            条
          </div>
          <el-pagination
            v-model:current-page="page"
            :page-size="pageSize"
            :total="total"
            layout="prev, pager, next"
            background
            small
            @current-change="fetchRankings"
          />
        </div>
      </section>
      <aside class="rank-side">
        <div class="card side-card">
          <div class="side-label">我的排名</div>
          <div v-if="!userStore.isLoggedIn" class="side-empty">登录后查看</div>
          <div v-else-if="myRank" class="my-rank">
            <div class="my-rank-num">#{{ myRank.rank }}</div>
            <div class="my-rank-stats">
              <div class="my-stat"><span class="my-stat-val">{{ myRank.acCount }}</span><span class="my-stat-lbl">AC</span></div>
              <div class="my-stat"><span class="my-stat-val">{{ myRank.totalSubmissions }}</span><span class="my-stat-lbl">提交</span></div>
              <div class="my-stat"><span class="my-stat-val">{{ myRank.passRate }}%</span><span class="my-stat-lbl">通过率</span></div>
            </div>
          </div>
          <p v-else class="side-empty">暂无提交记录</p>
        </div>
        <div class="card side-card">
          <div class="side-label">排名统计</div>
          <div class="site-stats">
            <div class="ss-row">
              <span class="ss-val">{{ totalUsers }}</span>
              <span class="ss-lbl">注册用户</span>
            </div>
            <div class="ss-row">
              <span class="ss-val">{{ totalAC }}</span>
              <span class="ss-lbl">本页 AC 数</span>
            </div>
            <div class="ss-row">
              <span class="ss-val">{{ totalSubs }}</span>
              <span class="ss-lbl">总提交数</span>
            </div>
          </div>
        </div>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useUserStore } from '@/stores/user'
import { getRankings } from '@/api/rank'

const userStore = useUserStore()
const rankings = ref([])
const loading = ref(true)
const keyword = ref('')
const page = ref(1)
const pageSize = ref(10)
const total = ref(0)
const currentUserId = computed(() => userStore.userId)

const sortKey = ref(''); const sortAsc = ref(true)
function setSort(key, asc) {
  if (sortKey.value === key && sortAsc.value === asc) { sortKey.value = '' }
  else { sortKey.value = key; sortAsc.value = asc }
}
const sorted = computed(() => {
  if (!sortKey.value) return rankings.value
  const arr = [...rankings.value]
  arr.sort((a, b) => {
    const va = a[sortKey.value] ?? 0; const vb = b[sortKey.value] ?? 0
    const cmp = typeof va === 'number' && typeof vb === 'number' ? va - vb : String(va).localeCompare(String(vb))
    return sortAsc.value ? cmp : -cmp
  })
  return arr
})

const myRank = computed(() => {
  if (!currentUserId.value) return null
  return rankings.value.find(r => String(r.userId) === String(currentUserId.value)) || null
})
const totalUsers = computed(() => total.value)
const totalAC = computed(() => rankings.value.reduce((s, r) => s + (r.acCount || 0), 0))
const totalSubs = computed(() => rankings.value.reduce((s, r) => s + (r.totalSubmissions || 0), 0))

async function fetchRankings() {
  loading.value = true
  try {
    const data = await getRankings(page.value, pageSize.value, keyword.value)
    rankings.value = data.list || []
    total.value = data.total || 0
  } catch (e) { console.error('加载排行榜失败:', e) }
  finally { loading.value = false }
}

function searchRankings() {
  page.value = 1
  fetchRankings()
}

onMounted(() => { fetchRankings() })
</script>

<style scoped>
.rank-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
.rank-header h1 { margin: 0; }

.rank-layout {
  display: grid; grid-template-columns: 1fr 260px; gap: var(--spacing-gap);
  margin-top: var(--spacing-item);
}
.rank-main { min-width: 0; }
.rank-side { display: flex; flex-direction: column; gap: var(--spacing-gap); }

/* Table */
.table-card { padding: 0; border-radius: 10px; overflow: hidden; }
.rank-table { width: 100%; border-collapse: collapse; font-family: var(--font-ui); }
.rank-table thead { background: var(--color-bg); border-bottom: 2px solid var(--color-border); }
.rank-table th {
  text-align: left; padding: 12px 20px;
  font-size: 12px; font-weight: 600; color: var(--color-muted);
  letter-spacing: 0.5px; text-transform: uppercase;
  user-select: none;
}
.sort-arrows {
  display: inline-flex; flex-direction: column; vertical-align: middle;
  margin-left: 2px; cursor: default; user-select: none;
}
.sa-up, .sa-down {
  display: block; cursor: pointer;
  width: 0; height: 0;
  border-left: 4px solid transparent; border-right: 4px solid transparent;
}
th { user-select: none; }
.sa-up { border-bottom: 5px solid #c0c4cc; margin-bottom: 1px; }
.sa-down { border-top: 5px solid #c0c4cc; }
.sa-up:hover { border-bottom-color: var(--color-accent); }
.sa-down:hover { border-top-color: var(--color-accent); }
.sa-up.active { border-bottom-color: var(--color-accent); }
.sa-down.active { border-top-color: var(--color-accent); }
.rank-table td {
  padding: 12px 20px; border-bottom: 1px solid var(--color-border-light);
  font-size: 14px;
}
.rank-table tbody tr:last-child td { border-bottom: none; }
.rank-table tbody tr { transition: background var(--duration-fast); }
.rank-table tbody tr:hover { background: var(--color-accent-light); }
.rank-mine { background: var(--color-accent-light); border-left: 3px solid var(--color-accent); }
.rank-mine td:first-child { padding-left: 17px; }

.td-rank { width: 60px; text-align: center; font-weight: 600; color: var(--color-muted); }
.td-user { display: flex; align-items: center; gap: 8px; }
.td-user a { color: var(--color-text); font-weight: 500; }
.td-user a:hover { color: var(--color-accent); }
.td-ac strong { font-size: 15px; color: var(--color-ac); font-family: var(--font-mono); }
.td-total { color: var(--color-text-secondary); }
.td-rate { color: var(--color-text-secondary); }

/* Sidebar */
.side-card { padding: 18px 20px; border-radius: 10px; }
.side-label { font-family: var(--font-ui); font-size: 12px; font-weight: 600; letter-spacing: 1px; text-transform: uppercase; color: var(--color-accent); margin-bottom: 14px; }
.side-empty { color: var(--color-muted); font-size: 13px; }

.my-rank-num { font-size: 36px; font-weight: 700; color: var(--color-accent); font-family: var(--font-mono); margin-bottom: 16px; }
.my-rank-stats { display: flex; gap: 16px; }
.my-stat { text-align: center; }
.my-stat-val { display: block; font-size: 18px; font-weight: 700; color: var(--color-text); font-family: var(--font-mono); }
.my-stat-lbl { font-size: 11px; color: var(--color-muted); }

.site-stats { display: flex; flex-direction: column; gap: 12px; }
.ss-row { display: flex; justify-content: space-between; align-items: baseline; padding: 8px 0; border-bottom: 1px solid var(--color-border-light); }
.ss-row:last-child { border-bottom: none; }
.ss-val { font-size: 18px; font-weight: 700; color: var(--color-text); font-family: var(--font-mono); }
.ss-lbl { font-size: 12px; color: var(--color-muted); }

.empty-cell { text-align: center; padding: 40px !important; color: var(--color-muted); }

.pagination-bar { display: flex; justify-content: space-between; align-items: center; margin-top: 16px; padding: 0 4px; }
.page-size-selector { display: flex; align-items: center; gap: 6px; font-size: 13px; color: var(--color-muted); }

@media (max-width: 768px) {
  .rank-layout { grid-template-columns: 1fr; }
}
</style>
