import api from './index'

/** 获取关注用户的动态Feed */
export function getFeed(page = 1, size = 20) {
  return api.get('/feed', { params: { page, size } })
}
