<template>
  <div class="article-page">
    <div class="progress-bar" :style="{ width: progressPercent + '%' }"></div>
    <div class="article-container" v-if="article.id">
      <main class="article-main">
        <h1 class="article-title">{{ article.title }}</h1>
        <div class="article-meta-row">
          <router-link :to="`/profile/${authorId}`" class="meta-author">
            <el-avatar :size="36" :src="authorAvatar">{{ (authorName || '?')[0] }}</el-avatar>
            <span class="meta-author-name">{{ authorName }}</span>
          </router-link>
          <span class="meta-divider">·</span>
          <span class="meta-time">{{ formatTime(article.createTime) }}</span>
          <span class="meta-divider">·</span>
          <span class="meta-views">{{ article.viewCount || 0 }} 阅读</span>
          <span class="meta-category" v-if="categoryText">{{ categoryText }}</span>
        </div>
        <div class="review-banner" v-if="article.status === 'PENDING_REVIEW'">
          ⏳ 审核中，仅自己和管理员可见
        </div>
        <blockquote class="article-summary" v-if="article.summary">{{ article.summary }}</blockquote>
        <div class="article-content"><MarkdownViewer :text="article.content" /></div>
        <div class="article-actions">
          <div class="actions-left">
            <button class="action-btn" :class="{ active: article.liked }" @click="handleLike">
              👍 <span v-if="article.likeCount">{{ article.likeCount }}</span><span v-else>赞</span>
            </button>
            <button class="action-btn" :class="{ active: article.bookmarked }" @click="handleBookmark">
              ⭐ <span v-if="article.bookmarkCount">{{ article.bookmarkCount }}</span><span v-else>收藏</span>
            </button>
            <button class="action-btn" @click="handleShare">📤 分享</button>
          </div>
        </div>
        <div class="article-tags" v-if="tagList.length"><el-tag v-for="tag in tagList" :key="tag" size="small" class="art-tag">{{ tag }}</el-tag></div>

        <!-- 系列导航 -->
        <div class="series-nav" v-if="article.prevInSeries || article.nextInSeries">
          <div class="series-nav-title">本系列其他文章</div>
          <div class="series-nav-links">
            <router-link v-if="article.prevInSeries" :to="`/article/${article.prevInSeries.id}`" class="series-nav-link series-prev">
              <span class="series-nav-arrow">上一篇</span>
              <span class="series-nav-text">{{ article.prevInSeries.title }}</span>
            </router-link>
            <router-link v-if="article.nextInSeries" :to="`/article/${article.nextInSeries.id}`" class="series-nav-link series-next">
              <span class="series-nav-arrow">下一篇</span>
              <span class="series-nav-text">{{ article.nextInSeries.title }}</span>
            </router-link>
          </div>
        </div>

        <el-divider />

        <input ref="replyFileInput" type="file" accept="image/*" style="display:none" @change="onReplyImageUpload" />

        <!-- ========== 贴吧评论区 ========== -->
        <div class="tieba-comments">
          <!-- 发表区 -->
          <div ref="tiebaFormRef" class="tieba-form" v-if="userStore.isLoggedIn" :class="{ focused: commentFocused }">
            <el-avatar :size="40" :src="userStore.avatar" class="tieba-form-avatar">{{ (userStore.account || '?')[0]?.toUpperCase() }}</el-avatar>
            <div class="tieba-form-right">
              <div class="tieba-img-previews" v-if="commentImages.length">
                  <div v-for="(img,i) in commentImages" :key="i" class="tieba-img-preview">
                    <img :src="img.url" /><button class="tieba-img-remove" @click="commentImages.splice(i,1);rebuildCommentText()">✕</button>
                  </div>
                </div>
                <el-input v-model="newComment" type="textarea" :rows="commentFocused ? 3 : 1"
                placeholder="发表你的看法…" maxlength="2000" resize="none"
                @focus="onCommentFocus"
                @blur="onCommentBlur" />
              <div class="tieba-form-bottom" v-show="commentFocused">
                <div class="tieba-form-tools">
                  <!-- 表情 -->
                  <el-popover trigger="click" :width="320" placement="top-start">
                    <template #reference>
                      <button type="button" class="tieba-tool-btn" title="表情">😀</button>
                    </template>
                    <div class="emoji-grid">
                      <span v-for="e in emojis" :key="e" class="emoji-item" @click="insertText(e)">{{ e }}</span>
                    </div>
                  </el-popover>
                  <!-- @用户 -->
                  <el-popover trigger="click" :width="260" placement="top-start" @show="loadFriends">
                    <template #reference>
                      <button type="button" class="tieba-tool-btn" title="@用户">@</button>
                    </template>
                    <div>
                      <el-input v-model="friendFilter" placeholder="搜索好友..." size="small" clearable />
                      <div class="friend-list">
                        <div v-for="f in filteredFriends" :key="f.userId" class="friend-item" @click="insertText('@' + f.username + ' ')">
                          <el-avatar :size="24" :src="f.avatar" />
                          <span>{{ f.username }}</span>
                        </div>
                        <div v-if="filteredFriends.length === 0" class="friend-empty">暂无匹配</div>
                      </div>
                    </div>
                  </el-popover>
                  <!-- 图片 -->
                  <button type="button" class="tieba-tool-btn" @click="triggerCommentImage" title="图片">🖼</button>
                  <input ref="commentImageInput" type="file" accept="image/*" style="display:none" @change="onCommentImageUpload" />
                </div>
                <el-button type="primary" size="small" :loading="commenting" @click="submitComment(null)" :disabled="!newComment.trim()">发表</el-button>
              </div>
            </div>
          </div>
          <div v-else class="tieba-login-bar"><router-link to="/login">登录</router-link> 后参与评论</div>

          <!-- 排序 -->
          <div class="tieba-sort-bar">
            <span>共 <b>{{ commentTotal }}</b> 条评论</span>
            <span>
              <button :class="{ active: commentSort === 'newest' }" @click="commentSort='newest';loadComments()">最新</button>
              <span class="tieba-sort-sep">|</span>
              <button :class="{ active: commentSort === 'hottest' }" @click="commentSort='hottest';loadComments()">最热</button>
            </span>
          </div>

          <div v-if="comments.length === 0" class="tieba-empty">暂无评论，抢个沙发吧</div>

          <!-- 楼层列表 -->
          <template v-for="(c, idx) in comments" :key="c.id">
            <div class="tieba-floor">
              <span class="tieba-floor-num">{{ (commentPage - 1) * commentSize + idx + 1 }}楼</span>
              <div class="tieba-floor-inner">
                <el-avatar :size="40" :src="c.avatar" class="tieba-floor-avatar">{{ (c.username || '?')[0]?.toUpperCase() }}</el-avatar>
                <div class="tieba-floor-main">
                  <div class="tieba-floor-top">
                    <span class="tieba-floor-name">{{ c.username || '用户' + c.userId }}</span>
                    <span class="tieba-floor-time">{{ formatTime(c.createTime) }}</span>
                  </div>
                  <div class="tieba-floor-text" v-html="renderMd(c.content)"></div>
                  <div class="tieba-floor-acts">
                    <button class="tieba-act-btn" @click="startReply(c)">💬 回复</button>
                    <button class="tieba-act-btn tieba-like-btn" :class="{ liked: c._liked }" @click="toggleCommentLike(c)">
                      👍 <span v-if="c.likeCount">{{ c.likeCount }}</span><span v-else class="tieba-like-text">赞</span>
                    </button>
                  </div>

                  <!-- 回复框 -->
                  <div v-if="replyTarget?.id === c.id" class="tieba-reply-form">
                    <el-avatar :size="36" :src="userStore.avatar" class="tieba-form-avatar">{{ (userStore.account || '?')[0]?.toUpperCase() }}</el-avatar>
                    <div class="tieba-form-right">
                      <div class="tieba-img-previews" v-if="replyImages.length">
                        <div v-for="(img,i) in replyImages" :key="i" class="tieba-img-preview">
                          <img :src="img.url" /><button class="tieba-img-remove" @click="replyImages.splice(i,1);rebuildReplyText()">✕</button>
                        </div>
                      </div>
                      <el-input v-model="replyContent" type="textarea" :rows="3" :placeholder="'回复 @' + (c.username || 'TA')" maxlength="2000" resize="none" />
                      <div class="tieba-form-bottom">
                        <div class="tieba-form-tools">
                          <el-popover trigger="click" :width="320" placement="top-start">
                            <template #reference><button type="button" class="tieba-tool-btn" title="表情">😀</button></template>
                            <div class="emoji-grid"><span v-for="e in emojis" :key="e" class="emoji-item" @click="replyContent += e">{{ e }}</span></div>
                          </el-popover>
                        </div>
                        <div>
                          <el-button size="small" text @click="cancelReply">取消</el-button>
                          <el-button size="small" type="primary" :loading="replying" @click="submitComment(c)" :disabled="!replyContent.trim()">发表</el-button>
                        </div>
                      </div>
                    </div>
                  </div>

                  <!-- 楼中楼 -->
                  <div v-if="c._children && c._children.length" class="tieba-sub-list">
                    <template v-for="child in getVisibleChildren(c.id, c._children)" :key="child.id">
                      <div class="tieba-floor tieba-sub-floor">
                        <span class="tieba-floor-num"></span>
                        <div class="tieba-floor-inner">
                          <el-avatar :size="32" :src="child.avatar" class="tieba-floor-avatar">{{ (child.username || '?')[0]?.toUpperCase() }}</el-avatar>
                          <div class="tieba-floor-main">
                            <div class="tieba-floor-top">
                              <span class="tieba-floor-name">{{ child.username || '用户' + child.userId }}</span>
                              <span class="tieba-floor-time">{{ formatTime(child.createTime) }}</span>
                            </div>
                            <div class="tieba-floor-text">
                              <template v-if="child.replyToUsername">
                                <span class="sub-reply-label">回复</span>
                                <span class="sub-reply-target">@{{ child.replyToUsername }}</span>
                                <span>：</span>
                              </template>
                              <span v-html="renderMd(child.content)"></span>
                            </div>
                            <div class="tieba-floor-acts">
                              <button class="tieba-act-btn" @click="startReply(child)">💬 回复</button>
                              <button class="tieba-act-btn tieba-like-btn" :class="{ liked: child._liked }" @click="toggleCommentLike(child)">
                                👍 <span v-if="child.likeCount">{{ child.likeCount }}</span><span v-else class="tieba-like-text">赞</span>
                              </button>
                            </div>
                            <div v-if="replyTarget?.id === child.id" class="tieba-reply-form">
                              <el-avatar :size="36" :src="userStore.avatar" class="tieba-form-avatar">{{ (userStore.account || '?')[0]?.toUpperCase() }}</el-avatar>
                              <div class="tieba-form-right">
                                <div class="tieba-img-previews" v-if="replyImages.length">
                                  <div v-for="(img,i) in replyImages" :key="i" class="tieba-img-preview">
                                    <img :src="img.url" /><button class="tieba-img-remove" @click="replyImages.splice(i,1);rebuildReplyText()">✕</button>
                                  </div>
                                </div>
                                <el-input v-model="replyContent" type="textarea" :rows="3" :placeholder="'回复 @'+(child.username||'TA')" maxlength="2000" resize="none" />
                                <div class="tieba-form-bottom">
                                  <div class="tieba-form-tools">
                                    <el-popover trigger="click" :width="320" placement="top-start">
                                      <template #reference><button type="button" class="tieba-tool-btn">😀</button></template>
                                      <div class="emoji-grid"><span v-for="e in emojis" :key="e" class="emoji-item" @click="replyContent += e">{{ e }}</span></div>
                                    </el-popover>
                                    <el-popover trigger="click" :width="260" placement="top-start" @show="loadFriends">
                                      <template #reference><button type="button" class="tieba-tool-btn">@</button></template>
                                      <div>
                                        <el-input v-model="friendFilter" placeholder="搜索好友..." size="small" clearable />
                                        <div class="friend-list">
                                          <div v-for="f in filteredFriends" :key="f.userId" class="friend-item" @click="replyContent += '@' + f.username + ' '">
                                            <el-avatar :size="24" :src="f.avatar" /><span>{{ f.username }}</span>
                                          </div>
                                        </div>
                                      </div>
                                    </el-popover>
                                  </div>
                                  <div>
                                    <el-button size="small" text @click="cancelReply">取消</el-button>
                                    <el-button size="small" type="primary" :loading="replying" @click="submitComment(child)" :disabled="!replyContent.trim()">发表</el-button>
                                  </div>
                                </div>
                              </div>
                            </div>
                          </div>
                        </div>
                      </div>
                    </template>
                    <div v-if="c._children.length > 3 && !subExpand[c.id]" class="tieba-sub-more">
                      <button @click="toggleSubExpand(c.id)">展开剩余 {{ c._children.length - 3 }} 条回复</button>
                    </div>
                  </div>
                </div>
              </div>
            </div>
          </template>

          <div class="tieba-pager" v-if="commentTotal > commentSize">
            <el-pagination background v-model:current-page="commentPage" :page-size="commentSize" :total="commentTotal" layout="prev, pager, next" size="small" @current-change="loadComments" />
          </div>
        </div>
      </main>

      <!-- 右侧栏 -->
      <aside class="article-sidebar">
        <div class="sidebar-card author-card">
          <router-link :to="`/profile/${authorId}`" class="ac-avatar"><el-avatar :size="56" :src="authorAvatar">{{ (authorName || '?')[0] }}</el-avatar></router-link>
          <router-link :to="`/profile/${authorId}`" class="ac-name">{{ authorName }}</router-link>
          <el-button v-if="!isAuthor" size="small" :type="article.followed ? 'default' : 'primary'" round style="margin-top:8px" @click="handleFollow" :loading="following">{{ article.followed ? '已关注' : '+ 关注' }}</el-button>
          <div class="ac-stats"><div class="ac-stat"><strong>{{ authorStats.articleCount }}</strong><span>文章</span></div><div class="ac-stat"><strong>{{ authorStats.totalViews }}</strong><span>阅读</span></div><div class="ac-stat"><strong>{{ authorStats.totalLikes }}</strong><span>点赞</span></div></div>
        </div>
        <div class="sidebar-card" v-if="toc.length">
          <div class="sidebar-card-title">目录</div>
          <div class="toc-list"><a v-for="item in toc" :key="item.id" :class="['toc-link','toc-lv-'+item.level,{active:item.id===activeTocId}]" @click.prevent="scrollTo(item.id)">{{ item.text }}</a></div>
        </div>
        <div class="sidebar-card" v-if="authorArticles.length">
          <div class="sidebar-card-title">作者其他文章</div>
          <div class="related-list"><router-link v-for="a in authorArticles" :key="a.id" :to="`/article/${a.id}`" class="related-item">{{ a.title }}</router-link></div>
        </div>
      </aside>
    </div>

    <button class="back-to-top" :class="{ visible: showBackTop }" @click="scrollToTop">↑</button>
    <div class="image-overlay" v-if="previewVisible" @click="previewVisible = false"><img :src="previewSrc" class="overlay-img" @click.stop /></div>
    <div class="copy-toast" :class="{ show: copyToastVisible }">已复制</div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { ElMessage } from 'element-plus'
