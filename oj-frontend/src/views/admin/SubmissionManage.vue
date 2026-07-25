<template>
  <div class="main" v-loading="loading">
    <h2>提交管理</h2>
    <div class="card">
      <div class="toolbar">
        <el-input v-model="f_problemId" placeholder="题目ID" style="width:110px" clearable @clear="load" @keyup.enter="load" />
        <el-input v-model="f_userId" placeholder="用户ID" style="width:110px" clearable @clear="load" @keyup.enter="load" />
        <el-select v-model="f_status" placeholder="状态" style="width:110px" clearable @change="load" @clear="load"><el-option v-for="s in statuses" :key="s" :label="s" :value="s" /></el-select>
        <el-button type="primary" @click="load">搜索</el-button>
        <el-button @click="f_problemId='';f_userId='';f_status='';load()">重置</el-button>
        <el-button type="danger" :disabled="!selIds.length" :loading="batchLoading" @click="doBatchDelete">批量删除({{ selIds.length }})</el-button>
      </div>
      <el-table :data="paged" stripe max-height="560" row-key="id" @selection-change="handleSelectionChange">
        <el-table-column type="selection" width="50" />
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="problemId" label="题目" width="70" />
        <el-table-column prop="userId" label="用户" width="70" />
        <el-table-column label="语言" width="70"><template #default="{ row }">{{ langLabel(row.language) }}</template></el-table-column>
        <el-table-column label="状态" width="85"><template #default="{ row }"><el-tag :type="statusType(row.status)" size="small">{{ row.status }}</el-tag></template></el-table-column>
        <el-table-column label="提交时间" width="160"><template #default="{ row }">{{ fmt(row.submitTime) }}</template></el-table-column>
        <el-table-column label="操作" width="160">
          <template #default="{ row }"><el-button size="small" @click="showCode(row)">代码</el-button><el-button size="small" type="warning" @click="handleRejudge(row)">重判</el-button></template>
        </el-table-column>
      </el-table>
      <div style="margin-top:12px;display:flex;justify-content:flex-end"><el-pagination background layout="prev, pager, next, sizes, total" :total="submissions.length" :page-sizes="[15,30,50]" v-model:page-size="pageSize" v-model:current-page="page" @size-change="page=1" /></div>
    </div>

    <el-dialog title="代码详情" v-model="codeVisible" width="700px">
      <div style="margin-bottom:8px;color:#909399">#{{ codeInfo.id }} | {{ codeInfo.language }} | {{ codeInfo.status }} | {{ fmt(codeInfo.submitTime) }}</div>
      <el-input v-model="codeInfo.code" type="textarea" rows="22" readonly style="font-family:monospace" />
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { listAdminSubmissions, rejudge, deleteSubmissionsBatch } from '@/api/admin'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useBatchSelect } from '@/composables/useBatchSelect'

const submissions = ref([]); const loading = ref(true)
const f_problemId = ref(''); const f_userId = ref(''); const f_status = ref('')
const codeVisible = ref(false); const codeInfo = ref({})
const statuses = ['AC','WA','TLE','MLE','RE','CE','PE','PENDING','SYSTEM_ERROR']
const page = ref(1); const pageSize = ref(15)
const { selIds, batchLoading, handleSelectionChange, handleBatchDelete } = useBatchSelect(deleteSubmissionsBatch, '条提交')

const paged = computed(() => { const s = (page.value-1)*pageSize.value; return submissions.value.slice(s, s+pageSize.value) })
const fmt = t => t?new Date(t).toLocaleString('zh-CN'):'-'
const statusType = s => ({AC:'success',WA:'danger',TLE:'warning',MLE:'warning',RE:'danger',CE:'info',PE:'warning',PENDING:'info',SYSTEM_ERROR:'danger'}[s]||'info')
const langLabel = l => ({java:'Java',cpp:'C++',c:'C',python:'Python',go:'Go'}[l]||l||'-')

function showCode(row) { codeInfo.value=row; codeVisible.value=true }

async function handleRejudge(row) {
  try { await ElMessageBox.confirm(`确定重判提交 #${row.id}？`,'确认',{type:'warning'}); await rejudge(row.id); ElMessage.success('已加入重判队列'); load() } catch(e){ console.error('重判失败:', e) }
}

async function doBatchDelete() { const ok = await handleBatchDelete(); if (ok) load() }

async function load() {
  loading.value = true
  const p={}; if(f_problemId.value) p.problemId=f_problemId.value; if(f_userId.value) p.userId=f_userId.value; if(f_status.value) p.status=f_status.value
  try { const res = await listAdminSubmissions(p); submissions.value = res.submissions || []; page.value = 1 } catch(e){ console.error('加载提交列表失败:', e) }
  finally { loading.value = false }
}
onMounted(load)
</script>

<style scoped>
.main { padding: 20px 24px; } .main h2 { font-size: 18px; margin-bottom: 12px; color: #303133; }
.card { background: #fff; padding: 16px; border-radius: 4px; box-shadow: 0 1px 4px rgba(0,0,0,.06); }
.toolbar { display: flex; gap: 8px; margin-bottom: 12px; flex-wrap: wrap; }
</style>
