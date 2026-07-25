<template>
  <div class="page-container">
    <div class="list-header">
      <h1>消息中心</h1>
    </div>

    <div class="msg-layout" v-if="userStore.isLoggedIn">
      <aside class="msg-sidebar">
        <!-- 好友列表 -->
        <div class="msg-tab" :class="{ active: activeTab === 'FRIENDS' }" @click="switchTab('FRIENDS')">
          <span class="msg-tab-icon">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
          </span>
          <span class="msg-tab-label">好友列表</span>
        </div>
        <!-- 通知消息 -->
        <div class="msg-tab" :class="{ active: activeTab === 'NOTIFICATION' }" @click="switchTab('NOTIFICATION')">
          <span class="msg-tab-icon">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/></svg>
          </span>
          <span class="msg-tab-label">通知消息</span>
          <span v-if="notifUnread > 0" class="msg-tab-badge">{{ notifUnread }}</span>
        </div>
        <!-- 系统消息 -->
        <div class="msg-tab" :class="{ active: activeTab === 'SYSTEM' }" @click="switchTab('SYSTEM')">
          <span class="msg-tab-icon">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>
          </span>
          <span class="msg-tab-label">系统消息</span>
          <span v-if="systemUnread > 0" class="msg-tab-badge">{{ systemUnread }}</span>
        </div>

        <div v-if="conversations.length > 0" class="sidebar-divider"></div>

        <!-- 会话列表 -->
        <div v-if="convLoading" style="padding:8px">
          <div class="loading-placeholder"></div>
        </div>
        <div
          v-for="c in conversations"
          :key="'chat_'+c.userId"
          class="conv-item"
          :class="{ active: activeTab === 'chat_'+c.userId, unread: !c.isRead }"
          @click="switchTab('chat_'+c.userId)"
          @contextmenu.prevent="showCtxMenu($event, c)"
        >
          <div class="conv-avatar-wrap">
            <el-avatar :size="40" :src="c.avatar">{{ (c.username || '?')[0]?.toUpperCase() }}</el-avatar>
            <span v-if="!c.isRead" class="conv-dot"></span>
          </div>
          <div class="conv-info">
            <div class="conv-top">
              <strong>{{ c.username }}</strong>
              <span class="conv-time">{{ formatTimeShort(c.lastTime) }}</span>
            </div>
            <p class="conv-preview">{{ c.lastContent || '暂无消息' }}</p>
          </div>
        </div>

        <!-- 右键菜单 -->
        <div v-if="ctxVisible" class="ctx-menu" :style="{ top: ctxY+'px', left: ctxX+'px' }">
          <div class="ctx-item danger" @click="handleDeleteConv">删除会话</div>
          <div class="ctx-item" @click="ctxVisible = false">取消</div>
        </div>
        <div v-if="ctxVisible" class="ctx-backdrop" @click="ctxVisible = false"></div>

        <!-- 消息右键菜单 -->
        <div v-if="msgMenuVisible" class="ctx-menu" :style="{ top: msgMenuY+'px', left: msgMenuX+'px' }">
          <div class="ctx-item" @click="handleRecallMsg">撤回</div>
          <div class="ctx-item danger" @click="handleDeleteMsg">删除</div>
          <div class="ctx-item" @click="msgMenuVisible = false">取消</div>
        </div>
        <div v-if="msgMenuVisible" class="ctx-backdrop" @click="msgMenuVisible = false"></div>
      </aside>

      <section class="msg-content">
        <!-- 好友列表 -->
        <div class="card" v-if="activeTab === 'FRIENDS'">
          <h3 style="margin:0 0 16px">好友列表</h3>
          <div v-if="friendsLoading" class="loading-list">
            <div class="loading-placeholder"></div>
          </div>
          <div v-else-if="friendsList.length === 0" class="empty-state"><p>还没有好友，去关注一些用户吧</p></div>
          <div v-else v-for="u in friendsList" :key="u.userId" class="friend-row" @click="$router.push(`/profile/${u.userId}`)">
            <el-avatar :size="44" :src="u.avatar">{{ (u.username || '?')[0]?.toUpperCase() }}</el-avatar>
            <div class="friend-info">
              <strong>{{ u.username }}</strong>
              <span class="friend-meta">互相关注 · {{ formatTime(u.createTime) }}</span>
            </div>
            <el-button size="small" @click.stop="handleUnfriend(u.userId)" class="friend-action">取消关注</el-button>
          </div>
        </div>

        <!-- 聊天窗口 -->
        <template v-if="isChatTab">
        <div class="card chat-window">
          <div class="chat-header">
            <el-avatar :size="36" :src="currentChatUser?.avatar" @click="$router.push(`/profile/${currentChatUserId}`)" style="cursor:pointer">
              {{ (currentChatUser?.username || '?')[0]?.toUpperCase() }}
            </el-avatar>
            <strong @click="$router.push(`/profile/${currentChatUserId}`)" style="cursor:pointer">{{ currentChatUser?.username || '用户' }}</strong>
            <div v-if="searchMatches.length > 0" class="search-nav">
              <span>{{ searchIdx + 1 }}/{{ searchMatches.length }}</span>
              <button @click="prevMatch" title="上一个">▲</button>
              <button @click="nextMatch" title="下一个">▼</button>
              <button @click="clearSearch" title="关闭">✕</button>
            </div>
          </div>
          <div class="chat-messages" ref="msgContainer">
            <div v-if="msgLoading" style="text-align:center;padding:24px;color:var(--color-muted)">加载中...</div>
            <div v-else-if="chatMessages.length === 0" class="chat-empty">发送第一条消息打个招呼吧</div>
            <template v-else>
              <div v-for="(m, i) in chatMessages" :key="m.id" :class="{ 'search-highlight': searchMatches[searchIdx] === i }">
                <div v-if="showDateSep(i)" class="chat-date-sep"><span>{{ formatDate(chatMessages[i].createTime) }}</span></div>
                <div v-if="showTimeSep(i)" class="chat-time-sep"><span>{{ formatTimeShort(m.createTime) }}</span></div>
                <div v-if="!isMine(m)" class="chat-msg-wrap">
                  <div class="chat-msg">
                    <el-avatar :size="36" :src="currentChatUser?.avatar" class="chat-msg-avatar">
                      {{ (currentChatUser?.username || '?')[0]?.toUpperCase() }}
                    </el-avatar>
                    <div class="chat-bubble other" @contextmenu.prevent="showMsgMenu($event, m)">
                      <div v-if="m.replyTo" class="quote-block">{{ m.replyTo }}</div>
                      <template v-for="(p, j) in renderContent(m.content)" :key="j">
                        <div v-if="p.quote" class="quote-block">{{ p.quote }}</div>
                        <router-link v-else-if="p.link" :to="p.link" class="chat-link">{{ p.label }}</router-link>
                        <pre v-else-if="p.code" class="code-block" v-html="p.html"></pre>
                        <span v-else-if="p.recalled" class="recalled-text">{{ p.text }}</span>
                        <span v-else>{{ p.text }}</span>
                      </template>
                    </div>
                    <button class="msg-reply-btn" @click="replyTo = { id: m.id, username: currentChatUser?.username, content: m.content }" title="回复">↩</button>
                  </div>
                  <div v-if="showTimeSep(i)" class="chat-time-sep"><span>{{ formatTimeShort(m.createTime) }}</span></div>
                </div>
                <div v-else class="chat-msg-wrap mine-wrap">
                  <div class="chat-msg mine">
                    <button class="msg-reply-btn" @click="replyTo = { id: m.id, username: userStore.account, content: m.content }" title="回复">↩</button>
                    <div class="chat-bubble mine" @contextmenu.prevent="showMsgMenu($event, m)">
                      <template v-for="(p, j) in renderContent(m.content)" :key="j">
                        <div v-if="p.quote" class="quote-block">{{ p.quote }}</div>
                        <router-link v-else-if="p.link" :to="p.link" class="chat-link">{{ p.label }}</router-link>
                        <pre v-else-if="p.code" class="code-block" v-html="p.html"></pre>
                        <span v-else-if="p.recalled" class="recalled-text">{{ p.text }}</span>
                        <span v-else>{{ p.text }}</span>
                      </template>
                    </div>
                    <el-avatar :size="36" :src="userStore.avatar" class="chat-msg-avatar">
                      {{ (userStore.account || '?')[0]?.toUpperCase() }}
                    </el-avatar>
                  </div>
                  <div v-if="isLastRead(i)" class="read-mark-line">已读</div>
                </div>
              </div>
            </template>
          </div>
          <div v-if="typing" class="typing-indicator">对方正在输入...</div>
          <div v-if="replyTo" class="reply-bar">
            <div class="reply-bar-content">回复 {{ replyTo.username }}: {{ replyTo.content?.substring(0, 50) }}</div>
            <button @click="replyTo = null" class="reply-bar-close">✕</button>
          </div>
          <div class="chat-input-area">
            <div style="flex:1;position:relative">
              <div v-if="mdMode" class="chat-md-wrap" @keyup="onKeyUp">
                <MarkdownEditor v-model="inputText" :rows="3" placeholder="Markdown 模式 · /输入指令" />
              </div>
              <el-input
                v-else
                v-model="inputText"
                type="textarea"
                :rows="2"
                placeholder="普通模式 · /输入指令"
                @keyup="onKeyUp"
                class="chat-textarea"
              />
              <div v-if="showCmds" ref="cmdDropdownRef" class="cmd-dropdown">
                <template v-if="cmdMode === 'problem'">
                  <div v-if="cmdLoading" style="padding:8px;text-align:center;color:var(--color-muted);font-size:13px">搜索中...</div>
                  <div v-else-if="allProblems.length===0" style="padding:8px;text-align:center;color:var(--color-muted);font-size:13px">无匹配题目</div>
                  <div v-for="(p, i) in allProblems" :key="p.id" class="cmd-item" :class="{ sel: i === cmdIdx }" @mousedown.prevent="selectProblem(p)">
                    <span class="cmd-name">#{{ p.id }}</span>
                    <span>{{ p.title }}</span>
                  </div>
                </template>
                <template v-else-if="cmdMode === 'contest'">
                  <div v-if="cmdLoading" style="padding:8px;text-align:center;color:var(--color-muted);font-size:13px">搜索中...</div>
                  <div v-else-if="allContests.length===0" style="padding:8px;text-align:center;color:var(--color-muted);font-size:13px">无匹配比赛</div>
                  <div v-for="(c, i) in allContests" :key="c.id" class="cmd-item" :class="{ sel: i === cmdIdx }" @mousedown.prevent="selectContest(c)">
                    <span class="cmd-name">#{{ c.id }}</span>
                    <span>{{ c.title }}</span>
                  </div>
                </template>
                <template v-else>
                  <div v-for="(c, i) in filteredCmds" :key="c.cmd" class="cmd-item" :class="{ sel: i === cmdIdx }" @mousedown.prevent="runCmd(c)">
                    <span class="cmd-name">{{ c.cmd }}</span>
                    <span class="cmd-desc">{{ c.desc }}</span>
                  </div>
                </template>
              </div>
            </div>
            <el-popover placement="top" :width="280" trigger="click" popper-class="emoji-pop">
              <template #reference>
                <el-button circle class="emoji-btn">😀</el-button>
              </template>
              <div class="emoji-grid">
                <button v-for="e in emojis" :key="e" class="emoji-item" @click="insertEmoji(e)">{{ e }}</button>
              </div>
            </el-popover>
            <el-button type="primary" @click="handleChatSend" :loading="sending" class="send-btn">发送</el-button>
          </div>
        </div>

        <!-- 代码弹窗 -->
        <el-dialog v-model="showCodeDialog" title="发送代码块" width="480px">
          <el-select v-model="codeLang" placeholder="语言" style="margin-bottom:8px">
            <el-option label="Java" value="java" /><el-option label="C++" value="cpp" />
            <el-option label="Python" value="python" /><el-option label="JavaScript" value="javascript" />
            <el-option label="SQL" value="sql" /><el-option label="其他" value="" />
          </el-select>
          <el-input v-model="codeText" type="textarea" :rows="10" placeholder="粘贴代码..." />
          <template #footer>
            <el-button @click="showCodeDialog = false">取消</el-button>
            <el-button type="primary" @click="sendCode">发送</el-button>
          </template>
        </el-dialog>
        </template>

        <!-- 通知/系统消息列表 -->
        <div class="card" v-if="activeTab !== 'FRIENDS' && !isChatTab">
          <div class="msg-list-header">
            <h3 style="margin:0">{{ activeTab === 'NOTIFICATION' ? '通知消息' : '系统消息' }}</h3>
            <el-button v-if="(activeTab==='NOTIFICATION'&&notifUnread>0)||(activeTab==='SYSTEM'&&systemUnread>0)" size="small" @click="handleMarkAll" :loading="markingAll">全部已读</el-button>
          </div>
          <div v-if="loading" class="loading-list">
            <div class="loading-placeholder"></div>
          </div>
          <div v-else-if="messages.length === 0" class="empty-state"><p>{{ activeTab==='NOTIFICATION'?'暂无通知消息':'暂无系统消息' }}</p></div>
          <div v-else>
            <div v-for="m in messages" :key="m.id" class="msg-row" :class="{ unread: !m.isRead }" @click="handleClick(m)">
              <span class="msg-dot" v-if="!m.isRead"></span>
              <div class="msg-info">
                <div class="msg-headline">
                  <strong v-if="m.senderUsername">{{ m.senderUsername }}</strong>
                  <strong v-else-if="m.category==='SYSTEM'" class="system-label">系统</strong>
                  <span class="msg-type">{{ typeLabel(m) }}</span>
                  <span class="msg-time">{{ formatTime(m.createTime) }}</span>
                </div>
                <p class="msg-body-text" v-if="m.content">{{ m.content }}</p>
              </div>
            </div>
          </div>
        </div>

        <div class="pagination-bar" v-if="totalPages > 1 && !isChatTab && activeTab !== 'FRIENDS'">
          <el-pagination background layout="prev, pager, next" :total="total" :page-size="10" v-model:current-page="page" @current-change="fetchData" />
        </div>
      </section>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { fetchMessages, markRead, markAllRead, getConversations, getConversation, sendMessage, deleteMessage } from '@/api/message'
