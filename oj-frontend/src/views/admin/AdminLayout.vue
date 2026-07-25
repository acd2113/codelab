<template>
  <div class="admin-shell">
    <header class="admin-topbar">
      <span class="topbar-title">CodeLab · 管理后台</span>
      <div class="topbar-right">
        <el-dropdown trigger="hover">
          <span class="user-trigger">
            <el-icon><UserFilled /></el-icon>
            {{ adminStore.account }}
            <el-icon class="arrow"><ArrowDown /></el-icon>
          </span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item @click="$router.push('/system/profile')">个人信息</el-dropdown-item>
              <el-dropdown-item divided @click="handleLogout">退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
    </header>
    <div class="admin-body">
      <AdminSidebar />
      <div class="admin-content">
        <router-view />
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { useAdminStore } from '@/stores/admin'
import { useTheme } from '@/composables/useTheme'
import { UserFilled, ArrowDown } from '@element-plus/icons-vue'
import AdminSidebar from './AdminSidebar.vue'

const router = useRouter()
const adminStore = useAdminStore()
const theme = useTheme()

onMounted(() => theme.setAdminOverride(true))
onUnmounted(() => theme.setAdminOverride(false))

function handleLogout() { adminStore.logout(); router.push('/system') }
</script>

<style scoped>
.admin-shell { display: flex; flex-direction: column; min-height: 100vh; }
.admin-topbar { display: flex; align-items: center; justify-content: space-between; height: 48px; padding: 0 20px; background: #fff; border-bottom: 1px solid #e8e8e8; flex-shrink: 0; }
.topbar-title { font-size: 16px; font-weight: 600; color: #303133; }
.topbar-right { display: flex; align-items: center; }
.user-trigger { display: flex; align-items: center; gap: 6px; cursor: pointer; font-size: 14px; color: #606266; }
.user-trigger:hover { color: #409eff; }
.arrow { font-size: 12px; }
.admin-body { display: flex; flex: 1; }
.admin-content { flex: 1; overflow-y: auto; }
</style>
