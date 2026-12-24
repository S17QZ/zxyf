<script setup>
import { useRouter } from 'vue-router'

const router = useRouter()
</script>

<template>
  <div class="not-found">
    <div class="nf-ambient" aria-hidden="true">
      <span class="nf-orb nf-orb--blue" />
      <span class="nf-orb nf-orb--violet" />
    </div>
    <div class="nf-card panel">
      <div class="nf-badge" aria-hidden="true">
        <el-icon :size="30"><Compass /></el-icon>
      </div>
      <p class="nf-eyebrow">ERROR · 404</p>
      <div class="nf-code">404</div>
      <h1>页面走丢了</h1>
      <p class="nf-desc">你访问的页面不存在、已被移动，或者链接地址有误。</p>
      <div class="nf-actions">
        <el-button type="primary" size="large" @click="router.push('/')">返回概览</el-button>
        <el-button size="large" @click="router.push('/employees')">员工管理</el-button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.not-found {
  position: relative;
  display: grid;
  place-items: center;
  min-height: 100vh;
  min-height: 100dvh;
  padding: 24px;
  overflow: hidden;
}

.nf-ambient {
  position: absolute;
  inset: 0;
  z-index: 0;
  overflow: hidden;
  pointer-events: none;
}

.nf-orb {
  position: absolute;
  width: 46vw;
  height: 46vw;
  min-width: 380px;
  min-height: 380px;
  border-radius: 50%;
  filter: blur(80px);
  opacity: 0.42;
}

.nf-orb--blue {
  top: -14%;
  left: -6%;
  background: radial-gradient(circle, rgba(0, 122, 255, 0.62), transparent 68%);
}

.nf-orb--violet {
  right: -8%;
  bottom: -22%;
  background: radial-gradient(circle, rgba(175, 82, 222, 0.5), transparent 68%);
}

.nf-card {
  position: relative;
  z-index: 1;
  width: min(480px, 100%);
  padding: 40px 34px 36px;
  text-align: center;
  border-radius: 32px;
  animation: ios-rise-in 0.56s var(--ease-ios) both;
}

.nf-badge {
  display: grid;
  place-items: center;
  width: 64px;
  height: 64px;
  margin: 0 auto 14px;
  border-radius: 20px;
  color: #fff;
  background: linear-gradient(150deg, #5aa9ff, #007aff 60%, #5856d6);
  box-shadow:
    0 16px 28px -14px rgba(0, 122, 255, 0.75),
    inset 0 1px 0 rgba(255, 255, 255, 0.4);
}

.nf-eyebrow {
  font-size: 11.5px;
  font-weight: 700;
  letter-spacing: 0.2em;
  color: var(--ios-blue);
}

.nf-code {
  margin-top: 6px;
  font-size: 86px;
  font-weight: 800;
  line-height: 1;
  letter-spacing: -0.05em;
  background: linear-gradient(150deg, #007aff, #5856d6 60%, #af52de);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
  font-variant-numeric: tabular-nums;
}

.nf-card h1 {
  margin-top: 12px;
  font-size: 22px;
  font-weight: 750;
  letter-spacing: -0.02em;
  color: var(--c-ink);
}

.nf-desc {
  margin-top: 8px;
  font-size: 13.5px;
  line-height: 1.7;
  color: var(--c-text-2);
}

.nf-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 10px;
  margin-top: 24px;
}

.nf-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}

@media (max-width: 480px) {
  .nf-card {
    padding: 32px 22px 28px;
    border-radius: 28px;
  }

  .nf-code {
    font-size: 72px;
  }

  .nf-actions {
    flex-direction: column;
  }

  .nf-actions :deep(.el-button) {
    width: 100%;
  }
}
</style>
