<template>
  <div class="main" v-loading="loading">
    <h2>用户管理</h2>
    <div class="card">
      <div class="toolbar">
        <el-input v-model="keyword" placeholder="搜索账号/邮箱" style="width:240px" clearable @clear="load" @keyup.enter="load" />
        <el-button type="primary" @click="load">搜索</el-button>
        <el-button @click="keyword='';load()">重置</el-button>
        <el-button type="success" @click="handleAdd">新增用户</el-button>
        <el-button type="danger" :disabled="!selIds.length" :loading="batchLoading" @click="doBatchDelete">批量删除({{ selIds.length }})</el-button>
      </div>
      <el-table :data="users" stripe row-key="id" @selection-change="handleSelectionChange">
        <el-table-column type="selection" width="50" />
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="account" label="账号" width="120" />
        <el-table-column prop="email" label="邮箱" width="180" />
        <el-table-column label="权限" width="90"><template #default="{ row }"><el-tag :type="row.problemPermission?'danger':'info'" size="small">{{ row.problemPermission?'管理员':'普通' }}</el-tag></template></el-table-column>
        <el-table-column label="状态" width="80"><template #default="{ row }"><el-tag :type="row.banned?'danger':'success'" size="small">{{ row.banned?'禁用':'正常' }}</el-tag></template></el-table-column>
        <el-table-column label="在线" width="70"><template #default="{ row }"><span class="online-dot" :class="{ online: isOnline(row) }" />{{ isOnline(row)?'在线':'离线' }}</template></el-table-column>
        <el-table-column prop="createTime" label="注册时间" width="170"><template #default="{ row }">{{ fmt(row.createTime) }}</template></el-table-column>
        <el-table-column label="操作" min-width="200">
          <template #default="{ row }">
            <el-button size="small" @click="handleEdit(row)">编辑</el-button>
            <el-button size="small" :type="row.banned?'success':'warning'" @click="handleToggleBan(row)">{{ row.banned?'启用':'禁用' }}</el-button>
            <el-button size="small" type="danger" @click="handleDelete(row)">删除</el-button>
            <el-button size="small" type="primary" @click="handleSendMsg(row)">发消息</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog :title="dialogTitle" v-model="dialogVisible" width="480px">
      <div style="margin-bottom:12px;display:flex;justify-content:flex-end">
        <el-button size="small" text @click="toggleJsonMode">{{ jsonMode ? '表单模式' : 'JSON模式' }}</el-button>
      </div>
      <template v-if="jsonMode">
        <el-input v-model="jsonText" type="textarea" rows="12" style="font-family:monospace;font-size:13px" />
      </template>
      <el-form v-else :model="form" label-width="80px">
        <el-form-item label="账号"><el-input v-model="form.account" /></el-form-item>
        <el-form-item label="密码"><el-input v-model="form.password" :placeholder="isEdit?'留空不修改':''" show-password /></el-form-item>
        <el-form-item label="邮箱"><el-input v-model="form.email" /></el-form-item>
        <el-form-item label="管理员" v-if="isEdit"><el-switch v-model="form.problemPermission" :active-value="1" :inactive-value="0" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="dialogVisible=false">取消</el-button><el-button type="primary" @click="handleSave">保存</el-button></template>
    </el-dialog>

    <el-dialog title="发送系统消息" v-model="msgVisible" width="420px">
      <p style="margin:0 0 8px;color:var(--color-muted)">发送给：<b>{{ msgTarget?.account }}</b></p>
      <el-input v-model="msgContent" type="textarea" :rows="4" placeholder="输入消息内容…" maxlength="500" show-word-limit />
      <template #footer>
        <el-button @click="msgVisible=false">取消</el-button>
        <el-button type="primary" :loading="msgSending" @click="doSendMsg">发送</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { listUsers, createUser, updateUser, deleteUser, setPermission, toggleBan, deleteUsersBatch } from '@/api/admin'
