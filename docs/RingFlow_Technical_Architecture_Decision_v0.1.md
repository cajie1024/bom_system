# RingFlow 技术架构与选型决策稿

**版本：** v0.1  
**日期：** 2026-08-07  
**状态：** 技术评审候选  
**需求基线：** PRD v1.5、交互规范 v1.9、HTML Demo v15  
**适用范围：** RingFlow 一期开发、测试、部署和后续系统集成

> **归档提示：** 本文是早期选型输入，不再作为开发执行基线。工程结构、Maven、DDD/Module、身份权限、事务、日志、枚举、前端架构和扩展方式以 `RingFlow_Development_Solution_Design_v1.1.md` 及其前后端子设计为准；10 人部署容量与备份仍参考部署修订 v0.2。

> 本文确认的是一期可落地的技术基线，不等于冻结所有依赖的小版本。框架采用当前稳定大版本，具体 patch 版本在项目脚手架创建时锁定，并通过依赖升级流程维护。

## 0. 结论先行

### 0.1 推荐方案

RingFlow 一期推荐采用：

- **前端：** React 19.2 + TypeScript + Vite 8 + React Router 7 + TanStack Query + Ant Design 6 + TanStack Table 8 / Virtual；
- **后端：** Java 25 LTS + Spring Boot 4.1 + Spring Modulith 2.1 + Spring Security + jOOQ + Flyway；
- **数据：** PostgreSQL 18，业务主表、版本快照、任务队列、读模型和审计元数据统一落库；
- **接口：** 同域部署的 REST API，使用 OpenAPI 3.1.2 作为前后端契约并生成 TypeScript 客户端；
- **架构形态：** 前后端分离、**模块化单体**、轻量 CQRS、事务性事件/Outbox、独立后台 Worker；
- **文件：** S3 兼容对象存储，文件先进入隔离区，校验、病毒扫描和哈希通过后才能成为有效 Evidence；
- **身份：** 飞书 OAuth 2.0 服务端回调 + HttpOnly 会话；`tenant_key + user_id` 为成员主键，`open_id` 仅作当前应用登录映射；
- **部署：** 容器化部署；已有 Kubernetes 平台则复用，没有则不为一期单独引入 Kubernetes。

### 0.2 核心架构判断

1. RingFlow 的复杂度主要来自**版本、状态机、权限、计算可复现性和跨对象追溯**，不是流量规模。
2. 一期不拆微服务。拆分会提前引入分布式事务、事件一致性、链路排障和多服务发布成本，却没有独立团队或独立伸缩的收益。
3. 计划计算应设计成一个**纯计算的深模块**；读取输入、创建任务、持久化结果和发送通知放在模块外部。
4. 前端不复制角色判断和计划规则。服务端返回可见字段、允许动作和解释，前端只负责呈现与交互。
5. PostgreSQL 足以承载一期 BOM 树、版本快照、权限、读模型和作业队列；暂不引入图数据库、Elasticsearch、Kafka。
6. Demo v15 是交互与能力基线，不是可继续堆叠的生产代码。正式项目应重新搭建工程，但必须保持能力清单和交互回归。

### 0.3 暂不采用

| 方案 | 一期结论 | 原因 |
|---|---|---|
| Next.js 全栈 | 不作为默认方案 | 内部登录后 SPA 无 SEO/首屏静态化诉求；已有独立领域后端时再引入 Node 服务层会增加职责重叠 |
| NestJS 全 TypeScript 后端 | 作为备选 | 全栈团队交付快，但领域状态机、长期企业集成和复杂事务需要更严格的工程约束 |
| 微服务 + Kafka | 不采用 | 当前没有独立伸缩、团队自治或强隔离的现实需求 |
| GraphQL | 不采用 | 页面投影固定，REST + OpenAPI 更便于权限审计、缓存、导出和故障定位 |
| MongoDB / 图数据库 | 不采用 | 核心对象关系、版本和审计需要强约束；BOM 树可由 PostgreSQL 递归查询与路径索引处理 |
| Elasticsearch | 不采用 | 一期搜索规模可由 PostgreSQL 全文/模糊索引满足；达到实测瓶颈后再引入 |
| 浏览器保存 JWT | 不采用 | 增加令牌泄露和撤销难度；同域企业应用优先使用服务端会话与安全 Cookie |

## 1. 选型依据与假设

### 1.1 已确认的业务约束

来自 PRD v1.5 的架构驱动因素：

- 单项目至少支持 10,000 个 BOM occurrence 的树形浏览和筛选；
- 计划以 Project + BOM Version + Build + occurrence + supply route 为原子粒度；
- Forecast、Draft、Pending、Published、Superseded 状态分离，已发布基线不可变；
- 计划倒排绑定 BOM、日历、规则和专业事实版本，结果必须可复现；
- 研发、采购、项目经理、平台管理员、普通职员和 Leader 存在对象/字段/动作级权限；
- 精确价格必须在服务端投影阶段剔除，不能先返回浏览器再隐藏；
- Evidence 需要版本、哈希、有效状态、敏感等级、上传/下载审计和审批关联；
- Excel 导入需要预检、错误下载、人工确认和幂等重试；
- 飞书身份、通讯录状态、项目成员关系和项目角色相互独立；
- PLM、ERP、SRM、QMS、EAM 是外部权威源，RingFlow 保存版本化事实和来源追溯；
- 重算是后台任务，风险关闭依赖最新事实重新计算，而不是按钮直接关闭。

