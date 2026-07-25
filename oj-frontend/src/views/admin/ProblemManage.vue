<template>
  <div class="main" v-loading="loading">
    <h2>题目管理</h2>
    <div class="card">
      <div class="toolbar">
        <el-input v-model="keyword" placeholder="搜索标题" style="width:200px" clearable @clear="load" @keyup.enter="load" />
        <el-input v-model="filterUserId" placeholder="用户ID" style="width:120px" clearable @clear="load" @keyup.enter="load" />
        <el-button type="primary" @click="load">搜索</el-button>
        <el-button @click="keyword='';filterUserId='';load()">重置</el-button>
        <el-button type="success" @click="handleAdd">新增题目</el-button>
        <el-button type="warning" :disabled="!selIds.length" @click="handleExport">导出选中({{ selIds.length }})</el-button>
        <el-button type="danger" :disabled="!selIds.length" :loading="batchLoading" @click="handleBatchDel">批量删除({{ selIds.length }})</el-button>
        <el-button @click="handleImportClick">导入</el-button>
        <input ref="fileInput" type="file" accept=".json" style="display:none" @change="handleImportFile" />
      </div>
      <el-table :data="problems" stripe row-key="id" @row-click="handleRowClick" highlight-current-row @selection-change="handleSelectionChange">
        <el-table-column type="selection" width="50" />
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="title" label="标题" min-width="200" />
        <el-table-column label="难度" width="90"><template #default="{ row }"><el-tag :type="row.difficulty==='EASY'?'success':row.difficulty==='MEDIUM'?'warning':'danger'" size="small">{{ {EASY:'简单',MEDIUM:'中等',HARD:'困难'}[row.difficulty] }}</el-tag></template></el-table-column>
        <el-table-column prop="timeLimit" label="时限(ms)" width="90" />
        <el-table-column prop="memoryLimit" label="内存(KB)" width="90" />
        <el-table-column label="操作" width="280">
          <template #default="{ row }"><el-button size="small" @click.stop="handleEdit(row)">编辑</el-button><el-button size="small" type="success" @click.stop="selectProblem(row)">用例</el-button><el-button size="small" type="warning" @click.stop="handleVersions(row)">版本</el-button><el-button size="small" type="danger" @click.stop="handleDelete(row)">删除</el-button></template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 选中题目后的测试用例面板 -->
    <div class="card" style="margin-top:16px" v-if="selectedId">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;border-bottom:2px solid #ebeef5;padding-bottom:10px">
        <button class="ctab-btn active">测试用例 — 题目 #{{ selectedId }}</button>
        <div style="display:flex;gap:8px">
          <el-button size="small" type="primary" @click="handleAddTC">新增用例</el-button>
          <el-button size="small" type="success" @click="triggerBatchImport">批量导入</el-button>
          <el-button size="small" type="danger" :disabled="!tcSelection.length" @click="handleBatchDeleteTC">批量删除({{ tcSelection.length }})</el-button>
          <input type="file" ref="batchFileInput" multiple accept=".in,.out,.txt" style="display:none" @change="handleBatchFiles" />
        </div>
      </div>
      <el-table :data="testcases" stripe size="small" @selection-change="onTcSelectionChange">
        <el-table-column type="selection" width="40" />
        <el-table-column prop="sortOrder" label="#" width="50" />
        <el-table-column label="输入" min-width="150"><template #default="{ row }"><span class="tc-prev">{{ row.inputData?.substring(0,50) }}{{ (row.inputData?.length||0)>50?'...':'' }}</span></template></el-table-column>
        <el-table-column label="输出" min-width="150"><template #default="{ row }"><span class="tc-prev">{{ row.outputData?.substring(0,50) }}{{ (row.outputData?.length||0)>50?'...':'' }}</span></template></el-table-column>
        <el-table-column label="判题模式" width="80"><template #default="{ row }"><el-tag :type="row.judgeMode==='spj'?'warning':''" size="small">{{ row.judgeMode==='spj'?'SPJ':'标准' }}</el-tag></template></el-table-column>
        <el-table-column label="样例" width="65"><template #default="{ row }"><el-tag :type="row.isShow?'success':'info'" size="small">{{ row.isShow?'是':'否' }}</el-tag></template></el-table-column>
        <el-table-column label="操作" width="160"><template #default="{ row }"><el-button size="small" @click="handleEditTC(row)">编辑</el-button><el-button size="small" type="danger" @click="handleDeleteTC(row)">删除</el-button></template></el-table-column>
      </el-table>
    </div>

    <!-- 题目编辑弹窗（含测试用例） -->
    <el-dialog :title="dialogTitle" v-model="dialogVisible" width="960px">
      <div style="margin-bottom:8px;display:flex;justify-content:flex-end">
        <el-button size="small" text @click="toggleJsonMode">{{ jsonMode ? '表单模式' : 'JSON模式' }}</el-button>
      </div>
      <!-- 表单模式 -->
      <template v-if="!jsonMode">
        <el-form :model="form" label-width="100px">
          <el-form-item label="标题"><el-input v-model="form.title" /></el-form-item>
          <el-row :gutter="16"><el-col :span="12"><el-form-item label="出题人ID"><el-input v-model="form.userId" /></el-form-item></el-col><el-col :span="12"><el-form-item label="难度"><el-select v-model="form.difficulty"><el-option label="简单" value="EASY" /><el-option label="中等" value="MEDIUM" /><el-option label="困难" value="HARD" /></el-select></el-form-item></el-col></el-row>
          <el-row :gutter="16"><el-col :span="12"><el-form-item label="时限(ms)">
            <el-input-number v-model="form.timeLimit" :min="100" :step="100" style="width:100%" />
            <div style="font-size:12px;color:#909399;margin-top:2px">{{ (form.timeLimit / 1000).toFixed(1) }} 秒</div>
          </el-form-item></el-col><el-col :span="12"><el-form-item label="内存(KB)">
            <el-input-number v-model="form.memoryLimit" :min="1024" :step="1024" style="width:100%" />
            <div style="font-size:12px;color:#909399;margin-top:2px">{{ (form.memoryLimit / 1024).toFixed(0) }} MB</div>
          </el-form-item></el-col></el-row>
          <el-form-item label="描述"><el-input v-model="form.description" type="textarea" rows="3" /></el-form-item>
          <el-form-item label="描述(中文)"><el-input v-model="form.descriptionZh" type="textarea" rows="3" /></el-form-item>
          <el-form-item label="输入说明"><el-input v-model="form.inputDesc" type="textarea" rows="2" /></el-form-item>
          <el-form-item label="输入说明(中文)"><el-input v-model="form.inputDescZh" type="textarea" rows="2" /></el-form-item>
          <el-form-item label="输出说明"><el-input v-model="form.outputDesc" type="textarea" rows="2" /></el-form-item>
          <el-form-item label="输出说明(中文)"><el-input v-model="form.outputDescZh" type="textarea" rows="2" /></el-form-item>
          <el-form-item label="数据范围"><el-input v-model="form.constraints" type="textarea" rows="2" /></el-form-item>
          <el-form-item label="数据范围(中文)"><el-input v-model="form.constraintsZh" type="textarea" rows="2" /></el-form-item>
          <el-form-item label="默认语言"><el-select v-model="form.defaultLang"><el-option label="英文" value="en" /><el-option label="中文" value="zh" /></el-select></el-form-item>
          <el-form-item label="标签（F41）">
            <div style="display:flex;flex-wrap:wrap;gap:6px;margin-bottom:6px;" v-if="selectedTagNames.length">
              <el-tag v-for="t in selectedTagNames" :key="t" closable size="small" @close="removeSelectedTag(t)">{{ t }}</el-tag>
            </div>
            <el-select v-model="newTagName" placeholder="搜索并选择标签..." filterable clearable size="small" style="width:100%" @change="onTagPicked">
              <el-option-group v-for="g in tagGroups" :key="g.category" :label="g.category">
                <el-option v-for="t in g.tags" :key="t.id" :label="t.name" :value="t.name" :disabled="selectedTagNames.includes(t.name)">
                  <span :style="{display:'inline-block',width:'10px',height:'10px',borderRadius:'50%',background:t.color||'#409EFF',marginRight:'8px'}"></span>
                  {{ t.name }}
                </el-option>
              </el-option-group>
            </el-select>
          </el-form-item>
        </el-form>

      </template>
      <!-- JSON模式 -->
      <template v-else>
        <el-input v-model="jsonText" type="textarea" rows="24" style="font-family:monospace;font-size:13px" />
      </template>
      <template #footer>
        <el-button @click="dialogVisible=false">取消</el-button>
        <el-button type="primary" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>

    <!-- 测试用例独立对话框 -->
    <el-dialog :title="tcTitle" v-model="tcVisible" width="700px" append-to-body>
      <el-form :model="tcForm" label-width="80px">
        <el-form-item label="输入数据"><el-input v-model="tcForm.inputData" type="textarea" rows="4" /></el-form-item>
        <el-form-item label="输出数据"><el-input v-model="tcForm.outputData" type="textarea" rows="4" /></el-form-item>
        <el-form-item label="排序"><el-input-number v-model="tcForm.sortOrder" :min="0" /></el-form-item>
        <el-form-item label="样例"><el-switch v-model="tcForm.isShow" /></el-form-item>
        <el-divider content-position="left">Special Judge (SPJ) 配置</el-divider>
        <el-form-item label="判题模式">
          <el-radio-group v-model="tcForm.judgeMode">
            <el-radio value="standard">标准比对 (STANDARD)</el-radio>
            <el-radio value="spj">自定义判题 (SPJ)</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="SPJ 代码" v-if="tcForm.judgeMode === 'spj'">
          <el-input v-model="tcForm.spjCode" type="textarea" rows="8"
            placeholder="C++ 或 Python SPJ 程序。&#10;stdin: 选手输出 + ---EXPECTED--- + 期望输出 + ---INPUT--- + 输入数据&#10;exitCode: 0=AC, 1=WA, 2=PE" />
        </el-form-item>
      </el-form>
      <template #footer><el-button @click="tcVisible=false">取消</el-button><el-button type="primary" @click="handleSaveTC">保存</el-button></template>
    </el-dialog>

    <!-- 版本历史对话框 -->
    <el-dialog title="版本历史" v-model="versionVisible" width="700px">
      <el-table :data="versions" stripe size="small" max-height="400">
        <el-table-column prop="version" label="版本号" width="80">
          <template #default="{ row }">v{{ row.version }}</template>
        </el-table-column>
        <el-table-column prop="title" label="标题" min-width="180" />
        <el-table-column prop="createTime" label="创建时间" width="180">
          <template #default="{ row }">{{ new Date(row.createTime).toLocaleString('zh-CN') }}</template>
        </el-table-column>
        <el-table-column label="操作" width="160">
          <template #default="{ row }">
            <el-button size="small" @click="viewVersion(row)">查看</el-button>
            <el-button size="small" type="warning" @click="restoreVer(versionProblemId, row.id)">恢复</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div v-if="!versions.length" style="text-align:center;color:#909399;padding:20px">暂无版本记录</div>
    </el-dialog>

    <!-- 版本内容查看对话框 -->
    <el-dialog :title="'版本 v' + viewVerData.version" v-model="viewVerVisible" width="800px">
      <el-form label-width="100px">
        <el-form-item label="标题"><strong>{{ viewVerData.title }}</strong></el-form-item>
        <el-form-item label="时限"><span>{{ viewVerData.timeLimit }}ms</span></el-form-item>
        <el-form-item label="内存"><span>{{ viewVerData.memoryLimit }}KB</span></el-form-item>
        <el-form-item label="难度"><el-tag :type="viewVerData.difficulty==='EASY'?'success':viewVerData.difficulty==='MEDIUM'?'warning':'danger'" size="small">{{ {EASY:'简单',MEDIUM:'中等',HARD:'困难'}[viewVerData.difficulty]||viewVerData.difficulty }}</el-tag></el-form-item>
        <el-form-item label="描述"><pre style="white-space:pre-wrap;font-family:inherit;margin:0">{{ viewVerData.description }}</pre></el-form-item>
        <el-form-item label="输入说明"><pre style="white-space:pre-wrap;font-family:inherit;margin:0">{{ viewVerData.inputDesc }}</pre></el-form-item>
        <el-form-item label="输出说明"><pre style="white-space:pre-wrap;font-family:inherit;margin:0">{{ viewVerData.outputDesc }}</pre></el-form-item>
        <el-form-item label="约束"><pre style="white-space:pre-wrap;font-family:inherit;margin:0">{{ viewVerData.constraints }}</pre></el-form-item>
        <el-form-item label="标签">{{ viewVerData.tags }}</el-form-item>
      </el-form>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted, computed, nextTick } from 'vue'
