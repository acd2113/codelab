import { createRouter, createWebHistory } from 'vue-router'
import { useAdminStore } from '@/stores/admin'
import { useUserStore } from '@/stores/user'

const routes = [
  { path: '/', name: 'Home', component: () => import('@/views/Home.vue') },
  { path: '/problems', name: 'ProblemList', component: () => import('@/views/ProblemList.vue') },
  { path: '/problem/:id', name: 'ProblemDetail', component: () => import('@/views/ProblemDetail.vue') },
  { path: '/submission/:id', name: 'SubmissionResult', component: () => import('@/views/SubmissionResult.vue') },
  { path: '/contests', name: 'ContestList', component: () => import('@/views/ContestList.vue') },
  { path: '/contest/:id', name: 'ContestDetail', component: () => import('@/views/ContestDetail.vue') },
  { path: '/contest/:id/room', name: 'ContestRoom', component: () => import('@/views/ContestRoom.vue'), meta: { immersive: true } },
  { path: '/contest/:id/ranking', name: 'ContestRanking', component: () => import('@/views/ContestRanking.vue') },
  { path: '/articles', name: 'ArticleList', component: () => import('@/views/ArticleList.vue') },
  { path: '/article/:id', name: 'ArticleDetail', component: () => import('@/views/ArticleDetail.vue') },
  { path: '/article/new', name: 'ArticleNew', component: () => import('@/views/ArticleEditor.vue'), meta: { immersive: true, requireAuth: true } },
  { path: '/article/:id/edit', name: 'ArticleEdit', component: () => import('@/views/ArticleEditor.vue'), meta: { immersive: true, requireAuth: true } },
  { path: '/resources', name: 'ResourceList', component: () => import('@/views/ResourceList.vue') },
  { path: '/resource/:id', name: 'ResourceDetail', component: () => import('@/views/ResourceDetail.vue') },
  { path: '/resource/new', name: 'ResourceNew', component: () => import('@/views/ResourceEditor.vue'), meta: { immersive: true, requireAuth: true } },
  { path: '/resource/:id/edit', name: 'ResourceEdit', component: () => import('@/views/ResourceEditor.vue'), meta: { immersive: true, requireAuth: true } },
  { path: '/discussion', name: 'Discussion', component: () => import('@/views/Discussion.vue') },
  { path: '/discussion/:id', name: 'PostDetail', component: () => import('@/views/PostDetail.vue') },
  { path: '/notifications', name: 'Notifications', component: () => import('@/views/NotificationList.vue') },
  { path: '/bookmarks', name: 'Bookmarks', component: () => import('@/views/Bookmarks.vue'), meta: { requireAuth: true } },
  { path: '/rank', name: 'Rank', component: () => import('@/views/Rank.vue') },
  { path: '/profile', name: 'MyProfile', component: () => import('@/views/MyProfile.vue'), meta: { requireAuth: true } },
  { path: '/profile/:id', name: 'UserProfile', component: () => import('@/views/UserProfile.vue') },
  { path: '/login', name: 'Login', component: () => import('@/views/Login.vue') },
  { path: '/register', name: 'Register', component: () => import('@/views/Register.vue') },
  { path: '/forgot-password', name: 'ForgotPassword', component: () => import('@/views/ForgotPassword.vue') },
  { path: '/about', name: 'About', component: () => import('@/views/About.vue'), meta: { immersive: true } },
  { path: '/feedback', name: 'Feedback', component: () => import('@/views/FeedbackPage.vue') },
  { path: '/system', name: 'AdminLogin', component: () => import('@/views/admin/AdminLogin.vue') },
  { path: '/system/dashboard', component: () => import('@/views/admin/AdminLayout.vue'), meta: { requireAdmin: true }, children: [
    { path: '', component: () => import('@/views/admin/Dashboard.vue') },
  ]},
  { path: '/system/profile', component: () => import('@/views/admin/AdminLayout.vue'), meta: { requireAdmin: true }, children: [
    { path: '', component: () => import('@/views/admin/AdminProfile.vue') },
  ]},
  { path: '/system/users', component: () => import('@/views/admin/AdminLayout.vue'), meta: { requireAdmin: true }, children: [
    { path: '', component: () => import('@/views/admin/UserManage.vue') },
  ]},
  { path: '/system/admins', component: () => import('@/views/admin/AdminLayout.vue'), meta: { requireAdmin: true }, children: [
    { path: '', component: () => import('@/views/admin/AccountManage.vue') },
  ]},
  { path: '/system/problems', component: () => import('@/views/admin/AdminLayout.vue'), meta: { requireAdmin: true }, children: [
    { path: '', component: () => import('@/views/admin/ProblemManage.vue') },
  ]},
  { path: '/system/submissions', component: () => import('@/views/admin/AdminLayout.vue'), meta: { requireAdmin: true }, children: [
    { path: '', component: () => import('@/views/admin/SubmissionManage.vue') },
  ]},
  { path: '/system/contests', component: () => import('@/views/admin/AdminLayout.vue'), meta: { requireAdmin: true }, children: [
    { path: '', component: () => import('@/views/admin/ContestManage.vue') },
  ]},
  { path: '/system/posts', component: () => import('@/views/admin/AdminLayout.vue'), meta: { requireAdmin: true }, children: [
    { path: '', component: () => import('@/views/admin/PostManage.vue') },
  ]},
  { path: '/system/reports', component: () => import('@/views/admin/AdminLayout.vue'), meta: { requireAdmin: true }, children: [
    { path: '', component: () => import('@/views/admin/ReportManage.vue') },
  ]},
  { path: '/system/comments', component: () => import('@/views/admin/AdminLayout.vue'), meta: { requireAdmin: true }, children: [
    { path: '', component: () => import('@/views/admin/CommentManage.vue') },
  ]},
  { path: '/system/feedback', component: () => import('@/views/admin/AdminLayout.vue'), meta: { requireAdmin: true }, children: [
    { path: '', component: () => import('@/views/admin/FeedbackManage.vue') },
  ]},
  { path: '/system/notices', component: () => import('@/views/admin/AdminLayout.vue'), meta: { requireAdmin: true }, children: [
    { path: '', component: () => import('@/views/admin/NoticeManage.vue') },
  ]},
  { path: '/system/settings', component: () => import('@/views/admin/AdminLayout.vue'), meta: { requireAdmin: true }, children: [
    { path: '', component: () => import('@/views/admin/Settings.vue') },
  ]},
  { path: '/system/logs', component: () => import('@/views/admin/AdminLayout.vue'), meta: { requireAdmin: true }, children: [
    { path: '', component: () => import('@/views/admin/OperationLog.vue') },
  ]},
  { path: '/system/articles', component: () => import('@/views/admin/AdminLayout.vue'), meta: { requireAdmin: true }, children: [
    { path: '', component: () => import('@/views/admin/ArticleManage.vue') },
  ]},
  { path: '/system/resources', component: () => import('@/views/admin/AdminLayout.vue'), meta: { requireAdmin: true }, children: [
    { path: '', component: () => import('@/views/admin/ResourceManage.vue') },
  ]},
  { path: '/maintenance', name: 'Maintenance', component: () => import('@/views/Maintenance.vue') },
  { path: '/:pathMatch(.*)*', name: 'NotFound', component: () => import('@/views/NotFound.vue') }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior() { return { top: 0 } }
})

