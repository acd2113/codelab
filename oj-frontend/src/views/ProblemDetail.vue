<template>
  <div class="page-container" v-loading="loading">
    <!-- Top bar: back + meta -->
    <div class="detail-top-bar">
      <el-button link @click="$router.back()">&larr; 返回</el-button>
      <div class="problem-meta" v-if="problem.id">
        <el-tag :type="diffType" size="small">{{ diffLabel }}</el-tag>
        <span>时间限制: {{ problem.timeLimit || 1000 }}ms</span>
        <span>内存限制: {{ Math.round((problem.memoryLimit || 262144) / 1024) || 256 }}MB</span>
      </div>
    </div>

    <div class="title-row">
      <h1 class="problem-title">{{ problem?.title || '加载中...' }}</h1>
      <span class="header-spacer"></span>
      <span class="action-links">
        <span class="action-link" @click="copyMarkdown">复制 Markdown</span>
        <span class="action-sep">|</span>
        <span class="action-link" :class="{ active: !zhMode }" @click="zhMode = false">英</span>
        <span class="action-link" :class="{ active: zhMode }" @click="zhMode = true">中</span>
        <span class="action-sep">|</span>
        <span class="action-link" @click="enterIdeMode">进入 IDE 模式</span>
      </span>
      <button class="bookmark-btn" :class="{ bookmarked }"
              @click="handleBookmark"
              :disabled="!userStore.isLoggedIn || bookmarkLoading"
              :title="userStore.isLoggedIn ? (bookmarked ? '取消收藏' : '收藏题目') : '请先登录'">
        <span class="bookmark-star">{{ bookmarked ? '★' : '☆' }}</span>
        <span class="bookmark-label">{{ bookmarked ? '已收藏' : '收藏' }}</span>
      </button>
      <button class="bookmark-btn list-btn" @click="showListPicker = true" :disabled="!userStore.isLoggedIn" :title="userStore.isLoggedIn ? '加入题单' : '请先登录'">
        <span class="bookmark-star">📋</span>
        <span class="bookmark-label">加入题单</span>
      </button>
      <el-button @click="startDiscussion" type="primary" size="small">发起讨论</el-button>
    </div>

    <el-dialog v-model="showListPicker" title="加入题单" width="480px" @open="loadListPicker">
      <div v-if="pickerLists.length === 0" style="text-align:center;padding:20px;color: var(--color-muted);">暂无题单</div>
      <div v-for="li in pickerLists" :key="li.id" class="picker-list-item" style="display:flex;justify-content:space-between;align-items:center;padding:10px 0;border-bottom:1px solid var(--color-border);">
        <span>{{ li.name }}</span>
        <el-button size="small" :type="li.inList ? 'success' : 'default'" @click="toggleToList(li)">{{ li.inList ? '已加入' : '加入' }}</el-button>
      </div>
      <div style="margin-top:12px; display:flex; gap:8px;">
        <el-input v-model="newListName" placeholder="新题单名称" size="small" style="flex:1" />
        <el-button size="small" type="primary" @click="createAndAdd" :disabled="!newListName.trim()">创建并添加</el-button>
      </div>
      <template #footer><el-button @click="showListPicker = false">完成</el-button></template>
    </el-dialog>

    <!-- Tab navigation (hidden in IDE mode) -->
    <nav class="detail-tabs" v-if="!ideMode">
      <button class="detail-tab" :class="{ active: activeTab === 'desc' }" @click="switchTab('desc')">
        题目描述
      </button>
      <button class="detail-tab" :class="{ active: activeTab === 'submit' }" @click="switchTab('submit')">
        提交答案
      </button>
      <button class="detail-tab" :class="{ active: activeTab === 'solutions' }" @click="switchTab('solutions'); loadSolutions()">
        题解 <span v-if="solutionCount">({{ solutionCount }})</span>
      </button>
    </nav>

    <!-- Normal mode -->
    <template v-if="!ideMode">
      <section v-if="activeTab === 'desc'" class="tab-content animate-in">
        <div class="desc-layout">
          <div class="desc-main">
            <div class="card" :class="{ 'zh-font': zhMode }">
              <div class="proposition" v-if="pDesc">
                <div class="prop-label">题目描述</div>
                <MarkdownViewer :text="pDesc" />
              </div>
              <div class="proposition proposition-io" v-if="pInputDesc">
                <div class="prop-label io-label">输入格式</div>
                <MarkdownViewer :text="pInputDesc" />
              </div>
              <div class="proposition proposition-io" v-if="pOutputDesc">
                <div class="prop-label io-label">输出格式</div>
                <MarkdownViewer :text="pOutputDesc" />
              </div>
              <div v-if="samples.length" class="samples-section">
                <h3>样例</h3>
                <div v-for="(s, i) in samples" :key="i" class="sample-block">
                  <div class="sample-io">
                    <div class="sample-col">
                      <div class="sample-col-head"><strong>输入</strong><button class="copy-btn" @click="copyText(s.inputData)">复制</button></div>
                      <pre>{{ s.inputData }}</pre>
                    </div>
                    <div class="sample-col">
                      <div class="sample-col-head"><strong>输出</strong><button class="copy-btn" @click="copyText(s.outputData)">复制</button></div>
                      <pre>{{ s.outputData }}</pre>
                    </div>
                  </div>
                  <div v-if="s.explanation" class="sample-explanation">
                    <span class="explanation-label">说明</span>
                    <span>{{ s.explanation }}</span>
                  </div>
                </div>
              </div>
              <div class="proposition proposition-io" v-if="pConstraints" style="margin-top:16px">
                <div class="prop-label io-label">数据范围</div>
                <MarkdownViewer :text="pConstraints" />
              </div>
            </div>
          </div>
          <aside class="desc-sidebar" v-if="recommendations.length > 0 || userStore.isLoggedIn">
            <div class="card sidebar-card">
              <h3 class="sidebar-title">推荐题目</h3>
              <div v-if="recommendations.length === 0 && userStore.isLoggedIn" style="text-align:center;padding:16px;color:var(--color-muted);font-size:13px;">
                暂无推荐
              </div>
              <router-link v-for="r in recommendations" :key="r.id" :to="`/problem/${r.id}`" class="rec-item">
                <div class="rec-top">
                  <span class="rec-title">{{ r.title }}</span>
                  <el-tag :type="r.difficulty === 'EASY' ? 'success' : r.difficulty === 'MEDIUM' ? 'warning' : 'danger'" size="small">{{ r.difficulty === 'EASY' ? '简单' : r.difficulty === 'MEDIUM' ? '中等' : '困难' }}</el-tag>
                </div>
                <div class="rec-tags" v-if="r.tags">
                  <span v-for="t in r.tags.split(',').slice(0,3)" :key="t" class="rec-tag">{{ t.trim() }}</span>
                </div>
                <div class="rec-pass" v-if="r.passRate != null">
                  <span class="pass-bar"><span class="pass-fill" :style="{width: r.passRate + '%'}"></span></span>
                  <span class="pass-text">{{ r.passRate }}% 通过</span>
                </div>
              </router-link>
              <div v-if="!userStore.isLoggedIn" style="text-align:center;padding:16px;color:var(--color-muted);font-size:13px;">
                <router-link to="/login">登录</router-link> 后查看推荐
              </div>
            </div>
          </aside>
        </div>
      </section>

      <!-- 题解 -->
      <section v-if="activeTab === 'solutions'" class="tab-content animate-in">
        <div class="card sol-card">
          <div class="sol-head">
            <span class="sol-count">共 {{ solutions.length }} 篇题解</span>
            <el-button size="small" type="primary" @click="openSolutionEditor" :disabled="!userStore.isLoggedIn">写题解</el-button>
          </div>
          <div class="sol-list">
            <div v-if="solutions.length === 0" class="sol-empty">暂无题解</div>
            <div v-for="(s, i) in solutions" :key="s.id" class="sol-row" @click="readSolution(s)">
              <span class="sol-num">{{ i + 1 }}</span>
              <div class="sol-main">
                <span class="sol-title">{{ s.title }}</span>
                <span class="sol-preview">{{ stripMd(s.content) }}</span>
                <span class="sol-meta">{{ s.username }} &middot; {{ fmtDate(s.createTime) }}</span>
              </div>
              <div class="sol-actions" @click.stop>
                <button class="sol-like" @click="likeSolutionAction(s)" :disabled="!userStore.isLoggedIn" :title="userStore.isLoggedIn?'点赞':'请先登录'">
                  <el-icon :size="14"><CaretTop /></el-icon><span>{{ s.likeCount || 0 }}</span>
                </button>
                <button v-if="Number(userStore.userId) === s.userId" class="sol-del" @click="handleDeleteSolution(s)" title="删除">删</button>
              </div>
            </div>
          </div>
        </div>
      </section>

      <!-- 题解弹窗 -->
      <el-dialog title="写题解" v-model="solutionDialogVisible" width="700px" append-to-body>
        <el-form :model="solutionForm" label-width="80px">
          <el-form-item label="标题"><el-input v-model="solutionForm.title" placeholder="如：双指针解法" /></el-form-item>
          <el-form-item label="内容">
            <el-input v-model="solutionForm.content" type="textarea" rows="12" placeholder="支持 Markdown 格式" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="solutionDialogVisible=false">取消</el-button>
          <el-button type="primary" @click="handleSaveSolution">发布</el-button>
        </template>
      </el-dialog>

      <section v-if="activeTab === 'submit'" class="tab-content animate-in submit-page">
        <div class="card submit-card">
          <CodeEditor v-model="code" :lang="language" :cache-key="route.params.id" @update:lang="language = $event" />
          <div class="submit-bar">
            <span class="submit-hint" v-if="!userStore.isLoggedIn">
              请先<router-link to="/login">登录</router-link>后提交
            </span>
            <span class="submit-hint" v-else>
              提交即视为同意遵守平台规范
            </span>
            <div class="submit-buttons">
              <el-button @click="handleRunTest" :loading="running" :disabled="!code.trim()">运行测试</el-button>
              <el-button type="primary" size="large" @click="handleSubmit" :loading="submitting" :disabled="!userStore.isLoggedIn">
                提交代码
              </el-button>
            </div>
          </div>
          <div class="test-result" v-if="testOutput !== null">
            <div class="test-result-header">
              <span class="test-result-title">运行结果</span>
              <span class="test-result-meta" v-if="testTime != null">{{ testTime }}ms / {{ testMem || '-' }}</span>
            </div>
            <pre class="test-result-output">{{ testOutput }}</pre>
          </div>
        </div>
      </section>
    </template>

    <!-- IDE mode: fullscreen split pane -->
    <div v-else class="ide-split">
      <button class="ide-close" @click="ideMode = false" title="退出 IDE 模式">&times;</button>
      <div class="ide-left card" :class="{ 'zh-font': zhMode }">
        <div class="proposition" v-if="pDesc">
          <div class="prop-label">题目描述</div>
          <MarkdownViewer :text="pDesc" />
        </div>
        <div class="proposition proposition-io" v-if="pInputDesc">
          <div class="prop-label io-label">输入格式</div>
          <MarkdownViewer :text="pInputDesc" />
        </div>
        <div class="proposition proposition-io" v-if="pOutputDesc">
          <div class="prop-label io-label">输出格式</div>
          <MarkdownViewer :text="pOutputDesc" />
        </div>
        <div v-if="samples.length" class="samples-section">
          <h3>样例</h3>
          <div v-for="(s, i) in samples" :key="i" class="sample-block">
            <div class="sample-io">
              <div class="sample-col">
                <div class="sample-col-head"><strong>输入</strong><button class="copy-btn" @click="copyText(s.inputData)">复制</button></div>
                <pre>{{ s.inputData }}</pre>
              </div>
              <div class="sample-col">
                <div class="sample-col-head"><strong>输出</strong><button class="copy-btn" @click="copyText(s.outputData)">复制</button></div>
                <pre>{{ s.outputData }}</pre>
              </div>
            </div>
            <div v-if="s.explanation" class="sample-explanation">
              <span class="explanation-label">说明</span>
              <span>{{ s.explanation }}</span>
            </div>
          </div>
        </div>
        <div class="proposition proposition-io" v-if="pConstraints" style="margin-top:16px">
          <div class="prop-label io-label">数据范围</div>
          <MarkdownViewer :text="pConstraints" />
        </div>
      </div>
      <div class="ide-right card">
        <CodeEditor v-model="code" :lang="language" :cache-key="route.params.id" @update:lang="language = $event" />
        <div class="submit-bar">
          <el-button @click="handleRunTest" :loading="running" :disabled="!code.trim()">运行测试</el-button>
          <el-button type="primary" size="large" @click="handleSubmit" :loading="submitting" :disabled="!userStore.isLoggedIn">
            提交代码
          </el-button>
        </div>
        <div class="test-result" v-if="testOutput !== null">
          <div class="test-result-header">
            <span class="test-result-title">运行结果</span>
            <span class="test-result-meta" v-if="testTime != null">{{ testTime }}ms / {{ testMem || '-' }}</span>
          </div>
          <pre class="test-result-output">{{ testOutput }}</pre>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { useAppStore } from '@/stores/app'
