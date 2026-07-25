<template>
  <div class="feedback-page">
    <div class="feedback-center">
      <h2 class="feedback-title">{{ $t('feedback.title') }}</h2>
      <p class="feedback-sub">{{ $t('feedback.subtitle') }}</p>

      <div class="input-stage">
        <div class="input-wrap" :class="{ 'input-wrap--shrink': shrinking }" v-show="!flying">
          <input
            ref="inputRef"
            v-model="text"
            class="capsule-input"
            :placeholder="$t('feedback.placeholder')"
            @keydown.enter.prevent="submit"
          />
          <span class="btn-spacer" />
          <button
            ref="btnRef"
            class="capsule-send"
            :class="{ 'capsule-send--moving': btnFlying }"
            :disabled="!text.trim() || sending"
            @click="submit"
          >
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" width="20" height="20">
              <line x1="22" y1="2" x2="11" y2="13"/>
              <polygon points="22 2 15 22 11 13 2 9 22 2"/>
            </svg>
          </button>
        </div>

        <div class="fly-stage" v-if="flying">
          <div class="fly-plane" :style="planeStyle">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" width="40" height="40">
              <line x1="22" y1="2" x2="11" y2="13"/>
              <polygon points="22 2 15 22 11 13 2 9 22 2"/>
            </svg>
            <span class="trail-p" v-for="i in 8" :key="i" :style="trailStyle(i)" />
          </div>
        </div>
      </div>

      <p class="feedback-toast" v-if="toast">{{ toast }}</p>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import api from '@/api/index'
import { useFlightTrail } from '@/composables/useFlightTrail'

const router = useRouter()
const userStore = useUserStore()
const { active: trailActive, pos: trailPos } = useFlightTrail()

const text = ref('')
const toast = ref('')
const sending = ref(false)
const shrinking = ref(false)
const btnFlying = ref(false)
const flying = ref(false)
const planeStyle = ref({})
const inputRef = ref(null)
const btnRef = ref(null)

onMounted(() => inputRef.value?.focus())

function lerp(a, b, t) { return a + (b - a) * t }

function buildWaypoints(sx, sy) {
  const points = [{ x: sx, y: sy }]
  // 随机生成 4-6 个中间航点，总体朝右上
  const steps = 4 + Math.floor(Math.random() * 3)
  let cx = sx, cy = sy
  for (let i = 0; i < steps; i++) {
    const progress = (i + 1) / (steps + 1)
    const tx = sx + (window.innerWidth + 100 - sx) * progress + (Math.random() - 0.5) * 300
    const ty = sy - (sy + 100) * progress + (Math.random() - 0.5) * 200
    points.push({ x: tx, y: ty })
  }
  // 终点：飞出屏幕右上
  points.push({ x: window.innerWidth + 100, y: -100 })
  return points
}

function trailStyle(i) {
  const angle = -160 + (i - 1) * 8
  const dist = (i * 18)
  const delay = (i - 1) * 0.04
  return {
    '--tx': `${Math.cos(angle * Math.PI / 180) * dist}px`,
    '--ty': `${Math.sin(angle * Math.PI / 180) * dist}px`,
    animationDelay: `${delay}s`,
    opacity: 1 - i * 0.11,
  }
}

let toastTimer = null
async function submit() {
  const msg = text.value.trim()
  if (!msg) return
  if (!userStore.isLoggedIn) {
    const from = window.location.pathname + window.location.search
    router.push('/login?redirect=' + encodeURIComponent(from))
    return
  }
  sending.value = true
  shrinking.value = true
  btnFlying.value = true

  const inputRect = inputRef.value?.getBoundingClientRect()
  const sx = inputRect ? inputRect.left + inputRect.width / 2 : window.innerWidth / 2
  const sy = inputRect ? inputRect.top + inputRect.height / 2 : window.innerHeight / 2

  // 等收缩动画完再起飞
  setTimeout(() => {
    shrinking.value = false
    btnFlying.value = false
    flying.value = true

    const waypoints = buildWaypoints(sx, sy - 15)
    let seg = 0
    let segStart = performance.now()
    const segDuration = 350
    let phase = 'appear'
    let holdStart = 0

    planeStyle.value = {
      position: 'fixed',
      left: `${sx}px`,
      top: `${sy}px`,
      transform: 'translate(-50%, -50%) scale(0) rotate(-90deg)',
      opacity: 0,
    }

    function flyLoop(now) {
      if (phase === 'appear') {
        const raw = Math.min((now - segStart) / 350, 1)
        const t = 1 - Math.pow(1 - raw, 3)
        const bounce = 1 + Math.sin(raw * Math.PI * 2) * (1 - raw) * 0.35
        const scale = (0.01 + t * 1.2) * bounce
        const rotate = -90 + raw * 45
        const opacity = Math.min(raw * 1.3, 1)
        trailActive.value = true
        trailPos.value = { x: sx, y: sy - raw * 15 }
        planeStyle.value = {
          position: 'fixed',
          left: `${sx}px`,
          top: `${sy - raw * 15}px`,
          transform: `translate(-50%, -50%) scale(${scale}) rotate(${rotate}deg)`,
          opacity,
        }
        if (raw >= 1) { phase = 'hold'; holdStart = now }
      } else if (phase === 'hold') {
        const ht = (now - holdStart) / 1000
        const bob = Math.sin(ht * 4) * 4
        trailPos.value = { x: sx, y: sy - 15 + bob }
        planeStyle.value = {
          position: 'fixed',
          left: `${sx}px`,
          top: `${sy - 15 + bob}px`,
          transform: 'translate(-50%, -50%) scale(1.05) rotate(-45deg)',
          opacity: 1,
        }
        if (now - holdStart > 450) { phase = 'fly'; segStart = now }
      } else if (phase === 'fly') {
        const elapsed = now - segStart
        let t = Math.min(elapsed / segDuration, 1)
        t = t < 0.5 ? 2 * t * t : -1 + (4 - 2 * t) * t
        const from = waypoints[seg], to = waypoints[seg + 1]
        const x = lerp(from.x, to.x, t)
        const y = lerp(from.y, to.y, t)
        const flyT = (seg + t) / (waypoints.length - 1)
        const scale = flyT > 0.85 ? 1.0 - ((flyT - 0.85) / 0.15) * 0.9 : 1.0
        const opacity = flyT > 0.85 ? (1 - flyT) / 0.15 : 1
        const dx = to.x - from.x, dy = to.y - from.y
        const angle = Math.atan2(dy, dx) * 180 / Math.PI + 45
        trailPos.value = { x, y }

        planeStyle.value = {
          position: 'fixed',
          left: `${x}px`,
          top: `${y}px`,
          transform: `translate(-50%, -50%) scale(${scale}) rotate(${angle}deg)`,
          opacity,
        }
        if (t >= 1) {
          seg++
          if (seg >= waypoints.length - 1) {
            trailActive.value = false
            flying.value = false
            shrinking.value = false
            btnFlying.value = false
            planeStyle.value = {}
            text.value = ''
            sending.value = false
            showToast('谢谢反馈！')
            inputRef.value?.focus()
            return
          }
          segStart = now
        }
      }
      requestAnimationFrame(flyLoop)
    }
    segStart = performance.now()
    requestAnimationFrame(flyLoop)
  }, 350)

  try { await api.post('/feedback', { content: msg }) } catch {}
}

