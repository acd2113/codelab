<template>
  <div class="page-container" v-loading="loading">
    <div class="detail-layout">
      <section class="detail-left">
        <div class="card" v-if="post.id">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px">
            <el-button link @click="$router.back()">← 返回</el-button>
            <div class="post-actions" v-if="isAuthor">
              <el-button size="small" @click="startEdit">编辑</el-button>
              <el-button size="small" type="danger" @click="handleDeletePost">删除</el-button>
            </div>
            <el-dropdown v-if="userStore.isLoggedIn && !isAuthor" style="margin-left:8px">
              <el-button link size="small"><el-icon><MoreFilled /></el-icon></el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item @click="handleReport('POST', post.id)">举报</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </div>
          <div v-if="editing">
            <el-input v-model="editForm.title" placeholder="标题" style="margin-bottom:12px" />
            <MarkdownEditor v-model="editForm.content" />
            <el-select v-model="editForm.type" style="width:150px;margin-bottom:12px">
              <el-option label="综合讨论" value="GENERAL" /><el-option label="求助" value="QUESTION" /><el-option label="题解分享" value="SHARE" /><el-option label="题解" value="SOLUTION" />
            </el-select>
            <div><el-button @click="editing=false">取消</el-button><el-button type="primary" @click="handleSaveEdit" :loading="saving">保存</el-button></div>
          </div>
          <template v-else>
            <div class="post-header">
              <span class="post-type-tag" :class="post.type">{{ typeLabel(post.type) }}</span>
              <h1 class="post-title">{{ post.title }}</h1>
              <div class="post-meta">
                <el-avatar :size="20" :src="post.avatar">{{ (post.username || '?')[0]?.toUpperCase() }}</el-avatar>
                <router-link :to="`/profile/${post.userId}`">{{ post.username || '用户'+post.userId }}</router-link>
                <span>{{ formatTime(post.createTime) }}</span>
                <span class="post-vote-btn" :class="{ active: post.userVote === 'UP' }" @click="handleVotePost('UP')" title="赞">👍 {{ post.likeCount || 0 }}</span>
                <span class="post-vote-btn" :class="{ active: post.userVote === 'DOWN' }" @click="handleVotePost('DOWN')" title="踩">👎 {{ post.downCount || 0 }}</span>
                <span>💬 {{ post.commentCount || 0 }}</span>
                <span class="post-links" v-if="post.contestId || post.problemId">
                  <router-link v-if="post.contestId" :to="`/contest/${post.contestId}`" class="post-link-tag contest">
                    {{ post.contestName || '比赛#'+post.contestId }}
                  </router-link>
                  <router-link v-if="post.problemId" :to="`/problem/${post.problemId}`" class="post-link-tag">
                    {{ post.problemName || '题目#'+post.problemId }}
                  </router-link>
                </span>
              </div>
            </div>
            <div class="post-content"><MarkdownViewer :text="post.content" /></div>
          </template>
        </div>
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
                    <span>共 <b>{{ totalComments }}</b> 条评论</span>
                    <span>
                      <button :class="{ active: commentSort === 'newest' }" @click="commentSort='newest';fetchComments()">最新</button>
                      <span class="tieba-sort-sep">|</span>
                      <button :class="{ active: commentSort === 'hottest' }" @click="commentSort='hottest';fetchComments()">最热</button>
                    </span>
                  </div>
        
                  <div v-if="comments.length === 0" class="tieba-empty">暂无评论，抢个沙发吧</div>
        
                  <!-- 楼层列表 -->
                  <template v-for="(c, idx) in comments" :key="c.id">
                    <div class="tieba-floor">
                      <span class="tieba-floor-num">{{ (commentPage - 1) * commentPageSize + idx + 1 }}楼</span>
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
                            <button class="tieba-act-btn tieba-like-btn" :class="{ liked: c.userVote === 'UP' }" @click="handleVoteComment(c, 'UP')">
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
                                  <el-button size="small" type="primary" :loading="replying" @click="submitComment(replyTarget)" :disabled="!replyContent.trim()">发表</el-button>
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
        
                  <div class="tieba-pager" v-if="commentTotal > commentPageSize">
                    <el-pagination background v-model:current-page="commentPage" :page-size="commentPageSize" :total="commentTotal" layout="prev, pager, next" size="small" @current-change="fetchComments" />
                  </div>
                </div>
      </section>
      <aside class="detail-right">
        <div class="card side-card">
          <div class="side-card-label">作者</div>
          <div class="author-avatar">
            <el-avatar :size="56" :src="post.avatar">
              {{ (post.username || '?')[0]?.toUpperCase() }}
            </el-avatar>
          </div>
          <p class="author-name">{{ post.username || '用户'+post.userId }}</p>
          <p class="author-sub" v-if="post.createTime">加入于 {{ new Date(post.createTime).toLocaleDateString('zh-CN') }}</p>
          <router-link :to="`/profile/${post.userId}`" class="author-link">查看主页 →</router-link>
        </div>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { getPost, updatePost, deletePost, votePost, listComments, createComment, deleteComment, voteComment, uploadFile } from '@/api/discussion'
