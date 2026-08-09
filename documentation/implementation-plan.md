# RingFlow 前后端一体化落地计划

## 1. 计划结论

RingFlow 采用**一个 Git 仓库、三个责任轨、一个生产部署单元**：

- `RF-*` 总骨架轨：根仓、契约流水线、集成环境、单 JAR/OCI、晋级、恢复；
- `FE-*` 前端轨：React 工程、页面、交互、客户端状态和前端质量；
- `BE-*` 后端轨：Spring Boot、领域 Module、OpenAPI、数据库、Job 和安全；
- 生产只发布一个 `ringflow-app` image/JAR；前端没有独立生产容器；
- 前后端可以独立开发和测试，但必须通过 versioned OpenAPI/fixture 交接，并在同一 image digest 上验收。

详细任务边界分别见：[总骨架工作包](work-packages/foundation-work-packages.md)、[前端工作包](work-packages/frontend-work-packages.md)、[后端工作包](work-packages/backend-work-packages.md)。

## 2. 总骨架与分拆关系

```mermaid
flowchart TB
    R["一份 RingFlow Repository"]
    R --> F["frontend/ · FE-*\nReact source → frontend/dist"]
    R --> A["api/ · BE-002 owns schema\nFE-002 consumes generated client"]
    R --> B["backend/ · BE-*\nPlanning Engine + ringflow-app"]
    R --> I["deploy/ + scripts/ · RF-*\n集成、打包、晋级、恢复"]

    F --> P["RF-004 Package Gate"]
    A --> P
    B --> P
    I --> P
    P --> O["一个 ringflow-app OCI/JAR\nSPA + API + Jobs"]
    O --> E["PostgreSQL + Evidence Storage\n外置、独立备份"]
```

### 2.1 固定仓库结构

```text
ringflow/
├─ frontend/                 # FE-* 唯一代码边界；pnpm/Vite
├─ backend/                  # BE-* 唯一代码边界；Maven Reactor
│  ├─ ringflow-planning-engine/
│  └─ ringflow-app/
├─ api/                      # BE-002 owner；FE-002 consumer
│  ├─ openapi.yaml
│  └─ examples/
├─ deploy/                   # RF-* owner；Docker/Compose/Gateway samples
├─ scripts/                  # RF-* 根编排；不复制子工程逻辑
├─ docs/                     # 已批准 PRD/架构/交互基线
├─ documentation/            # 落地、工作包、测试和运行文档
└─ README.md                 # RF-001 owner；唯一开发入口
```

以下结构不允许出现：第二个前端根目录、第二份 OpenAPI、独立生产 frontend container、前端直接读取数据库、后端复制前端 route、根目录另建一套隐藏 pnpm/Maven 行为的 monorepo 工具。

### 2.2 构建与部署汇合点

```text
FE-001、FE-019: pnpm verify → frontend/dist
BE-001、BE-021: ./mvnw clean verify → ringflow-app
BE-002 + FE-002: OpenAPI producer/consumer gate
RF-004: frontend/dist + ringflow-app → one JAR/image
RF-005: 同一 image digest integration → UAT → production
RF-007: 同一 digest + migration + PG/Evidence backup → go-live
```

开发时允许 Vite dev server 代理 `/api`；integration、UAT 和 production 必须测试打包后的同源形态。`/api`、`/oauth`、`/actuator` 不得进入 SPA fallback。Node/pnpm 只存在于开发、CI 和镜像 build stage，不进入生产运行层。

## 3. Owner 边界

| 决策/产物 | 唯一 DRI | 必须 Review | 明确禁止 |
|---|---|---|---|
| 一级目录、根 README/verify | RF-001 | FE-001、BE-001 | RF Owner 修改子工程业务配置 |
| HTTP schema/wire enum/error | BE-002 | FE-002、对应 Domain Owner | 前端或 RF 轨新增平行 DTO |
| React build/dist | FE-001 | RF-004 | 后端维护第二套前端构建 |
| Maven Reactor/ringflow-app package | BE-001 | RF-004 | RF 轨改变 Module 依赖以便打包 |
| 领域状态与数据表 | 对应 `BE-*` | BE-002、消费 Module | 前端/RF 轨推导或直接写状态 |
| Route/Focus presentation | FE-004 | BE-018 | 后端返回前端路径；前端猜祖先 |
| Docker/Compose/晋级 | RF-004、RF-005、RF-006 | FE-001、BE-001、BE-021、IT | 分别晋级前端和后端版本 |
| 发布/恢复 | RF-007 | FE-019、BE-021、QA、IT | 用不同 SHA 报告拼发布证据 |

