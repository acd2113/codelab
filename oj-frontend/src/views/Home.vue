<template>
  <div class="page-container">
    <!-- ===== 名人名言 ===== -->
    <section class="quote-card animate-in">
      <div class="quote-accent-bar"></div>
      <div class="quote-body">
        <span class="quote-mark">&ldquo;</span>
        <p class="quote-text">{{ currentQuote.text }}</p>
        <span class="quote-mark quote-mark-close">&rdquo;</span>
      </div>
      <p class="quote-author">{{ currentQuote.author }}</p>
      <button class="quote-next-btn" @click="nextQuote">
        <el-icon><Refresh /></el-icon>
        <span>{{ $t('home.shuffle') }}</span>
      </button>
    </section>

    <!-- ===== 搜索栏 ===== -->
    <div class="home-search">
      <el-input
        v-model="searchQuery"
        :placeholder="$t('home.searchPlaceholder')"
        size="large"
        clearable
        @keyup.enter="doSearch"
      >
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>
    </div>

    <!-- ===== 主体 ===== -->
    <div class="home-grid">
      <section class="home-main">
      <!-- ===== 动态几何背景 + Hero 内容 ===== -->
      <div class="ambient-hero animate-in">
        <div class="ambient-orb orb-1"></div>
        <div class="ambient-orb orb-2"></div>
        <div class="ambient-orb orb-3"></div>
        <div class="ambient-orb orb-4"></div>
        <div class="ambient-ring ring-1"></div>
        <div class="ambient-ring ring-2"></div>
        <div class="ambient-grid"></div>
        <div class="ambient-scan"></div>
        <div class="ambient-content">
          <h1 class="ambient-title">CodeLab OJ</h1>
          <p class="ambient-sub">在线判题 · 竞赛训练 · 技术交流</p>
          <div class="ambient-actions">
            <router-link to="/problems" class="ambient-btn ambient-btn-primary">开始刷题</router-link>
            <router-link to="/articles" class="ambient-btn ambient-btn-ghost">浏览文章</router-link>
            <router-link to="/resources" class="ambient-btn ambient-btn-ghost">查看资料</router-link>
          </div>
        </div>
      </div>

      <!-- 即将开始的竞赛 -->
      <div class="card contest-card animate-in stagger-3" v-if="upcomingContest">
        <div class="contest-card-inner">
          <div class="contest-card-left">
            <span class="contest-badge">{{ $t('home.upcoming') }}</span>
            <h3 class="contest-card-title">{{ upcomingContest.title }}</h3>
            <p class="contest-card-desc" v-if="upcomingContest.description">{{ upcomingContest.description }}</p>
            <div class="contest-card-actions">
              <router-link :to="`/contest/${upcomingContest.id}`" class="btn-primary btn-sm">{{ $t('home.viewDetail') }}</router-link>
              <span class="contest-card-time">{{ formatContestTime(upcomingContest.startTime) }}</span>
            </div>
          </div>
          <div class="contest-card-right">
            <div class="countdown">
              <span class="countdown-label">{{ $t('home.countdownTo') }}</span>
              <span class="countdown-value">{{ countdownText }}</span>
            </div>
          </div>
        </div>
      </div>
      <div class="card contest-card contest-card--empty animate-in stagger-3" v-else>
        <div class="contest-empty">
          <p class="contest-empty-title">{{ $t('home.noContestTitle') }}</p>
          <p class="contest-empty-sub">{{ $t('home.noContestSub') }}</p>
          <router-link to="/contests" class="section-link">{{ $t('home.viewPastContests') }}</router-link>
        </div>
      </div>
      </section>

      <!-- 右栏 -->
      <aside class="home-side">
        <!-- 个人信息 -->
        <div class="card profile-card animate-in stagger-1" v-if="userStore.isLoggedIn" @click="$router.push('/profile')" style="cursor:pointer">
          <div class="profile-top">
            <img v-if="userStore.avatar" :src="userStore.avatar" class="profile-avatar-img" />
            <div v-else class="profile-avatar">{{ userStore.account?.charAt(0)?.toUpperCase() }}</div>
            <div class="profile-meta">
              <p class="profile-name">{{ userStore.account }}</p>
              <p class="profile-sub">{{ t('home.submitStats') }} {{ profileStats.submissions }} &middot; {{ t('home.acStats') }} {{ profileStats.accepted }} &middot; {{ t('home.passRateLabel') }} {{ acRate }}%</p>
            </div>
          </div>
        </div>
        <div class="card profile-card profile-card--guest animate-in stagger-1" v-else>
          <div class="guest-inline">
            <p class="guest-title">{{ $t('home.joinCodeLab') }}</p>
            <div class="guest-actions">
              <router-link to="/login" class="btn-primary btn-sm">{{ $t('home.login') }}</router-link>
              <router-link to="/register" class="btn-outline btn-sm">{{ $t('home.register') }}</router-link>
            </div>
          </div>
        </div>

        <!-- 每日一题 + 提交日历 -->
        <div class="card daily-heatmap-card animate-in stagger-2" v-if="dailyProblem">
          <div class="dh-left">
            <div class="daily-head">
              <span class="sidebar-label">{{ $t('home.dailyProblem') }}</span>
              <button class="daily-shuffle" @click="refreshDaily" :title="$t('home.shuffle')">
                <el-icon><Refresh /></el-icon>
              </button>
            </div>
            <router-link :to="`/problem/${dailyProblem.id}`" class="daily-link">
              <span class="daily-id">#{{ String(dailyProblem.id).padStart(4, '0') }}</span>
              <span class="daily-title">{{ dailyProblem.title }}</span>
            </router-link>
            <div class="daily-meta">
              <span class="diff-badge" :class="`diff-${dailyProblem.difficulty || 'EASY'}`">
                {{ diffLabel(dailyProblem.difficulty) }}
              </span>
              <span class="meta-sep">&middot;</span>
              <span v-if="dailyProblem.passRate != null">{{ $t('home.passRate') }} {{ dailyProblem.passRate }}%</span>
            </div>
            <div class="daily-search">
              <el-input
                v-model="dailyQuery"
                :placeholder="$t('home.jumpPlaceholder')"
                size="small"
                clearable
                @keyup.enter="jumpToProblem"
              >
                <template #suffix>
                  <el-icon class="search-icon" @click="jumpToProblem" style="cursor:pointer"><Search /></el-icon>
                </template>
              </el-input>
            </div>
          </div>
          <div class="dh-right" v-if="userStore.isLoggedIn">
            <span class="sidebar-label">{{ $t('home.recentWeek') }}</span>
            <svg class="week-chart" viewBox="0 0 200 80">
              <!-- Y axis -->
              <line x1="30" y1="4" x2="30" y2="60" stroke="var(--color-border)" stroke-width="1" />
              <!-- X axis -->
              <line x1="30" y1="60" x2="196" y2="60" stroke="var(--color-border)" stroke-width="1" />
              <!-- Y labels -->
              <text x="26" y="8" text-anchor="end" font-size="8" fill="var(--color-muted)">{{ maxCount }}</text>
              <text x="26" y="34" text-anchor="end" font-size="8" fill="var(--color-muted)">{{ Math.round(maxCount/2) }}</text>
              <text x="26" y="60" text-anchor="end" font-size="8" fill="var(--color-muted)">0</text>
              <!-- Bars -->
              <template v-for="(d, i) in weekData" :key="d.ds">
                <rect :x="barX(i)" :y="barY(d.pct)" :width="barW" :height="barH(d.pct)" rx="2" fill="var(--color-accent)" opacity="0.8" >
                  <title>{{ d.count }}{{ $t('home.submissionsCount') }}</title>
                </rect>
                <text :x="barX(i)+barW/2" y="72" text-anchor="middle" font-size="9" fill="var(--color-muted)">{{ d.day }}</text>
              </template>
            </svg>
          </div>
          <div class="dh-right" v-else>
            <span class="sidebar-label">{{ $t('home.quoteOfDay') }}</span>
            <blockquote class="mini-quote">「{{ quoteOfDay.text }}」</blockquote>
            <p class="mini-quote-author">&mdash; {{ quoteOfDay.author }}</p>
          </div>
        </div>
        <div class="card daily-heatmap-card animate-in stagger-2" v-else>
          <div class="sidebar-label">{{ $t('home.dailyProblem') }}</div>
          
          
          <div class="loading-placeholder"></div>
        </div>

        <!-- 公告 -->
        <div class="card announce-card animate-in stagger-3" v-if="announcement">
          <div class="sidebar-label">{{ $t('home.announcement') }}</div>
          <h3 class="announce-title">{{ announcement.title }}</h3>
          <p class="announce-body">{{ announcement.content }}</p>
          <p class="announce-time">{{ formatTime(announcement.updatedAt) }}</p>
        </div>
        <div class="card announce-card announce-card--empty animate-in stagger-3" v-else>
          <div class="sidebar-label">{{ $t('home.announcement') }}</div>
          <p class="announce-body" style="color: var(--color-muted);">{{ $t('home.noAnnouncement') }}</p>
        </div>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { useUserStore } from '@/stores/user'
