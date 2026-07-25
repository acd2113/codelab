<template>
  <div class="md-editor">
    <div class="md-toolbar">
      <button type="button" @click="execCommand('undo')" title="撤销 Ctrl+Z">↩</button>
      <button type="button" @click="execCommand('redo')" title="重做 Ctrl+Shift+Z">↪</button>
      <span class="sep"></span>
      <button type="button" @click="wrap('**', '**')" title="加粗"><strong>B</strong></button>
      <button type="button" @click="wrap('*', '*')" title="斜体"><em>I</em></button>
      <button type="button" @click="wrap('~~', '~~')" title="删除线"><s>S</s></button>
      <button type="button" @click="wrap('==', '==')" title="高亮"><mark>H</mark></button>
      <span class="sep"></span>
      <button type="button" @click="wrap('\n# ', '')" title="标题1">H1</button>
      <button type="button" @click="wrap('\n## ', '')" title="标题2">H2</button>
      <button type="button" @click="wrap('\n### ', '')" title="标题3">H3</button>
      <span class="sep"></span>
      <button type="button" @click="wrap('`', '`')" title="行内代码">&lt;/&gt;</button>
      <button type="button" @click="wrapBlock('```', '```')" title="代码块">{ }</button>
      <span class="sep"></span>
      <button type="button" @click="wrap('[', '](url)')" title="链接">🔗</button>
      <button type="button" @click="wrap('![', '](url)')" title="图片">🖼</button>
      <span class="sep"></span>
      <button type="button" @click="prefixLines('- ')" title="无序列表">•</button>
      <button type="button" @click="prefixLines('1. ')" title="有序列表">1.</button>
      <button type="button" @click="prefixLines('- [ ] ')" title="任务列表">☑</button>
      <button type="button" @click="insertText('\n> ')" title="引用">❝</button>
      <span class="sep"></span>
      <button type="button" @click="insertText('\n---\n')" title="分割线">—</button>
      <button type="button" @click="insertText('\n| 列1 | 列2 |\n| --- | --- |\n|  |  |\n')" title="表格">⊞</button>
      <span class="sep"></span>
      <select ref="fontSizeRef" class="md-select" @change="onFontSizeChange" title="字号">
        <option value="">字号</option>
        <option value="font-size:12px">12px</option>
        <option value="font-size:14px">14px</option>
        <option value="font-size:16px">16px</option>
        <option value="font-size:18px">18px</option>
        <option value="font-size:20px">20px</option>
        <option value="font-size:24px">24px</option>
        <option value="font-size:28px">28px</option>
      </select>
      <select ref="fontFamilyRef" class="md-select" @change="onFontFamilyChange" title="字体">
        <option value="">字体</option>
        <option value="font-family: sans-serif">无衬线</option>
        <option value="font-family: serif">衬线</option>
        <option value="font-family: monospace">等宽</option>
        <option value="font-family: 'Microsoft YaHei'">微软雅黑</option>
        <option value="font-family: 'SimSun'">宋体</option>
        <option value="font-family: 'KaiTi'">楷体</option>
        <option value="font-family: 'FangSong'">仿宋</option>
      </select>
      <span class="sep"></span>
      <span class="spacer"></span>

      <!-- 表情 -->
      <el-popover trigger="click" :width="320" placement="bottom">
        <template #reference>
          <button type="button" title="表情">😀</button>
        </template>
        <div class="emoji-grid">
          <span v-for="e in emojis" :key="e" class="emoji-item" @click="insertText(e)">{{ e }}</span>
        </div>
      </el-popover>

      <!-- @用户 -->
      <el-popover trigger="click" :width="280" placement="bottom" @show="loadFriends">
        <template #reference>
          <button type="button" title="@用户">@</button>
        </template>
        <div>
          <el-input v-model="friendFilter" placeholder="搜索好友..." size="small" clearable style="margin-bottom:8px" />
          <div class="friend-list">
            <div v-for="f in filteredFriends" :key="f.userId" class="friend-item" @click="insertText('@' + f.username + ' ')">
              <img :src="f.avatar || '/default-avatar.png'" class="friend-avatar" />
              <span>{{ f.username }}</span>
            </div>
            <div v-if="filteredFriends.length === 0" class="friend-empty">暂无好友</div>
          </div>
        </div>
      </el-popover>

      <!-- 图片上传 -->
      <button type="button" @click="triggerUpload" title="上传图片">🖼</button>
      <input ref="fileInput" type="file" accept="image/*" style="display:none" @change="handleFileUpload" />

      <button type="button" @click="showPreview = !showPreview" :class="{ active: showPreview }" v-if="!viewMode">
        {{ showPreview ? '编辑' : '预览' }}
      </button>
    </div>
    <!-- 分屏模式 -->
    <div v-if="viewMode === 'split'" class="md-body md-split-body">
      <textarea ref="textareaRef" :value="modelValue" @input="onInput" class="md-textarea md-split-left"
        :placeholder="placeholder" @keydown="onKeydown" @paste="onPaste" @drop.prevent="onDrop"
        @mouseup="resetFormatSelects" @keyup="resetFormatSelects"></textarea>
      <div class="md-split-divider"></div>
      <div class="md-split-right">
        <MarkdownViewer v-if="modelValue" :text="modelValue" />
        <span v-else class="md-preview-empty">预览区域</span>
      </div>
    </div>
    <!-- 单编辑器 / 单预览 -->
    <div v-else class="md-body">
      <textarea
        v-if="!showPreview"
        ref="textareaRef"
        :value="modelValue"
        @input="$emit('update:modelValue', $event.target.value)"
        class="md-textarea"
        :placeholder="placeholder"
        :rows="rows"
        @mouseup="resetFormatSelects" @keyup="resetFormatSelects"
      ></textarea>
      <div v-else class="md-preview">
        <MarkdownViewer v-if="modelValue" :text="modelValue" />
        <span v-else class="md-preview-empty">暂无内容</span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch, nextTick } from 'vue'
