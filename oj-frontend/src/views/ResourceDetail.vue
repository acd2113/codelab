<template>
  <div class="rd-page">
    <div class="rd-container" v-if="resource">
      <aside class="rd-left">
        <div class="rd-left-card">
          <h4 class="rd-left-title">文件夹</h4>
          <div class="folder-tree" v-if="categories.length">
            <div v-for="cat in categories" :key="cat.id">
              <div class="ft-row" :class="{ active: cat.id === activeFolderId }" @click="selectFolder(cat.id)">
                <el-icon class="ft-icon"><FolderOpened v-if="cat.id === activeFolderId" /><Folder v-else /></el-icon>
                <span class="ft-name">{{ cat.name }}</span>
              </div>
              <div v-if="cat.children?.length && expandedIds[cat.id]" class="ft-nested">
                <div v-for="ch in cat.children" :key="ch.id" class="ft-row" :class="{ active: ch.id === activeFolderId }" @click="selectFolder(ch.id)">
                  <el-icon class="ft-icon"><FolderOpened v-if="ch.id === activeFolderId" /><Folder v-else /></el-icon>
                  <span class="ft-name">{{ ch.name }}</span>
                </div>
              </div>
            </div>
          </div>
          <div v-else class="ft-empty">暂无文件夹</div>
          <div class="ft-divider" v-if="categories.length && folderResources.length"></div>
          <div v-if="folderLoading" class="ft-empty">加载中...</div>
          <div v-for="r in folderResources" :key="r.id" class="ft-row file" :class="{ current: r.id === resource?.id }" @click="$router.push(`/resource/${r.id}`)">
            <el-icon class="ft-icon file-icon"><Document /></el-icon>
            <span class="ft-name">{{ r.title }}</span>
          </div>
        </div>
      </aside>

      <!-- 中栏：主内容 -->
      <main class="rd-main">
        <div class="rd-cover" v-if="resource.coverImage">
          <img :src="resource.coverImage" :alt="resource.title" />
        </div>

        <div class="rd-hero">
          <div class="rd-hero-top">
            <el-tag size="small" effect="plain" type="info" round>{{ typeLabel(resource.resourceType) }}</el-tag>
            <span class="rd-source" v-if="resource.source">{{ resource.source }}</span>
          </div>
          <h1 class="rd-title">{{ resource.title }}</h1>
          <div class="rd-metas">
            <span class="rd-meta-item"><el-icon><View /></el-icon> {{ resource.viewCount || 0 }} 浏览</span>
            <span class="rd-meta-item"><el-icon><Star /></el-icon> {{ resource.bookmarkCount || 0 }} 收藏</span>
            <span class="rd-meta-item"><el-icon><Clock /></el-icon> {{ fmt(resource.createTime) }}</span>
          </div>
        </div>

        <div class="rd-actions-bar">
          <el-button type="primary" size="large" round @click="openLink" v-if="resource.url">
            <el-icon><Link /></el-icon> 打开链接
          </el-button>
          <el-button size="large" round @click="handleBookmark" :type="resource.bookmarked ? 'warning' : 'default'">
            <el-icon><StarFilled v-if="resource.bookmarked" /><Star v-else /></el-icon>
            {{ resource.bookmarked ? '已收藏' : '收藏' }}
          </el-button>
        </div>

        <div class="rd-tags" v-if="resource.tags">
          <el-tag v-for="tag in resource.tags.split(',').filter(Boolean)" :key="tag" size="default" round class="rd-tag" @click="$router.push(`/resources?tag=${tag.trim()}`)">{{ tag.trim() }}</el-tag>
        </div>

        <div class="rd-body">
          <div class="rd-section" v-if="resource.summary">
            <h3 class="rd-section-title">简介</h3>
            <MarkdownViewer :text="resource.summary" />
          </div>
          <div class="rd-section" v-if="resource.content">
            <h3 class="rd-section-title">正文</h3>
            <MarkdownViewer :text="resource.content" ref="contentEl" />
          </div>
          <div v-if="!resource.summary && !resource.content" class="rd-empty">
            <el-empty description="暂无内容" :image-size="80" />
          </div>
        </div>
      </main>

      <!-- 右栏：目录 -->
      <aside class="rd-right" v-if="toc.length">
        <nav class="rd-toc-card">
          <h4 class="rd-toc-title">目录</h4>
          <a v-for="item in toc" :key="item.id" class="rd-toc-link" :class="'toc-lv-' + item.level" :href="'#' + item.id" @click.prevent="scrollTo(item.id)" v-html="item.html"></a>
        </nav>
      </aside>
    </div>

    <div v-else-if="!loading" class="rd-container">
      <el-empty description="资料不存在或已隐藏" />
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, nextTick, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Link, Star, StarFilled, Folder, FolderOpened, ArrowRight, Document, View, Clock } from '@element-plus/icons-vue'
import MarkdownViewer from '@/components/MarkdownViewer.vue'
import DOMPurify from 'dompurify'
import { marked } from 'marked'
import katex from 'katex'
import 'katex/dist/katex.min.css'
import { getResource, toggleBookmark, fetchCategories, listResources } from '@/api/resource'
import { useUserStore } from '@/stores/user'

