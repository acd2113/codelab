<template>
  <div class="cpv-split" :style="{ gridTemplateColumns: splitLeft + 'fr ' + splitRight + 'fr' }" ref="splitRef">
    <div class="cpv-divider" @mousedown="startDrag"></div>
    <div class="cpv-left">
      <button class="cpv-back" @click="$emit('back')">← 返回题目列表</button>
      <h2 class="cpv-title">{{ problem.alias }}. {{ problem.title }}</h2>
      <div class="cpv-meta">
        <el-tag :type="diffType" size="small">{{ diffLabel }}</el-tag>
        <span>{{ problem.timeLimit || 1000 }}ms</span>
        <span>{{ fmtMem(problem.memoryLimit) }}</span>
      </div>
      <div class="cpv-section" v-if="problem.description">
        <div class="cpv-section-label">题目描述</div>
        <MarkdownViewer :text="problem.description" />
      </div>
      <div class="cpv-section cpv-io" v-if="problem.inputDesc">
        <div class="cpv-section-label">输入格式</div>
        <div class="cpv-code">{{ problem.inputDesc }}</div>
      </div>
      <div class="cpv-section cpv-io" v-if="problem.outputDesc">
        <div class="cpv-section-label">输出格式</div>
        <div class="cpv-code">{{ problem.outputDesc }}</div>
      </div>
      <div class="cpv-section cpv-io" v-if="problem.constraints">
        <div class="cpv-section-label">数据范围</div>
        <div class="cpv-code">{{ problem.constraints }}</div>
      </div>
      <div v-if="samples.length" class="cpv-samples">
        <h3>样例</h3>
        <div v-for="(s,i) in samples" :key="i" class="cpv-sample-card">
          <div class="cpv-sample-split">
            <div class="cpv-sample-col">
              <div class="cpv-sample-head"><span class="cpv-sample-title">输入</span><button class="cpv-copy-btn" @click="copyText(s.inputData)">复制</button></div>
              <pre>{{ s.inputData }}</pre>
            </div>
            <div class="cpv-sample-col">
              <div class="cpv-sample-head"><span class="cpv-sample-title">输出</span><button class="cpv-copy-btn" @click="copyText(s.outputData)">复制</button></div>
              <pre>{{ s.outputData }}</pre>
            </div>
          </div>
        </div>
      </div>
    </div>
    <div class="cpv-right">
      <div class="cpv-editor-toolbar">
        <div class="cpv-editor-actions">
          <el-button type="primary" @click="$emit('submit')" :loading="submitting">提交</el-button>
        </div>
      </div>
      <div class="cpv-editor-card">
        <CodeEditor v-model="codeProxy" :lang="language" :cache-key="'contest-' + (problem?.id || '')" @update:lang="$emit('update:language', $event)" />
        <div class="cpv-test-panel">
          <div class="cpv-test-card" v-if="showTest">
            <div class="cpv-test-split">
              <div class="cpv-test-col">
                <div class="cpv-test-label">输入</div>
                <textarea v-model="testInput" class="cpv-test-textarea" placeholder="输入测试数据..."></textarea>
              </div>
              <div class="cpv-test-col">
                <div class="cpv-test-label">输出</div>
                <div class="cpv-test-output" v-if="testOutput !== null">
                  <pre>{{ testOutput }}</pre>
                </div>
                <div class="cpv-test-placeholder" v-else>点击运行查看输出</div>
              </div>
            </div>
            <div class="cpv-test-actions">
              <span class="cpv-test-meta" v-if="testTime != null">{{ testTime }}ms / {{ testMem }}</span>
              <el-button @click="runTest" :loading="running" size="small">▶ 运行</el-button>
            </div>
          </div>
          <div class="cpv-test-bar" @click="showTest = !showTest">
            <span class="cpv-test-toggle">{{ showTest ? '收起自测 ▲' : '自测' }}</span>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch, onUnmounted } from 'vue'
import CodeEditor from '@/components/CodeEditor.vue'
import MarkdownViewer from '@/components/MarkdownViewer.vue'
import { ElMessage } from 'element-plus'
import api from '@/api/index'

const props = defineProps({
  problem: Object,
  samples: Array,
  language: String,
  code: String,
  submitting: Boolean
})

