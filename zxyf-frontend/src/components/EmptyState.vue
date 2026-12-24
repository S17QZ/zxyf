<script setup>
defineProps({
  icon: { type: String, default: 'FolderOpened' },
  title: { type: String, default: '暂无数据' },
  description: { type: String, default: '' }
})
</script>

<template>
  <div class="empty-state">
    <div class="empty-icon">
      <el-icon :size="26"><component :is="icon" /></el-icon>
    </div>
    <h3>{{ title }}</h3>
    <p v-if="description">{{ description }}</p>
    <div v-if="$slots.default" class="empty-action">
      <slot />
    </div>
  </div>
</template>

<style scoped>
.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 44px 20px;
  text-align: center;
}

.empty-icon {
  display: grid;
  place-items: center;
  width: 62px;
  height: 62px;
  margin-bottom: 15px;
  border-radius: 20px;
  color: var(--ios-blue);
  background: linear-gradient(160deg, rgba(0, 122, 255, 0.16), rgba(0, 122, 255, 0.06));
  border: 1px solid rgba(255, 255, 255, 0.7);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.8);
}

.empty-state h3 {
  font-size: 15.5px;
  font-weight: 700;
  color: var(--c-ink);
}

.empty-state p {
  max-width: 380px;
  margin-top: 6px;
  font-size: 13px;
  line-height: 1.6;
  color: var(--c-text-2);
}

.empty-action {
  margin-top: 18px;
}
</style>
