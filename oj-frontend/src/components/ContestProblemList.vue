<template>
  <div class="cpl-wrap">
    <table class="cpl-table" v-if="problems.length">
      <thead>
        <tr>
          <th>#</th>
          <th>题目</th>
          <th>通过</th>
          <th>提交</th>
          <th v-if="showStatus">状态</th>
        </tr>
      </thead>
      <tbody>
        <tr
          v-for="p in problems" :key="p.problemId"
          class="cpl-row"
          :class="{ solved: p._status === 'ac', failed: p._status === 'wa' }"
          @click="$emit('select', p)"
        >
          <td class="cpl-alias">{{ p.alias }}</td>
          <td class="cpl-title">{{ p.title }}</td>
          <td class="cpl-count cpl-ac">{{ p._acCount || 0 }}</td>
          <td class="cpl-count">{{ p._totalSubs || 0 }}</td>
          <td v-if="showStatus" class="cpl-status" :class="p._status">
            <template v-if="p._status === 'ac'">✓ 已通过</template>
            <template v-else-if="p._status === 'wa'">✗ 未通过</template>
            <template v-else>—</template>
          </td>
        </tr>
      </tbody>
    </table>
    <div v-else class="cpl-empty">暂无题目</div>
  </div>
</template>

<script setup>
defineProps({
  problems: Array,
  showStatus: Boolean
})
defineEmits(['select'])
</script>

<style scoped>
.cpl-wrap { flex: 1; overflow-y: auto; padding: 0; }
.cpl-table { width: 100%; border-collapse: collapse; font-family: var(--font-ui); }
.cpl-table thead { background: var(--color-bg); border-bottom: 2px solid var(--color-border); position: sticky; top: 0; z-index: 1; }
.cpl-table th {
  text-align: left; padding: 12px 20px;
  font-size: 12px; font-weight: 600; color: var(--color-muted);
  letter-spacing: 0.5px; text-transform: uppercase;
}
.cpl-table td { padding: 14px 20px; border-bottom: 1px solid var(--color-border-light); font-size: 14px; }
.cpl-table tbody tr:last-child td { border-bottom: none; }
.cpl-row { cursor: pointer; transition: background var(--duration-fast); }
.cpl-row:hover { background: var(--color-accent-light); }
.cpl-row.solved { background: rgba(16,185,129,0.04); }
.cpl-row.failed { background: rgba(239,68,68,0.03); }
.cpl-alias { font-family: var(--font-mono); font-size: 14px; font-weight: 600; width: 60px; }
.cpl-title { font-weight: 500; }
.cpl-count { width: 80px; font-size: 13px; color: var(--color-text-secondary); }
.cpl-ac { color: var(--color-ac); font-weight: 600; }
.cpl-status { font-size: 13px; width: 100px; }
.cpl-status.ac { color: var(--color-ac); }
.cpl-status.wa { color: var(--color-wa); }
.cpl-status.none { color: var(--color-muted); }
.cpl-empty { padding: 48px; text-align: center; color: var(--color-muted); font-size: 14px; }
</style>