import MarkdownViewer from '@/components/MarkdownViewer.vue'
import { getArticle, fetchComments, createComment, toggleLike, toggleBookmark } from '@/api/article'
import { toggleFollow } from '@/api/follow'
import api from '@/api/index'
import DOMPurify from 'dompurify'
import { uploadFile } from '@/api/discussion'

const route = useRoute(); const router = useRouter(); const userStore = useUserStore()
const article = ref({}); const following = ref(false)
const comments = ref([]); const newComment = ref(''); const commenting = ref(false)
const commentPage = ref(1); const commentSize = ref(20); const commentTotal = ref(0)
// 子回复折叠
const subExpand = reactive({})  // key: parent comment id, value: boolean
function toggleSubExpand(parentId) { subExpand[parentId] = !subExpand[parentId] }
function getVisibleChildren(parentId, children) { if (!children) return []; return subExpand[parentId] ? children : children.slice(0, 3) }
const commentSort = ref('newest')
const replyTarget = ref(null); const replyContent = ref(''); const replying = ref(false)
const commentImages = ref([])  // {url, filename}
function rebuildCommentText() {
  const imgText = commentImages.value.map(img => `![image](${img.url})`).join('\n')
  // 保留已有文本，替换图片部分
  newComment.value = newComment.value.replace(/!\[image\]\([^)]+\)/g, '').trim()
  if (imgText) newComment.value = (newComment.value ? newComment.value + '\n' : '') + imgText
}
const tiebaFormRef = ref(null)
const commentFocused = ref(false)
function onCommentFocus() { commentFocused.value = true }
function onCommentBlur() {}
function onPageClick(e) {
  const el = tiebaFormRef.value
  const inPopover = e.target.closest('.el-popover,.el-popper,.el-overlay')
  // 主输入框
  if (el && commentFocused.value && !el.contains(e.target) && !inPopover) {
    commentFocused.value = false
  }
  // 回复框
  if (replyTarget.value) {
    const replyForm = document.querySelector('.tieba-reply-form')
    if (replyForm && !replyForm.contains(e.target) && !inPopover && !e.target.closest('.tieba-act-btn')) {
      cancelReply()
    }
  }
}