import hljs from 'highlight.js/lib/core'
import java from 'highlight.js/lib/languages/java'
import cpp from 'highlight.js/lib/languages/cpp'
import python from 'highlight.js/lib/languages/python'
import javascript from 'highlight.js/lib/languages/javascript'
import sql from 'highlight.js/lib/languages/sql'
hljs.registerLanguage('java', java)
hljs.registerLanguage('cpp', cpp)
hljs.registerLanguage('python', python)
hljs.registerLanguage('javascript', javascript)
hljs.registerLanguage('sql', sql)
import { getFollowing, getFollowers, toggleFollow } from '@/api/follow'
import { useWebSocket } from '@/composables/useWebSocket'
let wsSub = null
import { useUserStore } from '@/stores/user'
import { ElMessage } from 'element-plus'
import { Promotion } from '@element-plus/icons-vue'
import api from '@/api/index'
import DOMPurify from 'dompurify'
import MarkdownEditor from '@/components/MarkdownEditor.vue'
import { listProblems } from '@/api/problem'
import { listContests } from '@/api/contest'

const userStore = useUserStore()
const route = useRoute(); const router = useRouter()
const myId = computed(() => Number(userStore.userId))

const loading = ref(false); const markingAll = ref(false)
const page = ref(1); const total = ref(0); const totalPages = ref(0)
const messages = ref([])
const activeTab = ref(route.query.tab || 'NOTIFICATION')
const notifUnread = ref(0); const systemUnread = ref(0)

