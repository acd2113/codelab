<template>
  <div class="page-container" v-loading="loading">
    <div class="profile-layout" v-if="profile.id">
      <aside class="profile-left">
        <div class="card card-accent animate-in stagger-1" style="text-align: center; position: relative;">
          <el-tag v-if="profile.problemPermission === 1" type="danger" size="small" class="admin-badge">管理员</el-tag>
          <div style="text-align:center;margin-bottom:12px">
            <el-avatar :size="80" :src="profile.avatar">
              {{ profile.account?.[0]?.toUpperCase() || '?' }}
            </el-avatar>
          </div>
          <h2 class="brand-text" style="font-size: 22px; margin: 8px 0 4px;">{{ profile.account }}</h2>
          <p class="online-status" :class="{ online: profile.online }">
            <span class="online-dot"></span>
            {{ profile.online ? '在线' : '离线' }}
          </p>
          <p style="color: var(--color-muted); font-size: 12px;" v-if="profile.createTime">注册于 {{ new Date(profile.createTime).toLocaleDateString('zh-CN') }}</p>
          <p style="color: var(--color-muted); font-size: 12px;" v-if="profile.lastActive">最近活跃 {{ formatTime(profile.lastActive) }}</p>
          <div class="action-btns" style="margin-top:12px" v-if="userStore.isLoggedIn">
            <el-button :type="isFollowed ? '' : 'primary'" size="small" @click="handleToggleFollow" style="flex:1">{{ isFollowed ? '已关注' : '关注' }}</el-button>
            <el-button size="small" @click="$router.push(`/notifications?with=${profileUserId}`)" style="flex:1">私信</el-button>
          </div>
          <div style="display:flex;gap:16px;justify-content:center;margin-top:8px;font-size:12px;color:var(--color-muted)" v-if="userStore.isLoggedIn">
            <span>{{ followingCount }} 关注</span>
            <span>{{ followerCount }} 粉丝</span>
          </div>
        </div>
        <div class="card animate-in stagger-2" style="margin-top: var(--spacing-gap);">
          <h3>基本信息</h3>
          <div class="info-list">
            <div class="info-row"><span>性别</span><span>{{ profile.gender || '未设置' }}</span></div>
            <div class="info-row"><span>国籍</span><span>{{ profile.nationality || '未设置' }}</span></div>
            <div class="info-row"><span>团队</span><span>{{ profile.teamGroup || '未设置' }}</span></div>
            <div class="info-row"><span>生日</span><span>{{ profile.birthday || '未设置' }}</span></div>
            <div class="info-row" v-if="profile.githubUrl"><span>GitHub</span><span><a :href="profile.githubUrl" target="_blank" rel="noopener" class="profile-link">{{ profile.githubUrl }}</a></span></div>
            <div class="info-row" v-if="profile.codeforcesHandle"><span>Codeforces</span><span><a :href="`https://codeforces.com/profile/${profile.codeforcesHandle}`" target="_blank" rel="noopener" class="profile-link">{{ profile.codeforcesHandle }}</a></span></div>
          </div>
        </div>
        <div class="card animate-in stagger-3" style="margin-top: var(--spacing-gap);" v-if="profile.skills">
          <h3>技能标签</h3>
          <div class="skills-display">
            <el-tag v-for="(t,i) in (profile.skills||'').split(',').filter(Boolean)" :key="i" size="small" round>{{ t.trim() }}</el-tag>
          </div>
        </div>
      </aside>
      <section class="profile-main">
        <div class="card">
          <div class="nav-links">
            <button v-for="t in tabs" :key="t.key" class="nav-link-card" :class="{ active: activeTab === t.key }" @click="activeTab = t.key; onTabChange(t.key)">{{ t.label }}</button>
          </div>
        </div>
        <template v-if="activeTab === 'submissions'">
          <div class="card" style="margin-top: var(--spacing-gap);">
            <h3>提交日历</h3>
            <Heatmap :history="history" />
            <div class="heatmap-legend">
              <span>Less</span>
              <span class="legend-swatch" style="background:#ebedf0"></span>
              <span class="legend-swatch" style="background:#9be9a8"></span>
              <span class="legend-swatch" style="background:#40c463"></span>
              <span class="legend-swatch" style="background:#30a14e"></span>
              <span class="legend-swatch" style="background:#216e39"></span>
              <span>More</span>
            </div>
          </div>
          <div class="card" style="margin-top: var(--spacing-gap);">
            <h3>提交活跃度</h3>
            <el-table :data="recentSubmissions" stripe size="small" style="width: 100%;" @row-click="(row) => $router.push(`/submission/${row.id}`)" v-loading="subsLoading">
              <el-table-column label="题目" min-width="120"><template #default="{ row }"><router-link :to="`/problem/${row.problemId}`">#{{ row.problemId }}</router-link></template></el-table-column>
              <el-table-column label="状态" width="100"><template #default="{ row }"><el-tag :type="subStatusType(row.status)" size="small">{{ row.status }}</el-tag></template></el-table-column>
              <el-table-column label="语言" width="80"><template #default="{ row }">{{ langLabel(row.language) }}</template></el-table-column>
              <el-table-column label="时间" width="160"><template #default="{ row }">{{ formatTime(row.submitTime) }}</template></el-table-column>
            </el-table>
            <div class="pagination-bar" v-if="subPages > 1" style="margin-top:12px">
              <el-pagination background small layout="prev, pager, next" :total="subTotal" :page-size="20" v-model:current-page="subPage" @current-change="fetchSubmissions" />
            </div>
          </div>
        </template>
        <template v-if="activeTab === 'posts'">
          <div class="card" style="margin-top: var(--spacing-gap);" v-if="userPosts.length === 0" v-loading="postsLoading">
            <div class="empty-state">暂无帖子</div>
          </div>
          <div v-for="p in userPosts" :key="p.id" class="card post-card-item" style="margin-top: var(--spacing-gap);" @click="$router.push(`/discussion/${p.id}`)">
            <div class="post-card-top">
              <span class="pp-type" :class="p.type">{{ typeLabel(p.type) }}</span>
              <span class="post-card-time">{{ formatTime(p.createTime) }}</span>
            </div>
            <div class="post-card-title">{{ p.title }}</div>
            <div class="post-card-meta">❤️ {{ p.likeCount || 0 }} · 💬 {{ p.commentCount || 0 }}</div>
          </div>
          <div class="pagination-bar" v-if="postPages > 1" style="margin-top:12px">
            <el-pagination background small layout="prev, pager, next" :total="postTotal" :page-size="10" v-model:current-page="postPage" @current-change="fetchUserPosts" />
          </div>
        </template>
        <template v-if="activeTab === 'intro'">
          <div class="card" style="margin-top: var(--spacing-gap);">
            <h3 style="margin:0 0 12px;">个人简介</h3>
            <div v-if="profile.signature" class="intro-body">
              <MarkdownViewer :text="profile.signature" />
            </div>
            <div v-else class="empty-state">这个人很懒，什么都没写...</div>
          </div>
        </template>
        <template v-if="activeTab === 'problemLists'">
          <div class="card" style="margin-top: var(--spacing-gap);">
            <h3 style="margin:0 0 12px;">公开题单</h3>
            <div v-if="problemLists.length === 0" v-loading="listLoading" class="empty-state">暂无题单</div>
            <div v-else v-for="pl in problemLists" :key="pl.id" style="margin-bottom: 12px;">
              <div class="card" style="cursor:pointer;" @click="viewListDetail(pl.id)">
                <div>
                  <strong>{{ pl.name }}</strong>
                  <span style="margin-left: 8px; font-size: 12px; color: var(--color-muted);">{{ pl.problemCount }} 题</span>
                  <el-tag v-if="pl.isPublic" size="small" style="margin-left: 8px;" type="success">公开</el-tag>
                  <el-tag v-else size="small" style="margin-left: 8px;">私有</el-tag>
                </div>
                <div v-if="pl.description" style="margin-top: 4px; font-size: 13px; color: var(--color-muted);">{{ pl.description }}</div>
              </div>
              <div v-if="viewingListId === pl.id" class="card" style="margin-top: 8px; margin-left: 16px;" v-loading="viewingLoading">
                <div v-if="viewingProblems.length === 0" class="empty-state" style="padding: 16px;">题单为空</div>
                <div v-else v-for="row in viewingProblems" :key="row.itemId" class="pl-row">
                  <span class="pl-col-title"><router-link :to="`/problem/${row.problemId}`">{{ row.title }}</router-link></span>
                  <span class="pl-col-diff"><el-tag v-if="row.difficulty" size="small" :type="diffType(row.difficulty)">{{ row.difficulty }}</el-tag></span>
                </div>
              </div>
            </div>
          </div>
        </template>
      </section>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { getProfile } from '@/api/profile'
