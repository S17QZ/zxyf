import { fileURLToPath, URL } from 'node:url'
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 后端默认运行在 127.0.0.1:8080，可通过环境变量 VITE_BACKEND 覆盖
const backend = process.env.VITE_BACKEND || 'http://127.0.0.1:8080'

// 浏览器地址栏直接访问 / 刷新页面（文档请求）时交回前端路由处理
const isDocumentRequest = (req) =>
  req.method === 'GET' &&
  ((req.headers.accept || '').includes('text/html') ||
    req.headers['sec-fetch-dest'] === 'document')

// 开发与预览统一走同源代理，浏览器无需处理跨域
const proxy = {
  // 仅 POST /login 转发后端；浏览器直接访问或刷新 /login（GET）时按前端路由返回登录页
  '/login': {
    target: backend,
    changeOrigin: true,
    bypass: (req) => (req.method === 'POST' ? undefined : '/index.html')
  },
  '/emps': { target: backend, changeOrigin: true },
  '/depts': { target: backend, changeOrigin: true },
  '/clazzs': { target: backend, changeOrigin: true },
  // 前端页面 /students 与接口 GET /students 同路径：
  // 浏览器直接访问 /students（Accept: text/html）返回前端页面，XHR / axios 请求转发后端
  '/students': {
    target: backend,
    changeOrigin: true,
    bypass: (req) => (isDocumentRequest(req) ? '/index.html' : undefined)
  },
  // 接口前缀 /report、/log 与前端页面 /reports、/logs 重叠：
  // 直接访问 /reports、/logs 时返回前端页面，其余请求转发后端（如 /report/empGenderData、/log/page）
  '/report': {
    target: backend,
    changeOrigin: true,
    bypass: (req) =>
      req.method === 'GET' && /^\/reports(?:[?#]|$)/.test(req.url || '') ? '/index.html' : undefined
  },
  '/log': {
    target: backend,
    changeOrigin: true,
    bypass: (req) =>
      req.method === 'GET' && /^\/logs(?:[?#]|$)/.test(req.url || '') ? '/index.html' : undefined
  },
  '/upload': { target: backend, changeOrigin: true },
  // 图片访问代理：Bucket 私有读时上传接口返回 /files/{key}，由后端从 OSS 读取后输出
  '/files': { target: backend, changeOrigin: true },
  '/api': { target: backend, changeOrigin: true }
}

// 忽略编辑器/工具产生的临时文件与本地目录，避免 Windows 下文件被占用时 watcher 报 EBUSY
const isIgnoredPath = (filePath) => {
  const normalized = String(filePath).replace(/\\/g, '/')
  return (
    /(?:^|\/)(?:\.tmp|\.git|node_modules|dist|screenshots)(?:\/|$)/.test(normalized) ||
    /\.tmpdir(?:\/|$)/.test(normalized) ||
    /\.tmp$/.test(normalized)
  )
}

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  server: {
    host: '127.0.0.1',
    port: 5173,
    proxy,
    watch: {
      ignored: isIgnoredPath
    }
  },
  preview: {
    host: '127.0.0.1',
    port: 4173,
    proxy
  },
  build: {
    chunkSizeWarningLimit: 1500
  }
})
