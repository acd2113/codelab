<template>
  <div class="rich-editor">
    <div class="tiptap-wrapper" v-if="editor">
      <editor-content :editor="editor" />
    </div>
  </div>
</template>

<script setup>
import { ref, watch, onMounted, onBeforeUnmount } from 'vue'
import { Editor, EditorContent, VueNodeViewRenderer, NodeViewWrapper } from '@tiptap/vue-3'
import { Node, Mark } from '@tiptap/core'
import StarterKit from '@tiptap/starter-kit'
import Paragraph from '@tiptap/extension-paragraph'
import CodeBlockLowlight from '@tiptap/extension-code-block-lowlight'
import { Table } from '@tiptap/extension-table'
import TableRow from '@tiptap/extension-table-row'
import TableCell from '@tiptap/extension-table-cell'
import TableHeader from '@tiptap/extension-table-header'
import Highlight from '@tiptap/extension-highlight'
import { TextStyle } from '@tiptap/extension-text-style'
import Color from '@tiptap/extension-color'
import Placeholder from '@tiptap/extension-placeholder'
import { common, createLowlight } from 'lowlight'
import 'highlight.js/styles/vs2015.css'
import { h, defineComponent } from 'vue'

// ===== Word 风格图片组件 — 选中圆角手柄 + 原生 resize 拖拽 =====
const ImageComponent = defineComponent({
  props: { node: Object, updateAttributes: Function, deleteNode: Function, selected: Boolean },
  setup(props) {
    const wrapperRef = ref(null)
    // 拖拽角手柄调整大小
    function startResize(e, handle) {
      e.preventDefault(); e.stopPropagation()
      const wrapper = wrapperRef.value
      if (!wrapper) return
      const img = wrapper.querySelector('img')
      if (!img) return
      const startX = e.clientX; const startY = e.clientY
      const startW = img.offsetWidth; const startH = img.offsetHeight
      const startRatio = startW / startH
      const isCorner = handle.length === 2  // nw/ne/sw/se

      function onMove(ev) {
        const dx = ev.clientX - startX; const dy = ev.clientY - startY
        let newW = startW; let newH = startH

        if (isCorner) {
          // 角手柄: 等比例缩放
          if (handle.includes('e')) newW = startW + dx
          if (handle.includes('w')) newW = startW - dx
          newW = Math.max(40, newW)
          newH = Math.round(newW / startRatio)
        } else if (handle === 'e' || handle === 'w') {
          // 左右边: 仅宽度变化
          if (handle === 'e') newW = startW + dx
          else newW = startW - dx
          newW = Math.max(40, newW)
          newH = startH  // 高度不变
        } else {
          // 上下边: 仅高度变化
          if (handle === 's') newH = startH + dy
          else newH = startH - dy
          newH = Math.max(20, newH)
          newW = startW  // 宽度不变
        }

        img.style.width = newW + 'px'
        img.style.height = newH + 'px'
      }
      function onUp() {
        document.removeEventListener('mousemove', onMove)
        document.removeEventListener('mouseup', onUp)
        if (img) props.updateAttributes({ width: img.style.width, height: img.style.height })
      }
      document.addEventListener('mousemove', onMove)
      document.addEventListener('mouseup', onUp)
    }
    return () => {
      const { src, alt, title, width, height } = props.node.attrs
      // H37: 过滤不安全协议
      const safeSrc = (src && !src.toLowerCase().startsWith('javascript:') && !src.toLowerCase().startsWith('data:') && !src.toLowerCase().startsWith('vbscript:')) ? src : ''
      const sel = props.selected ? ' selected' : ''
      const wrapStyle = {}
      if (width) { wrapStyle.width = width; wrapStyle.maxWidth = '100%' }
      else wrapStyle.maxWidth = '100%'
      if (height) wrapStyle.height = height
      return h(NodeViewWrapper, { class: 'image-node' + sel, 'data-drag-handle': '' }, [
        h('div', { class: 'image-node-inner', ref: wrapperRef, style: wrapStyle }, [
          h('img', { src: safeSrc, alt, title, style: { width: '100%', height: '100%', display: 'block' } }),
          // 8 个手柄（仅选中时显示）
          h('span', { class: 'img-handle nw', onMousedown: (e) => startResize(e, 'nw') }),
          h('span', { class: 'img-handle ne', onMousedown: (e) => startResize(e, 'ne') }),
          h('span', { class: 'img-handle sw', onMousedown: (e) => startResize(e, 'sw') }),
          h('span', { class: 'img-handle se', onMousedown: (e) => startResize(e, 'se') }),
          h('span', { class: 'img-handle n', onMousedown: (e) => startResize(e, 'n') }),
          h('span', { class: 'img-handle s', onMousedown: (e) => startResize(e, 's') }),
          h('span', { class: 'img-handle e', onMousedown: (e) => startResize(e, 'e') }),
          h('span', { class: 'img-handle w', onMousedown: (e) => startResize(e, 'w') }),
        ]),
      ])
    }
  },
})

