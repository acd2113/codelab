<template>
  <div class="article-toolbar">
    <!-- ========== Markdown 模式工具栏 ========== -->
    <template v-if="mode === 'markdown'">
      <button @click="$emit('md-action','bold')" title="加粗 Ctrl+B"><span class="tb-icon">B</span><span class="tb-label">加粗</span></button>
      <button @click="$emit('md-action','italic')" title="斜体 Ctrl+I"><span class="tb-icon"><em>I</em></span><span class="tb-label">斜体</span></button>
      <button @click="$emit('md-action','strikethrough')" title="删除线"><span class="tb-icon"><s>S</s></span><span class="tb-label">删除线</span></button>
      <span class="sep"></span>
      <button @click="$emit('md-action','h1')" title="标题1"><span class="tb-icon">H1</span><span class="tb-label">标题1</span></button>
      <button @click="$emit('md-action','h2')" title="标题2"><span class="tb-icon">H2</span><span class="tb-label">标题2</span></button>
      <button @click="$emit('md-action','h3')" title="标题3"><span class="tb-icon">H3</span><span class="tb-label">标题3</span></button>
      <span class="sep"></span>
      <button @click="$emit('md-action','blockquote')" title="引用"><span class="tb-icon">❝</span><span class="tb-label">引用</span></button>
      <button @click="$emit('md-action','ul')" title="无序列表"><span class="tb-icon">&bull;</span><span class="tb-label">无序</span></button>
      <button @click="$emit('md-action','ol')" title="有序列表"><span class="tb-icon">1.</span><span class="tb-label">有序</span></button>
      <span class="sep"></span>
      <button @click="$emit('md-action','link')" title="链接"><span class="tb-icon">&#8734;</span><span class="tb-label">链接</span></button>
      <button @click="$emit('md-action','image')" title="图片"><span class="tb-icon">&#9644;</span><span class="tb-label">图片</span></button>
      <button @click="$emit('md-action','codeblock')" title="代码块"><span class="tb-icon">{}</span><span class="tb-label">代码</span></button>
      <button @click="$emit('md-action','table')" title="表格"><span class="tb-icon">&#9638;</span><span class="tb-label">表格</span></button>
    </template>

    <!-- ========== 富文本模式工具栏 ========== -->
    <template v-else>
      <!-- 撤销/重做 -->
      <button @click="$emit('rich-action','undo')" title="撤销 Ctrl+Z"><span class="tb-icon">&#8617;</span><span class="tb-label">撤销</span></button>
      <button @click="$emit('rich-action','redo')" title="重做 Ctrl+Shift+Z"><span class="tb-icon">&#8618;</span><span class="tb-label">重做</span></button>
      <span class="sep"></span>

      <!-- 格式 -->
      <div class="tb-select-wrap">
        <span class="tb-select-label">格式</span>
        <el-select v-model="headingLevel" size="small" @change="onHeading" @visible-change="onHeadingVisible" style="width:76px">
          <el-option label="正文" value="paragraph" />
          <el-option label="标题 1" value="heading1" />
          <el-option label="标题 2" value="heading2" />
          <el-option label="标题 3" value="heading3" />
        </el-select>
      </div>
      <span class="sep"></span>

      <!-- 字体 -->
      <div class="tb-select-wrap">
        <span class="tb-select-label">字体</span>
        <el-select v-model="fontFamily" size="small" @change="onFontFamily" style="width:90px">
          <el-option v-for="f in fontFamilies" :key="f.value" :label="f.label" :value="f.value" />
        </el-select>
      </div>
      <span class="sep"></span>

      <!-- 字号 -->
      <div class="tb-select-wrap">
        <span class="tb-select-label">字号</span>
        <el-select v-model="fontSize" size="small" @change="onFontSize" style="width:58px">
          <el-option v-for="s in fontSizes" :key="s" :label="s" :value="s" />
        </el-select>
      </div>
      <span class="sep"></span>

      <!-- 行距 -->
      <div class="tb-select-wrap">
        <span class="tb-select-label">行距</span>
        <el-select v-model="lineHeight" size="small" @change="onLineHeight" style="width:52px">
          <el-option v-for="l in lineHeights" :key="l.value" :label="l.label" :value="l.value" />
        </el-select>
      </div>
      <span class="sep"></span>

      <!-- 样式 -->
      <button @click="$emit('rich-action','bold')" title="加粗 Ctrl+B" :class="{ active: fmt.bold }"><span class="tb-icon"><strong>B</strong></span><span class="tb-label">加粗</span></button>
      <button @click="$emit('rich-action','italic')" title="斜体 Ctrl+I" :class="{ active: fmt.italic }"><span class="tb-icon"><em>I</em></span><span class="tb-label">斜体</span></button>
      <button @click="$emit('rich-action','underline')" title="下划线 Ctrl+U" :class="{ active: fmt.underline }"><span class="tb-icon"><u>U</u></span><span class="tb-label">下划线</span></button>
      <button @click="$emit('rich-action','strike')" title="删除线" :class="{ active: fmt.strike }"><span class="tb-icon"><s>S</s></span><span class="tb-label">删除线</span></button>
      <span class="sep"></span>

      <!-- 颜色 -->
      <div class="tb-select-wrap">
        <span class="tb-select-label">颜色</span>
        <el-color-picker v-model="textColor" size="small" @change="onTextColor" :predefine="preColors" />
      </div>
      <div class="tb-select-wrap" style="margin-left:2px">
        <span class="tb-select-label">高亮</span>
        <el-color-picker v-model="bgColor" size="small" @change="onBgColor" :predefine="preColors" />
      </div>
      <span class="sep"></span>

      <!-- 对齐 -->
      <button @click="$emit('rich-action','alignLeft')" title="左对齐"><span class="tb-icon">&#8801;</span><span class="tb-label">左对齐</span></button>
      <button @click="$emit('rich-action','alignCenter')" title="居中"><span class="tb-icon">&#8801;</span><span class="tb-label">居中</span></button>
      <button @click="$emit('rich-action','alignRight')" title="右对齐"><span class="tb-icon">&#8801;</span><span class="tb-label">右对齐</span></button>
      <span class="sep"></span>

      <!-- 列表 + 缩进 -->
      <button @click="$emit('rich-action','bulletList')" title="无序列表" :class="{ active: fmt.bulletList }"><span class="tb-icon">&bull;</span><span class="tb-label">无序</span></button>
      <button @click="$emit('rich-action','orderedList')" title="有序列表" :class="{ active: fmt.orderedList }"><span class="tb-icon">1.</span><span class="tb-label">有序</span></button>
      <button @click="$emit('rich-action','outdent')" title="减少缩进"><span class="tb-icon">&#8592;</span><span class="tb-label">减少</span></button>
      <button @click="$emit('rich-action','indent')" title="增加缩进"><span class="tb-icon">&#8594;</span><span class="tb-label">缩进</span></button>
      <span class="sep"></span>

      <!-- 插入 -->
      <button @click="$emit('rich-action','link')" title="链接 Ctrl+K"><span class="tb-icon">&#8734;</span><span class="tb-label">链接</span></button>
      <button @click="$emit('rich-action','image')" title="图片"><span class="tb-icon">&#9644;</span><span class="tb-label">图片</span></button>
      <button @click="$emit('rich-action','table')" title="插入表格"><span class="tb-icon">&#9638;</span><span class="tb-label">表格</span></button>
      <button @click="$emit('rich-action','deleteTable')" title="删除表格"><span class="tb-icon">&#9746;</span><span class="tb-label">删表</span></button>
      <button @click="$emit('rich-action','blockquote')" title="引用" :class="{ active: fmt.blockquote }"><span class="tb-icon">&#10077;</span><span class="tb-label">引用</span></button>
      <button @click="$emit('rich-action','codeblock')" title="代码块" :class="{ active: fmt.codeBlock }"><span class="tb-icon">{}</span><span class="tb-label">代码</span></button>
      <button @click="$emit('rich-action','horizontalRule')" title="分割线"><span class="tb-icon">&mdash;</span><span class="tb-label">分割线</span></button>
      <span class="sep"></span>

      <button @click="$emit('rich-action','clearMarks')" title="清除格式"><span class="tb-icon">&#10007;</span><span class="tb-label">清除</span></button>
    </template>
  </div>
