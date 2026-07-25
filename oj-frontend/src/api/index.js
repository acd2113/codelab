import axios from 'axios'
import { ElMessage } from 'element-plus'

const api = axios.create({
  baseURL: '/api',
  timeout: 30000,
  withCredentials: true // 自动携带 httpOnly cookie
})

// JWT 通过 httpOnly cookie 自动发送，无需手动附加 Authorization header

// Admin 请求通过 httpOnly cookie 自动鉴权，无需手动附加 token

// ── Refresh Token 静默续期 ──
let isRefreshing = false
let pendingRequests = []

function getRefreshToken() {
  return sessionStorage.getItem('oj_refresh_token')
}

function setRefreshToken(token) {
  sessionStorage.setItem('oj_refresh_token', token)
}

function clearRefreshToken() {
  sessionStorage.removeItem('oj_refresh_token')
}

function redirectToLogin() {
  const path = window.location.pathname
  // 已在登录/注册/忘记密码页 → 不重定向，防死循环
  if (['/login', '/register', '/forgot-password'].includes(path)) return
  // 管理员界面有自己的鉴权逻辑
  if (path.startsWith('/system')) return
  // 跳转登录，带上当前页面路径
  const from = path + window.location.search
  const safeFrom = from.startsWith('/') ? from : '/'
  window.location.href = '/login?redirect=' + encodeURIComponent(safeFrom)
}

api.interceptors.response.use(
  response => response.data,
  error => {
    const config = error.config
    const status = error.response?.status

    // 401 且不是 refresh 请求本身 → 尝试刷新 token
    if (status === 401 && config && !config.url?.includes('/user/refresh') && !config._retry) {
      // 带 _skipRedirect 标记的请求不触发跳转（如 pageview 跟踪）
      if (config._skipRedirect) return Promise.reject(error)
      const refreshTokenValue = getRefreshToken()
      if (refreshTokenValue) {
        if (!isRefreshing) {
          isRefreshing = true
          config._retry = true

          return api.post('/user/refresh', { refreshToken: refreshTokenValue }).then(res => {
            if (res.code === 200 && res.refreshToken) {
              setRefreshToken(res.refreshToken)
              // 重试所有排队的请求
              pendingRequests.forEach(cb => cb())
              pendingRequests = []
              return api(config)
            } else {
              clearRefreshToken()
              redirectToLogin()
              return Promise.reject(error)
            }
          }).catch(() => {
            clearRefreshToken()
            pendingRequests.forEach(cb => cb())
            pendingRequests = []
            redirectToLogin()
            return Promise.reject(error)
          }).finally(() => {
            isRefreshing = false
          })
        } else {
          // 已有刷新请求在进行中，将当前请求加入队列
          return new Promise((resolve) => {
            pendingRequests.push(() => {
              resolve(api(config))
            })
          })
        }
      }
      // 没有 refreshToken → 直接跳转登录
      redirectToLogin()
      return Promise.reject(error)
    }

    // 503 维护模式 → 跳转维护页面（管理后台除外）
    if (status === 503) {
      const path = window.location.pathname
      if (!path.startsWith('/system') && path !== '/maintenance') {
        window.location.href = '/maintenance'
      }
      return Promise.reject(error)
    }

    // Admin 403 → 清除 admin 状态并跳转登录页
    if (status === 403 && config?.url?.startsWith('/admin/')) {
      localStorage.removeItem('admin_logged_in')
      localStorage.removeItem('admin_account')
      window.location.href = '/system'
      return Promise.reject(error)
    }

    const msg = error.response?.data?.message || error.message || '请求失败'
    ElMessage.error(msg)
    return Promise.reject(error)
  }
)

export default api