// ===== 可调整图片 Node =====
const ResizableImage = Node.create({
  name: 'resizableImage',
  group: 'inline',
  inline: true,
  draggable: true,
  addAttributes() {
    return {
      src: { default: null },
      alt: { default: null },
      title: { default: null },
      width: { default: null },
      height: { default: null },
    }
  },
  parseHTML() {
    return [{ tag: 'img[src]' }]
  },
  renderHTML({ HTMLAttributes }) {
    const { width, ...attrs } = HTMLAttributes
    const style = width ? `width: ${width}` : ''
    if (style) attrs.style = style
    return ['img', attrs]
  },
  addNodeView() {
    return VueNodeViewRenderer(ImageComponent)
  },
  addCommands() {
    return {
      setResizableImage: (options) => ({ commands }) => commands.insertContent({
        type: this.name, attrs: options,
      }),
    }
  },
})

// ===== 字号 Mark =====
const FontSize = Mark.create({
  name: 'fontSize',
  priority: 101,
  addAttributes() { return { size: { default: null } } },
  parseHTML() { return [{ style: 'font-size' }] },
  renderHTML({ mark }) {
    if (!mark.attrs.size) return ['span', {}, 0]
    return ['span', { style: `font-size: ${mark.attrs.size}` }, 0]
  },
  addCommands() {
    return {
      setFontSize: (size) => ({ commands }) => commands.setMark(this.name, { size }),
      unsetFontSize: () => ({ commands }) => commands.unsetMark(this.name),
    }
  },
})

// ===== 字体 Mark =====
const FontFamily = Mark.create({
  name: 'fontFamily',
  priority: 101,
  addAttributes() { return { family: { default: null } } },
  parseHTML() { return [{ style: 'font-family' }] },
  renderHTML({ mark }) {
    if (!mark.attrs.family) return ['span', {}, 0]
    return ['span', { style: `font-family: ${mark.attrs.family}` }, 0]
  },
  addCommands() {
    return {
      setFontFamily: (family) => ({ commands }) => commands.setMark(this.name, { family }),
      unsetFontFamily: () => ({ commands }) => commands.unsetMark(this.name),
    }
  },
})

const props = defineProps({
  modelValue: { type: String, default: '' },
  placeholder: { type: String, default: '开始写作…' },
})

const emit = defineEmits(['update:modelValue', 'editor-ready'])
const editor = ref(null)
const lowlight = createLowlight(common)

onMounted(() => {
  editor.value = new Editor({
    content: props.modelValue || '',
    extensions: [
      StarterKit.configure({
        codeBlock: false,
        paragraph: false,
      }),
      Paragraph.configure({
        HTMLAttributes: {
          class: 'tiptap-paragraph',
        },
      }).extend({
        addAttributes() {
          return {
            lineHeight: { default: null, parseHTML: e => e.style.lineHeight || null, renderHTML: a => a.lineHeight ? { style: `line-height: ${a.lineHeight}` } : {} },
          }
        },
      }),
      CodeBlockLowlight.configure({ lowlight }),
      Table.configure({ resizable: true }),
      TableRow, TableCell, TableHeader,
      ResizableImage,
      Highlight.configure({ multicolor: true }), FontSize, FontFamily, TextStyle, Color,
      Placeholder.configure({ placeholder: props.placeholder }),
    ],
    onUpdate: ({ editor }) => {
      emit('update:modelValue', editor.getHTML())
    },
  })
  emit('editor-ready', editor.value)
})

watch(() => props.modelValue, (val) => {
  if (editor.value && val !== editor.value.getHTML()) {
    editor.value.commands.setContent(val || '')
  }
})

onBeforeUnmount(() => editor.value?.destroy())
defineExpose({ editor })
</script>

