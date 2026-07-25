<template>
  <div class="main" v-loading="loading">
    <h2>评论管理</h2>
    <div class="card">
      <div class="toolbar">
        <el-input v-model="keyword" placeholder="搜索评论内容" style="width:240px" clearable @clear="load" @keyup.enter="load" />
        <el-button type="primary" @click="load">搜索</el-button>
        <el-button @click="keyword='';load()">重置</el-button>
        <el-button type="danger" :disabled="!selIds.length" :loading="batchLoading" @click="handleBatchDelete">批量删除({{ selIds.length }})</el-button>
      </div>
      <el-table :data="comments" stripe @selection-change="handleSelectionChange">
        <el-table-column type="selection" width="50" />
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column label="用户" width="120">
          <template #default="{ row }">
            <div style="display:flex;align-items:center;gap:6px">
              <el-avatar :size="24" :src="row.avatar">{{ (row.username||'?')[0]?.toUpperCase() }}</el-avatar>
              <span>{{ row.username }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="content" label="内容" min-width="250" show-overflow-tooltip />
        <el-table-column prop="type" label="来源" width="70">
          <template #default="{ row }"><el-tag :type="row.type==='文章'?'':'info'" size="small">{{ row.type }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="createTime" label="时间" width="160">
          <template #default="{ row }">{{ fmt(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="80">
          <template #default="{ row }">
            <el-button size="small" type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="page-bar" v-if="total > 20">
        <el-pagination layout="prev,pager,next" :total="total" :page-size="20" v-model:current-page="page" @current-change="load" background />
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '@/api/index'

const comments = ref([]); const loading = ref(false); const batchLoading = ref(false)
const keyword = ref(''); const page = ref(1); const total = ref(0)
const selIds = ref([]); const selRows = ref([])
const fmt = t => t ? new Date(t).toLocaleString('zh-CN') : '-'

function handleSelectionChange(rows) { selRows.value = rows; selIds.value = rows.map(r => ({ id: r.id, type: r.type })) }

async function load() {
  loading.value = true
  try {
    const res = await api.get('/admin/comments', { params: { keyword: keyword.value, page: page.value - 1, size: 20 } })
    comments.value = res.comments || []; total.value = res.total || 0
  } catch (e) { console.error('加载评论失败:', e) }
  loading.value = false
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定删除这条评论？`,'确认',{type:'warning'})
    await api.delete(`/admin/comments/${row.id}`, { params: { type: row.type } })
    ElMessage.success('已删除'); load()
  } catch (e) { console.error('删除失败:', e) }
}

async function handleBatchDelete() {
  if (!selIds.value.length) return
  try {
    await ElMessageBox.confirm(`确定删除选中的 ${selIds.value.length} 条评论？`,'批量删除',{type:'warning'})
    batchLoading.value = true
    const items = selIds.value
    await api.delete('/admin/comments/batch', { data: items })
    ElMessage.success(`已删除 ${items.length} 条`)
    selIds.value = []; load()
  } catch (e) { console.error('批量删除失败:', e) }
  batchLoading.value = false
}

onMounted(() => load())
</script>

<style scoped>
.main { padding: 20px 24px; }
.main h2 { font-size: 18px; margin-bottom: 12px; color: #303133; }
.card { background: #fff; padding: 16px; border-radius: 4px; box-shadow: 0 1px 4px rgba(0,0,0,.06); }
.toolbar { display: flex; gap: 8px; margin-bottom: 12px; flex-wrap: wrap; }
.card { background: #fff; border-radius: 8px; padding: 16px; box-shadow: 0 1px 3px rgba(0,0,0,.06); }
.toolbar { display: flex; gap: 8px; margin-bottom: 16px; }
.page-bar { display: flex; justify-content: center; margin-top: 16px; }
</style>