// F89: 页面访问追踪
const PAGE_TITLES = {
  '/': '首页', '/problems': '题目列表', '/contests': '比赛列表',
  '/articles': '文章列表', '/resources': '资料库', '/discussion': '讨论区',
  '/bookmarks': '我的收藏', '/rank': '排行榜', '/profile': '个人中心',
  '/notifications': '消息中心', '/login': '登录', '/register': '注册',
  '/forgot-password': '忘记密码'
}

router.afterEach((to) => {
  if (to.path.startsWith('/system')) return
  const title = PAGE_TITLES[to.path] || document.title || to.path
  import('@/api/admin').then(m => m.trackPageview(to.path, title))
})

router.beforeEach(async (to, from, next) => {
  // 从维护页返回其他页面 → 允许（用户点了刷新）
  if (from.path === '/maintenance' && to.path !== '/maintenance') { next(); return }
  if (to.meta.requireAdmin) {
    const adminStore = useAdminStore()
    if (!adminStore.isLoggedIn) { next('/system'); return }
    if (!adminStore.isVerified) {
      const ok = await adminStore.verifySession()
      if (!ok) { next('/system'); return }
    }
    next()
  } else if (to.meta.requireAuth) {
    const userStore = useUserStore()
    // M-FE-4: quickCheck仅优化UX(避免未登录闪烁)，实际鉴权由httpOnly JWT cookie保证
    const quickCheck = localStorage.getItem('oj_logged_in') === '1'
    if (!userStore.isLoggedIn && !quickCheck) { next('/login?redirect=' + encodeURIComponent(to.path)); return }
    next()
  } else next()
})

export default router
