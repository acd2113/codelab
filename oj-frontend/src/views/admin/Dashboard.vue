<template>
  <div class="main" v-loading="loading">
    <h2>系统概览</h2>
    <div class="stats-row">
      <div class="stat-box" v-for="s in statCards" :key="s.label">
        <div class="stat-icon" :style="{color:s.color}"><el-icon :size="28"><component :is="s.icon" /></el-icon></div>
        <div class="stat-info"><div class="stat-num">{{ s.today }}<span v-if="s.up" class="stat-arrow">↑</span></div><div class="stat-label">{{ s.label }} <span class="stat-total">{{ s.value }}</span></div></div>
      </div>
    </div>
    <div class="two-col">
      <div class="info-card">
        <div class="info-title">提交趋势（近30天）</div>
        <div style="padding:16px"><div ref="chartRef" style="height:260px" /></div>
      </div>
      <div class="info-card">
        <div class="info-title">服务器信息</div>
        <table><tbody>
          <tr><td>服务器时间</td><td>{{ data.serverTime }}</td></tr>
          <tr><td>判题队列深度</td><td><span class="badge warn">{{ data.queueMessageCount ?? 0 }}</span></td></tr>
          <tr><td>队列消费者</td><td>{{ data.queueConsumerCount ?? 0 }}</td></tr>
          <tr><td>待判题数</td><td><span class="badge warn">{{ data.pendingCount || 0 }}</span></td></tr>
          <tr><td>通过提交</td><td><span class="badge ok">{{ data.acceptedCount || 0 }}</span></td></tr>
          <tr><td>总提交数</td><td>{{ data.totalSubmissions || 0 }}</td></tr>
          <tr><td>总用户数</td><td>{{ data.totalUsers || 0 }}</td></tr>
          <tr><td>题目数量</td><td>{{ data.totalProblems || 0 }}</td></tr>
          <tr><td colspan="2" class="section-header">资源用量</td></tr>
          <tr><td>堆内存使用</td><td>
            <span class="badge" :class="heapPercent > 80 ? 'danger' : heapPercent > 60 ? 'warn' : 'ok'">
              {{ formatBytes(data.heapUsed) }} / {{ formatBytes(data.heapMax) }}
            </span>
            <div class="heap-bar"><div class="heap-fill" :style="{ width: heapPercent + '%', background: heapPercent > 80 ? '#f56c6c' : heapPercent > 60 ? '#e6a23c' : '#67c23a' }"></div></div>
          </td></tr>
          <tr><td>堆空闲</td><td>{{ formatBytes(data.heapFree) }}</td></tr>
          <tr><td>CPU 核心</td><td>{{ data.cpuCores || 0 }}</td></tr>
        </tbody></table>
      </div>
    </div>
    <!-- 访客趋势 + 访客流水 -->
    <div class="two-col" style="margin-top:16px">
      <div class="info-card">
        <div class="info-title">访客趋势（近30天）</div>
        <div style="padding:16px"><div ref="visitorTrendRef" style="height:260px" /></div>
      </div>
      <div class="info-card">
        <div class="info-title">近期访客流水</div>
        <div style="padding:6px 20px;max-height:320px;overflow-y:auto">
          <table v-if="visitorLog.length" class="pv-table">
            <thead><tr><th>时间</th><th>IP</th><th>页面</th><th>用户</th></tr></thead>
            <tbody>
              <tr v-for="(v, i) in visitorLog.slice(0, 20)" :key="i">
                <td class="v-time">{{ v.createTime?.replace('T',' ')?.substring(5,16) }}</td>
                <td class="v-ip">{{ v.ipAddress }}</td>
                <td class="v-page">{{ v.title || v.path }}</td>
                <td class="v-user">{{ v.userAccount === 'anonymous' ? '访客' : v.userAccount }}</td>
              </tr>
            </tbody>
          </table>
          <div v-else class="empty-hint">暂无数据</div>
        </div>
      </div>
    </div>
    <!-- F90: 题目难度分布 -->
    <div class="two-col" style="margin-top:16px">
      <div class="info-card">
        <div class="info-title">题目难度分布 & 平均通过率</div>
        <div style="padding:16px"><div ref="diffChartRef" style="height:260px" /></div>
      </div>
      <!-- F89: 页面访问排行 -->
      <div class="info-card">
        <div class="info-title">页面访问排行（近7天）</div>
        <div style="padding:12px 20px">
          <table v-if="pageviews.length" class="pv-table">
            <thead><tr><th>页面</th><th>访问量</th><th>独立访客</th></tr></thead>
            <tbody>
              <tr v-for="(pv, i) in pageviews.slice(0, 10)" :key="i">
                <td class="pv-name"><span class="pv-rank">{{ i + 1 }}</span> {{ pv.title || pv.path }}</td>
                <td class="pv-num">{{ pv.views }}</td>
                <td class="pv-num">{{ pv.uniqueVisitors }}</td>
              </tr>
            </tbody>
          </table>
          <div v-else class="empty-hint">暂无数据</div>
        </div>
      </div>
    </div>
    <div class="info-card" style="margin-top:16px">
      <div class="info-title">快捷操作</div>
      <div class="quick-row">
        <router-link to="/system/users" class="quick-btn"><el-icon><User /></el-icon>用户管理</router-link>
        <router-link to="/system/problems" class="quick-btn"><el-icon><Document /></el-icon>题目管理</router-link>
        <router-link to="/system/submissions" class="quick-btn"><el-icon><DataLine /></el-icon>提交管理</router-link>
        <router-link to="/system/contests" class="quick-btn"><el-icon><Trophy /></el-icon>竞赛管理</router-link>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, nextTick } from 'vue'