const emit = defineEmits(['back', 'submit', 'update:language', 'update:code'])

// Resizable split
const splitLeft = ref(1); const splitRight = ref(1)
const splitRef = ref(null)
const dragging = ref(false)

function startDrag(e) {
  e.preventDefault()
  dragging.value = true
  document.addEventListener('mousemove', onDrag)
  document.addEventListener('mouseup', stopDrag)
}
function onDrag(e) {
  if (!dragging.value || !splitRef.value) return
  const rect = splitRef.value.getBoundingClientRect()
  const x = e.clientX - rect.left
  const total = rect.width
  const ratio = Math.max(0.3, Math.min(0.7, x / total))
  splitLeft.value = ratio
  splitRight.value = 1 - ratio
}
function stopDrag() { dragging.value = false; document.removeEventListener('mousemove', onDrag); document.removeEventListener('mouseup', stopDrag) }
onUnmounted(() => { document.removeEventListener('mousemove', onDrag); document.removeEventListener('mouseup', stopDrag) })

const codeProxy = computed({
  get: () => props.code,
  set: (v) => emit('update:code', v)
})

// Self-test
const showTest = ref(false)
const testInput = ref('')
const testOutput = ref(null)
const testTime = ref(null)
const testMem = ref(null)
const running = ref(false)

// 切换题目时重置自测状态
watch(() => props.problem, () => {
  showTest.value = false
  testInput.value = ''
  testOutput.value = null
  testTime.value = null
  testMem.value = null
})

async function runTest() {
  if (!props.code || !props.code.trim()) { ElMessage.warning('请输入代码'); return }
  running.value = true
  testOutput.value = null
  testTime.value = null
  testMem.value = null
  try {
    const res = await api.post('/submission/run', {
      language: props.language,
      code: props.code,
      input: testInput.value
    })
    testOutput.value = res.output || '(无输出)'
    testTime.value = res.timeUsed
    testMem.value = res.memoryUsed ? (res.memoryUsed >= 1024 ? (res.memoryUsed/1024).toFixed(1)+'MB' : res.memoryUsed+'KB') : '-'
  } catch (e) {
    testOutput.value = e?.response?.data || '运行失败'
  }
  running.value = false
}

const diffType = computed(() => ({ EASY: 'success', MEDIUM: 'warning', HARD: 'danger' }[props.problem?.difficulty] || ''))
const diffLabel = computed(() => ({ EASY: '简单', MEDIUM: '中等', HARD: '困难' }[props.problem?.difficulty] || ''))

function fmtMem(m) { return m && m >= 1024 ? (m / 1024).toFixed(0) + 'MB' : (m || 256) + 'KB' }

async function copyText(text) {
  try { await navigator.clipboard.writeText(text); ElMessage.success('已复制') } catch (e) { ElMessage.error('复制失败') }
}
</script>