import { listAdminProblems, createProblem, updateProblem, deleteAdminProblem, listTestCases, addTestCase, updateTestCase, deleteTestCase, batchSaveTestCases, exportProblems, importProblems, fetchProblemVersions, fetchProblemVersion, restoreProblemVersion, deleteProblemsBatch } from '@/api/admin'
import { useBatchSelect } from '@/composables/useBatchSelect'
import { listTagsFlat } from '@/api/tag'
import { ElMessage, ElMessageBox } from 'element-plus'
const problems = ref([]); const loading = ref(true); const keyword = ref(''); const filterUserId = ref('')
const { selIds, batchLoading, handleSelectionChange, handleBatchDelete } = useBatchSelect(deleteProblemsBatch, '题目')
const dialogVisible = ref(false); const dialogTitle = ref('新增题目'); const form = ref({}); const editId = ref(null)
const jsonMode = ref(false); const jsonText = ref('')

// F41: Tag selector
const tagGroups = ref([])
const allTags = ref([])
const newTagName = ref('')
const selectedTagNames = computed(() => {
  if (!form.value.tags) return []
  return form.value.tags.split(',').map(t => t.trim()).filter(Boolean)
})
function onTagPicked(name) {
  if (!name) return
  const current = new Set(selectedTagNames.value)
  current.add(name)
  form.value.tags = [...current].join(', ')
  newTagName.value = ''
}
function removeSelectedTag(name) {
  const current = selectedTagNames.value.filter(t => t !== name)
  form.value.tags = current.join(', ')
}
async function loadTags() {
  try {
    const flat = await listTagsFlat()
    allTags.value = flat
    // 分组
    const groups = {}
    for (const t of flat) {
      if (!groups[t.category]) groups[t.category] = { category: t.category, tags: [] }
      groups[t.category].tags.push(t)
    }
    tagGroups.value = Object.values(groups)
  } catch (e) { console.error('加载标签失败:', e) }
}