### 1.2 待业务/IT 确认的容量假设

以下只是技术估算基线，不写回产品口径：

| 项目 | 一期假设 | 需要确认 |
|---|---:|---|
| 企业成员 | 50–500 人 | 飞书通讯录授权范围 |
| 同时在线 | 20–100 人 | 是否跨工厂/跨时区 |
| 单项目 BOM occurrence | 10,000 常态，50,000 压测上限 | 真实最大项目样本 |
| 活跃项目 | 20–200 | 历史数据保留年限 |
| 单文件 | 默认 20 MB，设备/质量附件可单独放宽 | 企业网关和安全要求 |
| 可用性 | 工作日核心时段，建议月可用性 99.9% | 是否要求 7×24 |
| 灾备 | 建议 RPO ≤ 15 分钟，RTO ≤ 4 小时 | IT 的正式等级 |

容量假设变化不会立即导致微服务化；先通过索引、读模型、后台 Worker 横向扩展和数据库容量提升解决。

## 2. 方案比较

评分为 1–5，5 为最适合。团队技术栈尚未确认，因此“团队匹配”暂按中性评分。

| 维度 | 权重 | A：React SPA + Java 模块化单体 | B：Next.js + NestJS | C：React + Java 微服务 |
|---|---:|---:|---:|---:|
| 复杂领域与事务一致性 | 25% | 5 | 3 | 4 |
| 一期交付速度 | 20% | 4 | 5 | 2 |
| 企业系统集成 | 15% | 5 | 3 | 5 |
| 权限、审计和可追溯 | 15% | 5 | 4 | 4 |
| 运维复杂度 | 10% | 4 | 4 | 1 |
| 前端交互与大表格 | 10% | 5 | 5 | 5 |
| 团队学习与招聘 | 5% | 4 | 4 | 2 |
| **加权结果** | 100% | **4.70** | **3.95** | **3.45** |

**选择 A。** 如果正式团队 80% 以上是成熟 TypeScript 全栈开发、没有 Java 交付和运维能力，可把 B 提升为候选，但必须先完成计划引擎、并发发布、字段级脱敏和 Excel 大文件四个技术验证。

## 3. 总体架构

```mermaid
flowchart LR
    U["浏览器 · React SPA"] --> GW["同域网关 / Nginx"]
    GW --> API["RingFlow API · Spring Boot"]
    API --> MOD["业务模块化单体"]
    MOD --> PG[("PostgreSQL 18")]
    MOD --> OBJ["S3 兼容对象存储"]
    MOD --> OUT["事务事件 / Outbox"]
    WK["Calculation & Import Worker"] --> PG
    WK --> OBJ
    OUT --> WK
    API --> FS["飞书 OAuth / 通讯录"]
    WK --> EXT["PLM / ERP / SRM / QMS · 后续适配"]
    API --> OT["OpenTelemetry Collector"]
    WK --> OT
```

### 3.1 部署单元

一期保留三个可独立扩展的部署单元，但共享同一代码库和业务模型：

1. `ringflow-web`：编译后的静态前端；
2. `ringflow-api`：同步查询、命令、授权、OAuth 回调和上传凭证；
3. `ringflow-worker`：重算、导入预检、投影刷新、病毒扫描回调和通知。

API 与 Worker 可以由同一个 Spring Boot 工程使用不同 profile 启动。这样保留运维简单性，同时避免长任务占满在线请求线程。

### 3.2 仓库建议

采用 monorepo，便于接口契约、Demo 回归用例和部署文件同步评审：

```text
ringflow/
  apps/
    web/
    server/
  contracts/
    openapi/
  database/
    migrations/
  e2e/
  deploy/
  docs/
    adr/
```

前端和后端仍独立构建；monorepo 不代表把后端逻辑写进前端工程。

## 4. 前端架构决策

### 4.1 技术基线

| 层次 | 选择 | 说明 |
|---|---|---|
| UI 框架 | React 19.2 + TypeScript | 当前稳定 React 主版本；适合复杂交互和组件生态 |
| 构建 | Vite 8.x | 内部 SPA 无 SSR 需求；构建边界简单 |
| 路由 | React Router 7 | URL 恢复 Project、Build、BOM、material、risk、equipment 和工作模式 |
| 服务端状态 | TanStack Query | 统一缓存、失效、后台刷新、mutation 状态和错误恢复 |
| 组件基线 | Ant Design 6 + RingFlow tokens | 使用成熟表单、对话框和无障碍能力，但不直接套默认视觉 |
| BOM 表格 | TanStack Table 8 + TanStack Virtual | 表头、树、列、筛选和虚拟滚动可控；v9 当前仍为 beta，不进生产 |
| 表单 | React Hook Form + Zod | 复杂物料/料号/设备表单；服务端仍做最终校验 |
| 测试 | Vitest + Testing Library + Playwright | 单元、组件和跨浏览器业务闭环 |

