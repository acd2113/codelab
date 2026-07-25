<template>
  <header class="navbar">
    <div class="navbar-inner">
      <router-link to="/" class="navbar-logo">
        <img src="/logo.png" alt="CodeLab" class="logo-img" />
        <span class="logo-text">CodeLab</span>
        <span class="logo-sub">代码实验室</span>
      </router-link>

      <nav class="navbar-links desktop-nav">
        <router-link to="/problems" class="nav-link" active-class="nav-link--active">{{ $t('nav.problems') }}</router-link>
        <router-link to="/contests" class="nav-link" active-class="nav-link--active">{{ $t('nav.contests') }}</router-link>
        <router-link to="/articles" class="nav-link" active-class="nav-link--active">{{ $t('nav.articles') }}</router-link>
        <router-link to="/resources" class="nav-link" active-class="nav-link--active">{{ $t('nav.resources') }}</router-link>
        <router-link to="/discussion" class="nav-link" active-class="nav-link--active">{{ $t('nav.discussion') }}</router-link>
        <router-link to="/rank" class="nav-link" active-class="nav-link--active">{{ $t('nav.rank') }}</router-link>
      </nav>

      <div class="navbar-spacer"></div>

      <span class="theme-toggle" @click="theme.toggle()" :title="theme.isDark.value ? $t('theme.switchLight') : $t('theme.switchDark')">
        <svg v-if="!theme.isDark.value" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z"/></svg>
        <svg v-else width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="5"/><line x1="12" y1="1" x2="12" y2="3"/><line x1="12" y1="21" x2="12" y2="23"/><line x1="4.22" y1="4.22" x2="5.64" y2="5.64"/><line x1="18.36" y1="18.36" x2="19.78" y2="19.78"/><line x1="1" y1="12" x2="3" y2="12"/><line x1="21" y1="12" x2="23" y2="12"/><line x1="4.22" y1="19.78" x2="5.64" y2="18.36"/><line x1="18.36" y1="5.64" x2="19.78" y2="4.22"/></svg>
      </span>

      <router-link to="/feedback" class="nav-icon-btn" :title="$t('feedback.title')">
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>
      </router-link>

      <span class="settings-toggle" @click="showSettings = true" :title="$t('settings.title')">
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06A1.65 1.65 0 0 0 4.68 15a1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06A1.65 1.65 0 0 0 9 4.68a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06A1.65 1.65 0 0 0 19.4 9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>
      </span>

      <notification-dropdown v-if="userStore.isLoggedIn" style="margin-right:8px" />

      <div class="navbar-user desktop-user">
        <template v-if="userStore.isLoggedIn">
          <el-dropdown>
            <span class="user-trigger">
              <el-icon><UserFilled /></el-icon>
              {{ userStore.account }}
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item @click="$router.push(`/profile`)">{{ $t('nav.profile') }}</el-dropdown-item>
                <el-dropdown-item divided @click="handleLogout">{{ $t('nav.logout') }}</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </template>
        <template v-else>
          <router-link to="/login" class="nav-link">{{ $t('nav.login') }}</router-link>
          <router-link to="/register" class="nav-link btn-register">{{ $t('nav.register') }}</router-link>
        </template>
      </div>

      <button class="hamburger" @click="mobileOpen = !mobileOpen" :aria-label="$t('common.menu')">
        <span></span><span></span><span></span>
      </button>
    </div>

    <Transition name="slide">
      <nav v-if="mobileOpen" class="mobile-nav">
        <router-link to="/problems" class="nav-link" @click="mobileOpen = false">{{ $t('nav.problems') }}</router-link>
        <router-link to="/contests" class="nav-link" @click="mobileOpen = false">{{ $t('nav.contests') }}</router-link>
        <router-link to="/articles" class="nav-link" @click="mobileOpen = false">{{ $t('nav.articles') }}</router-link>
        <router-link to="/resources" class="nav-link" @click="mobileOpen = false">{{ $t('nav.resources') }}</router-link>
        <router-link to="/discussion" class="nav-link" @click="mobileOpen = false">{{ $t('nav.discussion') }}</router-link>
        <router-link to="/rank" class="nav-link" @click="mobileOpen = false">{{ $t('nav.rank') }}</router-link>
        <router-link to="/feedback" class="nav-link" @click="mobileOpen = false">{{ $t('feedback.title') }}</router-link>
        <div class="mobile-divider"></div>
        <template v-if="userStore.isLoggedIn">
          <router-link :to="`/profile`" class="nav-link" @click="mobileOpen = false">{{ $t('nav.profile') }}</router-link>
          <a class="nav-link" @click="handleLogout">{{ $t('nav.logout') }}</a>
        </template>
        <template v-else>
          <router-link to="/login" class="nav-link" @click="mobileOpen = false">{{ $t('nav.login') }}</router-link>
          <router-link to="/register" class="nav-link" @click="mobileOpen = false">{{ $t('nav.register') }}</router-link>
        </template>
      </nav>
    </Transition>

    <SettingsDrawer v-model="showSettings" />
  </header>
</template>

