<template>
  <canvas
    ref="canvasRef"
    class="particle-bg"
    :style="{ opacity: ready && enabled ? 1 : 0 }"
  />
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, watch } from 'vue'
import { useTheme } from '@/composables/useTheme'
import { useSettings } from '@/composables/useSettings'
import { useFlightTrail } from '@/composables/useFlightTrail'

const { isDark } = useTheme()
const { settings } = useSettings()
const { active: trailActive, pos: trailPos } = useFlightTrail()
const enabled = computed(() => settings.appearance.particleBg)

const canvasRef = ref(null)
const ready = ref(false)

// ── config ──────────────────────────────────────────────────
const CONNECTION_DIST = 140
const GRID_SIZE = 60
const MOUSE_RADIUS = 160
const MOUSE_REPEL = 3.5
const CLICK_BURST = 30

// ── theme palettes ──────────────────────────────────────────
const palettes = {
  light: {
    bg: '#f0f2f5',
    gridBase: 0.10,
    node: 'rgba(59,130,246,0.45)',
    nodeGlow: 'rgba(59,130,246,0.18)',
    line: 'rgba(59,130,246,0.08)',
    lineNear: 'rgba(59,130,246,0.22)',
    accent: 'rgba(139,92,246,0.5)',
  },
  dark: {
    bg: '#0a0e1a',
    gridBase: 0.12,
    node: 'rgba(100,180,255,0.55)',
    nodeGlow: 'rgba(59,130,246,0.22)',
    line: 'rgba(59,180,255,0.10)',
    lineNear: 'rgba(100,200,255,0.28)',
    accent: 'rgba(139,92,246,0.55)',
  },
}

// ── state ───────────────────────────────────────────────────
let ctx, W, H, dpr
let palette
let particles = []
let mouse = { x: -999, y: -999, active: false }
let clicks = []
let gridOff = 0
let animId
let frame = 0

// ── helpers ─────────────────────────────────────────────────
function rand(min, max) { return min + Math.random() * (max - min) }
function dist(a, b) { const dx = a.x - b.x; const dy = a.y - b.y; return Math.sqrt(dx * dx + dy * dy) }

// ── Particle ────────────────────────────────────────────────
class Particle {
  constructor() {
    this.reset(true)
  }
  reset(initial) {
    const spdMul = settings.appearance.particleSpeed
    this.x = initial ? rand(0, W) : rand(W * 0.1, W * 0.9)
    this.y = initial ? rand(0, H) : -10
    this.vx = rand(-0.3, 0.3) * spdMul
    this.vy = rand(0.3, 1.0) * spdMul
    this.size = rand(1.2, 3.2)
    this.opacity = rand(0.3, 0.9)
    this.life = rand(0, Math.PI * 2)
  }
  update() {
    this.life += 0.008
    const spdMul = settings.appearance.particleSpeed
    this.vx += rand(-0.01, 0.01) * 0.5 * spdMul
    this.vy += rand(-0.005, 0.005) * 0.5 * spdMul
    const spd = Math.sqrt(this.vx * this.vx + this.vy * this.vy)
    const maxSpd = 1.2 * spdMul
    if (spd > maxSpd) { this.vx = (this.vx / spd) * maxSpd; this.vy = (this.vy / spd) * maxSpd }

    if (mouse.active) {
      const d = dist(this, mouse)
      if (d < MOUSE_RADIUS && d > 0) {
        const force = (MOUSE_RADIUS - d) / MOUSE_RADIUS * MOUSE_REPEL
        const angle = Math.atan2(this.y - mouse.y, this.x - mouse.x)
        this.vx += Math.cos(angle) * force * 0.12
        this.vy += Math.sin(angle) * force * 0.12
      }
    }

    // 飞机撞开粒子
    if (trailActive.value) {
      const tp = trailPos.value
      const d = dist(this, tp)
      const R = 180
      if (d < R && d > 0) {
        const force = (R - d) / R * 6
        const angle = Math.atan2(this.y - tp.y, this.x - tp.x)
        this.vx += Math.cos(angle) * force * 0.15
        this.vy += Math.sin(angle) * force * 0.15
      }
    }

    this.x += this.vx
    this.y += this.vy
    if (this.y > H + 20) { this.y = -20; this.x = rand(0, W) }
    if (this.y < -20) { this.y = H + 20; this.x = rand(0, W) }
    if (this.x < -20) this.x = W + 20
    if (this.x > W + 20) this.x = -20
  }
  draw(ctx) {
    ctx.beginPath()
    ctx.arc(this.x, this.y, this.size, 0, Math.PI * 2)
    ctx.fillStyle = palette.node
    ctx.fill()
  }
}

