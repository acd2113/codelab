<template>
  <div class="main" v-loading="loading">
    <h2>个人信息</h2>
    <div class="card">
      <el-form :model="form" label-width="100px" style="max-width:480px">
        <el-form-item label="账号"><el-input v-model="form.account" /></el-form-item>
        <el-form-item label="创建时间"><span>{{ formatTime(form.createTime) }}</span></el-form-item>
        <el-divider />
        <el-form-item label="原密码"><el-input v-model="form.oldPassword" type="password" show-password placeholder="修改密码时必填" /></el-form-item>
        <el-form-item label="新密码"><el-input v-model="form.newPassword" type="password" show-password placeholder="留空不修改" /></el-form-item>
        <el-form-item><el-button type="primary" @click="handleSave">保存修改</el-button></el-form-item>
      </el-form>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useAdminStore } from '@/stores/admin'
import { getAdminProfile, updateAdminProfile } from '@/api/admin'
import { ElMessage } from 'element-plus'

const adminStore = useAdminStore()
const form = ref({ account: '', createTime: '', oldPassword: '', newPassword: '' })
const loading = ref(true)

function formatTime(t) { return t ? new Date(t).toLocaleString('zh-CN') : '-' }

async function load() {
  loading.value = true
  try { const res = await getAdminProfile(adminStore.account); if (res.ok) form.value = { ...form.value, account: res.account, createTime: res.createTime } } catch(e){ console.error('加载管理员信息失败:', e) }
  finally { loading.value = false }
}

async function handleSave() {
  try {
    const msg = await updateAdminProfile(adminStore.account, {
      account: form.value.account,
      oldPassword: form.value.oldPassword,
      newPassword: form.value.newPassword
    })
    if (msg && !msg.ok) { ElMessage.warning(msg.msg || '操作失败'); return }
    ElMessage.success('已更新')
    if (form.value.account !== adminStore.account) {
      adminStore.loginAction({ account: form.value.account })
    }
    form.value.oldPassword = ''; form.value.newPassword = ''
  } catch(e){ console.error('保存管理员信息失败:', e) }
}

onMounted(load)
</script>

<style scoped>
.main { padding: 20px 24px; }
.main h2 { font-size: 18px; margin-bottom: 12px; color: #303133; }
.card { background: #fff; padding: 24px; border-radius: 4px; box-shadow: 0 1px 4px rgba(0,0,0,.06); }
</style>