<style scoped>
.rich-editor { border: none; border-radius: 0; overflow: hidden; background: var(--color-card, #fff); display: flex; flex-direction: column; height: 100%; }
.tiptap-wrapper { padding: 20px; flex: 1; overflow-y: auto; }
.tiptap-wrapper :deep(.tiptap) { outline: none; min-height: 380px; font-size: 15px; line-height: 1.5; color: var(--color-text); }
.tiptap-wrapper :deep(.tiptap p) { margin: 0.5em 0; }
.tiptap-wrapper :deep(.tiptap h1) { font-size: 24px; font-weight: 700; margin: 1em 0 0.5em; }
.tiptap-wrapper :deep(.tiptap h2) { font-size: 20px; font-weight: 600; margin: 1em 0 0.4em; }
.tiptap-wrapper :deep(.tiptap h3) { font-size: 17px; font-weight: 600; margin: 0.8em 0 0.3em; }
.tiptap-wrapper :deep(.tiptap pre) { background: #1E1E1E; color: #D4D4D4; border-radius: 0; padding: 16px 20px; overflow-x: auto; font-family: 'JetBrains Mono', 'Consolas', 'Courier New', monospace; font-size: 13px; line-height: 1.6; margin: 12px 0; }
.tiptap-wrapper :deep(.tiptap code) { font-family: 'JetBrains Mono', monospace; font-size: 13px; background: #f1f5f9; padding: 2px 6px; border-radius: 3px; color: #C7254E; }
.tiptap-wrapper :deep(.tiptap pre code) { background: none; padding: 0; color: inherit; font-size: inherit; }
.tiptap-wrapper :deep(.hljs) { background: #1E1E1E; color: #D4D4D4; }
.tiptap-wrapper :deep(.tiptap blockquote) { border-left: 4px solid #2563EB; padding: 8px 16px; margin: 1em 0; background: #f8fafc; color: #475569; }
.tiptap-wrapper :deep(.tiptap table) { border-collapse: collapse; margin: 1em 0; width: 100%; }
.tiptap-wrapper :deep(.tiptap th) { background: #f1f5f9; border: 1px solid #e2e8f0; padding: 8px 12px; font-weight: 600; }
.tiptap-wrapper :deep(.tiptap td) { border: 1px solid #e2e8f0; padding: 8px 12px; }
.tiptap-wrapper :deep(.tiptap ul), .tiptap-wrapper :deep(.tiptap ol) { padding-left: 1.5em; }
.tiptap-wrapper :deep(.tiptap a) { color: #2563EB; cursor: pointer; }
.tiptap-wrapper :deep(.tiptap p.is-editor-empty:first-child::before) { content: attr(data-placeholder); float: left; color: #adb5bd; pointer-events: none; height: 0; }

/* 图片节点 — Word 风格 */
.tiptap-wrapper :deep(.image-node) { display: inline-block; position: relative; vertical-align: top; margin: 4px 0; cursor: default; }
.tiptap-wrapper :deep(.image-node-inner) { position: relative; display: inline-block; line-height: 0; }
.tiptap-wrapper :deep(.image-node-inner img) { display: block; border-radius: 2px; }
.tiptap-wrapper :deep(.image-node.selected .image-node-inner) { outline: 2px solid #2563EB; outline-offset: 0; }

/* 8 个手柄 */
.tiptap-wrapper :deep(.img-handle) { position: absolute; width: 10px; height: 10px; background: #fff; border: 2px solid #2563EB; border-radius: 50%; display: none; z-index: 5; }
.tiptap-wrapper :deep(.image-node.selected .img-handle) { display: block; }
.tiptap-wrapper :deep(.img-handle.nw) { top: -6px; left: -6px; cursor: nw-resize; }
.tiptap-wrapper :deep(.img-handle.ne) { top: -6px; right: -6px; cursor: ne-resize; }
.tiptap-wrapper :deep(.img-handle.sw) { bottom: -6px; left: -6px; cursor: sw-resize; }
.tiptap-wrapper :deep(.img-handle.se) { bottom: -6px; right: -6px; cursor: se-resize; }
.tiptap-wrapper :deep(.img-handle.n) { top: -6px; left: 50%; margin-left: -6px; cursor: n-resize; }
.tiptap-wrapper :deep(.img-handle.s) { bottom: -6px; left: 50%; margin-left: -6px; cursor: s-resize; }
.tiptap-wrapper :deep(.img-handle.e) { top: 50%; right: -6px; margin-top: -6px; cursor: e-resize; }
.tiptap-wrapper :deep(.img-handle.w) { top: 50%; left: -6px; margin-top: -6px; cursor: w-resize; }
</style>
<style>
html[data-theme="dark"] .tiptap { color: #e2e8f0 !important; }
html[data-theme="dark"] .tiptap p,
html[data-theme="dark"] .tiptap li,
html[data-theme="dark"] .tiptap h1,
html[data-theme="dark"] .tiptap h2,
html[data-theme="dark"] .tiptap h3 { color: #e2e8f0 !important; }
html[data-theme="dark"] .tiptap blockquote { color: #cbd5e1; background: #0f1520; border-color: #22c55e; }
html[data-theme="dark"] .rich-editor { background: #111827; }
html[data-theme="dark"] .tiptap-wrapper { background: #111827; }
</style>
