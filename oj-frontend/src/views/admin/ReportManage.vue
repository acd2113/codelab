<template>
  <div class="main" v-loading="loading">
    <h2>举报管理</h2>
    <div class="card">
      <el-tabs v-model="activeTab" @tab-change="page=1;fetchData()" style="margin-top:-8px">
        <el-tab-pane label="待处理" name="PENDING" />
        <el-tab-pane label="已处理" name="RESOLVED" />
        <el-tab-pane label="已驳回" name="DISMISSED" />
        <el-tab-pane label="全部" name="" />
      </el-tabs>

      <div class="toolbar">
        <el-button type="danger" :disabled="!selIds.length" :loading="batchLoading" @click="doBatchDelete">批量删除({{ selIds.length }})</el-button>
      </div>

      <el-table :data="reports" stripe row-key="id" @selection-change="handleSelectionChange">
        <el-table-column type="selection" width="50" />
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column prop="reporterUsername" label="举报人" width="120" />
        <el-table-column label="目标" width="200">
          <template #default="{ row }">
            <template v-if="row.targetType === 'POST'">
              <router-link :to="`/discussion/${row.targetId}`" target="_blank">帖子 #{{ row.targetId }}</router-link>
            </template>
            <template v-else>
              评论 #{{ row.targetId }}
            </template>
          </template>
        </el-table-column>
        <el-table-column prop="reason" label="原因" min-width="200" show-overflow-tooltip />
        <el-table-column prop="createTime" label="时间" width="160">
          <template #default="{ row }">{{ row.createTime ? new Date(row.createTime).toLocaleString('zh-CN') : '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="200" v-if="activeTab === 'PENDING'">
          <template #default="{ row }">
            <el-button size="small" type="success" @click="handleResolve(row, 'RESOLVED')">处理</el-button>
            <el-button size="small" type="info" @click="handleResolve(row, 'DISMISSED')">驳回</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { listReports, updateReportStatus, deleteReportsBatch } from '@/api/admin'
import { ElMessage } from 'element-plus'
import { useBatchSelect } from '@/composables/useBatchSelect'

const reports = ref([])
const loading = ref(false)
const activeTab = ref('PENDING')
const page = ref(1)
const total = ref(0)
const totalPages = ref(0)
const { selIds, batchLoading, handleSelectionChange, handleBatchDelete } = useBatchSelect(deleteReportsBatch, '条举报')

async function fetchData() {
  loading.value = true
  try {
    const res = await listReports({ status: activeTab.value || undefined, page: page.value })
    reports.value = res.reports || []
    total.value = res.total || 0
    totalPages.value = res.pages || 0
  } catch (e) { console.error('加载举报列表失败:', e) }
  loading.value = false
}

async function handleResolve(row, status) {
  try {
    await updateReportStatus(row.id, { status })
    ElMessage.success(status === 'RESOLVED' ? '已处理' : '已驳回')
    fetchData()
  } catch (e) { console.error('处理举报失败:', e) }
}

async function doBatchDelete() { const ok = await handleBatchDelete(); if (ok) fetchData() }

onMounted(fetchData)
</script>

<style scoped>
.main { padding: 20px 24px; }
.main h2 { font-size: 18px; margin-bottom: 12px; color: #303133; }
.card { background: #fff; padding: 16px; border-radius: 4px; box-shadow: 0 1px 4px rgba(0,0,0,.06); }
.toolbar { display: flex; gap: 8px; margin-bottom: 12px; flex-wrap: wrap; }
</style>