跨目录修改遵循 [工作包分派规则](work-packages/assignment-rules.md)；同一个 PR 可以包含原子装配所需的跨目录改动，但每个非 Owns 路径都必须有对应 Owner Review。

## 4. 规划容量与假设

当前没有团队名单、请假数据或最近三个 Sprint 的历史 velocity，因此以下是**排期基线，不是人员承诺**。收到真实 roster 后按同一公式重算，不静默压缩测试或缓冲。

| 轨道 | 基线人员 | 原始容量/2周 | 可承诺容量 | 预留 |
|---|---:|---:|---:|---:|
| Frontend | 2 名工程师 | 20 理想人日 | 16 人日 | 20% 缺陷/评审/联调 |
| Backend | 3 名工程师 | 30 理想人日 | 24 人日 | 20% 缺陷/评审/联调 |
| RF/Platform | 1 名 Tech Lead，约 60% 可用 | 6 人日 | 5 人日 | 约 17% 应急/架构评审 |
| QA | 1 名 QA | 10 人日 | 8 人日 | 20% 探索/回归缺陷 |

前端工作包合计 88 理想人日，后端合计 99 理想人日，RF 总骨架合计 26 理想人日。依赖链而非总人日决定 18 周主排期；增加同一层人手不能自动缩短 BE-008→011→012→013→017→018→019 的关键路径。

## 5. 开工 Gate A（最多 1 周，可与人员准备并行）

**Goal：** 所有进入 Sprint 0 的包达到 Ready，不以临时代码替代缺失决策。

| Gate | Owner | 必须产物 | 未通过影响 |
|---|---|---|---|
| A-01 技术版本 | Tech Lead/IT | Java、Maven、Node、pnpm、PG、浏览器和基础镜像批准 | RF-001、FE-001、BE-001 不 Ready |
| A-02 契约语义 | Product + BE-002 + FE-002 | ID、日期/金额、optional/null、enum Unknown、If-Match、Idempotency-Key、H-005 Focus fixture | RF-002、FE-004、FE-006 不 Ready |
| A-03 权限 | Product/Security/BE-005 | 七身份、职责分离、字段/附件/导出矩阵 | Session/业务 Feature 不 Ready |
| A-04 数据和模板 | Domain Owners | 数据字典、分类模板、日历、10k/50k、报价/设备/Evidence 样本 | BOM/Engine/Capacity Spike 不 Ready |
| A-05 环境 | IT/RF Owner | 飞书测试应用、PG、Evidence/Scanner、Secret、UAT 主机方案 | RF-003、BE-006、BE-010 不 Ready |
| A-06 Owner | Product/Engineering Manager | 每个 RF、FE、BE 包唯一 DRI 和 Reviewer | 包不得进入 In Progress |

Gate A 未完成项必须记录具体 Owner 和日期；不得用前端角色字符串、通用 JSON/Map、SQLite 或 Fake production Adapter绕过。

## 6. 迭代计划

每个 Sprint 为 2 周。表中人日均不超过第 4 节可承诺容量。工作包 `Accepted` 要求包内 mandatory scenarios 和已冻结 consumer contract 通过；允许前端先基于双方批准的 fixture 完成包验收。对应 Handoff 只有在真实 Producer 实现联调后才能 `Accepted`，`X-*` 必须在进入 Release Candidate 前通过，不能用 Mock 结果冒充端到端完成。

