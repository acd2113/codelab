import api from './index'

/** 切换屏蔽状态：屏蔽/取消屏蔽 */
export function toggleBlock(blockedUserId) {
  return api.post('/block/toggle', { blockedUserId })
}

/** 获取我的屏蔽列表 */
export function getBlockList(page = 0, size = 200) {
  return api.get('/block/list', { params: { page, size } })
}

/** 解除屏蔽 */
export function removeBlock(blockedUserId) {
  return api.delete('/block/remove', { data: { blockedUserId } })
}

/** 检查是否已屏蔽某用户 */
export function checkBlock(targetUserId) {
  return api.get('/block/check', { params: { targetUserId } })
}

/** 获取我屏蔽的用户ID列表（供前端过滤用） */
export function getBlockedByMe() {
  return api.get('/block/blocked-by-me')
}