import { getAnnouncement, getRandomProblem } from '@/api/home'
import { getPassRate } from '@/api/problem'
import { getHistory, getMySubmissions } from '@/api/submission'
import { listContests } from '@/api/contest'
import { Refresh, Search } from '@element-plus/icons-vue'
import { QUOTES } from '@/constants/quotes'
const router = useRouter()
const userStore = useUserStore()
const { t, locale } = useI18n()

const dailyProblem = ref(null)
const announcement = ref(null)

function particleStyle(n) {
  const left = Math.random() * 100
  const delay = Math.random() * 6
  const size = 2 + Math.random() * 4
  const duration = 8 + Math.random() * 12
  return {
    left: left + '%',
    width: size + 'px',
    height: size + 'px',
    animationDelay: delay + 's',
    animationDuration: duration + 's',
    opacity: 0.15 + Math.random() * 0.25
  }
}
const history = ref([])
const DAY_NAMES = ['日', '一', '二', '三', '四', '五', '六']
const weekData = computed(() => {
  const map = {}
  history.value.forEach(h => { map[h.date] = h.count })
  const days = []
  for (let i = 6; i >= 0; i--) {
    const d = new Date(); d.setDate(d.getDate() - i)
    const ds = d.toISOString().split('T')[0]
    const count = map[ds] || 0
    days.push({ day: DAY_NAMES[d.getDay()], count, ds })
  }
  const max = Math.max(...days.map(d => d.count), 1)
  days.forEach(d => d.pct = Math.round(d.count / max * 100))
  return days
})
const maxCount = computed(() => Math.max(...weekData.value.map(d => d.count), 1))
const barW = 18
const barX = i => 36 + i * (barW + 6)
const barY = pct => 60 - pct * 0.55
const barH = pct => Math.max(pct * 0.55, 1)
const searchQuery = ref('')
const dailyQuery = ref('')
const profileStats = ref({ submissions: 0, accepted: 0 })
const acRate = computed(() => {
  if (profileStats.value.submissions === 0) return 0
  return Math.round((profileStats.value.accepted / profileStats.value.submissions) * 100)
})
const upcomingContest = ref(null)
const countdownText = ref('')
let countdownTimer = null