| Sprint | Sprint Goal | RF 总骨架（≤5d） | Backend（≤24d） | Frontend（≤16d） | QA/集成退出门禁 |
|---|---|---:|---:|---:|---|
| S0 | 建立可复现的三轨工程和唯一契约源 | RF-001、RF-002 = 5d | BE-001、BE-002、BE-003 = 13d | FE-001、FE-002、FE-005 = 12d | 根 verify；OpenAPI/Focus fixture-frozen；空库 migration；负向门禁有效 |
| S1 | 建立首个单镜像骨架和 IAM 后端基线 | RF-004 = 4d | BE-004→BE-005 = 10d | FE-004、FE-006 = 10d | 单 image 深链/API/assets smoke；50k 前端 Spike；IAM 七身份 domain tests |
| S2 | 登录项目壳与 BOM/Evidence 后端主干可运行 | RF-003 = 4d | BE-006、BE-007→BE-008、BE-010 = 18d | FE-003 = 5d | X-01；OAuth/Session；BOM 10k/50k query；Evidence guarded adapter |
| S3 | BOM/Evidence 前端与事实、Engine、供应产能后端汇合 | — | BE-011→BE-012、BE-014、BE-015、BE-016 = 24d | FE-008、FE-012、FE-018 = 15d | X-03；Planning golden fixtures；供应并发/Capacity Unknown；权限管理回归 |
| S4 | 设备、正式 Run、Import 和 Risk 后端形成计算闭环 | RF-005 = 4d | BE-009、BE-013→BE-017、BE-020 = 19d | FE-013、FE-014、FE-017 = 13d | X-05、X-08；设备影响；Risk contract；main digest 可晋级 UAT |
| S5 | BOM 编辑、专业计划审核与 Workbench/发布后端闭环 | RF-006 = 4d | BE-018→BE-019 = 10d | FE-009、FE-010→FE-011 = 14d | X-02、X-04、X-06；Focus/Workbench 对账；发布 contract Accepted |
| S6 | Dashboard、Risk Room、计划发布和后端加固完成 | — | BE-021 = 5d | FE-007、FE-015、FE-016 = 14d | X-07；X-01～X-08 业务全量；安全/性能/恢复候选报告；Feature Complete |
| S7 | 完整前端质量和发布候选回归 | — | 仅 P0/P1 修复，禁止新范围 | FE-019 = 5d | X-01～X-08 全量；角色、a11y、视觉、10k/50k、浏览器；Release Candidate |
| S8 | UAT、真实数据、恢复演练和 10 人上线 | RF-007 = 5d | UAT/上线缺陷预算 | UAT/上线缺陷预算 | 同一 digest 晋级；P0/P1=0；恢复达 RPO/RTO；业务/IT/安全签字 |

### 6.1 Sprint 内固定节奏

| 时间 | 动作 | 输出 |
|---|---|---|
| 前一 Sprint 最后 2 天 | Refinement | 下一 Sprint 包的 Depends、fixture、Owner、Estimate 全 Ready |
| Day 1 | Planning + Handoff freeze review | Sprint Goal、承诺包、Handoff version、风险 Owner |
| Day 2 前 | Producer 发布正反 fixture | Consumer 未拿到则移出承诺，不自造契约 |
| Day 3–7 | 分轨实现；每日 main 集成 | FE 与 BE 独立测试；main 产生唯一 integration baseline |
| Day 8 | Contract + integration freeze | 禁 breaking schema；只修验收缺陷 |
| Day 9 | mandatory scenarios、X 场景、UAT preview | 带 SHA/version 的证据 |
| Day 10 | Review/Retro/Accept | 只接受证据完整的包；未完成回 backlog 重排 |

同 Sprint 存在 `A→B` 时，箭头是硬顺序。例如 S1 的 BE-005 只能在 BE-004 提供 Audit/Outbox API 后进入状态写入；S2 的 BE-008 只能在 BE-007 冻结 Project/Build Interface 后开始；S4 必须先完成 BE-013，BE-017 才能消费正式 CalculationResult；S5 必须先完成 BE-018，BE-019 才能基于同一 Workbench/Run 发布。

## 7. 每个 Sprint 的单部署门禁

从 S1 开始，`main` 的 Sprint Review 只能使用 RF-004、RF-005 产生的单一 image，不允许分别展示“前端最新版 + 后端另一个分支”。每个候选必须满足：