import api from '@/api/index'
import { submitReport } from '@/api/report'
import MarkdownViewer from '@/components/MarkdownViewer.vue'
import MarkdownEditor from '@/components/MarkdownEditor.vue'
import DOMPurify from 'dompurify'
import { ElMessage, ElMessageBox } from 'element-plus'
import { MoreFilled } from '@element-plus/icons-vue'

const route = useRoute(); const router = useRouter(); const userStore = useUserStore()
const post = ref({}); const comments = ref([]); const totalComments = ref(0); const loading = ref(true)
const commentPage = ref(1); const commentPageSize = 10; const commentTotal = ref(0)
const newComment = ref(''); const commenting = ref(false); const commentFocused = ref(false)
const commentImages = ref([]); const commentImageInput = ref(null)
const commentSort = ref('newest')
const replyTarget = ref(null)
const replyContent = ref('')
const replying = ref(false)
const replyImages = ref([])
const editing = ref(false); const saving = ref(false)
const editForm = ref({ title: '', content: '', type: '' })

const emojis = ['😀','😂','🤣','😊','😍','🤔','😎','🥰','😭','😤','👍','👎','❤️','🔥','🎉','✨','💯','🙏','💪','🤝','👀','💡','📌','⚠️','✅','❌','⭐','🚀','🎯','💻']
const friends = ref([])
const friendFilter = ref('')
const filteredFriends = computed(() => { const kw = friendFilter.value.toLowerCase(); return friends.value.filter(f => (f.username||'').toLowerCase().includes(kw)).slice(0, 8) })

const isAuthor = computed(() => Number(userStore.userId) === post.value.userId)

function typeLabel(t) { return { GENERAL: '综合', QUESTION: '求助', SHARE: '题解', SOLUTION: '题解' }[t] || t }
function formatTime(t) { if (!t) return ''; const d = new Date(t), n = new Date(), diff = n - d; if (diff < 6e4) return '刚刚'; if (diff < 36e5) return Math.floor(diff/6e4)+'分钟前'; if (diff < 864e5) return Math.floor(diff/36e5)+'小时前'; if (diff < 6048e5) return Math.floor(diff/864e5)+'天前'; return d.toLocaleDateString('zh-CN') }