const friendsList = ref([]); const friendsLoading = ref(false)

const conversations = ref([]); const convLoading = ref(false)
const chatMessages = ref([]); const msgLoading = ref(false)
const inputText = ref(''); const sending = ref(false); const mdMode = ref(false)

const searchQuery = ref('')
const searchMatches = ref([])
const searchIdx = ref(-1)

const showCodeDialog = ref(false)
const codeLang = ref('java')
const codeText = ref('')

const replyTo = ref(null)
let typingTimer = null
const typing = ref(false)

const msgMenuVisible = ref(false)
const msgMenuX = ref(0); const msgMenuY = ref(0)
const msgMenuTarget = ref(null)

const emojis = ['😀','😂','🤣','😍','🤩','😎','🥳','😭','😡','👍','👎','🎉','🔥','❤️','💯','✅','❌','⭐','🚀','💡','🤔','🙏','👋','💪','🍕','☕','🎵','📚','💻','🐛']
const msgContainer = ref(null)

const isChatTab = computed(() => activeTab.value.startsWith('chat_'))
const currentChatUserId = computed(() => isChatTab.value ? Number(activeTab.value.replace('chat_', '')) : null)
const currentChatUser = computed(() => conversations.value.find(c => c.userId === currentChatUserId.value))

const ctxVisible = ref(false); const ctxX = ref(0); const ctxY = ref(0); const ctxTarget = ref(null)

