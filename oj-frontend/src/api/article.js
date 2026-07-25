import api from './index'

export function fetchCategories() { return api.get('/article/categories') }
export function listArticles(params) { return api.get('/article/list', { params }) }
export function getArticle(id) { return api.get(`/article/${id}`) }
export function createArticle(data) { return api.post('/article', data) }
export function updateArticle(id, data) { return api.put(`/article/${id}`, data) }
export function deleteArticle(id) { return api.delete(`/article/${id}`) }
export function searchArticles(keyword, page = 1, size = 10) { return api.get('/article/search', { params: { keyword, page, size } }) }
export function fetchTags() { return api.get('/article/tags') }
export function myArticles(page = 1, size = 10, status) { return api.get('/article/my', { params: { page, size, status } }) }
export function myBookmarks(page = 1, size = 10) { return api.get('/article/bookmarks', { params: { page, size } }) }
export function fetchComments(articleId, page = 1, size = 10) { return api.get(`/article/${articleId}/comments`, { params: { page, size } }) }
export function createComment(articleId, data) { return api.post(`/article/${articleId}/comment`, data) }
export function toggleLike(articleId) { return api.post(`/article/${articleId}/like`) }
export function toggleBookmark(articleId) { return api.post(`/article/${articleId}/bookmark`) }

// 关注的人的文章列表（需后端实现 GET /article/following）
export function fetchFollowingArticles(page = 1, size = 10) {
  return api.get('/article/following', { params: { page, size } })
}
// 我点赞过的文章列表（需后端实现 GET /article/liked）
export function fetchLikedArticles(page = 1, size = 10) {
  return api.get('/article/liked', { params: { page, size } })
}
// 我评论过的文章列表（需后端实现 GET /article/commented）
export function fetchCommentedArticles(page = 1, size = 10) {
  return api.get('/article/commented', { params: { page, size } })
}
// 文章阅读排行榜（需后端实现 GET /article/ranking）
export function fetchArticleRanking(period = '48h', limit = 6) {
  return api.get('/article/ranking', { params: { period, limit } })
}

// 自动保存
export function autosaveArticle(data) { return api.post('/article/autosave', data) }

// 版本管理
export function fetchVersions(articleId, limit = 5) { return api.get(`/article/${articleId}/versions`, { params: { limit } }) }
export function fetchVersion(articleId, versionId) { return api.get(`/article/${articleId}/versions/${versionId}`) }
export function restoreVersion(articleId, versionId) { return api.post(`/article/${articleId}/versions/${versionId}/restore`) }

// Admin
export function listAdminArticles(params) { return api.get('/admin/articles', { params }) }
export function deleteAdminArticle(id) { return api.delete(`/admin/articles/${id}`) }
export function toggleArticleHide(id, hidden) { return api.put(`/admin/articles/${id}/hide`, null, { params: { hidden } }) }
