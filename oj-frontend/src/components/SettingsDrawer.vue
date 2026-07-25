<template>
  <el-drawer
    v-model="visible"
    :title="$t('settings.title')"
    direction="rtl"
    size="360px"
    :close-on-click-modal="true"
    :append-to-body="true"
  >
    <div class="settings-body">
      <!-- 编辑器 -->
      <div class="settings-section">
        <h3 class="section-title">{{ $t('settings.editor') }}</h3>

        <div class="setting-item">
          <div class="setting-label">
            <span>{{ $t('settings.fontSize') }}</span>
            <span class="setting-value">{{ settings.editor.fontSize }}px</span>
          </div>
          <el-slider
            v-model="settings.editor.fontSize"
            :min="12"
            :max="24"
            :step="1"
            :show-tooltip="true"
            class="setting-slider"
          />
        </div>

        <div class="setting-item">
          <div class="setting-label">{{ $t('settings.editorTheme') }}</div>
          <el-select v-model="settings.editor.editorTheme" style="width: 100%">
            <el-option :label="$t('settings.followSystem')" value="auto" />
            <el-option label="Visual Studio Light" value="vs" />
            <el-option label="Visual Studio Dark" value="vs-dark" />
          </el-select>
        </div>

        <div class="setting-item">
          <div class="setting-label">{{ $t('settings.tabSize') }}</div>
          <el-radio-group v-model="settings.editor.tabSize">
            <el-radio-button :value="2">2</el-radio-button>
            <el-radio-button :value="4">4</el-radio-button>
          </el-radio-group>
        </div>

        <div class="setting-item">
          <div class="setting-label">{{ $t('settings.wordWrap') }}</div>
          <el-switch
            v-model="wordWrapBool"
            :active-text="$t('settings.wordWrapOn')"
            :inactive-text="$t('settings.wordWrapOff')"
          />
        </div>
      </div>

      <!-- 语言 -->
      <div class="settings-section">
        <h3 class="section-title">{{ $t('settings.language') }}</h3>

        <div class="setting-item">
          <div class="setting-label">{{ $t('settings.languageLabel') }}</div>
          <el-radio-group v-model="currentLang" @change="handleLangChange">
            <el-radio-button value="zh">中文</el-radio-button>
            <el-radio-button value="en">English</el-radio-button>
          </el-radio-group>
        </div>

        <div class="setting-item">
          <div class="setting-label">{{ $t('settings.timezoneLabel') }}</div>
          <el-select v-model="timezoneSetting" @change="handleTimezoneChange" style="width: 100%">
            <el-option v-for="(label, tz) in TIMEZONE_LABELS" :key="tz" :label="label" :value="tz" />
          </el-select>
        </div>
      </div>

      <!-- 通知 -->
      <div class="settings-section">
        <h3 class="section-title">{{ $t('settings.notification') }}</h3>

        <div class="setting-item">
          <div class="setting-switch-row">
            <div>
              <div class="setting-label">{{ $t('settings.notifyOnReply') }}</div>
              <div class="setting-desc">{{ $t('settings.notifyOnReplyDesc') }}</div>
            </div>
            <el-switch v-model="settings.notification.notifyOnReply" @change="saveNotificationSettings" />
          </div>
        </div>

        <div class="setting-item">
          <div class="setting-switch-row">
            <div>
              <div class="setting-label">{{ $t('settings.notifyOnLike') }}</div>
              <div class="setting-desc">{{ $t('settings.notifyOnLikeDesc') }}</div>
            </div>
            <el-switch v-model="settings.notification.notifyOnLike" @change="saveNotificationSettings" />
          </div>
        </div>

        <div class="setting-item">
          <div class="setting-switch-row">
            <div>
              <div class="setting-label">{{ $t('settings.notifyOnFollow') }}</div>
              <div class="setting-desc">{{ $t('settings.notifyOnFollowDesc') }}</div>
            </div>
            <el-switch v-model="settings.notification.notifyOnFollow" @change="saveNotificationSettings" />
          </div>
        </div>
      </div>

      <!-- 外观 -->
      <div class="settings-section">
        <h3 class="section-title">页面过渡</h3>
        <div class="setting-item">
          <el-select v-model="settings.appearance.pageTransition" style="width:100%">
            <el-option label="算法扫描" value="algo" />
            <el-option label="二分分割" value="binary" />
            <el-option label="3D翻转" value="flip" />
            <el-option label="缩放聚焦" value="zoom" />
            <el-option label="横向滑入" value="slide" />
            <el-option label="淡入淡出" value="fade" />
          </el-select>
        </div>
      </div>

      <!-- 隐私 -->
      <div class="settings-section">
        <h3 class="section-title">{{ $t('settings.privacy') }}</h3>

        <div class="setting-item">
          <div class="setting-switch-row">
            <div>
              <div class="setting-label">{{ $t('settings.showOnlineStatus') }}</div>
              <div class="setting-desc">{{ $t('settings.showOnlineStatusDesc') }}</div>
            </div>
            <el-switch v-model="settings.privacy.showOnlineStatus" @change="savePrivacySettings" />
          </div>
        </div>

        <div class="setting-item">
          <div class="setting-switch-row">
            <div>
              <div class="setting-label">{{ $t('settings.showSubmissionCode') }}</div>
              <div class="setting-desc">{{ $t('settings.showSubmissionCodeDesc') }}</div>
            </div>
            <el-switch v-model="settings.privacy.showSubmissionCode" @change="savePrivacySettings" />
          </div>
        </div>

      </div>

      <!-- 快捷键 -->
      <div class="settings-section">
        <h3 class="section-title">{{ $t('settings.shortcuts') }}</h3>
        <div class="setting-desc" style="margin-bottom:12px;font-size:12px;color:var(--color-muted)">
          {{ recording ? $t('settings.recordingHint') : $t('settings.shortcutHint') }}
        </div>
        <div class="shortcut-list">
          <div
            class="shortcut-item"
            :class="{ 'shortcut-recording': recording === sc.key }"
            v-for="(sc, key) in shortcutEntries"
            :key="key"
            @click="startRecord(key)"
          >
            <div class="shortcut-keys">
              <kbd class="kbd" v-for="(k, i) in (recording === key ? ['...'] : sc)" :key="i">
                {{ k }}<span v-if="i < sc.length - 1 && recording !== key" class="kbd-plus">+</span>
              </kbd>
            </div>
            <span class="shortcut-desc">{{ shortcutLabels[key] || key }}</span>
            <button
              v-if="recording !== key"
              class="shortcut-reset-btn"
              @click.stop="resetShortcut(key)"
              :title="$t('settings.resetShortcut')"
            >↺</button>
          </div>
        </div>
      </div>

      <!-- 外观 -->
      <div class="settings-section">
        <h3 class="section-title">{{ $t('settings.appearance') }}</h3>

        <div class="setting-item">
          <div class="setting-switch-row">
            <div>
              <div class="setting-label">{{ $t('settings.particleBg') }}</div>
              <div class="setting-desc">{{ $t('settings.particleBgDesc') }}</div>
            </div>
            <el-switch v-model="settings.appearance.particleBg" />
          </div>
        </div>

        <div class="setting-item">
          <div class="setting-label">
            <span>{{ $t('settings.particleSpeed') }}</span>
            <span class="setting-value">{{ speedLabel }}</span>
          </div>
          <el-slider
            v-model="settings.appearance.particleSpeed"
            :min="0.3"
            :max="2.5"
            :step="0.1"
            :show-tooltip="true"
            class="setting-slider"
          />
        </div>

        <div class="setting-item">
          <div class="setting-label">
            <span>{{ $t('settings.particleCount') }}</span>
            <span class="setting-value">{{ countLabel }}</span>
          </div>
          <el-slider
            v-model="settings.appearance.particleCount"
            :min="0.3"
            :max="2.5"
            :step="0.1"
            :show-tooltip="true"
            class="setting-slider"
          />
        </div>

        <div class="setting-item">
          <div class="setting-label">
            <span>{{ $t('settings.gridOpacity') }}</span>
            <span class="setting-value">{{ gridLabel }}</span>
          </div>
          <el-slider
            v-model="settings.appearance.gridOpacity"
            :min="0"
            :max="2.5"
            :step="0.1"
            :show-tooltip="true"
            class="setting-slider"
          />
        </div>
      </div>
    </div>

    <template #footer>
      <div class="settings-footer">
        <el-button @click="handleReset" type="warning" plain size="small">
          {{ $t('settings.resetDefaults') }}
        </el-button>
      </div>
    </template>
  </el-drawer>
