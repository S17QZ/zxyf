# ZXYF 人事管理平台

一个前后端分离的人事管理后台示例项目，提供员工档案与工作经历、部门架构、班级与学员、数据统计和操作日志审计等能力。界面采用 iOS 风格设计（毛玻璃质感、底部悬浮 Dock、居中模态窗口）。

> 本项目为学习与演示用途，项目中的员工、部门、班级、学员数据均为虚构的演示数据。

## 功能特性

- **登录与鉴权**：员工账号登录，JWT（HS256）令牌鉴权，密码使用 BCrypt 哈希存储
- **概览**：员工总数、部门数量、平均薪资、职位分布、部门人员分布、最近更新员工
- **员工管理**：条件分页、增删改查、批量删除、工作经历维护、头像上传
- **部门管理**：卡片网格展示、成员统计、增删改查
- **班级管理**：条件分页、开班/结课日期、班主任与学科、状态按日期实时计算
- **学员管理**：条件分页、增删改查、批量删除、违纪处理
- **数据统计**：员工性别/职位统计、学员学历/班级人数统计
- **操作日志**：基于 Spring AOP 记录写操作，支持分页与详情查看
- **文件上传**：阿里云 OSS 头像上传；支持后端代理读取私有 Bucket 中的图片
- **界面与响应式**：适配桌面与移动端

## 界面预览

桌面端（1440×1000）：

| 登录页 | 概览 |
| --- | --- |
| ![登录页](docs/screenshots/desktop-login.png) | ![概览](docs/screenshots/desktop-dashboard.png) |
| **员工管理** | **部门管理** |
| ![员工管理](docs/screenshots/desktop-employees.png) | ![部门管理](docs/screenshots/desktop-departments.png) |
| **班级管理** | **学员管理** |
| ![班级管理](docs/screenshots/desktop-classes.png) | ![学员管理](docs/screenshots/desktop-students.png) |
| **数据统计 · 员工信息** | **数据统计 · 学员信息** |
| ![员工信息统计](docs/screenshots/desktop-reports-employee.png) | ![学员信息统计](docs/screenshots/desktop-reports-student.png) |

移动端（390×844）：

| 登录页 | 概览 |
| --- | --- |
| ![移动端登录页](docs/screenshots/mobile-login.png) | ![移动端概览](docs/screenshots/mobile-dashboard.png) |

## 技术栈

| 模块 | 技术 |
| --- | --- |
| 后端 | Java 17、Spring Boot 3.3.6、MyBatis-Plus 3.5.9、MySQL 8.0、Spring AOP、Spring Security Crypto（BCrypt）、阿里云 OSS SDK |
| 前端 | Vue 3.5、Vite 7、Element Plus 2.11、Axios、Vue Router 4 |
| 构建与测试 | Maven 3.9+、npm、JUnit 5（Spring Boot Test + MockMvc） |

## 项目结构

```text
.
├─ .editorconfig
├─ .gitignore
├─ .vscode/                   VS Code 后端启动配置（可选）
├─ docs/screenshots/          界面截图
├─ README.md
├─ scripts/                   Windows 便捷脚本（.cmd）
├─ zxyf-management/           后端工程（Spring Boot）
│  ├─ config/                 本地私有配置示例（真实配置不入库）
│  ├─ docs/                   接口文档
│  ├─ sql/                    数据库初始化脚本
│  ├─ src/main/java/...       业务代码
│  ├─ src/main/resources/     application.yml
│  ├─ src/test/java/...       集成测试
│  └─ pom.xml
└─ zxyf-frontend/             前端工程（Vue 3 + Vite）
   ├─ public/
   ├─ scripts/smoke.mjs       UI 冒烟测试
   ├─ src/                    页面、组件、API、样式
   ├─ index.html
   ├─ package.json
   └─ vite.config.js
```

## 快速开始

### 环境要求

- JDK 17
- Maven 3.9+
- Node.js 20.19+（Vite 7 要求，建议使用 22 LTS）
- MySQL 8.0

### 1. 初始化数据库

数据库脚本位于 `zxyf-management/sql/`：

- `01_schema.sql`：创建 `zxyf` 数据库及全部业务表（幂等，不会删除已有数据）
- `02_seed_demo_data.sql`：导入演示数据（15 个部门、15 名员工、17 段工作经历、3 个班级、8 名学员）

Linux / macOS：

```bash
mysql -h 127.0.0.1 -u root -p < zxyf-management/sql/01_schema.sql
mysql -h 127.0.0.1 -u root -p zxyf < zxyf-management/sql/02_seed_demo_data.sql
```

Windows PowerShell 不支持 `<` 输入重定向，可通过 `cmd /c` 执行：

```powershell
cmd /c "mysql -h 127.0.0.1 -u root -p < zxyf-management\sql\01_schema.sql"
cmd /c "mysql -h 127.0.0.1 -u root -p zxyf < zxyf-management\sql\02_seed_demo_data.sql"
```

默认数据库名为 `zxyf`、端口为 `3306`。如修改数据库名，请同步调整两份 SQL 脚本及 `application.yml` 的数据源配置。

### 2. 配置

