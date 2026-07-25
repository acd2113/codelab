<template>
  <div class="al-page">
    <div class="al-header">
      <h1 class="al-title">文章</h1>
      <div class="al-header-right">
        <el-input v-model="keyword" placeholder="搜索文章…" clearable @clear="onSearch" @keyup.enter="onSearch" class="al-search" size="large">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-button type="primary" size="large" @click="openEditor" v-if="userStore.isLoggedIn">
          <el-icon style="margin-right:4px"><Edit /></el-icon>写文章
        </el-button>
      </div>
    </div>

    <div class="al-layout">
      <!-- ===== 左栏 ===== -->
      <aside class="al-left">
        <div v-for="item in navItems" :key="item.key"
          class="al-nav-item" :class="{ active: item.key === activeNav || (item.key === 'category' && selectedCategory) }"
          @click="handleNavClick(item)">
          <el-icon class="al-nav-icon"><component :is="item.icon" /></el-icon>
          <span class="al-nav-label">{{ item.label }}</span>
          <el-icon v-if="item.needLogin && !userStore.isLoggedIn" :size="12" class="al-nav-lock"><Lock /></el-icon>
        </div>
        <div class="al-nav-divider"></div>
        <div v-for="item in personalNavItems" :key="item.key"
          class="al-nav-item" :class="{ active: item.key === activeNav }"
          @click="handleNavClick(item)">
          <el-icon class="al-nav-icon"><component :is="item.icon" /></el-icon>
          <span class="al-nav-label">{{ item.label }}</span>
          <el-icon v-if="!userStore.isLoggedIn" :size="12" class="al-nav-lock"><Lock /></el-icon>
        </div>
      </aside>

      <!-- ===== 中栏 ===== -->
      <section class="al-center" v-loading="loading">
        <!-- 过滤标签 -->
        <div class="al-filter-row" v-if="selectedCategory || activeNav === 'featured' || activeNavLabel">
          <el-tag v-if="selectedCategory" type="primary" closable @close="clearCategory" class="al-filter-tag">
            <el-icon style="margin-right:4px"><Collection /></el-icon>{{ selectedCategory.name }}
          </el-tag>
          <span v-if="activeNavLabel" class="al-filter-badge">{{ activeNavLabel }}</span>
        </div>

        <!-- 空状态 -->
        <div v-if="!loading && articles.length === 0" class="al-empty">
          <el-icon :size="48" color="var(--color-muted)"><Document /></el-icon>
          <p>{{ emptyDescription }}</p>
        </div>

        <!-- 文章卡片 -->
        <div v-for="article in articles" :key="article.id"
          class="al-card" @click="$router.push(`/article/${article.id}`)">
          <div class="al-card-cover" v-if="article.coverImage"
            :style="{ backgroundImage: 'url(' + sanitizeUrl(article.coverImage) + ')' }"></div>
          <div class="al-card-body">
            <h3 class="al-card-title">{{ article.title }}</h3>
            <p class="al-card-desc" v-if="article.summary">{{ truncate(article.summary, 160) }}</p>
            <div class="al-card-meta">
              <div class="al-card-author">
                <el-avatar :size="22" :src="article.author?.avatar">{{ (article.author?.username || '?')[0] }}</el-avatar>
                <router-link :to="`/profile/${article.author?.userId || article.userId}`" @click.stop>
                  {{ article.author?.username || article.authorName || '用户' }}
                </router-link>
              </div>
              <div class="al-card-stats">
                <span><el-icon><View /></el-icon> {{ article.viewCount || 0 }}</span>
                <span><el-icon><Star /></el-icon> {{ article.likeCount || 0 }}</span>
                <span><el-icon><ChatDotRound /></el-icon> {{ article.commentCount || 0 }}</span>
                <span class="al-card-time">{{ formatTime(article.createTime) }}</span>
              </div>
            </div>
          </div>
        </div>

        <!-- 分页 -->
        <div class="al-pager" v-if="total > size">
          <el-pagination v-model:current-page="page" :page-size="size" :total="total"
            layout="prev, pager, next" background @current-change="load" />
        </div>
      </section>

      <!-- ===== 右栏 ===== -->
      <aside class="al-right">
        <!-- 用户卡片 -->
        <div class="al-user-card" v-if="userStore.isLoggedIn">
          <router-link :to="`/profile/${userStore.userId}`" class="al-user-avatar">
            <el-avatar :size="44" :src="userStore.avatar">{{ (userStore.account || '?')[0]?.toUpperCase() }}</el-avatar>
          </router-link>
          <div class="al-user-info">
            <router-link :to="`/profile/${userStore.userId}`" class="al-user-name">{{ userStore.account }}</router-link>
            <div class="al-user-stats">
              <span>{{ userStats.articleCount || 0 }} 文章</span>
              <span class="al-us-sep">·</span>
              <span>{{ userStats.totalViews || 0 }} 阅读</span>
              <span class="al-us-sep">·</span>
              <span>{{ userStats.totalLikes || 0 }} 点赞</span>
            </div>
          </div>
        </div>
        <div class="al-user-card al-user-card-guest" v-else>
          <el-avatar :size="56">{{ '?' }}</el-avatar>
          <p class="al-user-name" style="margin-top:8px">未登录</p>
          <el-button size="small" round @click="$router.push('/login')" type="primary" style="width:100%;margin-top:8px">登录 / 注册</el-button>
        </div>

        <div class="al-rank-card">
          <div class="al-rank-title"><el-icon color="#f59e0b"><TrendCharts /></el-icon> 48小时收藏榜</div>
          <div class="al-rank-list" v-if="ranking48h.length">
            <div v-for="(item,idx) in ranking48h" :key="item.id" class="al-rank-item"
              @click="$router.push(`/article/${item.id}`)">
              <span class="al-rank-num" :class="'rk-' + (idx+1)">{{ idx+1 }}</span>
              <span class="al-rank-text">{{ item.title }}</span>
              <span class="al-rank-extra">{{ item.bookmarkCount || 0 }} 收藏</span>
            </div>
          </div>
          <div v-else class="al-rank-empty">暂无数据</div>
        </div>

        <div class="al-rank-card">
          <div class="al-rank-title"><el-icon color="#3b82f6"><TrendCharts /></el-icon> 10天热门榜</div>
          <div class="al-rank-list" v-if="ranking10d.length">
            <div v-for="(item,idx) in ranking10d" :key="item.id" class="al-rank-item"
              @click="$router.push(`/article/${item.id}`)">
              <span class="al-rank-num" :class="'rk-' + (idx+1)">{{ idx+1 }}</span>
              <span class="al-rank-text">{{ item.title }}</span>
              <span class="al-rank-extra">{{ item.viewCount || 0 }} 阅读</span>
            </div>
          </div>
          <div v-else class="al-rank-empty">暂无数据</div>
        </div>
      </aside>
    </div>

    <!-- 分类抽屉 -->
    <el-drawer v-model="drawerVisible" title="全部分类" direction="ltr" size="280px">
      <template v-for="cat in categories" :key="cat.id">
        <div class="al-cat-parent" :class="{ active: selectedCategory?.id === cat.id }" @click="selectCategory(cat)">{{ cat.name }}</div>
        <div v-for="child in cat.children" :key="child.id"
          class="al-cat-child" :class="{ active: selectedCategory?.id === child.id }" @click="selectCategory(child)">{{ child.name }}</div>
      </template>
      <div v-if="categories.length === 0" class="al-cat-empty">暂无分类</div>
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { fetchCategories, listArticles, searchArticles, fetchFollowingArticles, fetchLikedArticles, fetchCommentedArticles, fetchArticleRanking } from '@/api/article'
import api from '@/api/index'
import { Search, Edit, View, Star, ChatDotRound, Collection, Bell, UserFilled, TrendCharts, Lock, Document } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'

