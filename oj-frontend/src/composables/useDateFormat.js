import { computed } from 'vue'
import { useSettings } from '@/composables/useSettings'

const TIMEZONE_OFFSETS = {
  'Asia/Shanghai': 8,
  'Asia/Tokyo': 9,
  'Asia/Seoul': 9,
  'Asia/Singapore': 8,
  'Asia/Kolkata': 5.5,
  'Asia/Dubai': 4,
  'Europe/Moscow': 3,
  'Europe/London': 0,
  'Europe/Paris': 1,
  'Europe/Berlin': 1,
  'America/New_York': -5,
  'America/Chicago': -6,
  'America/Denver': -7,
  'America/Los_Angeles': -8,
  'Pacific/Auckland': 12,
  'UTC': 0
}

const TIMEZONE_LABELS = {
  'Asia/Shanghai': '亚洲/上海 (UTC+8)',
  'Asia/Tokyo': '亚洲/东京 (UTC+9)',
  'Asia/Seoul': '亚洲/首尔 (UTC+9)',
  'Asia/Singapore': '亚洲/新加坡 (UTC+8)',
  'Asia/Kolkata': '亚洲/加尔各答 (UTC+5:30)',
  'Asia/Dubai': '亚洲/迪拜 (UTC+4)',
  'Europe/Moscow': '欧洲/莫斯科 (UTC+3)',
  'Europe/London': '欧洲/伦敦 (UTC+0)',
  'Europe/Paris': '欧洲/巴黎 (UTC+1)',
  'Europe/Berlin': '欧洲/柏林 (UTC+1)',
  'America/New_York': '美洲/纽约 (UTC-5)',
  'America/Chicago': '美洲/芝加哥 (UTC-6)',
  'America/Denver': '美洲/丹佛 (UTC-7)',
  'America/Los_Angeles': '美洲/洛杉矶 (UTC-8)',
  'Pacific/Auckland': '太平洋/奥克兰 (UTC+12)',
  'UTC': 'UTC (UTC+0)'
}

let instance = null

export function useDateFormat() {
  if (instance) return instance

  const { settings } = useSettings()

  const timezone = computed(() => settings.timezone?.timezone || 'Asia/Shanghai')

  /**
   * 格式化日期时间，根据用户设置的时区
   * @param {string|Date|number} dateInput - 日期输入
   * @param {Object} options - Intl.DateTimeFormat options
   * @returns {string}
   */
  function format(dateInput, options = {}) {
    if (!dateInput) return '-'
    const date = new Date(dateInput)
    if (isNaN(date.getTime())) return '-'
    const tz = timezone.value
    const defaultOptions = {
      timeZone: tz,
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit'
    }
    return new Intl.DateTimeFormat('zh-CN', { ...defaultOptions, ...options }).format(date)
  }

  /**
   * 简短格式：MM-DD HH:mm
   */
  function formatShort(dateInput) {
    return format(dateInput, {
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit'
    })
  }

  /**
   * 仅日期：YYYY-MM-DD
   */
  function formatDate(dateInput) {
    return format(dateInput, {
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: undefined,
      minute: undefined
    })
  }

  /**
   * 相对时间：刚刚/几分钟前/几小时前/几天前
   */
  function formatRelative(dateInput) {
    if (!dateInput) return '-'
    const date = new Date(dateInput)
    if (isNaN(date.getTime())) return '-'
    const now = new Date()
    const diff = now - date
    const seconds = Math.floor(diff / 1000)
    const minutes = Math.floor(seconds / 60)
    const hours = Math.floor(minutes / 60)
    const days = Math.floor(hours / 24)

    if (seconds < 60) return '刚刚'
    if (minutes < 60) return `${minutes}分钟前`
    if (hours < 24) return `${hours}小时前`
    if (days < 30) return `${days}天前`
    return formatDate(dateInput)
  }

  instance = {
    timezone,
    TIMEZONE_OFFSETS,
    TIMEZONE_LABELS,
    format,
    formatShort,
    formatDate,
    formatRelative
  }
  return instance
}
