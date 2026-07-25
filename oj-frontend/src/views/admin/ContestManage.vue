<template>
  <div class="main" v-loading="loading">
    <h2>竞赛管理</h2>
    <div class="card">
      <div class="toolbar"><el-button type="success" @click="handleAdd">新增竞赛</el-button><el-button type="danger" :disabled="!selIds.length" :loading="batchLoading" @click="doBatchDelete">批量删除({{ selIds.length }})</el-button></div>
      <el-table :data="contests" stripe row-key="id" @selection-change="handleSelectionChange" @row-click="selectContest" highlight-current-row>
        <el-table-column type="selection" width="50" />
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="title" label="竞赛名称" min-width="200" />
        <el-table-column label="开始时间" width="170"><template #default="{ row }">{{ formatTime(row.startTime) }}</template></el-table-column>
        <el-table-column label="结束时间" width="170"><template #default="{ row }">{{ formatTime(row.endTime) }}</template></el-table-column>
        <el-table-column label="状态" width="100"><template #default="{ row }"><el-tag :type="row.status==='RUNNING'?'success':row.status==='UPCOMING'?'warning':'info'" size="small">{{ {RUNNING:'进行中',UPCOMING:'即将开始',ENDED:'已结束'}[row.status]||row.status }}</el-tag></template></el-table-column>
        <el-table-column label="操作" width="160"><template #default="{ row }"><el-button size="small" @click.stop="handleEdit(row)">编辑</el-button><el-button size="small" type="danger" @click.stop="handleDelete(row)">删除</el-button></template></el-table-column>
      </el-table>
    </div>

    <!-- Contest tabs: Problems + Announcements -->
    <div class="card" style="margin-top:16px" v-if="selectedId">
      <div style="display:flex;gap:0;border-bottom:2px solid #ebeef5;margin-bottom:12px">
        <button class="ctab-btn" :class="{active:ctab==='problems'}" @click="ctab='problems'">题目管理</button>
        <button class="ctab-btn" :class="{active:ctab==='announcements'}" @click="ctab='announcements'">公告管理</button>
      </div>
      <!-- Problems -->
      <template v-if="ctab==='problems'">
        <div style="display:flex;justify-content:flex-end;margin-bottom:12px">
          <el-button size="small" type="primary" @click="openAddCP">添加题目</el-button>
        </div>
        <el-table :data="cpList" stripe size="small"><el-table-column prop="alias" label="编号" width="80" /><el-table-column prop="title" label="题目" /><el-table-column prop="sortOrder" label="排序" width="80" /><el-table-column label="操作" width="80"><template #default="{ row }"><el-button size="small" type="danger" @click="handleRemoveCP(row)">移除</el-button></template></el-table-column></el-table>
      </template>
      <!-- Announcements -->
      <template v-if="ctab==='announcements'">
        <div style="display:flex;justify-content:flex-end;margin-bottom:12px">
          <el-button size="small" type="primary" @click="openAddAnn">发布公告</el-button>
        </div>
        <el-table :data="annList" stripe size="small" v-if="annList.length">
          <el-table-column prop="title" label="标题" min-width="150" />
          <el-table-column prop="content" label="内容" min-width="200" show-overflow-tooltip />
          <el-table-column label="时间" width="160"><template #default="{ row }">{{ formatTime(row.createTime) }}</template></el-table-column>
          <el-table-column label="操作" width="160"><template #default="{ row }"><el-button size="small" @click="handleEditAnn(row)">编辑</el-button><el-button size="small" type="danger" @click="handleDeleteAnn(row)">删除</el-button></template></el-table-column>
        </el-table>
        <div v-else style="text-align:center;padding:32px;color:#999">暂无公告</div>
      </template>
    </div>

    <!-- Contest Dialog -->
    <el-dialog :title="dialogTitle" v-model="dialogVisible" width="520px">
      <div style="margin-bottom:12px;display:flex;justify-content:flex-end">
        <el-button size="small" text @click="toggleJsonMode">{{ jsonMode ? '表单模式' : 'JSON模式' }}</el-button>
      </div>
      <template v-if="jsonMode">
        <el-input v-model="jsonText" type="textarea" rows="16" style="font-family:monospace;font-size:13px" />
      </template>
      <el-form v-else :model="form" label-width="80px">
        <el-form-item label="标题"><el-input v-model="form.title" /></el-form-item>
        <el-form-item label="开始时间"><el-date-picker v-model="form.startTime" type="datetime" placeholder="选择时间" value-format="YYYY-MM-DDTHH:mm:ss" /></el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="时长(分)"><el-input-number v-model="form.duration" :min="1" /></el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="赛制"><el-select v-model="form.format"><el-option label="ACM" value="ACM" /><el-option label="OI" value="OI" /></el-select></el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="描述"><el-input v-model="form.description" type="textarea" rows="3" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="dialogVisible=false">取消</el-button><el-button type="primary" @click="handleSave">保存</el-button></template>
    </el-dialog>

    <!-- Add Problem Dialog -->
    <el-dialog title="添加题目到竞赛" v-model="addProbVisible" width="500px">
      <div style="margin-bottom:12px;display:flex;justify-content:flex-end">
        <el-button size="small" text @click="toggleCpJsonMode">{{ cpJsonMode ? '表单模式' : 'JSON模式' }}</el-button>
      </div>
      <template v-if="cpJsonMode">
        <el-input v-model="cpJsonText" type="textarea" rows="6" style="font-family:monospace;font-size:13px" />
      </template>
      <el-form v-else :model="cpForm" label-width="80px">
        <el-form-item label="题目"><el-select v-model="cpForm.problemId" filterable placeholder="搜索题目" style="width:100%"><el-option v-for="p in allProblems" :key="p.id" :label="`#${p.id} ${p.title}`" :value="p.id" /></el-select></el-form-item>
        <el-form-item label="编号"><el-input v-model="cpForm.alias" placeholder="如 A, B, C" /></el-form-item>
        <el-form-item label="排序"><el-input-number v-model="cpForm.sortOrder" :min="0" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="addProbVisible=false">取消</el-button><el-button type="primary" @click="handleAddCP">添加</el-button></template>
    </el-dialog>

    <!-- Announcement Dialog -->
    <el-dialog :title="annDialogTitle" v-model="annDialogVisible" width="500px">
      <div style="margin-bottom:12px;display:flex;justify-content:flex-end">
        <el-button size="small" text @click="toggleAnnJsonMode">{{ annJsonMode ? '表单模式' : 'JSON模式' }}</el-button>
      </div>
      <template v-if="annJsonMode">
        <el-input v-model="annJsonText" type="textarea" rows="8" style="font-family:monospace;font-size:13px" />
      </template>
      <el-form v-else :model="annForm" label-width="60px">
        <el-form-item label="标题"><el-input v-model="annForm.title" /></el-form-item>
        <el-form-item label="内容"><el-input v-model="annForm.content" type="textarea" rows="4" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="annDialogVisible=false">取消</el-button><el-button type="primary" @click="handleSaveAnn">保存</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { listAdminContests, createContest, updateContest, deleteContest, deleteContestsBatch, listContestProblems, addContestProblem, removeContestProblem, listAdminProblems, listContestAnnouncements, createContestAnnouncement, updateContestAnnouncement, deleteContestAnnouncement } from '@/api/admin'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useBatchSelect } from '@/composables/useBatchSelect'