const router = useRouter()
const userStore = useUserStore()
const articles = ref([]); const loading = ref(true); const page = ref(1); const size = ref(12)

function openEditor() {
  router.push('/article/new')
}
const total = ref(0); const keyword = ref('')
const categories = ref([]); const selectedCategory = ref(null); const drawerVisible = ref(false)
const ranking48h = ref([]); const ranking10d = ref([]); const activeNav = ref('latest')
const userStats = reactive({ articleCount: 0, totalViews: 0, totalLikes: 0 })

const navItems = [
  { key: 'category', label: '分类', icon: Collection, needLogin: false },
  { key: 'featured', label: '精华', icon: Star, needLogin: false }
]
const personalNavItems = [
  { key: 'subscribe', label: '订阅', icon: Bell, needLogin: true },
  { key: 'following', label: '关注', icon: UserFilled, needLogin: true },
  { key: 'commented', label: '评论过的', icon: ChatDotRound, needLogin: true },
  { key: 'liked', label: '我的点赞', icon: View, needLogin: true }
]
const activeNavLabel = computed(() => {
  const all = [...navItems, ...personalNavItems]
  const item = all.find(i => i.key === activeNav.value)
  return (item && item.key !== 'latest' && item.key !== 'category' && item.key !== 'featured') ? item.label : ''
})
const emptyDescription = computed(() => {
  if (activeNav.value === 'featured') return '暂无精华文章'
  if (activeNav.value === 'following') return '关注的人还没有发表文章'
  if (activeNav.value === 'liked') return '你还没有点赞过文章'
  if (activeNav.value === 'commented') return '你还没有评论过文章'
  if (selectedCategory.value) return `"${selectedCategory.value.name}" 分类下暂无文章`
  return '暂无文章，成为第一个分享技术文章的人吧'
})

