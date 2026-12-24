<script setup>
import { computed, ref, watch } from 'vue'
import { pickGradient } from '@/constants'

const props = defineProps({
  name: { type: String, default: '' },
  src: { type: String, default: '' },
  size: { type: Number, default: 40 }
})

const failed = ref(false)

watch(
  () => props.src,
  () => {
    failed.value = false
  }
)

const showImage = computed(() => Boolean(props.src) && !failed.value)
const initial = computed(() => (props.name || '?').trim().slice(0, 1).toUpperCase() || '?')
const boxStyle = computed(() => ({ width: `${props.size}px`, height: `${props.size}px` }))
const fallbackStyle = computed(() => ({
  ...boxStyle.value,
  fontSize: `${Math.max(12, Math.round(props.size * 0.38))}px`,
  background: pickGradient(props.name || props.src || '?')
}))
</script>

<template>
  <span v-if="showImage" class="emp-avatar" :style="boxStyle">
    <img
      :src="src"
      :alt="name"
      loading="lazy"
      referrerpolicy="no-referrer"
      @error="failed = true"
    />
  </span>
  <span v-else class="emp-avatar emp-avatar--text" :style="fallbackStyle">{{ initial }}</span>
</template>

<style scoped>
.emp-avatar {
  display: inline-grid;
  place-items: center;
  flex: 0 0 auto;
  overflow: hidden;
  vertical-align: middle;
  border-radius: 50%;
  box-shadow:
    0 0 0 2px rgba(255, 255, 255, 0.85),
    0 8px 18px -10px rgba(15, 23, 42, 0.55);
  user-select: none;
}

.emp-avatar img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.emp-avatar--text {
  color: #fff;
  font-weight: 700;
  letter-spacing: 0;
  text-shadow: 0 1px 2px rgba(15, 23, 42, 0.12);
}
</style>
