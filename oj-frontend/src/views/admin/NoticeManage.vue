<template>
  <div class="main" v-loading="loading">
    <h2>公告管理</h2>
    <div class="card">
      <div class="toolbar"><el-button type="success" @click="handleAdd">新增公告</el-button><el-button type="danger" :disabled="!selIds.length" :loading="batchLoading" @click="doBatchDelete">批量删除({{ selIds.length }})</el-button></div>
      <el-table :data="list" stripe row-key="id" @selection-change="handleSelectionChange">
        <el-table-column type="selection" width="45" />
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="title" label="标题" min-width="200" />
        <el-table-column label="类型" width="90"><template #default="{ row }"><el-tag :type="row.type==='notice'?'warning':'success'" size="small">{{ row.type==='notice'?'通知':'公告' }}</el-tag></template></el-table-column>
        <el-table-column label="创建时间" width="170"><template #default="{ row }">{{ fmt(row.createTime) }}</template></el-table-column>
        <el-table-column label="操作" width="160"><template #default="{ row }"><el-button size="small" @click="handleEdit(row)">编辑</el-button><el-button size="small" type="danger" @click="handleDelete(row)">删除</el-button></template></el-table-column>
      </el-table>
    </div>

    <el-dialog :title="dialogTitle" v-model="dialogVisible" width="560px">
      <div style="margin-bottom:12px;display:flex;justify-content:flex-end">
        <el-button size="small" text @click="toggleJsonMode">{{ jsonMode ? '表单模式' : 'JSON模式' }}</el-button>
      </div>
      <template v-if="jsonMode">
        <el-input v-model="jsonText" type="textarea" rows="14" style="font-family:monospace;font-size:13px" />
      </template>
      <el-form v-else :model="form" label-width="80px">
        <el-form-item label="标题"><el-input v-model="form.title" /></el-form-item>
        <el-form-item label="类型"><el-radio-group v-model="form.type"><el-radio value="notice">通知</el-radio><el-radio value="announcement">公告</el-radio></el-radio-group></el-form-item>
        <el-form-item label="内容"><el-input v-model="form.content" type="textarea" rows="6" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="dialogVisible=false">取消</el-button><el-button type="primary" @click="handleSave">保存</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '@/api/index'
import { deleteNoticesBatch } from '@/api/admin'
import { useBatchSelect } from '@/composables/useBatchSelect'
import { ElMessage, ElMessageBox } from 'element-plus'

const list = ref([]); const loading = ref(true)
const dialogVisible = ref(false); const dialogTitle = ref('新增公告'); const form = ref({}); const editId = ref(null)
const jsonMode = ref(false); const jsonText = ref('')
const { selIds, batchLoading, handleSelectionChange, handleBatchDelete } = useBatchSelect(deleteNoticesBatch, '条公告')
const fmt = t => t?new Date(t).toLocaleString('zh-CN'):'-'

function stripJsonComments(text) { return text.replace(/\/\/.*$/gm, '').replace(/^\s*\n/gm, '') }
function buildAnnotatedJson(obj, ann) { return JSON.stringify(obj, null, 2).split('\n').map(line => { const m = line.match(/^\s+"(\w+)"/); return m && ann[m[1]] ? line + ' // ' + ann[m[1]] : line }).join('\n') }
const NOTICE_ANN = { title:'公告标题', type:'notice|announcement', content:'公告内容' }

function toggleJsonMode() { jsonMode.value = !jsonMode.value; if (jsonMode.value) jsonText.value = buildAnnotatedJson(form.value, NOTICE_ANN); else try { form.value = JSON.parse(stripJsonComments(jsonText.value)) } catch(e){ ElMessage.warning('JSON格式有误') } }

async function load() { loading.value = true; try { const res = await api.get('/admin/notices'); list.value = res.notices || [] } catch(e){ console.error('加载公告列表失败:', e) } finally { loading.value = false } }
function handleAdd() { dialogTitle.value='新增公告'; form.value={title:'',type:'notice',content:''}; editId.value=null; jsonMode.value=false; dialogVisible.value=true }
function handleEdit(row) { dialogTitle.value='编辑公告'; form.value={...row}; editId.value=row.id; jsonMode.value=false; dialogVisible.value=true }
async function handleSave() {
  try {
    const data = jsonMode.value ? JSON.parse(stripJsonComments(jsonText.value)) : form.value
    editId.value ? await api.put(`/admin/notices/${editId.value}`, data) : await api.post('/admin/notices', data)
    ElMessage.success('已保存'); dialogVisible.value=false; load()
  } catch(e){ console.error('保存公告失败:', e); ElMessage.error('操作失败，请稍后重试') }
}
async function doBatchDelete() { const ok = await handleBatchDelete(); if (ok) load() }
async function handleDelete(row) { try { await ElMessageBox.confirm(`确定删除「${row.title}」？`,'确认',{type:'warning'}); await api.delete(`/admin/notices/${row.id}`); ElMessage.success('已删除'); load() } catch(e){ console.error('删除公告失败:', e); ElMessage.error('操作失败，请稍后重试') } }
onMounted(load)
</script>

<style scoped>
.main { padding: 20px 24px; } .main h2 { font-size: 18px; margin-bottom: 12px; color: #303133; }
.card { background: #fff; padding: 16px; border-radius: 4px; box-shadow: 0 1px 4px rgba(0,0,0,.06); }
.toolbar { display: flex; gap: 8px; margin-bottom: 12px; }
</style>