</template>

<script setup>
import { computed, ref, watch, onMounted, onUnmounted } from 'vue'
import { useI18n } from 'vue-i18n'
import { useSettings } from '@/composables/useSettings'
import { useDateFormat } from '@/composables/useDateFormat'
import { useUserStore } from '@/stores/user'
import { saveLocale } from '@/i18n'
import { updateProfile, getProfile } from '@/api/profile'
import { ElMessage } from 'element-plus'

const { settings, resetAll } = useSettings()
const { locale } = useI18n()
const { TIMEZONE_LABELS } = useDateFormat()
const userStore = useUserStore()

const visible = defineModel('modelValue', { type: Boolean, default: false })

const currentLang = ref(locale.value)

// 从 useSettings 读取本地设置
const timezoneSetting = computed({
  get: () => settings.timezone?.timezone || 'Asia/Shanghai',
  set: (val) => { settings.timezone.timezone = val }
})

// 从服务端加载用户的设置偏好
async function loadUserPreferences() {
  if (!userStore.isLoggedIn) return
  try {
    const profile = await getProfile(userStore.userId)
    if (profile) {
      // 同步服务端偏好到本地设置
      if (profile.notifyOnReply !== undefined) {
        settings.notification.notifyOnReply = profile.notifyOnReply
        settings.notification.notifyOnLike = profile.notifyOnLike
        settings.notification.notifyOnFollow = profile.notifyOnFollow
      }
      if (profile.showOnlineStatus !== undefined) {
        settings.privacy.showOnlineStatus = profile.showOnlineStatus
        settings.privacy.showSubmissionCode = profile.showSubmissionCode ?? true
      }
      if (profile.notifyOnReply !== undefined) {
        settings.notification.notifyOnReply = profile.notifyOnReply ?? true
        settings.notification.notifyOnLike = profile.notifyOnLike ?? true
        settings.notification.notifyOnFollow = profile.notifyOnFollow ?? true
      }
    }
  } catch (e) {
    // 加载失败，使用本地设置
  }
}

