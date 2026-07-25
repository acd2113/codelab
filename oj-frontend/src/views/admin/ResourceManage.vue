<template>
  <div class="main" v-loading="loading">
    <h2>资料管理</h2>
    <div class="card">
      <div class="toolbar">
        <el-input v-model="keyword" placeholder="搜索..." clearable @clear="load" @keyup.enter="load" style="width:180px" />
        <el-button type="primary" @click="load">搜索</el-button>
      </div>

      <div class="two-panel">
      <aside class="folder-panel">
        <div class="folder-header">
          <h3>📁 文件夹</h3>
          <el-button link type="primary" size="small" @click="addFolder(0)">+ 新建</el-button>
        </div>
        <div class="folder-tree">
          <div v-for="cat in adminCategories" :key="cat.id">
            <div class="folder-node" :class="{ selected: selectedFolders[cat.id] }" @click="toggleSelect(cat.id)">
              <span class="folder-icon" @click.stop="toggleExpand(cat.id)" style="cursor:pointer">{{ expandedFolders[cat.id] ? '📂' : '📁' }}</span>
              <span class="folder-name">{{ cat.name }}</span>
              <span class="folder-actions" @click.stop>
                <el-button link size="small" @click="addFolder(cat.id)" title="新建子文件夹"><el-icon><FolderAdd /></el-icon></el-button>
                <el-button link size="small" type="danger" @click="handleDeleteCat(cat)" title="删除文件夹"><el-icon><Delete /></el-icon></el-button>
              </span>
            </div>
            <div v-if="cat.children && cat.children.length && expandedFolders[cat.id]" style="padding-left:32px">
              <div v-for="child in cat.children" :key="child.id" class="folder-node sub" :class="{ selected: selectedFolders[child.id] }" @click="toggleSelect(child.id)">
                <span class="folder-icon" @click.stop="toggleExpand(child.id)" style="cursor:pointer">📁</span>
                <span class="folder-name">{{ child.name }}</span>
                <span class="folder-actions" @click.stop>
                  <el-button link size="small" type="danger" @click="handleDeleteCat(child)" title="删除文件夹"><el-icon><Delete /></el-icon></el-button>
                </span>
              </div>
            </div>
          </div>
        </div>
      </aside>

      <main class="content-panel">
        <div class="content-toolbar">
          <span class="current-path" v-if="currentPath">{{ currentPath }}</span>
          <span v-else class="current-path">全部资料</span>
          <el-select v-model="statusFilter" placeholder="状态" clearable @change="load" size="small" style="width:100px">
            <el-option label="全部" value="" />
            <el-option label="已发布" value="PUBLISHED" />
            <el-option label="已隐藏" value="HIDDEN" />
          </el-select>
          <el-button type="primary" size="small" @click="() => { const id = Object.keys(selectedFolders).filter(k => selectedFolders[k])[0]; $router.push(id ? `/resource/new?folderId=${id}` : '/resource/new') }">+ 添加资料</el-button>
          <el-button type="danger" size="small" :disabled="!selIds.length" :loading="batchLoading" @click="doBatchDelete">批量删除({{ selIds.length }})</el-button>
        </div>

        <el-table :data="resources" stripe size="small" row-key="id" @selection-change="handleSelectionChange">
          <el-table-column type="selection" width="45" />
          <el-table-column prop="id" label="ID" width="55" />
          <el-table-column prop="title" label="标题" min-width="180" show-overflow-tooltip />
          <el-table-column label="类型" width="85">
            <template #default="{ row }"><el-tag size="small" type="info">{{ typeLabel(row.resourceType) }}</el-tag></template>
          </el-table-column>
          <el-table-column label="状态" width="75">
            <template #default="{ row }"><el-tag :type="row.status === 'PUBLISHED' ? 'success' : 'warning'" size="small">{{ row.status === 'PUBLISHED' ? '发布' : '隐藏' }}</el-tag></template>
          </el-table-column>
          <el-table-column label="操作" width="170" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="$router.push(`/resource/${row.id}/edit`)">编辑</el-button>
              <el-button link size="small" @click="handleHide(row)">{{ row.status === 'HIDDEN' ? '显示' : '隐藏' }}</el-button>
              <el-button link type="danger" size="small" @click="handleDelete(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div style="margin-top:8px;display:flex;justify-content:flex-end">
          <el-pagination background layout="total, prev, pager, next" small :total="total" :page-size="20" :current-page="page+1" @current-change="p => { page = p-1; load() }" />
        </div>
      </main>
    </div>

    <!-- 新建文件夹 -->
    <el-dialog v-model="showFolderDialog" title="新建文件夹" width="380px">
      <el-form label-width="80px">
        <el-form-item label="名称"><el-input v-model="newFolderName" placeholder="文件夹名称" @keyup.enter="saveFolder" /></el-form-item>
        <el-form-item label="位置">{{ folderParentName }}</el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showFolderDialog = false">取消</el-button>
        <el-button type="primary" @click="saveFolder" :disabled="!newFolderName.trim()">创建</el-button>
      </template>
    </el-dialog>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { FolderAdd, Delete } from '@element-plus/icons-vue'
import { listAdminResources, deleteAdminResource, toggleResourceHide, listAdminCategories, createCategory, deleteCategory } from '@/api/resource'
import { deleteResourcesBatch } from '@/api/admin'
import { useBatchSelect } from '@/composables/useBatchSelect'

