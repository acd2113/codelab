import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { removeToken } from '@/utils/auth'
import api from '@/api/index'

export const useUserStore = defineStore('user', () => {
  const userId = ref('')
  const account = ref('')
  const avatar = ref('')
  const problemPermission = ref(0)
  const unreadCount = ref(0)

  const isLoggedIn = computed(() => !!userId.value)

  const keepLoggedIn = computed(() => localStorage.getItem('keepLoggedIn') !== 'false')

  function setKeepLoggedIn(value) {
    localStorage.setItem('keepLoggedIn', value ? 'true' : 'false')
  }

  // H20: refresh token 统一存 sessionStorage（关闭标签页后自动清除，降低 XSS 窃取风险）
  function saveRefreshToken(token) {
    sessionStorage.setItem('oj_refresh_token', token)
  }

  function clearRefreshToken() {
    sessionStorage.removeItem('oj_refresh_token')
  }

  function loginAction(data) {
    // token 由后端 httpOnly cookie 管理，前端不存储
    userId.value = String(data.userId)
    account.value = data.account || ''
    avatar.value = data.avatar || ''
    problemPermission.value = data.problemPermission || 0
    localStorage.setItem('oj_logged_in', '1')
    // 存储 refreshToken
    if (data.refreshToken) {
      saveRefreshToken(data.refreshToken)
    }
  }

  async function logout() {
    const token = sessionStorage.getItem('oj_refresh_token')
    const body = token ? { refreshToken: token } : {}
    try { await api.post('/user/logout', body) } catch (e) { /* */ }
    clearRefreshToken()
    localStorage.removeItem('oj_logged_in')
    userId.value = ''
    account.value = ''
    avatar.value = ''
    problemPermission.value = 0
    removeToken()
  }

  async function restore() {
    // 管理员界面有自己的鉴权，跳过用户 session 恢复
    if (window.location.pathname.startsWith('/system')) return
    // 从 httpOnly cookie 恢复登录状态，userId 由 /user/me 从 JWT 解析
    try {
      const me = await api.get('/user/me', { _skipRedirect: true })
      if (me && me.code === 200 && me.userId) {
        userId.value = String(me.userId)
        account.value = me.account || ''
        avatar.value = me.avatar || ''
        problemPermission.value = me.problemPermission || 0
        localStorage.setItem('oj_logged_in', '1')
      }
    } catch (e) {
      // /user/me 失败 → 未登录或session过期，清除标记
      // API 拦截器会智能判断是否跳转登录（公开页+游客不跳）
      localStorage.removeItem('oj_logged_in')
    }
  }

  return { userId, account, avatar, problemPermission, unreadCount, isLoggedIn,
           keepLoggedIn, setKeepLoggedIn, loginAction, logout, restore }
})
