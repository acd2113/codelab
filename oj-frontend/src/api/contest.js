import api from './index'

export function listContests() {
  return api.get('/contest/list')
}

export function getContest(id) {
  return api.get(`/contest/${id}`)
}

export function createContest(data) {
  return api.post('/contest/create', data)
}

export function updateContest(id, data) {
  return api.put(`/contest/${id}`, data)
}

export function deleteContest(id) {
  return api.delete(`/contest/${id}`)
}

export function addProblems(id, items) {
  return api.post(`/contest/${id}/problems`, items)
}

export function getRanking(id) {
  return api.get(`/contest/${id}/ranking`)
}

export function registerContest(id) {
  return api.post(`/contest/${id}/register`)
}

export function checkRegistration(id) {
  return api.get(`/contest/${id}/registered`)
}

export function getAnnouncements(id) {
  return api.get(`/contest/${id}/announcements`)
}

export function getSubmissionStats(id) {
  return api.get(`/contest/${id}/submission-stats`)
}
