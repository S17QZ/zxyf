<script setup>
import { computed } from 'vue'

const props = defineProps({
  label: { type: String, required: true },
  value: { type: [String, Number], default: '—' },
  hint: { type: String, default: '' },
  icon: { type: String, default: 'DataAnalysis' },
  tone: { type: String, default: 'indigo' }
})

/* iOS 系统色渐变小组件 */
const TONES = {
  indigo: { from: '#5aa9ff', to: '#007aff', tint: 'rgba(0, 122, 255, 0.14)' },
  sky: { from: '#62c9dd', to: '#30b0c7', tint: 'rgba(48, 176, 199, 0.14)' },
  amber: { from: '#ffb44d', to: '#ff9500', tint: 'rgba(255, 149, 0, 0.14)' },
  emerald: { from: '#5fe08a', to: '#34c759', tint: 'rgba(52, 199, 89, 0.14)' },
  pink: { from: '#ff7a9a', to: '#ff2d55', tint: 'rgba(255, 45, 85, 0.12)' }
}

const tone = computed(() => TONES[props.tone] || TONES.indigo)
const cardStyle = computed(() => ({
  '--stat-from': tone.value.from,
  '--stat-to': tone.value.to,
  '--stat-tint': tone.value.tint
}))
</script>

<template>
  <article class="stat-card" :style="cardStyle">
    <div class="stat-head">
      <span class="stat-icon">
        <el-icon :size="19"><component :is="icon" /></el-icon>
      </span>
      <span class="stat-label">{{ label }}</span>
    </div>
    <div class="stat-value">{{ value }}</div>
    <p class="stat-hint">{{ hint }}</p>
  </article>
</template>

<style scoped>
.stat-card {
  position: relative;
  min-width: 0;
  padding: 20px 20px 18px;
  overflow: hidden;
  background: linear-gradient(160deg, rgba(255, 255, 255, 0.82), rgba(255, 255, 255, 0.56));
  border: 1px solid rgba(255, 255, 255, 0.74);
  border-radius: 24px;
  box-shadow:
    0 1px 1px rgba(15, 23, 42, 0.03),
    0 18px 44px -30px rgba(15, 23, 42, 0.38),
    inset 0 1px 0 rgba(255, 255, 255, 0.9);
  backdrop-filter: blur(26px) saturate(180%);
  -webkit-backdrop-filter: blur(26px) saturate(180%);
  transition:
    transform var(--dur-3) var(--ease-ios),
    box-shadow var(--dur-3) var(--ease-ios);
}

.stat-card::after {
  content: '';
  position: absolute;
  top: -42px;
  right: -34px;
  width: 120px;
  height: 120px;
  border-radius: 50%;
  background: radial-gradient(circle, var(--stat-tint), transparent 70%);
  pointer-events: none;
}

.stat-card:hover {
  transform: translateY(-2px);
  box-shadow:
    0 2px 2px rgba(15, 23, 42, 0.03),
    0 26px 52px -30px rgba(15, 23, 42, 0.42),
    inset 0 1px 0 rgba(255, 255, 255, 0.9);
}

.stat-head {
  display: flex;
  align-items: center;
  gap: 10px;
}

.stat-icon {
  display: grid;
  place-items: center;
  flex: 0 0 auto;
  width: 38px;
  height: 38px;
  border-radius: 12px;
  color: #fff;
  background: linear-gradient(145deg, var(--stat-from), var(--stat-to));
  box-shadow:
    0 10px 18px -10px var(--stat-to),
    inset 0 1px 0 rgba(255, 255, 255, 0.4);
}

.stat-label {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--c-text-2);
}

.stat-value {
  margin-top: 16px;
  font-size: 31px;
  font-weight: 750;
  line-height: 1.15;
  letter-spacing: -0.035em;
  color: var(--c-ink);
  font-variant-numeric: tabular-nums;
  overflow-wrap: anywhere;
}

.stat-hint {
  margin-top: 6px;
  font-size: 12px;
  color: var(--c-text-3);
}

@media (max-width: 640px) {
  .stat-card {
    padding: 15px 15px 14px;
    border-radius: 20px;
  }

  .stat-icon {
    width: 32px;
    height: 32px;
    border-radius: 10px;
  }

  .stat-label {
    font-size: 12.5px;
  }

  .stat-value {
    margin-top: 13px;
    font-size: 24px;
  }

  .stat-hint {
    font-size: 11.5px;
  }
}
</style>