function randomQuote(exclude) {
  const pool = exclude ? QUOTES.filter(q => q.text !== exclude.text) : QUOTES
  return pool[Math.floor(Math.random() * pool.length)]
}
const currentQuote = ref(randomQuote())
function nextQuote() {
  currentQuote.value = randomQuote(currentQuote.value)
}
const quoteOfDay = randomQuote(currentQuote.value)

function diffLabel(d) {
  const map = { EASY: { zh: '简单', en: 'Easy' }, MEDIUM: { zh: '中等', en: 'Medium' }, HARD: { zh: '困难', en: 'Hard' } }
  const entry = map[d]
  if (!entry) return d
  return entry[locale] || d
}
function diffShort(d) { return { EASY: 'EZ', MEDIUM: 'MD', HARD: 'HD' }[d] || d }
function formatTime(t) { return t ? new Date(t).toLocaleDateString(locale.value === 'en' ? 'en-US' : 'zh-CN') : '' }




function formatContestTime(t) {
  if (!t) return ''
  const d = new Date(t)
  if (locale.value === 'en') {
    const months = ['Jan','Feb','Mar','Apr','May','Jun','Jul','Aug','Sep','Oct','Nov','Dec']
    return `${months[d.getMonth()]} ${d.getDate()}, ${String(d.getHours()).padStart(2,'0')}:${String(d.getMinutes()).padStart(2,'0')}`
  }
  return `${d.getMonth()+1}月${d.getDate()}日 ${String(d.getHours()).padStart(2,'0')}:${String(d.getMinutes()).padStart(2,'0')}`
}

