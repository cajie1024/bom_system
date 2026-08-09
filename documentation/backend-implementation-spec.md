# RingFlow 后端落地 Spec

## 1. 文档定位

本文是 RingFlow 一期后端的架构执行规格，供后端开发、架构、前端、QA、IT/安全和后续编码代理共同使用。它定义模块、数据、事务、并发、作业和发布门禁，但**不得作为一个整体直接派工**。实际派工以 [后端独立工作包](work-packages/backend-work-packages.md) 为准，每个工作包必须满足 [分派规则](work-packages/assignment-rules.md)。

当前仓库尚无正式后端工程、OpenAPI、migration 或自动化测试；本文描述的是待实现状态，所有“通过”必须由后续仓库证据证明。

### 1.1 规范性基线

冲突时按以下顺序裁决：

1. `PRD_RingFlow_Project_Risk_v1.5_Decision_Draft.md`：产品规则和验收；
2. `RingFlow_Development_Solution_Design_v1.1.md`：系统职责、跨端契约和迭代；
3. `RingFlow_Backend_Architecture_Design_v1.0.md`：领域、数据、事务、安全和工程约束；
4. `RingFlow_Project_Risk_Demo_v15.html`：能力和业务路径回归基线；
5. 本文：具体实施顺序和完成定义。

早期技术架构 v0.1 仅作决策来源；与总设计 v1.1 或后端设计 v1.0 冲突时，不作为执行依据。

### 1.2 关键词

- **必须**：不满足即阻止合并或发布；
- **应该**：默认执行，偏离需 ADR；
- **可以**：实现选择，不构成验收门禁。

### 1.3 派工入口

1. 按 [前后端一体化落地计划](implementation-plan.md) 确认当前 Sprint 和单部署基线；
2. 负责人从 [后端独立工作包](work-packages/backend-work-packages.md) 认领一个 `BE-*`；
3. 按 [跨包交付矩阵](work-packages/integration-handoffs.md) 明确本包生产和消费的 Interface、OpenAPI、事件或 fixture；
4. PR 只能写 Owns 范围；跨 Module 修改必须由数据/契约 Owner 审核；
5. 本文与工作包冲突时：产品语义回到 PRD，架构不变量以本文为准，任务边界和验收以工作包为准。

## 2. 目标与非目标

### 2.1 一期目标

- 提供一个 Spring Boot 模块化单体，承载 API、OAuth、后台 Job 和 SPA 静态资源；
- 以 PostgreSQL 作为唯一业务数据库，实现版本、事务、审计、作业和读模型；
- 服务端统一处理身份、对象/字段/动作/附件/导出授权；
- 实现 BOM/物料/料号、专业事实、计划计算、产能、设备、风险、Evidence、导入和计划发布闭环；
- 保证 Published 基线不可变、CalculationRun 可复现、Action Done 不直接关闭风险；
- 使用 OpenAPI 3.1.2 作为 HTTP 唯一事实源并生成前端客户端；
- 通过 Outbox 和持久化 Job 隔离重算、导入、扫描、投影和外部通知；
- 支持 10k occurrence 常态、50k 验证规模和 3–5 并发用户；
- 提供可审计、可恢复、可备份和可运维的单应用部署。

### 2.2 非目标

- 不拆微服务，不引入 Kafka、Redis、Elasticsearch 或通用规则引擎；
- 不成为 PLM、ERP、SRM、QMS、EAM 或正式订单/财务系统；
- 不在 Controller、Query Projection 或前端复制领域状态机；
- 不允许跨 Module Repository 写表；
- 不把飞书部门、姓名或角色下拉作为最终授权；
- 不在数据库事务内调用飞书、对象存储、病毒扫描或外部系统；
- 不为 Demo 角色切换在 production profile 注册后门；
- 不用 SQLite、Excel 或 JSON 文件替代 PostgreSQL 事务数据。

## 3. 开工门禁