// 表情
const emojis = ['😀','😂','🤣','😊','😍','🤔','😎','😢','😡','👍','👎','🎉','❤️','🔥','⭐','💯','✅','❌','🤝','🙏','💪','👀','🚀','💡','📝','🎯','☕','🍺','🎵','📌']
function insertText(text) { newComment.value += text; if (!commentFocused.value) commentFocused.value = true }

// @好友
const friends = ref([]); const friendFilter = ref('')
const filteredFriends = computed(() => { if (!friendFilter.value) return friends.value.slice(0, 8); const kw = friendFilter.value.toLowerCase(); return friends.value.filter(f => (f.username || '').toLowerCase().includes(kw)).slice(0, 8) })
async function loadFriends() {
  if (!userStore.isLoggedIn) return; try { const res = await api.get('/follow/mutual'); friends.value = (res.data || res || []) } catch (e) { console.error('操作失败', e) }
}

// 评论图片上传
const commentImageInput = ref(null)
function triggerCommentImage() { commentImageInput.value?.click() }
async function onCommentImageUpload(e) {
  const file = e.target.files[0]; if (!file) return
  try {
    const res = await uploadFile(file)
    const data = res?.data || res
    if (data.success || data.url) {
      const url = data.url || data
      commentImages.value.push({ url, filename: data.filename || 'image' })
      rebuildCommentText()
      if (!commentFocused.value) commentFocused.value = true
    } else { ElMessage.error('上传失败') }
  } catch (e) { ElMessage.error('上传失败') }
  e.target.value = ''
}
const toc = ref([]); const activeTocId = ref('')
const authorStats = reactive({ articleCount: 0, totalViews: 0, totalLikes: 0 })
const authorArticles = ref([])