### 4.2 为什么选择 SPA，而不是 Next.js

- 页面全部在企业登录后，SEO 无价值；
- 用户界面高度依赖当前项目、角色、选中对象和实时事实；
- 服务端已需要独立的领域模型、后台 Worker、文件处理和系统集成；
- SSR/Server Components 会增加两套数据获取与缓存语义，但不能替代领域后端；
- Vite SPA 可由网关与 API 同域部署，仍能使用安全 Cookie，并不存在必须暴露 JWT 的问题。

如果未来出现外部供应商门户、公开报告或首屏网络极慢等明确场景，再为这些页面单独评估 SSR，不迁移整个业务工作台。

### 4.3 前端模块边界

```text
src/
  app/                 # 路由、会话、全局错误边界、QueryClient
  pages/               # 页面装配，不写业务规则
  features/
    dashboard/
    bom-planning/
    bom-structure/
    capacity/
    equipment/
    risk-room/
    evidence/
    access-admin/
  entities/            # 生成的 API 类型与轻量展示模型
  shared/
    api/                # OpenAPI 生成客户端、错误映射
    ui/                 # RingFlow 组件、tokens、图标
    routing/            # URL 上下文编解码
    permissions/        # 只消费后端 capability，不自行推导权限
```

约束：

- 页面按业务能力组织，不建立 `pm-pages`、`rd-pages`、`proc-pages` 三套重复页面；
- 角色只改变 capability、字段可见性和动作，不改变主页面结构；
- 服务端状态不得复制进通用全局 Store；TanStack Query 管远端事实，URL 管可恢复上下文，本地 state 管抽屉、选中和未保存草稿；
- 暂不引入 Redux。只有出现跨多个 feature、无法由 URL/Query 表达的复杂客户端状态后再评估；
- 所有操作图标来自单一 SVG 图标集，禁止字符问号、空心箭头和 Emoji 充当正式图标；
- Ant Design 只作为组件底座，视觉必须锁定 RingFlow token、密度、表格行高和状态语义，不能因升级组件库改写 v15 已确认的信息层级。

### 4.4 大 BOM 前端策略

1. 服务端执行搜索、组合筛选、排序和权限过滤；前端不一次接收全项目所有字段。
2. 树节点使用按层/按子树加载，保留稳定 `occurrenceId` 和 `path`。
3. 行与必要列使用虚拟化；固定行高为默认，展开详情使用独立检查器而不是无限增高表格行。
4. 选择、展开、筛选和滚动定位基于稳定 ID，不依赖数组下标。
5. 页面跳转通过路由携带对象 ID，加载后精确展开祖先并滚动到目标物料。
6. 价格等无权限字段不出现在 API payload、缓存、埋点或前端错误信息中。

## 5. 后端架构决策

### 5.1 技术基线

| 层次 | 选择 | 说明 |
|---|---|---|
| 运行时 | Java 25 LTS | 2026 年新项目优先最新 LTS；若企业镜像只认证 Java 21，可降到 21，不改变架构 |
| 应用框架 | Spring Boot 4.1 | 当前稳定线，兼容 Java 17–26 |
| 模块约束 | Spring Modulith 2.1 | 验证模块无环依赖、只通过公开 API 访问，并支持可靠应用事件 |
| 安全 | Spring Security | 飞书 OAuth 客户端适配、会话、CSRF 和服务端授权 |
| SQL | jOOQ 3.20.x | 显式 SQL、复杂投影、递归查询和编译期字段检查 |
| 迁移 | Flyway | 版本化迁移、校验和与环境一致性 |
| 数据库 | PostgreSQL 18.x | 当前受支持稳定主版本；生产持续升级到该主版本最新 minor |
| 构建 | Maven 3.9.x | 企业 Java 团队普遍可维护；由 Spring Boot BOM 统一依赖 |
| 接口 | REST + OpenAPI 3.1.2 | 契约生成客户端，避免手写重复 DTO |
| 可观测 | OpenTelemetry | Trace、Metric、Log 使用统一 trace/correlation ID |

### 5.2 模块化单体，而不是分层大泥球

代码按业务模块划分，每个模块内部可以有 `api`、`application`、`domain`、`infrastructure`，模块间不得直接访问对方数据表或 internal package。

