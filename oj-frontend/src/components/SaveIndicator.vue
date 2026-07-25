<template>
  <div class="save-indicator" :class="status">
    <el-icon v-if="status === 'saving'" class="save-icon" :size="14"><Loading /></el-icon>
    <el-icon v-else-if="status === 'saved'" class="save-icon" :size="14"><CircleCheck /></el-icon>
    <el-icon v-else-if="status === 'error'" class="save-icon" :size="14"><WarningFilled /></el-icon>
    <span class="save-text">{{ text }}</span>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { Loading, CircleCheck, WarningFilled } from '@element-plus/icons-vue'

const props = defineProps({
  status: { type: String, default: 'saved' },
  lastSaveTime: { type: String, default: '' },
})

const text = computed(() => {
  switch (props.status) {
    case 'saving': return '正在保存…'
    case 'saved': return `已自动保存 ${props.lastSaveTime}`
    case 'unsaved': return '有未保存的更改'
    case 'error': return '自动保存失败，点击重试'
    default: return ''
  }
})
</script>

<style scoped>
.save-indicator { display: inline-flex; align-items: center; gap: 5px; font-size: 12px; padding: 4px 10px; border-radius: 4px; transition: all 0.2s; }
.save-indicator.saved { color: #67c23a; }
.save-indicator.saving { color: #909399; }
.save-indicator.unsaved { color: #e6a23c; }
.save-indicator.error { color: #f56c6c; cursor: pointer; }
.save-icon { flex-shrink: 0; }
.save-text { white-space: nowrap; }
</style>
