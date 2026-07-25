<template>
  <div class="main" v-loading="loading">
    <h2>留言管理</h2>
    <div class="card">
      <el-tabs v-model="activeTab" @tab-change="page=1;fetchData()" style="margin-top:-8px">
        <el-tab-pane label="待回复" name="PENDING" />
        <el-tab-pane label="已回复" name="REPLIED" />
        <el-tab-pane label="全部" name="" />
      </el-tabs>

      <div class="toolbar">
        <el-button type="danger" :disabled="!selIds.length" @click="doBatchDelete">批量删除({{ selIds.length }})</el-button>
      </div>

      <el-table :data="list" stripe row-key="id" @selection-change="onSelect">
        <el-table-column type="selection" width="50" />
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column prop="username" label="用户" width="120" />
        <el-table-column prop="content" label="留言内容" min-width="250" show-overflow-tooltip />
        <el-table-column prop="status" label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.status === 'REPLIED' ? 'success' : 'warning'" size="small">
              {{ row.status === 'REPLIED' ? '已回复' : '待回复' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="reply" label="回复内容" min-width="200" show-overflow-tooltip />
        <el-table-column prop="createTime" label="留言时间" width="160">
          <template #default="{ row }">{{ row.createTime ? fmt(row.createTime) : '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="160">
          <template #default="{ row }">
            <el-button v-if="row.status !== 'REPLIED'" size="small" type="primary" @click="openReply(row)">回复</el-button>
            <el-button size="small" type="danger" @click="handleDelete(row.id)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 回复弹窗 -->
    <el-dialog v-model="replyVisible" title="回复留言" width="500px" :close-on-click-modal="false">
      <div style="margin-bottom:8px;color:var(--color-text-secondary);font-size:13px">
        来自 <strong>{{ replyTarget?.username }}</strong> 的留言：
      </div>
      <div style="background:var(--color-bg);padding:12px;border-radius:8px;margin-bottom:16px;font-size:14px">
        {{ replyTarget?.content }}
      </div>
      <el-input
        v-model="replyText"
        type="textarea"
        :rows="4"
        placeholder="输入回复内容，将通过系统消息发送给用户"
      />
      <template #footer>
        <el-button @click="replyVisible = false">取消</el-button>
        <el-button type="primary" @click="doReply" :loading="replying" :disabled="!replyText.trim()">发送回复</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '@/api/index'

const list = ref([])
const loading = ref(false)
const activeTab = ref('PENDING')
const page = ref(1)
const total = ref(0)
const totalPages = ref(0)
const selIds = ref([])
const replyVisible = ref(false)
const replyTarget = ref(null)
const replyText = ref('')
const replying = ref(false)

function fmt(t) { return t ? new Date(t).toLocaleString('zh-CN') : '-' }

async function fetchData() {
  loading.value = true
  try {
    const res = await api.get('/feedback/admin', {
      params: { status: activeTab.value || undefined, page: page.value }
    })
    list.value = res.list || []
    total.value = res.total || 0
    totalPages.value = res.pages || 0
  } catch (e) { console.error('加载留言列表失败:', e) }
  loading.value = false
}

function onSelect(rows) { selIds.value = rows.map(r => r.id) }

async function doBatchDelete() {
  try { await ElMessageBox.confirm(`确定删除选中的 ${selIds.value.length} 条留言？`, '确认') } catch { return }
  for (const id of selIds.value) {
    try { await api.delete(`/feedback/admin/${id}`) } catch {}
  }
  ElMessage.success('删除完成')
  selIds.value = []
  fetchData()
}

function openReply(row) {
  replyTarget.value = row
  replyText.value = ''
  replyVisible.value = true
}

async function doReply() {
  replying.value = true
  try {
    await api.post(`/feedback/admin/reply/${replyTarget.value.id}`, { reply: replyText.value.trim() })
    ElMessage.success('回复已发送（系统消息通知用户）')
    replyVisible.value = false
    fetchData()
  } catch (e) { ElMessage.error('回复失败') }
  replying.value = false
}

async function handleDelete(id) {
  try { await ElMessageBox.confirm('确定删除此留言？', '确认') } catch { return }
  try {
    await api.delete(`/feedback/admin/${id}`)
    ElMessage.success('删除成功')
    fetchData()
  } catch (e) { ElMessage.error('删除失败') }
}

onMounted(fetchData)
</script>

<style scoped>
.main { padding: 20px 24px; }
.main h2 { font-size: 18px; margin-bottom: 12px; color: #303133; }
.card { background: #fff; padding: 16px; border-radius: 4px; box-shadow: 0 1px 4px rgba(0,0,0,.06); }
.toolbar { display: flex; gap: 8px; margin-bottom: 12px; flex-wrap: wrap; }
</style>