| 深模块 | 对外 Interface | 内部 Implementation |
|---|---|---|
| Identity & Access | 登录映射、成员同步、`authorize`、`effectiveCapabilities`、会话失效 | 飞书标识映射、项目成员、角色、临时授权、字段/附件策略、权限快照 |
| BOM Versioning | 创建草稿、导入、应用版本化 command、校验、比较、提交、发布 | occurrence 树、物料主数据、料号规则、草稿并发、不可变版本 |
| Professional Facts | 提交事实、完成申请、Leader 审核、查询有效事实 | 研发/采购事实、LT、承诺、来源、有效期、审批状态 |
| Planning Engine | `calculate(PlanningInputSnapshot)` | 模板实例化、业务日历、依赖图、倒排、关键路径、缺失输入；纯计算无 I/O |
| Calculation Orchestration | 请求重算、查询任务、取消、获取结果 | 输入快照、去重、作业状态、局部影响范围、结果持久化 |
| Capacity | 校核物料/Build 产能并返回解释 | 需求、资源、良率、预留、共享资源、Unknown 规则 |
| Equipment | 设备节点 command、物料关联、验收与豁免 | 六阶段状态机、LT、前置依赖、业务记录、物料反向影响 |
| Risk | 评估、人工上报、确认、行动、接受、关闭建议 | 四轴状态、规则版本、内部/供应商双轨、影响链、最新重算门禁 |
| Evidence | 创建上传票据、激活版本、提交审核、下载授权、撤销 | 存储键、哈希、扫描、版本、敏感级别、对象绑定 |
| Plan Publication | 创建计划草稿、提交确认、确认/退回、发布 | 五态计划、差异、受影响角色、发布门禁和旧基线保留 |
| Workbench Query | 驾驶舱、BOM 四模式、Risk Room、设备视角投影 | 共享读模型、权限投影、统计口径和精确上下文定位 |
| Audit | 追加审计、查询授权事件 | 不可修改事件、操作者/角色/权限版本、前后值摘要 |
| Integration | 导入批次、来源确认、外部回写状态 | Excel/CSV 适配、未来 PLM/ERP/SRM 连接器 |

这组 Interface 是主要测试面。页面或 Controller 不得绕过 command 直接更新 Repository。

### 5.3 真实 Seam 与 Adapter

只在存在真实替换需求时引入端口：

| Port | 生产 Adapter | 测试/替代 Adapter | 结论 |
|---|---|---|---|
| `EnterpriseIdentityPort` | 飞书 OAuth/通讯录 | Fake Feishu adapter | 真实 seam |
| `ObjectStoragePort` | S3 兼容存储 | Testcontainers/本地对象存储 adapter | 真实 seam |
| `MalwareScanPort` | 企业安全扫描或 ClamAV | Deterministic test adapter | 真实 seam |
| `NotificationPort` | 飞书消息 | No-op/recording adapter | 真实 seam |
| `ExternalMasterDataPort` | 未来 PLM/ERP | 文件导入不是同一个运行时 adapter | 等正式集成排期后再抽取，避免空接口 |

### 5.4 API 约束

- 查询使用资源式 GET；状态转换使用明确 command endpoint，例如 `POST /plan-versions/{id}:publish`；
- 所有修改草稿的请求带 `If-Match`/版本号，冲突返回 409 和最新差异入口；
- 导入、重算、发布和外部回调使用 `Idempotency-Key`；
- 错误统一使用 Problem Details，并返回稳定 error code、correlation ID 和可修复字段；
- 列表使用 cursor pagination；树查询支持 `parentId`、`ancestorPath` 和精确 `focusOccurrenceId`；
- capability 随页面投影返回，后端仍在 command 再次鉴权；
- OpenAPI 文件先评审后生成客户端，禁止前后端各自维护同名 DTO；
- v1 API 只做必要兼容；一期内部快速迭代期使用契约测试控制破坏性变更。

## 6. 数据架构

### 6.1 PostgreSQL 是一期唯一业务数据库

选择关系数据库的原因：

- 发布、审批、分配、权限和审计需要事务一致性；
- 版本对象之间有明确外键和不可变约束；
- BOM 树既需要层级查询，也需要同料号聚合、筛选、统计和版本差异；
- 读模型可在同一事务内更新或通过可靠事件最终更新；
- 减少 MongoDB、图数据库、搜索集群带来的备份、权限和运维分裂。

### 6.2 BOM 与版本建模

- `bom_version` 保存 Imported / Validated / Published / Superseded；
- `bom_occurrence` 以 `bom_version_id + occurrence_id` 唯一，保存 `parent_occurrence_id`、稳定 `path`、`part_id`、数量和模块；
- Published 版本行不可 update/delete；新变化创建 draft version；
- 草稿使用 `row_version` 乐观锁；删除是新版本中的 Removed，不物理清除历史引用；
- 典型树查询使用 parent/path 索引和递归 CTE；只有实测递归成为瓶颈时才增加 closure table；
- 同料号聚合是查询投影，不作为审批、计算或审计对象；
- `JSONB` 只用于外部原始快照、规则参数或扩展字段；核心状态、日期、数量、权限不塞进 JSON。

### 6.3 版本与可追溯

所有事实至少带：

```text
source_system, external_id, source_version,
observed_at, effective_at, imported_at, confirmed_by,
evidence_id, valid_from, valid_to, record_version
```