const contests = ref([]); const loading = ref(true)
const dialogVisible = ref(false); const dialogTitle = ref('新增竞赛'); const form = ref({}); const editId = ref(null)
const jsonMode = ref(false); const jsonText = ref('')
const { selIds, batchLoading, handleSelectionChange, handleBatchDelete } = useBatchSelect(deleteContestsBatch, '个竞赛')

function stripJsonComments(text) { return text.replace(/\/\/.*$/gm, '').replace(/^\s*\n/gm, '') }
function buildAnnotatedJson(obj, ann) { return JSON.stringify(obj, null, 2).split('\n').map(line => { const m = line.match(/^\s+"(\w+)"/); return m && ann[m[1]] ? line + ' // ' + ann[m[1]] : line }).join('\n') }
const CONTEST_ANN = { title:'竞赛标题', description:'描述', startTime:'开始时间 (YYYY-MM-DDTHH:mm:ss)', duration:'时长(分钟)', format:'ACM|OI' }
const CP_ANN = { problemId:'题目ID', alias:'编号(如A,B,C)', sortOrder:'排序' }
const ANN_ANN = { title:'公告标题', content:'公告内容' }

// Contest problems
const selectedId = ref(null); const cpList = ref([])
const addProbVisible = ref(false); const allProblems = ref([])
const cpForm = ref({ problemId: null, alias: 'A', sortOrder: 0 })
const cpJsonMode = ref(false); const cpJsonText = ref('')
const ctab = ref('problems')