import { getMySubmissionsPaged, getHistory } from '@/api/submission'
import Heatmap from '@/components/Heatmap.vue'
import { listPosts } from '@/api/discussion'
import MarkdownViewer from '@/components/MarkdownViewer.vue'
import { toggleFollow, checkFollow } from '@/api/follow'
import { myLists, getListDetail } from '@/api/problemlist'

const route = useRoute(); const router = useRouter(); const userStore = useUserStore()
const profile = ref({}); const history = ref([]); const recentSubmissions = ref([])
const subPage = ref(1); const subTotal = ref(0); const subPages = ref(0); const subsLoading = ref(false)
const loading = ref(true)
const isFollowed = ref(false)
const followerCount = ref(0)
const followingCount = ref(0)

const activeTab = ref(route.query.tab || 'intro')
const tabs = [
  { key: 'intro', label: '个人简介' },
  { key: 'submissions', label: 'TA的提交' },
  { key: 'posts', label: 'TA的帖子' },
  { key: 'problemLists', label: '公开题单' },
]

const userPosts = ref([])
const postsLoading = ref(false)
const postPage = ref(1); const postTotal = ref(0); const postPages = ref(0)

const problemLists = ref([])
const listLoading = ref(false)
const viewingListId = ref(null)
const viewingProblems = ref([])
const viewingLoading = ref(false)

