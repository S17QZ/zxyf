import { reactive } from 'vue'

const STORAGE_KEY = 'zxyf_auth'

function readStored() {
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY)
    if (!raw) return null
    const parsed = JSON.parse(raw)
    if (!parsed || typeof parsed.token !== 'string' || !parsed.token) return null
    return parsed
  } catch {
    return null
  }
}

const stored = typeof window !== 'undefined' ? readStored() : null

/**
 * 登录态：token 与当前员工信息，同时同步到 localStorage，刷新页面后保持登录。
 */
export const authState = reactive({
  token: stored?.token || '',
  user: stored?.user || null
})

export function isLoggedIn() {
  return Boolean(authState.token)
}

export function getToken() {
  return authState.token
}

export function getUser() {
  return authState.user
}

/** 保存登录接口返回的 { id, username, name, token } */
export function setAuth(data) {
  const token = data?.token || ''
  const user = token
    ? {
        id: data?.id ?? null,
        username: data?.username || '',
        name: data?.name || data?.username || ''
      }
    : null
  authState.token = token
  authState.user = user
  try {
    if (token) {
      window.localStorage.setItem(STORAGE_KEY, JSON.stringify({ token, user }))
    } else {
      window.localStorage.removeItem(STORAGE_KEY)
    }
  } catch {
    // 隐私模式等场景下 localStorage 不可用时，仅保留内存中的登录态
  }
}

export function clearAuth() {
  authState.token = ''
  authState.user = null
  try {
    window.localStorage.removeItem(STORAGE_KEY)
  } catch {
    // 忽略
  }
}
