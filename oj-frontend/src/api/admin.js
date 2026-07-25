import api from './index'

export function adminLogin(account, password) {
  return api.post('/admin/login', { account, password })
}

export function checkAdminAuth() {
  return api.get('/admin/check')
}

export function adminLogout() {
  return api.post('/admin/logout')
}

export function listUsers(keyword) {
  return api.get('/admin/users', { params: keyword ? { keyword } : {} })
}

export function createUser(data) {
  return api.post('/admin/users', data)
}

export function updateUser(id, data) {
  return api.put(`/admin/users/${id}`, data)
}

export function deleteUser(id) {
  return api.delete(`/admin/users/${id}`)
}

export function setPermission(id, permission) {
  return api.put(`/admin/users/${id}/permission`, null, { params: { permission } })
}

export function toggleBan(id, banned) {
  return api.put(`/admin/users/${id}/ban`, null, { params: { banned } })
}

// --- Problems ---
export function listAdminProblems(keyword, userId) {
  return api.get('/admin/problems', { params: { ...(keyword ? { keyword } : {}), ...(userId ? { userId } : {}) } })
}
export function createProblem(data) {
  return api.post('/admin/problems', data)
}
export function updateProblem(id, data) {
  return api.put(`/admin/problems/${id}`, data)
}
export function deleteAdminProblem(id) {
  return api.delete(`/admin/problems/${id}`)
}

// --- Submissions ---
export function listAdminSubmissions(params) {
  return api.get('/admin/submissions', { params })
}

// --- Contests ---
export function listAdminContests() {
  return api.get('/admin/contests')
}
export function createContest(data) {
  return api.post('/admin/contests', data)
}
export function updateContest(id, data) {
  return api.put(`/admin/contests/${id}`, data)
}
export function deleteContest(id) {
  return api.delete(`/admin/contests/${id}`)
}

// --- Problem Import/Export ---
export function exportProblems(ids) {
  return api.post('/admin/problems/export', ids)
}
export function importProblems(file) {
  const formData = new FormData()
  formData.append('file', file)
  return api.post('/admin/problems/import', formData, { headers: { 'Content-Type': 'multipart/form-data' } })
}

// --- TestCases ---
export function listTestCases(problemId) {
  return api.get(`/admin/problems/${problemId}/testcases`)
}
export function addTestCase(problemId, data) {
  return api.post(`/admin/problems/${problemId}/testcases`, data)
}
export function updateTestCase(id, data) {
  return api.put(`/admin/testcases/${id}`, data)
}
export function deleteTestCase(id) {
  return api.delete(`/admin/testcases/${id}`)
}
export function batchSaveTestCases(problemId, cases) {
  return api.post(`/admin/problems/${problemId}/testcases/batch`, cases)
}

// --- Rejudge ---
export function rejudge(id) {
  return api.post(`/admin/submissions/${id}/rejudge`)
}

// --- Trend ---
export function getTrend() {
  return api.get('/admin/trend')
}

// --- Contest Problems ---
export function listContestProblems(contestId) {
  return api.get(`/admin/contests/${contestId}/problems`)
}
export function addContestProblem(contestId, data) {
  return api.post(`/admin/contests/${contestId}/problems`, data)
}
export function removeContestProblem(contestId, cpId) {
  return api.delete(`/admin/contests/${contestId}/problems/${cpId}`)
}

// --- Contest Announcements ---
export function listContestAnnouncements(contestId) {
  return api.get(`/admin/contests/${contestId}/announcements`)
}
export function createContestAnnouncement(contestId, data) {
  return api.post(`/admin/contests/${contestId}/announcements`, data)
}
export function updateContestAnnouncement(contestId, aid, data) {
  return api.put(`/admin/contests/${contestId}/announcements/${aid}`, data)
}
export function deleteContestAnnouncement(contestId, aid) {
  return api.delete(`/admin/contests/${contestId}/announcements/${aid}`)
}

