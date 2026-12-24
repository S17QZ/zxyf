<script setup>
defineProps({
  title: { type: String, required: true },
  description: { type: String, default: '' }
})
</script>

<template>
  <header class="page-header">
    <div class="page-heading">
      <h1>{{ title }}</h1>
      <p v-if="description">{{ description }}</p>
    </div>
    <div v-if="$slots.actions" class="page-actions">
      <slot name="actions" />
    </div>
  </header>
</template>

<style scoped>
.page-header {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: 14px 18px;
  margin-bottom: 22px;
}

.page-heading {
  min-width: 0;
}

.page-heading h1 {
  font-size: 33px;
  font-weight: 750;
  letter-spacing: -0.032em;
  line-height: 1.16;
  color: var(--c-ink);
}

.page-heading p {
  max-width: 700px;
  margin-top: 8px;
  font-size: 14.5px;
  line-height: 1.55;
  color: var(--c-text-2);
}

.page-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}

.page-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}

@media (max-width: 640px) {
  .page-header {
    margin-bottom: 18px;
    gap: 12px;
  }

  .page-heading h1 {
    font-size: 27px;
  }

  .page-heading p {
    margin-top: 6px;
    font-size: 13.5px;
  }
}
</style>