// 保存通知偏好到服务端
let saveNotificationTimer = null
function saveNotificationSettings() {
  if (!userStore.isLoggedIn) return
  clearTimeout(saveNotificationTimer)
  saveNotificationTimer = setTimeout(async () => {
    try {
      await updateProfile({
        notifyOnReply: settings.notification.notifyOnReply,
        notifyOnLike: settings.notification.notifyOnLike,
        notifyOnFollow: settings.notification.notifyOnFollow
      })
    } catch (e) {
      ElMessage.error('通知设置保存失败')
    }
  }, 300)
}

// 保存隐私设置到服务端
let savePrivacyTimer = null
function savePrivacySettings() {
  if (!userStore.isLoggedIn) return
  clearTimeout(savePrivacyTimer)
  savePrivacyTimer = setTimeout(async () => {
    try {
      await updateProfile({
        showOnlineStatus: settings.privacy.showOnlineStatus,
        showSubmissionCode: settings.privacy.showSubmissionCode
      })
    } catch (e) {
      ElMessage.error('隐私设置保存失败')
    }
  }, 300)
}

function handleLangChange(val) {
  locale.value = val
  saveLocale(val)
}

function handleTimezoneChange(val) {
  settings.timezone.timezone = val
}

// 打开设置面板时加载用户偏好
watch(visible, (val) => {
  if (val) loadUserPreferences()
})

watch(locale, (val) => {
  currentLang.value = val
})

const wordWrapBool = computed({
  get: () => settings.editor.wordWrap === 'on',
  set: (val) => { settings.editor.wordWrap = val ? 'on' : 'off' }
})

const speedLabel = computed(() => `${settings.appearance.particleSpeed.toFixed(1)}x`)
const countLabel = computed(() => `${settings.appearance.particleCount.toFixed(1)}x`)
const gridLabel = computed(() => `${(settings.appearance.gridOpacity * 100).toFixed(0)}%`)

function handleReset() {
  resetAll()
  // 重置后将默认值同步到服务端
  if (userStore.isLoggedIn) {
    updateProfile({
      notifyOnReply: true,
      notifyOnLike: true,
      notifyOnFollow: true,
      showOnlineStatus: true,
      showSubmissionCode: true
    }).catch(() => {})
  }
}

// F93: 可编辑快捷键
const recording = ref(null)

const shortcutLabels = {
  save: '写文章/资料 — 保存',
  undo: '编辑器 — 撤销',
  redo: '编辑器 — 重做',
  bold: '编辑器 — 加粗',
  italic: '编辑器 — 斜体',
  underline: '编辑器 — 下划线',
  link: '富文本 — 插入链接',
  contest1: '比赛 — 切换到第1题',
  contest2: '比赛 — 切换到第2题',
  contest3: '比赛 — 切换到第3题',
  contest4: '比赛 — 切换到第4题',
  contest5: '比赛 — 切换到第5题',
  contest6: '比赛 — 切换到第6题',
  contest7: '比赛 — 切换到第7题',
  contest8: '比赛 — 切换到第8题',
  contest9: '比赛 — 切换到第9题',
  submit: '比赛 — 提交代码',
  esc: '比赛 — 返回题目列表',
  tabProb: '比赛 — 题目标签页',
  tabAnn: '比赛 — 公告标签页',
  search: '搜索框 — 执行搜索',
}

