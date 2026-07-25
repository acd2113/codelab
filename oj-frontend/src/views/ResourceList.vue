<template>
  <div class="res-page">
    <div class="res-container">
      <aside class="res-left">
        <div class="panel panel-folders">
          <div class="panel-head">
            <span class="panel-title">文件夹</span>
          </div>
          <div class="folder-list" v-if="categories.length">
            <div v-for="cat in categories" :key="cat.id">
              <div class="folder-row" :class="{ selected: selectedFolders[cat.id] }" @click="toggleSelect(cat.id)">
                <span class="folder-chevron" :class="{ open: expandedCats[cat.id] }" @click.stop="toggleExpand(cat.id)"><el-icon><ArrowRight /></el-icon></span>
                <el-icon class="folder-icon"><FolderOpened v-if="selectedFolders[cat.id]" /><Folder v-else /></el-icon>
                <span class="folder-label">{{ cat.name }}</span>
              </div>
              <div v-if="cat.children?.length && expandedCats[cat.id]" class="folder-nested">
                <div v-for="ch in cat.children" :key="ch.id"
                  class="folder-row nested" :class="{ selected: selectedFolders[ch.id] }"
                  @click="toggleSelect(ch.id)">
                  <span v-if="ch.children?.length" class="folder-chevron" :class="{ open: expandedCats[ch.id] }" @click.stop="toggleExpand(ch.id)"><el-icon><ArrowRight /></el-icon></span>
                  <el-icon class="folder-chevron placeholder" v-else></el-icon>
                  <el-icon class="folder-icon"><FolderOpened v-if="selectedFolders[ch.id]" /><Folder v-else /></el-icon>
                  <span class="folder-label">{{ ch.name }}</span>
                </div>
              </div>
            </div>
          </div>
          <div v-else class="panel-empty">暂无文件夹</div>
        </div>

        <div class="panel panel-bookmarks" v-if="userStore.isLoggedIn">
          <div class="panel-head">
            <span class="panel-title">我的收藏</span>
          </div>
          <div v-if="myBookmarkLoading" class="panel-empty">加载中...</div>
          <div v-else-if="myBookmarks.length === 0" class="panel-empty">暂无收藏</div>
          <div v-else class="bm-list">
            <button v-for="bm in myBookmarks" :key="bm.id" class="bm-row" @click="$router.push(`/resource/${bm.id}`)">
              <span class="bm-title">{{ bm.title }}</span>
            </button>
          </div>
        </div>

        <div class="panel panel-rank" v-if="rankings.length">
          <div class="panel-head"><span class="panel-title">收藏排行</span></div>
          <div class="rank-list">
            <button v-for="(item, i) in rankings" :key="item.id" class="rank-row" @click="$router.push(`/resource/${item.id}`)">
              <span class="rank-pos" :class="{ top: i < 3 }">{{ i + 1 }}</span>
              <span class="rank-label">{{ item.title }}</span>
              <span class="rank-num">{{ item.bookmarkCount }}</span>
            </button>
          </div>
        </div>
      </aside>

      <main class="res-main">
        <div class="main-toolbar">
          <el-input v-model="keyword" placeholder="搜索资料..." clearable @keyup.enter="doSearch" @clear="doSearch" class="search-input" size="large">
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
          <div class="toolbar-actions">
            <el-select v-model="sortBy" @change="loadResources" style="width:110px">
              <el-option label="最新" value="latest" /><el-option label="最热" value="hot" />
            </el-select>
          </div>
        </div>

        <div class="filter-chips" v-if="activeTag">
          <el-tag closable @close="activeTag = ''; loadResources()" type="success" size="large">{{ activeTag }}</el-tag>
        </div>

        <div v-if="!loading && resources.length === 0" class="empty-state">
          <el-empty description="暂无资料" />
        </div>

        <div v-else class="card-list" v-loading="loading">
          <article v-for="r in resources" :key="r.id" class="res-card" @click="$router.push(`/resource/${r.id}`)">
            <div class="card-cover" v-if="r.coverImage">
              <img :src="r.coverImage" :alt="r.title" loading="lazy" @error="$event.target.remove()" />
            </div>
            <div class="card-content">
              <div class="card-top">
                <el-tag size="small" effect="plain" type="info">{{ typeLabel(r.resourceType) }}</el-tag>
                <span class="card-cat" v-if="r.categoryName">{{ r.categoryName }}</span>
              </div>
              <h3 class="card-title">{{ r.title }}</h3>
              <p class="card-desc" v-if="r.summary">{{ r.summary }}</p>
              <div class="card-foot">
                <span class="card-source" v-if="r.source">{{ r.source }}</span>
                <span class="card-stats">
                  <span>{{ r.viewCount || 0 }} 浏览</span>
                  <span>{{ r.bookmarkCount || 0 }} 收藏</span>
                </span>
              </div>
            </div>
            <div class="card-action" @click.stop>
              <el-button :type="r.bookmarked ? 'primary' : 'default'" size="small" circle @click="handleBookmark(r)">
                <el-icon><StarFilled v-if="r.bookmarked" /><Star v-else /></el-icon>
              </el-button>
            </div>
          </article>
        </div>

        <div class="pagination-bar" v-if="total > size">
          <el-pagination background layout="prev, pager, next" :total="total" :page-size="size" :current-page="page" @current-change="p => { page = p; loadResources() }" />
        </div>
      </main>

      <aside class="res-right">
        <div class="panel">
          <div class="panel-head"><span class="panel-title">热门标签</span></div>
          <div class="tag-cloud" v-if="tagCloud.length">
            <button
              v-for="tag in tagCloud" :key="tag"
              class="tag-chip"
              :class="{ active: activeTag === tag }"
              @click="activeTag = activeTag === tag ? '' : tag; loadResources()"
            >{{ tag }}</button>
          </div>
          <div v-else class="panel-empty">暂无标签</div>
        </div>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Search, Star, StarFilled, ArrowRight, Folder, FolderOpened, Document } from '@element-plus/icons-vue'
