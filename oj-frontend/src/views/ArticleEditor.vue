<template>
  <div class="editor-root">
    <!-- ==================== 富文本模式 ==================== -->
    <div v-if="editorMode === 'richtext'" class="rich-layout" :class="{ 'is-fullscreen': isFullscreen }">
    <div class="mode-bar">
      <div class="mode-bar-left">
        <button class="mode-bar-back" @click="$router.back()" title="返回">←</button>
        <router-link to="/" class="mode-bar-logo"><img src="/codelab-logo.png" class="mode-bar-logo-img" alt="" />CodeLab</router-link>
        <span class="mode-bar-title">写文章</span>
      </div>
      <div class="mode-bar-right">
        <button :class="{ active: editorMode === 'markdown' }" @click="switchMode('markdown')">&lt;/&gt; Markdown</button>
        <button :class="{ active: editorMode === 'richtext' }" @click="switchMode('richtext')">&#10002; 富文本</button>
        <button @click="isFullscreen = !isFullscreen" title="全屏">&#9974;</button>
      </div>
    </div>
    <ArticleToolbar
      mode="richtext"
      :editor="tiptapEditor"
      @rich-action="handleRichAction"
    />

    <!-- 三栏主体 -->
    <div class="rich-body">
      <!-- 左栏：草稿箱 -->
      <aside class="rich-left">
        <div class="rich-side-card">
          <div class="rich-side-title">📝 草稿箱</div>
          <div v-if="drafts.length" class="draft-list">
            <div v-for="d in drafts" :key="d.id"
                 :class="['draft-item', { active: draftId && draftId === d.id }]"
                 @click="loadDraft(d)">
              <div class="draft-item-title">{{ d.title || '无标题' }}</div>
              <div class="draft-item-time">{{ fmtDate(d.updatedAt || d.createTime) }}</div>
            </div>
          </div>
          <div v-else class="rich-toc-empty">暂无草稿</div>
          <el-button size="small" style="width:100%;margin-top:8px" @click="newArticle">+ 新建</el-button>
        </div>
      </aside>

      <!-- 中栏：文档 -->
      <div class="rich-document">
        <div class="rich-title-wrap">
          <textarea v-model="form.title" class="rich-title-input" placeholder="无标题文章" maxlength="200" rows="1"
            @input="onContentChange" @keydown.enter.prevent></textarea>
        </div>
        <div class="rich-title-divider"></div>
        <RichTextEditor ref="richEditorRef" v-model="form.content" @editor-ready="onEditorReady" />
      </div>

      <!-- 右栏：目录 + 文章设置 -->
      <aside class="rich-right">
        <div class="rich-side-card">
          <div class="rich-side-title">📑 目录</div>
          <nav class="rich-toc-nav" v-if="toc.length">
            <a v-for="item in toc" :key="item.id"
               :class="['rich-toc-item', 'toc-lv-' + item.level]"
               :title="item.text"
               @click.prevent="scrollToHeading(item.id)">
              {{ item.text }}
            </a>
          </nav>
          <div v-else class="rich-toc-empty">暂无标题</div>
        </div>
        <div class="rich-side-card">
          <div class="rich-side-title">📋 文章设置</div>
          <div class="rich-side-body">
            <div class="rich-side-field">
              <label>分类</label>
              <el-select v-model="parentCatId" placeholder="一级" size="small" style="width:100%" @change="onParentCatChange">
                <el-option v-for="c in parentCats" :key="c.id" :label="c.name" :value="c.id" />
              </el-select>
              <el-select v-model="form.categoryId" placeholder="二级" size="small" style="width:100%;margin-top:6px" :disabled="!parentCatId">
                <el-option v-for="c in childCats" :key="c.id" :label="c.name" :value="c.id" />
              </el-select>
            </div>
            <div class="rich-side-field">
              <label>标签</label>
              <div class="rich-side-tags">
                <el-tag v-for="(t,i) in tagList" :key="i" closable size="small" @close="tagList.splice(i,1);onContentChange()">{{ t }}</el-tag>
              </div>
              <el-input v-model="tagInput" size="small" placeholder="添加标签…" style="width:100%;margin-top:4px"
                @keydown.enter.prevent="addTag" @blur="addTag" />
            </div>
            <div class="rich-side-field">
              <label>摘要</label>
              <el-input v-model="form.summary" type="textarea" :rows="3" size="small" placeholder="留空自动提取" maxlength="300" show-word-limit @input="onContentChange" />
            </div>
            <div class="rich-side-field">
              <label>封面图</label>
              <div class="rich-side-cover" :class="{ 'has-image': form.coverImage }">
                <template v-if="form.coverImage">
                  <img :src="form.coverImage" class="rich-side-cover-img" />
                  <div class="rich-side-cover-actions">
                    <el-button size="small" circle @click.stop="triggerCoverUpload" title="更换图片">
                      <el-icon><Edit /></el-icon>
                    </el-button>
                    <el-button size="small" circle @click.stop="removeCover" title="移除图片" type="danger">
                      <el-icon><Delete /></el-icon>
                    </el-button>
                  </div>
                </template>
                <div v-else class="rich-side-cover-empty" @click="triggerCoverUpload" @dragover.prevent @drop.prevent="onCoverDrop">
                  <el-icon :size="24"><Plus /></el-icon>
                  <span>上传封面</span>
                </div>
              </div>
              <input ref="coverInput" type="file" accept="image/*" style="display:none" @change="onCoverFileChange" />
              <input ref="imageInput" type="file" accept="image/*" style="display:none" @change="onImageFileChange" />
            </div>

            <el-divider style="margin:12px 0" />

            <div class="rich-side-stats">
              <div class="rich-stat-item"><span class="rich-stat-val">{{ stats.chars }}</span><span class="rich-stat-lbl">字符</span></div>
              <div class="rich-stat-item"><span class="rich-stat-val">{{ stats.words }}</span><span class="rich-stat-lbl">中文字数</span></div>
              <div class="rich-stat-item"><span class="rich-stat-val">{{ readingTime }}</span><span class="rich-stat-lbl">阅读</span></div>
            </div>

            <div class="rich-side-field" v-if="versionCount > 0">
              <label>版本 ({{ versionCount }})</label>
              <div v-for="v in versions" :key="v.id" class="rich-side-version" @click="onVersionClick(v.id)">
                <span class="version-num">v{{ v.version }}</span>
                <span class="version-time">{{ formatVersionTime(v.createTime) }}</span>
              </div>
            </div>
          </div>
        </div>
      </aside>
    </div>

    <!-- 底部栏 -->
    <div class="rich-bottom-bar">
      <SaveIndicator :status="saveStatus" :lastSaveTime="lastSaveTimeStr" @click="saveStatus === 'error' && forceSave()" />
      <div class="bottom-actions">
        <el-button @click="saveDraft" :loading="savingDraft">保存草稿</el-button>
        <el-button @click="showPreview = true">预览</el-button>
        <el-button type="primary" @click="handlePublish" :loading="publishing">发布</el-button>
      </div>
    </div>

    <!-- 发布弹窗 -->
    <el-dialog v-model="showPreview" title="发布文章" width="720px">
      <div class="publish-form">
        <div class="publish-cover">
          <div class="cover-drop" @click="triggerCoverUpload" @dragover.prevent @drop.prevent="onCoverDrop">
            <img v-if="form.coverImage" :src="form.coverImage" style="max-width:100%;max-height:200px;border-radius:6px" />
            <span v-else>点击或拖拽上传封面图（推荐 1200×630）</span>
          </div>
        </div>
        <div class="publish-fields">
          <el-form label-width="60px" size="small">
            <el-form-item label="分类">
              <el-select v-model="parentCatId" placeholder="一级" style="width:130px" @change="onParentCatChange">
                <el-option v-for="c in parentCats" :key="c.id" :label="c.name" :value="c.id" />
              </el-select>
              <el-select v-model="form.categoryId" placeholder="二级" style="width:130px;margin-left:8px" :disabled="!parentCatId">
                <el-option v-for="c in childCats" :key="c.id" :label="c.name" :value="c.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="标签">
              <el-tag v-for="(t,i) in tagList" :key="i" closable size="small" @close="tagList.splice(i,1)">{{ t }}</el-tag>
              <el-input v-model="tagInput" size="small" placeholder="输入后回车" style="width:130px" @keydown.enter.prevent="addTag" @blur="addTag" />
            </el-form-item>
            <el-form-item label="状态">
              <el-radio-group v-model="publishOption">
                <el-radio value="PUBLISHED">发布</el-radio>
                <el-radio value="DRAFT">草稿</el-radio>
                <el-radio value="SCHEDULED" v-if="isEdit">定时发布</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-form>
        </div>
      </div>
      <template #footer>
        <el-button @click="showPreview = false">取消</el-button>
        <el-button @click="confirmPublish('DRAFT')" :loading="savingDraft">保存草稿</el-button>
        <el-button type="primary" @click="confirmPublish(publishOption)" :loading="publishing">确认发布</el-button>
      </template>
    </el-dialog>

    <VersionDiff
      :show="versionDiffVisible"
      :currentTitle="form.title"
      :currentContent="form.content"
      :versionTitle="diffVersion?.title"
      :versionContent="diffVersion?.content"
      :versionNum="diffVersion?.version"
      :versionTime="diffVersion?.createTime"
      :versionId="diffVersion?.id"
      :restoring="restoringVersion"
      @close="versionDiffVisible = false"
      @restore="onRestoreVersion"
    />
  </div>

  <!-- ==================== Markdown 模式 ==================== -->
  <div v-else class="md-layout" :class="{ 'is-fullscreen': isFullscreen }">
    <div class="mode-bar">
      <div class="mode-bar-left">
        <button class="mode-bar-back" @click="$router.back()" title="返回">←</button>
        <router-link to="/" class="mode-bar-logo"><img src="/codelab-logo.png" class="mode-bar-logo-img" alt="" />CodeLab</router-link>
        <span class="mode-bar-title">写文章</span>
      </div>
      <div class="mode-bar-right">
        <button :class="{ active: editorMode === 'markdown' }" @click="switchMode('markdown')">&lt;/&gt; Markdown</button>
        <button :class="{ active: editorMode === 'richtext' }" @click="switchMode('richtext')">&#10002; 富文本</button>
        <button @click="isFullscreen = !isFullscreen" title="全屏">&#9974;</button>
      </div>
    </div>
    <div class="md-body">
      <!-- 编辑器 -->
      <div class="md-center">
        <div class="md-doc">
          <div class="md-title-wrap">
            <textarea v-model="form.title" class="md-title-input-lg" placeholder="文章标题" maxlength="200" rows="1"
              @input="onContentChange" @keydown.enter.prevent></textarea>
          </div>
          <div class="md-view-switch">
            <button :class="{ active: mdViewMode === 'edit' }" @click="mdViewMode = 'edit'" title="仅编辑">📝 编辑</button>
            <button :class="{ active: mdViewMode === 'split' }" @click="mdViewMode = 'split'" title="分屏">📋 分屏</button>
            <button :class="{ active: mdViewMode === 'preview' }" @click="mdViewMode = 'preview'" title="仅预览">👁 预览</button>
          </div>
          <MarkdownEditor v-model="form.content" :viewMode="mdViewMode" placeholder="支持 Markdown 语法，开始写作吧..." :rows="20" />
        </div>
      </div>

      <!-- 右栏：设置 -->
      <aside class="md-right">
        <div class="md-side-card">
          <div class="md-side-title">📋 文章设置</div>
          <div class="md-side-body">
            <div class="md-side-field">
              <label>分类</label>
              <el-select v-model="parentCatId" placeholder="一级" size="small" style="width:100%" @change="onParentCatChange">
                <el-option v-for="c in parentCats" :key="c.id" :label="c.name" :value="c.id" />
              </el-select>
              <el-select v-model="form.categoryId" placeholder="二级" size="small" style="width:100%;margin-top:6px" :disabled="!parentCatId">
                <el-option v-for="c in childCats" :key="c.id" :label="c.name" :value="c.id" />
              </el-select>
            </div>
            <div class="md-side-field">
              <label>标签</label>
              <div class="md-side-tags">
                <el-tag v-for="(t,i) in tagList" :key="i" closable size="small" @close="tagList.splice(i,1);onContentChange()">{{ t }}</el-tag>
              </div>
              <el-input v-model="tagInput" size="small" placeholder="添加标签…" style="width:100%;margin-top:4px"
                @keydown.enter.prevent="addTag" @blur="addTag" />
            </div>
            <div class="md-side-field">
              <label>摘要</label>
              <el-input v-model="form.summary" type="textarea" :rows="3" size="small" placeholder="留空自动提取" maxlength="300" show-word-limit @input="onContentChange" />
            </div>
            <div class="md-side-field">
              <label>封面图</label>
              <div class="md-side-cover" :class="{ 'has-image': form.coverImage }">
                <template v-if="form.coverImage">
                  <img :src="form.coverImage" class="md-side-cover-img" />
                  <div class="md-side-cover-actions">
                    <el-button size="small" circle @click.stop="triggerCoverUpload" title="更换"><el-icon><Edit /></el-icon></el-button>
                    <el-button size="small" circle @click.stop="removeCover" title="删除" type="danger"><el-icon><Delete /></el-icon></el-button>
                  </div>
                </template>
                <div v-else class="md-side-cover-empty" @click="triggerCoverUpload" @dragover.prevent @drop.prevent="onCoverDrop">
                  <el-icon :size="20"><Plus /></el-icon>
                  <span>上传封面</span>
                </div>
              </div>
              <input ref="coverInputMd" type="file" accept="image/*" style="display:none" @change="onCoverFileChange" />
            </div>
            <el-divider style="margin:12px 0" />
            <div class="md-side-stats">
              <div class="md-stat-item"><span class="md-stat-val">{{ stats.chars }}</span><span class="md-stat-lbl">字符</span></div>
              <div class="md-stat-item"><span class="md-stat-val">{{ stats.words }}</span><span class="md-stat-lbl">中文字数</span></div>
              <div class="md-stat-item"><span class="md-stat-val">{{ readingTime }}</span><span class="md-stat-lbl">阅读</span></div>
            </div>
            <div class="md-side-field" v-if="versionCount > 0">
              <label>版本 ({{ versionCount }})</label>
              <div v-for="v in versions" :key="v.id" class="md-side-version" @click="onVersionClick(v.id)">
                <span class="version-num">v{{ v.version }}</span>
                <span class="version-time">{{ formatVersionTime(v.createTime) }}</span>
              </div>
            </div>
          </div>
        </div>
      </aside>
    </div>

    <div class="md-bottom-bar">
      <SaveIndicator :status="saveStatus" :lastSaveTime="lastSaveTimeStr" @click="saveStatus === 'error' && forceSave()" />
      <div class="bottom-actions">
        <el-button @click="saveDraft" :loading="savingDraft">保存草稿</el-button>
        <el-button @click="showPreview = true">预览</el-button>
        <el-button type="primary" @click="handlePublish" :loading="publishing">发布</el-button>
      </div>
    </div>

    <!-- 发布弹窗 (同富文本) -->
    <el-dialog v-model="showPreview" title="发布文章" width="720px">
      <div class="publish-form">
        <div class="publish-cover">
          <div class="cover-drop" @click="triggerCoverUpload" @dragover.prevent @drop.prevent="onCoverDrop">
            <img v-if="form.coverImage" :src="form.coverImage" style="max-width:100%;max-height:200px;border-radius:6px" />
            <span v-else>点击或拖拽上传封面图（推荐 1200×630）</span>
          </div>
        </div>
        <div class="publish-fields">
          <el-form label-width="60px" size="small">
            <el-form-item label="分类">
              <el-select v-model="parentCatId" placeholder="一级" style="width:130px" @change="onParentCatChange">
                <el-option v-for="c in parentCats" :key="c.id" :label="c.name" :value="c.id" />
              </el-select>
              <el-select v-model="form.categoryId" placeholder="二级" style="width:130px;margin-left:8px" :disabled="!parentCatId">
                <el-option v-for="c in childCats" :key="c.id" :label="c.name" :value="c.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="标签">
              <el-tag v-for="(t,i) in tagList" :key="i" closable size="small" @close="tagList.splice(i,1)">{{ t }}</el-tag>
              <el-input v-model="tagInput" size="small" placeholder="输入后回车" style="width:130px" @keydown.enter.prevent="addTag" @blur="addTag" />
            </el-form-item>
            <el-form-item label="状态">
              <el-radio-group v-model="publishOption">
                <el-radio value="PUBLISHED">发布</el-radio>
                <el-radio value="DRAFT">草稿</el-radio>
                <el-radio value="SCHEDULED" v-if="isEdit">定时发布</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-form>
        </div>
      </div>
      <template #footer>
        <el-button @click="showPreview = false">取消</el-button>
        <el-button @click="confirmPublish('DRAFT')" :loading="savingDraft">保存草稿</el-button>
        <el-button type="primary" @click="confirmPublish(publishOption)" :loading="publishing">确认发布</el-button>
      </template>
    </el-dialog>

    <VersionDiff
      :show="versionDiffVisible"
      :currentTitle="form.title"
      :currentContent="form.content"
      :versionTitle="diffVersion?.title"
      :versionContent="diffVersion?.content"
      :versionNum="diffVersion?.version"
      :versionTime="diffVersion?.createTime"
      :versionId="diffVersion?.id"
      :restoring="restoringVersion"
      @close="versionDiffVisible = false"
      @restore="onRestoreVersion"
    />

  </div>

  <!-- 代码块弹窗（两个模式共享） -->
  <CodeBlockDialog :show="showCodeBlockDialog" @close="showCodeBlockDialog = false" @confirm="onCodeBlockConfirm" />
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { useRoute, useRouter, onBeforeRouteLeave } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Edit, Delete, Plus } from '@element-plus/icons-vue'
import MarkdownViewer from '@/components/MarkdownViewer.vue'
import MarkdownEditor from '@/components/MarkdownEditor.vue'
import ArticleToolbar from '@/components/ArticleToolbar.vue'
import RichTextEditor from '@/components/RichTextEditor.vue'
import ArticleSidebar from '@/components/ArticleSidebar.vue'
import SaveIndicator from '@/components/SaveIndicator.vue'
import VersionDiff from '@/components/VersionDiff.vue'
import CodeBlockDialog from '@/components/CodeBlockDialog.vue'
import {
  fetchCategories, createArticle, updateArticle, getArticle,
  autosaveArticle, fetchVersions, fetchVersion, restoreVersion, myArticles
} from '@/api/article'
import { uploadFile } from '@/api/discussion'

