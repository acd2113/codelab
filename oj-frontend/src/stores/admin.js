import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { checkAdminAuth, adminLogout } from '@/api/admin'

export const useAdminStore = defineStore('admin', () => {
  const loggedIn = ref(localStorage.getItem('admin_logged_in') === '1')
  const account = ref(localStorage.getItem('admin_account') || '')
  // 是否已经过后端验证（localStorage 仅作为 UI 缓存，真正安全由后端保障）
  const verified = ref(false)

  const isLoggedIn = computed(() => loggedIn.value)
  const isVerified = computed(() => verified.value)

  function loginAction(data) {
    loggedIn.value = true
    account.value = data.account
    verified.value = true
    localStorage.setItem('admin_logged_in', '1')
    localStorage.setItem('admin_account', data.account)
    // admin_token 由后端通过 httpOnly cookie 管理，前端不存储
  }

  /**
   * 向后端验证当前 session 是否有效。
   * 返回 true 表示验证通过，false 表示需要重新登录。
   */
  async function verifySession() {
    try {
      const res = await checkAdminAuth()
      if (res.ok) {
        account.value = res.account
        loggedIn.value = true
        verified.value = true
        return true
      }
    } catch {
      // 后端返回 403 或网络错误
    }
    // 验证失败：清除本地状态
    doLogoutLocal()
    return false
  }

  async function logout() {
    try { await adminLogout() } catch { /* 即使后端调用失败也要清除本地状态 */ }
    doLogoutLocal()
  }

  function doLogoutLocal() {
    loggedIn.value = false
    account.value = ''
    verified.value = false
    localStorage.removeItem('admin_logged_in')
    localStorage.removeItem('admin_account')
  }

  return { loggedIn, account, verified, isLoggedIn, isVerified, loginAction, verifySession, logout }
})