const shortcutEntries = computed(() => settings.shortcuts)

function startRecord(key) {
  recording.value = key
}

function keyString(e) {
  const parts = []
  if (e.ctrlKey || e.metaKey) parts.push('Ctrl')
  if (e.shiftKey) parts.push('Shift')
  if (e.altKey) parts.push('Alt')
  let k = e.key
  if (k === 'Control' || k === 'Shift' || k === 'Alt' || k === 'Meta') return null
  if (k === ' ') k = 'Space'
  if (k === 'Escape') k = 'Escape'
  if (k.length === 1) k = k.toUpperCase()
  parts.push(k)
  return parts
}

function onRecordKey(e) {
  if (!recording.value) return
  const keys = keyString(e)
  if (!keys) return
  e.preventDefault()
  e.stopPropagation()
  settings.shortcuts[recording.value] = keys
  recording.value = null
}

function resetShortcut(key) {
  const defs = useSettings().DEFAULT_SETTINGS.shortcuts
  if (defs[key]) settings.shortcuts[key] = [...defs[key]]
}

onMounted(() => document.addEventListener('keydown', onRecordKey, true))
onUnmounted(() => document.removeEventListener('keydown', onRecordKey, true))
</script>

<style scoped>
.settings-body {
  padding: 0 4px;
}

.settings-section {
  margin-bottom: 28px;
}

.section-title {
  font-family: var(--font-display);
  font-size: 15px;
  font-weight: 600;
  color: var(--color-text);
  margin: 0 0 14px 0;
  padding-bottom: 8px;
  border-bottom: 1px solid var(--color-border);
}

.section-hint {
  font-size: 13px;
  color: var(--color-muted);
  margin: 0;
  padding: 8px 0;
}

.setting-item {
  margin-bottom: 18px;
}

.setting-label {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-family: var(--font-ui);
  font-size: 13px;
  color: var(--color-text-secondary);
  margin-bottom: 8px;
}

.setting-value {
  font-weight: 600;
  color: var(--color-accent);
  font-size: 12px;
  background: var(--color-accent-light);
  padding: 1px 8px;
  border-radius: 10px;
}

.setting-slider {
  margin: 0 4px;
}

.settings-footer {
  display: flex;
  justify-content: flex-start;
}

.setting-switch-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.setting-desc {
  font-size: 12px;
  color: var(--color-muted);
  margin-top: 2px;
  line-height: 1.4;
}

/* F93: 快捷键样式 */
.shortcut-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.shortcut-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 4px 0;
}
.shortcut-keys {
  display: flex;
  align-items: center;
  gap: 3px;
  flex-shrink: 0;
}
.kbd {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 22px;
  height: 22px;
  padding: 0 5px;
  font-family: var(--font-ui);
  font-size: 11px;
  font-weight: 600;
  color: var(--color-text);
  background: var(--color-card);
  border: 1px solid var(--color-border);
  border-radius: 4px;
  box-shadow: 0 1px 0 var(--color-border);
  line-height: 1;
}
.kbd-plus {
  font-size: 10px;
  color: var(--color-muted);
  margin: 0 1px;
}
.shortcut-desc {
  font-size: 12px;
  color: var(--color-text-secondary);
  text-align: right;
  line-height: 1.4;
}

.shortcut-item {
  cursor: pointer;
  transition: all var(--duration-fast);
  padding: 4px 8px;
  margin: 0 -8px;
  border-radius: var(--radius-sm);
}
.shortcut-item:hover {
  background: var(--color-accent-light);
}
.shortcut-recording {
  background: var(--color-accent-light) !important;
  outline: 2px solid var(--color-accent);
  outline-offset: 2px;
}

.shortcut-reset-btn {
  background: none;
  border: none;
  cursor: pointer;
  color: var(--color-muted);
  font-size: 14px;
  padding: 2px 4px;
  border-radius: 4px;
  line-height: 1;
  margin-left: 6px;
  transition: all var(--duration-fast);
}
.shortcut-reset-btn:hover {
  color: var(--color-accent);
  background: var(--color-accent-light);
}
</style>
