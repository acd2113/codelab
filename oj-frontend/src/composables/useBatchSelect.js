import { ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'

/**
 * 批量选择 + 批量删除 composable
 * @param {Function} deleteFn  - 异步批量删除 API 函数
 * @param {string}   entityName - 确认对话框中的实体名，如 '用户'、'题目'
 * @returns {{ selIds, batchLoading, handleSelectionChange, handleBatchDelete }}
 */
export function useBatchSelect(deleteFn, entityName = '项') {
  const selIds = ref([])
  const batchLoading = ref(false)

  function handleSelectionChange(selection) {
    selIds.value = selection.map(r => r.id)
  }

  async function handleBatchDelete() {
    if (!selIds.value.length) return false
    try {
      await ElMessageBox.confirm(
        `确定删除 ${selIds.value.length} 个${entityName}？此操作不可恢复。`,
        '确认批量删除',
        { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
      )
      batchLoading.value = true
      await deleteFn([...selIds.value])
      ElMessage.success(`已删除 ${selIds.value.length} 个${entityName}`)
      selIds.value = []
      return true
    } catch (e) {
      if (e !== 'cancel' && e?.message !== 'cancel') console.error('批量删除失败:', e)
      return false
    } finally {
      batchLoading.value = false
    }
  }

  return { selIds, batchLoading, handleSelectionChange, handleBatchDelete }
}