</template>

<script setup>
import { ref, reactive, watch, onBeforeUnmount, nextTick } from 'vue'

const props = defineProps({
  mode: { type: String, default: 'richtext' },
  editor: { type: Object, default: null },
})

const emit = defineEmits(['md-action', 'rich-action', 'switch-mode', 'fullscreen'])

const fmt = reactive({ bold: false, italic: false, underline: false, strike: false, bulletList: false, orderedList: false, blockquote: false, codeBlock: false })

function sync() {
  const ed = props.editor
  if (!ed) return
  fmt.bold = ed.isActive('bold'); fmt.italic = ed.isActive('italic')
  fmt.underline = ed.isActive('underline'); fmt.strike = ed.isActive('strike')
  fmt.bulletList = ed.isActive('bulletList'); fmt.orderedList = ed.isActive('orderedList')
  fmt.blockquote = ed.isActive('blockquote'); fmt.codeBlock = ed.isActive('codeBlock')

  // 同步标题：检测当前光标所在段落格式，多种格式混合时置空
  const h1 = ed.isActive('heading', { level: 1 })
  const h2 = ed.isActive('heading', { level: 2 })
  const h3 = ed.isActive('heading', { level: 3 })
  const activeCount = (h1 ? 1 : 0) + (h2 ? 1 : 0) + (h3 ? 1 : 0)
  if (activeCount > 1) headingLevel.value = ''       // 多种格式 → 空白
  else if (h1) headingLevel.value = 'heading1'
  else if (h2) headingLevel.value = 'heading2'
  else if (h3) headingLevel.value = 'heading3'
  else headingLevel.value = 'paragraph'              // 普通正文

  // 同步字号：检测选中文字的实际字号（TipTap 存 "16px"，需解析）
  const fsAttrs = ed.getAttributes('textStyle')
  const rawSize = fsAttrs?.fontSize
  if (rawSize) {
    const num = parseInt(String(rawSize).replace(/px/i, ''))
    fontSize.value = isNaN(num) ? 16 : num
  } else {
    fontSize.value = 16
  }

  // 同步字体
  if (fsAttrs?.fontFamily) fontFamily.value = fsAttrs.fontFamily
  else fontFamily.value = ''

  // 同步行距：读取当前段落的 lineHeight 属性
  const paraAttrs = ed.getAttributes('paragraph')
  lineHeight.value = paraAttrs?.lineHeight || '1.5'
}

