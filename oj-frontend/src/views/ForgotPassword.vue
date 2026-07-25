<template>
  <div class="auth-shell">
    <aside class="auth-brand">
      <div class="brand-geo">
        <div class="geo-grid"></div>
        <div class="geo-orb geo-orb-1"></div>
        <div class="geo-orb geo-orb-2"></div>
        <div class="geo-orb geo-orb-3"></div>
        <div class="geo-orb geo-orb-4"></div>
        <div class="geo-particle p1"></div>
        <div class="geo-particle p2"></div>
        <div class="geo-particle p3"></div>
        <div class="geo-particle p4"></div>
        <div class="geo-particle p5"></div>
      </div>
      <div class="brand-inner">
        <router-link to="/" class="brand-logo"><img src="/codelab-logo.png" class="logo-img" alt="" />CodeLab</router-link>
        <div class="logo-glow"></div>
        <h1 class="brand-heading">找回密码</h1>
        <p class="brand-desc">验证身份后即可重置密码</p>
        <blockquote class="brand-quote">「忘记是人之常情，重置是举手之劳。」<br /><cite>&mdash; CodeLab</cite></blockquote>
      </div>
    </aside>

    <main class="auth-form-panel">
      <div class="form-wrapper">
        <h2 class="form-title">重置密码</h2>
        <p class="form-sub">想起密码了？<router-link to="/login">返回登录</router-link></p>
        <el-form :model="form" @submit.prevent="handleReset" class="auth-form">
          <div class="input-group">
            <label class="input-label">邮箱</label>
            <el-input v-model="form.email" placeholder="输入注册邮箱" size="large" :prefix-icon="Message" />
          </div>
          <div class="input-group code-row">
            <label class="input-label">验证码</label>
            <div class="code-input-wrap">
              <el-input v-model="form.code" placeholder="6位验证码" size="large" :prefix-icon="Key" />
              <el-button :disabled="sending || countdown > 0" :loading="sending" @click="handleSendCode" class="code-btn">
                <span v-if="countdown > 0">{{ countdown }}s</span>
                <span v-else>获取验证码</span>
              </el-button>
            </div>
          </div>
          <div class="input-group">
            <label class="input-label">新密码</label>
            <el-input v-model="form.newPassword" type="password" placeholder="至少6位" size="large" show-password :prefix-icon="Lock" />
          </div>
          <div class="input-group">
            <label class="input-label">确认密码</label>
            <el-input v-model="form.confirmPassword" type="password" placeholder="再次输入新密码" size="large" show-password :prefix-icon="Lock" />
          </div>
          <el-button type="primary" native-type="submit" :loading="loading" size="large" class="submit-btn">
            <span v-if="!loading">重置密码</span>
          </el-button>
        </el-form>
      </div>
    </main>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { sendResetCode, resetPassword } from '@/api/user'
import api from '@/api'
import { ElMessage } from 'element-plus'
import { Lock, Message, Key } from '@element-plus/icons-vue'

const router = useRouter()
const loading = ref(false)
const sending = ref(false)
const countdown = ref(0)
let countdownTimer = null
const CODE_KEY = 'oj_reset_code_key'

const form = reactive({
  email: '',
  code: '',
  newPassword: '',
  confirmPassword: ''
})

function startCountdown() {
  countdown.value = 60
  countdownTimer = setInterval(() => {
    countdown.value--
    if (countdown.value <= 0) {
      clearInterval(countdownTimer)
      countdownTimer = null
    }
  }, 1000)
}

async function checkCooldown() {
  try {
    const key = localStorage.getItem(CODE_KEY)
    if (!key) return
    const res = await api.get('/user/code-cooldown', { params: { key } })
    if (res.data?.remaining > 0) {
      countdown.value = res.data.remaining
      countdownTimer = setInterval(() => {
        countdown.value--
        if (countdown.value <= 0) {
          clearInterval(countdownTimer)
          countdownTimer = null
          localStorage.removeItem(CODE_KEY)
        }
      }, 1000)
    }
  } catch { /* ignore */ }
}

async function handleSendCode() {
  if (!form.email) { ElMessage.warning('请输入邮箱'); return }
  const emailRe = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
  if (!emailRe.test(form.email)) { ElMessage.warning('邮箱格式不正确'); return }
  sending.value = true
  try {
    await sendResetCode({ email: form.email })
    localStorage.setItem(CODE_KEY, Date.now().toString())
    ElMessage.success('验证码已发送')
    startCountdown()
  } catch (e) {
    ElMessage.error('发送失败')
  } finally { sending.value = false }
}

