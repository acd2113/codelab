import api from './index'

export function getProfile(id) {
  return api.get(`/profile/${id}`)
}

export function changePassword(data) {
  return api.put('/profile/password', data)
}

export function updateProfile(data) {
  return api.put('/profile/update', data)
}

export function uploadAvatar(file) {
  const formData = new FormData()
  formData.append('file', file)
  return api.post('/profile/avatar', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}

/** F73: 获取用户的比赛历史 */
export function getContestHistory(id) {
  return api.get(`/profile/${id}/contest-history`)
}