// ── click ripple ────────────────────────────────────────────
class ClickRipple {
  constructor(x, y) {
    this.x = x
    this.y = y
    this.radius = 0
    this.maxRadius = 90
    this.life = 1
    this.decay = 0.025
    this.burstParticles = []
    for (let i = 0; i < CLICK_BURST; i++) {
      const angle = rand(0, Math.PI * 2)
      const speed = rand(1.5, 5)
      this.burstParticles.push({
        x, y,
        vx: Math.cos(angle) * speed,
        vy: Math.sin(angle) * speed,
        size: rand(1, 3),
        life: 1,
        decay: rand(0.015, 0.04),
      })
    }
  }
  update() {
    this.life -= this.decay
    this.radius += (this.maxRadius - this.radius) * 0.15
    for (const p of this.burstParticles) {
      p.x += p.vx; p.y += p.vy; p.life -= p.decay
    }
  }
  alive() { return this.life > 0 }
  draw(ctx) {
    ctx.beginPath()
    ctx.arc(this.x, this.y, this.radius, 0, Math.PI * 2)
    ctx.strokeStyle = palette.accent.replace(/[\d.]+\)$/, `${this.life * 0.5})`)
    ctx.lineWidth = 1.5
    ctx.stroke()
    for (const p of this.burstParticles) {
      if (p.life <= 0) continue
      ctx.beginPath()
      ctx.arc(p.x, p.y, p.size, 0, Math.PI * 2)
      ctx.fillStyle = palette.accent.replace(/[\d.]+\)$/, `${p.life * 0.6})`)
      ctx.fill()
    }
  }
}

// ── draw grid ───────────────────────────────────────────────
function drawGrid() {
  gridOff = (gridOff + 0.15) % GRID_SIZE
  const off = gridOff
  const alpha = (palette.gridBase * settings.appearance.gridOpacity).toFixed(2)
  const color = isDark.value ? `rgba(59,130,246,${alpha})` : `rgba(59,130,246,${alpha})`
  for (let x = off; x < W; x += GRID_SIZE) {
    ctx.beginPath()
    ctx.moveTo(x, 0)
    ctx.lineTo(x, H)
    ctx.strokeStyle = color
    ctx.lineWidth = 0.5
    ctx.stroke()
  }
  for (let y = off; y < H; y += GRID_SIZE) {
    ctx.beginPath()
    ctx.moveTo(0, y)
    ctx.lineTo(W, y)
    ctx.strokeStyle = color
    ctx.lineWidth = 0.5
    ctx.stroke()
  }
}

// ── draw connections ────────────────────────────────────────
function drawConnections() {
  for (let i = 0; i < particles.length; i++) {
    for (let j = i + 1; j < particles.length; j++) {
      const d = dist(particles[i], particles[j])
      if (d < CONNECTION_DIST) {
        const alpha = (1 - d / CONNECTION_DIST)
        ctx.beginPath()
        ctx.moveTo(particles[i].x, particles[i].y)
        ctx.lineTo(particles[j].x, particles[j].y)
        ctx.strokeStyle = d < CONNECTION_DIST * 0.5
          ? palette.lineNear.replace(/[\d.]+\)$/, `${alpha * 0.28})`)
          : palette.line.replace(/[\d.]+\)$/, `${alpha * 0.12})`)
        ctx.lineWidth = 0.6
        ctx.stroke()
      }
    }
  }
}