// --- Posts ---
export function listPosts(keyword) {
  return api.get('/admin/posts', { params: keyword ? { keyword } : {} })
}
export function deletePost(id) {
  return api.delete(`/admin/posts/${id}`)
}

// --- Stats ---
export function getAdminStats() {
  return api.get('/admin/stats')
}
export function getMonitor() {
  return api.get('/admin/monitor')
}

export function listAccounts() {
  return api.get('/admin/accounts')
}

export function createAccount(data) {
  return api.post('/admin/accounts', data)
}

export function updateAccount(id, data) {
  return api.put(`/admin/accounts/${id}`, data)
}

export function deleteAccount(id) {
  return api.delete(`/admin/accounts/${id}`)
}

export function getAdminProfile(account) {
  return api.get('/admin/profile', { params: { account } })
}

// --- Logs ---
export function getOperationLogs(params) {
  return api.get('/admin/logs', { params })
}

// --- Reports ---
export function listReports(params) {
  return api.get('/admin/reports', { params })
}
export function updateReportStatus(id, data) {
  return api.put(`/admin/reports/${id}`, data)
}

export function updateAdminProfile(account, data) {
  return api.put('/admin/profile', data, { params: { account } })
}

// --- CSV 导出 ---
export function exportUsersCsv() {
  return api.get('/admin/export/users', { responseType: 'blob' })
}
export function exportSubmissionsCsv(params) {
  return api.get('/admin/export/submissions', { params, responseType: 'blob' })
}

// --- 题目版本管理 ---
export function fetchProblemVersions(problemId, limit = 5) {
  return api.get(`/admin/problems/${problemId}/versions`, { params: { limit } })
}
export function fetchProblemVersion(problemId, versionId) {
  return api.get(`/admin/problems/${problemId}/versions/${versionId}`)
}
export function restoreProblemVersion(problemId, versionId) {
  return api.post(`/admin/problems/${problemId}/versions/${versionId}/restore`)
}

// --- 数据库备份 (F82) ---
export function backupDatabase() {
  return api.post('/admin/backup')
}

// --- F89: 页面分析 ---
export function getPageviews(days = 7) {
  return api.get('/admin/analytics/pageviews', { params: { days } })
}
export function getRecentVisitors(limit = 50) {
  return api.get('/admin/analytics/recent-visitors', { params: { limit } })
}
export function getVisitorTrend(days = 30) {
  return api.get('/admin/analytics/visitor-trend', { params: { days } })
}

// --- F90: 题目难度分析 ---
export function getDifficultyAnalytics() {
  return api.get('/admin/analytics/difficulty')
}

// --- 页面访问追踪 (F89) ---
export function trackPageview(path, title) {
  return api.post('/analytics/pageview', { path, title }, { _skipRedirect: true }).catch(() => {})
}

// --- 批量删除 ---
export function deleteUsersBatch(ids)       { return api.delete('/admin/users/batch', { data: ids }) }
export function deleteProblemsBatch(ids)    { return api.delete('/admin/problems/batch', { data: ids }) }
export function deleteSubmissionsBatch(ids) { return api.delete('/admin/submissions/batch', { data: ids }) }
export function deleteContestsBatch(ids)    { return api.delete('/admin/contests/batch', { data: ids }) }
export function deletePostsBatch(ids)       { return api.delete('/admin/posts/batch', { data: ids }) }
export function deleteReportsBatch(ids)     { return api.delete('/admin/reports/batch', { data: ids }) }
export function deleteAccountsBatch(ids)    { return api.delete('/admin/accounts/batch', { data: ids }) }
export function deleteArticlesBatch(ids)    { return api.delete('/admin/articles/batch', { data: ids }) }
export function deleteResourcesBatch(ids)   { return api.delete('/admin/resources/batch', { data: ids }) }
export function deleteNoticesBatch(ids)     { return api.delete('/admin/notices/batch', { data: ids }) }
