# zxyf-management（后端）

ZXYF 人事管理平台后端服务，基于 Java 17、Spring Boot 3.3.6、MyBatis-Plus 3.5.9 与 MySQL 8.0，提供登录鉴权、部门、员工及工作经历、班级、学员、数据统计、操作日志和文件上传等 REST 接口。

## 技术栈

- Spring Boot 3.3.6（Web、Validation、AOP）
- MyBatis-Plus 3.5.9（Spring Boot 3 Starter、分页插件 jsqlparser 模块）
- MySQL 8.0（`mysql-connector-j`）
- Spring Security Crypto（仅使用 `BCryptPasswordEncoder`，未引入完整 Spring Security）
- JWT 登录令牌（HS256）
- 阿里云 OSS SDK 3.17.4（文件上传，可选）
- Lombok、JUnit 5、Spring Boot Test + MockMvc

## 目录结构

```text
zxyf-management/
├─ config/
│  ├─ application-local.example.yml   本地私有配置示例（随项目提供）
│  └─ application-local.yml           本地私有配置（.gitignore 忽略，需自行创建）
├─ docs/                              各模块接口文档
├─ sql/
│  ├─ 01_schema.sql                   数据库与全部业务表（幂等）
│  └─ 02_seed_demo_data.sql           演示数据（幂等）
├─ src/main/java/com/zxyf/management/
│  ├─ annotation/                     @Log 操作日志注解
│  ├─ aspect/                         操作日志切面
│  ├─ common/                         统一响应、异常处理
│  ├─ config/                         鉴权、MyBatis-Plus、OSS 等配置
│  ├─ controller/                     REST 控制器
│  ├─ dto/ entity/ mapper/           请求模型、实体、Mapper
│  ├─ security/                       JWT 与登录拦截器
│  ├─ service/ impl/                  业务接口与实现
│  └─ vo/                             响应模型
├─ src/main/resources/
│  └─ application.yml                 应用配置（不含密钥）
├─ src/test/java/                     集成测试与单元测试
└─ pom.xml
```

## 环境要求

- JDK 17
- Maven 3.9+
- MySQL 8.0（默认 `127.0.0.1:3306`，数据库 `zxyf`）

## 快速开始

### 1. 初始化数据库

Linux / macOS：

```bash
mysql -h 127.0.0.1 -u root -p < sql/01_schema.sql
mysql -h 127.0.0.1 -u root -p zxyf < sql/02_seed_demo_data.sql
```

Windows PowerShell 不支持 `<` 输入重定向，可通过 `cmd /c` 执行：

```powershell
cmd /c "mysql -h 127.0.0.1 -u root -p < sql\01_schema.sql"
cmd /c "mysql -h 127.0.0.1 -u root -p zxyf < sql\02_seed_demo_data.sql"
```

- `01_schema.sql` 使用 `CREATE TABLE IF NOT EXISTS`，可重复执行，不会删除已有数据。
- `02_seed_demo_data.sql` 使用 `INSERT IGNORE`，可重复执行；包含 15 个部门、15 名员工（初始密码均为 `123456`）、17 段工作经历、3 个班级、8 名学员。
- 表结构：`department`、`emp`、`emp_work_experience`、`clazz`、`student`、`operate_log`。表之间未建立物理外键，关联完整性由业务层校验。

### 2. 配置

默认配置位于 `src/main/resources/application.yml`，只包含可公开的开发默认值。需要覆盖配置时，按以下任一方式提供：

- 环境变量；
- 复制 `config/application-local.example.yml` 为 `config/application-local.yml` 并填写实际值（该文件已被 `.gitignore` 忽略）。

```bash
cp config/application-local.example.yml config/application-local.yml
```

`application.yml` 通过 `spring.config.import` 同时兼容从本目录或项目根目录启动，两处 `application-local.yml` 均为可选，缺失时应用仍可启动。

| 配置项 / 环境变量 | 默认值 | 说明 |
| --- | --- | --- |
| `DB_PASSWORD` | `123456` | MySQL 密码 |
| `JWT_SECRET` | 仅本地开发的默认值 | JWT 签名密钥，生产环境必须设置为随机长字符串（建议 ≥ 32 字节） |
| `JWT_EXPIRE_SECONDS` | `43200` | JWT 有效期（秒） |
| `INITIAL_PASSWORD` | `123456` | 新增员工未填写密码时的初始密码 |
| `OSS_ENABLED` | `false` | 是否启用 OSS 上传 |
| `OSS_ENDPOINT` | `oss-cn-beijing.aliyuncs.com` | OSS Endpoint |
| `OSS_ACCESS_KEY_ID` | 空 | OSS AccessKey ID |
| `OSS_ACCESS_KEY_SECRET` | 空 | OSS AccessKey Secret |
| `OSS_BUCKET_NAME` | `example-bucket`（占位） | OSS Bucket 名称 |
| `OSS_KEY_PREFIX` | `zxyf/emp/` | 上传对象 Key 前缀 |
| `OSS_ACCESS_MODE` | `proxy` | `proxy`：后端 `/files/**` 代理读取；`direct`：返回 OSS 公共读直链 |
| `OSS_PROXY_BASE_URL` | 空 | 代理模式下的对外基地址，留空返回相对路径 |
| `OSS_PUBLIC_BASE_URL` | 空 | OSS 公共访问域名，留空按 bucket + endpoint 推导 |

