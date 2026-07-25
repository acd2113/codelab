<template>
  <div class="app-shell">
    <ParticleBackground />
    <NavBar v-if="!isAdminRoute && !isImmersive && !appStore.immersive" />
    <main class="app-main">
      <ErrorBoundary>
        <router-view v-slot="{ Component }">
          <transition :name="'page-' + settings.appearance.pageTransition">
            <component :is="Component" :key="$route.path" />
          </transition>
        </router-view>
      </ErrorBoundary>
    </main>
    <AppFooter v-if="!isAdminRoute && !isImmersive && !appStore.immersive" />
    <FeedbackWidget v-if="!isAdminRoute && !isImmersive && !appStore.immersive" />
    <ParticleToggle v-if="!isAdminRoute && !isImmersive && !appStore.immersive" />
    <ScrollToTop v-if="!isAdminRoute && !isImmersive && !appStore.immersive" />
  </div>
</template>

<script setup>
import { computed, watch, onUnmounted } from 'vue'
import { useRoute } from 'vue-router'
import NavBar from '@/components/NavBar.vue'
import AppFooter from '@/components/AppFooter.vue'
import ErrorBoundary from '@/components/ErrorBoundary.vue'
import ParticleBackground from '@/components/ParticleBackground.vue'
import FeedbackWidget from '@/components/FeedbackWidget.vue'
import { useSettings } from '@/composables/useSettings'

const { settings } = useSettings()
import ParticleToggle from '@/components/ParticleToggle.vue'
import ScrollToTop from '@/components/ScrollToTop.vue'
import { useUserStore } from '@/stores/user'
import { useAppStore } from '@/stores/app'
import { useWebSocket } from '@/composables/useWebSocket'

const route = useRoute()
const userStore = useUserStore()
const appStore = useAppStore()
userStore.restore()

const { connect, disconnect, subscribeNotification, subscribeJudgeResult } = useWebSocket()

// 登录后连接WebSocket（httpOnly cookie自动认证）
watch(() => userStore.userId, (uid) => {
  if (uid) {
    connect()
    subscribeJudgeResult(uid, (result) => { /* 判题结果由SubmissionResult页面处理 */ })
    subscribeNotification(uid, (notif) => { userStore.unreadCount = (userStore.unreadCount || 0) + 1 })
  } else {
    disconnect()
  }
}, { immediate: true })

onUnmounted(() => disconnect())

const isAdminRoute = computed(() => route.path.startsWith('/system'))
const isImmersive = computed(() => route.meta.immersive === true)

watch(isImmersive, (val) => appStore.immersive = val, { immediate: true })
</script>

<style>
.app-shell {
  display: flex;
  flex-direction: column;
  min-height: 100vh;
}
.app-main {
  flex: 1;
  position: relative;
}
/* ---- 公共 ---- */
.page-algo-enter-active, .page-algo-leave-active,
.page-binary-enter-active, .page-binary-leave-active,
.page-flip-enter-active, .page-flip-leave-active,
.page-zoom-enter-active, .page-zoom-leave-active,
.page-slide-enter-active, .page-slide-leave-active,
.page-fade-enter-active, .page-fade-leave-active {
  position: absolute; inset: 0;
}

/* ---- binary 二分收敛 ---- */
.page-binary-enter-active { animation: binary-in 0.45s cubic-bezier(0.25, 0.46, 0.45, 0.94); }
.page-binary-leave-active { animation: binary-out 0.25s cubic-bezier(0.55, 0, 1, 0.45); }
@keyframes binary-in {
  0%   { clip-path: inset(0 50% 0 50%); opacity: 0; }
  100% { clip-path: inset(0 0 0 0);       opacity: 1; }
}
@keyframes binary-out {
  0%   { clip-path: inset(0 0 0 0);       opacity: 1; }
  100% { clip-path: inset(0 50% 0 50%); opacity: 0; }
}

/* ---- algo 算法扫描 ---- */
.page-algo-enter-active { animation: algo-in 0.4s cubic-bezier(0.25, 0.46, 0.45, 0.94); }
.page-algo-leave-active { animation: algo-out 0.2s cubic-bezier(0.55, 0, 1, 0.45); }
@keyframes algo-in {
  0%   { clip-path: inset(0 0 100% 0); opacity: 0; }
  100% { clip-path: inset(0 0 0 0);     opacity: 1; }
}
@keyframes algo-out {
  0%   { clip-path: inset(0 0 0 0); opacity: 1; }
  100% { clip-path: inset(0 0 100% 0); opacity: 0; }
}

/* ---- flip 3D翻转 ---- */
.page-flip-enter-active { animation: flip-in 0.45s cubic-bezier(0.25,0.46,0.45,0.94); }
.page-flip-leave-active { animation: flip-out 0.3s cubic-bezier(0.55,0,1,0.45); }
@keyframes flip-in  { 0%{opacity:0;transform:rotateY(90deg)} 100%{opacity:1;transform:rotateY(0)} }
@keyframes flip-out { 0%{opacity:1;transform:rotateY(0)}    100%{opacity:0;transform:rotateY(-90deg)} }

/* ---- zoom 缩放聚焦 ---- */
.page-zoom-enter-active { animation: zoom-in 0.38s cubic-bezier(0.32,0.72,0,1); }
.page-zoom-leave-active { animation: zoom-out 0.22s cubic-bezier(0.55,0,1,0.45); }
@keyframes zoom-in  { 0%{opacity:0;transform:scale(1.06);filter:blur(10px)} 100%{opacity:1;transform:scale(1);filter:blur(0)} }
@keyframes zoom-out { 0%{opacity:1;transform:scale(1);filter:blur(0)}        100%{opacity:0;transform:scale(0.94);filter:blur(8px)} }

/* ---- slide 横向滑入 ---- */
.page-slide-enter-active { animation: slide-in 0.35s cubic-bezier(0.25,0.46,0.45,0.94); }
.page-slide-leave-active { animation: slide-out 0.22s cubic-bezier(0.55,0,1,0.45); }
@keyframes slide-in  { 0%{opacity:0;transform:translateX(-30px)} 100%{opacity:1;transform:translateX(0)} }
@keyframes slide-out { 0%{opacity:1;transform:translateX(0)}     100%{opacity:0;transform:translateX(30px)} }

/* ---- fade 淡入淡出 ---- */
.page-fade-enter-active { transition: opacity 0.25s ease; }
.page-fade-leave-active { transition: opacity 0.18s ease; }
.page-fade-enter-from, .page-fade-leave-to { opacity: 0; }
</style>