const route = useRoute()
const router = useRouter()

const isEdit = computed(() => !!route.params.id)
const editorMode = ref('richtext')
const isFullscreen = ref(false)

const form = reactive({
  title: '', summary: '', content: '', categoryId: null, coverImage: '', status: 'PUBLISHED'
})

const parentCatId = ref(null)
const parentCats = ref([])
const drafts = ref([])
const draftId = ref(isEdit.value ? Number(route.params.id) : null)
const hasChanges = ref(false)
const initialLoading = ref(true)  // 初始加载中，抑制 hasChanges

function fmtDate(t) { if (!t) return ''; const d = new Date(t); return `${d.getMonth()+1}/${d.getDate()} ${d.getHours().toString().padStart(2,'0')}:${d.getMinutes().toString().padStart(2,'0')}` }

async function loadDrafts() {
  try {
    const res = await myArticles(1, 50, 'DRAFT')
    const list = res?.articles || res?.content || res?.data?.articles || res?.data?.content || res
    drafts.value = Array.isArray(list) ? list : (list?.length ? list : [])
  } catch (e) {
    console.error('加载草稿失败:', e)
    drafts.value = []
  }
}

async function loadDraft(d) {
  // 自动静默保存当前修改
  if (hasChanges.value && form.title.trim() && form.content.trim()) {
    try { await handleSave('DRAFT') } catch (e) { /* 保存失败不阻塞 */ }
  }
  initialLoading.value = true
  router.replace(`/article/${d.id}/edit`)
  try {
    const data = await getArticle(d.id)
    const a = data.article || data
    form.title = a.title || ''
    form.summary = a.summary || ''
    form.content = a.content || ''
    form.categoryId = a.categoryId || null
    form.coverImage = a.coverImage || ''
    form.status = a.status || 'DRAFT'
    draftId.value = d.id
    tagList.value = a.tags ? a.tags.split(',').filter(Boolean) : []
    if (editorMode.value === 'richtext' && tiptapEditor.value) {
      tiptapEditor.value.commands.setContent(a.content || '')
    }
    hasChanges.value = false
    // 恢复分类选中状态
    if (a.categoryId) {
      const child = parentCats.value.flatMap(c => c.children || []).find(c => c.id === a.categoryId)
      if (child) parentCatId.value = child.parentId
    }
    loadDrafts() // 刷新草稿列表
    ElMessage.success('已加载草稿')
    setTimeout(() => { initialLoading.value = false }, 500)
  } catch (e) { ElMessage.error('加载草稿失败'); initialLoading.value = false }
}

