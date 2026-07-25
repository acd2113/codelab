<template>
  <div class="page-container">
    <div class="list-header">
      <h1>讨论</h1>
      <el-button type="primary" @click="showCreate = true" v-if="userStore.isLoggedIn">发布帖子</el-button>
    </div>
    <div class="discussion-layout">
      <aside class="filter-sidebar">
        <div class="card sidebar-card">
          <div class="sidebar-label">分类</div>
          <div class="sidebar-filters">
            <button
              v-for="opt in typeOptions" :key="opt.value"
              class="sf-btn"
              :class="{ active: filterType === opt.value }"
              @click="filterType = opt.value; page=1; fetchPosts()"
            >
              <span class="sf-dot" :class="opt.dotClass"></span>
              <span class="sf-label">{{ opt.label }}</span>
            </button>
          </div>
        </div>
      </aside>
      <section>
        <div class="toolbar-row">
          <el-radio-group v-model="sortMode" size="small" @change="page=1;fetchPosts()">
            <el-radio-button value="latest">最新</el-radio-button>
            <el-radio-button value="hot">热门</el-radio-button>
          </el-radio-group>
          <el-input v-model="keyword" placeholder="搜索标题或内容..." clearable @clear="page=1;fetchPosts()" @keyup.enter="page=1;fetchPosts()" style="width:240px">
            <template #suffix><el-icon @click="page=1;fetchPosts()" style="cursor:pointer"><Search /></el-icon></template>
          </el-input>
        </div>
        <div v-if="loading" class="ds-loading">
          <div v-for="i in 5" :key="i" class="ds-skeleton">
            <div class="ds-sk-line ds-sk-tag"></div>
            <div class="ds-sk-line ds-sk-title"></div>
            <div class="ds-sk-line ds-sk-desc"></div>
            <div class="ds-sk-line ds-sk-meta"></div>
          </div>
        </div>
        <div v-else-if="posts.length === 0" class="card empty-state">
          <p>暂无帖子。</p>
          <p style="font-size: 13px; margin-top: 4px;">学而思之，不亦说乎。发起第一个讨论吧。</p>
        </div>
        <div v-for="post in posts" :key="post.id"
             class="post-card"
             @click="$router.push(`/discussion/${post.id}`)">
          <div class="post-top">
            <span class="post-type-tag" :class="post.type">{{ typeLabel(post.type) }}</span>
            <span class="post-time">{{ formatTime(post.createTime) }}</span>
          </div>
          <h3 class="post-title">
            {{ post.title }}
            <span class="hot-badge" v-if="sortMode === 'hot' && hotScore(post) > 10">🔥 热门</span>
            <span class="post-links" v-if="post.contestId || post.problemId">
              <router-link v-if="post.contestId" :to="`/contest/${post.contestId}`" class="post-link-tag contest" @click.stop>
                {{ post.contestName || '比赛#'+post.contestId }}
              </router-link>
              <router-link v-if="post.problemId" :to="`/problem/${post.problemId}`" class="post-link-tag" @click.stop>
                {{ post.problemName || '题目#'+post.problemId }}
              </router-link>
            </span>
          </h3>
          <p class="post-excerpt" v-if="post.content">{{ post.content.replace(/[#*`>\[\]()!\-]/g, '').slice(0, 120) }}{{ post.content.length > 120 ? '...' : '' }}</p>
          <div class="post-bottom">
            <div class="post-author">
              <span class="post-avatar">{{ (post.username || '?')[0] }}</span>
              <span>{{ post.username || '用户'+post.userId }}</span>
            </div>
            <div class="post-stats">
              <span class="post-stats-vote" :class="{ active: post.userVote === 'UP' }">👍 {{ post.likeCount || 0 }}</span>
              <span class="post-stats-vote" :class="{ active: post.userVote === 'DOWN' }">👎 {{ post.downCount || 0 }}</span>
              <span>💬 {{ post.commentCount || 0 }}</span>
              <el-dropdown v-if="userStore.isLoggedIn && Number(userStore.userId) !== post.userId" @click.stop>
                <el-button link size="small"><el-icon><MoreFilled /></el-icon></el-button>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item @click="handleReport($event, 'POST', post.id)">举报</el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
            </div>
          </div>
        </div>
        <div class="pagination-bar" v-if="totalPages > 1">
          <el-pagination background layout="prev, pager, next" :total="total" :page-size="15" v-model:current-page="page" @current-change="fetchPosts" />
        </div>
      </section>
    </div>
    <el-dialog v-model="showCreate" title="发布帖子" width="780px" align-center top="8vh" @open="loadOptions">
      <el-form :model="newPost" label-position="top" style="width:100%">
        <el-form-item label="标题"><el-input v-model="newPost.title" placeholder="请输入标题" /></el-form-item>
        <el-form-item label="分类"><el-select v-model="newPost.type" style="width: 100%;"><el-option label="综合讨论" value="GENERAL" /><el-option label="求助" value="QUESTION" /><el-option label="题解分享" value="SHARE" /><el-option label="题解" value="SOLUTION" /></el-select></el-form-item>
        <el-form-item label="关联题目（可选）">
          <el-select v-model="newPost.problemId" filterable clearable placeholder="选择题目" style="width:100%">
            <el-option v-for="p in problemOptions" :key="p.id" :label="p.title" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="关联比赛（可选）">
          <el-select v-model="newPost.contestId" filterable clearable placeholder="选择比赛" style="width:100%">
            <el-option v-for="c in contestOptions" :key="c.id" :label="c.title" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="内容" class="full-width-item"><MarkdownEditor ref="editorRef" v-model="newPost.content" /></el-form-item>
        <el-form-item label="附件">
          <el-upload
            :action="uploadUrl"
            :headers="uploadHeaders"
            :show-file-list="false"
            :on-success="handleUploadSuccess"
            :on-error="handleUploadError"
            accept="*"
          >
            <el-button type="primary" plain size="small">选择文件</el-button>
          </el-upload>
        </el-form-item>
      </el-form>
      <template #footer><el-button @click="showCreate = false">取消</el-button><el-button type="primary" @click="handleCreatePost" :loading="creating">发布</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import MarkdownEditor from '@/components/MarkdownEditor.vue'
import { useUserStore } from '@/stores/user'
import { listPosts, createPost } from '@/api/discussion'
import { submitReport } from '@/api/report'
import api from '@/api/index'
import { ElMessage, ElMessageBox } from 'element-plus'
import { MoreFilled, Search } from '@element-plus/icons-vue'

const userStore = useUserStore()
const route = useRoute()
const posts = ref([]); const filterType = ref(''); const loading = ref(true)
const showCreate = ref(false); const creating = ref(false)
const newPost = ref({ title: '', type: 'GENERAL', content: '', problemId: null, contestId: null })
const problemOptions = ref([])
const contestOptions = ref([])
async function loadOptions() {
  try {
    const pr = await api.get('/problem/list')
    problemOptions.value = pr?.data || pr || []
    const ct = await api.get('/contest/list')
    contestOptions.value = ct?.data || ct || []
  } catch (e) { console.error('加载讨论失败:', e) }
}

const uploadUrl = '/api/discussion/upload'
// LOW-1: httpOnly cookie在同源请求中自动携带，无需手动设Authorization header
// 若未来改为跨域上传(CDN)，需通过axios实例走401刷新拦截器
const uploadHeaders = ref({})
function handleUploadSuccess(res) {
  if (res.success) {
    const isImage = /\.(png|jpg|jpeg|gif|webp|svg|bmp)$/i.test(res.filename)
    const link = isImage ? `![${res.filename}](${res.url})` : `[${res.filename}](${res.url})`
    newPost.value.content = (newPost.value.content ? newPost.value.content + '\n' : '') + link
    ElMessage.success('文件已上传')
  } else {
    ElMessage.error(res.message || '上传失败')
  }
}
function handleUploadError() {
  ElMessage.error('上传失败')
}

const keyword = ref(''); const page = ref(1); const total = ref(0); const totalPages = ref(0)
const sortMode = ref('latest')
const authorId = ref(null)

const typeOptions = [
  { value: '', label: '全部', dotClass: 'dot-all' },
  { value: 'GENERAL', label: '综合讨论', dotClass: 'dot-general' },
  { value: 'QUESTION', label: '求助', dotClass: 'dot-question' },
  { value: 'SOLUTION', label: '题解', dotClass: 'dot-solution' },
  { value: 'SHARE', label: '题解分享', dotClass: 'dot-share' },
]

function typeLabel(t) { return { GENERAL: '综合', QUESTION: '求助', SHARE: '题解', SOLUTION: '题解' }[t] || t }
function formatTime(t) { return t ? new Date(t).toLocaleString('zh-CN') : '-' }
function hotScore(p) { return (p.likeCount || 0) * 2 + (p.commentCount || 0) * 3 }

async function fetchPosts() {
  loading.value = true
  try {
    const res = await listPosts({ type: filterType.value || undefined, keyword: keyword.value || undefined, page: page.value, userId: userStore.userId, sort: sortMode.value, authorId: authorId.value })
    posts.value = res.posts || []
    total.value = res.total || 0
    totalPages.value = res.pages || 0
  } catch (e) { ElMessage.error('加载失败') }
  finally { loading.value = false }
}

async function handleCreatePost() {
  if (!newPost.value.title || !newPost.value.content) { ElMessage.warning('请填写标题和内容'); return }
  creating.value = true
  try {
    await createPost({ ...newPost.value, userId: Number(userStore.userId) })
    ElMessage.success('发布成功'); showCreate.value = false
    newPost.value = { title: '', type: 'GENERAL', content: '', problemId: null, contestId: null }
    page.value = 1; fetchPosts()
  } catch (e) { ElMessage.error(e.response?.data?.message || '发布失败') }
  finally { creating.value = false }
}

async function handleReport(event, targetType, targetId) {
  event.stopPropagation()
  try {
    const { value } = await ElMessageBox.prompt('请描述举报原因', '举报', { inputType: 'textarea', inputPlaceholder: '请描述问题...' })
    if (value) {
      await submitReport({ targetType, targetId, reason: value })
      ElMessage.success('举报已提交')
    }
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') ElMessage.error('举报失败，可能已举报过')
  }
}

onMounted(async () => {
  if (route.query.author) {
    authorId.value = Number(route.query.author)
  }
  if (route.query.problemId) {
    showCreate.value = true
    newPost.value.problemId = Number(route.query.problemId)
    await loadOptions()
  }
  if (route.query.contestId) {
    showCreate.value = true
    newPost.value.contestId = Number(route.query.contestId)
    await loadOptions()
  }
  fetchPosts()
})
</script>

<style scoped>
.list-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: var(--spacing-item); }
.discussion-layout { display: grid; grid-template-columns: 180px 1fr; gap: var(--spacing-gap); }
.sidebar-card { padding: 16px; }
.sidebar-label { font-size: 13px; font-weight: 700; color: var(--color-text); margin-bottom: 12px; }
.sidebar-filters { display: flex; flex-direction: column; gap: 2px; }
.sf-btn {
  display: flex; align-items: center; gap: 10px; padding: 8px 12px;
  border: none; border-radius: 8px; background: none;
  font-size: 13px; color: var(--color-text-secondary);
  cursor: pointer; transition: all var(--duration-fast);
}
.sf-btn:hover { background: var(--color-bg); }
.sf-btn.active { background: var(--color-accent-light); color: var(--color-accent); font-weight: 600; }
.sf-dot { width: 8px; height: 8px; border-radius: 50%; flex-shrink: 0; }
.dot-all { background: var(--color-accent); }
.dot-general { background: var(--color-muted); }
.dot-question { background: var(--color-tle); }
.dot-share { background: var(--color-ac); }
.dot-solution { background: var(--color-wa); }
.sf-label { flex: 1; text-align: left; }
.sf-count { font-size: 11px; color: var(--color-muted); }
.toolbar-row { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; gap: 12px; }
.post-card {
  background: var(--color-card); border: 1px solid var(--color-border);
  border-radius: 10px; padding: 12px 16px; margin-bottom: 8px; cursor: pointer;
  transition: all var(--duration-fast);
}
.post-card:hover { box-shadow: var(--shadow-hover); border-color: #cbd5e1; }
.post-top { display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px; }
.post-type-tag {
  font-size: 10px; font-weight: 600; letter-spacing: 1px;
  padding: 2px 8px; border-radius: 4px;
  background: var(--color-bg); color: var(--color-muted);
}
.post-type-tag.QUESTION { background: #fef3c7; color: #b45309; }
.post-type-tag.SHARE { background: #d1fae5; color: #065f46; }
.post-type-tag.SOLUTION { background: #dbeafe; color: #1e40af; }
.post-type-tag.GENERAL { background: var(--color-bg); color: var(--color-muted); }
.hot-badge { font-size: 12px; color: #d97706; font-weight: 600; margin-left: 6px; }
.post-time { font-size: 11px; color: var(--color-muted); }
.post-links { margin-bottom: 4px; }
.post-title { font-size: 15px; font-weight: 600; margin-bottom: 4px; color: var(--color-text); display: flex; align-items: center; gap: 6px; }
.post-title-text { flex: 0 1 auto; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.post-links { display: inline-flex; gap: 4px; margin-left: auto; flex-shrink: 0; }
.post-excerpt { font-size: 13px; color: var(--color-muted); line-height: 1.5; margin-bottom: 8px; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.post-bottom { display: flex; justify-content: space-between; align-items: center; }
.post-author { display: flex; align-items: center; gap: 6px; font-size: 12px; color: var(--color-text-secondary); }
.post-avatar {
  width: 20px; height: 20px; border-radius: 50%;
  background: var(--gradient-brand); color: #fff;
  font-size: 10px; font-weight: 700;
  display: flex; align-items: center; justify-content: center;
}
.post-stats { display: flex; gap: 10px; font-size: 12px; color: var(--color-muted); }
.post-stats-vote { font-size: 12px; margin-right: 8px; }
.post-stats-vote.active { color: var(--color-accent); font-weight: 600; }
/* Skeleton loading */
@keyframes shimmer { 0% { background-position: 200% 0; } 100% { background-position: -200% 0; } }
.ds-loading { display: flex; flex-direction: column; gap: 8px; }
.ds-skeleton { padding: 16px; background: var(--color-card); border: 1px solid var(--color-border); border-radius: 10px; }
.ds-sk-line { height: 14px; border-radius: 4px; margin-bottom: 10px; animation: shimmer 1.5s infinite; background: linear-gradient(90deg, var(--color-bg) 25%, var(--color-border) 50%, var(--color-bg) 75%); background-size: 200% 100%; }
.ds-sk-tag { width: 70px; height: 10px; margin-bottom: 8px; }
.ds-sk-title { width: 55%; height: 18px; }
.ds-sk-desc { width: 90%; }
.ds-sk-meta { width: 35%; margin-bottom: 0; }
.loading-list { padding: 4px 0; }
.pagination-bar { display: flex; justify-content: center; margin-top: 16px; }
.empty-state { text-align: center; padding: 48px; color: var(--color-muted); }
.post-link-tag { font-size: 11px; padding: 2px 8px; border-radius: 4px; margin-left: 6px; text-decoration: none; color: var(--color-text-secondary); background: var(--color-bg); }
.post-link-tag:hover { color: var(--color-accent); background: var(--color-accent-light); }
.full-width-item :deep(.el-form-item__content) { width: 100%; }
.full-width-item :deep(.el-form-item__content) > * { width: 100%; }
.post-link-tag.contest { color: var(--color-text-secondary); background: var(--color-bg); }
.post-link-tag.contest:hover { color: #7c3aed; background: #ede9fe; }
</style>