| 编号 | 输入 | Owner | 验收证据 |
|---|---|---|---|
| BE-G01 | D-01～D-32 和模板范围确认 | 产品/业务 Owner | 签字或明确批准记录 |
| BE-G02 | 数据字典、状态目录、单位/精度规范 | 架构 + 产品 | `docs/data/dictionary.md`、`docs/api/state-catalog.md` |
| BE-G03 | 权限矩阵和职责分离规则 | 产品 + 安全 | 允许/拒绝矩阵及测试 fixture |
| BE-G04 | 飞书测试应用及 user_id 权限 | IT | OAuth、目录同步、停用测试可运行 |
| BE-G05 | 脱敏 BOM、报价、设备和 Evidence 样本 | 业务 Owner | 真实层级与异常样本可导入 |
| BE-G06 | PostgreSQL、Evidence、扫描和备份选择 | IT | local/integration/UAT Adapter 决策 |
| BE-G07 | OpenAPI、错误码和兼容策略 Owner | 前后端负责人 | 契约目录、变更检查门禁 |
| BE-G08 | 10k/50k、RPO/RTO 和文件容量假设确认 | IT + 产品 | 性能和容量测试计划 |

未满足时仅允许工程底座和 Spike，不允许以临时表、通用 Map 或绕过权限方式推进正式业务实现。

## 4. 工程与构建基线

### 4.1 技术版本

| 类别 | 基线 | 约束 |
|---|---|---|
| Java | 25 LTS | 企业只认证 Java 21 时先 ADR/Spike |
| Maven Wrapper | 3.9.16 | 开发机和 CI 均用 Wrapper |
| Spring Boot | 4.1 | BOM 管理依赖 |
| Spring Modulith | 2.1 | Module 依赖和事务事件验证 |
| Spring Security | Boot 管理版本 | Session、OAuth、CSRF、授权 |
| jOOQ | 3.20.x | 类型安全 SQL、树和投影 |
| PostgreSQL | 18 最新批准 minor | Testcontainers 与生产一致主版本 |
| Flyway | Boot 管理版本 | forward-only migration |
| OpenAPI | 3.1.2 | 生成 TypeScript 客户端 |
| Excel | Apache POI 流式 | 禁止整文件加载内存 |
| 测试 | JUnit 5、Testcontainers、ArchUnit、Modulith | CI 强制 |

脚手架创建时锁定所有 patch/minor，提交 Wrapper、BOM 和依赖收敛报告。

### 4.2 Reactor 结构

```text
apps/server/
  .mvn/wrapper/
  mvnw
  mvnw.cmd
  pom.xml
  ringflow-planning-engine/
    src/main/java/
    src/test/java/
  ringflow-app/
    src/main/java/com/ringflow/
    src/main/resources/db/migration/
    src/test/java/
contracts/
  openapi/openapi.yaml
database/
  performance-fixtures/
```

`ringflow-planning-engine` 只依赖 Java 标准库和纯测试库；禁止 Spring、JDBC、jOOQ、Jackson、HTTP、文件和系统时间。其他业务 Module 在 `ringflow-app` 内由 package、Spring Modulith 和 ArchUnit 隔离，不拆成十几个 Maven 子工程。

### 4.3 强制命令

```text
./mvnw clean verify
./mvnw -pl ringflow-planning-engine test
./mvnw -pl ringflow-app test
./mvnw -Pcontract verify
./mvnw -Pintegration verify
./mvnw -Psecurity verify
```

根目录 `clean verify` 是合并门禁；局部命令仅用于开发反馈。

## 5. Module 边界与 ownership

### 5.1 包模板

```text
com.ringflow.<module>/
  api/              # 唯一公开 Interface、command/result/event
  application/      # command/query orchestration 与事务入口
  domain/           # aggregate、policy、state machine、value object
  infrastructure/   # jOOQ、mapper、adapter
  package-info.java # Modulith 声明和 allowedDependencies
```

只有 `api` 可被其他 Module 引用。禁止公开 Repository、JPA/jOOQ record、Controller DTO 或 internal domain 类型。

### 5.2 Module 表