async function handleReset() {
  if (!form.email) { ElMessage.warning('请输入邮箱'); return }
  if (!form.code) { ElMessage.warning('请输入验证码'); return }
  if (!form.newPassword) { ElMessage.warning('请输入新密码'); return }
  if (form.newPassword.length < 6) { ElMessage.warning('密码至少6位'); return }
  if (form.newPassword !== form.confirmPassword) { ElMessage.warning('两次密码不一致'); return }

  loading.value = true
  try {
    await resetPassword({
      email: form.email,
      code: form.code,
      newPassword: form.newPassword
    })
    localStorage.removeItem(CODE_KEY)
    ElMessage.success('密码重置成功，请登录')
    router.push('/login')
  } catch (e) {
    ElMessage.error(e.response?.data?.message || '重置失败')
  } finally { loading.value = false }
}

onMounted(() => checkCooldown())
onUnmounted(() => { if (countdownTimer) clearInterval(countdownTimer) })
</script>

<style scoped>
.auth-shell { display: flex; min-height: calc(100vh - 60px); overflow: hidden; }

.auth-brand {
  width: 42%; min-height: calc(100vh - 60px);
  background: var(--gradient-brand);
  color: #fff; display: flex; align-items: center; justify-content: center;
  padding: 64px; position: relative; overflow: hidden;
  animation: slideIn .6s cubic-bezier(.16,1,.3,1);
}
.brand-geo { position: absolute; inset: 0; pointer-events: none; }
.geo-grid {
  position: absolute; inset: 0;
  background-image:
    linear-gradient(rgba(255,255,255,.04) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255,255,255,.04) 1px, transparent 1px);
  background-size: 40px 40px;
}
.geo-orb { position: absolute; border-radius: 50%; background: rgba(255,255,255,.05); }
.geo-orb-1 { width: 300px; height: 300px; top: -60px; right: -80px; }
.geo-orb-2 { width: 180px; height: 180px; bottom: 80px; left: -40px; animation: orbFloat 8s ease-in-out infinite; }
.geo-orb-3 { width: 100px; height: 100px; top: 50%; right: 20%; animation: orbFloat 6s ease-in-out 1s infinite; }
.geo-orb-4 { width: 60px; height: 60px; bottom: 30%; left: 30%; animation: orbFloat 7s ease-in-out .5s infinite; }
.geo-particle { position: absolute; border-radius: 50%; background: rgba(255,255,255,.35); }
.p1 { width: 4px; height: 4px; top: 20%; left: 60%; animation: particleDrift 6s ease-in-out infinite; }
.p2 { width: 3px; height: 3px; top: 40%; left: 75%; animation: particleDrift 5s ease-in-out .5s infinite; }
.p3 { width: 5px; height: 5px; top: 70%; left: 50%; animation: particleDrift 7s ease-in-out 1s infinite; }
.p4 { width: 3px; height: 3px; top: 15%; left: 85%; animation: particleDrift 4s ease-in-out 2s infinite; }
.p5 { width: 4px; height: 4px; top: 55%; left: 40%; animation: particleDrift 6s ease-in-out 1.5s infinite; }