import { ElMessage } from 'element-plus'
import MarkdownViewer from '@/components/MarkdownViewer.vue'
import { useUserStore } from '@/stores/user'
import api from '@/api/index'
import { uploadFile } from '@/api/discussion'

const props = defineProps({
  modelValue: { type: String, default: '' },
  placeholder: { type: String, default: '支持 Markdown 语法' },
  rows: { type: Number, default: 8 },
  viewMode: { type: String, default: null }, // null | 'edit' | 'split' | 'preview'
})

const emit = defineEmits(['update:modelValue'])

const userStore = useUserStore()
const textareaRef = ref(null)
const showPreview = ref(false)
const fileInput = ref(null)
const fontSizeRef = ref(null)
const fontFamilyRef = ref(null)

// viewMode 控制预览
watch(() => props.viewMode, (m) => {
  if (m === 'preview') showPreview.value = true
  else showPreview.value = false
}, { immediate: true })

function onInput(e) { emit('update:modelValue', e.target.value) }
function onKeydown(e) {
  if (e.key === 'Tab') { e.preventDefault(); const ta = e.target; const s = ta.selectionStart; ta.value = ta.value.substring(0, s) + '  ' + ta.value.substring(ta.selectionEnd); ta.selectionStart = ta.selectionEnd = s + 2; ta.dispatchEvent(new Event('input', { bubbles: true })) }
}
function onPaste(e) {
  const files = e.clipboardData?.files
  if (files?.length) { e.preventDefault(); handlePasteFile(files[0]) }
}
function onDrop(e) {
  const files = e.dataTransfer?.files
  if (files?.length) handlePasteFile(files[0])
}
async function handlePasteFile(file) {
  try { const data = await uploadFile(file); if (data.success) insertText(`![${data.filename || 'image'}](${data.url})`); else ElMessage.error(data.message || '上传失败') }
  catch (e) { ElMessage.error('上传失败') }
}

// 表情列表
const emojis = ['😀','😂','🤣','😊','😍','🤔','😎','😢','😡','👍','👎','🎉','❤️','🔥','⭐','💯','✅','❌','🤝','🙏','💪','👀','🚀','💡','📝','🎯','☕','🍺','🎵','📌']

// @好友
const friends = ref([])
const friendFilter = ref('')
const filteredFriends = computed(() => {
  if (!friendFilter.value) return friends.value
  const kw = friendFilter.value.toLowerCase()
  return friends.value.filter(f => (f.username || '').toLowerCase().includes(kw))
})