function updateCountdown(startTime) {
  const now = new Date()
  const start = new Date(startTime)
  const diff = start - now
  if (diff <= 0) { countdownText.value = t('home.started'); if (countdownTimer) { clearInterval(countdownTimer); countdownTimer = null; } return }
  const days = Math.floor(diff / 86400000)
  const hours = Math.floor((diff % 86400000) / 3600000)
  const mins = Math.floor((diff % 3600000) / 60000)
  if (days > 0) countdownText.value = `${days}${t('home.days')}${hours}${t('home.hours')}`
  else if (hours > 0) countdownText.value = `${hours}${t('home.hours')}${mins}${t('home.minutes')}`
  else countdownText.value = `${mins}${t('home.minutes')}`
}
function doSearch() {
  const q = searchQuery.value.trim()
  if (!q) return
  router.push(`/problems?search=${encodeURIComponent(q)}`)
}

function jumpToProblem() {
  const q = dailyQuery.value.trim()
  if (!q) return
  // 如果是纯数字，直接跳转题号
  if (/^\d+$/.test(q)) {
    router.push(`/problem/${q}`)
  }
  // 否则跳转到搜索页
  else {
    router.push(`/problems?search=${encodeURIComponent(q)}`)
  }
}

async function refreshDaily() {
  try {
    const r = await getRandomProblem()
    if (r?.id) {
      const { getProblem } = await import('@/api/problem')
      const detail = await getProblem(r.id)
      try { const rate = await getPassRate(r.id); detail.passRate = rate } catch (e) { console.error('获取通过率失败:', e) }
      dailyProblem.value = detail
    }
  } catch (e) { console.error('刷新每日一题失败:', e) }
}

onMounted(async () => {
  // 每日一题
  try {
    const r = await getRandomProblem()
    if (r?.id) {
      const { getProblem } = await import('@/api/problem')
      const detail = await getProblem(r.id)
      try { const rate = await getPassRate(r.id); detail.passRate = rate } catch (e) { console.error('获取通过率失败:', e) }
      dailyProblem.value = detail
    }
  } catch (e) { console.error('加载每日一题失败:', e) }

  // 公告
  try { announcement.value = await getAnnouncement() } catch (e) { console.error('加载公告失败:', e) }

  // 即将开始的竞赛
  try {
    const contests = await listContests()
    const upcoming = (contests || [])
      .filter(c => c.status === 'UPCOMING')
      .sort((a, b) => new Date(a.startTime) - new Date(b.startTime))
    if (upcoming.length > 0) {
      upcomingContest.value = upcoming[0]
      updateCountdown(upcoming[0].startTime)
      countdownTimer = setInterval(() => updateCountdown(upcoming[0].startTime), 60000)
    }
  } catch (e) { console.error('加载竞赛列表失败:', e) }


  // 登录用户数据
  if (userStore.isLoggedIn) {
    try { history.value = await getHistory() } catch (e) { console.error('获取提交历史失败:', e) }
    try {
      const subs = await getMySubmissions()
      if (Array.isArray(subs)) {
        profileStats.value.submissions = subs.length
        profileStats.value.accepted = subs.filter(s => s.status === 'AC').length
      }
    } catch (e) { console.error('获取提交统计失败:', e) }

  }
})

onBeforeUnmount(() => {
  if (countdownTimer) clearInterval(countdownTimer)
})
</script>