| Module | 公开能力 | 写数据 owner | 主要依赖 |
|---|---|---|---|
| IdentityAccess | login、sync、authorize、capabilities、session revoke | identity、membership、role、grant、session | Feishu Adapter、Audit |
| ProjectContext | Project、Build、Gate、Calendar、版本关系 | project、build、calendar | IdentityAccess |
| BomVersioning | draft、command、validate、diff、submit、publish、focus snapshot | part、part_number、bom_version、bom_occurrence、substitute | ProjectContext、Audit |
| ProfessionalFacts | record、submit、review、effective facts | workflow、fact_version、submission、approval | BOM、Evidence、Audit |
| PlanningEngine | `calculate(snapshot)` | 无 | 无框架依赖 |
| CalculationOrchestration | request、status、cancel、result | plan_unit、calculation_run、input_ref、result、job | BOM、Facts、Capacity、Equipment、Engine |
| Capacity | profile、evaluate | capacity_profile、reservation、check_result | BOM/Build 稳定 ID |
| Equipment | stage command、readiness、material link | equipment_requirement、equipment_stage、business_record、link | BOM、Evidence |
| Risk | evaluate、manual report、action、accept、close confirmation | risk_evaluation、manual_risk、supplier_action、action、acceptance | Calculation、Audit |
| Evidence | upload、activate、submit、review、download、revoke | evidence、evidence_version、subject_link | Storage/Scanner、Audit |
| PlanPublication | draft、submit、confirm、publish | project_plan_version、confirmation、diff | Calculation、IAM、Audit |
| ImportIntegration | create、precheck、confirm、reconcile | import_batch、staging、error | BOM/Facts/Equipment Interface |
| WorkbenchQuery | dashboard、BOM、risk、focus | projection/read model | 只读公开快照/事件 |
| Audit | append、query by authorized scope | audit_event | 无反向依赖 |

Module 依赖必须无环。Audit 只追加不回调；Evidence 使用通用 `SubjectRef`，不能依赖各业务实体；Workbench 不成为事实权威。

## 6. 跨切面命令规范

### 6.1 ActorContext

每个受保护 command/query 从会话和数据库解析：

```text
tenantId, userId, projectId, activeRoles,
positionLevel, professionalScope, permissionVersion,
temporaryGrantId?, correlationId
```

客户端不得提交可信 `userId`、Leader 标记或有效角色。多角色用户可以声明当前责任域，但服务端必须校验并写入审计快照。

### 6.2 Command 执行模板

```text
resolve actor
→ validate OpenAPI request
→ authorize action/subject/field
→ check idempotency
→ load aggregate + baseVersion
→ validate invariant/state transition
→ persist owner tables
→ append audit summary
→ append outbox event
→ store idempotent result
→ commit
```

响应必须返回新版本、审计 ID、受影响对象、触发的 Job 和 correlation ID。失败事务不得产生“成功”审计或已投递事件。

### 6.3 并发策略

| 场景 | 策略 | 失败契约 |
|---|---|---|
| 普通编辑 | `READ COMMITTED` + `row_version` | 409 + `OPEN_DIFF/REFRESH` |
| BOM/Plan 发布 | 锁版本头或 advisory lock | 409 + 当前版本/差异入口 |
| SupplyAllocation | 约束 + 锁 capacity bucket | 409 + 冲突需求 |
| Job 领取 | `FOR UPDATE SKIP LOCKED` + lease | 到期重领，幂等执行 |
| 幂等 command | tenant + actor + key 唯一 | 返回首次结果或 409 语义冲突 |
| Import apply | 预检无写；应用按业务边界事务化 | 可对账，不留半应用状态 |

不全局使用 Serializable；发生冲突时显式返回，不静默覆盖。

### 6.4 值与时间

- ID 使用独立 value object，不把所有参数写成 String；
- 时间区分 UTC `Instant`、业务 `LocalDate/BusinessDate`、时区和 Calendar ID；
- LT 使用 `WorkingDays`；
- Quantity 带单位和精度；Money 带 currency；Percentage 明确范围；
- Domain 使用注入的 Clock/快照时间，不直接调用系统 `now()`；
- enum 存稳定字符串，不存 ordinal 或中文文案。

## 7. 领域 Module 落地规格

### 7.1 Identity & Access

必须实现：

- 飞书 OAuth Authorization Code + PKCE、state、redirect allowlist；
- `tenant_key + user_id` 唯一身份，`open_id` 作应用登录映射；
- opaque server session、HttpOnly/Secure/SameSite Cookie、登录后 session ID 轮换；
- Account、Tenant、ProjectMembership、RoleAssignment、Staff/Leader、ProfessionalScope、TemporaryGrant、ObjectState 的组合授权；
- SuperAdmin/TenantAdmin 不自动获得项目、价格或专业审核权限；
- 默认拒绝、显式拒绝优先、自审/跨专业审核禁止；
- 权限变化递增 permission/session version，高风险 command 直读或强校验；
- 离职、停用、Membership/Role/Grant 变化导致旧会话失效；
- capability 返回 action、field projection、constraints、reason 和 version；
- 精确价格按 SQL/mapper 投影类型剔除，禁止查全量后置 null。

授权决策至少覆盖 Actor + Tenant + Project + Build + Subject + Profession + Role + Grade + Action + Field + State + GrantValidity。

