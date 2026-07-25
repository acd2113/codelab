<template>
  <div class="cms-wrap">
    <div v-if="submissions.length === 0" class="cms-empty">暂无提交</div>
    <table v-else class="cms-table">
      <thead>
        <tr>
          <th>#</th>
          <th>题目</th>
          <th>时间</th>
          <th>结果</th>
          <th>耗时</th>
          <th>内存</th>
        </tr>
      </thead>
      <tbody>
        <tr
          v-for="s in submissions" :key="s.id"
          class="cms-row"
          @click="openSubmission(s.id)"
        >
          <td>{{ s.id }}</td>
          <td>{{ getAlias(s.problemId) }}</td>
          <td>{{ fmtTime(s.submitTime) }}</td>
          <td>
            <span class="cms-verdict" :class="'v-' + (s.status || 'PENDING')">
              {{ verdictText(s) }}
            </span>
          </td>
          <td>{{ s.timeUsed != null ? s.timeUsed + 'ms' : '—' }}</td>
          <td>{{ s.memoryUsed != null ? fmtMem(s.memoryUsed) : '—' }}</td>
        </tr>
      </tbody>
    </table>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'
const router = useRouter()
const props = defineProps({
  submissions: Array,
  getAlias: Function
})

function openSubmission(id) { router.push(`/submission/${id}?fromContest=1`) }

function fmtTime(t) { return t ? new Date(t).toLocaleString('zh-CN') : '-' }
function fmtMem(m) { return m >= 1024 ? (m / 1024).toFixed(1) + 'MB' : m + 'KB' }

function verdictText(s) {
  const st = s.status || 'PENDING'
  if (st === 'PENDING' && s.judgedCases != null && s.totalCases != null) {
    return `判题中 ${s.judgedCases}/${s.totalCases}`
  }
  const map = { AC: 'Accepted', WA: 'Wrong Answer', TLE: 'Time Limit Exceeded', MLE: 'Memory Limit Exceeded', RE: 'Runtime Error', CE: 'Compile Error' }
  return map[st] || st
}
</script>

<style scoped>
.cms-wrap { flex: 1; overflow-y: auto; }
.cms-table { width: 100%; border-collapse: collapse; font-family: var(--font-ui); }
.cms-table thead { background: var(--color-bg); border-bottom: 2px solid var(--color-border); position: sticky; top: 0; z-index: 1; }
.cms-table th { text-align: left; padding: 10px 16px; font-size: 12px; font-weight: 600; color: var(--color-muted); letter-spacing: 0.5px; text-transform: uppercase; }
.cms-table td { padding: 10px 16px; border-bottom: 1px solid var(--color-border-light); font-size: 13px; }
.cms-table tbody tr:last-child td { border-bottom: none; }
.cms-row { cursor: pointer; transition: background var(--duration-fast); }
.cms-row:hover { background: var(--color-accent-light); }
.cms-verdict { font-family: var(--font-mono); font-size: 11px; font-weight: 600; padding: 2px 8px; border-radius: 3px; }
.v-AC { color: var(--color-ac); background: var(--color-ac-light); }
.v-WA { color: var(--color-wa); background: var(--color-wa-light); }
.v-TLE { color: var(--color-tle); background: var(--color-tle-light); }
.v-MLE, .v-RE { color: var(--color-re); background: #fff7ed; }
.v-CE { color: var(--color-ce); background: var(--color-ce-light); }
.v-PENDING { color: var(--color-muted); background: var(--color-bg); }
.cms-empty { padding: 48px; text-align: center; color: var(--color-muted); font-size: 14px; }
</style>
