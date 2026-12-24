<script setup>
import { computed } from 'vue'
import { formatNumber } from '@/utils/format'

/**
 * 纯 SVG 柱状图（无第三方图表库）。
 * - 柱高按最大值等比缩放，带轨道、网格线、数值与类别标签；
 * - 类别较多时图表按 slotWidth 撑开，由外层容器横向滚动；
 * - 悬停可查看完整类别名与数值（SVG <title>）。
 */
const props = defineProps({
  items: { type: Array, default: () => [] },
  colors: {
    type: Array,
    default: () => ['#007aff', '#af52de', '#ff9500', '#34c759', '#30b0c7', '#5856d6', '#ff2d55', '#ffcc00']
  },
  height: { type: Number, default: 232 },
  minWidth: { type: Number, default: 320 },
  slotWidth: { type: Number, default: 56 },
  unit: { type: String, default: '' },
  labelMaxLength: { type: Number, default: 6 },
  ariaLabel: { type: String, default: '柱状图' }
})

const PAD = { top: 30, right: 14, bottom: 42, left: 34 }

/** 取 4 的倍数作为纵轴上限，保证 4 等分刻度为整数；无数据时也展示 0-4 的刻度 */
function niceMax(value) {
  const n = Math.max(0, Math.ceil(Number(value) || 0))
  if (n <= 4) return 4
  return Math.ceil(n / 4) * 4
}

const chart = computed(() => {
  const list = (props.items || []).map((item, index) => ({
    label: String(item?.label ?? '未命名'),
    value: Math.max(0, Number(item?.value) || 0),
    color: item?.color || props.colors[index % props.colors.length]
  }))

  const width = Math.max(props.minWidth, list.length * props.slotWidth + PAD.left + PAD.right + 8)
  const plotWidth = width - PAD.left - PAD.right
  const plotHeight = props.height - PAD.top - PAD.bottom
  const baseline = PAD.top + plotHeight
  const max = niceMax(Math.max(0, ...list.map((item) => item.value)))
  const slot = list.length ? plotWidth / list.length : plotWidth
  const barWidth = Math.max(12, Math.min(36, slot * 0.52))

  const grid = [0, 0.25, 0.5, 0.75, 1].map((ratio) => ({
    y: baseline - ratio * plotHeight,
    label: formatNumber(Math.round(max * ratio))
  }))

  const bars = list.map((item, index) => {
    const centerX = PAD.left + slot * index + slot / 2
    const barHeight = max ? (item.value / max) * plotHeight : 0
    const y = baseline - barHeight
    return {
      ...item,
      fullLabel: item.label,
      shortLabel:
        item.label.length > props.labelMaxLength
          ? `${item.label.slice(0, props.labelMaxLength)}…`
          : item.label,
      x: centerX - barWidth / 2,
      y,
      width: barWidth,
      height: barHeight,
      centerX,
      valueY: Math.max(PAD.top - 8, y - 7),
      labelY: baseline + 19
    }
  })

  return {
    width,
    height: props.height,
    plotTop: PAD.top,
    plotHeight,
    baseline,
    plotLeft: PAD.left,
    plotRight: width - PAD.right,
    grid,
    bars
  }
})
</script>

<template>
  <div class="bar-chart">
    <div class="bar-chart-scroll">
      <svg
        class="bar-chart-svg"
        :width="chart.width"
        :height="chart.height"
        :viewBox="`0 0 ${chart.width} ${chart.height}`"
        role="img"
        :aria-label="ariaLabel"
      >
        <g class="bar-grid">
          <template v-for="line in chart.grid" :key="line.y">
            <line :x1="chart.plotLeft" :x2="chart.plotRight" :y1="line.y" :y2="line.y" />
            <text :x="chart.plotLeft - 8" :y="line.y + 3.5" text-anchor="end">{{ line.label }}</text>
          </template>
        </g>

        <g class="bar-group">
          <g v-for="(bar, index) in chart.bars" :key="index" class="bar-item">
            <title>{{ bar.fullLabel }}：{{ bar.value }}{{ unit }}</title>
            <rect
              class="bar-track"
              :x="bar.x"
              :y="chart.plotTop"
              :width="bar.width"
              :height="chart.plotHeight"
              rx="6"
            />
            <rect
              v-if="bar.height > 0"
              class="bar-fill"
              :x="bar.x"
              :y="bar.y"
              :width="bar.width"
              :height="bar.height"
              :fill="bar.color"
              rx="7"
              :style="{ animationDelay: `${index * 45}ms` }"
            />
            <text class="bar-value" :x="bar.centerX" :y="bar.valueY" text-anchor="middle">
              {{ formatNumber(bar.value) }}
            </text>
            <text class="bar-label" :x="bar.centerX" :y="bar.labelY" text-anchor="middle">
              {{ bar.shortLabel }}
            </text>
          </g>
        </g>
      </svg>
    </div>
  </div>
</template>

<style scoped>
.bar-chart {
  width: 100%;
  min-width: 0;
}

.bar-chart-scroll {
  width: 100%;
  overflow-x: auto;
  overflow-y: hidden;
  padding-bottom: 2px;
}

.bar-chart-svg {
  display: block;
  max-width: none;
}

.bar-grid line {
  stroke: rgba(60, 60, 67, 0.08);
  stroke-width: 1;
}

.bar-grid text {
  fill: rgba(60, 60, 67, 0.45);
  font-size: 10.5px;
  font-variant-numeric: tabular-nums;
}

.bar-track {
  fill: rgba(120, 120, 128, 0.08);
}

.bar-fill {
  transform-box: fill-box;
  transform-origin: 50% 100%;
  animation: bar-grow 0.72s var(--ease-ios) both;
  transition: opacity 0.18s ease;
  filter: drop-shadow(0 6px 10px rgba(15, 23, 42, 0.12));
}

.bar-item:hover .bar-fill {
  opacity: 0.82;
}

.bar-value {
  fill: #1c1c1e;
  font-size: 12px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.bar-label {
  fill: rgba(60, 60, 67, 0.62);
  font-size: 11.5px;
}

@keyframes bar-grow {
  from {
    transform: scaleY(0);
  }
  to {
    transform: scaleY(1);
  }
}
</style>