### 7.2 Project Context

负责 Project、Build、Gate、Project Timezone、BusinessCalendar 和当前 BOM/Plan 版本引用。业务模块只传稳定 ID。

日历必须版本化，支持法定假日、补班、地点、供应商日历和时区；相同输入/规则/日历版本产生相同计划结果。

### 7.3 BOM Versioning

状态至少包含 Draft、Imported、Validated、Submitted/Review、Published、Superseded。Published occurrence 不可 update/delete；修改必须创建新 Draft。

不变量：

- occurrence 是原子对象，`bom_version_id + path` 唯一；
- 同料号不同父节点/Build 不合并；
- aggregate 只存在于 Query Projection；
- 草稿增删改使用 rowVersion；
- 删除保留历史版本和证据引用；
- 新 occurrence 建立 Incomplete 的流程/LT/产能占位；
- 料号规则版本化，重复检查和 Leader 审核可追溯；
- PLM 为权威源时发布校验 external version/回写状态。

树表首版字段：`tenant_id, project_id, bom_version_id, occurrence_id, parent_occurrence_id, part_id, path, depth, sort_key, quantity, row_version, lifecycle_status`。50k 递归不足时才通过 ADR 引入 closure table。

### 7.4 Professional Facts

FactVersion 保存 FactType、OwnerRole、value/units、Estimate/Committed/Actual/Override 语义、source、effective interval、subject version、EvidenceVersion、review status 和 rowVersion。

完成状态机：

```text
Draft → SubmittedForReview → ApprovedComplete
                         ↘ Rejected → Draft
```

Staff 可保存/提交；同专业 Leader 可批准/退回；提交人不得自审；只有 ApprovedComplete 且 Evidence Active/有效时满足门禁。Estimate/Committed/Actual 的优先级只在 Domain 内决定。

### 7.5 Planning Engine

唯一生产 Interface：

```java
CalculationResult calculate(PlanningInputSnapshot input)
```

输入显式包含：ProjectPlanVersion、BOM Version、Build、Calendar、WorkflowTemplate、PlanUnit、Effective Facts、Capacity、Equipment Dependency、RuleSetVersion、EngineVersion、calculatedAt。

计算步骤固定：校验快照 → 实例化模板 → 构建 DAG → 环检测/N/A → 按日历倒排 → 应用 Committed/Actual/Override → 关键路径/余量 → 缺失/过期/冲突 → 不可变结果。

必须满足：无 I/O、无系统时间、稳定排序、确定性输出、旧 Run 永不重写、同 input hash 输出可重现。电子、结构、包装、PCBA、电池和设备依赖模板通过版本化输入扩展，不在代码散落 switch。

### 7.6 Calculation Orchestration

负责收集已批准输入、生成不可变快照、input hash、幂等 key、影响范围、Job 生命周期、调用 Engine、保存结果和发布完成事件。

状态：Pending、Running、Succeeded、Failed、Obsolete、Cancelled。旧输入的 Run 完成时必须标记 Obsolete，不覆盖当前投影。

局部重算基于 subject/version 和依赖索引；无法证明安全范围时扩大重算，不能漏算。默认同一项目一个全量 Run、局部 Run 并发 2。

### 7.7 Capacity

保存 supplier/material/process/resource/line、窗口、班次、calendar、yield、reservation、source、validity 和 completeness。输出 Need、Available、Gap、Readiness、解释和输入版本。

缺共享资源、预留、良率或有效期时返回 Unknown；不得显示满足。SupplyAllocation 必须防止同一供应量重复覆盖多个需求。

### 7.8 Equipment

六节点：方案确认、下单、到货、安装、参数验收、量产放行。每节点保存计划开始/完成、实际完成、LT、前置依赖、业务记录、Evidence、Owner、状态和版本。

专用 command 分别创建方案验收、采购订单、到货、安装、参数验收和放行记录；不能用通用 `saveStage` 绕过业务不变量。Equipment 与 BOM occurrence 使用稳定 link，支持双向定位和风险传播。

### 7.9 Risk

四轴独立保存：

```text
RiskLevel: Red / Yellow / Green / Unknown
ReadinessState: Ready / NotReady / Unknown
ExecutionStatus: NotStarted / InProgress / Submitted / Done / Blocked
DataCompleteness: Complete / Incomplete / Stale / Conflicted
```

风险来源：SystemCalculated、ManualReported、SupplierAction、EquipmentDependency。生命周期：Open、PendingCloseConfirmation、Closed。

