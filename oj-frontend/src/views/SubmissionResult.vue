<template>
  <div class="page-container">
    <div class="detail-layout" v-loading="loading">
      <section class="detail-left">
        <div class="card">
          <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px;">
            <el-button link @click="$router.back()">&larr; 返回</el-button>
            <router-link v-if="submission.problemId" :to="`/problem/${submission.problemId}`" style="font-size: 13px; color: var(--color-muted);">返回题目 &rarr;</router-link>
          </div>
          <h2>提交详情</h2>
          <div class="submission-meta" v-if="submission.id">
            <div class="meta-row"><span class="meta-label">题目</span><router-link :to="`/problem/${submission.problemId}`">#{{ submission.problemId }}</router-link></div>
            <div class="meta-row"><span class="meta-label">语言</span><span>{{ langLabel(submission.language) }}</span></div>
            <div class="meta-row"><span class="meta-label">提交时间</span><span>{{ formatTime(submission.submitTime) }}</span></div>
            <div class="meta-row"><span class="meta-label">状态</span><el-tag :type="statusType" size="default">{{ submission.status || 'PENDING' }}</el-tag></div>
            <div class="meta-row" v-if="submission.errorInfo"><span class="meta-label">错误信息</span><pre class="error-pre">{{ submission.errorInfo }}</pre></div>
          </div>
        </div>
        <div class="card" v-if="submission.code">
          <div class="code-head">
            <span class="code-label">源代码</span>
            <el-tag size="small">{{ langLabel(submission.language) }}</el-tag>
            <span class="header-spacer"></span>
            <el-button size="small" @click="copyCode">{{ copyLabel }}</el-button>
            <el-button size="small" @click="downloadCodeFile">下载</el-button>
            <el-button size="small" @click="openCompare">对比</el-button>
          </div>
          <pre class="code-block">{{ submission.code }}</pre>
        </div>
        <!-- F47: 我的历史统计 -->
        <div class="card" v-if="problemStats && problemStats.attempts > 0">
          <div class="code-head"><span class="code-label">我的历史</span></div>
          <div class="stats-grid">
            <div class="stat-item">
              <span class="stat-num">{{ problemStats.attempts || 0 }}</span>
              <span class="stat-label">尝试次数</span>
            </div>
            <div class="stat-item">
              <span class="stat-num">{{ problemStats.acCount || 0 }}</span>
              <span class="stat-label">AC次数</span>
            </div>
            <div class="stat-item" v-if="problemStats.bestTime != null">
              <span class="stat-num">{{ problemStats.bestTime }}</span>
              <span class="stat-label">最佳用时(ms)</span>
            </div>
            <div class="stat-item" v-if="problemStats.bestMemory != null">
              <span class="stat-num">{{ (problemStats.bestMemory / 1024).toFixed(1) }}MB</span>
              <span class="stat-label">最佳内存</span>
            </div>
            <div class="stat-item" v-if="problemStats.firstAcTime">
              <span class="stat-num stat-time">{{ formatTime(problemStats.firstAcTime) }}</span>
              <span class="stat-label">首次AC时间</span>
            </div>
          </div>
          <!-- F48: 提交时间分析 -->
          <div v-if="dailyStats.length > 0" class="time-analysis">
            <div class="time-analysis-head">
              <span class="time-analysis-title">提交时段分析</span>
              <span class="time-analysis-toggle" @click="timeGroupBy = timeGroupBy === 'day' ? 'week' : 'day'">
                {{ timeGroupBy === 'day' ? '按天' : '按周' }} ▼
              </span>
            </div>
            <div class="time-bars">
              <div v-for="(item, idx) in aggregatedStats" :key="idx" class="time-bar-row">
                <span class="time-bar-label">{{ item.label }}</span>
                <span class="time-bar-track">
                  <span class="time-bar-fill" :style="{width: item.pct + '%'}"></span>
                </span>
                <span class="time-bar-count">{{ item.count }}</span>
              </div>
            </div>
          </div>
        </div>
      </section>
      <section class="detail-right">
        <div class="card judging-card" v-if="isJudging">
          <div class="judging-header">
            <span class="judging-badge">判题中</span>
            <span class="judging-progress">第 {{ judgeProgress }} 个测试用例</span>
          </div>
          <el-progress :percentage="Math.round(judgePercent)" :stroke-width="6" :show-text="false" style="margin: 20px 0;" />
          <p class="judging-tip">判题进行时请勿关闭页面</p>
          <div class="judging-quote">
            <p class="quote-text">「{{ judgeQuote.text }}」</p>
            <p class="quote-author">&mdash; {{ judgeQuote.author }}</p>
          </div>
        </div>
        <div class="card" v-else-if="submission.status === 'CE'">
          <el-result icon="warning" title="编译错误" :sub-title="submission.errorInfo || '代码未能通过编译，请检查代码后重新提交。'">
            <template #extra>
              <router-link :to="`/problem/${submission.problemId}`">
                <el-button type="primary">返回题目</el-button>
              </router-link>
            </template>
          </el-result>
        </div>
        <div class="card" v-else-if="submission.testCaseResult">
          <div v-if="fromContest" class="contest-notice">比赛进行中，暂不显示测试用例详情</div>
          <TestCaseResult :testCaseResult="submission.testCaseResult" :hideDetails="fromContest" :finalStatus="submission.status" :problemId="submission.problemId" />
        </div>
        <div class="card" v-else><el-empty description="暂无结果" /></div>
      </section>
    </div>

    <!-- F46: 提交对比弹窗 -->
    <el-dialog v-model="compareVisible" title="提交对比" width="900px" @close="compareVisible = false">
      <div style="margin-bottom: 16px;">
        <el-select v-model="compareTargetId" placeholder="选择要对比的提交" filterable style="width: 400px;" @change="onCompareSelect">
          <el-option v-for="s in mySubmissions" :key="s.id" :label="`#${s.id} · ${s.status} · ${s.language} · ${formatTime(s.submitTime)}`" :value="s.id" :disabled="s.id === submission.id" />
        </el-select>
        <span style="margin-left: 12px; font-size: 13px; color: var(--color-muted);" v-if="compareDiff">{{ compareMeta }}</span>
      </div>
      <div class="diff-container" v-if="compareDiff" v-html="compareDiff"></div>
      <div v-else-if="compareLoading" style="text-align:center;padding:40px;"><el-icon class="is-loading"><Loading /></el-icon></div>
      <div v-else style="text-align:center;padding:40px;color:var(--color-muted);">请选择一个提交进行对比</div>
      <template #footer>
        <el-button @click="compareVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Loading } from '@element-plus/icons-vue'