// Announcements
const annList = ref([])
const annDialogVisible = ref(false); const annDialogTitle = ref('发布公告')
const annForm = ref({ title: '', content: '' }); const annEditId = ref(null)
const annJsonMode = ref(false); const annJsonText = ref('')

function formatTime(t) { if (!t) return '-'; const s = String(t).replace('T',' '); return s.length > 16 ? s.substring(0,16) : s }

function toggleJsonMode() { jsonMode.value = !jsonMode.value; if (jsonMode.value) jsonText.value = buildAnnotatedJson(form.value, CONTEST_ANN); else try { form.value = JSON.parse(stripJsonComments(jsonText.value)) } catch(e){ ElMessage.warning('JSON格式有误') } }
function toggleCpJsonMode() { cpJsonMode.value = !cpJsonMode.value; if (cpJsonMode.value) cpJsonText.value = buildAnnotatedJson(cpForm.value, CP_ANN); else try { cpForm.value = JSON.parse(stripJsonComments(cpJsonText.value)) } catch(e){ ElMessage.warning('JSON格式有误') } }
function toggleAnnJsonMode() { annJsonMode.value = !annJsonMode.value; if (annJsonMode.value) annJsonText.value = buildAnnotatedJson(annForm.value, ANN_ANN); else try { annForm.value = JSON.parse(stripJsonComments(annJsonText.value)) } catch(e){ ElMessage.warning('JSON格式有误') } }

async function load() { loading.value = true; try { const res = await listAdminContests(); contests.value = res.contests || [] } catch(e){ console.error('加载竞赛列表失败:', e) } finally { loading.value = false } }
function handleAdd() { dialogTitle.value='新增竞赛'; form.value={title:'',description:'',startTime:'',duration:120,format:'ACM'}; editId.value=null; jsonMode.value=false; dialogVisible.value=true }
function handleEdit(row) { dialogTitle.value='编辑竞赛'; form.value={...row}; editId.value=row.id; jsonMode.value=false; dialogVisible.value=true }
async function handleSave() {
  try {
    const data = jsonMode.value ? JSON.parse(stripJsonComments(jsonText.value)) : form.value
    editId.value ? await updateContest(editId.value, data) : await createContest(data)
    ElMessage.success(editId.value?'已更新':'已创建'); dialogVisible.value=false; load()
  } catch(e){ console.error('保存竞赛失败:', e); ElMessage.error('操作失败，请稍后重试') }
}
async function handleDelete(row) { try { await ElMessageBox.confirm(`确定删除「${row.title}」？`,'确认',{type:'warning'}); await deleteContest(row.id); ElMessage.success('已删除'); if(selectedId.value===row.id) selectedId.value=null; load() } catch(e){ console.error('删除竞赛失败:', e); ElMessage.error('操作失败，请稍后重试') } }

async function doBatchDelete() { const ok = await handleBatchDelete(); if (ok) { selectedId.value = null; cpList.value = []; annList.value = []; load() } }