Action Done 只触发事实复核/重算；系统风险由最新 CalculationRun 决定关闭。人工高风险需同专业 Leader 或 PM 确认并审计；风险接受必须有原因、到期和替代方案。

Risk Room Query 返回当前/目标/偏差、规则/输入版本、异常环节、影响链、Owner、Evidence、内部轨、供应商轨、动作和 capability。Risk command 不修改专业源事实。

### 7.10 Evidence

状态至少包含 Requested、Uploaded、Scanning、Active、Rejected、Revoked；业务提交/审核状态与文件安全状态分离。

流程：授权/策略校验 → quarantine ticket → 上传 → size/MIME/magic/hash 校验 → 病毒扫描 → promote → Active EvidenceVersion → 业务提交 → Leader 审核。

要求：

- 随机存储键，禁止使用原文件名作路径；
- 限制扩展名、MIME、大小、压缩深度/数量/解压体积；
- Active 前必须扫描；
- 下载重新执行 subject/field/attachment 授权并记录审计；
- Local Adapter 由应用流式下载，不公开目录；
- EvidenceVersion 不原地覆盖，撤销不删除历史；
- 同一文件/票据重复回调幂等。

### 7.11 Plan Publication

状态：WorkingForecast、ProposedDraft、ConfirmationPending、PublishedBaseline、Superseded。

PM 可创建/提交/发布，但不能替代采购或研发确认。发布事务必须一次完成：验证固定 CalculationRun 和输入版本、确认齐全/未失效、冻结新基线、取代旧基线、保存差异、审计和 Outbox。

任何输入、Evidence 或角色变化导致确认依据失效时，必须重新计算受影响确认。

### 7.12 Import Integration

流程：Evidence Active → 创建 ImportBatch/模板版本 → POI 流式解析 Staging → 字段/类型/枚举/单位/日期/关系/重复校验 → 错误报告 → ReadyForConfirmation → 用户确认 → 调用正式 Module command → 对账摘要。

预检不写事实表；确认应用幂等。设备报价严格解析源 Excel 8 列，计划节点、LT 和验收字段不得混入报价行。

### 7.13 Workbench Query

页面投影固定覆盖 Dashboard、BOM Schedule、BOM Structure、Capacity、Equipment、Risk Room 和 Focus。

查询要求：

- tenant/project/build/version 必选；
- SQL 完成过滤、排序、聚合和字段投影；
- cursor 使用稳定 `(sort_key, id)`；
- 详情与大字段单独查询；
- 无 N+1；
- 价格和敏感字段在查询选择阶段剔除；
- Dashboard 与 BOM 使用同一统计口径和版本；
- Focus 返回目标、最小祖先链、历史状态和关联对象，不回退第一项；
- 投影事件可重放或重建，不持有独立业务真相。

## 8. 数据与 migration 规格

### 8.1 通用列

所有 aggregate root：`tenant_id`、稳定业务 ID、`created_at`、`created_by`。项目域表显式含 `project_id`；可变记录含 `row_version`；业务日期与 UTC 审计时间分列。

核心列使用可查询类型；JSONB 仅保存外部原文或低稳定度快照，不替代版本、状态、关系和索引列。

### 8.2 Migration

- 文件名 `Vyyyy_mm_dd_HHmm__meaningful_name.sql`；
- 共享环境执行过的 migration 不修改；
- 新非空列按 nullable → backfill → validate → not null；
- 大回填和约束/索引分步；
- destructive migration 需要 ADR、备份、验证查询和前滚恢复；
- CI 验证 empty → latest 和 previous-production → latest；
- migration、application、backup 使用独立数据库账号；
- Published、Approval、EvidenceVersion、Audit 不允许级联误删。

### 8.3 首版索引

至少验证以下查询路径：BOM parent/path/part、Fact subject/type/effective/status、Calculation project/build/status/time、Risk project/build/level/status、Equipment link、Job/Outbox 可领取队列、Audit subject/time。

索引必须附 `EXPLAIN (ANALYZE, BUFFERS)` 的真实 fixture 结果；不机械为所有字段建索引。

## 9. HTTP 与 OpenAPI Spec

### 9.1 通用协议

