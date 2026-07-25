<template>
  <nav class="sidebar">
    <div class="sidebar-brand">
      <span class="brand-icon"><el-icon :size="20"><Monitor /></el-icon></span>
      <span class="brand-text">管理后台</span>
    </div>
    <div class="sidebar-nav">
      <router-link to="/system/dashboard" class="side-item" active-class="side-item--active">
        <el-icon><DataBoard /></el-icon><span>系统概览</span>
      </router-link>
      <router-link to="/system/users" class="side-item" active-class="side-item--active">
        <el-icon><User /></el-icon><span>用户管理</span>
      </router-link>
      <router-link to="/system/admins" class="side-item" active-class="side-item--active">
        <el-icon><Avatar /></el-icon><span>管理员</span>
      </router-link>
      <router-link to="/system/problems" class="side-item" active-class="side-item--active">
        <el-icon><Document /></el-icon><span>题目管理</span>
      </router-link>
      <router-link to="/system/submissions" class="side-item" active-class="side-item--active">
        <el-icon><DataLine /></el-icon><span>提交管理</span>
      </router-link>
      <router-link to="/system/contests" class="side-item" active-class="side-item--active">
        <el-icon><Trophy /></el-icon><span>竞赛管理</span>
      </router-link>
      <router-link to="/system/posts" class="side-item" active-class="side-item--active">
        <el-icon><ChatLineRound /></el-icon><span>帖子管理</span>
      </router-link>
      <router-link to="/system/reports" class="side-item" active-class="side-item--active">
        <el-icon><WarningFilled /></el-icon><span>举报管理</span>
      </router-link>
      <router-link to="/system/comments" class="side-item" active-class="side-item--active">
        <el-icon><ChatDotSquare /></el-icon><span>评论管理</span>
      </router-link>
      <router-link to="/system/feedback" class="side-item" active-class="side-item--active">
        <el-icon><ChatDotRound /></el-icon><span>留言管理</span>
      </router-link>
      <router-link to="/system/articles" class="side-item" active-class="side-item--active">
        <el-icon><Notebook /></el-icon><span>文章管理</span>
      </router-link>
      <router-link to="/system/resources" class="side-item" active-class="side-item--active">
        <el-icon><Collection /></el-icon><span>资料管理</span>
      </router-link>
      <router-link to="/system/notices" class="side-item" active-class="side-item--active">
        <el-icon><Bell /></el-icon><span>公告管理</span>
      </router-link>
      <router-link to="/system/logs" class="side-item" active-class="side-item--active">
        <el-icon><List /></el-icon><span>操作日志</span>
      </router-link>
      <router-link to="/system/settings" class="side-item" active-class="side-item--active">
        <el-icon><Setting /></el-icon><span>系统设置</span>
      </router-link>
    </div>
    <div class="sidebar-footer">
      <span class="footer-user"><el-icon><UserFilled /></el-icon>{{ adminStore.account }}</span>
      <a class="footer-logout" @click="handleLogout"><el-icon><SwitchButton /></el-icon></a>
    </div>
  </nav>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { useAdminStore } from '@/stores/admin'
import { Monitor, DataBoard, User, Avatar, Document, DataLine, Trophy, ChatLineRound, WarningFilled, Notebook, Collection, Bell, List, Setting, UserFilled, SwitchButton, ChatDotRound, ChatDotSquare } from '@element-plus/icons-vue'
const router = useRouter()
const adminStore = useAdminStore()
function handleLogout() { adminStore.logout(); router.push('/system') }
</script>

<style scoped>
.sidebar {
  width: 220px;
  background: linear-gradient(180deg, #1e293b 0%, #0f172a 100%);
  color: #94a3b8;
  display: flex;
  flex-direction: column;
  flex-shrink: 0;
}
.sidebar-brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 20px 20px 18px;
  border-bottom: 1px solid rgba(255,255,255,.06);
}
.brand-icon { color: #60a5fa; display: flex; }
.brand-text { font-size: 15px; font-weight: 600; color: #e2e8f0; letter-spacing: 2px; }

.sidebar-nav { flex: 1; padding: 8px 0; overflow-y: auto; }
.side-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 20px;
  font-size: 14px;
  color: #94a3b8;
  text-decoration: none;
  margin: 2px 10px;
  border-radius: 8px;
  transition: all .15s;
}
.side-item .el-icon { font-size: 18px; flex-shrink: 0; }
.side-item:hover { color: #e2e8f0; background: rgba(255,255,255,.06); }
.side-item--active {
  color: #fff;
  background: linear-gradient(135deg, #3b82f6, #6366f1);
  box-shadow: 0 2px 8px rgba(59,130,246,.3);
}
.side-item--active .el-icon { color: #fff; }

.sidebar-footer {
  margin-top: auto;
  padding: 14px 20px;
  border-top: 1px solid rgba(255,255,255,.06);
  font-size: 13px;
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.footer-user { display: flex; align-items: center; gap: 8px; color: #cbd5e1; }
.footer-logout { color: #94a3b8; cursor: pointer; display: flex; align-items: center; padding: 4px; border-radius: 6px; transition: all .15s; }
.footer-logout:hover { color: #f87171; background: rgba(248,113,113,.1); }
</style>