async function selectContest(row) { selectedId.value=row.id; ctab.value='problems'; await Promise.all([loadCP(), loadAnn()]); allProblems.value = await listAdminProblems() }
async function loadAnn() { try { annList.value = await listContestAnnouncements(selectedId.value) } catch(e){ console.error('加载公告失败:', e) } }
function openAddAnn() { annDialogTitle.value='发布公告'; annForm.value={title:'',content:''}; annEditId.value=null; annJsonMode.value=false; annDialogVisible.value=true }
function handleEditAnn(row) { annDialogTitle.value='编辑公告'; annForm.value={title:row.title,content:row.content}; annEditId.value=row.id; annJsonMode.value=false; annDialogVisible.value=true }
async function handleSaveAnn() {
  try {
    const data = annJsonMode.value ? JSON.parse(stripJsonComments(annJsonText.value)) : annForm.value
    if (annEditId.value) { await updateContestAnnouncement(selectedId.value, annEditId.value, data) }
    else { await createContestAnnouncement(selectedId.value, data) }
    ElMessage.success(annEditId.value?'已更新':'已发布'); annDialogVisible.value=false; loadAnn()
  } catch(e){ console.error('保存竞赛失败:', e); ElMessage.error('操作失败，请稍后重试') }
}
async function handleDeleteAnn(row) {
  try { await ElMessageBox.confirm('确定删除该公告？','确认',{type:'warning'}); await deleteContestAnnouncement(selectedId.value, row.id); ElMessage.success('已删除'); loadAnn() } catch(e){ console.error('删除公告失败:', e); ElMessage.error('操作失败，请稍后重试') }
}
function nextAlias() {
  if (!cpList.value.length) return 'A'
  const last = cpList.value[cpList.value.length - 1].alias
  if (!last) return 'A'
  let chars = last.split('')
  let i = chars.length - 1
  while (i >= 0) {
    if (chars[i] === 'Z') { chars[i] = 'A'; i-- }
    else { chars[i] = String.fromCharCode(chars[i].charCodeAt(0) + 1); break }
  }
  if (i < 0) chars.unshift('A')
  return chars.join('')
}
function nextSort() {
  if (!cpList.value.length) return 0
  return Math.max(...cpList.value.map(cp => cp.sortOrder || 0)) + 1
}
function openAddCP() {
  cpForm.value = { problemId: null, alias: nextAlias(), sortOrder: nextSort() }
  cpJsonMode.value = false; addProbVisible.value = true
}
async function loadCP() { try { cpList.value = await listContestProblems(selectedId.value) } catch(e){ console.error('加载竞赛题目失败:', e) } }
async function handleAddCP() {
  try {
    const data = cpJsonMode.value ? JSON.parse(stripJsonComments(cpJsonText.value)) : cpForm.value
    await addContestProblem(selectedId.value, data); ElMessage.success('已添加'); addProbVisible.value=false
    cpForm.value={problemId:null,alias:nextAlias(),sortOrder:nextSort()}; loadCP()
  } catch(e){ console.error('保存竞赛失败:', e); ElMessage.error('操作失败，请稍后重试') }
}
async function handleRemoveCP(row) { try { await removeContestProblem(selectedId.value, row.id); ElMessage.success('已移除'); loadCP() } catch(e){ console.error('移除题目失败:', e); ElMessage.error('操作失败，请稍后重试') } }

onMounted(load)
</script>

<style scoped>
.main { padding: 20px 24px; } .main h2 { font-size: 18px; margin-bottom: 12px; color: #303133; }
.card { background: #fff; padding: 16px; border-radius: 4px; box-shadow: 0 1px 4px rgba(0,0,0,.06); }
.toolbar { display: flex; gap: 8px; margin-bottom: 12px; }
.ctab-btn {
  padding: 10px 20px; border: none; background: none;
  font-size: 14px; color: #909399; cursor: pointer;
  border-bottom: 2px solid transparent; margin-bottom: -2px;
  transition: all 0.2s;
}
.ctab-btn:hover { color: #303133; }
.ctab-btn.active { color: var(--color-accent); border-bottom-color: var(--color-accent); }
</style>