.brand-inner { position: relative; z-index: 1; max-width: 400px; }
.brand-logo { font-size: 32px; font-weight: 800; letter-spacing: 8px; color: #fff; text-decoration: none; display: flex; align-items: center; gap: 12px; margin-bottom: 56px; position: relative; }
.logo-img { width: 36px; height: 36px; position: relative; z-index: 1; animation: logoPulse 3s ease-in-out infinite; }
.logo-glow { position: absolute; left: 6px; top: 6px; width: 24px; height: 24px; background: rgba(255,255,255,.3); border-radius: 50%; filter: blur(8px); animation: glowPulse 3s ease-in-out infinite; }
.brand-heading { font-size: 40px; font-weight: 700; margin: 0 0 12px; letter-spacing: -0.5px; }
.brand-desc { font-size: 16px; opacity: .82; margin: 0 0 48px; line-height: 1.6; }
.brand-quote { font-size: 13px; opacity: .48; line-height: 1.9; margin: 0; border-left: 2px solid rgba(255,255,255,.18); padding-left: 16px; margin-top: 72px; }
.brand-quote cite { font-size: 11px; font-style: normal; opacity: .7; }

.auth-form-panel { flex: 1; display: flex; align-items: center; justify-content: center; padding: 48px; background: var(--color-bg); }
.form-wrapper { width: 100%; max-width: 420px; animation: fadeUp .5s .1s ease both; }
.form-title { font-size: 28px; font-weight: 700; color: var(--color-text); margin: 0 0 6px; }
.form-sub { font-size: 14px; color: var(--color-muted); margin: 0 0 40px; }
.form-sub a { color: var(--color-accent); font-weight: 600; text-decoration: none; }
.form-sub a:hover { text-decoration: underline; }

.input-group { margin-bottom: 20px; }
.input-label { display: block; font-size: 13px; font-weight: 600; color: var(--color-text); margin-bottom: 6px; }
.input-group :deep(.el-input__wrapper) {
  border-radius: 10px; box-shadow: 0 1px 2px rgba(0,0,0,.04);
  transition: box-shadow .2s, border-color .2s;
}
.input-group :deep(.el-input__wrapper:hover) { box-shadow: 0 2px 6px rgba(0,0,0,.06); }
.input-group :deep(.el-input.is-focus .el-input__wrapper) {
  box-shadow: 0 0 0 3px rgba(59,130,246,.12), 0 1px 3px rgba(0,0,0,.06);
}

.code-row .code-input-wrap { display: flex; gap: 10px; }
.code-row .code-input-wrap .el-input { flex: 1; }
.code-btn { height: 40px; border-radius: 10px; white-space: nowrap; min-width: 110px; }

.submit-btn {
  width: 100%; border-radius: 10px; height: 48px; font-size: 16px; font-weight: 700;
  letter-spacing: 6px; background: var(--gradient-brand); border: none; margin-top: 4px;
  transition: transform .15s, box-shadow .15s; position: relative; overflow: hidden;
}
.submit-btn::after { content:''; position:absolute; inset:0; background:rgba(255,255,255,.1); opacity:0; transition:opacity .2s; }
.submit-btn:hover::after { opacity: 1; }
.submit-btn:hover { transform: translateY(-2px); box-shadow: 0 8px 28px rgba(59,130,246,.35); }

@keyframes slideIn { from { transform: translateX(-40px); opacity: 0; } to { transform: translateX(0); opacity: 1; } }
@keyframes fadeUp { from { opacity: 0; transform: translateY(20px); } to { opacity: 1; transform: translateY(0); } }
@keyframes orbFloat { 0%,100% { transform: translateY(0) scale(1); } 50% { transform: translateY(-14px) scale(1.04); } }
@keyframes logoPulse { 0%,100% { filter: brightness(1); } 50% { filter: brightness(1.2); } }
@keyframes glowPulse { 0%,100% { opacity: .3; transform: scale(1); } 50% { opacity: .5; transform: scale(1.3); } }
@keyframes cursorBlink { 0%,70%,100% { opacity: .35; } 35% { opacity: 1; } }

.geo-particle { animation-duration: var(--dur); animation-iteration-count: infinite; animation-timing-function: steps(1); }
.p1 { --dur: 2.4s; animation-name: cursorBlink; }
.p2 { --dur: 3.1s; animation-name: cursorBlink; animation-delay: .3s; }
.p3 { --dur: 2.8s; animation-name: cursorBlink; animation-delay: .8s; }
.p4 { --dur: 3.5s; animation-name: cursorBlink; animation-delay: 1.5s; }
.p5 { --dur: 2.1s; animation-name: cursorBlink; animation-delay: .5s; }

@media (prefers-reduced-motion: reduce) {
  .auth-brand, .form-wrapper, .logo-img, .geo-orb, .geo-particle, .geo-grid { animation: none !important; }
}

@media (max-width: 768px) {
  .auth-shell { flex-direction: column; }
  .auth-brand { width: 100%; min-height: auto; padding: 40px 28px; }
  .brand-logo { margin-bottom: 24px; font-size: 24px; }
  .logo-img { width: 28px; height: 28px; }
  .brand-heading { font-size: 26px; }
  .brand-quote { display: none; }
  .auth-form-panel { padding: 32px 24px; }
}
</style>