const isAuthor = computed(() => userStore.userId && String(userStore.userId) === String(authorId.value))
const authorId = computed(() => article.value.author?.userId || article.value.authorId || article.value.userId)
const authorName = computed(() => article.value.author?.username || article.value.authorName || '用户')
const authorAvatar = computed(() => article.value.author?.avatar || article.value.authorAvatar)
const categoryText = computed(() => { const c = article.value.category; if (!c) return article.value.categoryName; return c.parentName ? `${c.parentName} / ${c.name}` : c.name })
const tagList = computed(() => { const t = article.value.tags; if (!t) return []; return typeof t === 'string' ? t.split(',').filter(Boolean) : t })

const progressPercent = ref(0); const showBackTop = ref(false)
function onScroll() {
  const h = document.documentElement; const total = h.scrollHeight - h.clientHeight
  progressPercent.value = total > 0 ? Math.round((h.scrollTop / total) * 100) : 0
  showBackTop.value = h.scrollTop > 300
  document.querySelectorAll('.article-content pre:not(.has-copy)').forEach(pre => { pre.classList.add('has-copy'); const btn = document.createElement('button'); btn.className = 'copy-code-btn'; btn.textContent = '复制'; btn.onclick = (e) => { e.stopPropagation(); copyCode(pre, btn) }; pre.style.position = 'relative'; pre.appendChild(btn) })
}
function scrollToTop() { window.scrollTo({ top: 0, behavior: 'smooth' }) }
const copyToastVisible = ref(false)
function copyCode(pre, btn) { const code = pre.querySelector('code')?.textContent || pre.textContent || ''; navigator.clipboard.writeText(code).then(() => { btn.textContent = '已复制'; copyToastVisible.value = true; setTimeout(() => { if (btn) btn.textContent = '复制'; copyToastVisible.value = false }, 1500) }) }
function handleShare() { navigator.clipboard.writeText(location.href).then(() => ElMessage.success('链接已复制')) }
const previewVisible = ref(false); const previewSrc = ref('')
function previewImage(src) { previewSrc.value = src; previewVisible.value = true }

