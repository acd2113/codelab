<template>
  <div class="testcase-results">
    <h3>测试用例结果</h3>
    <el-table :data="parsedResults" stripe style="width: 100%; margin-top: 12px;">
      <el-table-column type="index" label="#" width="60" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="statusType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="耗时" width="100">
        <template #default="{ row }">{{ row.time != null ? row.time + 'ms' : '-' }}</template>
      </el-table-column>
      <el-table-column label="内存" width="140">
        <template #default="{ row }">
          <div class="mem-cell" v-if="row.memory != null">
            <span class="mem-bar-track">
              <span class="mem-bar-fill" :style="{width: memBarWidth(row.memory) + '%'}"></span>
            </span>
            <span class="mem-text">{{ fmtMem(row.memory) }}</span>
          </div>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column label="详情" min-width="200" v-if="!hideDetails">
        <template #default="{ row }">
          <el-popover v-if="row.status !== 'JUDGING' && row.status !== 'SKIPPED'" placement="bottom" :width="520" trigger="click">
            <template #reference><el-button size="small" link type="primary">查看详情</el-button></template>
            <div class="tc-detail" v-if="!row._expanded" v-html="truncatedDetail(row)"></div>
            <div v-else style="max-height:420px;overflow-y:auto">
              <p><strong>输入：</strong></p><pre>{{ row.input }}</pre>
              <p style="margin-top:8px"><strong>期望输出：</strong></p><pre>{{ row.expectedOutput }}</pre>
              <p style="margin-top:8px"><strong>实际输出：</strong></p><pre>{{ row.actualOutput }}</pre>
            </div>
            <div style="margin-top:8px;display:flex;gap:8px;align-items:center;flex-wrap:wrap">
              <el-button v-if="needsTruncate(row)" size="small" link @click="toggleExpand(row)">{{ row._expanded ? '收起' : '展开全部' }}</el-button>
              <el-button size="small" link type="primary" @click="downloadText(row.input, 'input')">📥 输入</el-button>
              <el-button size="small" link type="primary" @click="downloadText(row.expectedOutput, 'expected')">📥 期望</el-button>
              <el-button size="small" link type="primary" @click="downloadText(row.actualOutput, 'actual')">📥 实际</el-button>
            </div>
          </el-popover>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import DOMPurify from 'dompurify'

const props = defineProps({
  testCaseResult: { type: [String, Array, Object], default: null },
  hideDetails: { type: Boolean, default: false },
  finalStatus: { type: String, default: '' },
  problemId: { type: [Number, String], default: null }
})

const parsedResults = computed(() => {
  if (!props.testCaseResult) return []
  let d = props.testCaseResult
  if (typeof d === 'string') { try { d = JSON.parse(d) } catch (e) { return [] } }
  // Backend wraps in {total, completed, results: [...]}
  let items = []
  if (d && d.results && Array.isArray(d.results)) {
    items = d.results.map(r => ({ ...r, expectedOutput: r.expected, actualOutput: r.actual }))
  } else if (Array.isArray(d)) {
    items = d
  }
  // Fill pending placeholders for remaining test cases — only when still judging
  const total = d.total || items.length
  if (props.finalStatus === 'PENDING') {
    for (let i = items.length + 1; i <= total; i++) {
      items.push({ index: i, status: 'JUDGING', time: null, memory: null })
    }
  }
  return items
})

function statusType(s) {
  const m = { AC: 'success', WA: 'danger', TLE: 'warning', MLE: 'warning', RE: 'danger', CE: '', PE: 'warning', JUDGING: 'info', SKIPPED: 'info' }
  return m[s] || 'info'
}

function statusLabel(s) {
  const m = { JUDGING: '判题中...', SKIPPED: '已跳过' }
  return m[s] || s
}

// F49: 内存可视化 — 基于题目内存上限（默认256MB = 262144KB）
const MEM_LIMIT_KB = 262144

function memBarWidth(mem) {
  if (mem == null) return 0
  const pct = Math.round((mem / MEM_LIMIT_KB) * 100)
  return Math.min(pct, 100)
}

function fmtMem(kb) {
  if (kb == null) return '-'
  if (kb >= 1024) return (kb / 1024).toFixed(1) + 'MB'
  return kb + 'KB'
}

// 截断长文本，默认显示前 15 行
const TRUNCATE_LINES = 15
function linesOf(s) { return (s || '').split('\n').length }
function needsTruncate(row) {
  return linesOf(row.input) > TRUNCATE_LINES || linesOf(row.expectedOutput) > TRUNCATE_LINES || linesOf(row.actualOutput) > TRUNCATE_LINES
}
function truncate(s) {
  const lines = (s || '').split('\n')
  if (lines.length <= TRUNCATE_LINES) return s
  return lines.slice(0, TRUNCATE_LINES).join('\n') + '\n...（共 ' + lines.length + ' 行，点击展开全部）'
}
function truncatedDetail(row) {
  let html = ''
  html += '<p><strong>输入：</strong></p><pre>' + escapeHtml(row.input) + '</pre>'
  html += '<p style="margin-top:8px"><strong>期望输出：</strong></p><pre>' + escapeHtml(row.expectedOutput) + '</pre>'
  if (row.status === 'WA') {
    const diffLine = findDiffLine(row.expectedOutput, row.actualOutput)
    html += '<p style="margin-top:8px"><strong>实际输出：</strong><span style="color:#ef4444;font-size:11px">（第 ' + diffLine + ' 行起不一致）</span></p><pre>' + escapeHtml(row.actualOutput) + '</pre>'
  } else {
    html += '<p style="margin-top:8px"><strong>实际输出：</strong></p><pre>' + escapeHtml(row.actualOutput) + '</pre>'
  }
  return DOMPurify.sanitize(html)
}
function escapeHtml(s) {
  if (!s) return ''
  return String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;')
}
function findDiffLine(expected, actual) {
  const el = (expected || '').split('\n')
  const al = (actual || '').split('\n')
  for (let i = 0; i < Math.max(el.length, al.length); i++) {
    if ((el[i] || '').trim() !== (al[i] || '').trim()) return i + 1
  }
  return 1
}
function toggleExpand(row) { row._expanded = !row._expanded }

function downloadText(content, type) {
  const blob = new Blob([content || '(空)'], { type: 'text/plain;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = `testcase-${props.problemId || ''}-${type}.txt`
  a.click()
  URL.revokeObjectURL(url)
}
</script>

<style scoped>
/* F49: 内存可视化条形图 */
.mem-cell { display: flex; align-items: center; gap: 6px; }
.mem-bar-track { flex: 1; height: 8px; background: var(--color-bg, #f5f5f5); border-radius: 4px; overflow: hidden; min-width: 40px; }
.mem-bar-fill { display: block; height: 100%; background: linear-gradient(90deg, #60a5fa, #818cf8); border-radius: 4px; transition: width .4s var(--ease-out, ease); min-width: 2px; }
.mem-text { font-size: 12px; font-family: var(--font-mono, monospace); color: var(--color-muted, #888); font-variant-numeric: tabular-nums; white-space: nowrap; }
.tc-detail :deep(pre) { max-height: 200px; overflow-y: auto; background: var(--color-bg, #f5f5f5); padding: 8px 10px; border-radius: 4px; font-size: 12px; white-space: pre-wrap; word-break: break-all; margin: 4px 0; }
</style>
