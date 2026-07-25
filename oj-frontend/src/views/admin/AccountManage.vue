<template>
  <div class="main" v-loading="loading">
    <h2>管理员账户</h2>
    <div class="card">
      <div class="toolbar">
        <el-button type="success" @click="handleAdd">新增管理员</el-button>
        <el-button type="danger" :disabled="!selIds.length" :loading="batchLoading" @click="doBatchDelete">批量删除({{ selIds.length }})</el-button>
      </div>
      <el-table :data="accounts" stripe row-key="id" @selection-change="handleSelectionChange">
        <el-table-column type="selection" width="50" />
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="account" label="账号" width="180" />
        <el-table-column label="创建时间" width="180"><template #default="{ row }">{{ formatTime(row.createTime) }}</template></el-table-column>
        <el-table-column label="操作">
          <template #default="{ row }">
            <el-button size="small" @click="handleEdit(row)">编辑</el-button>
            <el-button size="small" type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog :title="dialogTitle" v-model="dialogVisible" width="460px">
      <div style="margin-bottom:12px;display:flex;justify-content:flex-end">
        <el-button size="small" text @click="toggleJsonMode">{{ jsonMode ? '表单模式' : 'JSON模式' }}</el-button>
      </div>
      <template v-if="jsonMode">
        <el-input v-model="jsonText" type="textarea" rows="6" style="font-family:monospace;font-size:13px" />
      </template>
      <el-form v-else :model="form" label-width="80px">
        <el-form-item label="账号"><el-input v-model="form.account" /></el-form-item>
        <el-form-item label="密码"><el-input v-model="form.password" :placeholder="isEdit?'留空不修改':''" show-password /></el-form-item>
      </el-form>
      <template #footer><el-button @click="dialogVisible=false">取消</el-button><el-button type="primary" @click="handleSave">保存</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { listAccounts, createAccount, updateAccount, deleteAccount, deleteAccountsBatch } from '@/api/admin'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useBatchSelect } from '@/composables/useBatchSelect'

const accounts = ref([]); const loading = ref(true)
const dialogVisible = ref(false); const dialogTitle = ref('新增管理员')
const form = ref({}); const editId = ref(null); const isEdit = ref(false)
const jsonMode = ref(false); const jsonText = ref('')

const { selIds, batchLoading, handleSelectionChange, handleBatchDelete } = useBatchSelect(deleteAccountsBatch, '个管理员')

function formatTime(t) { return t ? new Date(t).toLocaleString('zh-CN') : '-' }

function stripJsonComments(text) { return text.replace(/\/\/.*$/gm, '').replace(/^\s*\n/gm, '') }
function buildAnnotatedJson(obj, ann) { return JSON.stringify(obj, null, 2).split('\n').map(line => { const m = line.match(/^\s+"(\w+)"/); return m && ann[m[1]] ? line + ' // ' + ann[m[1]] : line }).join('\n') }
const ACCOUNT_ANN = { account:'管理员账号', password:'密码(新建时必填)' }

function toggleJsonMode() { jsonMode.value = !jsonMode.value; if (jsonMode.value) jsonText.value = buildAnnotatedJson(form.value, ACCOUNT_ANN); else try { form.value = JSON.parse(stripJsonComments(jsonText.value)) } catch(e){ ElMessage.warning('JSON格式有误') } }

async function load() { loading.value = true; try { accounts.value = await listAccounts() } catch(e){ console.error('加载管理员列表失败:', e) } finally { loading.value = false } }

function handleAdd() { dialogTitle.value='新增管理员'; form.value={account:'',password:''}; editId.value=null; isEdit.value=false; jsonMode.value=false; dialogVisible.value=true }
function handleEdit(row) { dialogTitle.value='编辑管理员'; form.value={account:row.account,password:''}; editId.value=row.id; isEdit.value=true; jsonMode.value=false; dialogVisible.value=true }

async function handleSave() {
  try {
    const data = jsonMode.value ? JSON.parse(stripJsonComments(jsonText.value)) : form.value
    const msg = editId.value ? await updateAccount(editId.value, data) : await createAccount(data)
    if (msg && !msg.ok) { ElMessage.warning(msg.msg || '保存失败'); return }
    ElMessage.success(editId.value ? '已更新' : '已创建'); dialogVisible.value = false; load()
  } catch(e){ console.error('保存管理员失败:', e); ElMessage.error('操作失败，请稍后重试') }
}

async function doBatchDelete() { const ok = await handleBatchDelete(); if (ok) load() }

async function handleDelete(row) {
  try { await ElMessageBox.confirm(`确定删除管理员「${row.account}」？`,'确认',{type:'warning'}); const msg = await deleteAccount(row.id); if (msg && !msg.ok) { ElMessage.warning(msg.msg || '删除失败'); return } ElMessage.success('已删除'); load() } catch(e){ console.error('删除管理员失败:', e); ElMessage.error('操作失败，请稍后重试') }
}

onMounted(load)
</script>

<style scoped>
.main { padding: 20px 24px; }
.main h2 { font-size: 18px; margin-bottom: 12px; color: #303133; }
.card { background: #fff; padding: 16px; border-radius: 4px; box-shadow: 0 1px 4px rgba(0,0,0,.06); }
.toolbar { display: flex; gap: 8px; margin-bottom: 12px; }
</style>