import { fetchCategories, listResources, searchResources, fetchTags, toggleBookmark, fetchRanking, myBookmarks as fetchMyBookmarks } from '@/api/resource'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const categories = ref([]), resources = ref([]), rankings = ref([]), tagCloud = ref([])
const myBookmarks = ref([]), myBookmarkLoading = ref(false)
const loading = ref(true), keyword = ref(''), sortBy = ref('latest')
const selectedFolders = ref({}), activeTag = ref(''), expandedCats = ref({})
const page = ref(1), size = 15, total = ref(0)

onMounted(() => {
  const q = route.query
  if (q.search) keyword.value = q.search
  if (q.sort) sortBy.value = q.sort
  if (q.tag) activeTag.value = q.tag
  if (q.page) page.value = parseInt(q.page) || 1
  if (q.cat) {
    q.cat.split(',').forEach(id => { selectedFolders.value[id] = true; expandedCats.value[id] = true })
  }
  loadCategories(); loadResources(); loadRankings(); loadTags(); loadMyBookmarks()
})
watch(() => userStore.isLoggedIn, (v) => { if (v) loadMyBookmarks() })

async function loadCategories() { try { categories.value = await fetchCategories() } catch { categories.value = [] } }
function toggleExpand(id) {
  expandedCats.value = { ...expandedCats.value, [id]: !expandedCats.value[id] }
}
function toggleSelect(id) {
  const wasSelected = selectedFolders.value[id]
  selectedFolders.value = { ...selectedFolders.value, [id]: !wasSelected }
  // Auto-expand when selecting a folder, collapse when deselecting
  expandedCats.value = { ...expandedCats.value, [id]: !wasSelected }
  page.value = 1; loadResources()
}
async function loadResources() {
  loading.value = true
  try {
    const p = { page: page.value, size, sort: sortBy.value }
    const selIds = Object.keys(selectedFolders.value).filter(k => selectedFolders.value[k])
    if (selIds.length > 0) p.categoryId = selIds.join(',')
    if (activeTag.value) p.tag = activeTag.value
    const res = keyword.value ? await searchResources(keyword.value, page.value, size) : await listResources(p)
    resources.value = res.resources || []; total.value = res.total || 0
    // Sync to URL
    const q = {}
    if (keyword.value) q.search = keyword.value
    if (sortBy.value !== 'latest') q.sort = sortBy.value
    if (activeTag.value) q.tag = activeTag.value
    if (page.value > 1) q.page = page.value
    if (selIds.length > 0) q.cat = selIds.join(',')
    router.replace({ query: q })
  } catch (e) { console.error('加载资源失败:', e); resources.value = [] } finally { loading.value = false }
}
function doSearch() { page.value = 1; loadResources() }
async function loadRankings() { try { rankings.value = await fetchRanking('48h', 6) } catch { rankings.value = [] } }
async function loadTags() { try { const r = await fetchTags(); tagCloud.value = (r.tags || []).slice(0, 18) } catch { tagCloud.value = [] } }
async function loadMyBookmarks() { if (!userStore.isLoggedIn) return; myBookmarkLoading.value = true; try { const r = await fetchMyBookmarks(1, 10); myBookmarks.value = r.resources || [] } catch { myBookmarks.value = [] } finally { myBookmarkLoading.value = false } }
async function handleBookmark(r) {
  if (!userStore.isLoggedIn) { ElMessage.warning('请先登录'); router.push('/login'); return }
  try { const res = await toggleBookmark(r.id); r.bookmarked = res.bookmarked; r.bookmarkCount = res.bookmarkCount; loadMyBookmarks(); loadRankings(); loadResources() } catch (e) { console.error('收藏操作失败:', e) }
}
function typeLabel(t) { return { ARTICLE: '文章', VIDEO: '视频', TUTORIAL: '教程', TOOL: '工具', BOOK: '书籍', OTHER: '其他' }[t] || t || '其他' }
</script>

