import api from './index'

export function fetchCategories() { return api.get('/resource/categories') }
export function listResources(params) { return api.get('/resource/list', { params }) }
export function getResource(id) { return api.get(`/resource/${id}`) }
export function searchResources(keyword, page = 1, size = 10) { return api.get('/resource/search', { params: { keyword, page, size } }) }
export function fetchTags() { return api.get('/resource/tags') }
export function toggleBookmark(id) { return api.post(`/resource/${id}/bookmark`) }
export function downloadResource(id) { return api.post(`/resource/${id}/download`) }
export function myBookmarks(page = 1, size = 10) { return api.get('/resource/bookmarks', { params: { page, size } }) }
export function fetchRanking(period = '48h', limit = 6) { return api.get('/resource/ranking', { params: { period, limit } }) }

// 管理端 API
export function listAdminResources(params) { return api.get('/admin/resources', { params }) }
export function createResource(data) { return api.post('/admin/resources', data) }
export function updateResource(id, data) { return api.put(`/admin/resources/${id}`, data) }
export function deleteAdminResource(id) { return api.delete(`/admin/resources/${id}`) }
export function toggleResourceHide(id, hidden) { return api.put(`/admin/resources/${id}/hide`, null, { params: { hidden } }) }

// 文件夹管理
export function listAdminCategories() { return api.get('/admin/resource-categories') }
export function createCategory(data) { return api.post('/admin/resource-categories', data) }
export function deleteCategory(id) { return api.delete(`/admin/resource-categories/${id}`) }
