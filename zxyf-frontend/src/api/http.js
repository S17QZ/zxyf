import axios from 'axios'
import { ElMessage } from 'element-plus'
import { clearAuth, getToken } from '@/utils/auth'

/**
 * 统一请求实例。
 * - 开发/预览环境通过 Vite 代理访问后端（同源），生产可通过 VITE_API_BASE 指定后端地址。
 * - 除 /login 外的接口都需要请求头 token（JWT），由请求拦截器自动携带。
 * - 后端统一响应 {"code": 1|0, "msg": "...", "data": ...}，code=1 时直接返回 data。
 * - HTTP 401：清除登录态并跳转登录页，登录后回到原页面。
 * - 请求配置中传 silent: true 可关闭自动错误提示（如健康检查轮询、登录页表单）。
 */
const http = axios.create({
  baseURL: (import.meta.env.VITE_API_BASE || '').trim(),
  timeout: 15000
})

let authRedirecting = false

function resolveErrorMessage(error) {
  if (error?.code === 'ECONNABORTED') {
    return '请求超时，请稍后重试'
  }
  const payload = error?.response?.data
  if (payload && typeof payload === 'object' && payload.msg) {
    return payload.msg
  }
  if (error?.response) {
    return `请求失败（HTTP ${error.response.status}）`
  }
  return '无法连接后端服务，请确认后端已在 127.0.0.1:8080 启动'
}

/**
 * 401 统一处理：清除本地登录态，提示并跳转登录页（携带当前地址，登录后返回）。
 * 并发请求同时 401 时只提示、跳转一次。
 */
function handleUnauthorized(error) {
  const payload = error?.response?.data
  const message = payload?.msg || '登录已过期，请重新登录'
  clearAuth()

  const unauthorized = new Error(message)
  unauthorized.unauthorized = true

  if (authRedirecting) {
    return unauthorized
  }

  const { pathname, search, hash } = window.location
  const onLoginPage = pathname === '/login'
  if (!onLoginPage) {
    authRedirecting = true
    ElMessage.error(message)
    const redirect = encodeURIComponent(`${pathname}${search}${hash}`)
    window.location.replace(`/login?redirect=${redirect}`)
  }
  return unauthorized
}

http.interceptors.request.use((config) => {
  const token = getToken()
  if (token) {
    if (config.headers && typeof config.headers.set === 'function') {
      config.headers.set('token', token)
    } else {
      config.headers = { ...(config.headers || {}), token }
    }
  }
  return config
})

http.interceptors.response.use(
  (response) => {
    const body = response.data
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code === 1) {
        return body.data
      }
      const message = body.msg || '操作失败'
      if (!response.config?.silent) {
        ElMessage.error(message)
      }
      const businessError = new Error(message)
      businessError.business = true
      businessError.payload = body
      return Promise.reject(businessError)
    }
    return body
  },
  (error) => {
    if (axios.isCancel(error)) {
      return Promise.reject(error)
    }
    if (error?.response?.status === 401) {
      return Promise.reject(handleUnauthorized(error))
    }
    const message = resolveErrorMessage(error)
    if (!error.config?.silent) {
      ElMessage.error(message)
    }
    const normalized = new Error(message)
    normalized.network = true
    normalized.cause = error
    return Promise.reject(normalized)
  }
)

export default http
