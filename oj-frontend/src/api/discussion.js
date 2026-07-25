import api from './index'

export function listPosts(params) {
  return api.get('/discussion/posts', { params })
}

export function getPost(id) {
  return api.get(`/discussion/posts/${id}`)
}

export function createPost(data) {
  return api.post('/discussion/posts', data)
}

export function updatePost(id, data) {
  return api.put(`/discussion/posts/${id}`, data)
}
export function deletePost(id) {
  return api.delete(`/discussion/posts/${id}`)
}
export function likePost(id) {
  return api.post(`/discussion/posts/${id}/like`)
}
export function votePost(id, voteType) {
  return api.post(`/discussion/posts/${id}/vote`, { voteType })
}

export function listComments(postId, page = 1, size = 10) {
  return api.get(`/discussion/posts/${postId}/comments`, { params: { page, size } })
}

export function createComment(data) {
  return api.post('/discussion/comments', data)
}

export function deleteComment(id) {
  return api.delete(`/discussion/comments/${id}`)
}
export function likeComment(id) {
  return api.post(`/discussion/comments/${id}/like`)
}
export function voteComment(id, voteType) {
  return api.post(`/discussion/comments/${id}/vote`, { voteType })
}

export function uploadFile(file) {
  const formData = new FormData()
  formData.append('file', file)
  return api.post('/discussion/upload', formData)
}