const resources = ref([]), loading = ref(true), keyword = ref(''), statusFilter = ref(''), page = ref(0), total = ref(0)

const adminCategories = ref([]), selectedFolders = ref({}), expandedFolders = ref({})
const showFolderDialog = ref(false), newFolderName = ref(''), newFolderParentId = ref(0)

const { selIds, batchLoading, handleSelectionChange, handleBatchDelete } = useBatchSelect(deleteResourcesBatch, '份资料')

const currentPath = computed(() => {
  const ids = Object.keys(selectedFolders.value).filter(k => selectedFolders.value[k])
  if (ids.length === 0) return ''
  if (ids.length === 1) return getPath(adminCategories.value, parseInt(ids[0]))
  return '已选 ' + ids.length + ' 个文件夹'
})
const folderParentName = computed(() => newFolderParentId.value ? getPath(adminCategories.value, newFolderParentId.value) : '根目录')
function getPath(cats, id, p = '') {
  for (const c of cats) {
    if (Number(c.id) === Number(id)) return p ? p + ' / ' + c.name : c.name
    if (c.children?.length) { const f = getPath(c.children, id, p ? p + ' / ' + c.name : c.name); if (f) return f }
  }
  return ''
}

onMounted(() => { loadFolders(); load() })

async function loadFolders() { try { adminCategories.value = await listAdminCategories() } catch { adminCategories.value = [] } }
async function load() {
  loading.value = true
  try {
    const params = { page: page.value, size: 20 }
    if (keyword.value) params.keyword = keyword.value
    if (statusFilter.value) params.status = statusFilter.value
    const selIds = Object.keys(selectedFolders.value).filter(k => selectedFolders.value[k])
    if (selIds.length > 0) params.categoryId = selIds.join(',')
    const res = await listAdminResources(params)
    resources.value = res.resources || []; total.value = res.total || 0
  } catch { resources.value = [] } finally { loading.value = false }
}
function toggleExpand(id) {
  expandedFolders.value = { ...expandedFolders.value, [id]: !expandedFolders.value[id] }
}
function toggleSelect(id) {
  selectedFolders.value = { ...selectedFolders.value, [id]: !selectedFolders.value[id] }
  page.value = 0; load()
}
function addFolder(parentId) { newFolderName.value = ''; newFolderParentId.value = parentId; showFolderDialog.value = true }
async function saveFolder() { const n = newFolderName.value.trim(); if (!n) return; try { await createCategory({ name: n, parentId: newFolderParentId.value || 0, sortOrder: 0 }); ElMessage.success('已创建'); showFolderDialog.value = false; loadFolders() } catch { ElMessage.error('创建失败') } }
async function handleDeleteCat(cat) { try { await ElMessageBox.confirm(`确定删除文件夹「${cat.name}」及所有子文件夹？`, '确认删除', { type: 'warning' }); await deleteCategory(cat.id); ElMessage.success('已删除'); if (selectedFolders[cat.id]) { page.value = 0 }; loadFolders(); load() } catch { } }
async function handleHide(row) { await toggleResourceHide(row.id, row.status !== 'HIDDEN'); ElMessage.success(row.status !== 'HIDDEN' ? '已隐藏' : '已显示'); load() }
async function doBatchDelete() { const ok = await handleBatchDelete(); if (ok) load() }
async function handleDelete(row) { try { await ElMessageBox.confirm(`确定删除「${row.title}」？`, '确认删除', { type: 'warning' }); await deleteAdminResource(row.id); ElMessage.success('已删除'); load() } catch { } }
function typeLabel(t) { return { ARTICLE: '文章', VIDEO: '视频', TUTORIAL: '教程', TOOL: '工具', BOOK: '书籍', OTHER: '其他' }[t] || t || '其他' }
</script>

<style scoped>
.main { padding: 20px 24px; }
.main h2 { font-size: 18px; margin-bottom: 12px; color: #303133; }
.card { background: #fff; padding: 16px; border-radius: 4px; box-shadow: 0 1px 4px rgba(0,0,0,.06); }
.toolbar { display: flex; gap: 8px; margin-bottom: 12px; flex-wrap: wrap; }
.two-panel { display: flex; gap: 16px; }
.folder-panel { width: 220px; flex-shrink: 0; background: var(--color-bg-2); border: 1px solid var(--color-border); border-radius: 8px; padding: 12px; max-height: calc(100vh - 220px); overflow-y: auto; }
.folder-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px; } .folder-header h3 { font-size: 14px; margin: 0; }
.folder-node { display: flex; align-items: center; gap: 4px; padding: 5px 8px; border-radius: 4px; cursor: pointer; font-size: 13px; } .folder-node:hover { background: var(--color-fill-2); } .folder-node.selected { background: var(--color-primary-light-9); color: var(--color-primary); }
.folder-node.sub { font-size: 12px; } .folder-icon { flex-shrink: 0; } .folder-name { flex: 1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; } .folder-actions { display: none; } .folder-node:hover .folder-actions { display: flex; }
.content-panel { flex: 1; min-width: 0; } .content-toolbar { display: flex; align-items: center; gap: 8px; margin-bottom: 8px; } .current-path { font-size: 13px; color: var(--color-text-2); flex: 1; }
</style>