// 独立测试用例面板
const selectedId = ref(null); const testcases = ref([])
const tcVisible = ref(false); const tcTitle = ref('新增用例'); const tcForm = ref({}); const tcEditId = ref(null)
const batchFileInput = ref(null)
const tcSelection = ref([])
function onTcSelectionChange(rows) { tcSelection.value = rows }

function triggerBatchImport() { batchFileInput.value?.click() }

async function handleBatchFiles(e) {
  const files = [...e.target.files]
  if (files.length === 0) return
  // Pair .in and .out files by name prefix
  const pairs = {}
  for (const f of files) {
    const name = f.name.replace(/\.(in|out|txt)$/i, '')
    if (!pairs[name]) pairs[name] = {}
    if (f.name.endsWith('.out')) pairs[name].outFile = f
    else pairs[name].inFile = f
  }
  // Read file contents — sort by numeric prefix to preserve order
  const cases = []
  let order = testcases.value.length
  const sortedNames = Object.keys(pairs).sort((a, b) => {
    const na = parseInt(a) || 0
    const nb = parseInt(b) || 0
    return na - nb || a.localeCompare(b)
  })
  for (const name of sortedNames) {
    const pair = pairs[name]
    if (!pair.inFile || !pair.outFile) continue
    const inputData = await pair.inFile.text()
    const outputData = await pair.outFile.text()
    if (!inputData.trim() || !outputData.trim()) continue
    cases.push({ inputData, outputData, sortOrder: ++order, isShow: false })
  }
  if (cases.length === 0) { ElMessage.warning('未找到匹配的 .in/.out 文件对'); return }
  try {
    await batchSaveTestCases(selectedId.value, cases)
    ElMessage.success(`已导入 ${cases.length} 个测试用例`)
    loadTC()
  } catch(e) { ElMessage.error('批量导入失败') }
  e.target.value = ''
}