function typeLabel(m) {
  if (m.category === 'SYSTEM') return m.type === 'SYSTEM_ANNOUNCE' ? '系统公告' : '系统消息'
  return { REPLY: '回复了你', LIKE: '赞了你', MENTION: '提到了你', PRIVATE_MSG: '私信' }[m.type] || m.type
}
function formatTime(t) { return t ? new Date(t).toLocaleString('zh-CN') : '' }
function formatTimeShort(t) {
  if (!t) return ''
  const d = new Date(t), now = new Date()
  if (d.toDateString() === now.toDateString()) return d.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
  const diff = now - d
  if (diff < 86400000) return '昨天'
  if (diff < 604800000) return `${Math.floor(diff / 86400000)}天前`
  return `${d.getMonth()+1}/${d.getDate()}`
}
function isMine(m) { return Number(m.senderUserId) === myId.value }
function showTimeSep(i) {
  if (i === 0) return true
  const prev = new Date(chatMessages.value[i-1].createTime)
  const cur = new Date(chatMessages.value[i].createTime)
  return cur - prev > 300000 || prev.toDateString() !== cur.toDateString()
}
function showDateSep(i) {
  if (i === 0) return false
  return new Date(chatMessages.value[i-1].createTime).toDateString() !== new Date(chatMessages.value[i].createTime).toDateString()
}
function formatDate(t) {
  const d = new Date(t), now = new Date()
  if (d.toDateString() === now.toDateString()) return '今天'
  const y = new Date(now); y.setDate(y.getDate() - 1)
  if (d.toDateString() === y.toDateString()) return '昨天'
  return `${d.getFullYear()}年${d.getMonth()+1}月${d.getDate()}日`
}

function showCtxMenu(e, conv) { ctxX.value = e.clientX; ctxY.value = e.clientY; ctxTarget.value = conv; ctxVisible.value = true }
function handleDeleteConv() {
  if (ctxTarget.value) {
    conversations.value = conversations.value.filter(c => c.userId !== ctxTarget.value.userId)
    if (activeTab.value === 'chat_' + ctxTarget.value.userId) activeTab.value = 'NOTIFICATION'
  }
  ctxVisible.value = false
}

// --- Friends ---
async function fetchFriendsData() {
  friendsLoading.value = true
  try {
    const following = await getFollowing(userStore.userId) || []
    const followers = await getFollowers(userStore.userId) || []
    const followerIds = new Set(followers.map(f => f.userId))
    friendsList.value = following.filter(f => followerIds.has(f.userId))
  } catch (e) { console.error('加载好友列表失败:', e) }
  friendsLoading.value = false
}
async function handleUnfriend(id) {
  try { await toggleFollow(id); ElMessage.success('已取消关注'); await fetchFriendsData() } catch (e) { console.error('取消关注失败:', e) }
}

// --- Chat ---
async function fetchConversations() {
  convLoading.value = true
  try { const resp = await getConversations(); conversations.value = resp?.conversations || resp || [] } catch (e) { console.error('加载会话列表失败:', e) }
  convLoading.value = false
}
async function loadChatMessages() {
  if (!currentChatUserId.value) return
  msgLoading.value = true
  try {
    const resp = await getConversation(currentChatUserId.value)
    chatMessages.value = resp?.messages || resp || []
    for (const m of chatMessages.value) {
      if (!m.isRead && Number(m.recipientUserId) === myId.value) {
        await markRead(m.id); m.isRead = true
      }
    }
    const conv = conversations.value.find(c => c.userId === currentChatUserId.value)
    if (conv) conv.isRead = true
  } catch (e) { console.error('加载聊天消息失败:', e) }
  msgLoading.value = false
  await nextTick(); scrollBottom()
}
async function handleChatSend() {
  if (showCmds.value && cmdIdx.value >= 0) return // let onKeyDown handle Enter
  const text = inputText.value.trim()
  if (!text || !currentChatUserId.value) return
  if (text === '/md') { mdMode.value = true; inputText.value = ''; return }
  if (text === '/txt') { mdMode.value = false; inputText.value = ''; return }
  if (text.startsWith('/search ')) { doSearch(); return }
  sending.value = true
  try {
    const content = replyTo.value
      ? `[quote]${replyTo.value.username}: ${replyTo.value.content?.substring(0, 100)}[/quote]${text}`
      : text
    await sendMessage(currentChatUserId.value, content)
    inputText.value = ''; replyTo.value = null
    await loadChatMessages()
  } catch (e) { console.error('发送消息失败:', e) }
  sending.value = false
}
function scrollBottom() { if (msgContainer.value) msgContainer.value.scrollTop = msgContainer.value.scrollHeight }

function isLastRead(i) {
  if (!isMine(chatMessages.value[i])) return false
  if (i < chatMessages.value.length - 1 && isMine(chatMessages.value[i+1])) return false
  return chatMessages.value[i].isRead
}
function insertEmoji(e) { inputText.value += e; focusInput() }
async function sendCode() {
  if (!codeText.value.trim() || !currentChatUserId.value) return
  const lang = codeLang.value || ''
  const content = lang ? '```' + lang + '\n' + codeText.value + '\n```' : '```\n' + codeText.value + '\n```'
  sending.value = true
  try { await sendMessage(currentChatUserId.value, content); codeText.value = ''; showCodeDialog.value = false; await loadChatMessages() } catch (e) { console.error('发送代码失败:', e) }
  sending.value = false
}

function doSearch() {
  const q = inputText.value.replace(/^\/search\s*/, '').trim()
  if (!q) return
  searchQuery.value = q
  searchMatches.value = []
  chatMessages.value.forEach((m, i) => {
    if (m.content && m.content.includes(q)) searchMatches.value.push(i)
  })
  searchIdx.value = searchMatches.value.length > 0 ? 0 : -1
  inputText.value = ''
  if (searchIdx.value >= 0) scrollToMatch()
}
function prevMatch() {
  if (!searchMatches.value.length) return
  searchIdx.value = searchIdx.value <= 0 ? searchMatches.value.length - 1 : searchIdx.value - 1
  scrollToMatch()
}
function nextMatch() {
  if (!searchMatches.value.length) return
  searchIdx.value = searchIdx.value >= searchMatches.value.length - 1 ? 0 : searchIdx.value + 1
  scrollToMatch()
}
function clearSearch() { searchMatches.value = []; searchIdx.value = -1; searchQuery.value = '' }
function scrollToMatch() {
  if (searchIdx.value < 0) return
  const idx = searchMatches.value[searchIdx.value]
  const el = msgContainer.value?.children[idx]
  if (el) el.scrollIntoView({ block: 'center' })
}

