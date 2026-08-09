# RingFlow

RingFlow 是硬件研发与试产项目的 BOM 计划和风险编排系统。本仓库采用一份源码仓库、前后端分工程、单应用部署：

- `frontend/`：React SPA；
- `backend/`：Java 25 / Spring Boot 模块化单体；
- `api/`：OpenAPI HTTP 唯一事实源；
- `deploy/`：单 JAR/OCI、Compose 和网关配置；
- `documentation/`：落地规格、工作包、测试和运行文档。

## Toolchain

| Tool | Required |
|---|---|
| Node.js | 24.14.0 |
| pnpm | 10.34.5 |
| Java | 25 |
| Maven | 使用 `backend/mvnw`，固定 3.9.16 |
| PostgreSQL | 18 |

## Quick start

```bash
cp .env.example .env
cd frontend
../scripts/pnpmw install --frozen-lockfile
../scripts/pnpmw verify

cd ../backend
./mvnw clean verify
```

根验证入口：

```bash
./scripts/verify
```

生成包含 SPA 的唯一可部署 JAR：

```bash
./scripts/package-app
docker build -f deploy/Dockerfile --build-arg VCS_REF="$(git rev-parse HEAD)" -t ringflow-app:local .
```

JAR 位于 `backend/ringflow-app/target/`，版本证据位于 `.artifacts/release-manifest.json`。生产运行层只包含 Java 运行时和这个 JAR。

`scripts/pnpmw` 固定使用 pnpm 10.34.5，不要求机器预装全局 pnpm。契约门禁可单独运行：

```bash
./scripts/verify-contract
OPENAPI_BASE_REF=origin/main ./scripts/verify-contract
```

本地开发可以使用 Vite proxy；集成、UAT 和生产必须验证 `ringflow-app` 打包后的同源 SPA/API/Jobs。正式实现和派工顺序见 [一体化落地计划](documentation/implementation-plan.md)。

本地 PostgreSQL 与打包态集成环境：

```bash
./scripts/local-up
SPRING_PROFILES_ACTIVE=local ./backend/mvnw -f backend/pom.xml -pl ringflow-app -am spring-boot:run
./scripts/pnpmw --dir frontend dev

# 或构建并启动同源单应用集成环境
./scripts/integration-up
```

`local-down` 默认保留数据库卷，避免误删开发数据；需要清空卷时必须显式执行带 `--volumes` 的 Compose 清理并确认目标项目。

## Ownership

- 根目录、`scripts/`、`deploy/`：对应 `RF-*`；
- `frontend/`：对应 `FE-*`；
- `backend/` 和业务实现：对应 `BE-*`；
- `api/openapi.yaml`：`BE-002` 唯一 Owner，`FE-002` 只消费生成结果。

不得创建第二份 OpenAPI、第二个前端根工程或独立生产 frontend container。