import { getMonitor, getTrend, getPageviews, getDifficultyAnalytics, getRecentVisitors, getVisitorTrend } from '@/api/admin'
import { User, Document, DataLine, Trophy, UserFilled, ChatLineRound, View } from '@element-plus/icons-vue'
import * as echarts from 'echarts'
const data = ref({}); const loading = ref(true); const chartRef = ref(null)
const diffChartRef = ref(null); const visitorTrendRef = ref(null); const pageviews = ref([]); const visitorLog = ref([])
let chartInstance = null; let diffChartInstance = null; let visitorTrendInstance = null
function formatBytes(bytes) {
  if (!bytes || bytes < 0) return '0 B'
  const units = ['B', 'KB', 'MB', 'GB']; let i = 0
  let val = bytes
  while (val >= 1024 && i < units.length - 1) { val /= 1024; i++ }
  return val.toFixed(1) + ' ' + units[i]
}
const heapPercent = computed(() => {
  if (!data.value.heapMax || data.value.heapMax <= 0) return 0
  return Math.round((data.value.heapUsed || 0) / data.value.heapMax * 100)
})
const statCards = computed(() => [
  { label: '注册用户', value: data.value.totalUsers||0, today: '+'+(data.value.todayUsers||0), icon: UserFilled, color:'#409eff', up: (data.value.todayUsers||0) > 0 },
  { label: '题目数量', value: data.value.totalProblems||0, today: '+'+(data.value.todayProblems||0), icon: Document, color:'#67c23a', up: (data.value.todayProblems||0) > 0 },
  { label: '总提交数', value: data.value.totalSubmissions||0, today: '+'+(data.value.todaySubmissions||0), icon: DataLine, color:'#e6a23c', up: (data.value.todaySubmissions||0) > 0 },
  { label: '帖子总数', value: data.value.totalPosts||0, today: '+'+(data.value.todayPosts||0), icon: ChatLineRound, color:'#f56c6c', up: (data.value.todayPosts||0) > 0 },
  { label: '独立访客', value: data.value.totalVisitors||0, today: '+'+(data.value.todayVisitors||0), icon: View, color:'#9b59b6', up: (data.value.todayVisitors||0) > 0 }
])
onMounted(async () => {
  try { data.value = await getMonitor() } catch(e){ console.error('加载监控数据失败:', e) }
  loading.value = false
  await nextTick()
  // 提交趋势图
  try {
    const trend = await getTrend()
    if (chartRef.value && trend.length) {
      chartInstance = echarts.init(chartRef.value)
      chartInstance.setOption({
        tooltip: { trigger: 'axis' }, grid: { left: 40, right: 20, top: 10, bottom: 30 },
        xAxis: { type: 'category', data: trend.map(t=>t.date).reverse(), axisLabel: { fontSize: 11, rotate: 45 } },
        yAxis: { type: 'value', minInterval: 1 },
        series: [{ data: trend.map(t=>t.count).reverse(), type: 'line', smooth: true, areaStyle: { opacity: 0.1 }, itemStyle: { color: '#409eff' } }]
      })
    }
  } catch(e){ console.error('加载趋势图失败:', e) }

  // F89: 页面访问排行
  try { pageviews.value = await getPageviews(7) } catch(e){ console.error('加载页面分析失败:', e) }

  // F90: 难度分布饼图
  try {
    const diffData = await getDifficultyAnalytics()
    if (diffChartRef.value && diffData.length) {
      diffChartInstance = echarts.init(diffChartRef.value)
      const colors = { EASY: '#67c23a', MEDIUM: '#e6a23c', HARD: '#f56c6c' }
      diffChartInstance.setOption({
        tooltip: {
          trigger: 'item',
          formatter: (p) => `${p.name}: ${p.value}题 (通过率 ${p.data.passRate}%)`
        },
        legend: { bottom: 0 },
        series: [{
          type: 'pie', radius: ['40%', '70%'], center: ['50%', '48%'],
          label: { formatter: '{b}\n{d}%' },
          data: diffData.map(d => ({
            name: d.difficultyLabel,
            value: d.problemCount,
            passRate: d.avgPassRate,
            itemStyle: { color: colors[d.difficulty] || '#409eff' }
          })),
          emphasis: { itemStyle: { shadowBlur: 10, shadowOffsetX: 0, shadowColor: 'rgba(0,0,0,0.3)' } }
        }]
      })
    }
  } catch(e){ console.error('加载难度分析失败:', e) }

  // 访客趋势图
  try {
    const vTrend = await getVisitorTrend(30)
    if (visitorTrendRef.value && vTrend.length) {
      visitorTrendInstance = echarts.init(visitorTrendRef.value)
      visitorTrendInstance.setOption({
        tooltip: { trigger: 'axis', formatter: (p) => `${p[0].axisValue}<br/>独立访客: ${p[0].value}` },
        grid: { left: 40, right: 20, top: 10, bottom: 30 },
        xAxis: { type: 'category', data: vTrend.map(t => t.date.substring(5)), axisLabel: { fontSize: 11, rotate: 45 } },
        yAxis: { type: 'value', minInterval: 1 },
        series: [{ data: vTrend.map(t => t.count), type: 'line', smooth: true, areaStyle: { opacity: 0.1 }, itemStyle: { color: '#9b59b6' } }]
      })
    }
  } catch(e){ console.error('加载访客趋势失败:', e) }

  // 访客流水
  try { visitorLog.value = await getRecentVisitors(20) } catch(e){ console.error('加载访客流水失败:', e) }
})
onUnmounted(() => {
  if (chartInstance) { chartInstance.dispose(); chartInstance = null; }
  if (diffChartInstance) { diffChartInstance.dispose(); diffChartInstance = null; }
  if (visitorTrendInstance) { visitorTrendInstance.dispose(); visitorTrendInstance = null; }
})
</script>