<script setup>
import { ref } from 'vue'
import { useUserStore } from '@/stores/user'
import { useTheme } from '@/composables/useTheme'
import { useRouter } from 'vue-router'
import NotificationDropdown from '@/components/NotificationDropdown.vue'
import SettingsDrawer from '@/components/SettingsDrawer.vue'
import { UserFilled } from '@element-plus/icons-vue'

const userStore = useUserStore()
const theme = useTheme()
const router = useRouter()
const mobileOpen = ref(false)
const showSettings = ref(false)

function handleLogout() {
  userStore.logout()
  mobileOpen.value = false
  router.push('/')
}
</script>

<style scoped>
.navbar {
  background: var(--navbar-bg);
  backdrop-filter: blur(12px);
  position: sticky;
  top: 0;
  z-index: 100;
  box-shadow: 0 1px 3px rgba(0,0,0,.06);
}
.navbar-inner {
  max-width: 1200px;
  margin: 0 auto;
  height: 56px;
  display: flex;
  align-items: center;
  padding: 0 var(--spacing-page);
  gap: 24px;
}

/* Logo */
.navbar-logo {
  display: flex;
  align-items: center;
  gap: 4px;
  flex-shrink: 0;
  text-decoration: none !important;
}
.logo-img {
  height: 28px;
  width: auto;
  flex-shrink: 0;
  mix-blend-mode: multiply;
}
[data-theme="dark"] .logo-img { mix-blend-mode: normal; }
.logo-text {
  font-family: var(--font-display);
  font-size: 20px;
  font-weight: 700;
  background: var(--gradient-brand);
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
  background-clip: text;
  letter-spacing: -0.3px;
}
.logo-sub {
  font-family: var(--font-ui);
  font-size: 11px;
  font-weight: 500;
  color: var(--color-muted);
  letter-spacing: 1px;
}

/* Nav links */
.navbar-links { display: flex; gap: 2px; }
.navbar-spacer { flex: 1; }
.theme-toggle { display: flex; align-items: center; padding: 4px 6px; cursor: pointer; color: var(--color-text-secondary); border-radius: 6px; transition: all 150ms ease; margin-right: 4px; }
.theme-toggle:hover { color: var(--color-accent); background: var(--color-bg); }
.settings-toggle, .nav-icon-btn { display: flex; align-items: center; padding: 4px 6px; cursor: pointer; color: var(--color-text-secondary); border-radius: 6px; transition: all 150ms ease; margin-right: 4px; }
.settings-toggle:hover, .nav-icon-btn:hover { color: var(--color-accent); background: var(--color-bg); }
.nav-link {
  padding: 6px 16px;
  font-family: var(--font-ui);
  font-size: 14px;
  color: var(--color-text-secondary);
  border-radius: var(--radius-md);
  transition: all var(--duration-fast);
  cursor: pointer;
  white-space: nowrap;
}
.nav-link:hover {
  color: var(--color-accent);
  background: var(--color-accent-light);
  text-decoration: none;
}
.nav-link--active {
  color: var(--color-accent);
  font-weight: 600;
  background: var(--color-accent-light);
}

.navbar-user {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}
.user-trigger {
  cursor: pointer;
  font-family: var(--font-ui);
  font-size: 14px;
  display: flex;
  align-items: center;
  gap: 6px;
  color: var(--color-text);
}

/* Register CTA button */
.btn-register {
  padding: 6px 18px;
  background: var(--gradient-brand);
  color: #fff !important;
  font-weight: 500;
  border-radius: var(--radius-md);
  box-shadow: 0 2px 8px rgba(59, 130, 246, 0.25);
}
.btn-register:hover {
  box-shadow: 0 4px 14px rgba(59, 130, 246, 0.35);
  transform: translateY(-1px);
  background: var(--gradient-brand-hover);
}

/* Hamburger */
.hamburger {
  display: none;
  flex-direction: column;
  gap: 5px;
  background: none;
  border: none;
  cursor: pointer;
  padding: 4px;
  flex-shrink: 0;
}
.hamburger span {
  display: block;
  width: 20px;
  height: 2px;
  background: var(--color-text);
  border-radius: 1px;
  transition: transform var(--duration-fast);
}

/* Mobile drawer */
.mobile-nav {
  display: flex;
  flex-direction: column;
  padding: 8px var(--spacing-page) 16px;
  border-bottom: 1px solid var(--color-border);
  background: var(--color-card);
}
.mobile-nav .nav-link {
  padding: 10px 0;
  border-bottom: 1px solid var(--color-border-light);
}
.mobile-nav .nav-link:last-of-type {
  border-bottom: none;
}
.mobile-divider {
  height: 1px;
  background: var(--color-border);
  margin: 4px 0;
}

/* Slide transition */
.slide-enter-active, .slide-leave-active {
  transition: all 0.2s ease;
  overflow: hidden;
}
.slide-enter-from, .slide-leave-to {
  opacity: 0;
  max-height: 0;
}
.slide-enter-to, .slide-leave-from {
  opacity: 1;
  max-height: 300px;
}

@media (max-width: 768px) {
  .desktop-nav, .desktop-user { display: none; }
  .hamburger { display: flex; }
  .navbar-spacer { flex: 1; }
}

@media (min-width: 769px) {
  .mobile-nav { display: none !important; }
}
</style>