<style scoped>
.res-page { min-height: calc(100vh - 56px); background: var(--color-bg-1); }
.res-container { max-width: 1344px; margin: 0 auto; padding: 24px 20px; display: grid; grid-template-columns: 240px 1fr 220px; gap: 24px; align-items: start; }
@media (max-width: 1200px) { .res-container { grid-template-columns: 220px 1fr; } .res-right { display: none; } }
@media (max-width: 768px) { .res-container { grid-template-columns: 1fr; } .res-left { display: none; } }

/* Panels */
.panel { background: transparent; border: 1px solid var(--color-border); border-radius: 12px; overflow: hidden; margin-bottom: 16px; box-shadow: 0 1px 4px rgba(0,0,0,.06); }
.panel-head { display: flex; align-items: center; padding: 12px 16px; border-bottom: 1px solid var(--color-border-light); }
.panel-title { font-size: 13px; font-weight: 700; color: var(--color-text); text-transform: uppercase; letter-spacing: 0.5px; }
.panel-empty { padding: 20px 16px; text-align: center; font-size: 13px; color: var(--color-text-3); }

/* Folder navigation */
.folder-row {
  display: flex; align-items: center; gap: 6px; width: 100%; padding: 5px 8px; border: none; background: none;
  font-size: 12px; color: var(--color-text-2); cursor: pointer; transition: all .15s; text-align: left; border-radius: 6px; position: relative;
}
.folder-row:hover { background: var(--color-fill-2); color: var(--color-text); }
.folder-row.selected { background: var(--color-primary-light-9); color: var(--color-primary); font-weight: 600; }
.folder-row.selected::before { content: ''; position: absolute; left: 0; top: 3px; bottom: 3px; width: 3px; background: var(--color-primary); border-radius: 0 2px 2px 0; }
.folder-row.nested { margin-left: 16px; padding-left: 10px; font-size: 12px; border-left: 1px solid var(--color-border-light); border-radius: 0 6px 6px 0; }
.folder-chevron { font-size: 10px; transition: transform .18s; flex-shrink: 0; color: var(--color-text-3); width: 10px; }
.folder-chevron.open { transform: rotate(90deg); }
.folder-chevron.placeholder { visibility: hidden; }
.folder-icon { font-size: 15px; flex-shrink: 0; }
.folder-label { flex: 1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; line-height: 1.4; }