async function handleVotePost(voteType) {
  if (!userStore.isLoggedIn) { ElMessage.warning('请先登录'); return }
  try {
    const r = await votePost(post.value.id, voteType)
    post.value.likeCount = r.upCount
    post.value.downCount = r.downCount
    post.value.userVote = r.userVote
    post.value.liked = r.liked
  } catch (e) { console.error('投票帖子失败:', e) }
}
async function handleVoteComment(c, voteType) {
  if (!userStore.isLoggedIn) { ElMessage.warning('请先登录'); return }
  try {
    const r = await voteComment(c.id, voteType)
    c.likeCount = r.upCount
    c.downCount = r.downCount
    c.userVote = r.userVote
    c.liked = r.liked
  } catch (e) { console.error('投票评论失败:', e) }
}
function startReply(c) { if (replyTarget.value?.id === c.id) return cancelReply(); replyTarget.value = c; replyContent.value = ''; replyImages.value = [] }
function cancelReply() { replyTarget.value = null; replyImages.value = [] }
const subExpand = reactive({})
function toggleSubExpand(parentId) { subExpand[parentId] = !subExpand[parentId] }
function getVisibleChildren(parentId, children) { if (!children) return []; return subExpand[parentId] ? children : children.slice(0, 3) }
function onCommentFocus() { commentFocused.value = true }
function onCommentBlur() {}
function onPageClick(e) {
  const el = document.querySelector('.tieba-form')
  const inPopover = e.target.closest('.el-popover,.el-popper,.el-overlay')
  if (el && commentFocused.value && !el.contains(e.target) && !inPopover) commentFocused.value = false
  if (replyTarget.value) {
    const rf = document.querySelector('.tieba-reply-form')
    if (rf && !rf.contains(e.target) && !inPopover && !e.target.closest('.tieba-act-btn')) cancelReply()
  }
}
function insertText(text) { newComment.value += text; commentFocused.value = true }
async function loadFriends() { if (!userStore.isLoggedIn) return; try { const res = await api.get('/follow/mutual'); friends.value = (res.data || res || []) } catch (e) {} }
function triggerCommentImage() { commentImageInput.value?.click() }
async function onCommentImageUpload(e) {
  const file = e.target.files?.[0]; if (!file) return
  try {
    const res = await uploadFile(file)
    const url = res?.data?.url || res?.url || ''
    if (url) { commentImages.value.push({ url }); rebuildCommentText(); commentFocused.value = true }
    else ElMessage.error('上传失败')
  } catch (e) { ElMessage.error('上传失败') }
  e.target.value = ''
}
function rebuildCommentText() {
  const imgText = commentImages.value.map(img => `![image](${img.url})`).join('\n')
  newComment.value = newComment.value.replace(/!\[image\]\([^)]+\)/g, '').trim()
  if (imgText) newComment.value = (newComment.value ? newComment.value + '\n' : '') + imgText
}
function rebuildReplyText() {
  const imgText = replyImages.value.map(img => `![image](${img.url})`).join('\n')
  replyContent.value = replyContent.value.replace(/!\[image\]\([^)]+\)/g, '').trim()
  if (imgText) replyContent.value = (replyContent.value ? replyContent.value + '\n' : '') + imgText
}
async function submitComment(parent) {
  // Vue template ref unwrap: parent might be a Ref or raw object
  const p = parent?.value ?? parent
  const content = p ? replyContent.value.trim() : newComment.value.trim()
  if (!content) return
  if (p) replying.value = true; else commenting.value = true
  try {
    const body = { postId: post.value.id, userId: Number(userStore.userId), content }
    if (p) { body.parentId = p.id; body.replyToUserId = p.userId; body.replyToUsername = p.username || ('用户' + p.userId) }
    await createComment(body)
    if (p) { replyContent.value = ''; replyTarget.value = null; replyImages.value = [] }
    else { newComment.value = ''; commentImages.value = []; commentFocused.value = false }
    commentPage.value = 1
    await fetchComments()
    ElMessage.success(p ? '回复成功' : '评论成功')
  } catch (e) { console.error('评论失败:', e); ElMessage.error('评论失败') }
  finally { if (p) replying.value = false; else commenting.value = false }
}