<style scoped>
.cpv-split {
  display: grid;
  flex: 1;
  min-height: 0;
  overflow: hidden;
  position: relative;
}
.cpv-divider {
  position: absolute; top: 0; bottom: 0;
  left: 50%; width: 6px; margin-left: -3px;
  cursor: col-resize; z-index: 10;
  background: transparent; transition: background 0.15s;
}
.cpv-divider:hover { background: var(--color-accent); }
.cpv-left {
  overflow-y: auto;
  padding: 20px;
  border-right: 1px solid var(--color-border);
}
.cpv-right {
  display: flex;
  flex-direction: column;
  overflow: hidden;
  padding: 0;
}
.cpv-editor-card {
  display: flex; flex-direction: column; flex: 1;
  border: 1px solid var(--color-border); border-radius: var(--radius-md);
  overflow: hidden; min-height: 0;
}
.cpv-editor-card :deep(.code-editor-wrapper) {
  border: none; border-radius: 0; flex: 1; min-height: 0;
  display: flex; flex-direction: column;
}
.cpv-editor-card :deep(.code-editor-wrapper .editor-header) { flex-shrink: 0; }
.cpv-back {
  background: none; border: none;
  font-family: var(--font-ui); font-size: 13px;
  color: var(--color-muted); cursor: pointer; padding: 0; margin-bottom: 8px;
}
.cpv-back:hover { color: var(--color-accent); }
.cpv-title { font-size: 20px; font-weight: 700; margin: 0 0 8px; }
.cpv-meta { display: flex; align-items: center; gap: 12px; font-size: 13px; color: var(--color-muted); margin-bottom: 16px; }
.cpv-section { margin-bottom: 16px; }
.cpv-section-label { font-size: 14px; font-weight: 700; color: var(--color-accent); margin-bottom: 6px; }
.cpv-io { padding: 12px; border: 1px solid var(--color-border); border-left: 3px solid var(--color-accent); border-radius: 6px; background: var(--color-card); }
.cpv-code { font-family: var(--font-mono); font-size: 14px; color: var(--color-text-secondary); white-space: pre-wrap; }
.cpv-samples { margin-top: 16px; padding-top: 16px; border-top: 1px solid var(--color-border); }
.cpv-sample-card {
  background: var(--color-card); border: 1px solid var(--color-border);
  border-radius: 8px; margin-bottom: 12px; overflow: hidden;
}
.cpv-sample-split { display: grid; grid-template-columns: 1fr 1fr; }
.cpv-sample-col {
  padding: 12px;
  border-right: 1px solid var(--color-border-light);
}
.cpv-sample-col:last-child { border-right: none; }
.cpv-sample-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px; }
.cpv-sample-title {
  font-size: 12px; font-weight: 700; color: var(--color-muted);
  text-transform: uppercase; letter-spacing: 1px;
}
.cpv-sample-col pre {
  background: var(--color-bg); padding: 10px 12px; border-radius: 6px;
  font-family: var(--font-mono); font-size: 13px; line-height: 1.6;
  white-space: pre-wrap; word-break: break-all; margin: 0;
}
.cpv-copy-btn {
  padding: 2px 8px; background: none; border: 1px solid var(--color-border); border-radius: 4px;
  font-size: 11px; color: var(--color-muted); cursor: pointer;
}
.cpv-copy-btn:hover { border-color: var(--color-accent); color: var(--color-accent); }
.cpv-editor-toolbar {
  display: flex; align-items: center; justify-content: flex-end;
  padding: 8px 0 8px 0;
  flex-shrink: 0;
}

/* Self-test panel */
.cpv-test-panel { flex-shrink: 0; }
.cpv-test-card { padding: 12px; background: var(--color-card); }
.cpv-test-split { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; margin-bottom: 10px; }
.cpv-test-label { font-size: 12px; font-weight: 700; color: var(--color-muted); margin-bottom: 4px; }
.cpv-test-textarea {
  width: 100%; height: 100px; padding: 8px; resize: vertical;
  border: 1px solid var(--color-border); border-radius: 6px;
  font-family: var(--font-mono); font-size: 13px; background: var(--color-bg);
  color: var(--color-text); outline: none;
}
.cpv-test-textarea:focus { border-color: var(--color-accent); }
.cpv-test-output {
  min-height: 100px; padding: 8px;
  border: 1px solid var(--color-border); border-radius: 6px;
  background: var(--color-bg);
}
.cpv-test-output pre {
  font-family: var(--font-mono); font-size: 13px;
  white-space: pre-wrap; word-break: break-all; margin: 0;
}
.cpv-test-placeholder {
  min-height: 100px; display: flex; align-items: center; justify-content: center;
  color: var(--color-muted); font-size: 13px;
  border: 1px solid var(--color-border); border-radius: 6px;
}
.cpv-test-actions { display: flex; align-items: center; justify-content: flex-end; gap: 12px; }
.cpv-test-meta { font-size: 12px; color: var(--color-muted); }
.cpv-test-bar {
  padding: 4px 12px; cursor: pointer;
  text-align: left; border-top: 1px solid var(--color-border-light);
}
.cpv-test-toggle {
  display: inline-block;
  padding: 4px 12px; border-radius: 4px;
  font-size: 12px; color: var(--color-muted);
  transition: all var(--duration-fast); user-select: none;
  border: 1px solid var(--color-border);
}
.cpv-test-toggle:hover { border-color: var(--color-accent); color: var(--color-accent); }
.cpv-test-bar:hover .cpv-test-toggle { color: var(--color-text); }
</style>