function showToast(msg) {
  toast.value = msg
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => { toast.value = '' }, 2500)
}
</script>

<style scoped>
.feedback-page {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: calc(100vh - 60px);
  padding: 24px;
  position: relative;
  z-index: 1;
}

.feedback-center {
  text-align: center;
  max-width: 520px;
  width: 100%;
  position: relative;
}

.feedback-title {
  font-family: var(--font-display);
  font-size: 24px;
  font-weight: 600;
  color: var(--color-text);
  margin-bottom: 6px;
}

.feedback-sub {
  font-size: 14px;
  color: var(--color-muted);
  margin-bottom: 32px;
}

.input-stage {
  position: relative;
  height: 52px;
  width: 100%;
}

.input-wrap {
  display: flex;
  align-items: center;
  padding: 2px;
  padding-left: 24px;
  border-radius: 999px;
  background: var(--color-card);
  border: 1px solid var(--color-border);
  box-shadow: var(--shadow-card);
  transition: all var(--duration-normal) var(--ease-out);
  position: relative;
}

.input-wrap--shrink {
  animation: shrinkOut 0.35s ease-in forwards;
  overflow: hidden;
  pointer-events: none;
  transform-origin: center center;
}
@keyframes shrinkOut {
  0%   { transform: scaleX(1) scaleY(1); opacity: 1; }
  100% { transform: scaleX(0) scaleY(0.3); opacity: 0; }
}
.input-wrap:focus-within {
  border-color: var(--color-accent);
  box-shadow: var(--shadow-lg);
}

.capsule-input {
  flex: 1;
  border: none;
  outline: none;
  background: transparent;
  font-size: 16px;
  color: var(--color-text);
  padding: 14px 0;
  font-family: var(--font-ui);
}
.capsule-input::placeholder { color: var(--color-muted); }

.capsule-send {
  position: absolute;
  right: 2px;
  top: 50%;
  width: 44px; height: 44px;
  border-radius: 50%;
  border: none;
  background: var(--gradient-brand);
  color: #fff;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  transform: translateY(-50%);
  transition: all 0.35s ease-in;
}
.capsule-send:hover:not(:disabled) { transform: translateY(-50%) scale(1.04); }
.capsule-send:disabled { opacity: 0.4; cursor: not-allowed; }

.btn-spacer {
  flex-shrink: 0;
  width: 48px; height: 44px;
}

.capsule-send--moving {
  right: calc(50% - 22px);
  transform: translateY(-50%) scale(1.6);
  pointer-events: none;
}

.fly-stage {
  position: absolute;
  inset: 0;
}

.fly-plane {
  position: fixed;
  color: var(--color-accent);
  will-change: transform, opacity;
}

.trail-p {
  position: absolute;
  top: 50%; left: 50%;
  width: 8px; height: 8px;
  border-radius: 50%;
  background: var(--color-accent);
  animation: trailFade 1.2s ease-out forwards;
  backface-visibility: hidden;
}
@keyframes trailFade {
  0% { transform: translate3d(0, 0, 0) scale(1); opacity: 0.8; }
  100% { transform: translate3d(var(--tx), var(--ty), 0) scale(0); opacity: 0; }
}

.feedback-toast {
  position: absolute;
  left: 50%;
  transform: translateX(-50%);
  margin-top: 12px;
  font-size: 14px;
  color: var(--color-accent);
  white-space: nowrap;
  animation: toastIn 0.25s var(--ease-out);
}
@keyframes toastIn {
  from { opacity: 0; transform: translateY(6px); }
  to { opacity: 1; transform: translateY(0); }
}
</style>