<style scoped>
.main { padding: 20px 24px; } .main h2 { font-size: 18px; margin-bottom: 12px; color: #303133; }
.stats-row { display: flex; gap: 16px; margin-bottom: 16px; }
.stat-box { flex: 1; background: #fff; padding: 20px; border-radius: 4px; box-shadow: 0 1px 4px rgba(0,0,0,.06); display: flex; align-items: center; gap: 16px; }
.stat-num { font-size: 28px; font-weight: 700; color: #22c55e; }
.stat-arrow { font-size: 18px; margin-left: 2px; }
.stat-total { font-size: 14px; color: #909399; font-weight: 400; margin-left: 4px; }
.stat-label { font-size: 13px; color: #909399; margin-top: 2px; }
.two-col { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; }
.info-card { background: #fff; border-radius: 4px; box-shadow: 0 1px 4px rgba(0,0,0,.06); }
.info-title { padding: 14px 20px; font-size: 15px; font-weight: 600; color: #303133; border-bottom: 1px solid #ebeef5; }
.quick-row { display: flex; }
.quick-btn { flex: 1; display: flex; align-items: center; justify-content: center; gap: 8px; padding: 16px; font-size: 14px; color: #606266; text-decoration: none; }
.quick-btn:hover { color: #409eff; background: #f5f7fa; }
table { width: 100%; border-collapse: collapse; }
td { padding: 10px 20px; border-bottom: 1px solid #ebeef5; font-size: 14px; }
td:first-child { color: #909399; width: 120px; }
.badge { font-weight: 600; } .badge.ok { color: #67c23a; } .badge.warn { color: #e6a23c; } .badge.danger { color: #f56c6c; }
.section-header { padding: 14px 20px 6px; font-size: 13px; font-weight: 600; color: #303133; border-bottom: none; }
.heap-bar { width: 100%; height: 6px; background: #ebeef5; border-radius: 3px; margin-top: 4px; overflow: hidden; }
.heap-fill { height: 100%; border-radius: 3px; transition: width 0.5s ease; }
.pv-rank { display: inline-block; width: 20px; height: 20px; line-height: 20px; text-align: center; border-radius: 4px; font-size: 12px; font-weight: 600; color: #fff; background: #409eff; margin-right: 6px; }
.empty-hint { text-align: center; padding: 32px 0; color: #909399; font-size: 14px; }
/* 页面访问排行表格 */
.pv-table { width: 100%; border-collapse: collapse; }
.pv-table th { text-align: center; padding: 6px 8px; font-size: 12px; color: #909399; border-bottom: 1px solid #ebeef5; }
.pv-table th:first-child { text-align: left; }
.pv-table td { padding: 8px; font-size: 13px; border-bottom: 1px solid #f5f5f5; }
.pv-table td.pv-name { color: var(--color-text-secondary); width: auto; }
.pv-table td.pv-num { text-align: center; font-weight: 500; width: 80px; }
/* 访客流水表格 */
.v-time { width: 80px; font-size: 12px; color: #909399; }
.v-ip { width: 100px; font-size: 12px; font-family: monospace; }
.v-page { font-size: 13px; max-width: 140px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.v-user { width: 60px; font-size: 12px; text-align: center; }
</style>