// ── mouse glow ─────────────────────────────────────────────
function drawMouseGlow() {
  if (!mouse.active) return
  const gradient = ctx.createRadialGradient(mouse.x, mouse.y, 0, mouse.x, mouse.y, MOUSE_RADIUS)
  gradient.addColorStop(0, palette.nodeGlow.replace(/[\d.]+\)$/, '0.18)'))
  gradient.addColorStop(0.5, palette.nodeGlow.replace(/[\d.]+\)$/, '0.06)'))
  gradient.addColorStop(1, 'rgba(0,0,0,0)')
  ctx.beginPath()
  ctx.arc(mouse.x, mouse.y, MOUSE_RADIUS, 0, Math.PI * 2)
  ctx.fillStyle = gradient
  ctx.fill()
}

// ── main loop ───────────────────────────────────────────────
function render() {
  frame++
  ctx.clearRect(0, 0, W, H)
  ctx.fillStyle = palette.bg
  ctx.fillRect(0, 0, W, H)

  drawGrid()
  drawConnections()
  drawMouseGlow()

  for (const p of particles) p.update()
  for (const p of particles) p.draw(ctx)

  for (const r of clicks) r.update()
  clicks = clicks.filter(c => c.alive())
  for (const r of clicks) r.draw(ctx)

  if (frame % 3 === 0) {
    ctx.fillStyle = isDark.value ? 'rgba(10,14,26,0.04)' : 'rgba(240,242,245,0.04)'
    ctx.fillRect(0, 0, W, H)
  }

  animId = requestAnimationFrame(render)
}

// ── resize ──────────────────────────────────────────────────
function resize() {
  dpr = Math.min(window.devicePixelRatio || 1, 2)
  W = window.innerWidth
  H = window.innerHeight
  const canvas = canvasRef.value
  if (!canvas) return
  canvas.width = W * dpr
  canvas.height = H * dpr
  canvas.style.width = `${W}px`
  canvas.style.height = `${H}px`
  ctx = canvas.getContext('2d')
  ctx.scale(dpr, dpr)
  const cntMul = settings.appearance.particleCount
  const target = Math.floor((W * H) / 9000 * cntMul)
  const count = Math.min(Math.max(target, 80), 400)
  while (particles.length < count) particles.push(new Particle())
  while (particles.length > count) particles.pop()
}

// ── events ──────────────────────────────────────────────────
function onMouseMove(e) {
  mouse.x = e.clientX
  mouse.y = e.clientY
  mouse.active = true
}
function onMouseLeave() {
  mouse.active = false
}
function onClick(e) {
  clicks.push(new ClickRipple(e.clientX, e.clientY))
  if (clicks.length > 6) clicks.shift()
}

// ── theme watch ─────────────────────────────────────────────
function updatePalette() {
  palette = palettes[isDark.value ? 'dark' : 'light']
}

// ── lifecycle ───────────────────────────────────────────────
onMounted(() => {
  updatePalette()
  resize()
  ready.value = true
  animId = requestAnimationFrame(render)
  window.addEventListener('resize', resize)
  window.addEventListener('mousemove', onMouseMove, { passive: true })
  window.addEventListener('mouseleave', onMouseLeave)
  window.addEventListener('click', onClick)
})

onUnmounted(() => {
  cancelAnimationFrame(animId)
  window.removeEventListener('resize', resize)
  window.removeEventListener('mousemove', onMouseMove)
  window.removeEventListener('mouseleave', onMouseLeave)
  window.removeEventListener('click', onClick)
})

watch(isDark, () => { updatePalette() })

// 数量变化：立即增减粒子
watch(() => settings.appearance.particleCount, () => {
  const cntMul = settings.appearance.particleCount
  const target = Math.floor((W * H) / 9000 * cntMul)
  const count = Math.min(Math.max(target, 80), 400)
  while (particles.length < count) particles.push(new Particle())
  while (particles.length > count) particles.pop()
})

// 速度变化：重新缩放所有粒子速度
watch(() => settings.appearance.particleSpeed, (val, oldVal) => {
  if (!oldVal || oldVal === 0) return
  const ratio = val / oldVal
  for (const p of particles) {
    p.vx *= ratio
    p.vy *= ratio
  }
})
</script>

<style scoped>
.particle-bg {
  position: fixed;
  inset: 0;
  z-index: 0;
  pointer-events: none;
  transition: opacity 0.8s ease;
}
</style>