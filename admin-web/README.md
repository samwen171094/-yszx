# admin-web · 管理端

Vue 3 + TypeScript + Vite + Pinia + Vue Router + Element Plus + ECharts。

## 开发

```bash
pnpm install
pnpm dev          # http://localhost:5174/admin/
```

开发服务器代理：

- `/api` → `http://127.0.0.1:8080`（后端）
- `/files` → `http://127.0.0.1:9000`（MinIO，自动去掉 `/files` 前缀）

## 构建

```bash
pnpm build        # 类型检查 + 产物输出到 dist/（Nginx 挂载到 /admin）
```

## 接口类型

```bash
pnpm gen:types    # 从 /v3/api-docs/admin 生成 src/types/generated/api.d.ts
```

## 页面与路由

| 分组 | 页面 | 路由 |
|---|---|---|
| 概览 | 数据看板 | `/dashboard` |
| 内容管理 | 学科管理 | `/content/subjects` |
| 内容管理 | B站课程库 | `/content/courses` |
| 内容管理 | 题库管理 | `/content/questions` |
| 内容管理 | 面试题库管理 | `/content/interview-bank` |
| 内容管理 | 学习路线 | `/content/routes` |
| 学员管理 | 学员管理 | `/students` |
| 系统管理 | 用户管理 | `/system/users` |
| 系统管理 | 角色管理 | `/system/roles` |
| 系统管理 | 操作日志 | `/system/logs` |
| 系统管理 | 系统设置 | `/system/settings` |

## 布局结构

- `layouts/AdminLayout.vue`：侧边栏（分组菜单、折叠、返回前台）+ 顶栏（折叠按钮、面包屑、通知、用户菜单）+ 内容区。
- `config/menu.ts`：菜单分组配置；已按登录返回的权限码过滤（角色管理仅超管可见）。
- `components/PageContainer.vue`：统一页头 + 内容卡片，页面可通过 `actions` 插槽放操作按钮。
- `components/PagePlaceholder.vue`：空页面占位，业务页面开发时替换。

## 已实现页面

- 数据看板：统计卡与图表占位骨架。
- 内容管理－学科管理：统计卡、学科卡片、学科/阶段增删改、上下移排序、阶段启用/停用、删除保护。
- 内容管理－B站课程库：统计卡、筛选、课程增删改、多学科关联、Excel 两段式导入（模板下载、预览、确认、行级错误）、删除保护。
- 系统管理：用户管理（增删改、批量启用/禁用/删除、重置密码、详情与最近操作）、角色管理（角色卡片、新增/删除、权限树全量保存）、操作日志（筛选、详情、CSV 导出、清空留痕）、系统设置（基本信息保存/重置、Logo 与默认头像上传）。
- 内容管理其余页面（题库/面试题库/学习路线）、学员管理：仍为占位页面。

## 登录与权限

- 登录：`POST /auth/login`，成功后保存双令牌并调用 `GET /auth/profile` 回填角色与权限码。
- 开发默认账号：`admin / Admin@123456`（后端 `APP_DEFAULT_PASSWORD` 控制，生产必须替换）。
- 登出：二次确认后调用 `POST /auth/logout`，清理本地 token 并返回登录页。
- 刷新页面时路由守卫会重新调用 `/auth/profile`，菜单按权限码过滤，`v-permission` 控制按钮可见性。
- `VITE_AUTH_ENABLED` 默认为 `true`；仅开发期需要免登录预览时可临时改为 `false`（生产固定 `true`）。