import { getResult, downloadCode, getHistory, getMySubmissionsForProblem, compareSubmissions, getMyProblemStats } from '@/api/submission'
import TestCaseResult from '@/components/TestCaseResult.vue'
import { QUOTES } from '@/constants/quotes'

const route = useRoute()
const submission = ref({}); const loading = ref(true); let timer = null
const fromContest = computed(() => route.query.fromContest === '1')

const isJudging = computed(() => submission.value.status === 'PENDING')

const judgeData = computed(() => {
  if (!submission.value.testCaseResult) return { completed: 0, total: 0 }
  try {
    const d = typeof submission.value.testCaseResult === 'string'
      ? JSON.parse(submission.value.testCaseResult)
      : submission.value.testCaseResult
    return { completed: d.completed || 0, total: d.total || 0 }
  } catch (e) { return { completed: 0, total: 0 } }
})

const judgeProgress = computed(() => {
  const { completed, total } = judgeData.value
  if (!total) return '...'
  return `${completed + 1} / ${total}`
})

const judgePercent = computed(() => {
  const { completed, total } = judgeData.value
  if (!total) return 0
  return ((completed) / total) * 100
})

const judgeQuote = computed(() => {
  return QUOTES[Math.floor(Math.random() * QUOTES.length)]
})

const statusType = computed(() => {
  const m = { AC: 'success', WA: 'danger', TLE: 'warning', MLE: 'warning', RE: 'danger', CE: '', PE: 'warning', PENDING: 'info', SYSTEM_ERROR: 'danger' }
  return m[submission.value.status] || 'info'
})

function formatTime(t) { return t ? new Date(t).toLocaleString('zh-CN') : '-' }
function langLabel(l) { return { java: 'Java', cpp: 'C++', c: 'C', python: 'Python', go: 'Go' }[l] || l || '-' }

const copyLabel = ref('复制')
async function copyCode() {
  try {
    await navigator.clipboard.writeText(submission.value.code)
    copyLabel.value = '已复制'
    ElMessage.success('代码已复制到剪贴板')
    setTimeout(() => { copyLabel.value = '复制' }, 2000)
  } catch (e) {
    ElMessage.error('复制失败，请手动复制')
    setTimeout(() => { copyLabel.value = '复制' }, 2000)
  }
}

async function downloadCodeFile() {
  try {
    const blob = await downloadCode(submission.value.id)
    const url = window.URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    const extMap = { java: '.java', cpp: '.cpp', python: '.py' }
    const ext = extMap[submission.value.language] || '.txt'
    link.download = `submission-${submission.value.id}${ext}`
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
    window.URL.revokeObjectURL(url)
    ElMessage.success('代码下载成功')
  } catch (e) {
    ElMessage.error('下载失败')
  }
}

const MAX_RETRIES = 60 // 60次 × 500ms = 30秒超时
let retryCount = 0

