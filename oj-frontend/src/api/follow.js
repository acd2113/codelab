import api from './index'

export function toggleFollow(followedUserId) {
  return api.post('/follow/toggle', { followedUserId })
}

export function getFollowing(userId) {
  return api.get('/follow/following', { params: { userId } })
}

export function getFollowers(userId) {
  return api.get('/follow/followers', { params: { userId } })
}

export function checkFollow(targetUserId) {
  return api.get('/follow/check', { params: { targetUserId } })
}
