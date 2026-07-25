import api from './index'

export function fetchMessages(category, page = 1, size = 10) {
  return api.get('/messages', { params: { category, page, size } })
}

export function markRead(id) {
  return api.put(`/messages/${id}/read`)
}

export function markAllRead(category) {
  return api.put('/messages/read-all', null, { params: { category } })
}

export function fetchUnreadCount() {
  return api.get('/messages/unread')
}

export function sendMessage(recipientUserId, content) {
  return api.post('/messages/send', { recipientUserId, content })
}

export function getConversations(page = 1, size = 50) {
  return api.get('/messages/conversations', { params: { page, size } })
}

export function getConversation(withUserId, page = 1, size = 50) {
  return api.get('/messages/conversation', { params: { withUserId, page, size } })
}

export function deleteMessage(id) {
  return api.delete(`/messages/${id}`)
}