- API 前缀 `/api`，OAuth 前缀 `/oauth`；
- 查询 GET + cursor；状态迁移使用 `POST .../{id}:action`；
- mutation 带 `If-Match`/`baseVersion`，高风险/异步 command 带 `Idempotency-Key`；
- ISO-8601 时间，业务日期返回 timezone/calendar ID；
- 响应返回 ETag/newVersion、correlation ID、affectedSubjects 和 jobRef；
- Problem Details 包含稳定 `code`、`messageKey`、`fieldErrors`、`recoveryAction`、`correlationId`；
- 404 可用于避免泄漏对象存在性；
- 无权字段必须从 schema 对应 projection/payload 中缺失，不以 null 伪装。

### 9.2 首版端点面

| 能力 | 端点示例 |
|---|---|
| Session | `GET /api/session/context`、`POST /api/session:logout` |
| OAuth | `GET /oauth/feishu/start`、`GET /oauth/feishu/callback` |
| Dashboard | `GET /api/projects/{projectId}/dashboard` |
| BOM Workspace | `GET /api/projects/{projectId}/bom/workspace` |
| Focus | `GET /api/projects/{projectId}/focus/{subjectType}/{subjectId}` |
| BOM Draft | `POST /api/projects/{projectId}/bom-drafts`、`POST .../{id}:validate/:submit/:publish` |
| Occurrence | `POST .../occurrences`、`PATCH .../occurrences/{id}`、`DELETE .../occurrences/{id}` |
| Part Number | `POST .../part-number-requests`、`POST .../{id}:approve/:reject` |
| Facts | `POST /api/facts`、`POST .../{id}:submit/:approve/:reject` |
| Calculation | `POST /api/calculation-runs`、`GET .../{id}`、`POST .../{id}:cancel` |
| Capacity | `GET/POST /api/projects/{projectId}/capacity-profiles` |
| Equipment | `GET /api/projects/{projectId}/equipment`、`POST .../{stageId}:{businessAction}` |
| Risk | `GET /api/projects/{projectId}/risks`、`POST .../manual-risks`、`POST .../{id}:accept/:complete-action` |
| Evidence | `POST /api/evidence:request-upload`、`POST .../{id}:activate/:submit/:approve/:reject/:revoke` |
| Download | `POST /api/evidence/{versionId}:authorize-download` |
| Plan | `POST /api/projects/{projectId}/plan-drafts`、`POST .../{id}:submit/:confirm/:publish` |
| Import | `POST /api/import-batches`、`GET .../{id}`、`POST .../{id}:confirm` |
| Members | `GET /api/admin/members`、显式 role/grant/disable command |

端点命名在 Sprint 0 契约评审后冻结。前后端不得在实现中绕过 OpenAPI 私自新增长期接口。

### 9.3 错误码前缀

```text
IAM_, PROJECT_, BOM_, PART_, FACT_, PLAN_, CALC_, CAPACITY_,
EQUIPMENT_, RISK_, EVIDENCE_, IMPORT_, WORKBENCH_, AUDIT_
```

错误码一经发布不复用语义。409 表示可恢复的版本/状态/幂等冲突；422 表示字段/领域校验；403 表示已认证但被拒绝。

## 10. 事件、Outbox 与后台 Job

### 10.1 领域事件目录

首版至少定义：

```text
PermissionChanged
MembershipDisabled
BomDraftChanged
BomPublished
ProfessionalFactApproved
CapacityProfileChanged
EquipmentStageChanged
EvidenceActivated
EvidenceApproved
CalculationRequested
CalculationCompleted
RiskEvaluationChanged
PlanPublished
ImportApplied
```

事件包含 eventId、tenant/project、subject/version、actor、occurredAt、correlationId 和必要摘要；禁止携带飞书 token、Cookie、精确价格、文件内容和完整 PII。

### 10.2 Outbox

业务状态、审计摘要和 Outbox 同事务提交。消费者以 eventId 幂等，指数退避；超过阈值进入 Dead 并告警，禁止静默丢弃。

### 10.3 Job

持久化字段至少包含 type、subject、inputVersion、idempotencyKey、status、priority、lease、attempts、progress、resultRef、errorCode 和时间戳。

Job 类型至少包括：CalculationRun、ImportPrecheck、ImportApply、EvidenceScan、ProjectionRefresh、FeishuDirectorySync、NotificationDispatch、RetentionCleanup。

领取使用 `SKIP LOCKED` 和租约；应用关闭停止领取新 Job 并安全释放/续领。自动重试只适用于明确幂等步骤。

## 11. 安全、变量和运行时

### 11.1 Profile