// 版本管理
const versionVisible = ref(false); const versions = ref([]); const versionProblemId = ref(null)
const viewVerVisible = ref(false); const viewVerData = ref({})

function stripJsonComments(text) { return text.replace(/\/\/.*$/gm, '').replace(/^\s*\n/gm, '') }
function toggleJsonMode() { jsonMode.value = !jsonMode.value; if (jsonMode.value) try { jsonText.value = JSON.stringify(form.value, null, 2) } catch(e){ console.error('JSON序列化失败:', e) } else try { form.value = JSON.parse(stripJsonComments(jsonText.value)) } catch(e){ ElMessage.warning('JSON格式有误') } }

async function load() { loading.value = true; try { problems.value = await listAdminProblems(keyword.value, filterUserId.value || undefined) } catch(e){ console.error('加载题目列表失败:', e) } finally { loading.value = false } }
function handleAdd() { dialogTitle.value='新增题目'; form.value={userId:null,title:'',difficulty:'EASY',timeLimit:1000,memoryLimit:262144,description:'',descriptionZh:'',inputDesc:'',inputDescZh:'',outputDesc:'',outputDescZh:'',constraints:'',constraintsZh:'',defaultLang:'en',tags:''}; editId.value=null; jsonMode.value=false; dialogVisible.value=true; if (!allTags.value.length) loadTags() }
function handleEdit(row) { dialogTitle.value='编辑题目'; form.value={id:row.id,userId:row.userId,title:row.title,difficulty:row.difficulty,timeLimit:row.timeLimit,memoryLimit:row.memoryLimit,description:row.description||'',descriptionZh:row.descriptionZh||'',inputDesc:row.inputDesc||'',inputDescZh:row.inputDescZh||'',outputDesc:row.outputDesc||'',outputDescZh:row.outputDescZh||'',constraints:row.constraints||'',constraintsZh:row.constraintsZh||'',defaultLang:row.defaultLang||'en',tags:row.tags||''}; editId.value=row.id; jsonMode.value=false; dialogVisible.value=true; if (!allTags.value.length) loadTags() }

