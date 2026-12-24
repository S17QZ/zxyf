# zxyf-frontend（前端）

ZXYF 人事管理平台前端，基于 **Vue 3 + Vite 7 + Element Plus 2.11 + Axios**，对接本项目的 `zxyf-management` 后端。页面包含登录、概览、员工管理、部门管理、班级管理、学员管理、数据统计和操作日志。

## 技术栈

| 分类 | 选型 |
| --- | --- |
| 框架 | Vue 3.5（`<script setup>`） |
| 构建 | Vite 7 |
| UI 组件 | Element Plus 2.11、`@element-plus/icons-vue` |
| 请求 | Axios 1.11（统一响应拦截、自动携带 `token`、401 跳转登录页） |
| 路由 | Vue Router 4（History 模式） |
| 样式 | 原生 CSS 设计令牌 + Scoped CSS |

## 目录结构

```text
zxyf-frontend/
├─ public/favicon.svg
├─ scripts/smoke.mjs          UI 冒烟测试（Edge + CDP）
├─ src/
│  ├─ api/                    Axios 实例与各模块接口封装
│  ├─ components/             通用组件（IosModal、IosConfirm、头像、图表等）
│  ├─ constants/              性别、职位、学科、学历等常量
│  ├─ layouts/AppLayout.vue   顶栏 + 底部悬浮 Dock + 内容区
│  ├─ router/                 路由定义与登录守卫
│  ├─ styles/index.css        设计令牌、毛玻璃样式与 Element Plus 覆写
│  ├─ utils/                  格式化、登录态、确认弹窗等工具
│  ├─ views/                  页面组件
│  ├─ App.vue
│  └─ main.js
├─ index.html
├─ package.json
├─ vite.config.js
└─ .gitignore
```

## 快速开始

### 环境要求

- Node.js 20.19+（Vite 7 要求，建议使用 22 LTS）
- 已启动的后端服务（默认 `http://127.0.0.1:8080`，启动与数据库初始化见[根 README](../README.md)）

### 安装与启动

```bash
npm install
npm run dev
```

浏览器访问 `http://127.0.0.1:5173`，使用演示账号登录（例如 `zhangwuji / 123456`）。

### 构建与预览

```bash
npm run build        # 生产构建，产物在 dist/
npm run preview      # 本地预览，默认 http://127.0.0.1:4173
```

### 环境变量

| 变量 | 默认值 | 用途 |
| --- | --- | --- |
| `VITE_BACKEND` | `http://127.0.0.1:8080` | 开发 / 预览服务器代理的后端地址（启动命令前设置进程环境变量） |
| `VITE_API_BASE` | 空（同源） | 生产构建时的后端根地址（构建期变量） |

PowerShell 设置示例：

```powershell
$env:VITE_BACKEND = "http://127.0.0.1:9090"
npm run dev

# 生产构建时指定后端根地址
$env:VITE_API_BASE = "https://api.example.com"
npm run build
```

> 若通过 `VITE_API_BASE` 将前端部署到与后端不同的域名，需要后端或网关允许跨域访问；同域部署时无需设置该变量。

## 页面与功能

- **登录（`/login`）**：用户名 + 密码，前端必填校验，后端错误展示在表单内；成功后跳转 `redirect` 指定的站内页面（仅允许站内路径），已登录访问登录页自动回到概览。
- **概览（`/`）**：健康状态与核心统计、职位分布与部门人员分布图表、最近更新员工、快捷入口。
- **员工管理（`/employees`）**：姓名/性别/入职日期条件分页，新增/编辑/删除、批量删除、头像上传与工作经历维护。
- **部门管理（`/departments`）**：部门卡片网格、成员统计、搜索/排序、新增/编辑/删除。
- **班级管理（`/classes`）**：名称/开班日期条件分页，新增/编辑/删除，班主任与学科选择，状态实时展示。
- **学员管理（`/students`）**：姓名/学历/班级条件分页，新增/编辑/批量删除，违纪处理。
- **数据统计（`/reports`）**：员工信息统计（性别、职位）与学员信息统计（学历、班级人数），支持 `?tab=employee|student` 深链。
- **操作日志（`/logs`）**：分页查看写操作日志，支持查看完整参数与返回值。
- **登录态**：登录成功后将 `{ token, user }` 保存到 `localStorage`（键 `zxyf_auth`）；请求头自动携带 `token`；HTTP 401 时清除登录态并跳转登录页。