function focusInput() {
  const el = document.querySelector('.chat-input-area textarea, .chat-input-area .md-textarea')
  if (el) el.focus()
}

// --- / 指令下拉 ---
const cmds = [
  { cmd: '/md', desc: '切换 Markdown 模式', action() { mdMode.value = true; inputText.value = ''; showCmds.value = false; cmdIdx.value = -1; nextTick(() => focusInput()) } },
  { cmd: '/txt', desc: '切换普通文本模式', action() { mdMode.value = false; inputText.value = ''; showCmds.value = false; cmdIdx.value = -1; nextTick(() => focusInput()) } },
  { cmd: '/problem', desc: '搜索并插入题目', action() { inputText.value = '/problem '; cmdMode.value = 'problem'; cmdIdx.value = -1; showCmds.value = true; searchProblems('') } },
  { cmd: '/contest', desc: '搜索并插入比赛', action() { inputText.value = '/contest '; cmdMode.value = 'contest'; cmdIdx.value = -1; showCmds.value = true; searchContests('') } },
  { cmd: '/search', desc: '搜索聊天记录', action() { inputText.value = '/search '; showCmds.value = false; cmdIdx.value = -1 } },
  { cmd: '/code', desc: '发送代码块', action() { showCodeDialog.value = true; showCmds.value = false } },
]
const showCmds = ref(false)
const cmdMode = ref('') // '' | 'problem' | 'contest'
const cmdLoading = ref(false)
const allProblems = ref([])
const allContests = ref([])

const filteredCmds = computed(() => {
  const t = inputText.value
  if (!t.startsWith('/')) return []
  if (t.startsWith('/problem ')) return [] // handled separately
  return cmds.filter(c => c.cmd.includes(t))
})

function onKeyUp() {
  const t = inputText.value
  if (!t.startsWith('/')) { cmdIdx.value = -1; showCmds.value = false; return }
  const wasHidden = !showCmds.value
  showCmds.value = true
  if (wasHidden) nextTick(() => { if (cmdDropdownRef.value) cmdDropdownRef.value.scrollTop = cmdDropdownRef.value.scrollHeight })
  if (t.startsWith('/problem ')) {
    cmdMode.value = 'problem'
    showCmds.value = true
    searchProblems(t.substring(9).trim())
  } else if (t.startsWith('/contest ')) {
    cmdMode.value = 'contest'
    showCmds.value = true
    searchContests(t.substring(9).trim())
  } else {
    cmdMode.value = ''
  }
}

let problemTimer = null
async function searchProblems(query) {
  cmdLoading.value = true
  try {
    let list = await listProblems() || []
    if (query) {
      const kw = query.toLowerCase()
      list = list.filter(p => String(p.id).includes(kw) || (p.title || '').toLowerCase().includes(kw))
    }
    allProblems.value = list
  } catch (e) { console.error('搜索题目失败:', e); allProblems.value = [] }
  cmdLoading.value = false
}

function selectProblem(p) {
  const t = inputText.value
  const idx = t.indexOf('/problem')
  inputText.value = t.substring(0, idx) + `[题目:${p.id}:${p.title}] `
  showCmds.value = false; cmdMode.value = ''
  nextTick(() => focusInput())
}
function selectContest(c) {
  const t = inputText.value
  const idx = t.indexOf('/contest')
  inputText.value = t.substring(0, idx) + `[比赛:${c.id}:${c.title}] `
  showCmds.value = false; cmdMode.value = ''
  nextTick(() => focusInput())
}

let contestTimer = null
async function searchContests(query) {
  cmdLoading.value = true
  try {
    let list = await listContests() || []
    if (query) {
      const kw = query.toLowerCase()
      list = list.filter(c => String(c.id).includes(kw) || (c.title || '').toLowerCase().includes(kw))
    }
    allContests.value = list
  } catch (e) { console.error('搜索比赛失败:', e); allContests.value = [] }
  cmdLoading.value = false
}
function runCmd(c) { c.action() }

const cmdIdx = ref(-1)
const cmdDropdownRef = ref(null)

function scrollCmdToView() {
  nextTick(() => {
    const container = cmdDropdownRef.value
    const el = container?.querySelector('.cmd-item.sel')
    if (!container || !el) return
    const cTop = container.scrollTop, cH = container.clientHeight
    const eTop = el.offsetTop, eH = el.offsetHeight
    if (eTop < cTop) container.scrollTop = eTop
    else if (eTop + eH > cTop + cH) container.scrollTop = eTop + eH - cH
  })
}

function renderContent(text) {
  if (text === '消息已撤回') return [{ text: '消息已撤回', recalled: true }]
  const parts = []; let last = 0
  // Parse [quote]...[/quote]
  const qRe = /\[quote\]([\s\S]*?)\[\/quote\]/g
  let qm = qRe.exec(text)
  if (qm) { parts.push({ quote: qm[1] }); last = qRe.lastIndex }
  // Parse ```code``` blocks
  const codeRe = /```(\w*)\n?([\s\S]*?)```/g
  let cm
  while ((cm = codeRe.exec(text)) !== null) {
    if (cm.index > last) pushLinkParts(parts, text.slice(last, cm.index))
    parts.push({ code: cm[2], lang: cm[1] || '', html: highlightCode(cm[2], cm[1]) })
    last = codeRe.lastIndex
  }
  if (last < text.length) pushLinkParts(parts, text.slice(last))
  return parts
}
function showMsgMenu(e, m) { msgMenuX.value = e.clientX; msgMenuY.value = e.clientY; msgMenuTarget.value = m; msgMenuVisible.value = true }
async function handleRecallMsg() {
  const m = msgMenuTarget.value; if (!m) return
  const mins = (Date.now() - new Date(m.createTime).getTime()) / 60000
  if (mins > 2) { ElMessage.warning('超过2分钟无法撤回'); msgMenuVisible.value = false; return }
  try { await deleteMessage(m.id); msgMenuVisible.value = false; await loadChatMessages() } catch (e) { console.error('撤回消息失败:', e) }
}
async function handleDeleteMsg() {
  const m = msgMenuTarget.value; if (!m) return
  try { await deleteMessage(m.id); msgMenuVisible.value = false; await loadChatMessages() } catch (e) { console.error('删除消息失败:', e) }
}

