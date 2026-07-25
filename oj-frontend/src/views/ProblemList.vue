<template>
  <div class="page-container">
    <div class="list-header">
      <h1>题库</h1>
      <span class="result-count" v-if="!loading">共 {{ totalProblems }} 题</span>
      <span class="header-spacer"></span>
      <button v-if="sortBy" class="btn-reset" @click="resetSort">重置排序</button>
      <el-input
        v-model="searchText"
        placeholder="搜索题目…"
        size="small"
        clearable
        class="search-input"
        :prefix-icon="Search"
        @keyup.enter="currentPage=1;doSearch()"
        @clear="currentPage=1;doSearch()"
      />
    </div>

    <div class="problem-layout">
      <!-- 题目列表 -->
      <section class="problem-content">
        <div class="card problem-table-card" v-loading="loading">
          <table class="problem-table">
            <thead>
              <tr>
                <th class="col-id">#</th>
                <th class="col-title">题目</th>
                <th class="col-tags">标签</th>
                <th class="col-pass sortable" @click="toggleSort('pass')">
                  通过率
                  <span class="sort-arrow" v-if="sortBy === 'pass'">{{ sortDir === 'asc' ? '↑' : '↓' }}</span>
                </th>
                <th class="col-diff sortable" @click="toggleSort('diff')">
                  难度
                  <span class="sort-arrow" v-if="sortBy === 'diff'">{{ sortDir === 'asc' ? '↑' : '↓' }}</span>
                </th>
              </tr>
            </thead>
            <tbody>
              <tr v-if="!loading && sortedProblems.length === 0">
                <td colspan="5" class="empty-cell">没有找到匹配的题目</td>
              </tr>
              <tr
                v-for="p in sortedProblems" :key="p.id"
                class="problem-row"
                @click="$router.push(`/problem/${p.id}`)"
              >
                <td class="col-id">{{ p.id }}</td>
                <td class="col-title">{{ p.title }}</td>
                <td class="col-tags">
                  <span v-if="p.tags" class="tag-list">
                    <el-tag
                      v-for="tag in (p.tags || '').split(',').filter(Boolean).slice(0, 3)"
                      :key="tag" size="small" effect="plain"
                    >{{ tag }}</el-tag>
                  </span>
                  <span v-else class="no-tag">—</span>
                </td>
                <td class="col-pass">{{ passRates[p.id] != null ? passRates[p.id] + '%' : '—' }}</td>
                <td class="col-diff">
                  <span class="diff-badge" :class="'diff-' + (p.difficulty || 'EASY')">
                    {{ diffShort(p.difficulty) }}
                  </span>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <div class="pagination-wrap" v-if="totalProblems > pageSize">
          <el-pagination
            v-model:current-page="currentPage"
            :page-size="pageSize"
            :total="totalProblems"
            layout="prev, pager, next, sizes, total"
            :page-sizes="[20, 50, 100]"
            background
            @current-change="goToPage"
            @size-change="changePageSize"
          />
        </div>
      </section>

      <!-- 筛选侧栏 -->
      <aside class="filter-sidebar">
        <div class="card filter-card">
          <div class="filter-label">难度范围</div>
          <div class="range-row">
            <select v-model="minDifficulty" class="diff-select">
              <option value="">最低</option>
              <option value="EASY">简单</option>
              <option value="MEDIUM">中等</option>
              <option value="HARD">困难</option>
            </select>
            <span class="range-sep">—</span>
            <select v-model="maxDifficulty" class="diff-select">
              <option value="">最高</option>
              <option value="EASY">简单</option>
              <option value="MEDIUM">中等</option>
              <option value="HARD">困难</option>
            </select>
          </div>
          <button class="btn-apply" @click="applyDifficultyRange" style="margin-top:8px;width:100%;">应用</button>
          <div class="filter-divider"></div>
          <div class="filter-label">标签</div>
          <!-- 已选标签 -->
          <div class="selected-tags" v-if="pendingTags.length">
            <span v-for="t in pendingTags" :key="t" class="selected-tag">
              {{ t }}
              <button class="tag-remove" @click="removePendingTag(t)">&times;</button>
            </span>
          </div>
          <!-- 增加标签 -->
          <div class="tag-add-area">
            <span
              v-if="!tagDropdownOpen"
              class="tag-add-text"
              @click="tagDropdownOpen = true"
            >增加标签</span>
            <select
              v-else
              class="tag-select"
              @change="onTagSelect"
            >
              <option value="">选择标签...</option>
              <option v-for="t in availableTags" :key="t" :value="t">{{ t }}</option>
            </select>
          </div>
          <div class="btn-apply-wrap">
            <button class="btn-apply" @click="applyTags">应用</button>
          </div>
        </div>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Search } from '@element-plus/icons-vue'
