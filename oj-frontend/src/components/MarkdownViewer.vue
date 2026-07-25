<template>
  <div class="markdown-body" ref="el" v-html="html" @click="handleClick"></div>
  <div v-if="previewVisible" class="image-overlay" @click="closePreview">
    <img :src="previewSrc" class="overlay-img" :class="{ zoomed }" @click.stop="zoomed = !zoomed" />
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, nextTick, watch } from 'vue'
import { marked } from 'marked'
import katex from 'katex'
import 'katex/dist/katex.min.css'
import DOMPurify from 'dompurify'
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
import 'highlight.js/styles/vs2015.css'

const props = defineProps({ text: { type: String, default: '' } })
const el = ref(null)

const previewVisible = ref(false)
const previewSrc = ref('')
const zoomed = ref(false)

function handleClick(e) {
  if (e.target.tagName === 'IMG') {
    previewSrc.value = e.target.src
    zoomed.value = false
    previewVisible.value = true
  }
}
function closePreview() {
  previewVisible.value = false
  zoomed.value = false
}

function slugify(text) {
  return text.toLowerCase().replace(/<[^>]*>/g,'').replace(/[^\w一-鿿]+/g,'-').replace(/^-|-$/g,'')
}

const renderer = new marked.Renderer()
renderer.heading = function({ text, depth }) {
  const id = slugify(text)
  return `<h${depth} id="${id}">${text}</h${depth}>`
}

const html = computed(() => {
  if (!props.text) return ''
  let content = props.text
  content = content.replace(/\$\$([\s\S]*?)\$\$/g, (_, math) => {
    try { return katex.renderToString(math.trim(), { displayMode: true, throwOnError: false }) }
    catch (e) { return `<pre>${math}</pre>` }
  })
  content = content.replace(/\$(.+?)\$/g, (_, math) => {
    try { return katex.renderToString(math.trim(), { displayMode: false, throwOnError: false }) }
    catch (e) { return `$${math}$` }
  })
  return DOMPurify.sanitize(marked.parse(content, { renderer, breaks: true, gfm: true }))
})

function onKeydown(e) { if (e.key === 'Escape' && previewVisible.value) closePreview() }
onMounted(() => { renderMath(); highlightCode(); document.addEventListener('keydown', onKeydown) })
onUnmounted(() => { document.removeEventListener('keydown', onKeydown) })
watch(() => props.text, () => nextTick(() => { renderMath(); highlightCode() }))

function renderMath() {
  if (!el.value) return
  const mathEls = el.value.querySelectorAll('.katex-error')
  mathEls.forEach(m => { m.style.color = '#DC2626'; m.style.fontSize = '12px' })
}

function highlightCode() {
  if (!el.value) return
  el.value.querySelectorAll('pre code').forEach(block => {
    try { hljs.highlightElement(block) } catch (e) { /* ignore */ }
  })
}
</script>

<style scoped>
.markdown-body {
  line-height: 1.85;
  font-size: 16px;
  font-family: -apple-system, 'PingFang SC', 'Microsoft YaHei', 'Noto Sans SC', 'Segoe UI', sans-serif;
  color: var(--color-text);
  word-break: break-word;
}
.markdown-body :deep(h1),
.markdown-body :deep(h2),
.markdown-body :deep(h3),
.markdown-body :deep(h4),
.markdown-body :deep(h5),
.markdown-body :deep(h6) {
  font-family: -apple-system, 'PingFang SC', 'Microsoft YaHei', 'Noto Sans SC', sans-serif;
  line-height: 1.3;
}
.markdown-body :deep(h1) { font-size: 24px; margin: 28px 0 16px; border-bottom: 2px solid var(--color-border); padding-bottom: 12px; font-weight: 700; letter-spacing: 0.5px; }
.markdown-body :deep(h2) { font-size: 20px; margin: 24px 0 14px; font-weight: 700; padding-bottom: 8px; border-bottom: 1px solid var(--color-border-light); }
.markdown-body :deep(h3) { font-size: 17px; margin: 20px 0 12px; font-weight: 600; }
.markdown-body :deep(h4) { font-size: 15px; margin: 16px 0 10px; font-weight: 600; color: var(--color-text-secondary); }
.markdown-body :deep(p) { margin: 10px 0; }
.markdown-body :deep(strong) { font-weight: 600; }
.markdown-body :deep(ul), .markdown-body :deep(ol) { padding-left: 24px; margin: 10px 0; }
.markdown-body :deep(li) { margin: 6px 0; }
.markdown-body :deep(li::marker) { color: var(--color-accent); }
.markdown-body :deep(code) { font-family: 'JetBrains Mono', 'Consolas', 'Monaco', monospace; font-size: 13.5px; background: rgba(175, 184, 193, 0.2); padding: 2px 6px; border-radius: 4px; color: #C53030; }
.markdown-body :deep(pre) { background: #1E1E1E; color: #D4D4D4; padding: 18px 22px; border-radius: 8px; overflow-x: auto; margin: 14px 0; line-height: 1.55; font-family: 'JetBrains Mono', 'Consolas', 'Monaco', monospace; font-size: 13.5px; }
.markdown-body :deep(pre code) { background: none; padding: 0; color: inherit; font-size: inherit; }
.markdown-body :deep(blockquote) { border-left: 4px solid var(--color-accent); padding: 12px 18px; margin: 14px 0; background: var(--color-accent-light); border-radius: 0 8px 8px 0; color: var(--color-text-secondary); font-style: italic; }
.markdown-body :deep(blockquote p) { margin: 4px 0; }
.markdown-body :deep(table) { width: 100%; border-collapse: collapse; margin: 14px 0; font-size: 14px; }
.markdown-body :deep(th), .markdown-body :deep(td) { border: 1px solid var(--color-border); padding: 10px 14px; text-align: left; }
.markdown-body :deep(th) { background: var(--color-bg); font-weight: 600; font-size: 13px; text-transform: uppercase; letter-spacing: 0.5px; }
.markdown-body :deep(img) { max-width: 100%; border-radius: 8px; cursor: pointer; margin: 8px 0; }
.markdown-body :deep(a) { color: var(--color-accent); text-decoration: none; }
.markdown-body :deep(a:hover) { text-decoration: underline; }
.markdown-body :deep(hr) { border: none; border-top: 1px solid var(--color-border-light); margin: 20px 0; }
.markdown-body :deep(.katex) { font-size: 1.05em; }
.markdown-body :deep(.katex-display) { margin: 14px 0; overflow-x: auto; }
.image-overlay { position: fixed; inset: 0; z-index: 9999; background: rgba(0,0,0,0.85); display: flex; align-items: center; justify-content: center; cursor: pointer; }
.overlay-img { max-width: 95vw; max-height: 95vh; object-fit: contain; cursor: zoom-in; transition: transform 0.2s; }
.overlay-img.zoomed { transform: scale(2); cursor: zoom-out; }
</style>