<style scoped>
/* ===== 名言卡片 ===== */
.quote-card {
  position: relative;
  background: var(--color-card);
  border: 1px solid var(--color-border);
  border-radius: 12px;
  padding: 40px 56px 36px;
  margin-bottom: 32px;
  text-align: center;
  box-shadow: var(--shadow-card);
  overflow: hidden;
}
.quote-accent-bar {
  position: absolute;
  top: 0; left: 0; right: 0;
  height: 3px;
  background: var(--gradient-brand);
}
.quote-body {
  display: flex;
  align-items: flex-start;
  justify-content: center;
  gap: 4px;
}
.quote-mark {
  font-family: var(--font-display);
  font-size: 40px;
  font-weight: 700;
  color: var(--color-border);
  line-height: 1;
  flex-shrink: 0;
}
.quote-mark-close {
  align-self: flex-end;
  margin-top: 8px;
}
.quote-text {
  font-family: var(--font-display);
  font-size: 20px;
  font-weight: 500;
  line-height: 1.9;
  color: var(--color-text);
  max-width: 640px;
}
.quote-author {
  font-family: var(--font-ui);
  font-size: 14px;
  font-weight: 500;
  color: var(--color-text-secondary);
  margin-top: 20px;
  letter-spacing: 0.3px;
}
.quote-next-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin-top: 18px;
  padding: 7px 22px;
  background: var(--color-accent-light);
  border: 1px solid transparent;
  border-radius: 20px;
  font-family: var(--font-ui);
  font-size: 13px;
  font-weight: 500;
  color: var(--color-accent);
  cursor: pointer;
  transition: all var(--duration-fast);
}
.quote-next-btn:hover {
  background: var(--color-accent);
  color: #fff;
  border-color: var(--color-accent);
  box-shadow: 0 2px 10px rgba(59, 130, 246, 0.35);
}

