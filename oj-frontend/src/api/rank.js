import api from './index'

export function getRankings(page = 1, size = 10, keyword = '') {
  return api.get('/rank/list', { params: { page, size, keyword: keyword || undefined } })
}