// F47: 每题用户统计
const problemStats = ref(null)
// F48: 提交时间分析
const dailyStats = ref([])
const timeGroupBy = ref('day')

const aggregatedStats = computed(() => {
  if (!dailyStats.value.length) return []
  if (timeGroupBy.value === 'week') {
    // 按周聚合
    const weekMap = new Map()
    for (const d of dailyStats.value) {
      const dt = new Date(d.date)
      // 获取该日期所在周的周一
      const day = dt.getDay() || 7 // 周日=7
      const monday = new Date(dt)
      monday.setDate(dt.getDate() - day + 1)
      const key = monday.toISOString().slice(0, 10)
      weekMap.set(key, (weekMap.get(key) || 0) + d.count)
    }
    let items = Array.from(weekMap.entries()).map(([k, v]) => ({ label: k.slice(5), count: v }))
    items.sort((a, b) => a.label.localeCompare(b.label))
    if (items.length > 10) items = items.slice(-10)
    return withPct(items)
  }
  // 按天
  let items = dailyStats.value.map(d => ({ label: d.date.slice(5), count: d.count }))
  if (items.length > 14) items = items.slice(-14)
  return withPct(items)
})

function withPct(items) {
  const max = Math.max(...items.map(i => i.count), 1)
  return items.map(i => ({ ...i, pct: Math.round((i.count / max) * 100) }))
}

async function fetchResult() {
  try {
    submission.value = await getResult(route.params.id)
    if (submission.value.status !== 'PENDING') { if (timer) { clearInterval(timer); timer = null }; retryCount = 0 }
    // F47: 判题完成后加载统计
    if (submission.value.status !== 'PENDING' && submission.value.problemId) {
      try { problemStats.value = await getMyProblemStats(submission.value.problemId) } catch (e) { /* ignore */ }
      // F48: 加载提交时段统计
      try { dailyStats.value = await getHistory() } catch (e) { /* ignore */ }
    }
  } catch (e) { console.error('获取判题结果失败:', e) }
  retryCount++
  if (retryCount >= MAX_RETRIES) {
    if (timer) { clearInterval(timer); timer = null }
    loading.value = false
    ElMessage.warning('判题超时，请刷新页面查看结果')
  } else {
    loading.value = false
  }
}

// F46: 提交对比
const compareVisible = ref(false)
const compareTargetId = ref(null)
const compareDiff = ref('')
const compareLoading = ref(false)
const mySubmissions = ref([])
const compareMeta = computed(() => {
  if (!compareTargetId.value) return ''
  const s = mySubmissions.value.find(x => x.id === compareTargetId.value)
  return s ? `当前 #${submission.value.id} vs #${s.id} · ${s.status} · ${s.language}` : ''
})

async function openCompare() {
  compareVisible.value = true
  compareTargetId.value = null
  compareDiff.value = ''
  if (mySubmissions.value.length === 0 && submission.value.problemId) {
    try {
      mySubmissions.value = await getMySubmissionsForProblem(submission.value.problemId) || []
    } catch (e) { console.error('获取提交列表失败:', e) }
  }
}

async function onCompareSelect(id) {
  if (!id) { compareDiff.value = ''; return }
  compareLoading.value = true
  try {
    const res = await compareSubmissions(submission.value.id, id)
    const s1 = res.submission1 || { code: '', language: '', id: '' }
    const s2 = res.submission2 || { code: '', language: '', id: '' }
    compareDiff.value = computeLineDiff(s1.code || '', s2.code || '')
  } catch (e) { ElMessage.error('对比失败'); compareDiff.value = '' }
  compareLoading.value = false
}

function computeLineDiff(oldCode, newCode) {
  const oldLines = oldCode.split('\n')
  const newLines = newCode.split('\n')
  const maxLen = Math.max(oldLines.length, newLines.length)
  const lines = []
  for (let i = 0; i < maxLen; i++) {
    const oldL = oldLines[i] || ''
    const newL = newLines[i] || ''
    if (oldL === newL) {
      lines.push(`<div class="diff-line diff-equal">${escHtml(newL) || '&nbsp;'}</div>`)
    } else {
      if (oldL) lines.push(`<div class="diff-line diff-removed"><span class="diff-marker">-</span>${escHtml(oldL)}</div>`)
      if (newL) lines.push(`<div class="diff-line diff-added"><span class="diff-marker">+</span>${escHtml(newL)}</div>`)
    }
  }
  return lines.join('')
}

function escHtml(s) {
  return s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
}

onMounted(() => { fetchResult(); timer = setInterval(fetchResult, 500) })
onUnmounted(() => { if (timer) clearInterval(timer); retryCount = 0 })
</script>

