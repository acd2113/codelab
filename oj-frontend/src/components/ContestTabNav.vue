<template>
  <div class="contest-tabnav">
    <button
      v-for="tab in tabs"
      :key="tab.key"
      class="tn-btn"
      :class="{ active: modelValue === tab.key, hasBadge: tab.badge > 0 }"
      @click="$emit('update:modelValue', tab.key)"
    >
      {{ tab.label }}
      <span v-if="tab.badge > 0" class="tn-badge">{{ tab.badge }}</span>
    </button>
  </div>
</template>

<script setup>
defineProps({
  modelValue: String,
  tabs: Array
})
defineEmits(['update:modelValue'])
</script>

<style scoped>
.contest-tabnav {
  display: flex;
  gap: 0;
  border-bottom: 2px solid var(--color-border);
  background: var(--color-card);
  padding: 0 16px;
  flex-shrink: 0;
  position: relative;
}
.tn-btn {
  position: relative;
  padding: 10px 20px;
  border: none;
  background: none;
  font-family: var(--font-ui);
  font-size: 14px;
  color: var(--color-muted);
  cursor: pointer;
  border-bottom: 2px solid transparent;
  margin-bottom: -2px;
  transition: all var(--duration-fast);
  display: flex;
  align-items: center;
  gap: 6px;
}
.tn-btn:hover { color: var(--color-text); }
.tn-btn.active { color: var(--color-accent); border-bottom-color: var(--color-accent); }
.tn-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 18px;
  height: 18px;
  border-radius: 9px;
  background: var(--color-wa);
  color: #fff;
  font-size: 11px;
  font-weight: 600;
  padding: 0 5px;
}
</style>
