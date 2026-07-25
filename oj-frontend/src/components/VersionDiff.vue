<template>
  <el-dialog v-model="visible" title="版本对比" width="800px" @close="$emit('close')">
    <div class="diff-container">
      <div class="diff-meta">
        <span>当前版本 vs <strong>版本 {{ selectedVersion }}</strong></span>
        <span class="diff-time">{{ versionTime }}</span>
      </div>
      <div class="diff-content" v-html="diffHtml"></div>
    </div>
    <template #footer>
      <el-button @click="$emit('close')">关闭</el-button>
      <el-button type="primary" @click="$emit('restore', selectedVersionId)" :loading="restoring">
        恢复此版本
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  show: Boolean,
  currentTitle: String,
  currentContent: String,
  versionTitle: String,
  versionContent: String,
  versionNum: Number,
  versionTime: String,
  versionId: [Number, String],
  restoring: { type: Boolean, default: false },
})

const emit = defineEmits(['close', 'restore'])

const visible = computed({ get: () => props.show, set: (v) => { if (!v) emit('close') } })
const selectedVersion = computed(() => props.versionNum)
const selectedVersionId = computed(() => props.versionId)

const diffHtml = computed(() => {
  const oldLines = (props.versionContent || '').split('\n')
  const newLines = (props.currentContent || '').split('\n')
  const result = []
  const maxLen = Math.max(oldLines.length, newLines.length)
  for (let i = 0; i < maxLen; i++) {
    const oldL = oldLines[i] || ''
    const newL = newLines[i] || ''
    if (oldL === newL) {
      result.push(`<div class="diff-line diff-equal">${escapeHtml(newL) || '&nbsp;'}</div>`)
    } else {
      if (oldL) result.push(`<div class="diff-line diff-removed"><span class="diff-marker">-</span>${escapeHtml(oldL)}</div>`)
      if (newL) result.push(`<div class="diff-line diff-added"><span class="diff-marker">+</span>${escapeHtml(newL)}</div>`)
    }
  }
  return result.join('')
})

function escapeHtml(str) {
  return str.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
}
</script>

<style scoped>
.diff-container { max-height: 60vh; overflow-y: auto; }
.diff-meta { display: flex; justify-content: space-between; padding: 8px 12px; background: #f5f7fa; border-radius: 4px; margin-bottom: 12px; font-size: 13px; }
.diff-time { color: var(--color-muted); }
.diff-content { font-family: 'SF Mono', 'Cascadia Code', 'Fira Code', monospace; font-size: 13px; line-height: 1.6; }
.diff-line { padding: 2px 8px; white-space: pre-wrap; word-break: break-all; }
.diff-added { background: #e6ffec; color: #1a7f37; }
.diff-removed { background: #ffebe9; color: #cf222e; }
.diff-equal { color: #656d76; }
.diff-marker { margin-right: 6px; font-weight: 700; user-select: none; }
</style>