import { listProblems, getTags, getPassRate, searchProblems } from '@/api/problem'

const route = useRoute()
const router = useRouter()

const problems = ref([])
const tags = ref([])
const passRates = ref({})
const totalProblems = ref(0)
const currentPage = ref(1)
const pageSize = ref(50)
const filterTags = ref([])
const pendingTags = ref([])
const tagDropdownOpen = ref(false)
const filterDifficulty = ref('')
// F42: 难度范围
const minDifficulty = ref('')
const maxDifficulty = ref('')
const appliedMinDiff = ref('')
const appliedMaxDiff = ref('')
const availableTags = computed(() => {
  return tags.value.filter(t => !pendingTags.value.includes(t))
})

function removePendingTag(tag) {
  pendingTags.value = pendingTags.value.filter(t => t !== tag)
}
function onTagSelect(e) {
  const tag = e.target.value
  if (tag && !pendingTags.value.includes(tag)) {
    pendingTags.value.push(tag)
  }
}
function applyTags() {
  filterTags.value = [...pendingTags.value]
  tagDropdownOpen.value = false
}
function resetSort() {
  sortBy.value = ''
  sortDir.value = 'desc'
}
function resetFilters() {
  filterDifficulty.value = ''
  pendingTags.value = []
  filterTags.value = []
  searchText.value = ''
  sortBy.value = ''
  sortDir.value = 'desc'
  tagDropdownOpen.value = false
}
const searchText = ref('')
const loading = ref(true)
const sortBy = ref('')
const sortDir = ref('desc')

function toggleSort(field) {
  if (sortBy.value === field) {
    sortDir.value = sortDir.value === 'asc' ? 'desc' : 'asc'
  } else {
    sortBy.value = field
    sortDir.value = 'desc'
  }
}

const sortedProblems = computed(() => {
  let list = [...filteredProblems.value]
  if (sortBy.value === 'pass') {
    list.sort((a, b) => {
      const pa = passRates.value[a.id] ?? 0
      const pb = passRates.value[b.id] ?? 0
      return sortDir.value === 'asc' ? pa - pb : pb - pa
    })
  }
  if (sortBy.value === 'diff') {
    const order = { EASY: 1, MEDIUM: 2, HARD: 3 }
    list.sort((a, b) => {
      const da = order[a.difficulty] || 2
      const db = order[b.difficulty] || 2
      return sortDir.value === 'asc' ? da - db : db - da
    })
  }
  return list
})

const diffOptions = [
  { value: '', label: '全部', cls: 'pill-all' },
  { value: 'EASY', label: '简单', cls: 'pill-easy' },
  { value: 'MEDIUM', label: '中等', cls: 'pill-medium' },
  { value: 'HARD', label: '困难', cls: 'pill-hard' },
]

function diffShort(d) { return { EASY: 'EZ', MEDIUM: 'MD', HARD: 'HD' }[d] || d }

const diffOrder = { EASY: 0, MEDIUM: 1, HARD: 2 }
const filteredProblems = computed(() => {
  return problems.value.filter(p => {
    // F42: 难度范围过滤（优先使用范围）
    if (appliedMinDiff.value || appliedMaxDiff.value) {
      const pd = diffOrder[p.difficulty] ?? 2
      const minD = appliedMinDiff.value ? (diffOrder[appliedMinDiff.value] ?? 0) : 0
      const maxD = appliedMaxDiff.value ? (diffOrder[appliedMaxDiff.value] ?? 2) : 2
      if (pd < minD || pd > maxD) return false
    } else if (filterDifficulty.value && p.difficulty !== filterDifficulty.value) {
      return false
    }
    if (filterTags.value.length > 0 && !filterTags.value.some(t => (p.tags || '').includes(t))) return false
    return true
  })
})

async function doSearch(page = 0) {
  loading.value = true
  try {
    if (searchText.value.trim()) {
      problems.value = await searchProblems(searchText.value.trim())
      totalProblems.value = problems.value.length
    } else {
      const params = { page, size: pageSize.value }
      if (appliedMinDiff.value) params.minDifficulty = appliedMinDiff.value
      if (appliedMaxDiff.value) params.maxDifficulty = appliedMaxDiff.value
      const res = await listProblems(params)
      problems.value = res.problems || []
      totalProblems.value = res.total || 0
    }
    passRates.value = {}
    const results = await Promise.allSettled(problems.value.map(p => getPassRate(p.id)))
    problems.value.forEach((p, i) => {
      if (results[i].status === 'fulfilled') passRates.value[p.id] = results[i].value
    })
    // Sync state to URL
    const q = {}
    if (searchText.value) q.search = searchText.value
    if (appliedMinDiff.value) q.min = appliedMinDiff.value
    if (appliedMaxDiff.value) q.max = appliedMaxDiff.value
    if (page >= 0) q.page = page + 1
    router.replace({ query: q })
  } catch (e) { console.error('搜索题目失败:', e) }
  finally { loading.value = false }
}