| Profile | 身份 | Evidence/扫描 | 数据 |
|---|---|---|---|
| local | FakeFeishu | Local + deterministic scanner | synthetic fixture |
| integration | Fake/测试服务 | Testcontainers/Temp | 自动重置 |
| uat | 飞书测试应用 | UAT 存储/扫描 | 脱敏真实样本 |
| production | 飞书生产应用 | 生产存储/扫描 | 正式数据 |

production 缺 Secret、使用 Fake Adapter、Evidence 不可写、Flyway 未完成、备份状态不合格时 readiness 必须失败。

### 11.2 应用安全

- HTTPS/HSTS/CSP/CSRF/SameSite/受控 CORS；
- OAuth state + PKCE + redirect allowlist；
- 会话固定攻击防护和强制失效；
- jOOQ bind 参数，拒绝用户 SQL/字段表达式；
- Excel 公式注入与导出转义；
- path traversal、MIME 欺骗、压缩炸弹防护；
- 数据库账号分离、Secret 不入仓库；
- 精确价格查看/导出、文件下载、权限和发布全部审计；
- SCA、SBOM、许可证和 OCI 镜像扫描；
- 管理员、高成本 command 和上传限流。

变量与 Secret 的完整清单见 `variables.md`。

## 12. 性能、可观测与恢复

### 12.1 性能门禁

- 10k 常态、50k 上限的 BOM 树、筛选、focus 和聚合；
- Dashboard/BOM 相同口径投影；
- 全项目与局部 CalculationRun；
- Excel 大文件流式预检，不与 HTTP 请求线程绑定；
- Evidence 上传/扫描/下载；
- 3–5 并发用户的 BOM 编辑、审核和发布冲突；
- 慢查询记录 query name、耗时、rows、correlation，不记录敏感参数。

### 12.2 可观测

日志、审计、Trace 分离。所有 HTTP、Outbox、Job 保持 correlation lineage。

指标至少包括 HTTP 延迟/错误、DB pool/慢查询/锁、Job backlog/oldest/retry/dead、Run 时长/obsolete、Import 行数/错误、Evidence quarantine/扫描/下载拒绝、OAuth/权限拒绝峰值、备份新鲜度。

### 12.3 恢复

- 默认接受单应用计划维护窗口；
- PostgreSQL 与 Evidence 异机备份；
- Published、EvidenceVersion、CalculationRun 和 Audit 可按版本恢复；
- 应用镜像保留稳定版本；migration forward-only；
- 每季度执行恢复演练；
- 发布前检查备份、磁盘和 migration 路径。

## 13. 交付切片

| ID | Sprint | 后端交付物 | 关键退出标准 |
|---|---:|---|---|
| BE-00 | 0 | Maven/Boot/Modulith、PG/Flyway、OpenAPI、CI | `clean verify`、空库 migration、模块验证 |
| BE-01 | 0 | 10k/50k Query Spike | 真实层级 EXPLAIN、focus、cursor 报告 |
| BE-02 | 0 | Planning Engine Spike | 电子+包装模板、确定性/property test |
| BE-03 | 0 | OAuth/Session 和 Evidence Spike | user_id/停用、扫描/下载拒绝通过 |
| BE-10 | 1 | IAM、ProjectContext、Audit、Session | 7 身份正反向、Admin 隔离、会话撤销 |
| BE-20 | 2 | BOM/Part/PartNumber、树、版本、diff/focus | AC-01/02/25/36/42，并发冲突 |
| BE-30 | 3 | Evidence、扫描、Submission/Approval | AC-19/39/40，自审/无权下载拒绝 |
| BE-40 | 4 | Facts、Template、Calendar、Engine、Run | AC-03/07/08/09/27/40/41，可复现 |
| BE-50 | 5 | SupplyAllocation、Capacity、Equipment、Import Staging | AC-11/12/13/14/28/29/45 |
| BE-60 | 6 | Risk、SupplierAction、Workbench/Focus Projection | AC-10/15/16/20/43/44/46 |
| BE-70 | 7 | Plan Publication、完整 Import、价格权限 | AC-04/05/06/17/30/34 |
| BE-71 | 7 | 安全、限流、保留、运维接口 | 威胁模型和拒绝路径通过 |
| BE-80 | 8 | 真实迁移、并发、恢复、UAT、上线 | P0/P1 为 0，恢复演练和签字完成 |

每个切片必须包含：Domain/Interface、OpenAPI、migration、允许/拒绝测试、审计、事件/Job、可观测、数据字典和运行文档。

