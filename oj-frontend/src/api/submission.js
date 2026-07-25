import api from './index'

export function submit(data) {
  return api.post('/submission/submit', data)
}

export function getResult(id) {
  return api.get(`/submission/result/${id}`)
}

export function getMySubmissions() {
  return api.get('/submission/my-submissions')
}

export function getMySubmissionsPaged(page = 1, size = 20) {
  return api.get('/submission/my-submissions-paged', { params: { page, size } })
}

export function runCode({ language, code, input = '' }) {
  return api.post('/submission/run', { language, code, input })
}

export function getHistory() {
  return api.get('/submission/history')
}

export function downloadCode(id) {
  return api.get(`/submission/${id}/download`, { responseType: 'blob' })
}

/** F46: 获取当前用户对某题目的所有提交 */
export function getMySubmissionsForProblem(problemId) {
  return api.get('/submission/my-for-problem', { params: { problemId } })
}

/** F46: 对比两个提交的代码 */
export function compareSubmissions(id1, id2) {
  return api.get('/submission/compare', { params: { id1, id2 } })
}

/** F47: 获取用户对某题的统计（最佳用时/内存/尝试次数） */
export function getMyProblemStats(problemId) {
  return api.get(`/submission/my-stats/${problemId}`)
}
