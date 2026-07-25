<template>
  <div class="main">
    <h2>操作日志</h2>
    <div class="card">
      <div class="toolbar">
        <el-select v-model="filterOperator" placeholder="操作者" style="width:110px" clearable @change="load">
          <el-option label="管理员" value="ADMIN" />
          <el-option label="用户" value="USER" />
        </el-select>
        <el-input v-model="filterAccount" placeholder="账号搜索" style="width:160px" clearable @clear="load" />
        <el-select v-model="filterType" placeholder="目标类型" style="width:110px" clearable @change="load">
          <el-option label="题目" value="PROBLEM" />
          <el-option label="用户" value="USER" />
          <el-option label="竞赛" value="CONTEST" />
          <el-option label="提交" value="SUBMISSION" />
          <el-option label="帖子" value="POST" />
          <el-option label="评论" value="COMMENT" />
          <el-option label="公告" value="NOTICE" />
          <el-option label="关注" value="FOLLOW" />
          <el-option label="收藏" value="BOOKMARK" />
          <el-option label="消息" value="MESSAGE" />
          <el-option label="系统设置" value="SETTING" />
          <el-option label="管理员" value="ACCOUNT" />
          <el-option label="测试用例" value="TESTCASE" />
          <el-option label="反馈" value="FEEDBACK" />
        </el-select>
        <el-button type="primary" @click="load">搜索</el-button>
        <el-button @click="filterAccount='';filterType='';filterOperator='';load()">重置</el-button>
      </div>
      <el-table :data="logs" stripe v-loading="loading" size="small">
        <el-table-column label="时间" width="170">
          <template #default="{ row }">{{ row.createTime?.replace('T',' ')?.substring(0,19) }}</template>
        </el-table-column>
        <el-table-column label="操作者" width="120">
          <template #default="{ row }">
            <el-tag :type="row.operatorType==='ADMIN'?'warning':'info'" size="small">{{ row.operatorType==='ADMIN'?'管理员':'用户' }}</el-tag>
            {{ row.operator }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100">
          <template #default="{ row }">
            <el-tag :type="actionColor(row.action)" size="small">{{ actionLabel(row.action) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="目标类型" width="90">
          <template #default="{ row }">
            <el-tag size="small">{{ typeLabel(row.targetType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="targetId" label="目标ID" width="80" />
        <el-table-column prop="detail" label="详情" min-width="200" show-overflow-tooltip />
        <el-table-column prop="ipAddress" label="IP" width="130" />
      </el-table>
      <div style="display:flex;justify-content:center;margin-top:16px">
        <el-pagination background layout="prev, pager, next, total" :total="total" :page-size="size" v-model:current-page="page" @current-change="load" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getOperationLogs } from '@/api/admin'

const logs = ref([]); const loading = ref(true)
const page = ref(1); const size = ref(20); const total = ref(0)
const filterAccount = ref(''); const filterType = ref(''); const filterOperator = ref('')

const ACTION_MAP = { CREATE:'创建', UPDATE:'更新', DELETE:'删除', LOGIN:'登录', REGISTER:'注册', TOGGLE:'切换', BOOKMARK:'收藏', UNBOOKMARK:'取消收藏', FOLLOW:'关注', UNFOLLOW:'取消关注', PAGE_VIEW:'页面浏览', LOGOUT:'退出', OTHER:'其他' }
const TYPE_MAP = { PROBLEM:'题目', USER:'用户', CONTEST:'竞赛', SUBMISSION:'提交', POST:'帖子', COMMENT:'评论', NOTICE:'公告', ANNOUNCEMENT:'比赛公告', FOLLOW:'关注', BOOKMARK:'收藏', MESSAGE:'消息', SETTING:'系统设置', ACCOUNT:'管理员账号', ADMIN:'管理员', TESTCASE:'测试用例', FEEDBACK:'反馈', REPORT:'举报', PAGE:'页面访问', SYSTEM:'系统', PROBLEMLIST:'题单', RESOURCE:'资料' }
function actionLabel(a) { return ACTION_MAP[a] || a }
function actionColor(a) { return { CREATE:'success', UPDATE:'warning', DELETE:'danger', LOGIN:'', REGISTER:'success', BOOKMARK:'warning', UNBOOKMARK:'info', FOLLOW:'success', UNFOLLOW:'info', PAGE_VIEW:'', LOGOUT:'info', OTHER:'info' }[a] || '' }
function typeLabel(t) { return TYPE_MAP[t] || t }

async function load() {
  loading.value = true
  try {
    const isAdmin = filterOperator.value === 'ADMIN'
    const isUser = filterOperator.value === 'USER'
    const res = await getOperationLogs({
      page: page.value - 1, size: size.value,
      adminAccount: isAdmin ? (filterAccount.value || undefined) : undefined,
      userAccount: isUser ? (filterAccount.value || undefined) : undefined,
      targetType: filterType.value || undefined
    })
    logs.value = res.content || []
    total.value = res.totalElements || 0
  } catch(e){ console.error('加载操作日志失败:', e) }
  finally { loading.value = false }
}
onMounted(load)
</script>

<style scoped>
.main { padding: 20px 24px; } .main h2 { font-size: 18px; margin-bottom: 12px; color: #303133; }
.card { background: #fff; padding: 16px; border-radius: 4px; box-shadow: 0 1px 4px rgba(0,0,0,.06); }
.toolbar { display: flex; gap: 8px; margin-bottom: 12px; flex-wrap: wrap; }
</style>