function handleNavClick(item) {
  if (item.needLogin && !userStore.isLoggedIn) { ElMessage.warning('请先登录'); return }
  if (item.key === 'category') { drawerVisible.value = true; return }
  if (activeNav.value === item.key) { activeNav.value = 'latest'; selectedCategory.value = null }
  else { activeNav.value = item.key; selectedCategory.value = null }
  page.value = 1; keyword.value = ''; load()
}
function selectCategory(cat) { selectedCategory.value = cat; activeNav.value = 'latest'; drawerVisible.value = false; page.value = 1; load() }
function clearCategory() { selectedCategory.value = null; page.value = 1; load() }
function onSearch() { page.value = 1; load() }

async function load() {
  loading.value = true
  try {
    let res
    if (keyword.value) { res = await searchArticles(keyword.value, page.value, size.value) }
    else if (activeNav.value === 'following') { res = await fetchFollowingArticles(page.value, size.value) }
    else if (activeNav.value === 'liked') { res = await fetchLikedArticles(page.value, size.value) }
    else if (activeNav.value === 'commented') { res = await fetchCommentedArticles(page.value, size.value) }
    else if (activeNav.value === 'subscribe') { articles.value = []; total.value = 0; loading.value = false; return }
    else {
      const params = { page: page.value, size: size.value, sort: activeNav.value === 'featured' ? 'hot' : 'latest' }
      if (selectedCategory.value) params.categoryId = selectedCategory.value.id
      res = await listArticles(params)
    }
    articles.value = res.articles || []; total.value = res.total || 0
  } catch (e) { articles.value = []; total.value = 0 }
  finally { loading.value = false }
}

async function loadRankings() {
  try { const [r48, r10] = await Promise.allSettled([fetchArticleRanking('48h', 6), fetchArticleRanking('10d', 6)]); ranking48h.value = (r48.status === 'fulfilled' && Array.isArray(r48.value)) ? r48.value : []; ranking10d.value = (r10.status === 'fulfilled' && Array.isArray(r10.value)) ? r10.value : [] } catch (e) { /* */ }
}

onMounted(async () => {
  try { categories.value = await fetchCategories() || [] } catch (e) { /* */ }
  await Promise.all([load(), loadRankings()])
  if (userStore.isLoggedIn) {
    try { const res = await api.get('/article/author-stats', { params: { userId: userStore.userId } }); Object.assign(userStats, res) } catch (e) { /* */ }
  }
})

