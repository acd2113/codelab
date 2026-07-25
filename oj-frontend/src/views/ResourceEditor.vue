<template>
  <div class="editor-shell">
    <div class="editor-topbar">
      <div class="topbar-left">
        <el-button text @click="goBack"><el-icon><ArrowLeft /></el-icon> 返回</el-button>
        <span class="topbar-title">{{ isEdit ? '编辑资料' : '添加资料' }}</span>
        <el-button-group size="small">
          <el-button :type="mdMode === 'edit' ? 'primary' : 'default'" @click="mdMode = 'edit'">编辑</el-button>
          <el-button :type="mdMode === 'split' ? 'primary' : 'default'" @click="mdMode = 'split'">分屏</el-button>
          <el-button :type="mdMode === 'preview' ? 'primary' : 'default'" @click="mdMode = 'preview'">预览</el-button>
        </el-button-group>
      </div>
      <div class="topbar-right">
        <el-button @click="autoSave" :loading="saving">保存草稿</el-button>
        <el-button type="primary" @click="publish" :loading="publishing">发布</el-button>
      </div>
    </div>

    <div class="editor-body">
      <div class="editor-main">
        <el-input v-model="form.title" placeholder="资料标题" size="large" class="title-input" />
        <div class="editor-wrapper">
          <MarkdownEditor v-model="form.content" :viewMode="mdMode" placeholder="支持 Markdown 语法，开始写作吧..." :rows="25" />
        </div>
      </div>

      <aside class="editor-sidebar">
        <div class="side-card">
          <h4>资料信息</h4>
          <label>链接</label>
          <el-input v-model="form.url" placeholder="https://..." size="small" />
          <label style="margin-top:12px">类型</label>
          <el-select v-model="form.resourceType" size="small" style="width:100%">
            <el-option label="文章/博客" value="ARTICLE" /><el-option label="视频" value="VIDEO" />
            <el-option label="教程" value="TUTORIAL" /><el-option label="工具" value="TOOL" />
            <el-option label="书籍" value="BOOK" /><el-option label="其他" value="OTHER" />
          </el-select>
          <label style="margin-top:12px">文件夹</label>
          <el-cascader v-model="form.categoryId" :options="folderOptions" :props="{ value: 'id', label: 'name', children: 'children', checkStrictly: true, emitPath: false }" placeholder="选择文件夹" size="small" style="width:100%" clearable />
          <label style="margin-top:12px">来源</label>
          <el-input v-model="form.source" placeholder="来源网站" size="small" />
          <label style="margin-top:12px">标签</label>
          <el-input v-model="form.tags" placeholder="逗号分隔" size="small" />
          <label style="margin-top:12px">封面图</label>
          <el-input v-model="form.coverImage" placeholder="图片URL" size="small" />
          <label style="margin-top:12px">简介</label>
          <el-input v-model="form.summary" type="textarea" :rows="3" placeholder="简短描述..." size="small" />
        </div>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowLeft } from '@element-plus/icons-vue'
import MarkdownEditor from '@/components/MarkdownEditor.vue'
import { createResource, updateResource, getResource, fetchCategories } from '@/api/resource'

const route = useRoute()
const router = useRouter()
const isEdit = !!route.params.id

const form = ref({ title: '', url: '', content: '', resourceType: 'OTHER', categoryId: null, source: '', tags: '', coverImage: '', summary: '' })
const mdMode = ref('split')
const folderOptions = ref([])
const saving = ref(false)
const publishing = ref(false)

const STORAGE_KEY = 'resource_editor_draft'
let autoSaveTimer = null

onMounted(async () => {
  try { folderOptions.value = await fetchCategories() } catch { }
  // 从URL参数读取文件夹ID
  const folderId = route.query.folderId
  if (folderId) form.value.categoryId = parseInt(folderId)
  // 恢复草稿
  const draft = localStorage.getItem(STORAGE_KEY)
  if (draft && !isEdit) {
    try { const d = JSON.parse(draft); form.value = { ...form.value, ...d } } catch { }
  }
  // 加载已有资料
  if (isEdit) {
    try {
      const r = await getResource(route.params.id)
      if (r) form.value = { title: r.title || '', url: r.url || '', content: r.content || '', resourceType: r.resourceType || 'OTHER', categoryId: r.categoryId, source: r.source || '', tags: r.tags || '', coverImage: r.coverImage || '', summary: r.summary || '' }
    } catch { ElMessage.error('加载失败'); router.back() }
  }
  // 定时自动保存
  autoSaveTimer = setInterval(() => {
    if (!isEdit) localStorage.setItem(STORAGE_KEY, JSON.stringify({ ...form.value, content: form.value.content?.substring(0, 50000) }))
  }, 30000)
})

onBeforeUnmount(() => { if (autoSaveTimer) clearInterval(autoSaveTimer) })

function goBack() { router.back() }

async function autoSave() {
  saving.value = true
  try {
    if (!isEdit) { localStorage.setItem(STORAGE_KEY, JSON.stringify({ ...form.value, content: form.value.content?.substring(0, 50000) })); ElMessage.success('已保存到本地') }
    else { await updateResource(route.params.id, form.value); ElMessage.success('已保存') }
  } catch { ElMessage.error('保存失败') }
  finally { saving.value = false }
}

async function publish() {
  if (!form.value.title.trim()) { ElMessage.warning('请输入标题'); return }
  publishing.value = true
  try {
    if (isEdit) {
      await updateResource(route.params.id, { ...form.value, status: 'PUBLISHED' })
      ElMessage.success('已更新')
    } else {
      await createResource({ ...form.value, status: 'PUBLISHED' })
      localStorage.removeItem(STORAGE_KEY)
      ElMessage.success('已发布')
    }
    router.back()
  } catch { ElMessage.error('发布失败') }
  finally { publishing.value = false }
}
</script>

<style scoped>
.editor-shell { display: flex; flex-direction: column; height: 100vh; background: var(--color-bg-1); }
.editor-topbar { display: flex; justify-content: space-between; align-items: center; padding: 10px 20px; border-bottom: 1px solid var(--color-border); background: var(--color-bg-2); }
.topbar-left { display: flex; align-items: center; gap: 12px; } .topbar-title { font-size: 15px; font-weight: 600; }
.topbar-right { display: flex; gap: 8px; }
.editor-body { flex: 1; display: flex; overflow: hidden; }
.editor-main { flex: 1; padding: 24px; overflow-y: auto; display: flex; flex-direction: column; gap: 16px; }
.title-input { font-size: 20px; font-weight: 700; }
.title-input :deep(.el-input__inner) { font-size: 20px; font-weight: 700; border: none; padding: 0; height: auto; }
.editor-wrapper { flex: 1; }
.editor-sidebar { width: 260px; border-left: 1px solid var(--color-border); padding: 20px; overflow-y: auto; background: var(--color-bg-2); }
.side-card h4 { font-size: 14px; font-weight: 600; margin: 0 0 12px; } .side-card label { font-size: 12px; color: var(--color-text-2); display: block; margin-bottom: 4px; }
</style>