/* ===== 个人信息卡片 ===== */
.profile-card {
  padding: 16px 20px;
  border-radius: 10px;
  cursor: pointer;
  transition: box-shadow 150ms ease, border-color 150ms ease;
}
.profile-card:hover { box-shadow: var(--shadow-hover); border-color: var(--color-accent); }
.profile-top {
  display: flex;
  align-items: center;
  gap: 14px;
}
.profile-avatar {
  width: 42px;
  height: 42px;
  border-radius: 50%;
  background: var(--gradient-brand);
  color: #fff;
  font-family: var(--font-display);
  font-size: 17px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.profile-avatar-img {
  width: 42px;
  height: 42px;
  border-radius: 50%;
  object-fit: cover;
  flex-shrink: 0;
}
.profile-meta { min-width: 0; }
.profile-name {
  font-size: 15px;
  font-weight: 600;
  color: var(--color-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.profile-sub {
  font-size: 12px;
  color: var(--color-muted);
  margin-top: 2px;
}

/* 未登录 */
.profile-card--guest {
  display: flex;
  align-items: center;
  justify-content: center;
}
.guest-inline {
  text-align: center;
}
.guest-title {
  font-size: 16px;
  font-weight: 700;
  color: var(--color-text);
  margin-bottom: 12px;
}
.guest-actions {
  display: flex;
  gap: 8px;
  justify-content: center;
}
.btn-outline {
  padding: 6px 18px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  font-size: 13px;
  font-weight: 500;
  color: var(--color-text-secondary);
  transition: all var(--duration-fast);
  background: none;
  cursor: pointer;
}
.btn-outline:hover {
  border-color: var(--color-accent);
  color: var(--color-accent);
  text-decoration: none;
}

/* ===== 每日一题 + 日历合并卡片 ===== */
.daily-heatmap-card {
  padding: 18px 20px;
  border-radius: 10px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.dh-left { min-width: 0; }
.dh-right {
  padding-top: 14px;
  border-top: 1px solid var(--color-border-light);
}

/* ===== 搜索栏 ===== */
.home-search { margin: 0 0 20px; max-width: 640px; }

/* ===== 网格 ===== */
.home-grid {
  display: grid;
  grid-template-columns: 1fr 340px;
  gap: var(--spacing-gap);
}
.home-main { min-width: 0; }
.home-side { min-width: 0; display: flex; flex-direction: column; gap: var(--spacing-gap); }

/* ===== 分区标题 ===== */
.section-head {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin-bottom: 12px;
}
.section-head h2 {
  font-weight: 700;
  font-size: 20px;
  color: var(--color-text);
}
.section-sub {
  font-family: var(--font-ui);
  font-size: 13px;
  color: var(--color-muted);
}
.header-spacer { flex: 1; }
.section-link {
  font-family: var(--font-ui);
  font-size: 13px;
  font-weight: 500;
  color: var(--color-accent);
}
.section-link:hover { color: var(--color-accent-dark); }

/* ===== 题库卡片 ===== */
/* ===== 动态几何背景 ===== */
.ambient-hero {
  position: relative; height: 340px; border-radius: 16px; overflow: hidden;
  background: linear-gradient(135deg, color-mix(in srgb, var(--color-accent) 6%, var(--color-card)) 0%, var(--color-card) 50%, color-mix(in srgb, #6366f1 4%, var(--color-card)) 100%);
  border: 1px solid var(--color-border);
}
.ambient-content {
  position: relative; z-index: 2; display: flex; flex-direction: column;
  align-items: center; justify-content: center; height: 100%; text-align: center;
  padding: 20px;
}
.ambient-title {
  font-size: 42px; font-weight: 900; margin: 0 0 12px; color: var(--color-text);
  letter-spacing: -1px; animation: titleIn .6s ease-out both;
}
@keyframes titleIn {
  from { opacity: 0; transform: translateY(16px); }
  to { opacity: 1; transform: translateY(0); }
}
.ambient-sub {
  font-size: 15px; color: var(--color-text-secondary); margin: 0 0 28px;
  letter-spacing: 4px; animation: titleIn .6s .1s ease-out both;
}
.ambient-actions {
  display: flex; gap: 16px; animation: titleIn .6s .2s ease-out both; flex-wrap: wrap; justify-content: center;
}
.ambient-btn {
  display: inline-flex; align-items: center; justify-content: center;
  padding: 14px 36px; border-radius: 14px; font-size: 15px; font-weight: 600;
  text-decoration: none; letter-spacing: .3px; min-width: 140px;
  transition: box-shadow .2s, transform .2s;
}
.ambient-btn:hover { transform: translateY(-1px); }
.ambient-btn:active { transform: translateY(0); }
.ambient-btn-primary {
  background: linear-gradient(135deg, #3b82f6 0%, #6366f1 100%);
  color: #fff;
  box-shadow: 0 2px 12px rgba(59,130,246,.25), inset 0 1px 0 rgba(255,255,255,.15);
  border: 1px solid rgba(255,255,255,.1);
}
.ambient-btn-primary:hover { box-shadow: 0 4px 20px rgba(59,130,246,.35), inset 0 1px 0 rgba(255,255,255,.15); }
.ambient-btn-ghost {
  background: rgba(255,255,255,.04);
  color: var(--color-text);
  border: 1px solid rgba(255,255,255,.12);
  backdrop-filter: blur(12px);
  box-shadow: inset 0 1px 0 rgba(255,255,255,.06);
}
.ambient-btn-ghost:hover {
  border-color: rgba(255,255,255,.22);
  background: rgba(255,255,255,.07);
  box-shadow: 0 2px 16px rgba(0,0,0,.06), inset 0 1px 0 rgba(255,255,255,.08);
}
@media (max-width: 768px) {
  .ambient-hero { height: 280px; }
  .ambient-title { font-size: 28px; }
  .ambient-sub { font-size: 13px; letter-spacing: 2px; }
}
.ambient-grid {
  position: absolute; inset: 0; opacity: .06;
  background-image:
    linear-gradient(rgba(255,255,255,.8) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255,255,255,.8) 1px, transparent 1px);
  background-size: 40px 40px;
  animation: gridShift 20s linear infinite;
}
@keyframes gridShift {
  0% { background-position: 0 0; }
  100% { background-position: 40px 40px; }
}
.ambient-scan {
  position: absolute; left: 0; right: 0; height: 2px;
  background: linear-gradient(90deg, transparent, var(--color-accent), transparent);
  opacity: .3; animation: scanLine 4s ease-in-out infinite;
}
@keyframes scanLine {
  0% { top: 0%; opacity: 0; }
  20% { opacity: .3; }
  80% { opacity: .3; }
  100% { top: 100%; opacity: 0; }
}
.ambient-orb {
  position: absolute; border-radius: 50%; filter: blur(60px); pointer-events: none;
}
.orb-1 { width: 180px; height: 180px; background: color-mix(in srgb, var(--color-accent) 30%, transparent); top: -60px; left: 10%; animation: orbFloat1 12s ease-in-out infinite; }
.orb-2 { width: 140px; height: 140px; background: color-mix(in srgb, #6366f1 25%, transparent); bottom: -40px; right: 15%; animation: orbFloat2 15s ease-in-out infinite; }
.orb-3 { width: 100px; height: 100px; background: color-mix(in srgb, #a855f7 20%, transparent); top: 30%; right: 30%; animation: orbFloat3 10s ease-in-out infinite; }
.orb-4 { width: 120px; height: 120px; background: color-mix(in srgb, var(--color-accent) 20%, transparent); bottom: 20%; left: 40%; animation: orbFloat2 14s ease-in-out infinite reverse; }
@keyframes orbFloat1 {
  0%, 100% { transform: translate(0,0) scale(1); }
  25% { transform: translate(60px, -30px) scale(1.2); }
  50% { transform: translate(-20px, 20px) scale(.85); }
  75% { transform: translate(-40px, -10px) scale(1.1); }
}
@keyframes orbFloat2 {
  0%, 100% { transform: translate(0,0) scale(1); }
  33% { transform: translate(-50px, 20px) scale(1.15); }
  66% { transform: translate(30px, -25px) scale(.9); }
}
@keyframes orbFloat3 {
  0%, 100% { transform: translate(0,0) scale(1); }
  50% { transform: translate(40px, 30px) scale(1.3); }
}
.ambient-ring {
  position: absolute; border-radius: 50%; pointer-events: none; border: 1px solid;
}
.ring-1 { width: 200px; height: 200px; border-color: color-mix(in srgb, var(--color-accent) 15%, transparent); top: 20%; right: 10%; animation: ringPulse 6s ease-in-out infinite; }
.ring-2 { width: 160px; height: 160px; border-color: color-mix(in srgb, #6366f1 12%, transparent); bottom: 10%; left: 15%; animation: ringPulse 8s ease-in-out infinite reverse; }
@keyframes ringPulse {
  0%, 100% { transform: scale(1); opacity: .5; }
  50% { transform: scale(1.3); opacity: .2; }
}

.item-title {
  flex: 1;
  font-family: var(--font-ui);
  font-size: 15px;
  font-weight: 500;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--color-text);
}
.item-tags { display: flex; gap: 4px; flex-shrink: 0; }
.item-diff { flex-shrink: 0; min-width: 36px; text-align: right; }

/* 难度徽章 */
.diff-badge {
  font-family: var(--font-mono);
  font-size: 11px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: var(--radius-sm);
  letter-spacing: 0.3px;
}
.diff-EASY  { color: var(--color-ac);  background: var(--color-ac-light);  border: 1px solid rgba(16, 185, 129, 0.2); }
.diff-MEDIUM { color: var(--color-tle); background: var(--color-tle-light); border: 1px solid rgba(245, 158, 11, 0.2); }
.diff-HARD  { color: var(--color-wa); background: var(--color-wa-light); border: 1px solid rgba(239, 68, 68, 0.2); }

/* ===== 竞赛卡片 ===== */
.contest-card {
  margin-top: var(--spacing-gap);
  border-radius: 10px;
  padding: 0;
  overflow: hidden;
  border-left: 3px solid var(--color-purple);
}
.contest-card-inner {
  display: flex;
  padding: 20px 24px;
  gap: 20px;
}
.contest-card-left { flex: 1; min-width: 0; }
.contest-badge {
  display: inline-block;
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 1px;
  text-transform: uppercase;
  color: var(--color-purple);
  background: var(--color-purple-light);
  padding: 2px 10px;
  border-radius: 10px;
  margin-bottom: 10px;
}
.contest-card-title {
  font-size: 16px;
  font-weight: 700;
  color: var(--color-text);
  margin-bottom: 6px;
  line-height: 1.4;
}
.contest-card-desc {
  font-size: 13px;
  color: var(--color-text-secondary);
  line-height: 1.6;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  margin-bottom: 14px;
}
.contest-card-actions {
  display: flex;
  align-items: center;
  gap: 14px;
}
.btn-sm {
  padding: 6px 16px;
  font-size: 13px;
}
.contest-card-time {
  font-size: 13px;
  color: var(--color-muted);
}
.contest-card-right {
  flex-shrink: 0;
  display: flex;
  align-items: center;
}
.countdown {
  text-align: center;
  padding: 14px 20px;
  background: var(--color-purple-light);
  border-radius: 10px;
}
.countdown-label {
  display: block;
  font-size: 11px;
  font-weight: 500;
  color: var(--color-purple);
  letter-spacing: 1px;
  text-transform: uppercase;
  margin-bottom: 4px;
}
.countdown-value {
  font-family: var(--font-mono);
  font-size: 16px;
  font-weight: 700;
  color: var(--color-purple);
}

/* 空状态 */
.contest-card--empty {
  border-left-color: var(--color-border);
}
.contest-empty {
  text-align: center;
  padding: 28px 24px;
}
.contest-empty-icon {
  font-size: 32px;
  display: block;
  margin-bottom: 8px;
}
.contest-empty-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--color-text);
  margin-bottom: 4px;
}
.contest-empty-sub {
  font-size: 13px;
  color: var(--color-muted);
  margin-bottom: 10px;
}

/* ===== 侧栏标签 ===== */
.sidebar-label {
  font-family: var(--font-ui);
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 1.5px;
  text-transform: uppercase;
  color: var(--color-accent);
  flex: 1;
}

.week-chart { width: 100%; height: auto; }

/* ===== 每日一题 ===== */
.daily-card {
  padding: 20px;
  border-radius: 10px;
}
.daily-head {
  display: flex;
  align-items: center;
  margin-bottom: 14px;
}
.daily-shuffle {
  width: 28px; height: 28px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: none;
  border: 1px solid var(--color-border);
  border-radius: 50%;
  color: var(--color-muted);
  cursor: pointer;
  font-size: 13px;
  transition: all var(--duration-fast);
}
.daily-shuffle:hover {
  color: var(--color-accent);
  border-color: var(--color-accent);
  background: var(--color-accent-light);
}
.daily-link {
  display: flex;
  align-items: baseline;
  gap: 8px;
  text-decoration: none !important;
  margin-bottom: 10px;
}
.daily-id {
  font-family: var(--font-mono);
  font-size: 12px;
  color: var(--color-muted);
  flex-shrink: 0;
}
.daily-title {
  font-family: var(--font-display);
  font-size: 18px;
  font-weight: 600;
  color: var(--color-text);
  line-height: 1.4;
  transition: color var(--duration-fast);
}
.daily-link:hover .daily-title { color: var(--color-accent); }
.daily-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  font-family: var(--font-ui);
  font-size: 13px;
  color: var(--color-muted);
  margin-bottom: 14px;
}
.meta-sep { color: var(--color-border); }

.daily-search {
  margin-bottom: 4px;
}
.search-icon { color: var(--color-muted); }
.search-icon:hover { color: var(--color-accent); }

/* ===== 公告 ===== */
.announce-card {
  border-radius: 10px;
}
.announce-title {
  font-family: var(--font-display);
  font-size: 15px;
  font-weight: 600;
  margin-bottom: 8px;
  color: var(--color-text);
}
.announce-body {
  line-height: 1.7;
  color: var(--color-text-secondary);
  font-size: 14px;
}
.announce-time {
  font-family: var(--font-ui);
  font-size: 12px;
  color: var(--color-muted);
  margin-top: 12px;
}

/* 格言小文本 */
.mini-quote {
  font-family: var(--font-display);
  font-size: 13px;
  font-weight: 500;
  line-height: 1.8;
  color: var(--color-text);
  margin: 8px 0 0;
}
.mini-quote-author {
  font-family: var(--font-ui);
  font-size: 11px;
  color: var(--color-muted);
  margin-top: 6px;
  text-align: right;
}

/* ===== 响应式 ===== */
@media (max-width: 768px) {
  .home-grid { grid-template-columns: 1fr; }
  .quote-card { padding: 28px 20px 24px; }
  .quote-text { font-size: 17px; }
  .quote-mark { font-size: 30px; }
}
</style>
