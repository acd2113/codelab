<template>
  <div class="main" v-loading="loading">
    <h2>帖子管理</h2>
    <div class="card">
      <div class="toolbar">
        <el-input v-model="keyword" placeholder="搜索内容/类型" style="width:240px" clearable @clear="load" @keyup.enter="load" />
        <el-button type="primary" @click="load">搜索</el-button>
        <el-button @click="keyword='';load()">重置</el-button>
        <el-button type="danger" :disabled="!selIds.length" :loading="batchLoading" @click="doBatchDelete">批量删除({{ selIds.length }})</el-button>
      </div>
      <el-table :data="posts" stripe row-key="id" @selection-change="handleSelectionChange">
        <el-table-column type="selection" width="50" />
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="userId" label="用户" width="70" />
        <el-table-column label="类型" width="90"><template #default="{ row }"><el-tag :type="typeTag(row.type)" size="small">{{ {SOLUTION:'题解',QUESTION:'问答',GENERAL:'讨论'}[row.type]||row.type }}</el-tag></template></el-table-column>
        <el-table-column prop="content" label="内容" min-width="250"><template #default="{ row }"><span class="content-preview">{{ row.content?.substring(0,80) }}{{ (row.content?.length||0)>80?'...':'' }}</span></template></el-table-column>
        <el-table-column prop="likeCount" label="点赞" width="70" />
        <el-table-column prop="commentCount" label="评论" width="70" />
        <el-table-column label="时间" width="160"><template #default="{ row }">{{ fmt(row.createTime) }}</template></el-table-column>
        <el-table-column label="操作" width="120">
          <template #default="{ row }"><el-button size="small" @click="showDetail(row)">查看</el-button><el-button size="small" type="danger" @click="handleDelete(row)">删除</el-button></template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog title="帖子详情" v-model="detailVisible" width="640px">
      <div style="margin-bottom:8px;color:#909399">#{{ detail.id }} | 用户ID: {{ detail.userId }} | {{ fmt(detail.createTime) }}</div>
      <div class="detail-content">{{ detail.content }}</div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { listPosts, deletePost, deletePostsBatch } from '@/api/admin'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useBatchSelect } from '@/composables/useBatchSelect'

const posts = ref([]); const loading = ref(true); const keyword = ref('')
const detailVisible = ref(false); const detail = ref({})
const fmt = t => t?new Date(t).toLocaleString('zh-CN'):'-'
const typeTag = t => ({SOLUTION:'success',QUESTION:'warning',GENERAL:'info',SHARE:'info'}[t]||'info')
const { selIds, batchLoading, handleSelectionChange, handleBatchDelete } = useBatchSelect(deletePostsBatch, '个帖子')

async function load() { loading.value = true; try { const res = await listPosts(keyword.value); posts.value = res.posts || [] } catch(e){ console.error('加载帖子列表失败:', e) } finally { loading.value = false } }
function showDetail(row) { detail.value=row; detailVisible.value=true }
async function handleDelete(row) { try { await ElMessageBox.confirm(`确定删除帖子 #${row.id}？`,'确认',{type:'warning'}); await deletePost(row.id); ElMessage.success('已删除'); load() } catch(e){ console.error('删除帖子失败:', e); ElMessage.error('操作失败，请稍后重试') } }

async function doBatchDelete() { const ok = await handleBatchDelete(); if (ok) load() }

onMounted(load)
</script>

<style scoped>
.main { padding: 20px 24px; } .main h2 { font-size: 18px; margin-bottom: 12px; color: #303133; }
.card { background: #fff; padding: 16px; border-radius: 4px; box-shadow: 0 1px 4px rgba(0,0,0,.06); }
.toolbar { display: flex; gap: 8px; margin-bottom: 12px; }
.content-preview { color: #606266; font-size: 13px; line-height: 1.5; white-space: pre-wrap; }
.detail-content { white-space: pre-wrap; line-height: 1.8; padding: 16px; background: #f5f7fa; border-radius: 4px; font-size: 14px; max-height: 400px; overflow-y: auto; }
</style>