function highlightCode(code, lang) {
  if (lang && hljs.getLanguage(lang)) {
    try { return DOMPurify.sanitize(hljs.highlight(code, { language: lang }).value) } catch (e) { console.error('代码高亮失败:', e) }
  }
  try { return DOMPurify.sanitize(hljs.highlightAuto(code).value) } catch (e) { console.error('代码高亮失败:', e) }
  return code
}

function pushLinkParts(parts, txt) {
  let last = 0
  const re = /\[(题目|比赛):(\d+):([^\]]+)\]/g
  let m
  while ((m = re.exec(txt)) !== null) {
    if (m.index > last) parts.push({ text: txt.slice(last, m.index) })
    parts.push({ link: m[1] === '题目' ? `/problem/${m[2]}` : `/contest/${m[2]}`, label: m[1] + ': ' + m[3] })
    last = re.lastIndex
  }
  if (last < txt.length) parts.push({ text: txt.slice(last) })
}
async function ensureConversation(userId) {
  if (!userId) return
  if (!conversations.value.find(c => c.userId === Number(userId))) {
    try {
      const u = await api.get(`/profile/${userId}`)
      conversations.value.unshift({ userId: Number(userId), username: u.account, avatar: u.avatar, lastContent: '', lastTime: null, isRead: true })
    } catch (e) { console.error('创建会话失败:', e) }
  }
}

// --- Data ---
async function fetchData() {
  if (!userStore.isLoggedIn) { router.push('/login'); return }
  if (activeTab.value === 'FRIENDS') { await fetchFriendsData(); return }
  if (isChatTab.value) { loadChatMessages(); return }
  loading.value = true
  try {
	const res = await fetchMessages(activeTab.value, page.value, 10)
    messages.value = res.messages || []
    total.value = res.total || 0; totalPages.value = res.pages || 0
    notifUnread.value = res.notifUnread || 0; systemUnread.value = res.systemUnread || 0
  } catch (e) { console.error('加载消息失败:', e) }
  finally { loading.value = false }
}
function switchTab(key) { activeTab.value = key; page.value = 1; fetchData() }
async function handleClick(m) {
  try {
    if (!m.isRead) { await markRead(m.id); m.isRead = true; if (m.category==='NOTIFICATION') notifUnread.value = Math.max(0,notifUnread.value-1); if (m.category==='SYSTEM') systemUnread.value = Math.max(0,systemUnread.value-1) }
    if (m.postId) router.push(`/discussion/${m.postId}`)
  } catch (e) { console.error('处理消息点击失败:', e) }
}
async function handleMarkAll() {
  markingAll.value = true
  try { await markAllRead(activeTab.value); messages.value.forEach(m => m.isRead = true); if (activeTab.value==='NOTIFICATION') notifUnread.value=0; if (activeTab.value==='SYSTEM') systemUnread.value=0 } catch (e) { console.error('标记全部已读失败:', e) }
  finally { markingAll.value = false }
}

function onNativeKeydown(e) {
  // Search mode: arrows navigate matches
  if (searchMatches.value.length > 0 && (e.key === 'ArrowUp' || e.key === 'ArrowDown')) {
    e.preventDefault()
    if (e.key === 'ArrowUp') prevMatch()
    else nextMatch()
    return
  }
  if (!isChatTab.value) return
  // Enter: dropdown select or send
  if (e.key === 'Enter' && !e.shiftKey) {
    e.preventDefault()
    if (showCmds.value && cmdIdx.value >= 0) {
      let items; if (cmdMode.value === 'problem') items = allProblems.value; else if (cmdMode.value === 'contest') items = allContests.value; else items = filteredCmds.value
      if (items.length) {
        if (cmdMode.value === 'problem') selectProblem(items[cmdIdx.value])
        else if (cmdMode.value === 'contest') selectContest(items[cmdIdx.value])
        else runCmd(items[cmdIdx.value])
        return
      }
    }
    handleChatSend()
    return
  }
  if (!showCmds.value) return
  let items; if (cmdMode.value === 'problem') items = allProblems.value; else if (cmdMode.value === 'contest') items = allContests.value; else items = filteredCmds.value
  if (!items.length) return
  if (e.key === 'ArrowUp') {
    e.preventDefault()
    if (cmdIdx.value < 0) { cmdIdx.value = items.length - 1 }
    else if (cmdIdx.value <= 0) { cmdIdx.value = items.length - 1 }
    else { cmdIdx.value = cmdIdx.value - 1 }
  } else if (e.key === 'ArrowDown') {
    e.preventDefault()
    if (cmdIdx.value < 0) { cmdIdx.value = items.length - 1 }
    else if (cmdIdx.value >= items.length - 1) { cmdIdx.value = 0 }
    else { cmdIdx.value = cmdIdx.value + 1 }
  } else if (e.key === 'Escape') {
    e.preventDefault(); cmdIdx.value = -1; showCmds.value = false
  }
  if (cmdIdx.value >= 0) scrollCmdToView()
}

onMounted(async () => {
  document.addEventListener('keydown', onNativeKeydown)
  await fetchConversations()
  const withId = route.query.with
  if (withId) { await ensureConversation(withId); activeTab.value = 'chat_' + withId }
  fetchData()
  // WebSocket 监听：收到新消息自动刷新列表
  const { subscribeNotification } = useWebSocket()
  wsSub = subscribeNotification(Number(userStore.userId), () => { fetchData() })
})
onUnmounted(() => {
  document.removeEventListener('keydown', onNativeKeydown)
  if (typingTimer) clearTimeout(typingTimer)
  if (wsSub) { wsSub.unsubscribe(); wsSub = null }
})
</script>

