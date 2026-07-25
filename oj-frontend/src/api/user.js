import api from './index'

export function sendCode(email) {
  return api.post('/user/send-code', { email })
}

export function register(data) {
  return api.post('/user/register', data)
}

export function login(account, password) {
  return api.post('/user/login', { account, password })
}

export function checkAccount(account) {
  return api.get(`/user/check-account/${account}`)
}

export function checkEmail(email) {
  return api.get(`/user/check-email/${email}`)
}

export function sendResetCode(params) {
  return api.post('/user/send-reset-code', params)
}

export function resetPassword(data) {
  return api.post('/user/reset-password', data)
}

export function getMe() {
  return api.get('/user/me')
}

export function refreshToken(refreshToken) {
  return api.post('/user/refresh', { refreshToken })
}