async function handleSave() {
  try {
    const data = jsonMode.value ? JSON.parse(stripJsonComments(jsonText.value)) : form.value
    if (!jsonMode.value && data.userId != null) data.userId = Number(data.userId)
    editId.value ? await updateProblem(editId.value, data) : await createProblem(data)
    ElMessage.success('已保存'); dialogVisible.value = false; load()
  } catch(e){ console.error('保存题目失败:', e); ElMessage.error('操作失败，请稍后重试') }
}

async function handleDelete(row) { try { await ElMessageBox.confirm(`确定删除「${row.title}」？`,'确认',{type:'warning'}); await deleteAdminProblem(row.id); ElMessage.success('已删除'); if(selectedId.value===row.id) selectedId.value=null; load() } catch(e){ console.error('删除题目失败:', e); ElMessage.error('操作失败，请稍后重试') } }
async function handleBatchDel() { const idsToDelete = [...selIds.value]; const ok = await handleBatchDelete(); if (ok) { if (selectedId.value && idsToDelete.includes(selectedId.value)) selectedId.value = null; load() } }

// 旧版测试用例操作
function selectProblem(row) { selectedId.value=row.id; loadTC(); nextTick(() => { document.querySelector('.card[style]')?.scrollIntoView({behavior:'smooth',block:'center'}) }) }
async function loadTC() { try { testcases.value = await listTestCases(selectedId.value) } catch(e){ console.error('加载测试用例失败:', e) } }
function handleAddTC() { tcTitle.value='新增用例'; tcForm.value={inputData:'',outputData:'',sortOrder:testcases.value.length,isShow:false,judgeMode:'standard',spjCode:''}; tcEditId.value=null; tcVisible.value=true }
function handleEditTC(row) { tcTitle.value='编辑用例'; tcForm.value={...row}; tcEditId.value=row.id; tcVisible.value=true }
async function handleSaveTC() {
  try {
    tcEditId.value ? await updateTestCase(tcEditId.value, tcForm.value) : await addTestCase(selectedId.value, tcForm.value)
    ElMessage.success('已保存'); tcVisible.value=false; loadTC()
  } catch(e){ console.error('保存测试用例失败:', e); ElMessage.error('操作失败，请稍后重试') }
}
async function handleDeleteTC(row) {
  try { await ElMessageBox.confirm('确定删除此用例？','确认',{type:'warning'}); await deleteTestCase(row.id); ElMessage.success('已删除'); loadTC() } catch(e){ console.error('删除测试用例失败:', e); ElMessage.error('操作失败，请稍后重试') }
}
async function handleBatchDeleteTC() {
  const ids = tcSelection.value.map(r => r.id)
  if (ids.length === 0) return
  try {
    await ElMessageBox.confirm(`确定删除选中的 ${ids.length} 个测试用例？`, '批量删除', { type: 'warning' })
    await Promise.all(ids.map(id => deleteTestCase(id)))
    ElMessage.success(`已删除 ${ids.length} 个用例`)
    tcSelection.value = []
    loadTC()
  } catch(e) { console.error('批量删除测试用例失败:', e) }
}