1. `frontend/` frozen install、lint、typecheck、unit、contract 和 production build；
2. `backend/` compile、domain/module、Modulith、ArchUnit、Testcontainers 和 migration；
3. `api/` lint、breaking、fixtures 和 generated-client drift；
4. `frontend/dist` 被装入 `ringflow-app`，静态 hash 与 manifest 一致；
5. PostgreSQL 从空库迁移；应用 readiness 通过；Fake Adapter/profile 组合合法；
6. 打包态执行 login/deep-link/API/asset/ProblemDetails smoke；
7. 输出 image digest、Git SHA、OpenAPI SHA、migration 和 fixture version。

业务 Feature 可以由 feature flag 隐藏未完成入口，但 production code 中不得存在越权后门、假状态或只适用于 Demo 的角色切换。

## 8. 关键路径

```text
Gate A
→ RF-001 + BE-001 + FE-001
→ BE-002 + FE-002 + RF-002
→ BE-003 → BE-004 → BE-005 → BE-007
→ BE-008 → BE-011 → BE-012
→ BE-014 + BE-015 + BE-016 → BE-013
→ BE-017 → BE-018 → BE-019
→ FE-016 + BE-021
→ FE-019
→ RF-007
```

以下 Handoff 滑动会直接影响上线日期：H-001 HTTP、H-005 Focus、H-008 BOM、H-011 Facts、H-012 Engine、H-013 Run、H-017 Risk、H-018 Plan Publication、H-020 Release Evidence。

## 9. 风险与处置

| 风险 | 预警条件 | Owner | 处置 |
|---|---|---|---|
| 团队实际容量未知 | roster/请假/历史 velocity 未提供 | Engineering Manager | Sprint 0 前重算；保持 20% buffer，不压缩 QA |
| S3 Backend 达 24d 上限 | 任一包未在 Day 2 Ready | Backend Lead | BE-014 的非关键扩展或 BE-016 次要字段移出；不拆 BE-011→BE-012 关键验收 |
| OpenAPI 成为瓶颈 | Consumer 自建 DTO 或 fixture 超 2 天未批准 | BE-002 | 每日 contract office hour；breaking change 降回 Draft |
| 单镜像只在发布前验证 | main 连续 1 天没有可启动 digest | RF-004、RF-005 | 阻止 Feature merge，先恢复 package smoke |
| 大 BOM 不达标 | 10k p95/50k Spike 未达门禁 | FE-006 + BE-018 | S1 立即 ADR；不等 S7 再优化 |
| 飞书/Evidence 外部依赖 | 测试应用、Scanner 或存储不可用 | IT、BE-006、BE-010 | 使用契约一致 Fake 完成 integration；guarded live 未过则不得 UAT |
| 关键知识集中 | BE-012、BE-013、BE-005、RF-004 只有一人理解 | Tech Lead | 强制 Reviewer、pairing、ADR 和故障演练 |
| UAT 挤压上线 | S7 仍有 Feature 开发 | Product Owner | 冻结新范围；S8 只处理上线阻断和批准的 P2 |

## 10. 变更控制

- 人员变化：按容量公式重排包，不拆掉 Acceptance 或 20% buffer；
- 产品变化：先修改 PRD/AC，再修改 BE-002/OpenAPI、工作包和场景；
- 契约变化：按 [跨包交付矩阵](work-packages/integration-handoffs.md) 降级状态并通知所有 Consumer；
- Sprint 未完成：整个包回 backlog，不把测试/文档拆成“下个 Sprint 再补”；
- 部署变化：若要独立部署前端或 Worker，必须新 ADR；不得在当前计划中隐式演变；
- 上线范围：只有 Accepted 的 RF、FE、BE 包可进入 manifest，部分完成包由 feature flag 完整隔离。

## 11. 完成定义

计划完成不是“前端完成 + 后端完成”的加法，而是同时满足：

- RF-001～RF-007、FE-001～FE-019、BE-001～BE-021 全部 Accepted；
- H-001～H-020 全部 Accepted；
- X-01～X-08 在同一 release digest 上通过；
- P0/P1=0，P2 有 Owner、规避和批准日期；
- UAT 使用真实身份链和脱敏真实数据；
- PostgreSQL/Evidence 恢复演练成功；
- 已通过 UAT 的同一 image digest 晋级 production，完成业务、研发、采购、IT 和安全签字。