const route = useRoute(); const router = useRouter(); const userStore = useUserStore()
const resource = ref(null); const loading = ref(true)
const categories = ref([])
const activeFolderId = ref(null)
const folderResources = ref([])
const folderLoading = ref(false)
const expandedIds = ref({})

function findCatInTree(cats, id) {
  for (const c of cats) {
    if (c.id === id) return c
    if (c.children?.length) {
      const found = findCatInTree(c.children, id)
      if (found) return found
    }
  }
  return null
}

function expandUpTo(catId) {
  // Expand all ancestors of catId (including catId itself)
  expandedIds.value[catId] = true
  const cat = findCatInTree(categories.value, catId)
  if (!cat) return
  let cur = cat
  while (cur && cur.parentId > 0) {
    expandedIds.value[cur.parentId] = true
    cur = findCatInTree(categories.value, cur.parentId)
  }
}

async function loadFolderResources(catId) {
  folderLoading.value = true
  try {
    const res = await listResources({ categoryId: catId, size: 100 })
    folderResources.value = res.resources || []
  } catch { folderResources.value = [] }
  finally { folderLoading.value = false }
}

function selectFolder(catId) {
  expandUpTo(catId)
  activeFolderId.value = catId
  loadFolderResources(catId)
}

function initActiveFolder() {
  if (resource.value?.category) {
    const catId = resource.value.category.id
    expandUpTo(catId)
    activeFolderId.value = catId
    loadFolderResources(catId)
  }
}

function slugify(text) { return text.toLowerCase().replace(/<[^>]*>/g,'').replace(/[^\w一-鿿]+/g,'-').replace(/^-|-$/g,'') }