function newArticle() {
  if (hasChanges.value && form.title.trim() && form.content.trim()) {
    handleSave('DRAFT').finally(() => { router.replace('/article/new'); resetForm() })
    return
  }
  router.replace('/article/new')
  resetForm()
}

function resetForm() {
  initialLoading.value = true
  form.title = ''; form.summary = ''; form.content = ''; form.categoryId = null; form.coverImage = ''; form.status = 'PUBLISHED'
  tagList.value = []; draftId.value = null; hasChanges.value = false
  if (editorMode.value === 'richtext' && tiptapEditor.value) tiptapEditor.value.commands.setContent('')
  setTimeout(() => { initialLoading.value = false }, 500)
}

const childCats = computed(() => {
  if (!parentCatId.value) return []
  const parent = parentCats.value.find(c => c.id === parentCatId.value)
  return parent?.children || []
})
function onParentCatChange() { form.categoryId = null }

const tagList = ref([])
const tagInput = ref('')
function addTag() {
  const t = tagInput.value.trim()
  if (t && !tagList.value.includes(t)) { tagList.value.push(t); onContentChange() }
  tagInput.value = ''
}

const metaExpanded = ref(false)

const saveStatus = ref('saved')
const lastSaveTime = ref(null)
const lastSaveTimeStr = computed(() => {
  if (!lastSaveTime.value) return ''
  const d = new Date(lastSaveTime.value)
  return d.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
})
const savingDraft = ref(false)
const publishing = ref(false)