function renderMd(text) {
  if (!text) return ''
  let h = text.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
  h = h.replace(/!\[([^\]]*)\]\(([^\s)]+)\)/g, '<img src="$2" alt="$1" style="max-width:200px;max-height:150px;border-radius:4px;margin:4px 0" />')
  h = h.replace(/\[([^\]]+)\]\(([^\s)]+)\)/g, '<a href="$2" target="_blank" rel="noopener noreferrer">$1</a>')
  h = h.replace(/\n/g, '<br>')
  return DOMPurify.sanitize(h)
}
async function handleDeleteComment(c) {
  try { await ElMessageBox.confirm('删除这条评论？','确认',{type:'warning'}); await deleteComment(c.id); ElMessage.success('已删除'); commentPage.value = 1; fetchComments() } catch (e) { console.error('删除评论失败:', e) }
}
function startEdit() { editForm.value = { title: post.value.title, content: post.value.content, type: post.value.type }; editing.value = true }
async function handleSaveEdit() {
  saving.value = true
  try {
    await updatePost(post.value.id, { ...editForm.value, userId: Number(userStore.userId) })
    post.value.title = editForm.value.title; post.value.content = editForm.value.content; post.value.type = editForm.value.type
    editing.value = false; ElMessage.success('已保存')
  } catch (e) { ElMessage.error('保存失败') }
  saving.value = false
}
async function handleDeletePost() {
  try {
    await ElMessageBox.confirm('确定删除？','确认',{type:'warning'})
    await deletePost(post.value.id)
    ElMessage.success('已删除'); router.push('/discussion')
  } catch (e) { console.error('删除帖子失败:', e) }
}
async function handleReport(targetType, targetId) {
  try {
    const { value } = await ElMessageBox.prompt('请描述举报原因', '举报', { inputType: 'textarea', inputPlaceholder: '请描述问题...' })
    if (value) {
      await submitReport({
        targetType,
        targetId,
        reason: value,
      })
      ElMessage.success('举报已提交')
    }
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') ElMessage.error('举报失败，可能已举报过')
  }
}
async function fetchComments() {
  try {
    const data = await listComments(post.value.id, commentPage.value, commentPageSize)
    const all = data.comments || []
    const backendTotal = data.total || 0
    // 按 parentId 分组构建树（子评论放 _children）
    const byParent = {}
    all.forEach(c => { const pid = c.parentId || 0; if (!byParent[pid]) byParent[pid] = []; byParent[pid].push(c) })
    const top = byParent[0] || []
    function flattenChildren(list) { const result = []; list.forEach(c => { result.push(c); if (byParent[c.id]) result.push(...flattenChildren(byParent[c.id])) }); return result }
    top.forEach(p => { p._children = flattenChildren(byParent[p.id] || []) })
    if (commentSort.value === 'hottest') top.sort((a, b) => ((b._children?.length || 0) - (a._children?.length || 0)))
    comments.value = top
    // totalAll = 全部评论数（父+子），total = 父评论数（分页用）
    totalComments.value = data.totalAll || backendTotal
    commentTotal.value = backendTotal
  } catch (e) { console.error('加载评论失败:', e) }
}

function handleCommentPageChange(page) {
  commentPage.value = page
  fetchComments()
}

onMounted(async () => {
  document.addEventListener('click', onPageClick)
  try {
    post.value = await getPost(route.params.id)
    await fetchComments()
  } catch (e) { ElMessage.error('加载失败') }
  loading.value = false
})
onBeforeUnmount(() => { document.removeEventListener('click', onPageClick) })
</script>

