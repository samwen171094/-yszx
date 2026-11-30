# portal-web · 学员端

Vue 3 + TypeScript + Vite + Pinia + Vue Router + Element Plus + ECharts。

## 开发

```bash
pnpm install
pnpm dev          # http://localhost:5173
```

开发服务器代理：

- `/api` → `http://127.0.0.1:8080`（后端）
- `/files` → `http://127.0.0.1:9000`（MinIO，自动去掉 `/files` 前缀）

## 构建

```bash
pnpm build        # 类型检查 + 产物输出到 dist/
```

## 接口类型

后端契约（springdoc）启动后执行：

```bash
pnpm gen:types    # 生成 src/types/generated/api.d.ts
```

生成物不手工修改、不入库。

## 当前范围

基础工程：路由与登录守卫、Pinia 登录态、axios 统一响应/错误处理、布局、首页、登录页与模块占位页。
账号认证与各业务页面在对应模块开发阶段接入。