const profileUserId = computed(() => Number(route.params.id))

function formatTime(t) { return t ? new Date(t).toLocaleString('zh-CN') : '-' }
function typeLabel(t) { return { GENERAL: '综合', QUESTION: '求助', SHARE: '题解', SOLUTION: '题解' }[t] || t }
function langLabel(l) { return { java: 'Java', cpp: 'C++', c: 'C', python: 'Python', go: 'Go' }[l] || l || '-' }
function diffType(d) { return { EASY: 'success', MEDIUM: 'warning', HARD: 'danger' }[d] || 'info' }

function onTabChange(key) {
  router.replace({ query: { tab: key } })
  if (key === 'posts' && userPosts.value.length === 0) fetchUserPosts()
  if (key === 'problemLists' && problemLists.value.length === 0) fetchProblemLists()
}

watch(() => route.query.tab, (t) => {
  if (t && t !== activeTab.value) activeTab.value = t
})

async function fetchUserPosts() {
  postsLoading.value = true
  try {
    const res = await listPosts({ authorId: profileUserId.value, page: postPage.value, size: 10 })
    userPosts.value = res.posts || []
    postTotal.value = res.total || 0
    postPages.value = res.pages || 0
  } catch (e) { console.error('加载帖子失败:', e) }
  postsLoading.value = false
}

async function fetchProblemLists() {
  listLoading.value = true
  try { problemLists.value = (await myLists(profileUserId.value) || []).filter(pl => pl.isPublic) } catch (e) { console.error('加载题单失败:', e) }
  listLoading.value = false
}

async function viewListDetail(id) {
  if (viewingListId.value === id) { viewingListId.value = null; viewingProblems.value = []; return }
  viewingListId.value = id
  viewingLoading.value = true
  try {
    const res = await getListDetail(id, userStore.userId)
    viewingProblems.value = res.problems || []
  } catch (e) { console.error('加载题单详情失败:', e) }
  viewingLoading.value = false
}

async function handleToggleFollow() {
  try {
    const res = await toggleFollow(profileUserId.value)
    isFollowed.value = res.followed
    followerCount.value = res.followerCount
    followingCount.value = res.followingCount
  } catch (e) { console.error('切换关注失败:', e) }
}
function subStatusType(s) { const m = { AC: 'success', WA: 'danger', TLE: 'warning', MLE: 'warning', RE: 'danger', CE: '', PENDING: 'info' }; return m[s] || 'info' }

async function fetchSubmissions() {
  subsLoading.value = true
  try {
    const res = await getMySubmissionsPaged(subPage.value, 20)
    recentSubmissions.value = res.submissions || []
    subTotal.value = res.total || 0
    subPages.value = res.pages || 0
  } catch (e) { console.error('加载提交失败:', e) }
  subsLoading.value = false
}