import { getProblem, getSampleIO, recommendProblems } from '@/api/problem'
import { submit, runCode } from '@/api/submission'
import { listPosts, createPost, deletePost, likePost } from '@/api/discussion'
import CodeEditor from '@/components/CodeEditor.vue'
import MarkdownViewer from '@/components/MarkdownViewer.vue'
import { toggleBookmark, checkBookmark } from '@/api/bookmark'
import { checkLists, addProblem, removeProblem, createList } from '@/api/problemlist'
import { CaretTop } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'

const route = useRoute(); const router = useRouter(); const userStore = useUserStore(); const appStore = useAppStore()
const problem = ref({}); const samples = ref([]); const loading = ref(true)
const recommendations = ref([])
const submitting = ref(false); const running = ref(false); const testOutput = ref(null); const testTime = ref(null); const testMem = ref(null); const code = ref(''); const language = ref('java')
const activeTab = ref(route.query.tab || 'desc')
function switchTab(tab) { activeTab.value = tab; router.replace({ query: { tab } }) }
watch(() => route.query.tab, t => { if (t && t !== activeTab.value) activeTab.value = t })
const ideMode = ref(false)
const zhMode = ref(false)
const bookmarked = ref(false)
const bookmarkLoading = ref(false)

const hasZh = computed(() => problem.value?.descriptionZh || problem.value?.inputDescZh || problem.value?.outputDescZh)
const hasEn = computed(() => problem.value?.description || problem.value?.inputDesc || problem.value?.outputDesc)