function goToPage(p) {
  currentPage.value = p
  doSearch(p - 1)
}

function changePageSize(s) {
  pageSize.value = s
  currentPage.value = 1
  doSearch(0)
}

function applyDifficultyRange() {
  appliedMinDiff.value = minDifficulty.value
  appliedMaxDiff.value = maxDifficulty.value
  currentPage.value = 1
  doSearch()
}

onMounted(async () => {
  try {
    try { tags.value = await getTags() } catch (e) { console.error('加载标签失败:', e) }
    const q = route.query
    if (q.search) searchText.value = q.search
    if (q.min) { appliedMinDiff.value = q.min; minDifficulty.value = q.min }
    if (q.max) { appliedMaxDiff.value = q.max; maxDifficulty.value = q.max }
    if (q.page) currentPage.value = parseInt(q.page) || 1
    await doSearch(currentPage.value - 1)
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.list-header {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: var(--spacing-item);
}
.list-header h1 {
  font-weight: 700;
  color: var(--color-text);
}
.result-count {
  font-family: var(--font-ui);
  font-size: 14px;
  color: var(--color-muted);
}
.header-spacer { flex: 1; }
.search-input {
  width: 240px;
}

/* Layout */
.problem-layout {
  display: grid;
  grid-template-columns: 1fr 240px;
  gap: var(--spacing-gap);
}
.filter-sidebar { min-width: 0; display: flex; flex-direction: column; gap: var(--spacing-gap); }
.problem-content { min-width: 0; }

/* Filter sidebar */
.filter-card { padding: 16px; border-radius: 10px; }
.filter-label {
  font-family: var(--font-ui);
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 1px;
  text-transform: uppercase;
  color: var(--color-accent);
  margin-bottom: 12px;
}
/* F42: 难度范围 */
.range-row {
  display: flex;
  align-items: center;
  gap: 6px;
}
.diff-select {
  flex: 1;
  padding: 6px 8px;
  border: 1px solid var(--color-border);
  border-radius: 6px;
  background: var(--color-card);
  font-family: var(--font-ui);
  font-size: 13px;
  color: var(--color-text);
  outline: none;
  cursor: pointer;
}
.diff-select:focus { border-color: var(--color-accent); }
.range-sep {
  font-family: var(--font-ui);
  font-size: 13px;
  color: var(--color-muted);
}

.diff-pills {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.diff-row {
  display: grid;
  grid-template-columns: 1fr 1fr 1fr;
  gap: 6px;
}
.diff-pill {
  padding: 7px 0;
  border-radius: 8px;
  border: 1px solid var(--color-border);
  background: var(--color-card);
  font-family: var(--font-ui);
  font-size: 13px;
  text-align: center;
  cursor: pointer;
  transition: all var(--duration-fast);
  color: var(--color-text-secondary);
}
.diff-pill:hover {
  border-color: var(--color-accent);
  color: var(--color-accent);
}
.diff-pill.active {
  color: #fff;
  border-color: transparent;
  font-weight: 600;
}

.pill-all.active { background: var(--color-accent); }
.pill-easy { color: var(--color-ac); }
.pill-easy:hover, .pill-easy.active { background: var(--color-ac); border-color: var(--color-ac); color: #fff; }
.pill-medium { color: var(--color-tle); }
.pill-medium:hover, .pill-medium.active { background: var(--color-tle); border-color: var(--color-tle); color: #fff; }
.pill-hard { color: var(--color-wa); }
.pill-hard:hover, .pill-hard.active { background: var(--color-wa); border-color: var(--color-wa); color: #fff; }
.filter-divider {
  height: 1px;
  background: var(--color-border-light);
  margin: 14px 0;
}

/* Selected tags */
.selected-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 8px;
}
.selected-tag {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 10px;
  border-radius: 12px;
  background: var(--color-purple-light);
  color: var(--color-purple);
  font-family: var(--font-ui);
  font-size: 12px;
  font-weight: 500;
}
.tag-remove {
  background: none;
  border: none;
  color: var(--color-purple);
  font-size: 14px;
  cursor: pointer;
  padding: 0 2px;
  line-height: 1;
  opacity: 0.6;
  transition: opacity var(--duration-fast);
}
.tag-remove:hover { opacity: 1; }

/* Add tag */
.tag-add-area { position: relative; }
.tag-add-text {
  font-family: var(--font-ui);
  font-size: 13px;
  color: var(--color-muted);
  cursor: pointer;
  transition: color var(--duration-fast);
}
.tag-add-text:hover { color: var(--color-accent); }

.tag-select {
  width: 100%;
  padding: 6px 10px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-card);
  font-family: var(--font-ui);
  font-size: 13px;
  color: var(--color-text);
  outline: none;
  cursor: pointer;
}
.tag-select:focus { border-color: var(--color-accent); }

/* Apply button */
.btn-apply-wrap {
  text-align: center;
  margin-top: 8px;
}
.btn-apply {
  padding: 4px 20px;
  background: none;
  color: var(--color-accent);
  border: 1px solid var(--color-border);
  border-radius: 4px;
  font-family: var(--font-ui);
  font-size: 12px;
  cursor: pointer;
  transition: border-color var(--duration-fast);
}
.btn-apply:hover { border-color: var(--color-accent); }

.btn-reset {
  padding: 4px 20px;
  background: none;
  color: var(--color-muted);
  border: 1px solid var(--color-border);
  border-radius: 4px;
  font-family: var(--font-ui);
  font-size: 12px;
  cursor: pointer;
  transition: border-color var(--duration-fast);
}
.btn-reset:hover { border-color: var(--color-muted); color: var(--color-text-secondary); }

/* Table */
.problem-table-card { padding: 0; border-radius: 10px; overflow: hidden; }
.problem-table tbody { transition: opacity 0.15s ease; }
.problem-table-card.is-loading .problem-table tbody { opacity: 0.4; }

.problem-table {
  width: 100%;
  border-collapse: collapse;
  font-family: var(--font-ui);
  font-size: 14px;
}
.problem-table thead {
  background: var(--color-bg);
  border-bottom: 2px solid var(--color-border);
}
.problem-table th {
  padding: 12px 16px;
  text-align: left;
  font-size: 12px;
  font-weight: 600;
  color: var(--color-muted);
  letter-spacing: 0.5px;
  text-transform: uppercase;
  white-space: nowrap;
}
.problem-table th.sortable {
  cursor: pointer;
  user-select: none;
  transition: color var(--duration-fast);
}
.problem-table th.sortable:hover { color: var(--color-accent); }
.sort-arrow { font-size: 11px; color: var(--color-accent); }

.problem-table td {
  padding: 12px 16px;
  border-bottom: 1px solid var(--color-border-light);
  vertical-align: middle;
}

.problem-row {
  cursor: pointer;
  transition: background var(--duration-fast);
}
.problem-row:hover { background: var(--color-accent-light); }

.col-id {
  width: 60px;
  font-family: var(--font-mono);
  font-size: 13px;
  color: var(--color-muted);
}
.col-title {
  min-width: 0;
  font-weight: 500;
  color: var(--color-text);
}
.problem-row:hover .col-title { color: var(--color-accent); }

.col-tags { width: 180px; }
.tag-list { display: flex; gap: 4px; flex-wrap: wrap; }
.no-tag { color: var(--color-muted); font-size: 13px; }

.col-pass {
  width: 80px;
  text-align: center;
  font-family: var(--font-mono);
  font-size: 13px;
  color: var(--color-text-secondary);
}

.col-diff { width: 60px; text-align: center; }

.empty-cell {
  text-align: center;
  padding: 40px 16px !important;
  color: var(--color-muted);
}

.diff-badge {
  font-family: var(--font-mono);
  font-size: 11px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: var(--radius-sm);
  letter-spacing: 0.3px;
}
.diff-EASY  { color: var(--color-ac);  background: var(--color-ac-light);  border: 1px solid rgba(16, 185, 129, 0.2); }
.diff-MEDIUM { color: var(--color-tle); background: var(--color-tle-light); border: 1px solid rgba(245, 158, 11, 0.2); }
.diff-HARD  { color: var(--color-wa); background: var(--color-wa-light); border: 1px solid rgba(239, 68, 68, 0.2); }

@media (max-width: 768px) {
  .problem-layout { grid-template-columns: 1fr; }
  .filter-sidebar { display: none; }
  .search-input { width: 160px; }
}

.pagination-wrap {
  display: flex;
  justify-content: center;
  margin-top: 16px;
  padding: 8px 0;
}
</style>
