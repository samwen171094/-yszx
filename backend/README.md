# backend · 云枢智学后端

Java 25 + Spring Boot 3.5 + Spring MVC + Spring Security + MyBatis-Plus + MySQL 8 + Redis 7 + MinIO。

## 目录

```
src/main/java/com/yunshu/zhixue/
├── YunshuZhixueApplication.java   启动类
├── common/                        统一响应、错误码、业务异常、常量、时间工具
├── config/                        MyBatis-Plus、Redis、异步线程池、OpenAPI
├── security/                      双端 JWT、令牌黑名单、权限注解与过滤器链
├── modules/                       业务模块（auth 管理端认证、system 后台账号/角色/权限）
└── support/storage/               对象存储抽象与 MinIO 实现
src/main/resources/
├── application.yml                公共配置
├── application-dev.yml            开发环境（与 deploy/compose 默认值一致）
├── application-prod.yml           生产环境（密钥全部来自环境变量）
├── mapper/                        MyBatis XML
├── prompts/                       AI 提示词模板
└── db/migration/                  实施期增量迁移脚本
```

## 运行

前置：MySQL 8 / Redis 7 / MinIO（`deploy/docker-compose.yml` 提供），或先仅启动应用验证接口。

```bash
# 1. 基础设施（Docker Desktop 需正常运行）
cd ../deploy && docker compose up -d --build

# 2. 启动后端（默认 dev profile，端口 8080）
mvn spring-boot:run

# 或打包运行
mvn -DskipTests package
java -jar target/yunshu-zhixue-backend.jar
```

> `pom.xml` 当前以 Java 25 为编译目标。若本机只有 JDK 17（当前开发环境即如此），
> 可临时覆盖构建参数：`mvn -Djava.version=17 -Dmaven.compiler.release=17 spring-boot:run`。

## 验证

| 地址 | 说明 |
|---|---|
| `GET /actuator/health` | 健康检查（基础设施未启动时返回 DOWN/503） |
| `GET /v3/api-docs` | OpenAPI 契约；`/v3/api-docs/portal`、`/v3/api-docs/admin` 分组 |
| `GET /swagger-ui.html` | Swagger UI |
| `/api/portal/v1/**` | 学员端接口区（学员 JWT，`aud=portal`） |
| `/api/admin/v1/**` | 管理端接口区（后台 JWT，`aud=admin`） |

未携带令牌访问受保护接口应返回 `401` + `{"code":10001,"message":"未认证或凭证失效"}`。

## 配置

- 开发默认值见 `application-dev.yml`，与 `deploy/docker-compose.yml` 一致。
- 生产必须通过环境变量注入数据库、Redis、MinIO 与 JWT 密钥，见 `application-prod.yml`。
- AI 能力层使用 OpenAI 兼容协议，`AI_BASE_URL / AI_MODEL / AI_API_KEY` 由环境变量注入，不落库。
- 部署期默认口令：`APP_DEFAULT_PASSWORD`（配置项 `app.default-password`，开发默认 `Admin@123456`）。
  用于内置管理员首次启动生成 BCrypt 哈希，以及用户管理「重置密码」的默认值；明文不入库。

## 已就绪 / 待接入

已就绪：统一响应与错误码、全局异常、参数校验错误、双端 JWT 签发/校验/黑名单、`@RequirePermission` 切面、
MyBatis-Plus 分页与时间填充、Redis 序列化、MinIO 上传抽象、OpenAPI、异步线程池；
管理端认证已完成：`POST /api/admin/v1/auth/login|refresh|logout`、`GET /api/admin/v1/auth/profile`，
登录失败 5 次锁定 5 分钟，登出后 access/refresh 立即失效，`AdminLoginUserLoader` 按请求装载角色与叶子权限码。

系统管理四模块已完成：用户管理（A-M01~A-M09）、角色权限（A-L01~A-L05）、操作日志（A-G01~A-G04，
含 `@OperationLog` 异步埋点、登录/登出显式埋点、CSV 导出与清空留痕）、系统设置（A-T01~A-T03）与图片上传（A-F01）。

内容管理－学科管理已完成：A-S01~A-S11（学科/阶段增删改、上下移、阶段启停、统计卡与删除保护）；
课程/路线/题目计数通过 course/route/question 模块的只读统计服务聚合，不跨模块直连 Mapper。

内容管理－B站课程库已完成：A-C01~A-C08（统计、筛选、CRUD、多学科关联、Excel 两段式导入预览/确认、
模板下载、路线引用删除保护）。Excel 使用 EasyExcel 3.3.4，并显式升级 `commons-io` 2.16.1 以匹配其
传递的 `commons-compress 1.26`。

> B 站封面 CDN（`*.hdslb.com`）会对 `Referer: localhost` 返回 403；前端 `<img>` 使用
> `referrerpolicy="no-referrer"` 加载，后端对封面 URL 统一把 `http://iN.hdslb.com/` 归一化为 `https://`。

待接入：学员端认证（`aud=portal`）、题库/面试题库/学习路线、学员管理等其余业务模块。

> 开发默认账号：`admin / Admin@123456`（由 `APP_DEFAULT_PASSWORD` 控制，生产必须替换）。
