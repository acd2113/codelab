import api from './index'

export function sendFeedback(data) {
  return api.post('/feedback', data)
}