import api from '@/api/index'
import { useBatchSelect } from '@/composables/useBatchSelect'
import { ElMessage, ElMessageBox } from 'element-plus'
const users = ref([]); const loading = ref(true); const keyword = ref('')
const { selIds, batchLoading, handleSelectionChange, handleBatchDelete } = useBatchSelect(deleteUsersBatch, '用户')
async function doBatchDelete() { const ok = await handleBatchDelete(); if (ok) load() }
const dialogVisible = ref(false); const dialogTitle = ref('新增用户'); const form = ref({}); const editId = ref(null); const isEdit = ref(false)
const jsonMode = ref(false); const jsonText = ref('')
const fmt = t => t?new Date(t).toLocaleString('zh-CN'):'-'
const isOnline = row => row.lastActive && (Date.now() - new Date(row.lastActive).getTime()) < 5 * 60 * 1000

function stripJsonComments(text) { return text.replace(/\/\/.*$/gm, '').replace(/^\s*\n/gm, '') }
function buildAnnotatedJson(obj, ann) { return JSON.stringify(obj, null, 2).split('\n').map(line => { const m = line.match(/^\s+"(\w+)"/); return m && ann[m[1]] ? line + ' // ' + ann[m[1]] : line }).join('\n') }
const USER_ANN = { account:'账号', password:'密码(新建时必填)', email:'邮箱' }

function toggleJsonMode() { jsonMode.value = !jsonMode.value; if (jsonMode.value) jsonText.value = buildAnnotatedJson(form.value, USER_ANN); else try { form.value = JSON.parse(stripJsonComments(jsonText.value)) } catch(e){ ElMessage.warning('JSON格式有误') } }

async function load() { loading.value = true; try { const res = await listUsers(keyword.value); users.value = res.users || [] } catch(e){ console.error('加载用户列表失败:', e) } finally { loading.value = false } }
function handleAdd() { dialogTitle.value='新增用户'; form.value={account:'',password:'',email:''}; editId.value=null; isEdit.value=false; jsonMode.value=false; dialogVisible.value=true }
function handleEdit(row) { dialogTitle.value='编辑用户'; form.value={account:row.account,password:'',email:row.email||'',problemPermission:row.problemPermission}; editId.value=row.id; isEdit.value=true; jsonMode.value=false; dialogVisible.value=true }
async function handleSave() {
  try {
    const data = jsonMode.value ? JSON.parse(stripJsonComments(jsonText.value)) : form.value
    await (editId.value ? updateUser(editId.value, data) : createUser(data))
    if (isEdit.value && !jsonMode.value && form.value.problemPermission !== undefined) await setPermission(editId.value, form.value.problemPermission)
    if (isEdit.value && jsonMode.value && data.problemPermission !== undefined) await setPermission(editId.value, data.problemPermission)
    ElMessage.success(editId.value?'已更新':'已创建'); dialogVisible.value=false; load()
  } catch(e){ console.error('保存用户失败:', e) }
}
async function handleDelete(row) { try { await ElMessageBox.confirm(`确定删除「${row.account}」？`,'确认',{type:'warning'}); await deleteUser(row.id); ElMessage.success('已删除'); load() } catch(e){ console.error('删除用户失败:', e); ElMessage.error('操作失败，请稍后重试') } }

const msgVisible = ref(false); const msgTarget = ref(null); const msgContent = ref(''); const msgSending = ref(false)
function handleSendMsg(row) { msgTarget.value = row; msgContent.value = ''; msgVisible.value = true }
async function doSendMsg() {
  if (!msgContent.value.trim()) return
  msgSending.value = true
  try { await api.post('/admin/users/send-system-msg', { recipientUserId: msgTarget.value.id, content: msgContent.value }); ElMessage.success('已发送'); msgVisible.value = false }
  catch (e) { ElMessage.error('发送失败') }
  msgSending.value = false
}

async function handleToggleBan(row) { try { await toggleBan(row.id,!row.banned); ElMessage.success('已更新'); load() } catch(e){ console.error('封禁操作失败:', e); ElMessage.error('操作失败，请稍后重试') } }
onMounted(load)
</script>

<style scoped>
.main { padding: 20px 24px; } .main h2 { font-size: 18px; margin-bottom: 12px; color: #303133; }
.card { background: #fff; padding: 16px; border-radius: 4px; box-shadow: 0 1px 4px rgba(0,0,0,.06); }
.toolbar { display: flex; gap: 8px; margin-bottom: 12px; flex-wrap: wrap; }
.online-dot { display: inline-block; width: 8px; height: 8px; border-radius: 50%; background: #c0c4cc; margin-right: 6px; }
.online-dot.online { background: #67c23a; }
</style>
