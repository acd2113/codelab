<template>
  <div class="code-editor-wrapper">
    <div class="editor-header" v-if="showLang">
      <el-select :model-value="language" @change="switchLanguage" size="small" style="width: 120px;" >
        <el-option label="Java" value="java" />
        <el-option label="C++" value="cpp" />
        <el-option label="C" value="c" />
        <el-option label="Python" value="python" />
        <el-option label="Go" value="go" />
      </el-select>
    </div>
    <VueMonacoEditor v-model:value="code" :language="language" :theme="editorTheme"
      :options="editorOptions" height="100%" @change="handleChange" />
    <div class="editor-footer">{{ code.length }} / 65536 字符</div>
  </div>
</template>

<script setup>
import { ref, reactive, watch, onMounted, onUnmounted, computed } from 'vue'
import '@/utils/monaco-setup'
import { VueMonacoEditor } from '@guolao/vue-monaco-editor'
import { useTheme } from '@/composables/useTheme'
import { useSettings } from '@/composables/useSettings'

const props = defineProps({ modelValue: { type: String, default: '' }, lang: { type: String, default: 'java' }, showLang: { type: Boolean, default: true }, cacheKey: { type: String, default: '' } })
const emit = defineEmits(['update:modelValue', 'update:lang'])

const cacheKey = props.cacheKey ? `oj-editor-${props.cacheKey}` : 'oj-editor-cache'
const code = ref(props.modelValue)
const language = ref(props.lang)
const { isDark } = useTheme()
const { getEditorTheme, settings } = useSettings()
const editorTheme = computed(() => getEditorTheme(isDark.value))
const codeCache = reactive({ java: '', cpp: '', c: '', python: '', go: '' })

function loadCache() {
  try {
    const raw = sessionStorage.getItem(cacheKey)
    if (raw) {
      const data = JSON.parse(raw)
      if (data.language) language.value = data.language
      if (data.codes) Object.assign(codeCache, data.codes)
    }
  } catch(e) {}
}
function saveCache() {
  try {
    sessionStorage.setItem(cacheKey, JSON.stringify({ language: language.value, codes: { ...codeCache } }))
  } catch(e) {}
}

const templates = {
  java: 'import java.util.*;\n\npublic class Main {\n    public static void main(String[] args) {\n        Scanner sc = new Scanner(System.in);\n        // Your code here\n    }\n}\n',
  cpp: '#include <iostream>\nusing namespace std;\n\nint main() {\n    // Your code here\n    return 0;\n}\n',
  c: '#include <stdio.h>\n\nint main() {\n    // Your code here\n    return 0;\n}\n',
  python: '# Your code here\n',
  go: 'package main\n\nimport "fmt"\n\nfunc main() {\n    // Your code here\n}\n'
}

const editorOptions = computed(() => ({
  minimap: { enabled: false },
  fontSize: settings.editor.fontSize,
  fontFamily: "'JetBrains Mono', monospace",
  lineNumbers: 'on',
  scrollBeyondLastLine: false,
  automaticLayout: true,
  tabSize: settings.editor.tabSize,
  wordWrap: settings.editor.wordWrap
}))

watch(() => props.modelValue, (v) => {
  code.value = v
  if (!v || !v.trim()) {
    // 新题目 — 仅重置当前语言缓存，保留其他语言
    codeCache[language.value] = ''
    code.value = templates[language.value] || ''
    codeCache[language.value] = code.value
    emit('update:modelValue', code.value)
  }
})
watch(() => props.lang, (v) => { language.value = v })

function handleChange(v) {
  codeCache[language.value] = v
  saveCache()
  emit('update:modelValue', v)
}

function switchLanguage(newLang) {
  codeCache[language.value] = code.value
  saveCache()
  const cached = codeCache[newLang]
  if (cached && cached.trim()) {
    code.value = cached
  } else {
    code.value = templates[newLang] || ''
    codeCache[newLang] = code.value
  }
  language.value = newLang
  emit('update:lang', newLang)
  emit('update:modelValue', code.value)
}

onMounted(() => {
  loadCache()
  const cached = codeCache[language.value]
  if (props.modelValue && props.modelValue.trim()) {
    code.value = props.modelValue
    codeCache[language.value] = props.modelValue
  } else if (cached && cached.trim()) {
    code.value = cached
  } else {
    code.value = templates[language.value] || ''
    codeCache[language.value] = code.value
  }
  if (code.value) emit('update:modelValue', code.value)
  if (language.value !== props.lang) emit('update:lang', language.value)
  saveCache()
})
</script>

<style scoped>
.code-editor-wrapper { border: 1px solid var(--color-border); border-radius: var(--radius-md); overflow: hidden; display: flex; flex-direction: column; min-height: 400px; height: 100%; }
.editor-header { display: flex; align-items: center; justify-content: space-between; padding: 8px 12px; background: var(--color-bg); border-bottom: 1px solid var(--color-border); }
.editor-footer { padding: 4px 12px; font-size: 12px; color: var(--color-text-muted); text-align: right; background: var(--color-bg); border-top: 1px solid var(--color-border); }
</style>