const toc = ref([])
const activeTocId = ref('')
const mdViewMode = ref('edit')  // 'edit' | 'split' | 'preview'
const richEditorRef = ref(null)
const tiptapEditor = ref(null)

function onEditorReady(ed) {
  tiptapEditor.value = ed
}

const stats = reactive({ chars: 0, words: 0, paragraphs: 0 })
const readingTime = computed(() => {
  const cnRate = 400
  const enRate = 200
  const cnMins = stats.words / cnRate
  const enMins = (stats._enWords || 0) / enRate
  const codeLines = (form.content?.match(/```[\s\S]*?```/g) || []).reduce((sum, b) => sum + (b.split('\n').length - 2), 0)
  const codeMins = codeLines / 30
  const total = cnMins + enMins + codeMins
  if (total < 0.5) return '<1分钟'
  if (total < 1) return '~1分钟'
  return `~${Math.round(total)}分钟`
})

const versions = ref([])
const versionCount = ref(0)
const versionDiffVisible = ref(false)
const diffVersion = ref(null)
const restoringVersion = ref(false)

const showPreview = ref(false)
const publishOption = ref('PUBLISHED')
const showCodeBlockDialog = ref(false)

let articleId = ref(null)
const DRAFT_KEY = 'oj-article-draft'
let localSaveTimer = null
let serverSaveTimer = null

// 监听内容变化
watch(() => form.content, () => { onContentChange() })

function updateStats() {
  const raw = form.content || ''
  // 去掉 HTML 标签再统计
  const content = raw.replace(/<[^>]+>/g, '').trim()
  stats.chars = content.length
  const cnChars = (content.match(/[一-鿿]/g) || []).length
  const enWords = (content.match(/[a-zA-Z]+/g) || []).length
  stats.words = cnChars + enWords
  stats.paragraphs = Math.max(1, content.split(/\n\s*\n/).filter(p => p.trim()).length)
  stats._enWords = enWords
}