const pDesc = computed(() => {
  if (zhMode.value && problem.value?.descriptionZh) return problem.value.descriptionZh
  if (!zhMode.value && problem.value?.description) return problem.value.description
  return problem.value?.descriptionZh || problem.value?.description || ''
})
const pInputDesc = computed(() => {
  if (zhMode.value && problem.value?.inputDescZh) return problem.value.inputDescZh
  if (!zhMode.value && problem.value?.inputDesc) return problem.value.inputDesc
  return problem.value?.inputDescZh || problem.value?.inputDesc || ''
})
const pOutputDesc = computed(() => {
  if (zhMode.value && problem.value?.outputDescZh) return problem.value.outputDescZh
  if (!zhMode.value && problem.value?.outputDesc) return problem.value.outputDesc
  return problem.value?.outputDescZh || problem.value?.outputDesc || ''
})
const pConstraints = computed(() => {
  if (zhMode.value && problem.value?.constraintsZh) return problem.value.constraintsZh
  if (!zhMode.value && problem.value?.constraints) return problem.value.constraints
  return problem.value?.constraintsZh || problem.value?.constraints || ''
})

// Persist zhMode per problem
watch(zhMode, (val) => {
  if (problem.value?.id) localStorage.setItem(`oj-lang-${problem.value.id}`, val ? 'zh' : 'en')
})