`calculation_run` 保存输入快照 ID、输入哈希、规则版本、日历版本、发起人、开始/结束时间和结果版本。相同输入哈希与规则版本应得到相同结果；若引擎版本变化，必须进入规则/引擎版本。

### 6.4 轻量 CQRS

命令模型保证版本、权限和状态机；Workbench Query 模块维护页面需要的读投影，例如：

- `project_dashboard_projection`；
- `bom_schedule_projection`；
- `risk_object_projection`；
- `equipment_readiness_projection`；
- `effective_permission_snapshot`。

读投影不是第二套权威业务数据，可由版本化源数据和事件重建。先保存在 PostgreSQL；不为“CQRS”单独引入另一种数据库。

### 6.5 数据库迁移与保留

- 所有 DDL/DML 修复通过 Flyway versioned migration；已进入永久环境的 migration 禁止修改；
- CI 从空库执行全量迁移，并对上一生产版本做升级演练；
- 业务删除默认软删除/版本失效；审计和已发布基线按合规周期保留；
- 对象存储生命周期和数据库 Evidence 状态必须一致，禁止后台直接清桶。

## 7. 计划重算与风险闭环

### 7.1 计算引擎 Interface

```java
CalculationResult calculate(PlanningInputSnapshot input);
```

该 Interface 接受完整、不可变且已授权确认的输入快照，返回任务窗口、预测日期、关键路径、缺失输入、异常节点和解释。引擎内部不读取数据库、不调用飞书、不写风险、不发送通知。

### 7.2 作业流程

```mermaid
sequenceDiagram
    participant C as "业务 Command"
    participant O as "Calculation Orchestrator"
    participant W as "Worker"
    participant E as "Planning Engine"
    participant R as "Risk Module"
    C->>O: "提交事实变化事件"
    O->>O: "确定受影响 PlanUnit，生成输入快照与幂等键"
    O-->>C: "返回 CalculationRun ID"
    W->>O: "领取 Pending 任务"
    W->>E: "calculate(snapshot)"
    E-->>W: "不可变结果与解释"
    W->>O: "事务保存结果并发布完成事件"
    O->>R: "基于最新 run 重新评估"
    R-->>C: "Risk Room 投影刷新"
```

- 作业表通过事务领取和租约避免重复执行；
- 幂等键由输入版本、规则版本和受影响范围生成；
- 同一对象已有更新输入时，旧的待执行 run 标记 Obsolete；
- 局部事实变化只重算依赖图中的受影响 PlanUnit；
- 全项目重算由独立 Worker 执行，API 只返回任务状态；
- Action Done 不直接关闭风险，只触发最新输入重算；
- 一期先使用 PostgreSQL 作业表和事务事件。只有出现跨系统高吞吐、多个独立消费者或数据库轮询成为实测瓶颈时再引入 RabbitMQ/Kafka。

## 8. 飞书身份与权限架构

### 8.1 登录

1. 浏览器访问 `/login/feishu`；
2. 服务端生成 state/PKCE 信息并重定向飞书；
3. 飞书回调只进入服务端；
4. 服务端换取用户信息，校验 `tenant_key`，以 `open_id` 查登录映射，再绑定 `tenant_key + user_id`；
5. 创建短时、可撤销的服务端会话，浏览器仅保存 `Secure + HttpOnly + SameSite` Cookie；
6. 前端通过 `/api/session` 获取展示身份和当前项目 capability，不得到飞书 access token。

### 8.2 通讯录同步

- 按飞书授权范围定时增量同步成员、部门、直属主管、职级和在职状态；
- 离职/停用事件优先触发会话撤销，定时任务负责兜底；
- 飞书组织职级只决定审核候选，不自动创建项目成员和项目角色；
- 若无法可靠同步 Leader，SuperAdmin 必须显式配置项目专业审核人；
- 同步保存原始外部版本和时间，失败可重试且不覆盖最后一次有效快照。

### 8.3 授权

有效权限由 Identity & Access 深模块统一计算：

```text
AccountStatus
∩ TenantStatus
∩ ProjectMembership
∩ ProjectRoleAssignment
∩ PositionLevel / ReviewerAssignment
∩ ObjectState
∩ Field / Action / Attachment Policy
∩ TemporaryGrant
```

- 默认拒绝、显式拒绝优先；
- SuperAdmin 不自动获得项目或价格权限；
- 每次写操作记录 user_id、项目角色、权限策略版本和 grant ID；
- 价格查询使用专用投影 DTO，无权时响应中不存在字段；
- 上传、下载、导入、导出和批量命令使用同一授权服务；
- 权限变更产生新 `effective_permission_snapshot` 并撤销相关会话/缓存。

## 9. Evidence 与文件安全

### 9.1 上传状态机

```text
Requested → UploadedToQuarantine → Scanning → Active
                                      ├→ Rejected
Active → Superseded / Revoked
```

### 9.2 上传流程

