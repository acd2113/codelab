<template>
  <div class="login-page">
    <div class="login-card">
      <h2>CodeLab · 管理后台</h2>
      <el-form @submit.prevent="handleLogin">
        <el-form-item><el-input v-model="form.account" placeholder="管理员账号" size="large" /></el-form-item>
        <el-form-item><el-input v-model="form.password" type="password" placeholder="密码" size="large" show-password @keyup.enter="handleLogin" /></el-form-item>
        <el-form-item><el-button type="primary" size="large" style="width:100%" @click="handleLogin" :loading="loading">登录</el-button></el-form-item>
      </el-form>
      <p v-if="errorMsg" class="error">{{ errorMsg }}</p>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { useAdminStore } from '@/stores/admin'
import { useTheme } from '@/composables/useTheme'
import { adminLogin } from '@/api/admin'

const router = useRouter()
const adminStore = useAdminStore()
const theme = useTheme()
if (adminStore.isLoggedIn) router.replace('/system/dashboard')

onMounted(() => theme.setAdminOverride(true))
onUnmounted(() => theme.setAdminOverride(false))

const form = ref({ account: '', password: '' })
const loading = ref(false)
const errorMsg = ref('')

async function handleLogin() {
  if (!form.value.account || !form.value.password) { errorMsg.value = '请输入账号和密码'; return }
  loading.value = true; errorMsg.value = ''
  try {
    const res = await adminLogin(form.value.account, form.value.password)
    if (res.ok) { adminStore.loginAction(res); router.push('/system/dashboard') }
    else errorMsg.value = res.msg || '登录失败'
  } catch (e) { errorMsg.value = '登录失败' }
  finally { loading.value = false }
}
</script>

<style scoped>
.login-page { display: flex; align-items: center; justify-content: center; min-height: 100vh; background: #f0f2f5; }
.login-card { width: 360px; padding: 40px; background: #fff; border-radius: 4px; box-shadow: 0 2px 12px rgba(0,0,0,.08); }
.login-card h2 { text-align: center; margin-bottom: 24px; font-size: 20px; color: #303133; }
.error { color: #f56c6c; font-size: 13px; text-align: center; margin-top: -8px; }
</style>