// Use defaultLang from problem, fallback to auto-detect, then localStorage
watch(() => problem.value?.id, () => {
  const pid = problem.value?.id
  const saved = pid ? localStorage.getItem(`oj-lang-${pid}`) : null
  if (saved === 'zh') { zhMode.value = true; return }
  if (saved === 'en') { zhMode.value = false; return }
  if (problem.value?.defaultLang === 'zh') zhMode.value = true
  else if (problem.value?.defaultLang === 'en') zhMode.value = false
  else if (hasZh.value && !hasEn.value) zhMode.value = true
  else zhMode.value = false
}, { immediate: true })
const showListPicker = ref(false)
const pickerLists = ref([])
const newListName = ref('')
// 题解
const solutions = ref([]); const solutionCount = ref(0)
const solutionDialogVisible = ref(false); const solutionForm = ref({ title: '', content: '' })

async function loadSolutions() {
  try { const res = await listPosts({ type: 'SHARE', problemId: Number(route.params.id) }); solutions.value = res.posts || []; solutionCount.value = solutions.value.length } catch(e){ console.error('加载题解失败:', e) }
}
function openSolutionEditor() { solutionForm.value = { title: '', content: '' }; solutionDialogVisible.value = true }
async function handleSaveSolution() {
  if (!solutionForm.value.title || !solutionForm.value.content) { ElMessage.warning('标题和内容不能为空'); return }
  try {
    await createPost({ type: 'SHARE', problemId: Number(route.params.id), title: solutionForm.value.title, content: solutionForm.value.content, userId: Number(userStore.userId) })
    ElMessage.success('发布成功'); solutionDialogVisible.value = false; loadSolutions()
  } catch(e){ ElMessage.error('发布失败') }
}
async function likeSolutionAction(s) {
  try { const r = await likePost(s.id); s.likeCount = r.likeCount || (s.likeCount + 1) } catch(e){ console.error('点赞题解失败:', e) }
}
async function handleDeleteSolution(s) {
  try { await ElMessageBox.confirm('确定删除此题解？', '确认', { type: 'warning' }); await deletePost(s.id); ElMessage.success('已删除'); loadSolutions() } catch(e){ console.error('删除题解失败:', e) }
}
function readSolution(s) { router.push(`/discussion/${s.id}`) }
function fmtDate(t) { if (!t) return ''; const d = new Date(t); return `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}` }
function stripMd(text) { if (!text) return ''; return text.replace(/[#*`>\[\]()!_~]/g,'').replace(/\n+/g,' ').substring(0,120) }

async function loadListPicker() {
  if (!userStore.isLoggedIn) return
  try {
    const res = await checkLists(userStore.userId, problem.value.id)
    pickerLists.value = res.lists || []
  } catch (e) { console.error('加载题单选择器失败:', e) }
}

async function toggleToList(li) {
  try {
    if (li.inList) {
      await removeProblem(li.id, problem.value.id)
      li.inList = false
      ElMessage.success('已从题单移除')
    } else {
      await addProblem(li.id, problem.value.id)
      li.inList = true
      ElMessage.success('已加入题单')
    }
  } catch (e) { console.error('切换题单失败:', e) }
}

async function createAndAdd() {
  try {
    const res = await createList({ userId: userStore.userId, name: newListName.value.trim() })
    await addProblem(res.id, problem.value.id)
    ElMessage.success('已创建题单并添加')
    newListName.value = ''
    await loadListPicker()
  } catch (e) { console.error('创建题单失败:', e) }
}

const diffType = computed(() => ({ EASY: 'success', MEDIUM: 'warning', HARD: 'danger' }[problem.value.difficulty] || ''))
const diffLabel = computed(() => ({ EASY: '简单', MEDIUM: '中等', HARD: '困难' }[problem.value.difficulty] || ''))

function formatText(t) { return (t || '').replace(/\n/g, '<br>') }

async function copyText(text) {
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success('已复制')
  } catch (e) {
    ElMessage.error('复制失败')
  }
}

function buildSampleText() {
  if (!samples.value.length) return ''
  return samples.value.map((s, i) => `\n样例${i + 1}：\n输入：\n${s.inputData}\n输出：\n${s.outputData}`).join('')
}

function copyMarkdown() {
  const md = `# ${problem.value.title}\n\n${problem.value.description || ''}\n\n## 输入格式\n\n${problem.value.inputDesc || ''}\n\n## 输出格式\n\n${problem.value.outputDesc || ''}\n\n## 样例\n${buildSampleText()}`
  copyText(md)
}
function copyEn() {
  const en = `${problem.value.title}\n\n${problem.value.description || ''}\n\nInput:\n${problem.value.inputDesc || ''}\n\nOutput:\n${problem.value.outputDesc || ''}\n\nSamples:\n${buildSampleText()}`
  copyText(en)
}
function copyZh() {
  const desc = problem.value.descriptionZh || problem.value.description || ''
  const inp = problem.value.inputDescZh || problem.value.inputDesc || ''
  const out = problem.value.outputDescZh || problem.value.outputDesc || ''
  const zh = `题目：${problem.value.title}\n\n${desc}\n\n输入格式：\n${inp}\n\n输出格式：\n${out}\n\n样例：\n${buildSampleText()}`
  copyText(zh)
}
function enterIdeMode() {
  ideMode.value = !ideMode.value
}
watch(ideMode, (val) => { appStore.immersive = val })
onUnmounted(() => { appStore.immersive = false })

async function handleBookmark() {
  if (!userStore.isLoggedIn) { ElMessage.warning('请先登录'); return }
  bookmarkLoading.value = true
  try {
    const res = await toggleBookmark(problem.value.id)
    bookmarked.value = res.bookmarked
    ElMessage.success(res.bookmarked ? '已收藏' : '已取消收藏')
  } catch (e) { console.error('切换收藏失败:', e) }
  bookmarkLoading.value = false
}

async function handleSubmit() {
  if (!userStore.isLoggedIn) { ElMessage.warning('请先登录'); router.push('/login'); return }
  if (!code.value.trim()) { ElMessage.warning('请输入代码'); return }
  submitting.value = true
  try {
    const id = await submit({ problemId: problem.value.id, userId: userStore.userId, language: language.value, code: code.value, contestId: null })
    router.push(`/submission/${id}`)
  } catch (e) { console.error('提交代码失败:', e) }
  finally { submitting.value = false }
}

async function handleRunTest() {
  if (!code.value.trim()) { ElMessage.warning('请输入代码'); return }
  running.value = true
  testOutput.value = null
  testTime.value = null
  testMem.value = null
  try {
    const res = await runCode({ language: language.value, code: code.value, input: '' })
    testOutput.value = res.output || '(无输出)'
    testTime.value = res.timeUsed
    testMem.value = res.memoryUsed ? (res.memoryUsed >= 1024 ? (res.memoryUsed/1024).toFixed(1)+'MB' : res.memoryUsed+'KB') : '-'
  } catch (e) {
    testOutput.value = e?.response?.data?.output || e?.response?.data || '运行失败'
  }
  running.value = false
}

function startDiscussion() {
  router.push({ path: '/discussion', query: { problemId: route.params.id, problemName: problem.value?.title } })
}

async function loadProblem() {
  loading.value = true
  recommendations.value = []; samples.value = []
  try {
    problem.value = await getProblem(route.params.id)
    samples.value = await getSampleIO(route.params.id)
    if (userStore.isLoggedIn) {
      const r = await checkBookmark(problem.value.id)
      bookmarked.value = r.bookmarked
      try {
        recommendations.value = await recommendProblems(userStore.userId, problem.value.id)
      } catch (e) { console.error('加载推荐题目失败:', e) }
    }
  } catch (e) { console.error('加载题目详情失败:', e) }
  if (activeTab.value === 'solutions') loadSolutions()
  loading.value = false
}
onMounted(() => loadProblem())
watch(() => route.params.id, () => { if (route.params.id) loadProblem() })
</script>

<style scoped>
/* Top bar */
.detail-top-bar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
.problem-meta { display: flex; align-items: center; gap: 16px; font-family: var(--font-ui); font-size: 13px; color: var(--color-muted); }
.title-row { display: flex; align-items: center; margin-bottom: 20px; gap: 16px; }
.problem-title { font-size: 28px; margin-bottom: 0; }
.header-spacer { flex: 1; }

.action-links {
  display: flex;
  align-items: center;
  gap: 8px;
  font-family: var(--font-ui);
  font-size: 13px;
  color: var(--color-muted);
  flex-shrink: 0;
}
.action-link {
  cursor: pointer;
  transition: color var(--duration-fast);
  user-select: none;
}
.action-link:hover { color: var(--color-accent); }
.action-sep { color: var(--color-border); cursor: default; }

.bookmark-btn {
  display: flex; align-items: center; gap: 6px;
  padding: 8px 16px; border: 1px solid var(--color-border);
  border-radius: var(--radius-md); background: var(--color-card);
  cursor: pointer; font-family: var(--font-ui); font-size: 13px;
  color: var(--color-muted); white-space: nowrap; flex-shrink: 0;
  transition: all var(--duration-fast) var(--ease-out);
}
.bookmark-btn:hover { border-color: var(--color-tle); color: var(--color-tle); }
.bookmark-btn:disabled { opacity: 0.5; cursor: not-allowed; }
.bookmark-btn.bookmarked { border-color: var(--color-tle); color: var(--color-tle); background: #fffbeb; }
.bookmark-star { font-size: 18px; line-height: 1; }
.bookmark-label { font-size: 13px; }
.list-btn:hover { border-color: var(--color-accent); color: var(--color-accent); }

/* Tabs */
.detail-tabs { display: flex; gap: 0; border-bottom: 2px solid var(--color-border); margin-bottom: 0; }
.detail-tab {
  padding: 10px 24px;
  font-family: var(--font-display);
  font-size: 15px;
  background: none;
  border: none;
  border-bottom: 2px solid transparent;
  margin-bottom: -2px;
  color: var(--color-muted);
  cursor: pointer;
  transition: color var(--duration-fast), border-color var(--duration-fast);
}
.detail-tab:hover { color: var(--color-text); }
.detail-tab.active { color: var(--color-accent); border-bottom-color: var(--color-accent); }

.tab-content { padding-top: var(--spacing-gap); }

.sol-card { padding: 0; overflow: hidden; }
.sol-head { display: flex; justify-content: space-between; align-items: center; padding: 16px 20px; border-bottom: 1px solid var(--color-border); }
.sol-count { font-size: 14px; font-weight: 600; color: var(--color-text); }
.sol-list { padding: 4px 0; }
.sol-empty { text-align: center; padding: 48px; color: var(--color-muted); font-size: 14px; }
.sol-row { display: flex; align-items: center; gap: 16px; padding: 12px 20px; cursor: pointer; transition: background .12s; }
.sol-row:hover { background: var(--color-bg); }
.sol-num { width: 24px; font-size: 12px; font-weight: 600; color: var(--color-muted); text-align: center; flex-shrink: 0; font-variant-numeric: tabular-nums; }
.sol-main { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 2px; }
.sol-title { font-size: 14px; color: var(--color-text); font-weight: 500; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.sol-preview { font-size: 13px; color: var(--color-muted); line-height: 1.5; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.sol-meta { font-size: 12px; color: var(--color-muted); margin-top: 2px; }
.sol-actions { display: flex; align-items: center; gap: 8px; flex-shrink: 0; }
.sol-like { display: flex; align-items: center; gap: 3px; border: 1px solid var(--color-border); background: none; border-radius: 6px; padding: 4px 10px; font-size: 13px; color: var(--color-muted); cursor: pointer; transition: all .15s; font-variant-numeric: tabular-nums; }
.sol-like:hover:not(:disabled) { color: var(--color-accent); border-color: var(--color-accent); }
.sol-like:disabled { opacity: .4; cursor: default; }
.sol-del { border: none; background: none; font-size: 12px; color: var(--color-muted); cursor: pointer; padding: 4px 6px; border-radius: 4px; }
.sol-del:hover { color: #ef4444; background: rgba(239,68,68,.08); }

/* Proposition blocks */
.proposition { margin-bottom: var(--spacing-item); padding: var(--spacing-card); border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-bg); font-family: var(--font-body); }
.zh-font .proposition { font-family: var(--font-mono); }
.prop-label { font-family: var(--font-ui); font-size: 15px; font-weight: 700; color: var(--color-accent); margin-bottom: 8px; }
.prop-body { line-height: 1.8; }
.proposition-io { border-left: 3px solid var(--color-accent); background: var(--color-card); }
.io-label { font-size: 13px; letter-spacing: 2px; text-transform: uppercase; }
.prop-code { font-family: var(--font-mono); font-size: 14px; color: var(--color-muted); }

/* Samples */
.samples-section { margin-top: var(--spacing-gap); padding-top: var(--spacing-item); border-top: 1px solid var(--color-border); }
.sample-block { margin-top: 8px; }
.sample-io { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
.sample-col-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px; }
.copy-btn {
  padding: 2px 10px;
  background: none;
  border: 1px solid var(--color-border);
  border-radius: 4px;
  font-family: var(--font-ui);
  font-size: 12px;
  color: var(--color-muted);
  cursor: pointer;
  transition: all var(--duration-fast);
}
.copy-btn:hover { border-color: var(--color-accent); color: var(--color-accent); }
.sample-col pre { background: var(--color-bg); padding: 12px; border-radius: var(--radius-md); font-size: 14px; line-height: 1.6; white-space: pre-wrap; word-break: break-all; }
.sample-explanation {
  margin-top: 8px; padding: 8px 12px;
  background: var(--color-accent-light, #eef2ff);
  border-left: 3px solid var(--color-accent);
  border-radius: 4px;
  font-family: var(--font-ui);
  font-size: 13px; color: var(--color-text-secondary, #555);
  line-height: 1.6;
}
.explanation-label { font-weight: 700; margin-right: 8px; color: var(--color-accent); }

/* Description layout with sidebar (F44) */
.desc-layout { display: grid; grid-template-columns: 1fr 280px; gap: var(--spacing-gap); align-items: start; }
.desc-main { min-width: 0; }
.desc-sidebar { position: sticky; top: 80px; }
.sidebar-card { padding: 0; overflow: hidden; }
.sidebar-title { font-family: var(--font-display); font-size: 14px; font-weight: 700; padding: 14px 16px; margin: 0; border-bottom: 1px solid var(--color-border); }
.rec-item {
  display: block; padding: 12px 16px; cursor: pointer; border-bottom: 1px solid var(--color-border-light);
  transition: background .12s; text-decoration: none; color: inherit;
}
.rec-item:hover { background: var(--color-bg); }
.rec-item:last-child { border-bottom: none; }
.rec-top { display: flex; justify-content: space-between; align-items: center; gap: 8px; margin-bottom: 6px; }
.rec-title { font-size: 13px; font-weight: 500; color: var(--color-text); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.rec-tags { display: flex; gap: 4px; flex-wrap: wrap; margin-bottom: 6px; }
.rec-tag {
  font-size: 11px; padding: 1px 6px; background: var(--color-bg);
  border-radius: 3px; color: var(--color-muted); font-family: var(--font-ui);
}
.rec-pass { display: flex; align-items: center; gap: 6px; }
.pass-bar { flex: 1; height: 4px; background: var(--color-border); border-radius: 2px; overflow: hidden; }
.pass-fill { display: block; height: 100%; background: var(--color-accent); border-radius: 2px; transition: width .3s; }
.pass-text { font-size: 11px; color: var(--color-muted); font-variant-numeric: tabular-nums; white-space: nowrap; }

@media (max-width: 900px) {
  .desc-layout { grid-template-columns: 1fr; }
  .desc-sidebar { position: static; }
}

/* IDE split pane */
.ide-split {
  position: fixed;
  inset: 0;
  z-index: 1000;
  background: var(--color-bg);
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: var(--spacing-gap);
  padding: var(--spacing-page);
  padding-top: 48px;
}
.ide-close {
  position: absolute;
  top: 12px;
  right: 20px;
  z-index: 10;
  background: none;
  border: none;
  font-size: 28px;
  color: var(--color-muted);
  cursor: pointer;
  line-height: 1;
  transition: color var(--duration-fast);
}
.ide-close:hover { color: var(--color-wa); }
.ide-left {
  overflow-y: auto;
  padding: var(--spacing-card);
}
.ide-right {
  display: flex;
  flex-direction: column;
  padding: var(--spacing-card);
  min-height: 0;
}
.ide-right :deep(.code-editor-wrapper) { flex: 1; min-height: 0; height: auto; }
.submit-page { }
.submit-card { display: flex; flex-direction: column; height: calc(100vh - 260px); }
.submit-card :deep(.code-editor-wrapper) { flex: 1; min-height: 0; height: auto; }
.ide-right .submit-bar {
  margin-top: auto;
  padding-top: 12px;
  border-top: 1px solid var(--color-border);
}
@media (max-width: 768px) {
  .ide-split { grid-template-columns: 1fr; }
  .ide-left { max-height: 40vh; }
}

/* Submit bar */
.submit-bar { display: flex; justify-content: space-between; align-items: center; margin-top: 16px; padding-top: 16px; border-top: 1px solid var(--color-border); }
.submit-hint { font-family: var(--font-ui); font-size: 13px; color: var(--color-muted); }
.submit-buttons { display: flex; gap: 10px; }

/* Test result */
.test-result { margin-top: 12px; padding: 12px; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-bg); }
.test-result-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px; }
.test-result-title { font-size: 13px; font-weight: 600; color: var(--color-text); }
.test-result-meta { font-size: 12px; color: var(--color-muted); }
.test-result-output { margin: 0; padding: 8px 10px; background: var(--color-card); border: 1px solid var(--color-border-light); border-radius: 4px; font-family: var(--font-mono); font-size: 13px; white-space: pre-wrap; word-break: break-all; max-height: 200px; overflow-y: auto; }

</style>