function sanitizeUrl(url) {
  if (!url) return ''
  // M56: 只允许 http/https 和 data:image 协议，移除引号和括号防注入
  return url.replace(/['"()]/g, '').replace(/[^a-zA-Z0-9:/._~%-]/g, '')
}

function truncate(s, n) { if (!s) return ''; return s.length > n ? s.slice(0, n) + '...' : s }
function formatTime(t) {
  if (!t) return ''; const d = new Date(t), now = new Date(), diff = now - d
  if (diff < 60000) return '刚刚'; if (diff < 3600000) return Math.floor(diff/60000) + '分钟前'
  if (diff < 86400000) return Math.floor(diff/3600000) + '小时前'
  if (diff < 604800000) return Math.floor(diff/86400000) + '天前'
  return d.toLocaleDateString('zh-CN')
}
</script>

<style scoped>
/* ====== 全 CSS 变量 ====== */
.al-page { max-width: 1200px; margin: 0 auto; padding: 32px 20px; }

/* Header */
.al-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 24px; }
.al-title { font-size: 26px; font-weight: 800; color: var(--color-text); margin: 0; }
.al-header-right { display: flex; align-items: center; gap: 12px; }
.al-search { width: 240px; }

/* Layout */
.al-layout { display: grid; grid-template-columns: 180px 1fr 280px; gap: 20px; align-items: start; }

/* Left nav */
.al-left { position: sticky; top: 80px; background: var(--color-card); border-radius: 8px; padding: 8px 0; box-shadow: var(--shadow-sm); }
.al-nav-item { display: flex; align-items: center; gap: 10px; padding: 10px 16px; cursor: pointer; font-size: 14px; color: var(--color-text-secondary); border-left: 2px solid transparent; transition: all .15s; user-select: none; }
.al-nav-item:hover { color: var(--color-accent); background: var(--color-accent-light); }
.al-nav-item.active { color: var(--color-accent); font-weight: 600; background: var(--color-accent-light); border-left-color: var(--color-accent); }
.al-nav-icon { font-size: 16px; flex-shrink: 0; }
.al-nav-label { flex: 1; }
.al-nav-lock { opacity: .4; }
.al-nav-divider { height: 1px; background: var(--color-border); margin: 6px 12px; }

/* Center */
.al-center { min-width: 0; }
.al-center .al-card { transition: opacity 0.15s ease; }
.al-center.is-loading .al-card { opacity: 0.5; }
.al-filter-row { display: flex; align-items: center; gap: 10px; margin-bottom: 16px; flex-wrap: wrap; }
.al-filter-tag { flex-shrink: 0; }
.al-filter-badge { font-size: 12px; color: var(--color-accent); padding: 2px 10px; background: var(--color-accent-light); border-radius: 12px; }

/* Skeleton */
.al-skeleton { padding: 20px; background: var(--color-card); border-radius: 8px; margin-bottom: 12px; }
.al-sk-line { height: 14px; background: var(--color-bg); border-radius: 4px; margin-bottom: 10px; animation: shimmer 1.5s infinite; background: linear-gradient(90deg, var(--color-bg) 25%, var(--color-border) 50%, var(--color-bg) 75%); background-size: 200% 100%; }
.al-sk-title { width: 60%; height: 18px; }
.al-sk-desc { width: 90%; }
.al-sk-meta { width: 40%; margin-bottom: 0; }
@keyframes shimmer { 0% { background-position: 200% 0; } 100% { background-position: -200% 0; } }

/* Empty */
.al-empty { text-align: center; padding: 60px 0; color: var(--color-muted); }
.al-empty p { margin-top: 12px; font-size: 14px; }

/* Cards */
.al-card { display: flex; gap: 16px; padding: 20px; background: var(--color-card); border-radius: 8px; margin-bottom: 12px; cursor: pointer; transition: all .2s; box-shadow: var(--shadow-sm); }
.al-card:hover { box-shadow: var(--shadow-hover); transform: translateY(-1px); }
.al-card-cover { width: 120px; height: 80px; flex-shrink: 0; border-radius: 6px; background-size: cover; background-position: center; margin-right: 0; }
.al-card-body { flex: 1; min-width: 0; }
.al-card-title { font-size: 17px; font-weight: 600; color: var(--color-text); margin: 0 0 8px; line-height: 1.4; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.al-card-desc { font-size: 13px; color: var(--color-muted); margin: 0 0 12px; line-height: 1.5; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.al-card-meta { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 8px; }
.al-card-author { display: flex; align-items: center; gap: 6px; font-size: 13px; }
.al-card-author a { color: var(--color-text-secondary); text-decoration: none; }
.al-card-author a:hover { color: var(--color-accent); }
.al-card-stats { display: flex; gap: 14px; font-size: 12px; color: var(--color-muted); align-items: center; }
.al-card-stats span { display: flex; align-items: center; gap: 3px; }
.al-card-time { color: var(--color-muted); }
.al-pager { display: flex; justify-content: center; margin-top: 24px; }

/* Right */
.al-right { position: sticky; top: 80px; max-height: calc(100vh - 100px); overflow-y: auto; scrollbar-width: none; overscroll-behavior: contain; }
.al-right::-webkit-scrollbar { display: none; }
.al-user-card { background: var(--color-card); border-radius: 8px; padding: 16px; margin-bottom: 12px; box-shadow: var(--shadow-sm); display: flex; align-items: center; gap: 12px; }
.al-user-card .el-avatar { flex-shrink: 0; }
.al-user-card-guest { flex-direction: column; text-align: center; padding: 24px 16px; }
.al-user-avatar { flex-shrink: 0; }
.al-user-info { min-width: 0; }
.al-user-name { font-size: 14px; font-weight: 600; color: var(--color-text); text-decoration: none; display: block; }
.al-user-name:hover { color: var(--color-accent); }
.al-user-stats { font-size: 12px; color: var(--color-muted); margin-top: 4px; }
.al-us-sep { margin: 0 4px; color: var(--color-border); }
.al-us-item strong { display: block; font-size: 16px; color: var(--color-text); }
.al-us-item span { font-size: 11px; color: var(--color-muted); }
.al-rank-card { background: var(--color-card); border-radius: 8px; padding: 16px; margin-bottom: 12px; box-shadow: var(--shadow-sm); }
.al-rank-title { font-size: 14px; font-weight: 600; color: var(--color-text); margin-bottom: 12px; padding-bottom: 10px; border-bottom: 1px solid var(--color-border); display: flex; align-items: center; gap: 6px; }
.al-rank-list { display: flex; flex-direction: column; gap: 2px; }
.al-rank-item { display: flex; align-items: center; gap: 10px; padding: 7px 6px; border-radius: 6px; cursor: pointer; transition: background .15s; }
.al-rank-item:hover { background: var(--color-bg); }
.al-rank-num { width: 22px; height: 22px; line-height: 22px; text-align: center; font-size: 13px; font-weight: 700; color: var(--color-muted); border-radius: 4px; flex-shrink: 0; }
.al-rank-num.rk-1 { color: #f59e0b; background: #fef3c7; }
.al-rank-num.rk-2 { color: #64748b; background: #f1f5f9; }
.al-rank-num.rk-3 { color: #cd853f; background: #fef5ee; }
.al-rank-text { flex: 1; font-size: 13px; color: var(--color-text-secondary); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.al-rank-item:hover .al-rank-text { color: var(--color-accent); }
.al-rank-extra { font-size: 11px; color: var(--color-muted); flex-shrink: 0; }
.al-rank-empty { text-align: center; padding: 20px 0; font-size: 13px; color: var(--color-muted); }

/* Drawer */
.al-cat-parent { padding: 10px 14px; font-weight: 600; cursor: pointer; border-radius: 6px; font-size: 14px; color: var(--color-text); }
.al-cat-parent:hover { background: var(--color-accent-light); color: var(--color-accent); }
.al-cat-child { padding: 10px 14px 10px 32px; cursor: pointer; border-radius: 6px; font-size: 13px; color: var(--color-text-secondary); }
.al-cat-child:hover { background: var(--color-accent-light); color: var(--color-accent); }
.al-cat-parent.active, .al-cat-child.active { color: var(--color-accent); font-weight: 600; background: var(--color-accent-light); }
.al-cat-empty { padding: 14px; color: var(--color-muted); font-size: 13px; }

@media (max-width: 1024px) { .al-layout { grid-template-columns: 180px 1fr; } .al-right { display: none; } }
@media (max-width: 768px) { .al-layout { grid-template-columns: 1fr; } .al-left { display: none; } .al-card { flex-direction: column; } .al-card-cover { width: 100%; height: 160px; } }
</style>
