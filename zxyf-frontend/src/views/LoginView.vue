<script setup>
import { reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { CircleCheckFilled, Lock, User, WarningFilled } from '@element-plus/icons-vue'

import { login } from '@/api/auth'
import GeometryArtwork from '@/components/GeometryArtwork.vue'
import { setAuth } from '@/utils/auth'

const route = useRoute()
const router = useRouter()

const formRef = ref(null)
const submitting = ref(false)
const errorMessage = ref('')
const form = reactive({
  username: '',
  password: ''
})

const rules = {
  username: [{ required: true, whitespace: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

watch(
  () => [form.username, form.password],
  () => {
    if (errorMessage.value) errorMessage.value = ''
  }
)

/** 只允许站内跳转，避免 redirect 参数被用作开放重定向 */
function resolveRedirect() {
  const raw = route.query.redirect
  if (typeof raw !== 'string') return '/'
  if (!raw.startsWith('/') || raw.startsWith('//') || raw.startsWith('/login')) return '/'
  return raw
}

async function handleSubmit() {
  if (submitting.value) return
  errorMessage.value = ''
  form.username = (form.username || '').trim()
  try {
    await formRef.value?.validate()
  } catch {
    return
  }

  submitting.value = true
  try {
    const data = await login({ username: form.username, password: form.password })
    if (!data?.token) {
      throw new Error('登录响应缺少 token')
    }
    setAuth(data)
    ElMessage.success(`欢迎回来，${data.name || data.username || ''}`)
    router.replace(resolveRedirect())
  } catch (error) {
    errorMessage.value = error?.message || '登录失败，请稍后重试'
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <!-- iOS 风环境光斑 -->
    <div class="login-ambient" aria-hidden="true">
      <span class="login-orb login-orb--blue" />
      <span class="login-orb login-orb--violet" />
      <span class="login-orb login-orb--pink" />
      <span class="login-orb login-orb--mint" />
    </div>

    <div class="login-shell">
      <section class="login-brand">
        <div class="brand-top">
          <div class="brand-logo">Z</div>
          <div class="brand-text">
            <span class="brand-name">ZXYF</span>
            <span class="brand-sub">人事管理平台</span>
          </div>
        </div>

        <div class="brand-hero">
          <div class="brand-copy">
            <p class="brand-eyebrow">ZXYF · 人事管理平台</p>
            <h1>让团队管理<br />清晰而高效</h1>
            <p class="brand-desc">员工档案、组织架构与工作经历，一个工作台全部搞定。</p>
          </div>
          <div class="brand-orbit" aria-hidden="true"><GeometryArtwork /></div>
        </div>

        <ul class="brand-points">
          <li>
            <el-icon><CircleCheckFilled /></el-icon>
            <span>员工档案与工作经历一体化维护</span>
          </li>
          <li>
            <el-icon><CircleCheckFilled /></el-icon>
            <span>部门架构与成员分布一目了然</span>
          </li>
          <li>
            <el-icon><CircleCheckFilled /></el-icon>
            <span>JWT 令牌保护，安全访问每一项操作</span>
          </li>
        </ul>

        <p class="brand-foot">ZXYF 人事管理平台 · v1.0.0</p>
      </section>

      <section class="login-panel">
        <div class="panel-inner">
          <p class="panel-eyebrow">WELCOME BACK</p>
          <h2>登录管理后台</h2>
          <p class="panel-desc">使用员工账号登录，进入 ZXYF 人事管理平台。</p>

          <el-form
            ref="formRef"
            :model="form"
            :rules="rules"
            label-position="top"
            class="login-form"
            @submit.prevent="handleSubmit"
          >
            <el-form-item label="用户名" prop="username">
              <el-input
                v-model="form.username"
                size="large"
                placeholder="请输入用户名"
                :prefix-icon="User"
                autocomplete="username"
                clearable
                @keyup.enter="handleSubmit"
              />
            </el-form-item>
            <el-form-item label="密码" prop="password">
              <el-input
                v-model="form.password"
                size="large"
                type="password"
                show-password
                placeholder="请输入密码"
                :prefix-icon="Lock"
                autocomplete="current-password"
                @keyup.enter="handleSubmit"
              />
            </el-form-item>

            <div v-if="errorMessage" class="login-error" role="alert">
              <el-icon><WarningFilled /></el-icon>
              <span>{{ errorMessage }}</span>
            </div>

            <el-button
              class="login-btn"
              type="primary"
              size="large"
              :loading="submitting"
              @click="handleSubmit"
            >
              登录
            </el-button>
          </el-form>

          <p class="login-tip">初始密码默认为 <strong>123456</strong>，请使用员工用户名登录。</p>
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped>
/* =========================================================
   登录页：环境光斑 + 渐变玻璃壳（左品牌 / 右独立登录卡）
   ========================================================= */
.login-page {
  position: relative;
  display: grid;
  place-items: center;
  min-height: 100vh;
  min-height: 100dvh;
  padding: 36px 28px;
}

/* ---------- 环境光斑 ---------- */
.login-ambient {
  position: absolute;
  inset: 0;
  z-index: 0;
  overflow: hidden;
  pointer-events: none;
}

.login-orb {
  position: absolute;
  width: 46vw;
  height: 46vw;
  min-width: 420px;
  min-height: 420px;
  border-radius: 50%;
  filter: blur(80px);
  opacity: 0.48;
  will-change: transform;
  animation: ambient-float 24s ease-in-out infinite alternate;
}

.login-orb--blue {
  top: -16%;
  left: -6%;
  background: radial-gradient(circle, rgba(0, 122, 255, 0.6), transparent 68%);
}

.login-orb--violet {
  top: -18%;
  right: -8%;
  background: radial-gradient(circle, rgba(175, 82, 222, 0.5), transparent 68%);
  animation-duration: 30s;
  animation-delay: -9s;
}

.login-orb--pink {
  right: 6%;
  bottom: -26%;
  background: radial-gradient(circle, rgba(255, 45, 85, 0.38), transparent 68%);
  animation-duration: 34s;
  animation-delay: -15s;
}

.login-orb--mint {
  bottom: -26%;
  left: 0;
  background: radial-gradient(circle, rgba(48, 176, 199, 0.42), transparent 68%);
  animation-duration: 28s;
  animation-delay: -4s;
}

/* ---------- 登录壳：整张渐变玻璃卡 ---------- */
.login-shell {
  position: relative;
  z-index: 1;
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 444px);
  width: min(1120px, 100%);
  padding: 20px;
  overflow: hidden;
  color: #fff;
  background:
    radial-gradient(62% 72% at 4% 2%, rgba(255, 255, 255, 0.3), transparent 64%),
    radial-gradient(58% 62% at 102% 104%, rgba(255, 45, 85, 0.42), transparent 72%),
    radial-gradient(54% 58% at 56% 22%, rgba(126, 86, 255, 0.46), transparent 72%),
    linear-gradient(150deg, #1a8cff 0%, #007aff 30%, #4f5bee 62%, #8a54dd 100%);
  border: 1px solid rgba(255, 255, 255, 0.32);
  border-radius: 40px;
  box-shadow:
    0 54px 120px -52px rgba(15, 23, 42, 0.6),
    0 2px 10px rgba(15, 23, 42, 0.06),
    inset 0 1px 0 rgba(255, 255, 255, 0.42);
  animation: ios-rise-in 0.62s var(--ease-ios) both;
}

/* ---------- 品牌侧 ---------- */
.login-brand {
  position: relative;
  display: flex;
  flex-direction: column;
  min-height: 560px;
  padding: 24px 8px 22px 28px;
  overflow: hidden;
}

.login-brand::after {
  content: '';
  position: absolute;
  right: -110px;
  bottom: -150px;
  width: 360px;
  height: 360px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(255, 255, 255, 0.22), transparent 66%);
  pointer-events: none;
}

.brand-top {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  gap: 11px;
}

.brand-logo {
  display: grid;
  place-items: center;
  width: 42px;
  height: 42px;
  border-radius: 13px;
  font-size: 22px;
  font-weight: 800;
  color: #007aff;
  background: linear-gradient(160deg, #ffffff, rgba(255, 255, 255, 0.82));
  box-shadow:
    0 12px 24px -10px rgba(0, 0, 0, 0.35),
    inset 0 1px 0 rgba(255, 255, 255, 0.95);
}

.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.3;
}

.brand-name {
  font-size: 18px;
  font-weight: 750;
  letter-spacing: 0.08em;
  color: #fff;
}

.brand-sub {
  margin-top: 2px;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.78);
}

/* 标题（左）+ 玻璃球（右）并排，减少原先球体占据的整块垂直空间 */
.brand-hero {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  margin-top: clamp(28px, 4.6vh, 52px);
}

.brand-copy {
  min-width: 0;
}

.brand-orbit {
  flex: 0 0 auto;
  width: clamp(150px, 15vw, 196px);
  margin: 0 2px 8px 0;
  pointer-events: none;
  filter: drop-shadow(0 24px 38px rgba(15, 23, 42, 0.24));
}

.brand-eyebrow,
.panel-eyebrow {
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.16em;
}

.brand-eyebrow {
  color: rgba(255, 255, 255, 0.78);
}

.brand-copy h1 {
  margin-top: 12px;
  font-size: clamp(30px, 3vw, 38px);
  font-weight: 760;
  line-height: 1.18;
  letter-spacing: -0.03em;
  color: #fff;
}

.brand-desc {
  margin-top: 14px;
  font-size: 13.5px;
  line-height: 1.7;
  color: rgba(255, 255, 255, 0.82);
  text-wrap: balance;
}

.brand-points {
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin: auto 0 0;
  padding: 0;
  list-style: none;
}

.brand-points li {
  display: flex;
  align-items: center;
  gap: 9px;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.88);
}

.brand-points .el-icon {
  flex: 0 0 auto;
  font-size: 16px;
  color: rgba(255, 255, 255, 0.92);
}

.brand-foot {
  position: relative;
  z-index: 1;
  margin-top: 20px;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.6);
}

/* ---------- 右侧：悬浮在渐变上的白色玻璃登录卡 ---------- */
.login-panel {
  display: flex;
  align-items: center;
  padding: 38px 36px;
  border: 1px solid rgba(255, 255, 255, 0.72);
  border-radius: 30px;
  background: rgba(255, 255, 255, 0.9);
  box-shadow:
    0 34px 70px -34px rgba(15, 23, 42, 0.5),
    inset 0 1px 0 rgba(255, 255, 255, 0.95);
  backdrop-filter: blur(30px) saturate(180%);
  -webkit-backdrop-filter: blur(30px) saturate(180%);
}

.panel-inner {
  width: 100%;
}

.panel-eyebrow {
  color: var(--ios-blue);
}

.panel-inner h2 {
  margin-top: 10px;
  font-size: 30px;
  font-weight: 750;
  letter-spacing: -0.028em;
  color: var(--c-ink);
}

.panel-desc {
  margin-top: 8px;
  font-size: 13.5px;
  line-height: 1.6;
  color: var(--c-text-2);
}

.login-form {
  margin-top: 24px;
}

.login-form :deep(.el-form-item) {
  margin-bottom: 15px;
}

.login-form :deep(.el-form-item__label) {
  color: var(--c-text-2);
  font-size: 12.5px;
  letter-spacing: 0.01em;
}

.login-form :deep(.el-input__wrapper) {
  min-height: 50px;
  padding: 0 14px;
  border-radius: 15px;
  background-color: rgba(118, 118, 128, 0.08);
  box-shadow:
    0 0 0 1px rgba(60, 60, 67, 0.06) inset,
    inset 0 1px 0 rgba(255, 255, 255, 0.7);
}

.login-form :deep(.el-input__wrapper:hover) {
  background-color: rgba(118, 118, 128, 0.12);
}

.login-form :deep(.el-input__wrapper.is-focus) {
  background-color: #fff;
  box-shadow:
    0 0 0 2px var(--ios-blue) inset,
    0 0 0 5px rgba(0, 122, 255, 0.14) !important;
}

.login-form :deep(.el-input__prefix) {
  color: rgba(60, 60, 67, 0.4);
  font-size: 16px;
}

.login-form :deep(.el-input__inner) {
  font-size: 15px;
  color: var(--c-ink);
}

.login-error {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin: 2px 0 14px;
  padding: 10px 13px;
  border: 1px solid rgba(255, 59, 48, 0.24);
  border-radius: 13px;
  background: rgba(255, 59, 48, 0.08);
  font-size: 13px;
  line-height: 1.5;
  color: #c92a21;
  animation: login-shake 0.4s var(--ease-out) both;
}

.login-error .el-icon {
  flex: 0 0 auto;
  margin-top: 1px;
  font-size: 15px;
}

.login-btn {
  --el-button-bg-color: transparent;
  --el-button-hover-bg-color: transparent;
  --el-button-active-bg-color: transparent;
  --el-button-border-color: transparent;
  --el-button-hover-border-color: transparent;
  --el-button-active-border-color: transparent;
  width: 100%;
  height: 52px;
  margin-top: 6px;
  border-radius: 16px;
  font-size: 15.5px;
  font-weight: 700;
  letter-spacing: 0.02em;
  background-image: linear-gradient(180deg, #2a95ff 0%, #007aff 55%, #0062cc 100%);
  box-shadow:
    0 16px 30px -14px rgba(0, 122, 255, 0.85),
    inset 0 1px 0 rgba(255, 255, 255, 0.32);
}

.login-btn:hover {
  background-image: linear-gradient(180deg, #3da0ff 0%, #0a84ff 55%, #0070e0 100%);
  box-shadow:
    0 18px 34px -14px rgba(0, 122, 255, 0.9),
    inset 0 1px 0 rgba(255, 255, 255, 0.36);
}

.login-btn:active {
  background-image: linear-gradient(180deg, #1a87f0 0%, #006fe6 55%, #0058b8 100%);
}

.login-tip {
  margin-top: 18px;
  padding: 10px 12px;
  border: 1px solid rgba(0, 122, 255, 0.1);
  border-radius: 13px;
  background: rgba(0, 122, 255, 0.06);
  font-size: 12px;
  line-height: 1.6;
  color: var(--c-text-2);
  text-align: center;
}

.login-tip strong {
  color: var(--ios-blue-active);
  font-weight: 700;
}

@keyframes login-shake {
  0%,
  100% {
    transform: translateX(0);
  }
  20% {
    transform: translateX(-5px);
  }
  40% {
    transform: translateX(4px);
  }
  60% {
    transform: translateX(-3px);
  }
  80% {
    transform: translateX(2px);
  }
}

/* ---------- 移动端：顶部渐变品牌条 + 底部表单 ---------- */
@media (max-width: 920px) {
  .login-page {
    padding: 24px 16px;
  }

  .login-shell {
    grid-template-columns: 1fr;
    width: min(460px, 100%);
    padding: 0;
    color: var(--c-ink);
    background: rgba(255, 255, 255, 0.64);
    border-color: rgba(255, 255, 255, 0.72);
    border-radius: 34px;
    box-shadow:
      0 40px 90px -40px rgba(15, 23, 42, 0.45),
      inset 0 1px 0 rgba(255, 255, 255, 0.85);
    backdrop-filter: blur(34px) saturate(180%);
    -webkit-backdrop-filter: blur(34px) saturate(180%);
  }

  .login-brand {
    flex-direction: row;
    align-items: center;
    justify-content: space-between;
    gap: 14px;
    min-height: 0;
    padding: 18px 22px;
    border-radius: 33px 33px 0 0;
    background:
      radial-gradient(80% 130% at 100% 0%, rgba(255, 255, 255, 0.28), transparent 70%),
      linear-gradient(135deg, #1a8cff 0%, #007aff 42%, #5856d6 100%);
  }

  .brand-hero {
    flex: 0 0 auto;
    margin: 0;
    gap: 0;
  }

  .brand-copy,
  .brand-points,
  .brand-foot {
    display: none;
  }

  .brand-orbit {
    width: 96px;
    margin: 0;
  }

  .login-panel {
    align-items: stretch;
    padding: 28px 24px 30px;
    border: none;
    border-radius: 0 0 34px 34px;
    background: transparent;
    box-shadow: none;
    backdrop-filter: none;
    -webkit-backdrop-filter: none;
  }

  .panel-inner h2 {
    font-size: 25px;
  }

  .login-form {
    margin-top: 22px;
  }
}

@media (max-width: 420px) {
  .login-page {
    padding: 14px 12px;
  }

  .login-shell {
    border-radius: 30px;
  }

  .login-brand {
    padding: 16px 18px;
    border-radius: 29px 29px 0 0;
  }

  .brand-orbit {
    width: 80px;
  }

  .login-panel {
    padding: 24px 18px;
    border-radius: 0 0 30px 30px;
  }

  .login-form :deep(.el-input__wrapper) {
    min-height: 48px;
  }
}
</style>