- 数据库默认连接：`127.0.0.1:3306/zxyf`，用户名 `root`，密码 `${DB_PASSWORD:123456}`。生产环境请通过 `DB_PASSWORD` 环境变量覆盖。
- **OSS（头像上传）为可选项**。未配置时应用仍可正常启动，仅上传接口会返回未配置提示。需要上传功能时，复制示例文件并填写实际值：

  ```bash
  cp zxyf-management/config/application-local.example.yml zxyf-management/config/application-local.yml
  ```

  `application-local.yml` 已加入 `.gitignore`，不会被提交。
- `JWT_SECRET` 在生产环境**必须**设置为随机长字符串；`application.yml` 中的默认值仅用于本地开发。

完整环境变量说明见 [zxyf-management/README.md](zxyf-management/README.md)。

### 3. 启动后端

```bash
cd zxyf-management
mvn spring-boot:run
```

后端默认监听 `http://127.0.0.1:8080`。Windows 下也可以在项目根目录执行 `scripts\dev-backend.cmd`；VS Code 用户可直接使用项目中的 `.vscode` 启动配置。

### 4. 启动前端

```bash
cd zxyf-frontend
npm install
npm run dev
```

浏览器访问 `http://127.0.0.1:5173`，使用演示账号登录（例如 `zhangwuji / 123456`，所有演示员工的初始密码均为 `123456`）。Windows 下也可以在项目根目录执行 `scripts\dev-frontend.cmd`。

前端开发服务器通过 Vite 代理访问后端，无需额外配置 CORS。若后端不在默认地址，可通过 `VITE_BACKEND` 覆盖代理目标。

### 5. 构建

```bash
# 后端（产物在 target/）
cd zxyf-management
mvn clean package

# 前端（产物在 dist/）
cd zxyf-frontend
npm run build
```

## 配置说明

| 环境变量 / 配置项 | 默认值 | 说明 |
| --- | --- | --- |
| `DB_PASSWORD` | `123456` | MySQL 密码（`spring.datasource.password`） |
| `JWT_SECRET` | 开发用默认值 | JWT 签名密钥，生产环境必须覆盖 |
| `JWT_EXPIRE_SECONDS` | `43200` | 令牌有效期（秒） |
| `INITIAL_PASSWORD` | `123456` | 新增员工未填写密码时使用的初始密码 |
| `OSS_ENABLED` | `false` | 是否启用阿里云 OSS 头像上传 |
| `OSS_ENDPOINT` | `oss-cn-beijing.aliyuncs.com` | OSS 地域 Endpoint |
| `OSS_ACCESS_KEY_ID` / `OSS_ACCESS_KEY_SECRET` | 空 | OSS 访问凭证，仅通过环境变量或本地私有配置提供 |
| `OSS_BUCKET_NAME` | `example-bucket`（占位） | OSS Bucket 名称 |
| `OSS_KEY_PREFIX` | `zxyf/emp/` | 上传对象 Key 前缀 |
| `OSS_ACCESS_MODE` | `proxy` | `proxy`：由后端 `/files/**` 代理读取；`direct`：返回 OSS 公共读直链 |
| `OSS_PROXY_BASE_URL` | 空 | 代理模式下的对外基地址，留空返回相对路径 |
| `OSS_PUBLIC_BASE_URL` | 空 | OSS 公共访问域名，默认按 bucket + endpoint 推导 |
| `VITE_BACKEND` | `http://127.0.0.1:8080` | 前端开发/预览代理的后端地址 |
| `VITE_API_BASE` | 同源 | 前端生产构建时的后端根地址 |

上传限制：单个文件最大 2MB，仅支持 PNG / JPG / JPEG；请求总大小最大 3MB。

## 测试

```bash
# 后端集成测试（需要本机 MySQL 已初始化，测试使用事务回滚）
cd zxyf-management
mvn test

# 前端 UI 冒烟测试
# 前置：后端 8080、前端 5173 已启动，本机已安装 Microsoft Edge
cd zxyf-frontend
npm run smoke
```

说明：

- 后端测试基于 Spring Boot Test、MockMvc 与真实 MySQL 数据库，依赖 `zxyf` 库中的演示数据。
- `npm run smoke` 会真实操作界面，写入以“冒烟”为前缀的测试数据并在结束后清理；请勿在生产数据库上执行。
- Windows 下可使用 `scripts\smoke-test.cmd` 运行前端冒烟测试。

## 接口文档

- [登录接口文档](zxyf-management/docs/登录接口文档.md)
- [部门管理接口文档](zxyf-management/docs/部门管理接口文档.md)
- [员工管理接口文档](zxyf-management/docs/员工管理接口文档.md)
- [班级管理接口文档](zxyf-management/docs/班级管理接口文档.md)
- [学员管理接口文档](zxyf-management/docs/学员管理接口文档.md)
- [数据统计与操作日志接口文档](zxyf-management/docs/数据统计与操作日志接口文档.md)
- [文件上传接口文档](zxyf-management/docs/文件上传接口文档.md)

## 开发与安全约定

- 所有接口（除 `/login`、`/error` 及供 `<img>` 直接访问的 `/files/**` 外）都需要在请求头中携带登录返回的 `token`。
- 请勿提交 `application-local.yml`、`.env` 等本地私有配置；项目中不包含任何真实密钥。
- 生产部署前请修改数据库默认密码、JWT 默认密钥与演示账号密码，并通过网关/反向代理统一提供前端与后端服务。
- 代码风格约定见 `.editorconfig`。提交前建议执行后端 `mvn test` 与前端 `npm run build`。
