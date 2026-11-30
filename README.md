# 云枢智学

在线学习、刷题训练与 AI 模拟面试平台。设计文档见 `docs/`，页面原型见 `prototype/`（只读参考）。

## 工程结构

```
云枢智学/
├── backend/       Spring Boot 3.5 模块化单体（Java 25）
├── portal-web/    学员端 Vue 3 SPA
├── admin-web/     管理端 Vue 3 SPA（部署在 /admin）
├── deploy/        Docker Compose（MySQL 8 + Redis 7 + MinIO）
├── scripts/sql/   数据库基线脚本 schema.sql
├── docs/          需求、设计文档与规范
└── prototype/     页面原型（不参与构建）
```

## 前置条件

- JDK 25、Maven 3.9+
- Node.js 20+、pnpm 9（`packageManager` 已声明 `pnpm@9.15.9`；若本机 corepack 不可用可用 `npx pnpm@9`）
- Docker Desktop（MySQL / Redis / MinIO）

## 启动

```bash
# 1. 基础设施
cd deploy
docker compose up -d --build
docker compose ps            # 三个服务 healthy，minio-init exited(0)

# 2. 后端（:8080）
cd ../backend
mvn spring-boot:run

# 3. 学员端（:5173）
cd ../portal-web
pnpm install && pnpm dev

# 4. 管理端（:5174 -> /admin/）
cd ../admin-web
pnpm install && pnpm dev
```

开发服务器已配置 `/api → 127.0.0.1:8080`、`/files → 127.0.0.1:9000` 代理。

管理端开发默认账号：`admin / Admin@123456`（后端 `APP_DEFAULT_PASSWORD` 控制，生产必须替换）。

> `pom.xml` 当前目标为 Java 25；本机仅 JDK 17 时，可使用
> `mvn -Djava.version=17 -Dmaven.compiler.release=17 spring-boot:run` 启动与构建。

## 验证

```bash
cd backend && mvn test                          # JWT 单元测试
curl http://127.0.0.1:8080/actuator/health     # 基础设施正常时应为 UP
cd portal-web && pnpm build                    # 类型检查 + 生产构建
cd admin-web  && pnpm build
```

## 当前阶段

基础工程已搭建：后端公共层、双端 JWT 与权限基础设施、MyBatis-Plus/Redis/MinIO/OpenAPI 配置；
两个前端的路由守卫、Pinia 登录态、axios 统一响应处理、布局与基础页面。

管理端已完成登录、刷新、登出、权限菜单过滤、系统管理四模块（用户管理、角色权限、操作日志、系统设置），
以及内容管理－学科管理（学科/阶段 CRUD、排序、启停）与 B站课程库（课程 CRUD、多学科关联、Excel 两段式导入/模板）；
学员端认证与其余内容/学员管理模块待后续开发。设计约束以
`docs/design/02.整体架构设计.md`、`docs/design/04.API接口设计.md` 与 `docs/rules/` 为准。