function tocText(raw) {
  return raw.replace(/\$(.+?)\$/g, (_, m) => {
    try { return katex.renderToString(m.trim(), { throwOnError: false }) }
    catch { return m }
  })
}
const toc = computed(() => {
  if (!resource.value?.content) return []
  const headings = resource.value.content.match(/^#{1,3} .+/gm)
  if (!headings) return []
  return headings.map(h => {
    const m = h.match(/^(#{1,3}) (.+)/)
    const text = tocText(m[2])
    const html = DOMPurify.sanitize(marked.parseInline(text, { breaks: false, gfm: true }))
    return { id: slugify(text), text, html, level: m[1].length }
  })
})

onMounted(async () => {
  try {
    const res = await getResource(route.params.id)
    resource.value = res
    categories.value = await fetchCategories() || []
    initActiveFolder()
  } catch { resource.value = null }
  finally { loading.value = false }
})

function openLink() {
  if (resource.value?.url) {
    const url = resource.value.url
    // M55: 只允许 http/https 协议，阻止 javascript:/data: 等
    if (url.startsWith('http://') || url.startsWith('https://')) {
      window.open(url, '_blank', 'noopener')
    }
  }
}
async function handleBookmark() {
  if (!userStore.isLoggedIn) { ElMessage.warning('请先登录'); router.push('/login'); return }
  try { const r = await toggleBookmark(resource.value.id); resource.value.bookmarked = r.bookmarked; resource.value.bookmarkCount = r.bookmarkCount } catch { }
}
function scrollTo(id) { document.getElementById(id)?.scrollIntoView({ behavior: 'smooth', block: 'start' }) }
function typeLabel(t) { return { ARTICLE: '文章', VIDEO: '视频', TUTORIAL: '教程', TOOL: '工具', BOOK: '书籍', OTHER: '其他' }[t] || t || '其他' }
function fmt(t) { if (!t) return ''; return new Date(t).toLocaleDateString('zh-CN', { year: 'numeric', month: 'long', day: 'numeric' }) }
</script>

<style scoped>
.rd-page { min-height: calc(100vh - 56px); background: var(--color-bg-1); }
.rd-container { max-width: 1440px; margin: 0 auto; padding: 0 20px 60px; display: grid; grid-template-columns: 180px 1fr 180px; gap: 28px; align-items: start; }
@media (max-width: 1100px) { .rd-container { grid-template-columns: 160px 1fr; } .rd-right { display: none; } }
@media (max-width: 768px) { .rd-container { grid-template-columns: 1fr; } .rd-left { display: none; } }

.rd-left { position: sticky; top: 80px; }
.rd-left-card {
  background: var(--color-bg-2); border: 1px solid var(--color-border); border-radius: 12px;
  padding: 12px 8px; box-shadow: 0 1px 4px rgba(0,0,0,.04);
}
.rd-left-title {
  font-size: 11px; font-weight: 700; margin: 0 0 8px 8px; color: var(--color-text-3);
  text-transform: uppercase; letter-spacing: .8px; display: flex; align-items: center; gap: 6px;
}
.rd-left-title::before { content: ''; display: inline-block; width: 3px; height: 12px; background: var(--color-primary); border-radius: 2px; }

.folder-tree { display: flex; flex-direction: column; gap: 1px; }
.ft-row {
  display: flex; align-items: center; gap: 6px; padding: 5px 8px; border-radius: 6px;
  cursor: pointer; font-size: 12px; color: var(--color-text-2); transition: all .15s; position: relative;
}
.ft-row:hover { background: var(--color-fill-2); color: var(--color-text); }
.ft-row.active { background: var(--color-primary-light-9); color: var(--color-primary); font-weight: 600; }
.ft-row.active::before { content: ''; position: absolute; left: 0; top: 4px; bottom: 4px; width: 3px; background: var(--color-primary); border-radius: 0 2px 2px 0; }
.ft-chevron { font-size: 10px; flex-shrink: 0; color: var(--color-text-3); transition: transform .18s; }
.ft-icon { font-size: 15px; flex-shrink: 0; }
.ft-name { flex: 1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; line-height: 1.4; }
.ft-nested { margin-left: 16px; padding-left: 10px; border-left: 1px solid var(--color-border-light); display: flex; flex-direction: column; gap: 1px; }
.ft-row.file { padding-left: 6px; }
.ft-row.file .file-icon { color: var(--color-text-3); font-size: 14px; }
.ft-row.current { background: #eff6ff; color: var(--color-primary); font-weight: 600; box-shadow: 0 1px 3px rgba(59,130,246,.12); }
.ft-row.current::before { content: ''; position: absolute; left: 0; top: 4px; bottom: 4px; width: 3px; background: var(--color-primary); border-radius: 0 2px 2px 0; }
.ft-row.current .file-icon { color: var(--color-primary); }

.ft-divider { height: 1px; background: var(--color-border-light); margin: 8px 0; }
.ft-empty { font-size: 12px; color: var(--color-text-3); padding: 16px 0; text-align: center; }

.rd-cover { margin: 0 0 24px; border-radius: 12px; overflow: hidden; max-height: 300px; box-shadow: 0 2px 12px rgba(0,0,0,.06); }
.rd-cover img { width: 100%; height: 100%; object-fit: cover; display: block; }

.rd-main { background: var(--color-bg-2); border: 1px solid var(--color-border); border-radius: 12px; padding: 28px; box-shadow: 0 1px 4px rgba(0,0,0,.04); }
.rd-hero { margin-bottom: 18px; }
.rd-hero-top { display: flex; align-items: center; gap: 10px; margin-bottom: 10px; }
.rd-source { font-size: 13px; color: var(--color-primary); font-weight: 600; }
.rd-title { font-size: 26px; font-weight: 800; margin: 0 0 12px; color: var(--color-text); line-height: 1.3; letter-spacing: -.3px; }
.rd-metas { display: flex; align-items: center; gap: 18px; font-size: 13px; color: var(--color-text-3); }
.rd-meta-item { display: flex; align-items: center; gap: 4px; }

.rd-actions-bar { display: flex; gap: 10px; margin-bottom: 18px; padding-bottom: 18px; border-bottom: 1px solid var(--color-border); }

.rd-tags { display: flex; gap: 8px; flex-wrap: wrap; margin-bottom: 24px; }
.rd-tag { cursor: pointer; font-size: 13px; }

.rd-section { background: var(--color-bg-2); border: 1px solid var(--color-border); border-radius: 12px; padding: 24px; margin-bottom: 16px; box-shadow: 0 1px 4px rgba(0,0,0,.04); }
.rd-section-title { font-size: 15px; font-weight: 700; margin: 0 0 14px; color: var(--color-text); padding-bottom: 10px; border-bottom: 1px solid var(--color-border-light); }
.rd-empty { padding: 40px 0; }

.rd-right { position: sticky; top: 80px; }
.rd-toc-card { background: var(--color-bg-2); border: 1px solid var(--color-border); border-radius: 12px; padding: 16px; box-shadow: 0 1px 4px rgba(0,0,0,.04); }
.rd-toc-title { font-size: 12px; font-weight: 700; margin: 0 0 10px; color: var(--color-text-3); text-transform: uppercase; letter-spacing: .5px; }
.rd-toc-link { display: block; font-size: 12px; color: var(--color-text-2); text-decoration: none; padding: 4px 0; border-bottom: 1px solid var(--color-border-light); transition: color .12s; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.rd-toc-link:hover { color: var(--color-primary); }
.rd-toc-link:last-child { border-bottom: none; }
.rd-toc-link.toc-lv-1 { font-weight: 600; }
.rd-toc-link.toc-lv-2 { padding-left: 8px; }
.rd-toc-link.toc-lv-3 { padding-left: 16px; }
</style>

<style>
.rd-page .markdown-body { font-size: 18px !important; font-family: 'PingFang SC', 'Microsoft YaHei', 'Noto Sans SC', sans-serif !important; }
.rd-page .markdown-body h1,
.rd-page .markdown-body h2,
.rd-page .markdown-body h3,
.rd-page .markdown-body h4,
.rd-page .markdown-body h5,
.rd-page .markdown-body h6 { font-family: 'PingFang SC', 'Microsoft YaHei', 'Noto Sans SC', sans-serif !important; }
</style>
