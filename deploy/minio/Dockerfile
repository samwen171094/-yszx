# =============================================================================
# 云枢智学 · MinIO 自建镜像
# -----------------------------------------------------------------------------
# 背景：MinIO 官方镜像已于 2026-09 从 Docker Hub 删除，Quay 也改为需登录。
#       本镜像直接使用 MinIO 官方 GitHub Release 的静态二进制构建，
#       启动命令、环境变量、S3 API、9001 控制台与原官方镜像保持一致。
#
# 版本选择：
#   RELEASE.2025-04-22T22-12-26Z 是最后一个保留完整管理控制台的社区版；
#   其后的版本移除了大部分管理功能，仅剩对象浏览器。
#   mc 使用 RELEASE.2025-08-13T08-35-41Z（最后一个带二进制附件的版本）。
#
# 说明：构建时需访问 GitHub Release 下载二进制，并做 SHA256 校验。
#       支持 linux/amd64 与 linux/arm64。
# =============================================================================

FROM alpine:3.20

ARG TARGETARCH=amd64

ARG MINIO_VERSION=RELEASE.2025-04-22T22-12-26Z
ARG MC_VERSION=RELEASE.2025-08-13T08-35-41Z

# MinIO 官方 Release 的 SHA256（按架构区分）
ARG MINIO_SHA_AMD64=53e2a2cb16c5366ea6fbbc479c19ddb4c6a0948273e752f740fb1fbf27bb817c
ARG MINIO_SHA_ARM64=6c2f3142c94240206123177f4ba1e360daa5d1e0a4962e90757ef4f92c3ab57c
# mc 官方 Release 的 SHA256（按架构区分）
ARG MC_SHA_AMD64=01f866e9c5f9b87c2b09116fa5d7c06695b106242d829a8bb32990c00312e891
ARG MC_SHA_ARM64=14c8c9616cfce4636add161304353244e8de383b2e2752c0e9dad01d4c27c12c

RUN set -eux; \
    apk add --no-cache ca-certificates curl tzdata; \
    case "${TARGETARCH:-amd64}" in \
      amd64) \
        MINIO_ARCH=amd64; MINIO_SHA="${MINIO_SHA_AMD64}"; \
        MC_ARCH=amd64; MC_SHA="${MC_SHA_AMD64}"; \
        ;; \
      arm64) \
        MINIO_ARCH=arm64; MINIO_SHA="${MINIO_SHA_ARM64}"; \
        MC_ARCH=arm64; MC_SHA="${MC_SHA_ARM64}"; \
        ;; \
      *) echo "unsupported architecture: ${TARGETARCH}" >&2; exit 1 ;; \
    esac; \
    curl -fsSL --retry 3 --retry-delay 2 --connect-timeout 20 \
      "https://github.com/minio/minio/releases/download/${MINIO_VERSION}/minio.linux-${MINIO_ARCH}.${MINIO_VERSION}" \
      -o /usr/local/bin/minio; \
    echo "${MINIO_SHA}  /usr/local/bin/minio" | sha256sum -c -; \
    curl -fsSL --retry 3 --retry-delay 2 --connect-timeout 20 \
      "https://github.com/minio/mc/releases/download/${MC_VERSION}/mc.linux-${MC_ARCH}.${MC_VERSION}" \
      -o /usr/local/bin/mc; \
    echo "${MC_SHA}  /usr/local/bin/mc" | sha256sum -c -; \
    chmod +x /usr/local/bin/minio /usr/local/bin/mc; \
    addgroup -S -g 1000 minio; \
    adduser -S -D -u 1000 -G minio -h /home/minio minio; \
    mkdir -p /data /home/minio/.mc; \
    chown -R minio:minio /data /home/minio

LABEL org.opencontainers.image.title="MinIO (self-built)" \
      org.opencontainers.image.description="MinIO object storage built from official GitHub release binaries" \
      org.opencontainers.image.version="${MINIO_VERSION}" \
      org.opencontainers.image.source="https://github.com/minio/minio"

ENV MC_CONFIG_DIR=/tmp/.mc \
    HOME=/tmp

VOLUME ["/data"]
EXPOSE 9000 9001
STOPSIGNAL SIGTERM
USER minio

ENTRYPOINT ["/usr/local/bin/minio"]
CMD ["server", "/data", "--console-address", ":9001"]