function extractToc() {
  const content = form.content || ''
  toc.value = []
  let counter = 0
  if (editorMode.value === 'richtext') {
    // HTML内容 → 提取 h1/h2/h3
    const div = document.createElement('div')
    div.innerHTML = content
    div.querySelectorAll('h1, h2, h3').forEach(h => {
      toc.value.push({ id: `toc-${counter++}`, text: h.textContent || '', level: parseInt(h.tagName.charAt(1)) })
    })
  } else {
    // Markdown → 提取 # 标题
    const lines = content.split('\n')
    for (const line of lines) {
      const m = line.match(/^(#{1,3})\s+(.+)/)
      if (m) toc.value.push({ id: `toc-${counter++}`, text: m[2], level: m[1].length })
    }
  }
}

function onContentChange() {
  if (!initialLoading.value) hasChanges.value = true
  updateStats()
  extractToc()
  saveStatus.value = 'unsaved'
  clearTimeout(localSaveTimer)
  localSaveTimer = setTimeout(saveToLocal, 300)
}

function saveToLocal() {
  const draft = { title: form.title, content: form.content, summary: form.summary, categoryId: form.categoryId, coverImage: form.coverImage, tags: tagList.value, id: articleId.value, time: Date.now() }
  try { localStorage.setItem(DRAFT_KEY, JSON.stringify(draft)) } catch (e) { /* storage full */ }
}

async function forceSave() {
  // 空内容不自动保存，防止创建空白草稿
  if (!form.title.trim() && !form.content.trim()) return
  saveStatus.value = 'saving'
  try {
    const payload = { ...buildPayload(), id: articleId.value }
    if (!articleId.value || form.status === 'DRAFT') payload.status = 'DRAFT'
    const res = await autosaveArticle(payload)
    if (res?.ok) {
      articleId.value = res.id
      lastSaveTime.value = new Date()
      saveStatus.value = 'saved'
    }
  } catch (e) { saveStatus.value = 'error' }
  finally { if (saveStatus.value === 'saving') saveStatus.value = 'error' }
}

function buildPayload() {
  return {
    title: form.title.trim(),
    summary: form.summary?.trim() || '',
    content: form.content,
    categoryId: form.categoryId,
    tags: tagList.value.join(','),
    coverImage: form.coverImage,
  }
}

// Markdown — 已用 MarkdownEditor 组件替代，以下函数保留备用
function _unused_handleMdAction(action) {
  const ta = mdTextarea.value
  if (!ta) return
  const { selectionStart, selectionEnd, value } = ta
  const selected = value.substring(selectionStart, selectionEnd) || ''
  let replacement = ''
  switch (action) {
    case 'bold': replacement = `**${selected || '文本'}**`; break
    case 'italic': replacement = `*${selected || '文本'}*`; break
    case 'underline': replacement = `<u>${selected || '文本'}</u>`; break
    case 'strikethrough': replacement = `~~${selected || '文本'}~~`; break
    case 'h1': replacement = `\n# ${selected || '标题1'}`; break
    case 'h2': replacement = `\n## ${selected || '标题2'}`; break
    case 'h3': replacement = `\n### ${selected || '标题3'}`; break
    case 'blockquote': replacement = `\n> ${selected || '引用'}`; break
    case 'ul': replacement = `\n- ${selected || '项目'}`; break
    case 'ol': replacement = `\n1. ${selected || '项目'}`; break
    case 'link': replacement = `[${selected || '链接文本'}](url)`; break
    case 'image': triggerImageInsert(); break
    case 'code': replacement = `\`${selected || '代码'}\``; break
    case 'codeblock': showCodeBlockDialog.value = true; return
    case 'table': replacement = `\n| 列1 | 列2 | 列3 |\n| --- | --- | --- |\n| 内容 | 内容 | 内容 |\n`; break
    case 'undo': document.execCommand('undo'); return
    case 'redo': document.execCommand('redo'); return
    case 'emoji': return
    case 'mention': return
  }
  insertAtCursor(ta, replacement, selectionStart, selectionEnd)
}

function insertAtCursor(ta, text, start, end) {
  const newValue = ta.value.substring(0, start) + text + ta.value.substring(end)
  ta.value = newValue
  ta.dispatchEvent(new Event('input', { bubbles: true }))
  form.content = newValue
  onContentChange()
  nextTick(() => { ta.focus(); ta.setSelectionRange(start + text.length, start + text.length) })
}

function onMdInput(val) { form.content = val; onContentChange() }

function onMdKeydown(e) {
  if (e.ctrlKey || e.metaKey) {
    switch (e.key) {
      case 's': e.preventDefault(); forceSave(); break
      case 'k': e.preventDefault(); handleMdAction('link'); break
      case 'b': e.preventDefault(); handleMdAction('bold'); break
      case 'i': e.preventDefault(); handleMdAction('italic'); break
      case 'u': e.preventDefault(); handleMdAction('underline'); break
    }
  }
  if (e.key === 'Tab') {
    e.preventDefault()
    insertAtCursor(e.target, '  ', e.target.selectionStart, e.target.selectionEnd)
  }
}

async function onMdPaste(e) {
  const files = e.clipboardData?.files
  if (files?.length) {
    e.preventDefault()
    await uploadAndInsert(files[0])
  }
}

async function onMdDrop(e) {
  const files = e.dataTransfer?.files
  if (files?.length) await uploadAndInsert(files[0])
}

async function uploadAndInsert(file) {
  try {
    const data = await uploadFile(file)
    if (data.success) {
      const md = `![${data.filename || 'image'}](${data.url})`
      const ta = mdTextarea.value
      if (ta) insertAtCursor(ta, md, ta.selectionStart, ta.selectionEnd)
      ElMessage.success('图片已上传')
    } else { ElMessage.error(data.message || '上传失败') }
  } catch (e) { ElMessage.error('上传失败') }
}

// Split pane drag
function startDragSplit(e) {
  const editPane = document.querySelector('.md-edit-pane')
  const previewPane = document.querySelector('.md-preview-pane')
  if (!editPane || !previewPane) return
  const startX = e.clientX
  const editStartW = editPane.offsetWidth
  const previewStartW = previewPane.offsetWidth
  const totalW = editStartW + previewStartW
  const onMove = (ev) => {
    const dx = ev.clientX - startX
    const newEditW = Math.max(100, Math.min(totalW - 100, editStartW + dx))
    editPane.style.flex = 'none'; editPane.style.width = newEditW + 'px'
    previewPane.style.flex = '1'
  }
  const onUp = () => { document.removeEventListener('mousemove', onMove); document.removeEventListener('mouseup', onUp) }
  document.addEventListener('mousemove', onMove)
  document.addEventListener('mouseup', onUp)
}

// Rich text actions
function handleRichAction(action) {
  const ed = tiptapEditor.value
  if (!ed) return
  const chain = ed.chain().focus()

  // 标题级别
  if (['heading1', 'heading2', 'heading3', 'paragraph'].includes(action)) {
    if (action === 'paragraph') chain.setParagraph().run()
    else {
      const level = parseInt(action.charAt(action.length - 1))
      chain.toggleHeading({ level }).run()
    }
    return
  }

  // 字号
  if (action.startsWith('fontSize-')) {
    const px = action.split('-')[1]
    chain.unsetMark('fontSize').setFontSize(px + 'px').run()
    return
  }

  // 行距
  if (action.startsWith('lineHeight-')) {
    const lh = action.split('-')[1]
    // 设置段落行高 — TipTap paragraph extension 默认支持 lineHeight 属性
    if (ed.isActive('paragraph')) {
      chain.updateAttributes('paragraph', { lineHeight: lh }).run()
    } else {
      chain.setParagraph().run()
      ed.chain().focus().updateAttributes('paragraph', { lineHeight: lh }).run()
    }
    return
  }

  // 字体
  if (action.startsWith('fontFamily-')) {
    const family = action.substring('fontFamily-'.length)
    if (!family) chain.unsetMark('fontFamily').run()
    else chain.unsetMark('fontFamily').setFontFamily(family).run()
    return
  }

  // 文字颜色
  if (action.startsWith('textColor-')) {
    const color = action.substring('textColor-'.length)
    if (color === '#FFFFFF' || color === '') chain.unsetColor().run()
    else chain.setColor(color).run()
    return
  }

  // 背景高亮
  if (action.startsWith('bgColor-')) {
    const color = action.substring('bgColor-'.length)
    if (color === '#FFFFFF' || color === '') chain.unsetHighlight().run()
    else chain.setHighlight({ color }).run()
    return
  }

  switch (action) {
    case 'bold': chain.toggleBold().run(); break
    case 'italic': chain.toggleItalic().run(); break
    case 'underline': chain.toggleUnderline().run(); break
    case 'strike': chain.toggleStrike().run(); break
    case 'blockquote': chain.toggleBlockquote().run(); break
    case 'bulletList': chain.toggleBulletList().run(); break
    case 'orderedList': chain.toggleOrderedList().run(); break
    case 'codeblock': showCodeBlockDialog.value = true; break
    case 'horizontalRule': chain.setHorizontalRule().run(); break
    case 'clearMarks': chain.clearNodes().unsetAllMarks().run(); break
    case 'alignLeft': chain.setTextAlign('left').run(); break
    case 'alignCenter': chain.setTextAlign('center').run(); break
    case 'alignRight': chain.setTextAlign('right').run(); break
    case 'undo': chain.undo().run(); break
    case 'redo': chain.redo().run(); break
    case 'indent': chain.sinkListItem('listItem').run(); break
    case 'outdent': chain.liftListItem('listItem').run(); break
    case 'link': {
      const url = window.prompt('链接URL:')
      if (url) chain.setLink({ href: url }).run()
      break
    }
    case 'image': triggerImageInsert(); break
    case 'table': chain.insertTable({ rows: 3, cols: 3, withHeaderRow: true }).run(); break
    case 'deleteTable': chain.deleteTable().run(); break
  }
}

// Mode switch
function switchMode(mode) {
  if (mode === editorMode.value) return
  if (mode === 'markdown') {
    import('turndown').then(({ default: TurndownService }) => {
      const td = new TurndownService({ headingStyle: 'atx', codeBlockStyle: 'fenced' })
      form.content = td.turndown(form.content || '')
      editorMode.value = 'markdown'
    })
  } else {
    editorMode.value = 'richtext'
  }
}

// Image upload
const coverInput = ref(null)
const coverInputMd = ref(null)
const imageInput = ref(null)

function triggerCoverUpload() { (coverInput.value || coverInputMd?.value)?.click() }
function triggerImageInsert() { imageInput.value?.click() }

async function onImageFileChange(e) {
  const file = e.target.files[0]
  if (!file) return
  try {
    const data = await uploadFile(file)
    if (data.success) {
      const url = data.url
      if (editorMode.value === 'richtext') {
        const ed = tiptapEditor.value
        if (ed) ed.chain().focus().setResizableImage({ src: url }).run()
      } else {
        const ta = mdTextarea.value
        if (ta) insertAtCursor(ta, `![image](${url})`, ta.selectionStart, ta.selectionEnd)
      }
      ElMessage.success('图片已插入')
    } else { ElMessage.error(data.message || '上传失败') }
  } catch (e) { ElMessage.error('上传失败') }
  e.target.value = ''
}
async function onCoverFileChange(e) {
  const file = e.target.files[0]
  if (!file) return
  try {
    const data = await uploadFile(file)
    if (data.success) { form.coverImage = data.url; onContentChange() }
  } catch (e) { ElMessage.error('封面上传失败') }
  if (coverInput.value) coverInput.value.value = ''
  if (coverInputMd.value) coverInputMd.value.value = ''
}
async function onCoverDrop(e) {
  const file = e.dataTransfer?.files[0]
  if (!file) return
  try {
    const data = await uploadFile(file)
    if (data.success) { form.coverImage = data.url; onContentChange() }
  } catch (e) { ElMessage.error('封面上传失败') }
}

function removeCover() {
  form.coverImage = ''
  onContentChange()
}

// 代码块弹窗确认
function onCodeBlockConfirm({ code, language }) {
  const lang = language || ''
  if (editorMode.value === 'richtext') {
    const ed = tiptapEditor.value
    if (ed) ed.chain().focus().setCodeBlock({ language: lang }).insertContent(code).run()
  } else {
    // MD 模式追加到末尾
    const md = '\n```' + lang + '\n' + code + '\n```\n'
    form.content += md
    onContentChange()
  }
  showCodeBlockDialog.value = false
}

// Versions
async function loadVersions() {
  if (!articleId.value) return
  try { const res = await fetchVersions(articleId.value, 5); versions.value = res || []; versionCount.value = versions.value.length } catch (e) { /* */ }
}
async function onVersionClick(versionId) {
  try { diffVersion.value = await fetchVersion(articleId.value, versionId); versionDiffVisible.value = true } catch (e) { ElMessage.error('获取版本失败') }
}
async function onRestoreVersion(versionId) {
  restoringVersion.value = true
  try {
    const v = await fetchVersion(articleId.value, versionId)
    form.title = v.title; form.content = v.content; form.summary = v.summary
    onContentChange(); versionDiffVisible.value = false
    ElMessage.success('已恢复版本内容，请保存')
  } catch (e) { ElMessage.error('恢复失败') }
  finally { restoringVersion.value = false }
}

function scrollToHeading(id) {
  if (editorMode.value === 'richtext') {
    const ed = tiptapEditor.value
    if (ed) {
      const { state } = ed
      let found = false
      state.doc.descendants((node, pos) => {
        if (!found && ['heading'].includes(node.type.name)) {
          const elId = `toc-${toc.value.findIndex(t => t.text === node.textContent)}`
          if (elId === id) { ed.commands.setTextSelection(pos); found = true }
        }
      })
    }
  } else {
    document.getElementById(id)?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  }
}

function formatVersionTime(t) {
  if (!t) return ''
  const d = new Date(t)
  return d.toLocaleDateString('zh-CN') + ' ' + d.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
}

// Save / Publish
async function saveDraft() { savingDraft.value = true; try { await handleSave('DRAFT') } finally { savingDraft.value = false } }
function handlePublish() { showPreview.value = true }
async function confirmPublish(status) { publishing.value = true; try { await handleSave(status); showPreview.value = false } finally { publishing.value = false } }

async function handleSave(status) {
  if (!form.title.trim()) { ElMessage.warning('请输入标题'); return }
  if (!form.content.trim()) { ElMessage.warning('请输入文章内容'); return }
  const payload = { ...buildPayload(), status }
  try {
    // 编辑已有文章 或 首次保存后已有 articleId → 更新
    if (isEdit.value || articleId.value) {
      const targetId = isEdit.value ? route.params.id : articleId.value
      const res = await updateArticle(targetId, payload)
      if (!res || res?.ok === false) { ElMessage.error(res?.msg || '保存失败'); return }
      form.status = status
      hasChanges.value = false
      ElMessage.success(status === 'DRAFT' ? '草稿已保存' : '文章已发布')
      if (status !== 'DRAFT') { router.replace(`/article/${targetId}`); return }
    } else {
      const res = await createArticle(payload)
      if (!res || res?.ok === false) { ElMessage.error(res?.msg || '创建失败'); return }
      articleId.value = res.id || res?.id
      if (articleId.value) {
        form.status = status
        hasChanges.value = false
        if (status !== 'DRAFT') {
          router.replace(`/article/${articleId.value}`)
          ElMessage.success('文章发布成功')
          return
        }
        router.replace(`/article/${articleId.value}/edit`)
        ElMessage.success('草稿已保存')
      } else {
        ElMessage.error('保存失败，请稍后重试'); return
      }
    }
    localStorage.removeItem(DRAFT_KEY)
    loadDrafts()
    await loadVersions()
  } catch (e) { const detail = e?.response?.data?.detail ? ' [' + e.response.data.detail + ']' : ''; ElMessage.error('保存失败: ' + (e?.response?.data?.message || e?.message || '未知错误') + detail) }
}

// 路由跳转编辑页时自动加载文章
watch(() => route.params.id, async (id) => {
  if (!id) return
  articleId.value = Number(id)
  draftId.value = Number(id)
  initialLoading.value = true
  try {
    const art = await getArticle(id)
    Object.assign(form, { title: art.title || '', summary: art.summary || '', content: art.content || '', categoryId: art.categoryId || null, coverImage: art.coverImage || '', status: art.status || 'DRAFT' })
    if (art.tags) tagList.value = typeof art.tags === 'string' ? art.tags.split(',').filter(Boolean) : art.tags
    for (const pcat of parentCats.value) { if (pcat.children?.some(c => c.id === art.categoryId)) { parentCatId.value = pcat.id; break } }
    hasChanges.value = false
    loadVersions()
  } catch (e) { /* ignore */ }
  initialLoading.value = false
})

// Lifecycle
onMounted(async () => {
  try { const res = await fetchCategories(); parentCats.value = res || [] } catch (e) { /* */ }
  await loadDrafts()
  if (isEdit.value) {
    try {
      const art = await getArticle(route.params.id)
      articleId.value = art.id
      Object.assign(form, { title: art.title || '', summary: art.summary || '', content: art.content || '', categoryId: art.categoryId || null, coverImage: art.coverImage || '', status: art.status || 'PUBLISHED' })
      if (art.tags) tagList.value = typeof art.tags === 'string' ? art.tags.split(',').filter(Boolean) : art.tags
      for (const pcat of parentCats.value) {
        if (pcat.children?.some(c => c.id === art.categoryId)) { parentCatId.value = pcat.id; break }
      }
      if (!parentCatId.value && parentCats.value.some(c => c.id === art.categoryId)) parentCatId.value = art.categoryId
      hasChanges.value = false
      loadVersions()
    } catch (e) { ElMessage.error('文章不存在'); router.push('/articles'); return }
  } else {
    if (drafts.value.length > 0) {
      router.replace(`/article/${drafts.value[0].id}/edit`)
      return
    }
    hasChanges.value = false
  }
  updateStats()
  // 延迟关闭初始加载标志，等 Tiptap/Markdown 编辑器异步渲染完成
  setTimeout(() => { initialLoading.value = false }, 500)
  serverSaveTimer = setInterval(() => { if (saveStatus.value === 'unsaved') forceSave() }, 30000)
})

function onCtrlS(e) {
  if ((e.ctrlKey || e.metaKey) && e.key === 's') { e.preventDefault(); forceSave() }
}
document.addEventListener('keydown', onCtrlS)

onBeforeUnmount(() => {
  clearTimeout(localSaveTimer)
  clearInterval(serverSaveTimer)
  forceSave()
  document.removeEventListener('keydown', onCtrlS)
})

onBeforeRouteLeave((to, from, next) => { forceSave(); next() })
</script>

<style scoped>
/* ==================== 富文本模式 ==================== */
.rich-layout { display: flex; flex-direction: column; min-height: 100vh; background: var(--color-bg); }
.rich-layout.is-fullscreen { position: fixed; inset: 0; z-index: 1000; }

/* 三栏主体 */
.rich-body { display: flex; flex: 1; overflow-x: hidden; gap: 16px; padding: 16px; max-width: 1440px; width: 100%; margin: 0 auto; }

.rich-left { width: 200px; flex-shrink: 0; }
.rich-right { width: 260px; flex-shrink: 0; }

.rich-side-card { background: var(--color-card); border-radius: 0; padding: 16px; box-shadow: 0 1px 3px rgba(0,0,0,.06); }
.rich-side-title { font-size: 13px; font-weight: 600; color: var(--color-text); margin-bottom: 12px; padding-bottom: 8px; border-bottom: 1px solid var(--color-border-light); }
.rich-side-body { display: flex; flex-direction: column; gap: 12px; }

.rich-toc-nav { display: flex; flex-direction: column; gap: 2px; max-height: calc(100vh - 160px); overflow-y: auto; min-height: 200px; }
.rich-toc-item { display: block; padding: 4px 8px; font-size: 13px; color: var(--color-text-secondary); text-decoration: none; border-radius: 4px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; cursor: pointer; transition: all .15s; }
.rich-toc-item:hover { color: #2563EB; background: #eff6ff; }
.toc-lv-2 { padding-left: 18px; font-size: 12px; }
.toc-lv-3 { padding-left: 30px; font-size: 12px; }
.rich-toc-empty { font-size: 12px; color: var(--color-muted); text-align: center; padding: 12px 0; }
.draft-list { display: flex; flex-direction: column; gap: 2px; max-height: 300px; overflow-y: auto; }
.draft-item { padding: 8px 10px; border-radius: 6px; cursor: pointer; transition: background .15s; }
.draft-item:hover { background: var(--color-accent-light); }
.draft-item.active { background: var(--color-accent-light); border-left: 3px solid var(--color-accent); }
.draft-item-title { font-size: 13px; font-weight: 500; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.draft-item-time { font-size: 11px; color: var(--color-muted); margin-top: 2px; }

.rich-document { flex: 1; min-width: 0; background: var(--color-card); border-radius: 0; box-shadow: 0 1px 3px rgba(0,0,0,.06); display: flex; flex-direction: column; overflow: hidden; }
.rich-document :deep(.tiptap-wrapper) { min-height: 500px; }
.rich-title-wrap { padding: 32px 40px 0; }
.rich-title-input { width: 100%; border: none; outline: none; resize: none; font-size: 32px; font-weight: 800; color: #0f172a; background: transparent; font-family: Inter, sans-serif; line-height: 1.3; overflow: hidden; }
.rich-title-input::placeholder { color: #cbd5e1; }
.rich-title-divider { height: 1px; background: #e5e7eb; margin: 20px 40px 0; flex-shrink: 0; }
.rich-side-field { display: flex; flex-direction: column; gap: 4px; }
.rich-side-field label { font-size: 12px; font-weight: 600; color: var(--color-text-secondary); }
.rich-side-tags { display: flex; flex-wrap: wrap; gap: 4px; }
.rich-side-cover { width: 100%; border-radius: 6px; overflow: hidden; position: relative; }
.rich-side-cover.has-image { border: 1px solid var(--color-border); }
.rich-side-cover-img { width: 100%; max-height: 140px; object-fit: contain; display: block; background: var(--color-bg); }
.rich-side-cover-actions { position: absolute; top: 6px; right: 6px; display: flex; gap: 4px; opacity: 0; transition: opacity .15s; }
.rich-side-cover.has-image:hover .rich-side-cover-actions { opacity: 1; }
.rich-side-cover-empty { border: 1px dashed #d1d5db; border-radius: 6px; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 4px; height: 80px; cursor: pointer; font-size: 12px; color: #9ca3af; transition: border-color .2s, color .2s; }
.rich-side-cover-empty:hover { border-color: #2563EB; color: #2563EB; }

.rich-side-stats { display: flex; justify-content: space-around; }
.rich-stat-item { text-align: center; }
.rich-stat-val { display: block; font-size: 15px; font-weight: 600; color: var(--color-text); }
.rich-stat-lbl { display: block; font-size: 10px; color: var(--color-muted); margin-top: 1px; }

.rich-side-version { display: flex; justify-content: space-between; padding: 4px 6px; border-radius: 4px; cursor: pointer; font-size: 12px; }
.rich-side-version:hover { background: #eff6ff; }

.rich-bottom-bar { display: flex; justify-content: space-between; align-items: center; padding: 10px 24px; background: var(--color-card); border-top: 1px solid var(--color-border); position: sticky; bottom: 0; z-index: 10; }

.version-num { font-weight: 600; color: #2563EB; }
.version-time { color: var(--color-muted); font-size: 12px; }

/* ==================== Markdown 模式 ==================== */
.md-layout { display: flex; flex-direction: column; min-height: 100vh; background: var(--color-bg); }
.md-layout.is-fullscreen { position: fixed; inset: 0; z-index: 1000; }

.md-body { display: flex; flex: 1; overflow-x: hidden; gap: 16px; padding: 16px; max-width: 1440px; width: 100%; margin: 0 auto; }

/* 中栏 */
.md-center { flex: 1; min-width: 0; }
.md-right { width: 260px; flex-shrink: 0; }
.md-side-card { background: var(--color-card); border-radius: 0; padding: 16px; box-shadow: 0 1px 3px rgba(0,0,0,.06); }
.md-side-title { font-size: 13px; font-weight: 600; color: var(--color-text); margin-bottom: 12px; padding-bottom: 8px; border-bottom: 1px solid var(--color-border-light); }
.md-side-body { display: flex; flex-direction: column; gap: 12px; }
.md-doc { background: var(--color-card); border-radius: 0; box-shadow: 0 1px 3px rgba(0,0,0,.06); display: flex; flex-direction: column; overflow: hidden; height: 100%; }
.md-title-wrap { padding: 24px 24px 0; }
.md-title-input-lg { width: 100%; border: none; outline: none; resize: none; font-size: 26px; font-weight: 700; color: var(--color-text); background: transparent; font-family: Inter, sans-serif; line-height: 1.3; overflow: hidden; }
.md-title-input-lg::placeholder { color: #cbd5e1; }

/* 视图切换 */
.md-view-switch { display: flex; gap: 4px; padding: 8px; border-bottom: 1px solid var(--color-border); background: var(--color-bg); }
.md-view-switch button { border: 1px solid var(--color-border); background: var(--color-card); padding: 4px 14px; border-radius: 4px; font-size: 13px; cursor: pointer; color: var(--color-text-secondary); transition: all .15s; }
.md-view-switch button:hover { border-color: #2563EB; color: #2563EB; }
.md-view-switch button.active { background: #2563EB; color: #fff; border-color: #2563EB; }

/* 分屏 */
.md-split { display: flex; flex: 1; overflow: hidden; }
.md-pane { flex: 1; overflow-y: auto; min-width: 0; }
.md-split-divider { width: 4px; background: #e5e7eb; cursor: col-resize; flex-shrink: 0; transition: background .15s; }
.md-split-divider:hover { background: #2563EB; }
.md-textarea { width: 100%; height: 100%; border: none; outline: none; resize: none; padding: 20px; font-family: 'SF Mono', 'Cascadia Code', 'Fira Code', monospace; font-size: 14px; line-height: 1.7; color: var(--color-text); background: var(--color-card); }
.md-preview-pane { padding: 20px; background: var(--color-card); overflow-y: auto; }
.md-preview-only { padding: 20px 24px; overflow-y: auto; flex: 1; }
.md-preview-empty { color: #cbd5e1; font-size: 14px; }

/* 右栏 */
.md-side-field { display: flex; flex-direction: column; gap: 4px; }
.md-side-field label { font-size: 12px; font-weight: 600; color: var(--color-text-secondary); }
.md-side-tags { display: flex; flex-wrap: wrap; gap: 4px; }
.md-side-cover { width: 100%; border-radius: 6px; overflow: hidden; position: relative; }
.md-side-cover.has-image { border: 1px solid var(--color-border); }
.md-side-cover-img { width: 100%; max-height: 140px; object-fit: contain; display: block; background: var(--color-bg); }
.md-side-cover-actions { position: absolute; top: 6px; right: 6px; display: flex; gap: 4px; opacity: 0; transition: opacity .15s; }
.md-side-cover.has-image:hover .md-side-cover-actions { opacity: 1; }
.md-side-cover-empty { border: 1px dashed #d1d5db; border-radius: 6px; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 4px; height: 80px; cursor: pointer; font-size: 12px; color: #9ca3af; }
.md-side-cover-empty:hover { border-color: #2563EB; color: #2563EB; }

.md-side-stats { display: flex; justify-content: space-around; }
.md-stat-item { text-align: center; }
.md-stat-val { display: block; font-size: 15px; font-weight: 600; color: var(--color-text); }
.md-stat-lbl { display: block; font-size: 10px; color: var(--color-muted); margin-top: 1px; }

.md-side-version { display: flex; justify-content: space-between; padding: 4px 6px; border-radius: 4px; cursor: pointer; font-size: 12px; }
.md-side-version:hover { background: #eff6ff; }

.md-bottom-bar { display: flex; justify-content: space-between; align-items: center; padding: 10px 24px; background: var(--color-card); border-top: 1px solid var(--color-border); position: sticky; bottom: 0; z-index: 10; }

/* ==================== 共用 ==================== */
.mode-bar { display: flex; justify-content: space-between; align-items: center; padding: 6px 20px; background: var(--color-card); border-bottom: 1px solid var(--color-border); position: sticky; top: 0; z-index: 11; }
.mode-bar-left { display: flex; align-items: center; }
.mode-bar-back { font-size: 16px; padding: 2px 8px; border: none; background: none; cursor: pointer; color: var(--color-text-secondary); border-radius: 4px; transition: all .15s; }
.mode-bar-back:hover { background: var(--color-bg); color: var(--color-text); }
.mode-bar-logo { font-size: 14px; font-weight: 700; color: var(--color-text); text-decoration: none; display: flex; align-items: center; gap: 6px; margin: 0 16px; }
.mode-bar-logo-img { width: 20px; height: 20px; }
.mode-bar-title { font-size: 14px; font-weight: 600; color: var(--color-text); }
.mode-bar-title-input { border: none; outline: none; font-size: 15px; font-weight: 600; color: var(--color-text); background: transparent; width: 300px; margin-left: 12px; padding: 2px 8px; border-radius: 4px; transition: background .15s; }
.mode-bar-title-input:focus { background: var(--color-bg); }
.mode-bar-title-input::placeholder { color: #cbd5e1; font-weight: 400; }
.mode-bar-right { display: flex; gap: 4px; }
.mode-bar-right button { font-size: 12px; padding: 4px 10px; border-radius: 3px; border: 1px solid var(--color-border); background: none; cursor: pointer; color: var(--color-text-secondary); height: 26px; transition: all .15s; }
.mode-bar-right button:hover:not(.active) { border-color: #cbd5e1; color: var(--color-text); }
.mode-bar-right button.active { background: #2563EB; color: #fff; border-color: #2563EB; }

.bottom-actions { display: flex; gap: 8px; }
.cover-upload { width: 100%; min-height: 120px; border: 2px dashed #d1d5db; border-radius: 8px; display: flex; align-items: center; justify-content: center; cursor: pointer; font-size: 13px; color: #9ca3af; text-align: center; overflow: hidden; transition: border-color .2s; }
.cover-upload:hover { border-color: #2563EB; color: #2563EB; }
.cover-preview { max-width: 100%; max-height: 200px; border-radius: 6px; }

.publish-form { max-height: 60vh; overflow-y: auto; }
.publish-cover { margin-bottom: 16px; }
.cover-drop { border: 2px dashed #d1d5db; border-radius: 8px; padding: 24px; text-align: center; cursor: pointer; color: #9ca3af; font-size: 13px; min-height: 100px; display: flex; align-items: center; justify-content: center; }
.cover-drop:hover { border-color: #2563EB; color: #2563EB; }

@media (max-width: 1024px) {
  .rich-left { display: none; }
  .rich-right { width: 220px; }
  .md-right { width: 220px; }
}
@media (max-width: 768px) {
  .rich-body { gap: 0; padding: 0; }
  .rich-right { display: none; }
  .rich-document { margin: 0; border-radius: 0; }
  .md-body { gap: 0; padding: 0; }
  .md-right { display: none; }
}
.editor-root { min-height: 100vh; }
</style>