<style scoped>
.list-header { margin-bottom: 20px; }
.list-header h1 { font-size: 22px; font-weight: 700; color: var(--color-text); }
.msg-layout { display: grid; grid-template-columns: 220px 1fr; gap: 16px; min-height: 60vh; }
.msg-sidebar {
  background: var(--color-card); border: 1px solid var(--color-border);
  border-radius: 12px; padding: 6px; display: flex; flex-direction: column; gap: 2px;
  overflow-y: auto; height: calc(100vh - 170px);
}
.msg-tab {
  display: flex; align-items: center; gap: 10px; padding: 10px 12px;
  border-radius: 8px; cursor: pointer; transition: all 180ms ease;
  font-size: 13px; color: var(--color-text-secondary); user-select: none;
}
.msg-tab:hover { background: var(--color-bg); color: var(--color-text); }
.msg-tab.active { background: var(--color-accent-light); color: var(--color-accent); font-weight: 600; }
.msg-tab-icon { flex-shrink: 0; display: flex; align-items: center; opacity: 0.7; }
.msg-tab.active .msg-tab-icon { opacity: 1; }
.msg-tab-label { flex: 1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.msg-tab-badge {
  background: var(--color-accent); color: #fff; font-size: 10px; font-weight: 700;
  min-width: 18px; height: 18px; border-radius: 9px;
  display: flex; align-items: center; justify-content: center; padding: 0 5px;
}
.sidebar-divider { border-top: 1px solid var(--color-border); margin: 6px 8px; }
.conv-item {
  display: flex; align-items: center; gap: 10px; padding: 8px 10px;
  border-radius: 8px; cursor: pointer; transition: background 180ms ease; position: relative;
}
.conv-item:hover { background: var(--color-bg); }
.conv-item.active { background: var(--color-accent-light); }
.conv-avatar-wrap { position: relative; flex-shrink: 0; }
.conv-dot {
  position: absolute; top: -2px; right: -2px;
  width: 10px; height: 10px; border-radius: 50%;
  background: var(--color-accent); border: 2px solid var(--color-card);
}
.conv-info { flex: 1; min-width: 0; }
.conv-top { display: flex; justify-content: space-between; align-items: center; font-size: 13px; gap: 6px; }
.conv-top strong { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.conv-time { font-size: 10px; color: var(--color-muted); flex-shrink: 0; }
.conv-preview { font-size: 12px; color: var(--color-muted); margin: 1px 0 0; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; max-width: 140px; }
.conv-item.unread .conv-preview { color: var(--color-text-secondary); font-weight: 500; }
.msg-content { min-width: 0; }
.msg-list-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
.msg-list-header h3 { font-size: 16px; font-weight: 700; }
.msg-row {
  display: flex; align-items: flex-start; gap: 10px; padding: 12px 14px;
  border-radius: 8px; cursor: pointer; transition: background 180ms ease; border: 1px solid transparent;
}
.msg-row:hover { background: var(--color-bg); }
.msg-row.unread { background: var(--color-accent-light); border-color: var(--color-accent-light); }
.msg-dot { width: 8px; height: 8px; border-radius: 50%; background: var(--color-accent); margin-top: 6px; flex-shrink: 0; }
.msg-info { flex: 1; min-width: 0; }
.msg-headline { display: flex; align-items: center; gap: 8px; font-size: 13px; flex-wrap: wrap; }
.msg-type { color: var(--color-text-secondary); }
.msg-time { color: var(--color-muted); font-size: 12px; margin-left: auto; flex-shrink: 0; }
.msg-body-text { margin: 3px 0 0; font-size: 13px; color: var(--color-muted); line-height: 1.5; }
.system-label { color: var(--color-accent); }
.friend-row { display: flex; align-items: center; gap: 12px; padding: 10px 12px; border-radius: 8px; cursor: pointer; transition: background 180ms ease; }
.friend-row:hover { background: var(--color-bg); }
.friend-info { flex: 1; min-width: 0; }
.friend-info strong { font-size: 14px; display: block; }
.friend-meta { font-size: 12px; color: var(--color-muted); }
.friend-action { flex-shrink: 0; }
/* Chat */
.chat-window { display: flex; flex-direction: column; height: calc(100vh - 170px); overflow: hidden; padding: 0 !important; }
.chat-header { display: flex; align-items: center; gap: 10px; padding: 12px 16px; border-bottom: 1px solid var(--color-border); font-size: 15px; flex-shrink: 0; }
.chat-messages { flex: 1; overflow-y: auto; padding: 16px; display: flex; flex-direction: column; }
.chat-empty { text-align: center; padding: 48px 16px; color: var(--color-muted); font-size: 14px; }
.chat-date-sep { text-align: center; margin: 12px 0 8px; }
.chat-date-sep span { display: inline-block; padding: 3px 12px; border-radius: 10px; background: var(--color-bg); font-size: 11px; color: var(--color-muted); }
.chat-msg-wrap { margin: 4px 0; }
.chat-msg { display: flex; align-items: flex-end; gap: 6px; }
.chat-msg.mine { justify-content: flex-end; }
.chat-msg-avatar { flex-shrink: 0; }
.chat-time-sep { text-align: center; margin: 8px 0 4px; }
.chat-time-sep span { display: inline-block; padding: 1px 10px; border-radius: 8px; background: var(--color-bg); font-size: 11px; color: var(--color-muted); }
.read-mark-line { text-align: right; font-size: 10px; color: var(--color-muted); padding-right: 42px; margin-top: 1px; }
.chat-bubble { position: relative; padding: 8px 12px; border-radius: 4px; font-size: 14px; line-height: 1.45; word-break: break-word; }
.chat-bubble.other { background: var(--color-card); border: 1px solid var(--color-border); }
.chat-bubble.mine { background: var(--color-accent-light); }
.chat-bubble.other::before { content: ''; position: absolute; left: -5px; top: 50%; transform: translateY(-50%); width: 0; height: 0; border-top: 5px solid transparent; border-bottom: 5px solid transparent; border-right: 6px solid var(--color-border); }
.chat-bubble.other::after { content: ''; position: absolute; left: -3px; top: 50%; transform: translateY(-50%); width: 0; height: 0; border-top: 5px solid transparent; border-bottom: 5px solid transparent; border-right: 6px solid var(--color-card); }
.chat-link { color: var(--color-accent); font-weight: 500; text-decoration: underline; }
.chat-link:hover { color: var(--color-accent-dark); }

.chat-bubble.mine::before { content: ''; position: absolute; right: -5px; top: 50%; transform: translateY(-50%); width: 0; height: 0; border-top: 5px solid transparent; border-bottom: 5px solid transparent; border-left: 6px solid var(--color-accent-light); }
.chat-input-area { padding: 12px 16px; border-top: 1px solid var(--color-border); display: flex; gap: 8px; align-items: flex-end; flex-shrink: 0; background: var(--color-bg); }
.chat-textarea { flex: 1; }
.send-btn { flex-shrink: 0; height: 36px; }

.search-nav { display: flex; align-items: center; gap: 4px; margin-left: auto; font-size: 12px; color: var(--color-muted); }
.search-nav button { border: none; background: none; padding: 2px 6px; cursor: pointer; font-size: 12px; color: var(--color-text-secondary); border-radius: 4px; }
.search-nav button:hover { background: var(--color-bg); color: var(--color-accent); }
.search-highlight { animation: searchPulse 0.6s ease; }
.search-highlight .chat-bubble { box-shadow: 0 0 0 3px var(--color-accent) !important; }
@keyframes searchPulse { 0%, 100% { opacity: 1; } 50% { opacity: 0.7; } }

.emoji-btn { flex-shrink: 0; }
.read-mark { color: var(--color-muted); margin-left: 4px; }
.code-block { background: #1e1e1e; color: #d4d4d4; padding: 10px 14px; border-radius: 4px; margin: 4px 0; overflow-x: auto; font-family: 'JetBrains Mono', monospace; font-size: 12px; line-height: 1.5; max-width: 400px; white-space: pre-wrap; word-break: break-all; }
.emoji-grid { display: grid; grid-template-columns: repeat(10, 1fr); gap: 2px; }
.emoji-item { border: none; background: none; font-size: 22px; cursor: pointer; padding: 4px; border-radius: 4px; line-height: 1; }
.emoji-item:hover { background: var(--color-bg); }

.typing-indicator { font-size: 12px; color: var(--color-muted); padding: 4px 16px; animation: blink 1s infinite; }
@keyframes blink { 0%, 100% { opacity: 1; } 50% { opacity: 0.4; } }

.reply-bar { display: flex; align-items: center; padding: 6px 16px; background: var(--color-bg); border-top: 1px solid var(--color-border); font-size: 12px; }
.reply-bar-content { flex: 1; color: var(--color-muted); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.reply-bar-close { border: none; background: none; cursor: pointer; color: var(--color-muted); padding: 2px 6px; }

.msg-reply-btn { border: none; background: none; cursor: pointer; color: var(--color-muted); font-size: 14px; padding: 2px 4px; opacity: 0; transition: opacity 150ms; flex-shrink: 0; }
.chat-msg-wrap:hover .msg-reply-btn { opacity: 1; }
.chat-msg:hover .msg-reply-btn { opacity: 1; }

.quote-block { font-size: 12px; color: var(--color-muted); border-left: 3px solid var(--color-accent); padding: 4px 8px; margin-bottom: 4px; background: rgba(0,0,0,0.03); border-radius: 0 4px 4px 0; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; max-width: 300px; }
.recalled-text { color: var(--color-muted); font-style: italic; }
.chat-md-wrap :deep(.md-textarea) { min-height: 60px !important; padding: 6px 10px !important; font-size: 13px !important; }
.chat-md-wrap :deep(.md-toolbar) { padding: 2px 6px !important; }
.chat-md-wrap :deep(.md-toolbar button) { padding: 2px 5px !important; font-size: 11px !important; }
.chat-md-wrap :deep(.md-editor) { border-radius: 6px !important; }

.cmd-dropdown {
  position: absolute; bottom: 100%; left: 0; margin-bottom: 4px;
  background: var(--color-card); border: 1px solid var(--color-border);
  border-radius: 4px; z-index: 10; padding: 4px 0;
  max-height: 240px; overflow-y: auto;
}
.cmd-dropdown::-webkit-scrollbar { width: 4px; }
.cmd-dropdown::-webkit-scrollbar-thumb { background: var(--color-border); border-radius: 2px; }
.cmd-item {
  display: flex; align-items: center; gap: 6px; padding: 6px 12px;
  cursor: pointer; font-size: 13px; color: var(--color-text-secondary);
}
.cmd-item:hover, .cmd-item.sel { background: var(--color-bg); color: var(--color-text); }
.cmd-name { font-family: monospace; }
.cmd-desc { color: var(--color-muted); }
/* Shared */
.empty-state { text-align: center; padding: 64px 16px; color: var(--color-muted); font-size: 14px; }
.loading-list { padding: 8px 0; }
.pagination-bar { display: flex; justify-content: center; margin-top: 16px; }
.ctx-backdrop { position: fixed; top: 0; left: 0; right: 0; bottom: 0; z-index: 999; }
.ctx-menu { position: fixed; z-index: 1000; background: var(--color-card); border: 1px solid var(--color-border); border-radius: 8px; box-shadow: 0 4px 16px rgba(0,0,0,0.1); min-width: 120px; padding: 4px; }
.ctx-item { padding: 8px 14px; font-size: 13px; cursor: pointer; border-radius: 6px; transition: background 120ms ease; }
.ctx-item:hover { background: var(--color-bg); }
.ctx-item.danger { color: var(--color-wa); }
</style>
