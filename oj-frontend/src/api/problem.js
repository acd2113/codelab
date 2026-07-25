import api from './index'

export function listProblems(params = {}) {
  return api.get('/problem/list', { params })
}

export function getProblem(id) {
  return api.get(`/problem/${id}`)
}

export function createProblem(data) {
  return api.post('/problem/create', data)
}

export function updateProblem(data) {
  return api.put('/problem/update', data)
}

export function deleteProblem(id) {
  return api.delete(`/problem/delete/${id}`)
}

export function getSampleIO(id) {
  return api.get(`/problem/sample/${id}`)
}

export function getAllTestCases(id) {
  return api.get(`/problem/${id}/testcases`)
}

export function getTags() {
  return api.get('/problem/tags')
}

export function getPassRate(id) {
  return api.get(`/problem/passrate/${id}`)
}

export function searchProblems(keyword) {
  return api.get('/problem/search', { params: { keyword } })
}

/** F44: 题目推荐 — 同标签+同难度+用户未AC，最多5题 */
export function recommendProblems(userId, problemId) {
  return api.get('/problem/recommend', { params: { userId, problemId } })
}

// 版本管理
export function fetchVersions(problemId, limit = 5) {
  return api.get(`/problem/${problemId}/versions`, { params: { limit } })
}

export function fetchVersion(problemId, versionId) {
  return api.get(`/problem/${problemId}/versions/${versionId}`)
}

export function restoreVersion(problemId, versionId) {
  return api.post(`/problem/${problemId}/versions/${versionId}/restore`)
}

