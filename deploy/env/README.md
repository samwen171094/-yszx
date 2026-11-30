# 基础设施环境变量说明

`deploy/docker-compose.yml` 为 MySQL 8.0、Redis 7、MinIO 提供开箱即用的开发默认值。需要调整账号、口令或端口时：

```bash
cd deploy
cp env/.env.example env/.env
docker compose --env-file env/.env up -d --build
```

> `env/.env` 含明文口令，请勿提交到版本库；生产环境务必替换全部默认口令。

## 变量清单

| 变量 | 默认值 | 必填 | 说明 |
|---|---|---|---|
| `BIND_IP` | `127.0.0.1` | 否 | 宿主机端口绑定地址。默认仅本机可访问；需要局域网访问改为 `0.0.0.0`，生产环境须配合防火墙 |
| `MYSQL_ROOT_PASSWORD` | `yszx_root_dev_2026` | 是（生产） | MySQL root 口令，仅运维使用 |
| `MYSQL_DATABASE` | `yszx` | 是 | 业务库名，须与 `scripts/sql/schema.sql` 一致 |
| `MYSQL_USER` | `yszx` | 是 | 应用连接账号，由 MySQL 镜像自动创建并授权 `MYSQL_DATABASE` |
| `MYSQL_PASSWORD` | `yszx_mysql_dev_2026` | 是（生产） | 应用连接口令，后端数据源配置需保持一致 |
| `MYSQL_PORT` | `3306` | 否 | MySQL 宿主机映射端口 |
| `REDIS_PASSWORD` | `yszx_redis_dev_2026` | 是（生产） | Redis 访问口令，后端 Redis 配置需保持一致 |
| `REDIS_PORT` | `6379` | 否 | Redis 宿主机映射端口 |
| `MINIO_ROOT_USER` | `yszxadmin` | 是（生产） | MinIO 管理员账号，长度 ≥ 3 |
| `MINIO_ROOT_PASSWORD` | `yszx_minio_dev_2026` | 是（生产） | MinIO 管理员口令，长度 ≥ 8 |
| `MINIO_BUCKET` | `yszx` | 是 | 业务桶名，须与后端 S3 配置一致；直链格式 `/files/{bucket}/{yyyy/MM/dd}/{uuid}.{ext}` |
| `MINIO_API_PORT` | `9000` | 否 | S3 API 宿主机映射端口（后端上传、Nginx `/files` 代理使用） |
| `MINIO_CONSOLE_PORT` | `19001` | 否 | MinIO 管理控制台宿主机映射端口（本机 9001 被 `trantorAgent.exe` 占用，容器内仍为 9001） |

## MinIO 自建镜像说明

MinIO 官方镜像已于 2026 年 9 月从 Docker Hub 删除，Quay 也改为需登录。因此 `compose` 通过 `deploy/minio/Dockerfile` 自建镜像：

- 使用 MinIO 官方 GitHub Release 的 linux-amd64/arm64 静态二进制，构建时做 SHA256 校验；
- 固定版本 `RELEASE.2025-04-22T22-12-26Z`——最后一个保留完整管理控制台的社区版；
- 内置 `mc` 客户端，供 `minio-init` 建桶和设置匿名只读，无需额外拉取镜像；
- 首次构建需访问 GitHub Release（约 120MB），耗时取决于网络；后续构建命中缓存。

## 启动与验证

```bash
cd deploy
docker compose up -d --build  # 首次启动（构建 MinIO 镜像）
docker compose ps             # 三个服务应为 healthy；minio-init 为 exited (0)
```

| 服务 | 验证方式 |
|---|---|
| MySQL | `mysql -h127.0.0.1 -P${MYSQL_PORT:-3306} -u${MYSQL_USER:-yszx} -p` 后 `USE yszx; SHOW TABLES;` |
| Redis | `redis-cli -h 127.0.0.1 -p ${REDIS_PORT:-6379} -a <口令> ping` 返回 `PONG` |
| MinIO | 控制台 `http://localhost:19001` 登录；桶 `yszx` 已创建且为匿名只读 |

## 数据与重置

- 数据持久化在 Docker 命名卷：`yszx-mysql-data`、`yszx-redis-data`、`yszx-minio-data`。
- MySQL 初始化脚本 `../scripts/sql/schema.sql` **仅在数据卷为空时执行一次**。
- 需要重新初始化数据库时执行 `docker compose down -v`（会同时删除 Redis、MinIO 数据，请谨慎）。