async function loadFriends() {
  if (!userStore.isLoggedIn) return
  try {
    // LOW-4: 后端从JWT派生userId，无需客户端传参
    const res = await api.get('/follow/mutual')
    friends.value = (res.data || res || [])
  } catch (e) { console.error('加载好友列表失败', e) }
}

// 图片上传
function execCommand(cmd) {
  document.execCommand(cmd)
}

function triggerUpload() {
  fileInput.value?.click()
}

async function handleFileUpload(e) {
  const file = e.target.files[0]
  if (!file) return
  try {
    const data = await uploadFile(file)
    if (data.success) {
      insertText(`![${data.filename || 'image'}](${data.url})`)
      ElMessage.success('图片已上传')
    } else {
      ElMessage.error(data.message || '上传失败')
    }
  } catch (e) {
    ElMessage.error('上传失败')
  }
  fileInput.value.value = ''
}

// 在光标处插入文本
function insertText(text) {
  const ta = textareaRef.value
  if (!ta) return
  const { selectionStart } = ta
  const newValue = ta.value.substring(0, selectionStart) + text + ta.value.substring(selectionStart)
  ta.value = newValue
  ta.dispatchEvent(new Event('input', { bubbles: true }))
  ta.focus({ preventScroll: true })
  ta.setSelectionRange(selectionStart + text.length, selectionStart + text.length)
}

function wrap(before, after) {
  const ta = textareaRef.value
  if (!ta) return
  const { selectionStart, selectionEnd, value } = ta
  const selected = value.substring(selectionStart, selectionEnd) || '文本'
  const replacement = before + selected + after
  const newValue = value.substring(0, selectionStart) + replacement + value.substring(selectionEnd)
  ta.value = newValue
  ta.dispatchEvent(new Event('input', { bubbles: true }))
  ta.focus({ preventScroll: true })
  ta.setSelectionRange(selectionStart + before.length, selectionStart + before.length + selected.length)
}

function wrapBlock(before, after) {
  const ta = textareaRef.value
  if (!ta) return
  const { selectionStart, selectionEnd, value } = ta
  const selected = value.substring(selectionStart, selectionEnd) || '代码'
  const needsNewline = selectionStart > 0 && value[selectionStart - 1] !== '\n'
  const prefix = needsNewline ? '\n' : ''
  const newValue = value.substring(0, selectionStart) + prefix + before + selected + '\n' + after + '\n' + value.substring(selectionEnd)
  ta.value = newValue
  ta.dispatchEvent(new Event('input', { bubbles: true }))
  ta.focus()
}

function wrapHtml(tag, attr, attrVal) {
  if (!attrVal) return
  const ta = textareaRef.value; if (!ta) return
  const scrollTop = window.scrollY || document.documentElement.scrollTop
  const { selectionStart, selectionEnd, value } = ta
  const selected = value.substring(selectionStart, selectionEnd) || '文本'
  const replacement = `<${tag} ${attr}="${attrVal}">${selected}</${tag}>`
  const newValue = value.substring(0, selectionStart) + replacement + value.substring(selectionEnd)
  ta.value = newValue; ta.dispatchEvent(new Event('input', { bubbles: true }))
  nextTick(() => { window.scrollTo(0, scrollTop); ta.focus({ preventScroll: true }); ta.setSelectionRange(selectionStart + replacement.length, selectionStart + replacement.length) })
}

// 字号/字体选择 — 应用后重置为空，修复重复点击不生效 + 不反映当前格式的问题
function onFontSizeChange(e) {
  const val = e.target.value
  if (!val) return
  wrapHtml('span', 'style', val)
  nextTick(() => { if (fontSizeRef.value) fontSizeRef.value.value = '' })
}
function onFontFamilyChange(e) {
  const val = e.target.value
  if (!val) return
  wrapHtml('span', 'style', val)
  nextTick(() => { if (fontFamilyRef.value) fontFamilyRef.value.value = '' })
}
// 光标移动时重置格式下拉，避免显示上一段文字的格式
function resetFormatSelects() {
  if (fontSizeRef.value) fontSizeRef.value.value = ''
  if (fontFamilyRef.value) fontFamilyRef.value.value = ''
}