1. 客户端提交业务对象、证据类型、文件名、大小、MIME 和 checksum；
2. Evidence 模块先做对象/动作/敏感级别授权，再签发短时上传票据；
3. 文件只上传到随机对象键的 quarantine bucket/prefix；
4. Worker 校验扩展名白名单、实际文件签名、大小、checksum、压缩包边界和病毒扫描；
5. 通过后移动/复制到受控对象键并创建不可变 EvidenceVersion；
6. 失败文件不可下载给普通用户，安全管理员可按审计流程处理；
7. 下载前重新鉴权并生成分钟级短时 URL，记录下载审计。

禁止使用原文件名作为对象键，禁止公开 bucket，禁止用前端 `accept` 属性代替服务端验证。S3 预签名 URL 本质上是 bearer capability，必须限制对象键、HTTP 方法、有效期、大小和 checksum。

### 9.3 审批绑定

提交审核时保存业务对象版本和 EvidenceVersion 列表。对象或证据被替换后，原审批自动失效；Leader 审核的是具体提交版本，不能审核不断变化的“当前附件”。

## 10. Excel 与外部系统集成

### 10.1 一期导入流水线

```text
原文件归档 → ImportBatch → Staging Rows → 字段/关系校验
→ 错误报告 → 人工确认 → 版本化业务 Command → 发布/回滚
```

- 使用 Apache POI 流式读取 XLSX，避免把整本工作簿载入内存；
- 保存源文件哈希、模板版本、行号、原始值、标准值和错误码；
- 同一文件哈希 + 导入类型 + 项目使用幂等键；
- 预检不直接写正式业务表；确认后才生成 BOM/报价/事实草稿；
- 设备报价严格按源 Excel 8 列进入报价 Staging，计划节点进入另一张模型；
- 错误下载使用同一行号和列名，便于业务人员修复后重试。

### 10.2 后续集成原则

- PLM/ERP/SRM/QMS/EAM 连接器是 Integration 模块的 Adapter，不进入领域实体内部；
- 外部事实永远保存 SourceSystem、ExternalId 和 SourceVersion；
- webhook、轮询和文件导入最终都转换为同一版本化 command；
- 外部失败不回滚已经发布的 RingFlow 历史，只记录同步状态并允许重试；
- 在具体 PLM/ERP 产品、API 和同步时效确定前，不提前抽象“万能企业总线”。

## 11. 性能策略

| 场景 | 目标 | 主要手段 |
|---|---|---|
| 驾驶舱首屏 | 典型项目 3 秒内可交互 | 预聚合投影、并行查询、骨架屏、缓存静态字典 |
| 10k BOM 浏览/筛选 | 2 秒内返回首批结果 | 服务端筛选、路径索引、cursor、虚拟滚动、精确字段投影 |
| 普通 command | p95 ≤ 500 ms，不含上传/计算 | 短事务、乐观锁、异步副作用 |
| 对象精确定位 | p95 ≤ 1 秒返回祖先链和目标 | `occurrence_id/path` 索引、专用 focus query |
| 重算 | 立即返回 Run ID | 后台 Worker、局部影响分析、幂等去重 |
| 大型导入 | 可观察、可恢复 | 流式读取、Staging、分批校验、错误文件 |

性能验收必须使用脱敏后的真实层级、重复料号分布、权限和风险数量，随机平铺 10,000 行不能代表 BOM 性能。

## 12. 可观测、安全与运维

### 12.1 可观测

- API、Worker、数据库和外部 Adapter 统一使用 OpenTelemetry trace；
- correlation ID 贯穿用户 command、ImportBatch、CalculationRun、RiskEvaluation 和审计；
- 指标至少包括请求 p95、数据库连接池、作业排队时间、重算耗时/失败率、导入错误率、对象存储失败、飞书同步延迟；
- 审计日志与技术日志分开：技术日志可按保留策略轮转，业务审计不可由普通运维脚本修改；
- 告警以用户影响和队列积压为主，不把所有异常日志都变成告警。

### 12.2 应用安全

- TLS、HSTS、CSP、CSRF、防点击劫持和严格 CORS；
- 会话、临时授权、上传票据和下载 URL 都有到期与撤销；
- 精确价格、手机号、邮箱、token 不进入日志、前端埋点和错误堆栈；
- 数据库账号按 API、Worker、只读运维和 migration 分离；
- 机密使用企业 Secret Manager/KMS，不进入仓库或镜像；
- 依赖、容器、SBOM 和上传文件进入 CI/CD 安全扫描；
- 管理员、价格导出、发布、撤销证据等高风险动作必须二次确认并审计。

### 12.3 部署拓扑

生产最小拓扑：

- Web 静态资源 2 个实例或由企业 CDN/对象存储托管；
- API 至少 2 个无状态实例；
- Worker 1–N 个实例，按作业租约竞争；
- PostgreSQL 主备/托管高可用和自动备份；
- S3 兼容对象存储启用版本化、加密和生命周期；
- OpenTelemetry Collector + 企业已有日志/指标平台。

Redis 不是一期强制依赖。若选择 JDBC/数据库会话、低频权限缓存和 PostgreSQL 作业队列，可以先不部署 Redis；当会话规模、分布式限流或热点缓存有数据证明后再引入。

