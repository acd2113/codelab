<template>
  <el-dialog v-model="visible" title="插入代码块" width="800px" @close="handleClose" destroy-on-close>
    <div class="cb-lang-bar">
      <span>选择语言：</span>
      <el-select v-model="language" size="small" style="width:160px" placeholder="语言">
        <el-option v-for="l in languages" :key="l.value" :label="l.label" :value="l.value" />
      </el-select>
    </div>
    <div class="cb-editor-wrapper">
      <VueMonacoEditor v-model:value="code" :language="monacoLang" theme="vs-dark"
        :options="editorOptions" height="360px" />
    </div>
    <template #footer>
      <el-button @click="handleClose">取消</el-button>
      <el-button type="primary" @click="handleConfirm" :disabled="!code.trim()">插入</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, computed } from 'vue'
import '@/utils/monaco-setup'
import { VueMonacoEditor } from '@guolao/vue-monaco-editor'

const props = defineProps({
  show: Boolean,
})

const emit = defineEmits(['close', 'confirm'])

const visible = computed({ get: () => props.show, set: (v) => { if (!v) emit('close') } })
const code = ref('')
const language = ref('java')

const editorOptions = {
  minimap: { enabled: false }, fontSize: 14,
  fontFamily: "'JetBrains Mono', monospace", lineNumbers: 'on',
  scrollBeyondLastLine: false, automaticLayout: true, tabSize: 4,
}

const languages = [
  { label: 'Java', value: 'java' },
  { label: 'C++', value: 'cpp' },
  { label: 'Python', value: 'python' },
  { label: 'JavaScript', value: 'javascript' },
  { label: 'TypeScript', value: 'typescript' },
  { label: 'SQL', value: 'sql' },
  { label: 'HTML', value: 'html' },
  { label: 'CSS', value: 'css' },
  { label: 'JSON', value: 'json' },
  { label: 'XML', value: 'xml' },
  { label: 'Shell', value: 'shell' },
  { label: 'Markdown', value: 'markdown' },
  { label: 'YAML', value: 'yaml' },
  { label: 'Go', value: 'go' },
  { label: 'Rust', value: 'rust' },
  { label: '纯文本', value: 'plaintext' },
]

const monacoLang = computed(() => {
  const map = { cpp: 'cpp', java: 'java', python: 'python', javascript: 'javascript', typescript: 'typescript', sql: 'sql', html: 'html', css: 'css', json: 'json', xml: 'xml', shell: 'shell', markdown: 'markdown', yaml: 'yaml', go: 'go', rust: 'rust' }
  return map[language.value] || 'plaintext'
})

function handleConfirm() {
  emit('confirm', { code: code.value, language: language.value })
  code.value = ''
  language.value = 'java'
}

function handleClose() {
  emit('close')
}
</script>

<style scoped>
.cb-lang-bar { display: flex; align-items: center; gap: 8px; margin-bottom: 12px; font-size: 13px; color: #64748b; }
.cb-editor-wrapper { border: 1px solid #e5e7eb; border-radius: 4px; overflow: hidden; }
</style>