watch(() => props.editor, (ed, old) => {
  if (old) { old.off('transaction', sync); old.off('selectionUpdate', sync) }
  if (ed) { ed.on('transaction', sync); ed.on('selectionUpdate', sync); sync() }
})

onBeforeUnmount(() => { props.editor?.off('transaction', sync); props.editor?.off('selectionUpdate', sync) })

const headingLevel = ref('paragraph'); const fontFamily = ref(''); const fontSize = ref(16)
const fontSizes = [12, 14, 16, 18, 20, 24, 30]
const fontFamilies = [
  { label: '默认', value: '' }, { label: '宋体', value: 'SimSun, serif' }, { label: '黑体', value: 'SimHei, sans-serif' },
  { label: '楷体', value: 'KaiTi, serif' }, { label: '微软雅黑', value: 'Microsoft YaHei, sans-serif' },
  { label: '思源黑体', value: 'Source Han Sans SC, sans-serif' }, { label: 'Arial', value: 'Arial, sans-serif' },
  { label: 'Georgia', value: 'Georgia, serif' }, { label: 'JetBrains Mono', value: 'JetBrains Mono, monospace' },
]
const textColor = ref(''); const bgColor = ref('')
const preColors = ['#000000', '#1E293B', '#475569', '#2563EB', '#7C3AED', '#DC2626', '#16A34A', '#F59E0B', '#FFFFFF', '#F1F5F9']

// 标题选择：记录打开下拉前的值，关闭时若未变更则重新触发（修复重复点击同一选项不生效）
let preHeading = null
function onHeading(v) { emit('rich-action', v) }
function onHeadingVisible(visible) {
  if (visible) {
    preHeading = headingLevel.value
  } else {
    nextTick(() => {
      if (preHeading && preHeading === headingLevel.value) {
        // 用户选了相同选项，@change 未触发，手动补发
        emit('rich-action', headingLevel.value)
      }
      preHeading = null
    })
  }
}
function onFontFamily(v) { emit('rich-action', 'fontFamily-' + v) }
function onFontSize(v) { emit('rich-action', 'fontSize-' + v) }
const lineHeight = ref('1.5'); const lineHeights = [{ label:'1.0', value:'1.0' },{ label:'1.25', value:'1.25' },{ label:'1.5', value:'1.5' },{ label:'1.75', value:'1.75' },{ label:'2.0', value:'2.0' },{ label:'2.5', value:'2.5' }]
function onLineHeight(v) { emit('rich-action', 'lineHeight-' + v) }
function onTextColor(v) { if (v) emit('rich-action', 'textColor-' + v) }
function onBgColor(v) { if (v) emit('rich-action', 'bgColor-' + v) }
</script>

<style scoped>
.article-toolbar {
  display: flex; align-items: center; justify-content: center; gap: 2px;
  padding: 6px 12px; background: #fff;
  border-bottom: 1px solid #e5e7eb; flex-wrap: wrap;
  position: sticky; top: 32px; z-index: 10;
  min-height: 48px;
}

.article-toolbar button {
  display: flex; flex-direction: column; align-items: center; gap: 1px;
  border: none; background: none; padding: 3px 8px; border-radius: 4px;
  cursor: pointer; color: #475569; transition: all .12s;
  min-width: 36px; height: 40px; font-family: Inter, sans-serif;
}
.article-toolbar button:hover { background: #f0f5ff; color: #2563EB; }
.article-toolbar button.active { background: #2563EB; color: #fff; }

.tb-icon { font-size: 15px; line-height: 1.2; display: flex; align-items: center; }
.tb-label { font-size: 10px; line-height: 1; color: inherit; white-space: nowrap; }

.sep { width: 1px; height: 28px; background: #e5e7eb; margin: 0 6px; flex-shrink: 0; }

.tb-select-wrap { display: flex; flex-direction: column; align-items: center; gap: 1px; }
.tb-select-label { font-size: 10px; color: #94a3b8; line-height: 1; }
.tb-select-wrap :deep(.el-select .el-input__wrapper) { box-shadow: none !important; background: transparent; padding: 0 4px; height: 22px; border-radius: 3px; }
.tb-select-wrap :deep(.el-select .el-input__wrapper:hover) { background: #f0f5ff; }
.tb-select-wrap :deep(.el-select .el-input__inner) { font-size: 13px; color: #475569; text-align: center; }
.tb-select-wrap :deep(.el-color-picker__trigger) { border: none; width: 22px; height: 22px; padding: 0; }
</style>