let tocObserver = null
function extractToc() {
  const hs = document.querySelectorAll('.article-content h1, .article-content h2, .article-content h3')
  toc.value = Array.from(hs).map((h, i) => { const id = 'toc-' + i; h.id = id; return { id, text: h.textContent || '', level: parseInt(h.tagName.charAt(1)) } })
  if (tocObserver) tocObserver.disconnect()
  tocObserver = new IntersectionObserver(entries => { for (const e of entries) { if (e.isIntersecting) { activeTocId.value = e.target.id; break } } }, { rootMargin: '-72px 0px -80% 0px' })
  hs.forEach(h => tocObserver.observe(h))
}
function scrollTo(id) { document.getElementById(id)?.scrollIntoView({ behavior: 'smooth', block: 'start' }) }

async function loadArticle() {
  try { article.value = await getArticle(route.params.id) || {} } catch (e) { ElMessage.error('文章不存在'); router.push('/articles'); return }
  comments.value = []; commentTotal.value = 0; loadComments(); loadAuthorData()
  // 重试提取目录直到内容渲染完成
  let attempts = 0
  const tryExtractToc = () => {
    nextTick(() => {
      extractToc()
      if (toc.value.length === 0 && attempts < 5) { attempts++; setTimeout(tryExtractToc, 300) }
    })
  }
  tryExtractToc()
}
onMounted(() => {
  window.addEventListener('scroll', onScroll, { passive: true })
  document.addEventListener('click', onPageClick)
  loadArticle()
})
watch(() => route.params.id, () => { if (route.params.id) loadArticle() })
onBeforeUnmount(() => { window.removeEventListener('scroll', onScroll); document.removeEventListener('click', onPageClick); if (tocObserver) tocObserver.disconnect() })

async function loadAuthorData() {
  if (!authorId.value) return
  try { const [stats, arts] = await Promise.allSettled([api.get('/article/author-stats', { params: { userId: authorId.value } }), api.get('/article/list', { params: { userId: authorId.value, size: 5 } })]); if (stats.status === 'fulfilled' && stats.value) Object.assign(authorStats, stats.value); if (arts.status === 'fulfilled' && arts.value?.articles) authorArticles.value = arts.value.articles.filter(a => a.id !== article.value.id).slice(0, 5) } catch (e) { console.error('操作失败', e) }
}
async function loadComments(page = commentPage.value, size = commentSize.value) {
  try { const res = await fetchComments(route.params.id, page, size); const all = res.comments || []; commentTotal.value = res.totalAll || res.total || 0; const byParent = {}; all.forEach(c => { const pid = c.parentId || 0; if (!byParent[pid]) byParent[pid] = []; byParent[pid].push(c) }); const top = byParent[0] || []; function flattenChildren(list) { const result = []; list.forEach(c => { result.push(c); if (byParent[c.id]) result.push(...flattenChildren(byParent[c.id])) }); return result }; top.forEach(p => { p._children = flattenChildren(byParent[p.id] || []) }); if (commentSort.value === 'hottest') top.sort((a, b) => (b._children?.length || 0) - (a._children?.length || 0)); comments.value = top; markCommentLikes(top) } catch (e) { console.error('操作失败', e) }
  commentPage.value = page; commentSize.value = size
}
function markCommentLikes(list) { list.forEach(c => { c._liked = localStorage.getItem('cmt-like-' + c.id) === '1'; if (c._children) markCommentLikes(c._children) }) }
async function submitComment(parent) { const content = parent ? replyContent.value.trim() : newComment.value.trim(); if (!content) return; if (parent) replying.value = true; else commenting.value = true; try { const body = { content }; if (parent) { body.parentId = parent.id; body.replyToUserId = parent.userId; body.replyToUsername = parent.username || ('用户' + parent.userId) }; await createComment(route.params.id, body); if (parent) { replyContent.value = ''; replyTarget.value = null } else newComment.value = ''; commentPage.value = 1; await loadComments(1, commentSize.value); ElMessage.success(parent ? '回复成功' : '评论成功') } catch (e) { console.error('操作失败', e) } finally { if (parent) replying.value = false; else commenting.value = false } }
function startReply(c) { if (replyTarget.value?.id === c.id) return cancelReply(); replyTarget.value = c; replyContent.value = ''; replyImages.value = [] }
function cancelReply() { replyTarget.value = null; replyImages.value = [] }
const replyImages = ref([])
const replyFileInput = ref(null)
function rebuildReplyText() {
  const imgText = replyImages.value.map(img => `![image](${img.url})`).join('\n')
  replyContent.value = replyContent.value.replace(/!\[image\]\([^)]+\)/g, '').trim()
  if (imgText) replyContent.value = (replyContent.value ? replyContent.value + '\n' : '') + imgText
}
function triggerReplyImage() { replyFileInput.value?.click() }
async function onReplyImageUpload(e) {
  const file = e.target.files[0]; if (!file) return
  try {
    const res = await uploadFile(file); const data = res?.data || res
    if (data.success || data.url) {
      replyImages.value.push({ url: data.url || data, filename: data.filename || 'image' })
      rebuildReplyText()
    } else { ElMessage.error('上传失败') }
  } catch (e) { ElMessage.error('上传失败') }
  e.target.value = ''
}
async function toggleCommentLike(c) { if (!userStore.isLoggedIn) { ElMessage.warning('请先登录'); return }; try { const res = await api.post(`/article/${route.params.id}/comments/${c.id}/like`); c._liked = res.liked; c.likeCount = res.likeCount; localStorage.setItem('cmt-like-' + c.id, res.liked ? '1' : '0') } catch (e) { console.error('操作失败', e) } }
async function handleLike() { if (!userStore.isLoggedIn) { ElMessage.warning('请先登录'); return }; try { const res = await toggleLike(route.params.id); article.value.liked = res.liked; article.value.likeCount = res.likeCount; loadAuthorData() } catch (e) { console.error('操作失败', e) } }
async function handleBookmark() { if (!userStore.isLoggedIn) { ElMessage.warning('请先登录'); return }; try { const res = await toggleBookmark(route.params.id); article.value.bookmarked = res.bookmarked; article.value.bookmarkCount = res.bookmarkCount; loadAuthorData() } catch (e) { console.error('操作失败', e) } }
async function handleFollow() { if (!userStore.isLoggedIn) { ElMessage.warning('请先登录'); return }; following.value = true; try { const res = await toggleFollow(article.value.userId); isFollowing.value = res.followed; loadAuthorData() } catch (e) { console.error('操作失败', e) } finally { following.value = false } }
function formatTime(t) { if (!t) return ''; const d = new Date(t), now = new Date(), diff = now - d; if (diff < 60000) return '刚刚'; if (diff < 3600000) return Math.floor(diff / 60000) + '分钟前'; if (diff < 86400000) return Math.floor(diff / 3600000) + '小时前'; if (diff < 604800000) return Math.floor(diff / 86400000) + '天前'; return d.toLocaleDateString('zh-CN') }

