<template>
  <div class="main" v-loading="loading">
    <h2>系统设置</h2>
    <div class="card">
      <el-form :model="form" label-width="160px" style="max-width:650px">
        <el-divider content-position="left">基本设置</el-divider>
        <el-form-item label="网站名称"><el-input v-model="form.siteName" /></el-form-item>
        <el-form-item label="允许注册">
          <el-switch v-model="form.allowRegister" active-value="true" inactive-value="false" />
        </el-form-item>

        <el-divider content-position="left">判题默认值</el-divider>
        <el-form-item label="默认时间限制(ms)"><el-input-number v-model="form.defaultTimeLimit" :min="100" :step="100" /></el-form-item>
        <el-form-item label="默认内存限制(KB)"><el-input-number v-model="form.defaultMemoryLimit" :min="1024" :step="1024" /></el-form-item>

        <el-divider content-position="left">系统公告</el-divider>
        <el-form-item label="公告内容"><el-input v-model="form.announcement" type="textarea" rows="4" placeholder="显示在首页的公告" /></el-form-item>

        <el-divider content-position="left">用户设置</el-divider>
        <el-form-item label="保持登录">
          <el-switch v-model="keepLoggedIn" @change="handleKeepLoginChange" />
          <span class="hint">开启后JWT过期自动续期，关闭后关闭浏览器即退出</span>
        </el-form-item>

        <el-divider content-position="left">特性开关</el-divider>
        <el-form-item label="文章审核">
          <el-switch v-model="form.articleReviewRequired" active-value="true" inactive-value="false" />
          <span class="hint">开启后文章需审核通过才公开展示</span>
        </el-form-item>
        <el-form-item label="维护模式">
          <el-switch v-model="form.maintenanceMode" active-value="true" inactive-value="false" />
          <span class="hint">开启后仅管理员可访问系统</span>
        </el-form-item>

        <el-divider content-position="left">内容审核</el-divider>
        <el-form-item label="敏感词库">
          <el-input
            v-model="form.bannedWords"
            type="textarea"
            rows="6"
            placeholder="每行一个敏感词，或用逗号分隔"
          />
          <span class="hint">发布文章、帖子、评论和留言时自动拦截包含这些词汇的文本</span>
        </el-form-item>

        <el-divider content-position="left">数据库备份</el-divider>
        <el-form-item label="备份操作">
          <el-button type="warning" @click="handleBackup" :loading="backingUp">
            <el-icon style="margin-right:4px"><Download /></el-icon>立即备份
          </el-button>
          <span class="hint">执行 mysqldump 导出完整数据库</span>
        </el-form-item>
        <el-form-item v-if="backupResult" label="最近备份">
          <div class="backup-info">
            <span>{{ backupResult.fileName }} ({{ formatSize(backupResult.fileSize) }})</span>
            <el-button type="primary" size="small" text @click="downloadBackup(backupResult.downloadUrl)">
              <el-icon><Download /></el-icon> 下载
            </el-button>
          </div>
        </el-form-item>

        <el-form-item><el-button type="primary" @click="handleSave" :loading="saving">保存设置</el-button></el-form-item>
      </el-form>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '@/api/index'
import { backupDatabase } from '@/api/admin'
import { useUserStore } from '@/stores/user'
import { ElMessage } from 'element-plus'
import { Download } from '@element-plus/icons-vue'

const userStore = useUserStore()
const form = ref({}); const loading = ref(true); const saving = ref(false)
const backingUp = ref(false); const backupResult = ref(null)
const keepLoggedIn = ref(localStorage.getItem('keepLoggedIn') !== 'false')

onMounted(async () => {
  try { form.value = await api.get('/admin/settings') } catch(e){ console.error('加载系统设置失败:', e) }
  loading.value = false
})

async function handleSave() {
  saving.value = true
  try { await api.put('/admin/settings', form.value); ElMessage.success('设置已保存') } catch(e){ console.error('保存系统设置失败:', e) }
  saving.value = false
}

async function handleBackup() {
  backingUp.value = true
  try {
    const res = await backupDatabase()
    if (res.ok) {
      backupResult.value = res
      ElMessage.success('数据库备份成功')
    } else {
      ElMessage.error(res.msg || '备份失败')
    }
  } catch(e) {
    console.error('数据库备份失败:', e)
    ElMessage.error('数据库备份失败')
  }
  backingUp.value = false
}

function downloadBackup(url) {
  window.open(url, '_blank')
}

function handleKeepLoginChange(val) {
  userStore.setKeepLoggedIn(val)
  ElMessage.success(val ? '已开启保持登录' : '已关闭保持登录：关闭浏览器后将自动退出')
}

function formatSize(bytes) {
  if (!bytes) return '0 B'
  if (bytes < 1024) return bytes + ' B'
  if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB'
  return (bytes / (1024 * 1024)).toFixed(1) + ' MB'
}
</script>

<style scoped>
.main { padding: 20px 24px; } .main h2 { font-size: 18px; margin-bottom: 12px; color: #303133; }
.card { background: #fff; padding: 24px; border-radius: 4px; box-shadow: 0 1px 4px rgba(0,0,0,.06); }
.hint { margin-left: 10px; color: #909399; font-size: 12px; }
.backup-info { display: flex; align-items: center; gap: 12px; font-size: 13px; color: #606266; }
</style>
