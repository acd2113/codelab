<template>
  <div class="page-container">
    <h1>我的收藏</h1>
    <div class="card" style="margin-top: var(--spacing-item);" v-loading="loading">
      <div v-if="problems.length === 0 && !loading" class="empty-state">暂无收藏的题目</div>
      <el-table :data="problems" stripe v-else>
        <el-table-column label="#" width="60"><template #default="{ $index }">{{ $index + 1 }}</template></el-table-column>
        <el-table-column label="题目" min-width="200">
          <template #default="{ row }">
            <router-link :to="`/problem/${row.id}`">{{ row.title }}</router-link>
          </template>
        </el-table-column>
        <el-table-column label="难度" width="100">
          <template #default="{ row }">
            <el-tag v-if="row.difficulty" size="small" :type="difficultyType(row.difficulty)">{{ row.difficulty }}</el-tag>
            <span v-else>-</span>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import api from '@/api/index'

const userStore = useUserStore()
const router = useRouter()
const problems = ref([])
const loading = ref(true)

function difficultyType(d) {
  return { EASY: 'success', MEDIUM: 'warning', HARD: 'danger' }[d] || 'info'
}

onMounted(async () => {
  if (!userStore.isLoggedIn) { router.push('/login'); return }
  try {
    const res = await api.get('/bookmark/my', { params: { userId: userStore.userId } })
    const bookmarks = res || []
    // 批量获取题目（一次请求替代 N 次）
    const ids = bookmarks.map(b => b.problemId)
    if (ids.length > 0) {
      const batchRes = await api.get('/problem/batch', { params: { ids: ids.join(',') } })
      problems.value = Array.isArray(batchRes) ? batchRes : []
    } else {
      problems.value = []
    }
  } catch (e) { console.error('加载收藏列表失败:', e) }
  loading.value = false
})
</script>

<style scoped>
.empty-state { text-align: center; padding: 48px; color: var(--color-muted); }
</style>