function renderMd(text) {
  if (!text) return ''
  let html = escapeHtml(text)
  html = html.replace(/!\[([^\]]*)\]\((\/[^\s)]+)\)/g, '<img src="$2" alt="$1" style="max-width:200px;max-height:150px;border-radius:4px;margin:4px 0" />')
  html = html.replace(/\[([^\]]+)\]\((\/[^\s)]+)\)/g, '<a href="$2" target="_blank" rel="noopener noreferrer">$1</a>')
  html = html.replace(/\n/g, '<br>')
  return DOMPurify.sanitize(html)
}
function renderInlineMd(text) {
  if (!text) return ''
  let html = escapeHtml(text)
  html = html.replace(/!\[([^\]]*)\]\((\/[^\s)]+)\)/g, '<img src="$2" alt="$1" style="max-width:120px;border-radius:2px;vertical-align:middle" />')
  return html
}
function escapeHtml(s) {
  return s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
}
</script>

<style scoped>
.article-page { background: var(--color-bg); min-height: 100vh; }
.progress-bar { position: fixed; top: 56px; left: 0; height: 3px; background: var(--color-accent); z-index: 100; transition: width .1s linear; }
.article-container { max-width: 1060px; margin: 0 auto; padding: 24px 40px 80px 60px; display: grid; grid-template-columns: 1fr 280px; gap: 32px; align-items: start; }
.article-main { min-width: 0; max-width: 760px; }
.article-main { min-width: 0; }
.article-title { font-size: 30px; font-weight: 800; line-height: 1.4; color: var(--color-text); margin: 0 0 16px; }
.article-meta-row { display: flex; align-items: center; gap: 10px; margin-bottom: 24px; font-size: 14px; color: var(--color-text-secondary); flex-wrap: wrap; }
.meta-author { display: flex; align-items: center; gap: 8px; text-decoration: none; color: var(--color-text); font-weight: 600; }
.meta-author:hover { color: var(--color-accent); }
.meta-divider { color: var(--color-border); }
.meta-category { color: var(--color-accent); margin-left: auto; }
.review-banner { margin: 0 0 16px; padding: 12px 18px; background: #fff7ed; border: 1px solid #fed7aa; border-radius: 8px; color: #c2410c; font-size: 14px; font-weight: 500; }
.article-summary { margin: 0 0 24px; padding: 14px 18px; background: var(--color-card); border-left: 3px solid var(--color-accent); color: var(--color-text-secondary); font-size: 14px; line-height: 1.7; border-radius: 0 4px 4px 0; }
.article-content { color: var(--color-text); font-size: 16px; line-height: 1.85; }
.article-content :deep(pre) { position: relative; }
.article-content :deep(.copy-code-btn) { position: absolute; top: 8px; right: 8px; background: rgba(255,255,255,.1); border: 1px solid rgba(255,255,255,.2); color: #ccc; padding: 4px 10px; border-radius: 4px; font-size: 12px; cursor: pointer; opacity: 0; transition: opacity .2s; }
.article-content :deep(pre:hover .copy-code-btn) { opacity: 1; }
.article-content :deep(.copy-code-btn:hover) { background: rgba(255,255,255,.2); color: #fff; }
.article-actions { display: flex; justify-content: space-between; align-items: center; margin-top: 24px; padding-top: 16px; border-top: 1px solid var(--color-border); }
.actions-left { display: flex; gap: 12px; }
.action-btn { border: none; background: none; padding: 6px 16px; border-radius: 20px; font-size: 14px; cursor: pointer; color: var(--color-text-secondary); transition: all .15s; }
.action-btn:hover { background: #e8ecf1; color: var(--color-accent); }
.action-btn.active { color: var(--color-accent); background: var(--color-accent-light); font-weight: 600; }
.article-tags { display: flex; gap: 8px; margin-top: 16px; flex-wrap: wrap; }

/* 系列导航 */
.series-nav { margin-top: 20px; padding: 16px; background: var(--color-card); border-radius: 6px; border: 1px solid var(--color-border); }
.series-nav-title { font-size: 14px; font-weight: 600; color: var(--color-text); margin-bottom: 12px; padding-bottom: 8px; border-bottom: 1px solid var(--color-border); }
.series-nav-links { display: flex; gap: 12px; }
.series-nav-link { flex: 1; display: flex; flex-direction: column; gap: 2px; padding: 10px 14px; border-radius: 6px; text-decoration: none; background: var(--color-bg); border: 1px solid var(--color-border); transition: all .15s; }
.series-nav-link:hover { border-color: var(--color-accent); background: var(--color-accent-light); }
.series-nav-arrow { font-size: 11px; color: var(--color-muted); }
.series-nav-text { font-size: 14px; color: var(--color-text); font-weight: 500; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.series-next { text-align: right; }

/* ========== 贴吧评论区 ========== */
.tieba-comments { margin-top: 16px; }

/* 发表区 */
.tieba-form { display: flex; align-items: flex-start; gap: 10px; padding: 12px 0; }
.tieba-form-avatar { flex-shrink: 0; }
.tieba-form-right { flex: 1; }
.tieba-form-right :deep(.el-textarea__inner) { border-radius: 20px; padding: 8px 16px; line-height: 1.5; min-height: 40px; background: var(--color-bg); border: 1px solid var(--color-border); transition: all .2s; }
.tieba-form.focused .tieba-form-right :deep(.el-textarea__inner) { border-radius: 8px; padding: 10px 14px; min-height: 80px; background: var(--color-card); }
.tieba-form-right :deep(.el-textarea__inner:focus) { border-color: var(--color-accent); }
.tieba-img-previews { display: flex; gap: 8px; flex-wrap: wrap; margin-bottom: 8px; }
.tieba-img-preview { position: relative; width: 56px; height: 56px; border-radius: 6px; overflow: hidden; border: 1px solid var(--color-border); }
.tieba-img-preview img { width: 100%; height: 100%; object-fit: cover; }
.tieba-img-remove { position: absolute; top: 2px; right: 2px; width: 20px; height: 20px; border: none; border-radius: 50%; background: rgba(0,0,0,.6); color: #fff; font-size: 12px; cursor: pointer; display: flex; align-items: center; justify-content: center; }
.tieba-form-bottom { display: flex; justify-content: space-between; align-items: center; margin-top: 8px; }
.tieba-form-tools { display: flex; gap: 2px; }
.tieba-tool-btn { border: none; background: none; font-size: 16px; cursor: pointer; padding: 4px 6px; border-radius: 4px; color: var(--color-muted); }
.tieba-tool-btn:hover { background: var(--color-bg); color: var(--color-text); }
.emoji-grid { display: grid; grid-template-columns: repeat(10, 1fr); gap: 4px; max-height: 200px; overflow-y: auto; }
.emoji-item { cursor: pointer; font-size: 20px; text-align: center; padding: 4px; border-radius: 4px; }
.emoji-item:hover { background: var(--color-accent-light); }
.friend-list { max-height: 200px; overflow-y: auto; margin-top: 8px; }
.friend-item { display: flex; align-items: center; gap: 8px; padding: 8px 12px; cursor: pointer; border-radius: 4px; font-size: 14px; }
.friend-item:hover { background: var(--color-accent-light); color: var(--color-accent); }
.friend-empty { text-align: center; padding: 16px; color: var(--color-muted); font-size: 13px; }
.tieba-login-bar { text-align: center; padding: 12px; background: var(--color-bg); border: 1px solid var(--color-border); font-size: 13px; color: var(--color-text-secondary); }
.tieba-login-bar a { color: var(--color-accent); }

/* 排序栏 */
.tieba-sort-bar b { color: var(--color-accent); }
.tieba-sort-bar button { border: none; background: none; cursor: pointer; color: var(--color-text-secondary); font-size: 13px; padding: 0 4px; }
.tieba-sort-bar button:hover,
.tieba-sort-bar button.active { color: var(--color-accent); }
.tieba-sort-sep { margin: 0 4px; color: var(--color-border); }
.tieba-empty { text-align: center; padding: 32px; color: var(--color-muted); font-size: 13px; }

/* 楼层 */
.tieba-floor { position: relative; padding: 12px 0; border-bottom: 1px solid #c0c6d0; }
.tieba-sort-bar { display: flex; justify-content: space-between; align-items: center; padding: 10px 0; font-size: 13px; color: var(--color-text-secondary); border-bottom: 1px solid #c0c6d0; margin-top: 4px; }
.tieba-floor-num { position: absolute; right: 0; top: 12px; font-size: 11px; color: var(--color-muted); }
.tieba-floor-inner { display: flex; gap: 10px; padding-right: 44px; }
.tieba-floor-avatar { flex-shrink: 0; }
.tieba-floor-main { flex: 1; min-width: 0; }
.tieba-floor-top { display: flex; align-items: center; gap: 6px; margin-bottom: 4px; }
.tieba-floor-name { font-size: 13px; font-weight: 600; color: var(--color-accent); }
.tieba-floor-time { font-size: 11px; color: var(--color-muted); margin-left: auto; }
.tieba-floor-text { font-size: 14px; line-height: 1.6; color: var(--color-text); word-break: break-word; margin-bottom: 4px; }
.tieba-floor-acts { display: flex; gap: 4px; }
.tieba-act-btn { border: none; background: none; font-size: 12px; cursor: pointer; color: var(--color-muted); padding: 3px 10px; border-radius: 14px; transition: all .15s; }
.tieba-act-btn:hover { background: #e8ecf1; color: var(--color-accent); }
.tieba-act-btn.liked { color: var(--color-accent); font-weight: 500; }

/* 回复框 — 和主输入框同款 */
.tieba-reply-form { display: flex; gap: 10px; padding: 14px; margin-top: 10px; background: var(--color-bg); border: 1px solid var(--color-border); border-radius: 8px; }
.tieba-reply-form .tieba-form-right { flex: 1; }
.tieba-reply-form :deep(.el-textarea__inner) { background: var(--color-card); border: 1px solid var(--color-border); border-radius: 8px; }

/* 楼中楼 */
/* 楼中楼 — 和父评论相同布局 */
.tieba-sub-list { margin-top: 4px; border-left: 3px solid var(--color-border); margin-left: 20px; padding-left: 16px; }
.tieba-sub-floor { padding: 8px 0; border-bottom: none; }
.tieba-sub-floor .tieba-floor-top { margin-bottom: 2px; }
.tieba-sub-floor .tieba-floor-text { font-size: 14px; margin-bottom: 2px; }
.sub-reply-label { color: var(--color-muted); font-size: 13px; }
.sub-reply-target { color: var(--color-accent); font-weight: 500; }
.tieba-sub-more { text-align: center; padding: 6px 0; }
.tieba-sub-more button { border: none; background: none; font-size: 12px; cursor: pointer; color: var(--color-accent); }
.tieba-pager { display: flex; justify-content: center; margin-top: 20px; }

/* 右侧栏 */
.article-sidebar { position: sticky; top: 72px; max-height: calc(100vh - 90px); overflow-y: auto; overscroll-behavior: contain; scrollbar-width: none; }
.article-sidebar::-webkit-scrollbar { display: none; }
.sidebar-card { background: var(--color-card); border-radius: 6px; padding: 20px; margin-bottom: 16px; box-shadow: var(--shadow-card); }
.sidebar-card-title { font-size: 14px; font-weight: 600; color: var(--color-text); margin-bottom: 12px; padding-bottom: 8px; border-bottom: 1px solid var(--color-border); }
.author-card { text-align: center; }
.ac-name { display: block; margin-top: 10px; font-size: 15px; font-weight: 600; color: var(--color-text); text-decoration: none; }
.ac-name:hover { color: var(--color-accent); }
.ac-avatar { display: inline-block; }
.ac-stats { display: flex; justify-content: space-around; margin-top: 16px; padding-top: 16px; border-top: 1px solid var(--color-border); }
.ac-stat strong { display: block; font-size: 16px; color: var(--color-text); }
.ac-stat span { font-size: 12px; color: var(--color-muted); }
.toc-list { max-height: 340px; overflow-y: auto; scrollbar-width: none; }
.toc-list::-webkit-scrollbar { display: none; }
.toc-link { display: block; padding: 5px 10px; font-size: 13px; color: var(--color-text-secondary); text-decoration: none; border-radius: 4px; border-left: 2px solid transparent; transition: all .15s; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.toc-link:hover { color: var(--color-accent); background: var(--color-accent-light); }
.toc-link.active { color: var(--color-accent); font-weight: 600; border-left-color: var(--color-accent); background: var(--color-accent-light); }
.toc-lv-2 { padding-left: 22px; }
.toc-lv-3 { padding-left: 34px; }
.related-item { display: block; padding: 6px 0; font-size: 13px; color: var(--color-text-secondary); text-decoration: none; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.related-item:hover { color: var(--color-accent); }

.back-to-top { position: fixed; right: 24px; bottom: 24px; width: 44px; height: 44px; border-radius: 50%; border: 1px solid var(--color-border); background: var(--color-card); color: var(--color-text-secondary); font-size: 20px; cursor: pointer; box-shadow: var(--shadow-card); opacity: 0; transform: translateY(12px); transition: all .3s; pointer-events: none; z-index: 50; }
.back-to-top.visible { opacity: 1; transform: translateY(0); pointer-events: auto; }
.back-to-top:hover { border-color: var(--color-accent); color: var(--color-accent); }
.image-overlay { position: fixed; inset: 0; background: rgba(0,0,0,.8); z-index: 200; display: flex; align-items: center; justify-content: center; cursor: zoom-out; }
.overlay-img { max-width: 90vw; max-height: 90vh; cursor: default; border-radius: 4px; }
.copy-toast { position: fixed; top: 50%; left: 50%; transform: translate(-50%,-50%); background: rgba(0,0,0,.8); color: #fff; padding: 8px 20px; border-radius: 6px; font-size: 14px; z-index: 300; opacity: 0; pointer-events: none; transition: opacity .3s; }
.copy-toast.show { opacity: 1; }

@media (max-width: 1024px) { .article-container { grid-template-columns: 1fr; } .article-sidebar { display: none; } }
@media (max-width: 768px) { .article-title { font-size: 22px; } .article-container { padding: 16px; } }
</style>
<style>
.article-sidebar::-webkit-scrollbar,
.toc-list::-webkit-scrollbar { display: none !important; width: 0 !important; height: 0 !important; }
.article-sidebar,
.toc-list { -ms-overflow-style: none; scrollbar-width: none; }
</style>
