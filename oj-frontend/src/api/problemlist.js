import api from './index'

export function createList(data) {
  return api.post('/problemlist', data)
}

export function updateList(id, data) {
  return api.put(`/problemlist/${id}`, data)
}

export function deleteList(id) {
  return api.delete(`/problemlist/${id}`)
}

export function myLists() {
  return api.get('/problemlist/my')
}

export function getListDetail(id) {
  return api.get(`/problemlist/${id}`)
}

export function addProblem(id, problemId) {
  return api.post(`/problemlist/${id}/add`, { problemId })
}

export function removeProblem(id, problemId) {
  return api.delete(`/problemlist/${id}/remove`, { params: { problemId } })
}

export function checkLists(userId, problemId) {
  return api.get('/problemlist/check', { params: { problemId } })
}

export function reorderList(id, orderedIds) {
  return api.put(`/problemlist/${id}/reorder`, { orderedIds })
}
