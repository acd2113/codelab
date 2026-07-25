import api from './index'

export function toggleBookmark(problemId) {
  return api.post('/bookmark/toggle', { problemId })
}

export function checkBookmark(problemId) {
  return api.get('/bookmark/check', { params: { problemId } })
}

export function myBookmarks() {
  return api.get('/bookmark/my')
}