function prefixLines(prefix) {
  const ta = textareaRef.value
  if (!ta) return
  const { selectionStart, selectionEnd, value } = ta
  const selected = value.substring(selectionStart, selectionEnd) || ''
  const lines = selected.split('\n')
  const prefixed = lines.map(l => prefix + l).join('\n')
  const newValue = value.substring(0, selectionStart) + prefixed + value.substring(selectionEnd)
  ta.value = newValue
  ta.dispatchEvent(new Event('input', { bubbles: true }))
  ta.focus()
}
</script>

<style scoped>
.md-editor { border: none; border-radius: 0; overflow: hidden; display: flex; flex-direction: column; height: 100%; }
.md-toolbar { display: flex; align-items: center; gap: 2px; padding: 6px 12px; background: var(--color-bg); border-bottom: 1px solid var(--color-border); flex-wrap: wrap; flex-shrink: 0; }
.md-toolbar button { border: none; background: none; padding: 4px 8px; border-radius: 4px; cursor: pointer; font-size: 13px; color: var(--color-text-secondary); font-family: var(--font-ui); }
.md-toolbar button:hover { background: var(--color-accent-light); color: var(--color-accent); }
.md-toolbar button.active { background: var(--color-accent); color: #fff; }
.md-toolbar .sep { width: 1px; height: 18px; background: var(--color-border); margin: 0 4px; }
.md-toolbar .spacer { flex: 1; }
.md-select { border: 1px solid var(--color-border); border-radius: 4px; padding: 2px 4px; font-size: 12px; background: var(--color-bg); color: var(--color-text-2); cursor: pointer; height: 26px; }
.md-body { flex: 1; overflow: hidden; display: flex; flex-direction: column; position: relative; }
.md-textarea { width: 100%; border: none; outline: none; resize: vertical; padding: 20px; font-family: 'SF Mono', 'Cascadia Code', 'Fira Code', monospace; font-size: 16px; line-height: 1.8; color: var(--color-text, #1e293b); background: var(--color-card, #fff); min-height: 160px; box-sizing: border-box; }
.md-preview { padding: 12px 16px; min-height: 160px; max-height: 400px; overflow-y: auto; background: var(--color-card); }
.md-preview-empty { color: var(--color-muted); font-size: 13px; }

/* 分屏布局 */
.md-split-body { display: flex; flex: 1; overflow: hidden; flex-direction: row; }
.md-split-left { flex: 1; min-width: 0; border: none; outline: none; resize: none; padding: 16px 20px; font-family: 'SF Mono', 'Cascadia Code', 'Fira Code', monospace; font-size: 16px; line-height: 1.8; color: var(--color-text); background: var(--color-card); }
.md-split-divider { width: 4px; background: #e5e7eb; cursor: col-resize; flex-shrink: 0; }
.md-split-divider:hover { background: #2563EB; }
.md-split-right { flex: 1; min-width: 0; padding: 16px 20px; overflow-y: auto; background: var(--color-card); }

.emoji-grid { display: grid; grid-template-columns: repeat(10, 1fr); gap: 4px; max-height: 200px; overflow-y: auto; }
.emoji-item { cursor: pointer; font-size: 20px; text-align: center; padding: 4px; border-radius: 4px; }
.emoji-item:hover { background: var(--color-accent-light); }

.friend-list { max-height: 200px; overflow-y: auto; }
.friend-item { display: flex; align-items: center; gap: 8px; padding: 8px 12px; cursor: pointer; border-radius: 4px; font-size: 14px; }
.friend-item:hover { background: var(--color-accent-light); color: var(--color-accent); }
.friend-avatar { width: 28px; height: 28px; border-radius: 50%; object-fit: cover; flex-shrink: 0; }
.friend-empty { text-align: center; padding: 16px; color: var(--color-muted); font-size: 13px; }
</style>
<style>
html[data-theme="dark"] .md-textarea { color: #e2e8f0 !important; background: #111827 !important; }
html[data-theme="dark"] .md-editor { background: #111827; }
html[data-theme="dark"] .md-toolbar { background: #0f1520; border-color: #1e293b; }
html[data-theme="dark"] .md-toolbar button { color: #94a3b8; }
html[data-theme="dark"] .md-toolbar button:hover { background: #0a2e14; color: #22c55e; }
</style>