<style scoped>
.detail-layout { display: grid; grid-template-columns: 1fr 240px; gap: var(--spacing-gap); }
.detail-left, .detail-right { min-width: 0; }
.post-header { margin-bottom: 16px; padding-bottom: 16px; border-bottom: 1px solid var(--color-border); }
.post-title { font-size: 22px; font-weight: 700; margin: 8px 0 10px; color: var(--color-text); line-height: 1.3; }
.post-type-tag {
  display: inline-block; font-size: 11px; font-weight: 600; letter-spacing: 1px;
  padding: 3px 10px; border-radius: 4px;
  background: var(--color-bg); color: var(--color-muted);
}
.post-type-tag.QUESTION { background: #fef3c7; color: #b45309; }
.post-type-tag.SHARE { background: #d1fae5; color: #065f46; }
.post-type-tag.SOLUTION { background: #dbeafe; color: #1e40af; }
.post-type-tag.GENERAL { background: var(--color-bg); color: var(--color-muted); }
.post-meta { display: flex; gap: 12px; font-family: var(--font-ui); font-size: 13px; color: var(--color-muted); align-items: center; flex-wrap: wrap; }
.post-meta a { color: var(--color-accent); }
.post-vote-btn { cursor: pointer; user-select: none; font-size: 13px; margin-right: 8px; }
.post-vote-btn.active { color: var(--color-accent); font-weight: 600; }
.post-links { display: inline-flex; gap: 4px; margin-left: auto; }
.post-content { line-height: 1.8; margin-top: 20px; }
.post-actions { display: flex; gap: 8px; }
.comment-item { display: flex; gap: 12px; padding: 14px 0; border-bottom: 1px solid var(--color-border); }
.comment-avatar { flex-shrink: 0; }
.comment-main { flex: 1; min-width: 0; }
.comment-header { font-size: 13px; margin-bottom: 4px; color: var(--color-muted); }
.comment-name { font-weight: 500; color: var(--color-text); }
.reply-arrow { color: var(--color-muted); font-size: 14px; margin: 0 6px; }
.comment-actions { display: flex; align-items: center; gap: 6px; margin-top: 6px; }
.comment-time { color: var(--color-muted); font-size: 12px; }
.comment-body { margin: 0 0 2px; line-height: 1.6; font-size: 14px; color: var(--color-text); }
.reply-target {
  display: flex; align-items: center; justify-content: space-between;
  font-size: 13px; color: var(--color-accent); margin-bottom: 6px;
  background: var(--color-accent-light); padding: 6px 10px; border-radius: 6px;
}
.comment-vote-btn { font-size: 12px; color: var(--color-muted); cursor: pointer; margin-right: 6px; }
.comment-vote-btn.active { color: var(--color-accent); font-weight: 600; }
.side-card { padding: 16px; position: relative; }
.side-card + .side-card { margin-top: var(--spacing-gap); }
.side-card-label { position: absolute; top: 8px; left: 12px; font-size: 10px; font-weight: 700; color: var(--color-muted); text-transform: uppercase; letter-spacing: 1px; }
.author-avatar { text-align: center; margin-bottom: 12px; margin-top: 8px; }
.author-name { font-size: 15px; font-weight: 600; color: var(--color-text); margin: 0 0 4px; text-align: center; }
.author-sub { font-size: 12px; color: var(--color-muted); margin: 0 0 12px; text-align: center; }
.author-link { font-size: 13px; color: var(--color-accent); text-decoration: none; display: block; text-align: center; }
.author-link:hover { text-decoration: underline; }
.post-link-tag { font-size: 11px; padding: 2px 8px; border-radius: 4px; margin-left: 6px; text-decoration: none; color: var(--color-text-secondary); background: var(--color-bg); }
.post-link-tag:hover { color: var(--color-accent); background: var(--color-accent-light); }
.post-link-tag.contest:hover { color: #7c3aed; background: #ede9fe; }

/* ====== 贴吧评论区样式 ====== */
.tieba-card h3 { margin: 0 0 16px; font-size: 16px; }
.tieba-form { display: flex; gap: 12px; margin-bottom: 16px; padding: 12px; border-radius: 8px; background: transparent; transition: background .2s; }
.tieba-form.focused { background: transparent; }
.tieba-form-avatar { flex-shrink: 0; }
.tieba-form-right { flex: 1; min-width: 0; }
.tieba-form-right :deep(.el-textarea__inner) { background: transparent; border: none; box-shadow: none; padding: 4px 0; resize: none; }
.tieba-form-bottom { display: flex; justify-content: space-between; align-items: center; margin-top: 8px; }
.tieba-form-tools { display: flex; gap: 4px; }
.tieba-form-btns { display: flex; gap: 8px; }
.tieba-tool-btn { border: none; background: none; font-size: 18px; cursor: pointer; padding: 4px 8px; border-radius: 4px; color: var(--color-text-secondary); }
.tieba-tool-btn:hover { background: var(--color-bg); color: var(--color-accent); }
.emoji-grid { display: flex; flex-wrap: wrap; gap: 4px; max-height: 200px; overflow-y: auto; }
.emoji-item { font-size: 20px; cursor: pointer; padding: 4px; border-radius: 4px; }
.emoji-item:hover { background: var(--color-bg); }
.tieba-img-previews { display: flex; gap: 8px; flex-wrap: wrap; margin-bottom: 8px; }
.tieba-img-preview { position: relative; width: 80px; height: 80px; border-radius: 6px; overflow: hidden; }
.tieba-img-preview img { width: 100%; height: 100%; object-fit: cover; }
.tieba-img-remove { position: absolute; top: 2px; right: 2px; background: rgba(0,0,0,.6); color: #fff; border: none; border-radius: 50%; width: 18px; height: 18px; font-size: 12px; cursor: pointer; }
.tieba-login-bar { text-align: center; padding: 16px; color: var(--color-muted); }
.tieba-sort-bar { display: flex; justify-content: space-between; font-size: 13px; color: var(--color-muted); padding: 8px 0; border-bottom: 1px solid var(--color-border); margin-bottom: 12px; }
.tieba-sort-bar button { border: none; background: none; color: var(--color-muted); cursor: pointer; font-size: 13px; padding: 2px 6px; }
.tieba-sort-bar button.active { color: var(--color-accent); font-weight: 600; }
.tieba-sort-sep { margin: 0 6px; color: var(--color-border); }
.tieba-empty { text-align: center; padding: 40px 20px; color: var(--color-muted); font-size: 14px; }
.tieba-floor { display: flex; gap: 12px; padding: 16px 0; border-bottom: 1px solid var(--color-border); }
.tieba-floor-num { flex-shrink: 0; width: 48px; text-align: center; font-size: 12px; color: var(--color-muted); padding-top: 4px; }
.tieba-floor-inner { flex: 1; display: flex; gap: 12px; min-width: 0; }
.tieba-floor-avatar { flex-shrink: 0; }
.tieba-floor-main { flex: 1; min-width: 0; }
.tieba-floor-top { display: flex; justify-content: space-between; margin-bottom: 4px; }
.tieba-floor-name { font-weight: 600; font-size: 14px; color: var(--color-text); }
.tieba-floor-time { font-size: 12px; color: var(--color-muted); }
.tieba-floor-text { font-size: 14px; line-height: 1.7; color: var(--color-text); word-break: break-word; }
.tieba-floor-acts { display: flex; gap: 8px; margin-top: 8px; align-items: center; }
.tieba-act-btn { border: none; background: none; font-size: 13px; color: var(--color-muted); cursor: pointer; padding: 2px 8px; border-radius: 4px; }
.tieba-act-btn:hover { background: var(--color-bg); color: var(--color-accent); }
.tieba-like-btn.liked { color: var(--color-accent); font-weight: 600; }
.tieba-like-text { font-size: 12px; }
.tieba-reply-form { display: flex; gap: 8px; margin-top: 12px; padding: 10px; background: var(--color-bg-2, #f9fafb); border-radius: 8px; }
.tieba-pager { display: flex; justify-content: center; margin-top: 16px; }

.emoji-grid { display: grid; grid-template-columns: repeat(10, 1fr); gap: 4px; max-height: 200px; overflow-y: auto; }
.emoji-item { font-size: 20px; cursor: pointer; padding: 4px; border-radius: 4px; text-align: center; }
.emoji-item:hover { background: var(--color-accent-light); }

/* ========== 贴吧评论区 ========== */
.tieba-comments { margin-top: 16px; }

/* 发表区 */
.tieba-form { display: flex; align-items: flex-start; gap: 10px; padding: 12px 0; }
.tieba-form-avatar { flex-shrink: 0; }
.tieba-form-right { flex: 1; }
.tieba-form-right :deep(.el-textarea__inner) { border-radius: 20px; padding: 8px 16px; line-height: 1.5; min-height: 40px; background: #fff; border: 1px solid var(--color-border); transition: all .2s; }
.tieba-form.focused .tieba-form-right :deep(.el-textarea__inner) { border-radius: 8px; padding: 10px 14px; min-height: 80px; background: #fff; }
.tieba-form-right :deep(.el-textarea__inner:focus) { border-color: var(--color-accent); }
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


</style>