/* Bookmarks */
.bm-row { display: block; width: 100%; padding: 7px 16px; border: none; background: none; font-size: 12px; color: var(--color-text-2); cursor: pointer; text-align: left; border-bottom: 1px solid var(--color-border-light); }
.bm-row:hover { background: var(--color-fill-2); }
.bm-title { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; display: block; }

/* Rankings */
.rank-row { display: flex; align-items: center; gap: 8px; width: 100%; padding: 7px 16px; border: none; background: none; font-size: 12px; color: var(--color-text-2); cursor: pointer; border-bottom: 1px solid var(--color-border-light); }
.rank-row:hover { background: var(--color-fill-2); }
.rank-pos { width: 20px; text-align: center; font-weight: 700; font-size: 13px; color: var(--color-text-3); flex-shrink: 0; }
.rank-pos.top { color: var(--color-primary); }
.rank-label { flex: 1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.rank-num { font-size: 11px; color: var(--color-text-3); flex-shrink: 0; }

/* Main content */
.main-toolbar { display: flex; gap: 10px; margin-bottom: 12px; }
.search-input { flex: 1; }
.toolbar-actions { display: flex; gap: 8px; flex-shrink: 0; }
.filter-chips { margin-bottom: 12px; }

/* Cards */
.card-list { display: flex; flex-direction: column; gap: 10px; }
.res-card {
  display: flex; background: transparent; border: 1px solid var(--color-border); border-radius: 12px;
  overflow: hidden; cursor: pointer; transition: box-shadow .18s, transform .18s, border-color .18s;
  box-shadow: 0 1px 4px rgba(0,0,0,.07);
}
.res-card:hover { border-color: var(--color-primary-light-3); box-shadow: 0 4px 20px rgba(0,0,0,.12); transform: translateY(-2px); }
.card-cover { width: 180px; min-height: 120px; flex-shrink: 0; overflow: hidden; background: var(--color-fill-2); }
.card-cover img { width: 100%; height: 100%; object-fit: cover; }
.card-content { flex: 1; padding: 14px 18px; display: flex; flex-direction: column; min-width: 0; }
.card-top { display: flex; align-items: center; gap: 8px; margin-bottom: 6px; }
.card-cat { font-size: 11px; color: var(--color-text-3); }
.card-title { font-size: 15px; font-weight: 700; margin: 0 0 5px; color: var(--color-text); line-height: 1.35; display: -webkit-box; -webkit-line-clamp: 1; -webkit-box-orient: vertical; overflow: hidden; }
.card-desc { font-size: 13px; color: var(--color-text-2); margin: 0 0 8px; line-height: 1.5; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.card-foot { display: flex; align-items: center; gap: 16px; margin-top: auto; font-size: 12px; color: var(--color-text-3); }
.card-source { color: var(--color-primary); font-weight: 500; }
.card-stats { display: flex; gap: 12px; }
.card-action { display: flex; align-items: flex-start; padding: 14px 10px; }

@keyframes shimmer { 0% { opacity: 1 } 50% { opacity: .5 } 100% { opacity: 1 } }

.load-state, .empty-state { padding: 40px 0; }
.pagination-bar { margin-top: 24px; display: flex; justify-content: center; }

/* Tag cloud */
.tag-cloud { display: flex; flex-wrap: wrap; gap: 6px; padding: 14px 16px; }
.tag-chip {
  padding: 3px 10px; border: 1px solid var(--color-border); border-radius: 16px; background: var(--color-bg-1);
  font-size: 12px; color: var(--color-text-2); cursor: pointer; transition: all .15s; line-height: 1.6;
}
.tag-chip:hover { border-color: var(--color-primary); color: var(--color-primary); }
.tag-chip.active { background: var(--color-primary); border-color: var(--color-primary); color: #fff; }
</style>