// 恢复表格行点击
async function handleRowClick(row) { selectProblem(row) }

const fileInput = ref(null)

async function handleExport() {
  try {
    const data = await exportProblems(selIds.value)
    const blob = new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url; a.download = 'problems-export-' + new Date().toISOString().slice(0,10) + '.json'; a.click()
    URL.revokeObjectURL(url)
    ElMessage.success('已导出 ' + data.length + ' 个题目')
  } catch(e) { console.error('导出失败:', e); ElMessage.error('导出失败') }
}
function handleImportClick() { fileInput.value.click() }
async function handleImportFile(e) {
  const file = e.target.files[0]
  if (!file) return
  try {
    const res = await importProblems(file)
    ElMessage.success('导入完成：创建 ' + res.created + ' 个，跳过 ' + res.skipped + ' 个')
    if (res.skippedTitles && res.skippedTitles.length > 0) {
      ElMessage.warning('跳过：' + res.skippedTitles.join(', '))
    }
    load()
  } catch(e) { console.error('导入失败:', e); ElMessage.error('导入失败，请检查文件格式') }
  finally { e.target.value = '' }
}

// 版本管理
async function handleVersions(row) { versionProblemId.value = row.id; try { versions.value = await fetchProblemVersions(row.id) } catch(e) { console.error('加载版本失败:', e); ElMessage.error('加载版本失败') } versionVisible.value = true }
async function viewVersion(row) { try { viewVerData.value = await fetchProblemVersion(versionProblemId.value, row.id); viewVerVisible.value = true } catch(e) { console.error('获取版本失败:', e); ElMessage.error('获取版本失败') } }
async function restoreVer(problemId, versionId) {
  try { await ElMessageBox.confirm('恢复到此版本将覆盖当前内容，继续？','确认',{type:'warning'}); await restoreProblemVersion(problemId, versionId); ElMessage.success('已恢复，新版本已创建'); versionVisible.value = false; load() } catch(e) { console.error('恢复版本失败:', e); ElMessage.error('恢复失败') }
}

onMounted(() => { load(); loadTags() })
</script>

<style scoped>
.main { padding: 20px 24px; } .main h2 { font-size: 18px; margin-bottom: 12px; color: #303133; }
.card { background: #fff; padding: 16px; border-radius: 4px; box-shadow: 0 1px 4px rgba(0,0,0,.06); }
.toolbar { display: flex; gap: 8px; margin-bottom: 12px; flex-wrap: wrap; }
.tc-prev { font-family: monospace; font-size: 12px; color: #909399; }
.ctab-btn { padding: 10px 20px; border: none; background: none; font-size: 14px; color: #909399; cursor: pointer; border-bottom: 2px solid transparent; margin-bottom: -2px; transition: all 0.2s; }
.ctab-btn.active { color: #409eff; border-bottom-color: #409eff; }
</style>