其他默认限制：上传文件最大 2MB，请求总大小最大 3MB，仅支持 PNG/JPG/JPEG。未启用或未完整配置 OSS 时，应用可正常启动，上传接口返回明确的未配置提示。

### 3. 启动

```bash
# 开发模式
mvn spring-boot:run

# 或打包后运行（产物在 target/）
mvn clean package
java -jar target/zxyf-management-0.0.1-SNAPSHOT.jar
```

- 服务默认监听 `http://127.0.0.1:8080`。
- Windows 下可在项目根目录执行 `scripts\dev-backend.cmd`，脚本会检查 Maven 和 8080 端口占用。
- 项目根目录的 `.vscode/launch.json` 提供了后端启动配置（先编译再启动）。

## 鉴权说明

- 登录接口：`POST /login`，请求体 `{"username":"zhangwuji","password":"123456"}`，成功返回 `{id, username, name, token}`。
- 除 `/login`、`/error` 与图片读取接口 `/files/**` 外，所有接口都需要携带请求头 `token`（登录返回的 JWT）。
- 未携带、签名无效或过期时返回 HTTP 401；响应体为 `{"code":0,"msg":"...","data":null}`。
- 令牌为 HS256 签名，载荷 `{id, username, exp}`，默认有效期 12 小时。
- 密码使用 BCrypt 哈希存储；演示数据中的员工密码均为 `123456`。新增/修改员工可传入 `password`（6–20 位），接口响应始终不返回密码。

## 接口概览

统一响应格式：`{"code": 1|0, "msg": "...", "data": ...}`，`code=1` 表示成功，`code=0` 表示失败。

| 模块 | 接口 | 说明 |
| --- | --- | --- |
| 登录 | `POST /login` | 员工登录并获取 JWT |
| 部门 | `GET/POST/PUT/DELETE /depts` | 部门列表、详情、新增、修改、删除 |
| 员工 | `GET /emps`、`GET /emps/{id}`、`GET /emps/list`、`POST/PUT/DELETE /emps` | 员工条件分页、详情、全部列表、增删改与批量删除（含工作经历） |
| 班级 | `GET /clazzs`、`GET /clazzs/{id}`、`GET /clazzs/list`、`POST/PUT/DELETE /clazzs` | 班级条件分页、详情、列表、增删改；状态按当天日期实时计算 |
| 学员 | `GET /students`、`GET /students/{id}`、`POST/PUT /students`、`DELETE /students/{ids}`、`PUT /students/violation/{id}/{score}` | 学员条件分页、增删改、批量删除与违纪处理 |
| 数据统计 | `GET /report/empGenderData`、`GET /report/empJobData`、`GET /report/studentDegreeData`、`GET /report/studentCountData` | 员工性别/职位、学员学历/班级人数统计 |
| 操作日志 | `GET /log/page` | 操作日志分页查询 |
| 文件 | `POST /upload`、`GET /files/**` | 上传图片、代理读取图片 |
| 健康检查 | `GET /api/health` | 服务、数据库与各表数量状态（需登录） |

完整请求参数、响应示例与错误码见 `docs/` 下的接口文档：

- [登录接口文档](docs/登录接口文档.md)
- [部门管理接口文档](docs/部门管理接口文档.md)
- [员工管理接口文档](docs/员工管理接口文档.md)
- [班级管理接口文档](docs/班级管理接口文档.md)
- [学员管理接口文档](docs/学员管理接口文档.md)
- [数据统计与操作日志接口文档](docs/数据统计与操作日志接口文档.md)
- [文件上传接口文档](docs/文件上传接口文档.md)

## 操作日志与数据安全

- 写操作（部门、员工、班级、学员的新增/修改/删除及学员违纪处理）通过 `@Log` 注解与 AOP 切面记录到 `operate_log`；查询、登录、上传、统计不记录。
- 操作日志中的密码字段会被排除/脱敏；参数与返回值入库前截断到 2000 字符。
- 日志写入失败只记录警告，不影响主业务响应。
- 演示数据中的密码哈希对应初始密码 `123456`；生产环境请修改账号密码并更换 JWT 密钥。
- `application-local.yml`、环境变量中的 OSS 凭证与数据库密码不应提交到项目。

## 测试

```bash
mvn test
```

测试基于 JUnit 5、Spring Boot Test 与 MockMvc，集成测试使用真实 MySQL `zxyf` 库并通过 `@Transactional` 回滚。覆盖范围包括：登录与鉴权、部门/员工/班级/学员 CRUD 与校验、数据统计、操作日志与异常降级、文件上传与代理、OSS 配置校验、健康检查。

测试依赖已初始化的本地数据库，请先执行前面的 SQL 初始化步骤。

## 常见问题

- **`mvn spring-boot:run` 报 `NoPluginFoundForPrefixException`**：请在 `zxyf-management` 目录执行，或使用 `mvn -f zxyf-management/pom.xml spring-boot:run`。
- **8080 端口被占用**：先停止占用进程，或执行 `scripts\dev-backend.cmd` 查看端口提示。
- **数据库连接失败**：确认 MySQL 8.0 正在运行、`zxyf` 库已创建，并检查 `DB_PASSWORD`。
- **上传返回未配置提示**：检查 `OSS_ENABLED=true` 以及 AccessKey、Bucket 等配置是否完整。
- **不要用 `javac` 单文件编译启动类**：项目依赖与 Lombok 注解处理需由 Maven 完成。