<style scoped>
.detail-layout { display: grid; grid-template-columns: 42fr 58fr; gap: var(--spacing-gap); }
.detail-left, .detail-right { min-width: 0; display: flex; flex-direction: column; gap: var(--spacing-gap); }
.contest-notice { padding: 10px 14px; margin-bottom: 12px; background: var(--color-tle-light); border: 1px solid var(--color-tle); border-radius: 6px; font-size: 13px; color: var(--color-text-secondary); }
.code-head { display: flex; align-items: center; gap: 10px; margin-bottom: 12px; }
.header-spacer { flex: 1; }
.code-label { font-size: 14px; font-weight: 700; color: var(--color-text); }
.code-block {
  background: var(--color-bg); padding: 16px; border-radius: var(--radius-md);
  font-family: var(--font-mono); font-size: 13px; line-height: 1.7;
  white-space: pre-wrap; word-break: break-all; max-height: 500px; overflow-y: auto;
  border: 1px solid var(--color-border);
}
.submission-meta { margin-top: 12px; }
.meta-row { display: flex; align-items: baseline; gap: 12px; padding: 8px 0; border-bottom: 1px solid var(--color-border); }
.meta-label { font-family: var(--font-ui); font-size: 13px; color: var(--color-muted); min-width: 70px; }
.error-pre { background: var(--color-wa-light); color: var(--color-wa); padding: 12px; border-radius: var(--radius-md); font-size: 13px; line-height: 1.6; white-space: pre-wrap; word-break: break-all; max-height: 300px; overflow-y: auto; }

/* Judging card */
.judging-card { text-align: center; padding: 48px var(--spacing-card); }
.judging-header { display: flex; align-items: center; justify-content: center; gap: 16px; margin-bottom: 8px; }
.judging-badge {
  font-family: var(--font-ui); font-size: 12px; letter-spacing: 2px; text-transform: uppercase;
  color: #fff; background: var(--color-accent); padding: 4px 14px; border-radius: var(--radius-sm);
}
.judging-progress {
  font-family: var(--font-mono); font-size: 18px; font-weight: 600; color: var(--color-text);
}
.judging-tip {
  font-family: var(--font-ui); font-size: 13px; color: var(--color-muted); margin-top: 8px;
}
.judging-quote {
  margin-top: 36px; padding-top: 24px; border-top: 1px solid var(--color-border);
}
.quote-text {
  font-family: var(--font-body); font-size: 15px; line-height: 1.9; color: var(--color-muted); margin: 0;
}
.quote-author {
  font-family: var(--font-ui); font-size: 13px; color: var(--color-muted); margin-top: 10px;
}

/* F47: Stats */
.stats-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(120px, 1fr)); gap: 12px; }
.stat-item { text-align: center; padding: 12px 8px; background: var(--color-bg); border-radius: 8px; }
.stat-num { display: block; font-family: var(--font-mono); font-size: 20px; font-weight: 700; color: var(--color-accent); }
.stat-label { display: block; font-family: var(--font-ui); font-size: 11px; color: var(--color-muted); margin-top: 4px; }
.stat-time { font-size: 12px; }

/* F48: Time analysis */
.time-analysis { margin-top: 16px; padding-top: 16px; border-top: 1px solid var(--color-border); }
.time-analysis-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px; }
.time-analysis-title { font-size: 13px; font-weight: 600; color: var(--color-text); }
.time-analysis-toggle { font-size: 12px; color: var(--color-accent); cursor: pointer; user-select: none; }
.time-bars { display: flex; flex-direction: column; gap: 6px; }
.time-bar-row { display: flex; align-items: center; gap: 8px; }
.time-bar-label { font-size: 11px; font-family: var(--font-mono); color: var(--color-muted); width: 48px; flex-shrink: 0; text-align: right; }
.time-bar-track { flex: 1; height: 10px; background: var(--color-bg); border-radius: 5px; overflow: hidden; position: relative; }
.time-bar-fill { display: block; height: 100%; background: linear-gradient(90deg, var(--color-accent), #818cf8); border-radius: 5px; transition: width .4s var(--ease-out); min-width: 2px; }
.time-bar-count { font-size: 11px; font-family: var(--font-mono); color: var(--color-muted); width: 24px; flex-shrink: 0; text-align: left; font-variant-numeric: tabular-nums; }

/* F46: Diff styles */
.diff-container { max-height: 55vh; overflow-y: auto; border: 1px solid var(--color-border); border-radius: 6px; }
.diff-line { padding: 1px 10px; font-family: var(--font-mono); font-size: 12px; line-height: 1.6; white-space: pre-wrap; word-break: break-all; }
.diff-added { background: #e6ffec; color: #1a7f37; }
.diff-removed { background: #ffebe9; color: #cf222e; }
.diff-equal { color: #656d76; }
.diff-marker { margin-right: 6px; font-weight: 700; user-select: none; }
</style>
