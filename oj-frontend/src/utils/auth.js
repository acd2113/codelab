// JWT token 现在通过 httpOnly cookie 自动管理（JS 不可读，防止 XSS 窃取）
// cookie 由后端 /user/login 设置，/user/logout 清除，浏览器自动携带
// userId 通过 /user/me 从 JWT 解析获取，存储在 Pinia userStore 中

export function getToken() {
  // httpOnly cookie 无法被 JS 读取，此函数仅为兼容旧代码保留
  return null
}

export function setToken() {
  // token 由后端 httpOnly cookie 管理，前端无需操作
}

export function removeToken() {
  // cookie 由后端 /user/logout 清除，前端仅清除本地缓存
}

// getUserId/setUserId 已废弃 — userId 从 httpOnly cookie JWT 解析（/user/me），
// 不可被客户端脚本篡改。保留空实现供旧代码兼容。
export function getUserId() {
  return null
}

export function setUserId() {
  // 已废弃 — userId 由 httpOnly cookie 管理，客户端不可写
}