## 开发代理

开发与预览模式通过 `vite.config.js` 配置的同源代理访问后端，浏览器无需处理 CORS：

| 前端路径 | 转发说明 |
| --- | --- |
| `/login` | 仅 `POST /login` 转发后端；直接访问或刷新 `/login` 时返回前端页面 |
| `/emps`、`/depts`、`/clazzs` | 转发后端同名接口 |
| `/students` | 页面文档请求返回前端路由，其余请求（XHR/axios）转发后端接口 |
| `/report`、`/log` | 接口前缀转发后端；直接访问 `/reports`、`/logs` 页面时返回前端路由 |
| `/upload`、`/files`、`/api` | 转发后端（上传、图片代理读取、健康检查） |

## 界面与交互

- 采用 iOS 风格设计令牌与 Element Plus 全局覆写：毛玻璃卡片、系统色、圆角、胶囊按钮、环境光斑背景。
- **登录页**：桌面端为渐变玻璃外壳 + 左侧品牌信息（标题与玻璃球并排）+ 右侧悬浮白色玻璃登录卡；`≤920px` 收敛为顶部渐变品牌条 + 表单，`≤420px` 进一步紧凑。
- **主导航**：顶部悬浮玻璃顶栏 + 底部居中悬浮 Dock（概览 / 员工管理 / 部门管理 / 班级管理 / 学员管理 / 数据统计 / 操作日志），数据统计通过 Popover 提供两个子入口。
- **弹窗**：所有表单与确认均使用统一的 `IosModal` / `IosConfirm` 居中窗口；小屏自动转为底部 Sheet。
- **响应式**：适配 1440px 桌面与 390px / 360px 移动端，无横向溢出；`prefers-reduced-motion` 下自动降级动效。

## 测试

```bash
# 生产构建
npm run build

# UI 冒烟测试（需后端 8080 + 前端 5173 已启动，本机安装 Microsoft Edge）
npm run smoke
```

`scripts/smoke.mjs` 通过 Edge DevTools Protocol 驱动无头浏览器走主要流程：登录失败/成功、Dock 导航、员工/部门/班级/学员 CRUD 与确认框、学员违纪、数据统计、操作日志、退出登录等。测试会写入以“冒烟”为前缀的临时数据并在结束时清理，请勿在生产数据库上运行。

可用环境变量：`EDGE_PATH`（Edge 可执行文件路径）、`BASE_URL`（默认 `http://127.0.0.1:5173`）、`CDP_PORT`、`PROFILE_DIR`、`SMOKE_USERNAME` / `SMOKE_PASSWORD`。

## 常见问题

- **提示无法连接后端服务**：确认后端已在 `127.0.0.1:8080` 启动；`/api/health` 同样需要登录令牌。
- **头像上传失败**：后端需启用并正确配置 OSS（见[后端 README](../zxyf-management/README.md)）；未配置时不影响其他字段保存。
- **刷新 `/login` 返回 JSON**：`/login` 代理只转发 POST，GET 请求返回前端页面；修改 `vite.config.js` 后需重启开发服务器。
- **接口返回 401 并回到登录页**：令牌默认 12 小时过期，重新登录即可。
- **Windows 下构建报 `esbuild ... Access is denied`**：将临时目录指向可写目录后重试，例如：

  ```powershell
  $env:TEMP = "$PWD\.tmp"; $env:TMP = $env:TEMP
  npm run build
  ```