onMounted(async () => {
  const id = profileUserId.value
  // Redirect to /profile if viewing own profile
  if (userStore.isLoggedIn && String(id) === userStore.userId) {
    router.replace('/profile')
    return
  }
  try {
    profile.value = await getProfile(id); history.value = await getHistory()
    try {
      const res = await checkFollow(id)
      isFollowed.value = res.followed
      followerCount.value = res.followerCount
      followingCount.value = res.followingCount
    } catch (e) { console.error('检查关注状态失败:', e) }
  } catch (e) { console.error('加载用户资料失败:', e) }
  loading.value = false
})
</script>

<style scoped>
.profile-layout { display: grid; grid-template-columns: 260px 1fr; gap: var(--spacing-gap); }
.profile-left, .profile-main { min-width: 0; }
.admin-badge { position: absolute; top: 10px; left: 10px; }
.online-status { display: flex; align-items: center; justify-content: center; gap: 4px; font-size: 12px; color: var(--color-muted); margin: 4px 0; }
.online-dot { width: 8px; height: 8px; border-radius: 50%; background: #9ca3af; flex-shrink: 0; }
.online-status.online .online-dot { background: #22c55e; }
.online-status.online { color: #22c55e; }
.action-btns { display: flex; gap: 8px; }
.info-list { margin-top: 8px; }
.info-row { display: flex; justify-content: space-between; padding: 6px 0; font-size: 13px; border-bottom: 1px solid var(--color-border); }
.info-row span:first-child { color: var(--color-muted); }
.nav-links { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 8px; }
.nav-link-card { border: none; background: none; padding: 8px 14px; cursor: pointer; color: var(--color-text-secondary); font-size: 13px; font-weight: 500; transition: all var(--duration-fast); position: relative; font-family: inherit; white-space: nowrap; }
.nav-link-card:hover { color: var(--color-accent); }
.nav-link-card.active { color: var(--color-accent); }
.nav-link-card.active::after { content: ''; position: absolute; bottom: -1px; left: 8px; right: 8px; height: 2px; background: var(--color-accent); border-radius: 1px; }
.post-card-item { padding: 14px 16px; cursor: pointer; transition: all var(--duration-fast); border-left: 3px solid transparent; }
.post-card-item:hover { box-shadow: var(--shadow-hover); border-left-color: var(--color-accent); }
.post-card-top { display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px; }
.pp-type { font-size: 10px; font-weight: 600; padding: 2px 8px; border-radius: 3px; background: var(--color-bg); color: var(--color-muted); }
.pp-type.QUESTION { background: #fef3c7; color: #b45309; }
.pp-type.SHARE { background: #d1fae5; color: #065f46; }
.pp-type.SOLUTION { background: #dbeafe; color: #1e40af; }
.post-card-title { font-size: 14px; font-weight: 600; color: var(--color-text); margin-bottom: 4px; }
.post-card-time { font-size: 11px; color: var(--color-muted); }
.post-card-meta { font-size: 12px; color: var(--color-muted); }
.empty-state { text-align: center; padding: 32px; color: var(--color-muted); }
.pagination-bar { display: flex; justify-content: center; }
.heatmap-legend { display: flex; align-items: center; justify-content: flex-end; gap: 4px; margin-top: 8px; font-size: 11px; color: var(--color-muted); }
.legend-swatch { width: 12px; height: 12px; border-radius: 0; }
.intro-body { font-size: 14px; line-height: 1.8; padding: 8px 0; }
.intro-body::-webkit-scrollbar { width: 4px; }
.pl-row { display: flex; align-items: center; padding: 8px 12px; border-bottom: 1px solid var(--color-border); transition: background var(--duration-fast); }
.pl-row:hover { background: var(--color-bg); }
.pl-col-title { flex: 1; min-width: 0; font-size: 14px; }
.pl-col-diff { width: 80px; flex-shrink: 0; text-align: center; }
.skills-display { display: flex; flex-wrap: wrap; gap: 6px; }
.profile-link { color: var(--color-accent); font-size: 12px; word-break: break-all; }
.profile-link:hover { text-decoration: underline; }
</style>