## 13. 测试架构

### 13.1 按 Interface 测试

- Planning Engine：纯输入/输出、业务日历、并行依赖、N/A、设备依赖、属性测试和可复现性；
- 每个深模块：通过公开 Interface 测状态变化和拒绝路径，不绑定内部 Repository；
- Spring Modulith：CI 验证模块无环依赖且只能访问公开 API；
- PostgreSQL：Testcontainers 运行真实迁移、约束、递归查询和并发测试；
- API：OpenAPI 契约、Problem Details、409 冲突、幂等重试、无权字段不存在；
- 前端：组件行为、键盘/焦点、未保存保护、URL 恢复和虚拟表格；
- E2E：Playwright 覆盖 Chromium、企业实际 Chrome/Edge，关键路径补 Firefox/WebKit；
- 性能：k6/Gatling 使用真实 BOM 结构做驾驶舱、树查询、发布冲突和重算排队压测；
- 安全：角色 × 职级 × 对象状态 × 字段/附件的允许与拒绝矩阵。

### 13.2 Demo 能力回归

v15 的能力差异表转为 E2E 测试目录。任何页面拆分或视觉重构，必须先证明：

- 计划倒排输入、物料/设备双视角、组合筛选仍存在；
- BOM 层级、CRUD、料号表单、证据上传/提交/审核仍闭环；
- 普通职员/Leader/PM/采购/研发/管理员权限无越权；
- 高/中/低/人工风险、内部/供应商双轨、设备专用动作仍可执行；
- 跨页面跳转能定位具体对象，不只到页面顶部；
- 无风险对象不显示虚假风险按钮；
- 页面中不存在无响应主按钮或装饰性假控件。

## 14. 交付阶段建议

### 阶段 0：架构验证，1–2 周

必须完成四个可运行 Spike：

1. 真实 10k/50k occurrence 的树查询、筛选、虚拟滚动和对象定位；
2. 一个电子料 + 一个包装料的纯计划引擎，证明模板、日历、设备依赖和可复现 run；
3. 飞书测试应用 OAuth、user_id 映射、停用同步和会话撤销；
4. Evidence 隔离上传、checksum、扫描回调、短时下载和权限拒绝。

Spike 通过后才冻结脚手架和基础设施；失败时调整具体组件，不先推翻模块边界。

### 阶段 1：平台底座

- 工程、OpenAPI、数据库迁移、CI/CD、可观测；
- 飞书登录、成员/角色/临时授权；
- Evidence、审计和通用审批；
- RingFlow tokens、路由上下文和页面框架。

### 阶段 2：BOM 与计划核心

- BOM 版本、导入、层级、草稿 CRUD、料号规则；
- 专业事实、分类模板、业务日历、计划倒排；
- CalculationRun、局部重算、计划确认和发布。

### 阶段 3：风险、产能与设备

- 风险四轴、人工风险、双轨解释、行动闭环；
- 逐物料产能、跨 Build 矩阵；
- 设备六节点、业务动作、物料依赖和设备附件。

### 阶段 4：外部集成与上线

- 根据企业现状接 PLM/ERP/SRM；
- 数据迁移、权限对账、灾备演练、性能与安全验收；
- 灰度项目上线，保留人工导入回退路径。

## 15. 交付前必须确认的技术决策

| 编号 | 问题 | 推荐默认 | 不确认的风险 |
|---|---|---|---|
| T-01 | 企业后端标准 | Java 25 / Spring Boot 4.1 | 若企业只允许 .NET/Java 21，需要调整基线 |
| T-02 | 生产部署平台 | 复用现有容器/K8s 平台 | 自建 K8s 会扩大一期范围 |
| T-03 | 数据库服务 | PostgreSQL 18 HA | 若仅允许国产数据库，需先做 jOOQ/SQL 兼容 Spike |
| T-04 | 对象存储 | 企业 S3 兼容服务 | 没有对象存储将影响证据安全与扩容 |
| T-05 | 飞书应用类型和权限 | 企业自建应用，申请 user_id/职级/状态最小权限 | 无 user_id 或状态权限会破坏身份与停用闭环 |
| T-06 | PLM/ERP 品牌与接入时间 | 一期版本化导入，接口后置 | 过早直连会阻塞核心交付 |
| T-07 | 文件扫描能力 | 复用企业安全服务；无则部署受控扫描服务 | 不允许把未扫描附件直接激活 |
| T-08 | 数据保留与灾备 | 审计/基线长期保留，RPO 15 分钟/RTO 4 小时 | 影响存储、备份和合规成本 |
| T-09 | 企业浏览器策略 | Chrome/Edge 当前稳定版 | 旧版浏览器会影响 Vite/组件基线 |
| T-10 | 前端设计系统 Owner | 指定高级前端或产品设计负责人 | 没有 Owner 会再次出现功能丢失和 UI 漂移 |

其中 T-01、T-02、T-03、T-04、T-05 是开工前门禁；其余可在阶段 0 内确认。