## 14. 测试规格

### 14.1 层级

| 层 | 必测内容 |
|---|---|
| Pure Domain | Engine、状态机、Access Policy、日历、数量/产能/分配、风险规则 |
| Module Interface | 真实 migration/PostgreSQL、公开 Interface、状态/审计/事件 |
| Adapter | Feishu、Storage、Scanner、POI、Clock、ID |
| Contract | OpenAPI、Problem Details、字段 projection、ETag/cursor/idempotency |
| Concurrency | BOM 编辑、审核变化、双 PM 发布、超分配、租约、Grant 到期 |
| Performance | 10k/50k、投影、Run、Import、Evidence、3–5 并发 |
| Security | OAuth/CSRF/session、对象越权、价格/附件、上传、日志泄漏 |
| Recovery | Job 重领、Outbox 重试、migration、备份恢复、旧镜像回退 |

### 14.2 强制拒绝用例

- 项目外成员查询/修改对象；
- SuperAdmin 无 Membership 读取项目或精确价格；
- RD/PM 查询精确价格 projection；
- Staff 审核、Leader 自审、跨专业审核；
- 修改 Published BOM/Plan；
- Action Done 直接关闭风险；
- 未扫描 Evidence 提交或下载；
- 导入绕过字段权限或直接写 Published；
- 重复 SupplyAllocation；
- 过期 Grant、撤销 Session、旧 permissionVersion；
- 旧 CalculationRun 覆盖新输入；
- 非法 URL/subject 泄漏对象存在性。

### 14.3 CI 门禁

- PR：compile、unit/domain、Modulith、ArchUnit、OpenAPI breaking/drift、Flyway empty/upgrade；
- 主分支：Testcontainers Module/contract、关键并发、安全扫描、SBOM；
- 发布：完整权限矩阵、10k/50k、全量/局部 Run、Import、Evidence、备份恢复和生产 profile 校验；
- 测试报告保留 fixture、DB/engine/rule/calendar 版本和 correlation ID。

## 15. Definition of Ready

后端 Story 开始前必须具备：

- PRD 决策/AC、业务 Owner 和所属 Module；
- command/query、subject、actor、权限和拒绝路径；
- 状态迁移、不变量、版本/并发和幂等策略；
- 表 ownership、migration、保留和敏感级别；
- OpenAPI DTO、错误码和前端 fixture；
- 审计字段、领域事件、Job/远程副作用；
- 性能数据量和 SLO；
- 测试 Adapter、Clock/ID 和恢复场景。

## 16. Definition of Done

后端 Story 完成时必须满足：

- Module 和数据 owner 明确，只通过公开 Interface；
- command 的授权、状态、事务、并发、幂等和审计完整；
- enum、OpenAPI、错误码、数据库约束和前端生成类型一致；
- 无远程调用位于数据库事务；
- 无权字段在查询阶段剔除；
- 日志、事件和 Job payload 不含 Secret/敏感值；
- migration 可从空库和上一稳定版本运行；
- Pure Domain、Module、Contract、拒绝和适用并发/性能测试通过；
- 状态目录、权限矩阵、数据字典、Runbook 和 API 文档同步；
- `./mvnw clean verify`、Modulith、ArchUnit、SCA、SBOM 和 profile 门禁通过。

## 17. 跨端和基础设施未决项

以下事项必须在 Gate A/Sprint 0 形成 ADR 或契约：

1. Java 25 与企业认证镜像；PostgreSQL 18 的可用性；
2. OpenAPI 生成器、DTO nullable/optional、enum Unknown 和日期/金额格式；
3. `If-Match` 与 body `baseVersion` 的统一规则；
4. Idempotency-Key 的作用域、保留期、重放和冲突响应；
5. Focus Projection 的祖先链、Removed/Superseded 和不可泄露语义；
6. Local/S3 Evidence 上传方式、扫描 Adapter、票据和短时下载；
7. 飞书应用权限、同步频率、Leader 来源与项目角色的分离；
8. Job 退避、最大尝试、Dead 告警、管理员重试和 kill switch；
9. Projection 更新的同步/异步边界与重建策略；
10. 数据保留、RPO/RTO、备份位置和恢复责任人；
11. PLM/ERP 外部 ID、权威版本和一期导入格式；
12. 10k/50k 样本、文件容量、并发和正式性能门禁。

未决项不得通过隐式默认写进 Production Implementation。
