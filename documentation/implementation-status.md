# RingFlow 落地状态

更新时间：2026-08-08

本文件记录代码事实，不替代工作包 Acceptance。`Implemented` 表示主干代码已经存在；只有 mandatory scenarios、真实依赖和交接证据全部通过后才可标记 `Accepted`。

## 已验证基线

| 范围 | 当前证据 |
|---|---|
| 根仓和契约 | `scripts/verify-contract` 通过；OpenAPI SHA 和 5 份 fixture 写入 `.artifacts/contract-manifest.json` |
| Frontend | format、lint、strict typecheck、12 tests、生成漂移、contract、production build 通过 |
| Backend | Java 25 Reactor、Modulith/ArchUnit、31 tests、Spring Boot executable JAR 通过 |
| 单部署物 | SPA 已装入同一 JAR；root/deep-link/hashed asset/API fallback/health smoke 通过 |
| Schema | V001–V005：schema、Audit/Outbox/Job、IAM、Project/Build/Calendar、BOM |
| Compose | local/integration Compose 静态解析通过；production+fake profile 有负向测试 |

最新 JAR 与迁移清单见 `.artifacts/release-manifest.json`。该目录是本地/CI 证据，不提交源码仓。

## 工作包状态

| 工作包 | 状态 | 尚未满足的 Acceptance |
|---|---|---|
| RF-001 | Implemented / verified | 新 checkout CI 首次运行证据 |
| RF-002 | Implemented / verified | 在真实 PR 上演示 breaking gate 阻断 |
| RF-003 | Implemented | Docker daemon 启动后执行 PostgreSQL 空库迁移、重启恢复 |
| RF-004 | Implemented / JAR verified | OCI build/run smoke（当前 Docker daemon 未启动） |
| FE-001/002 | Implemented / verified | 浏览器 E2E 归 FE-019 汇总 |
| FE-003 | In progress | 真实飞书 OAuth 回跳、七身份路由 E2E |
| FE-004 | Implemented core | 旧链接兼容与浏览器 back/forward E2E |
| FE-005 | In progress | Dialog/Drawer/a11y 和完整 Storybook 状态矩阵 |
| FE-006 | Implemented core | 50k production-browser p95 报告与键盘 E2E |
| BE-001/003 | Implemented / unit verified | Docker 启动后执行 Testcontainers migration profile |
| BE-002 | In progress | 扩展 BOM/Evidence/Risk/Plan/Import/Admin 全量 HTTP schema 和负向 fixture |
| BE-004 | Implemented core | PostgreSQL 并发租约、崩溃重领和 Outbox dispatcher 集成测试 |
| BE-005 | Implemented core | Session DB/API 集成、拒绝审计、Grant 到期即时失效测试 |
| BE-006 | Not started | 飞书 guarded-live OAuth 与目录同步 |
| BE-007 | Implemented core | HTTP contract、日历变更 Outbox 和 PostgreSQL 集成测试 |
| BE-008 | Implemented core | 完整 Draft CRUD、publish/diff、10k/50k cursor query 和 HTTP contract |
| BE-009～021 | Not started | 按一体化计划依赖顺序推进 |

## 当前环境限制

Docker CLI 和所需 image manifest 均可用，但 Docker daemon 未运行，因此没有伪造以下结论：

- PostgreSQL 18 Testcontainers migration 已执行；
- Compose integration 已启动；
- OCI image 已在本机运行。

daemon 可用后运行：

```bash
cd backend && ./mvnw -Pintegration clean verify
cd .. && ./scripts/integration-up
```
