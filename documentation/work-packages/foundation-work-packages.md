# RingFlow 总骨架工作包

`RF-*` 负责“一份仓库、一个集成基线、一个部署单元”。它们不拥有前端业务页面、后端领域状态或 OpenAPI 业务语义；这些仍由 `FE-*`、`BE-*` Owner 负责。每个 `RF-*` 遵循 [分派规则](assignment-rules.md)，只能有一个 DRI。

## RF-001 仓库总骨架与根入口

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Platform Tech Lead / 2 天 |
| Depends on | Gate A 技术版本和目录决策 |
| Can parallel with | FE-001、BE-001 |
| Owns | 根 `README.md`、`.editorconfig`、根 ignore、`scripts/verify` 编排和一级目录边界 |
| Consumes | `frontend/` 与 `backend/` 的原生命令 |
| Must not change | pnpm/Maven 子工程配置、业务代码、API、migration |

**Contract：** 根目录固定为 `frontend/`、`backend/`、`api/`、`deploy/`、`docs/`、`documentation/`、`scripts/`；不引入跨语言 monorepo 框架；根脚本只顺序调用 `pnpm` 和 `./mvnw` 并保留原退出码。

**Acceptance：** 新 checkout 能从根 README 找到 10 分钟启动路径；目录 Owner 可识别；缺少子工程时给可操作错误；不得生成第二份 lockfile、pom 或 API schema。

## RF-002 契约流水线总接缝

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Build/API Integrator / 3 天 |
| Depends on | RF-001、BE-002 fixture-frozen、FE-002 生成命令 |
| Can parallel with | BE-002、FE-002 的实现后半段 |
| Owns | 根 contract CI 编排、artifact version manifest、producer/consumer 验证顺序 |
| Consumes | `api/openapi.yaml`、examples、生成客户端和两边 contract tests |
| Must not change | OpenAPI 字段/状态/错误语义、生成器模板 |

**Contract：** BE-002 lint/breaking/fixture check 成功后才运行 FE-002 generate/drift/consumer tests；产物记录 OpenAPI SHA；失败不得自动改写后提交。

**Acceptance：** 修改 schema 未生成客户端、删除已发布字段、正反 fixture 不匹配三种情况均使根 CI 失败并指向 Owner。

## RF-003 Local/Integration 一键环境

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Platform Engineer / 4 天 |
| Depends on | RF-001、BE-003、BE-004 的运行接口 |
| Can parallel with | FE-003、BE-005、BE-006 |
| Owns | `deploy/compose/local`、integration bootstrap、`.env.example`、测试卷和清理说明 |
| Consumes | Backend profile、FakeFeishu/Scanner ports、PostgreSQL migration |
| Must not change | production Secret、授权规则、业务 fixture 语义 |

**Contract：** local 可用 Vite proxy；integration 必须使用 PostgreSQL、打包 SPA 和同源 Cookie；Evidence 使用隔离临时卷；Fake Adapter 只能在 local/integration。

**Acceptance：** 一条受评审命令启动/停止；空库自动迁移；重启后 Job 可恢复；production profile 配 Fake Adapter 时启动失败。

## RF-004 单 JAR/OCI 打包与同源路由

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Release Build Engineer / 4 天 |
| Depends on | FE-001、BE-001、RF-002 |
| Can parallel with | 已达到 Ready 的 FE 业务包和 BE 业务包 |
| Owns | `deploy/Dockerfile`、受控静态资源装配、镜像 smoke test、产物 manifest |
| Consumes | `frontend/dist`、`backend/ringflow-app` package 输出 |
| Must not change | Vite 业务构建、Spring 领域模块、API 路由语义 |

**Contract：** 多阶段构建先执行前端，再将 hash 静态资源装入 `ringflow-app`；最终镜像只含 JRE/JAR，不含 Node/pnpm/source map；`/api`、`/oauth`、`/actuator` 不走 SPA fallback，其余合法前端深链返回 `index.html`。

**Acceptance：** 唯一发布物为带 manifest 的 `ringflow-app` OCI image/JAR；同一域名完成深链、API、OAuth 和 assets smoke；不存在独立前端生产容器。

## RF-005 CI、环境晋级与版本组合

| 字段 | 内容 |
|---|---|
| DRI / Estimate | CI/CD Engineer / 4 天 |
| Depends on | RF-002、RF-003、RF-004 |
| Can parallel with | FE-007～FE-018、BE-013～BE-020 |
| Owns | 根 CI workflow、缓存边界、image/JAR provenance、integration→UAT→production 晋级 |
| Consumes | 前后端 verify、migration、SBOM、镜像和测试报告 |
| Must not change | 子工程门禁语义、环境 Secret、测试结论 |

**Contract：** PR 分别执行受影响轨和 contract gate；main 总是构建一个不可变 image digest；UAT/production 晋级同一 digest，不重新编译；报告绑定前后端 SHA、OpenAPI、migration、fixture 版本。

**Acceptance：** 任一前后端门禁失败不产出发布候选；能从 digest 追溯源码和报告；不同 SHA 的证据不能拼成一次发布。

## RF-006 单应用运行拓扑与可观测接缝

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Platform/Operations Engineer / 4 天 |
| Depends on | RF-003、RF-004、BE-004 |
| Can parallel with | BE-017～BE-020、FE-007～FE-018 |
| Owns | `deploy/compose/uat`、网关样例、线程/连接配额接缝、日志/指标采集和环境 Runbook |
| Consumes | App health/readiness、Job metrics、配置目录、企业网关/Secret Store |
| Must not change | 领域 Job 语义、SLO 结论、生产凭证 |

**Contract：** 单 `ringflow-app` 进程承载 SPA/API/Jobs，但 HTTP、Job、扫描使用独立线程池和连接配额；PostgreSQL/Evidence 外置；只由网关暴露业务入口；management endpoint 不公开。

**Acceptance：** kill/restart 后租约 Job 可恢复；API 压力不饿死 Job，Job 压力不耗尽 HTTP 连接；correlation 可贯穿 HTTP→Audit→Outbox→Job。

## RF-007 发布、恢复与回滚总包

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Release Manager / 5 天 |
| Depends on | RF-005、RF-006、FE-019、BE-021 |
| Can parallel with | UAT 缺陷修复；不能与 production 发布并行 |
| Owns | 发布清单、版本 manifest、备份/恢复/回滚编排、签字与上线记录 |
| Consumes | 单一 image digest、Flyway 路径、Evidence/PG 备份、X-01～X-08 证据 |
| Must not change | 已签收业务范围、migration 历史、测试报告 |

**Contract：** 发布前备份并验证；migration forward-only；应用回滚必须与 schema 兼容矩阵一致；恢复同时覆盖 PostgreSQL 和 Evidence；上线只晋级已通过 UAT 的 digest。

**Acceptance：** 新主机恢复后 Published/Evidence hash/Calculation/Audit 引用一致；演练记录 RPO/RTO；P0/P1=0 且所有签字齐全后才能 production。

## RF 依赖链

```text
RF-001 → RF-002 → RF-004 → RF-005 → RF-007
   └──→ RF-003 ──→ RF-006 ─────────→ RF-007
```

RF-004 是“源码分工程、部署成一个”的硬汇合点；RF-005 之后禁止分别晋级前端和后端版本。
