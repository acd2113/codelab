<template>
  <aside class="article-sidebar">
    <div class="sidebar-section" v-if="toc.length">
      <div class="sidebar-title">📑 目录</div>
      <nav class="toc-nav">
        <a v-for="item in toc" :key="item.id"
           :class="['toc-item', 'toc-level-' + item.level, { active: item.id === activeTocId }]"
           :title="item.text"
           @click.prevent="$emit('toc-click', item.id)">
          {{ item.text }}
        </a>
      </nav>
    </div>

    <div class="sidebar-section">
      <div class="sidebar-title">📊 文章信息</div>
      <div class="info-grid">
        <div class="info-item"><span class="info-label">字符数</span><span class="info-value">{{ stats.chars || 0 }}</span></div>
        <div class="info-item"><span class="info-label">字数</span><span class="info-value">{{ stats.words || 0 }}</span></div>
        <div class="info-item"><span class="info-label">段落</span><span class="info-value">{{ stats.paragraphs || 0 }}</span></div>
        <div class="info-item"><span class="info-label">预计阅读</span><span class="info-value">{{ readingTime }}</span></div>
      </div>
    </div>

    <div class="sidebar-section" v-if="versionCount > 0">
      <div class="sidebar-title">📜 版本 ({{ versionCount }})</div>
      <div class="version-list">
        <div v-for="v in versions" :key="v.id" class="version-item" @click="$emit('version-click', v.id)">
          <span class="version-num">v{{ v.version }}</span>
          <span class="version-time">{{ formatTime(v.createTime) }}</span>
        </div>
      </div>
      <el-button text size="small" @click="$emit('manage-versions')" v-if="versionCount > 5">查看全部</el-button>
    </div>
  </aside>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  toc: { type: Array, default: () => [] },
  activeTocId: { type: String, default: '' },
  stats: { type: Object, default: () => ({ chars: 0, words: 0, paragraphs: 0 }) },
  versions: { type: Array, default: () => [] },
  versionCount: { type: Number, default: 0 },
})

defineEmits(['toc-click', 'version-click', 'manage-versions'])

const readingTime = computed(() => {
  const words = props.stats.words || 0
  const chars = props.stats.chars || 0
  const minutes = Math.ceil((chars / 400) + (words / 200))
  return minutes > 0 ? `~${minutes} 分钟` : '<1 分钟'
})

function formatTime(t) {
  if (!t) return ''
  const d = new Date(t)
  return d.toLocaleDateString('zh-CN') + ' ' + d.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
}
</script>

<style scoped>
.article-sidebar { width: 260px; position: sticky; top: 80px; max-height: calc(100vh - 100px); overflow-y: auto; flex-shrink: 0; }
.sidebar-section { background: var(--color-card, #fff); border-radius: 8px; padding: 16px; margin-bottom: 12px; }
.sidebar-title { font-size: 13px; font-weight: 600; color: var(--color-text); margin-bottom: 10px; }
.toc-nav { display: flex; flex-direction: column; gap: 2px; }
.toc-item { display: block; padding: 4px 8px; font-size: 13px; color: var(--color-text-secondary); text-decoration: none; border-radius: 4px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; transition: all .15s; cursor: pointer; }
.toc-item:hover { color: var(--color-accent); background: var(--color-accent-light, #eff6ff); }
.toc-item.active { color: var(--color-accent); font-weight: 600; background: var(--color-accent-light, #eff6ff); }
.toc-level-2 { padding-left: 18px; font-size: 12px; }
.toc-level-3 { padding-left: 30px; font-size: 12px; }
.info-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; }
.info-item { text-align: center; }
.info-label { display: block; font-size: 11px; color: var(--color-muted); margin-bottom: 2px; }
.info-value { display: block; font-size: 15px; font-weight: 600; color: var(--color-text); }
.version-list { display: flex; flex-direction: column; gap: 2px; }
.version-item { display: flex; justify-content: space-between; align-items: center; padding: 6px 8px; border-radius: 4px; cursor: pointer; font-size: 13px; transition: background .15s; }
.version-item:hover { background: var(--color-accent-light, #eff6ff); }
.version-num { font-weight: 600; color: var(--color-accent); }
.version-time { font-size: 11px; color: var(--color-muted); }
</style>
