<template>
  <div class="main" v-loading="loading">
    <h2>文章管理</h2>
    <div class="card">
      <div class="toolbar">
        <el-input v-model="keyword" placeholder="搜索文章标题..." clearable @clear="load" @keyup.enter="load" style="width:240px" />
        <el-select v-model="statusFilter" placeholder="状态筛选" clearable @change="load" style="width:140px">
          <el-option label="全部" value="" />
          <el-option label="已发布" value="PUBLISHED" />
          <el-option label="待审核" value="PENDING_REVIEW" />
          <el-option label="草稿" value="DRAFT" />
          <el-option label="已隐藏" value="HIDDEN" />
        </el-select>
        <el-button type="primary" @click="load">搜索</el-button>
        <el-button type="danger" :disabled="!selIds.length" :loading="batchLoading" @click="doBatchDelete">批量删除({{ selIds.length }})</el-button>
      </div>

      <el-table :data="articles" stripe style="width:100%" row-key="id" @selection-change="handleSelectionChange">
        <el-table-column type="selection" width="50" />
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="userId" label="作者ID" width="80" align="center" />
        <el-table-column prop="title" label="标题" min-width="180" show-overflow-tooltip />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="viewCount" label="浏览" width="80" align="center" />
        <el-table-column prop="likeCount" label="点赞" width="80" align="center" />
        <el-table-column prop="commentCount" label="评论" width="80" align="center" />
        <el-table-column label="时间" width="170">
          <template #default="{ row }">{{ fmt(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="280" fixed="right">
          <template #default="{ row }">
            <template v-if="row.status === 'PENDING_REVIEW'">
              <el-button link type="success" size="small" @click="handleApprove(row)">通过</el-button>
              <el-button link type="warning" size="small" @click="openReject(row)">驳回</el-button>
            </template>
            <template v-else>
              <el-button link type="primary" size="small" @click="handleHide(row)">
                {{ row.status === 'HIDDEN' ? '显示' : '隐藏' }}
              </el-button>
            </template>
            <el-button link type="danger" size="small" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="rejectVisible" title="驳回文章" width="480px">
      <p style="margin-bottom:8px">驳回文章：<strong>{{ rejectTarget?.title }}</strong></p>
      <el-input v-model="rejectReason" type="textarea" rows="4" placeholder="驳回理由（将通过系统消息发送给作者）" />
      <template #footer>
        <el-button @click="rejectVisible = false">取消</el-button>
        <el-button type="danger" @click="handleReject" :loading="rejecting" :disabled="!rejectReason.trim()">驳回</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listAdminArticles, deleteAdminArticle, toggleArticleHide } from '@/api/article'
import { deleteArticlesBatch } from '@/api/admin'
import api from '@/api/index'
import { useBatchSelect } from '@/composables/useBatchSelect'

const articles = ref([])
const loading = ref(true)
const keyword = ref('')
const statusFilter = ref('')
const page = ref(1)
const pageSize = ref(20)
const total = ref(0)

const rejectVisible = ref(false); const rejectTarget = ref(null); const rejectReason = ref(''); const rejecting = ref(false)
const { selIds, batchLoading, handleSelectionChange, handleBatchDelete } = useBatchSelect(deleteArticlesBatch, '篇文章')

onMounted(() => load())

async function load() {
  loading.value = true
  try {
    const params = { page: page.value - 1, size: pageSize.value }
    if (keyword.value) params.keyword = keyword.value
    if (statusFilter.value) params.status = statusFilter.value
    const res = await listAdminArticles(params)
    articles.value = res.articles || []
    total.value = res.total || 0
  } catch (e) {
    articles.value = []
  } finally {
    loading.value = false
  }
}

async function handleHide(row) {
  const hidden = row.status !== 'HIDDEN'
  try {
    await toggleArticleHide(row.id, hidden)
    ElMessage.success(hidden ? '已隐藏' : '已显示')
    load()
  } catch (e) { /* handled */ }
}

async function doBatchDelete() { const ok = await handleBatchDelete(); if (ok) { page.value = 1; load() } }

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定要删除文章「${row.title}」吗？此操作不可恢复。`, '确认删除', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning',
    })
    await deleteAdminArticle(row.id)
    ElMessage.success('删除成功')
    load()
  } catch (e) { /* cancelled or error */ }
}

function statusType(status) {
  if (status === 'PUBLISHED') return 'success'
  if (status === 'PENDING_REVIEW') return 'warning'
  if (status === 'DRAFT') return 'info'
  if (status === 'HIDDEN') return 'danger'
  return ''
}

function statusLabel(status) {
  if (status === 'PUBLISHED') return '已发布'
  if (status === 'PENDING_REVIEW') return '待审核'
  if (status === 'DRAFT') return '草稿'
  if (status === 'HIDDEN') return '已隐藏'
  return status || ''
}

async function handleApprove(row) {
  try {
    await api.put('/admin/articles/' + row.id + '/approve')
    ElMessage.success('已通过审核')
    load()
  } catch (e) { ElMessage.error('操作失败') }
}

function openReject(row) {
  rejectTarget.value = row
  rejectReason.value = ''
  rejectVisible.value = true
}

async function handleReject() {
  rejecting.value = true
  try {
    await api.put('/admin/articles/' + rejectTarget.value.id + '/reject', { reason: rejectReason.value.trim() })
    ElMessage.success('已驳回')
    rejectVisible.value = false
    load()
  } catch (e) { ElMessage.error('操作失败') }
  finally { rejecting.value = false }
}

function fmt(t) {
  if (!t) return ''
  return new Date(t).toLocaleString('zh-CN')
}
</script>

<style scoped>
.main { padding: 20px 24px; }
.main h2 { font-size: 18px; margin-bottom: 12px; color: #303133; }
.card { background: #fff; padding: 16px; border-radius: 4px; box-shadow: 0 1px 4px rgba(0,0,0,.06); }
.toolbar { display: flex; gap: 8px; margin-bottom: 12px; flex-wrap: wrap; }
</style>