## 16. 架构风险与应对

| 风险 | 级别 | 应对 |
|---|---|---|
| 把 PRD 规则重复实现到前端 | 高 | capability + command 鉴权；前端不得计算最终风险/权限 |
| 计划引擎与数据库耦合导致不可复现 | 高 | 纯 `calculate(snapshot)` Interface；I/O 由 Orchestrator 负责 |
| Published 数据被直接修改 | 高 | 不可变表约束、版本 command、服务端禁止通用 update |
| Evidence 变成普通附件上传 | 高 | 隔离区、扫描、版本、审批绑定和短时下载 |
| 10k BOM 页面只在假数据上验证 | 高 | 阶段 0 使用真实层级、重复料号和权限投影压测 |
| 组件库默认样式覆盖已确认交互 | 中 | RingFlow tokens、视觉回归和能力 E2E 门禁 |
| 模块化单体退化为分层大泥球 | 中 | Spring Modulith 验证、公开 API 包、模块级测试和 ownership |
| PostgreSQL 作业队列出现瓶颈 | 中/后期 | 监控排队/锁等待；达到阈值后替换为消息队列，领域事件不变 |
| 飞书组织信息自动放大权限 | 高 | 组织职级与 ProjectRole 分离；默认拒绝并记录权限版本 |
| 没有 UI 负责人导致 Demo 与最终产品脱节 | 高 | 技术交付中明确 Design System Owner 和评审门禁 |

## 17. 技能试用结论

本次先检索了前端/后端架构类 skill：

- `backend-architect` 候选有约 1.4K 安装，适合服务边界、API、弹性和可观测评审；
- `frontend-core-architecture` 只有约 3 次安装，且重点是浏览器规范与渲染管线，不足以独立支撑本项目的前端应用架构；
- CLI 进一步检索因网络超时未完成，因此没有把低可信或范围不匹配的 skill 安装进环境；
- 本文实际使用已安装的 `codebase-design` 方法：以深模块、最小 Interface、真实 Seam 和 Adapter 约束模块边界，并把 Interface 作为测试面。

技术选型不能由 skill 热度代替。后续若要安装第三方 `backend-architect`，应先审阅完整 SKILL、来源仓库和安全审计，再把它用于一次独立架构复核，不直接覆盖本文业务决策。

## 18. 官方核验来源

- React 当前文档主版本为 19.2：[React Versions](https://react.dev/versions)
- Vite 8 已稳定发布，当前受支持线包含 8.1：[Vite Releases](https://vite.dev/releases)
- Spring Boot 4.1.0 当前稳定，支持 Java 17–26：[Spring Boot System Requirements](https://docs.spring.io/spring-boot/system-requirements.html)
- JDK 25 于 2025-09-16 GA，并由多数发行商作为 LTS：[OpenJDK 25](https://openjdk.org/projects/jdk/25/)
- PostgreSQL 当前稳定主版本为 18，18.4 为当前 minor：[PostgreSQL Release Notes](https://www.postgresql.org/docs/current/release.html)
- Spring Modulith 可验证无环模块依赖和只访问公开 API：[Module Verification](https://docs.spring.io/spring-modulith/reference/verification.html)
- TanStack Table 8 支持 React 19，虚拟化与 TanStack Virtual 组合：[TanStack Table Installation](https://tanstack.com/table/latest/docs/installation)、[Virtualization Guide](https://tanstack.com/table/latest/docs/guide/virtualization)
- 飞书对 user_id、open_id、union_id 的作用域定义：[用户资源介绍](https://open.feishu.cn/document/server-docs/contact-v3/user/field-overview?lang=zh-CN)
- 飞书 OAuth token 交换采用授权码流程：[获取 user_access_token](https://open.feishu.cn/document/authentication-management/access-token/get-user-access-token)
- OpenAPI 当前发布版本列表：[OpenAPI Specification](https://spec.openapis.org/oas/)
- S3 预签名 URL 提供限时对象访问并支持 checksum：[AWS S3 Presigned URLs](https://docs.aws.amazon.com/AmazonS3/latest/userguide/using-presigned-url.html)
- OpenTelemetry 是厂商中立的 trace/metric/log 采集框架：[What is OpenTelemetry](https://opentelemetry.io/docs/what-is-opentelemetry/)
- 上传安全基线：[OWASP File Upload Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/File_Upload_Cheat_Sheet.html)

## 19. 建议评审结论

建议技术评审先批准以下五项，其他组件允许在阶段 0 Spike 后微调：

1. 前后端分离，React SPA + Java/Spring Boot；
2. 模块化单体，不拆微服务；
3. PostgreSQL 为一期唯一业务数据库；
4. 计划引擎为无 I/O 的深模块，后台作业负责快照与持久化；
5. 飞书、对象存储和外部系统通过受控 Adapter 接入，服务端统一授权和审计。

这五项一旦确认，即可进入工程脚手架、ADR 拆分、API 契约和阶段 0 技术验证。
