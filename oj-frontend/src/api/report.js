import api from './index'

export function submitReport(data) {
  return api.post('/reports/report', data)
}

export function getMyReports(page = 1, size = 20) {
  return api.get('/reports/my', { params: { page, size } })
}
