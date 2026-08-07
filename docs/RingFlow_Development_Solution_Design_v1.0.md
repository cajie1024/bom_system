# RingFlow 开发方案设计

**版本：** v1.0  
**日期：** 2026-08-07  
**状态：** 开发启动评审候选  
**产品基线：** PRD v1.5、交互规范 v1.9、HTML Demo v15  
**架构基线：** 技术架构 v0.1、10 人部署修订 v0.2  
**目标：** 将已确认的产品、交互和架构结论转化为可排期、可开发、可测试、可部署的实施方案

> 本文不重新解释业务需求。若实现方案与 PRD v1.5、交互规范 v1.9 或 Demo v15 已确认能力冲突，以产品决策为准并补充 ADR；研发不得因实现便利静默删除或弱化能力。

## 0. 开发结论

### 0.1 推荐实施方式

- 采用 **React SPA + Spring Boot 模块化单体 + PostgreSQL**；
- 使用一个 monorepo，前后端独立构建，生产合并为一个 `ringflow-app` 部署单元；
- 按**端到端业务切片**迭代，不按“先完成全部后端、再完成全部前端”交付；
- 先冻结核心 Module 的 Interface、状态机、数据字典和权限矩阵，再开始页面实现；
- 每个 Sprint 必须产生可在正式页面操作的业务闭环、自动化验收和审计结果；
- Demo v15 转为交互回归基线，不复用其单文件实现作为生产工程；
- 默认精简团队为 3 名研发 + 阶段性 QA，计划 17–18 周完成一期上线候选。

### 0.2 一期开发目标

一期上线必须能够完成以下主链：

```text
飞书登录与项目授权
→ 创建/导入 BOM 草稿
→ 研发维护层级、物料和证据
→ 采购维护供应、LT、产能与设备节奏
→ 普通职员提交、同专业 Leader 审核
→ 系统按 Build 倒排并创建 CalculationRun
→ Risk Room 展示系统/人工风险与影响链
→ 项目经理发起确认并发布新计划基线
→ 全过程可追溯、可回放、可恢复
```

### 0.3 不作为一期开发目标

- 实时 PLM/ERP/SRM/QMS/EAM 双向集成；
- 微服务、消息中间件、分布式缓存和多活部署；
- 供应商直接登录、完整设备资产管理、财务审批；
- AI 风险预测和历史模型训练；
- 以移动端替代桌面端完成超宽 BOM 编辑；
- 把 Demo 中的角色切换器带入生产环境。

## 1. 交付假设与团队

### 1.1 默认团队

| 角色 | 投入 | 主要职责 |
|---|---:|---|
| 技术负责人 / 全栈 | 1 人 | 架构、Module Interface、OpenAPI、计划引擎、代码评审、发布 |
| 前端工程师 | 1 人 | Design System、工作台、表格/路由/表单、前端测试 |
| 后端工程师 | 1 人 | 领域 Module、数据库、权限、导入、Evidence、后台任务 |
| QA | Sprint 1–6 为 0.5 人，后两轮 1 人 | 测试设计、自动化、权限矩阵、UAT 和发布验证 |
| 产品/业务 Owner | 每周评审 | 决策、模板/字段确认、验收和删除签字 |
| IT/安全 | 关键节点参与 | 飞书权限、服务器、备份、扫描和上线审批 |

前端工程师或技术负责人必须兼任 **RingFlow Design System Owner**，负责已确认信息密度、图标、状态、交互和能力完整性；不能出现“没有 UI 角色，所以开发自行删减页面能力”的情况。

### 1.2 工期区间

| 团队配置 | 预计工期 | 说明 |
|---|---:|---|
| 3 名研发 + 阶段性 QA | 17–18 周 | 推荐基线，包含 2 周架构验证和 2 周 UAT |
| 2 名研发 + 阶段性 QA | 22–26 周 | 前后端并行度下降，计划引擎和权限仍不能缩减 |
| 4 名研发 + 1 名 QA | 14–16 周 | 需要清晰 Module ownership，不能通过多人同时改核心模型硬压工期 |

估算基于需求已基本冻结、飞书测试应用和部署资源按时提供。外部系统实时集成、国产数据库替换或大范围 PRD 变更需重新估算。

### 1.3 工作方式

- 2 周一个 Sprint，每周一次产品演示；
- 主干开发，短生命周期分支，至少一人评审后合并；
- 每个 Story 必须关联 PRD 决策/AC、交互规范、目标页面、权限用例和自动化测试；
- 架构变化使用 ADR，产品能力删除使用产品负责人和业务 Owner 签字记录；
- “页面看起来完成”不计完成，只有真实持久化、权限、状态变化、失败反馈和测试通过才计完成。

## 2. 开发总体策略

### 2.1 垂直切片顺序

```mermaid
flowchart LR
    A["身份、项目上下文与权限"] --> B["BOM 版本、层级与物料"]
    B --> C["Evidence、提交与审核"]
    B --> D["专业事实与流程模板"]
    C --> E["计划快照与倒排引擎"]
    D --> E
    E --> F["产能与设备依赖"]
    E --> G["风险计算与解释"]
    F --> G
    G --> H["确认、发布与驾驶舱"]
    H --> I["UAT、迁移与上线"]
```

先实现依赖最少、能形成稳定标识的对象，再逐步增加计算和风险。Risk Room 不先于风险来源开发，驾驶舱不先于统一查询口径开发。

### 2.2 Interface-first 规则

核心 Module 在编码前必须先完成：

1. Interface 的 command/query、输入、结果和错误；
2. 状态机和不变量；
3. 权限与敏感字段策略；
4. 数据持久化和并发策略；
5. Interface 级验收测试；
6. OpenAPI 或领域事件契约。

Interface 是调用方和测试共同使用的开发表面。Controller、页面、导入任务和定时任务均通过 Interface 调用，禁止绕过 Module 直接改表。

### 2.3 Definition of Ready

Story 进入 Sprint 前必须具备：

- 业务对象和稳定 ID；
- 字段字典、必填规则和来源；
- 角色 × 职级 × 状态的允许/拒绝动作；
- 正常、无数据、失败、冲突和无权限交互；
- 对应 Demo 位置或交互草图；
- 验收场景和测试数据；
- 是否影响历史版本、审计、Evidence 和重算。

### 2.4 Definition of Done

Story 完成必须同时满足：

- 前后端真实联调，不使用最终无法替换的静态占位；
- 页面、API、导入、导出和附件权限一致；
- 成功、错误、无权限、并发冲突和空状态均有反馈；
- 数据库 migration、审计事件和日志完成；
- Interface 测试、前端行为测试和相关 E2E 通过；
- OpenAPI、数据字典、权限矩阵和操作说明更新；
- v15 能力回归无非预期删除；
- 产品/业务 Owner 在 Sprint 演示中验收。

## 3. 工程方案

### 3.1 仓库结构

```text
ringflow/
  apps/
    web/
      src/
        app/
        pages/
        features/
        entities/
        shared/
      tests/
    server/
      src/main/java/com/ringflow/
        identityaccess/
        projectcontext/
        bom/
        professionalfacts/
        planning/
        capacity/
        equipment/
        risk/
        publication/
        evidence/
        audit/
        workbench/
        integration/
      src/test/
  contracts/
    openapi/
    events/
  database/
    migrations/
    fixtures/
  e2e/
    specs/
    fixtures/
  deploy/
    compose/
    scripts/
    runbooks/
  docs/
    adr/
    data-dictionary/
    permissions/
    acceptance/
```

### 3.2 构建产物

- 前端输出静态资源；
- 后端 Maven 构建时将已构建前端资源装入 Spring Boot artifact；
- 生产输出一个版本化 OCI 镜像或可执行 JAR；
- 镜像标签包含 release 版本和 commit SHA；
- 数据库 migration 随后端版本发布；
- OpenAPI 文档和 TypeScript 客户端由同一契约生成。

### 3.3 环境

| 环境 | 用途 | 数据 |
|---|---|---|
| Local | 单人开发和快速测试 | Docker PostgreSQL、Fake Feishu、本地文件 Adapter |
| Integration | 合并后自动部署、接口与 E2E | 合成 fixture，可反复重置 |
| UAT | 业务验收、权限和真实 Excel 验证 | 脱敏业务样本，不允许随意重置 |
| Production | 10 人正式使用 | 正式飞书、备份、审计和受控运维 |

Integration 与 UAT 不得连接生产飞书应用、生产数据库或生产 Evidence 目录。

### 3.4 配置与功能开关

- 配置按环境注入，不进入代码仓库；
- 飞书 App Secret、数据库和备份凭证进入企业密钥系统或受控环境变量；
- Demo 角色切换、fixture 重置、synthetic evidence 只在 `demo/test` profile 开启；
- 功能开关只用于未完成能力隔离和灰度，不允许长期保留两套业务规则；
- 每个开关必须有 Owner、启用环境和删除日期。

## 4. 前端开发设计

### 4.1 页面与 Feature

| 页面 | Feature | 首要能力 |
|---|---|---|
| 项目总览 | `dashboard` | 物料/设备双视角、齐套解释、需要我处理、上下文跳转 |
| BOM 控制塔 | `bom-planning`、`bom-structure`、`capacity`、`equipment` | 四工作模式、层级、筛选、倒排、产能、设备节奏 |
| Risk Room | `risk-room` | 全量开放风险、人工风险、双轨流程、证据和行动 |
| 成员与权限 | `access-admin` | 飞书成员、项目角色、职级、临时授权和审计 |
| 物料/料号表单 | `material-master` | 名称、描述、规格、规则、重复校验、申请与审核 |
| 计划与发布 | `plan-publication` | 五态、差异、确认、发布和历史 |

角色不生成独立页面副本。相同页面消费服务端 capability 后显示允许动作、只读字段和拒绝原因。

### 4.2 共享 UI Module

| Module | Interface | 实现责任 |
|---|---|---|
| `RouteContext` | `parse(url)`、`build(target)` | Project、Build、模式、对象 ID 的编解码、恢复和空关系处理 |
| `CapabilityGate` | `can(action, object)` | 只消费后端权限结果，决定按钮显示/禁用及解释 |
| `RingFlowDataGrid` | columns、tree、selection、focus | 虚拟化、键盘、固定表头、树展开、焦点定位和加载状态 |
| `ObjectInspector` | object、sections、actions | 统一右侧检查器、保存/提交/审核和未保存保护 |
| `StatusBadge` | axis、value | 风险、就绪、执行、数据完整度四轴视觉语义 |
| `EvidenceWorkspace` | subject、capabilities | 列表、上传、草稿、提交、审核、退回和下载 |
| `AsyncFeedback` | jobId、state | 导入/重算进度、取消条件、成功/失败和重试 |

这些 Module 应保持小 Interface 和统一 Implementation，避免每个页面自行实现弹窗、权限和状态色。

### 4.3 URL 契约

生产路由建议：

```text
/projects/:projectId/dashboard?build=:buildId&view=material|equipment&focus=:objectId
/projects/:projectId/bom?bomVersion=:id&build=:id&mode=schedule|bom|capacity|equipment&focusOccurrence=:id
/projects/:projectId/risks?build=:id&risk=:riskId&focus=:objectId
/admin/members?user=:userId
```

要求：

- URL 使用稳定 ID，不使用显示名称；
- 选中的物料、风险和设备必须恢复到具体对象并滚动聚焦；
- 无关联对象时显示明确空关系，不能默认跳到第一项；
- 浏览器前进后退恢复工作模式、筛选和选中对象；
- 表格列宽、临时展开和未提交表单不必全部进入 URL；
- 旧链接指向已 Superseded/Removed 对象时显示历史状态和可用迁移入口。

### 4.4 状态管理

- URL：可分享和可恢复的项目/Build/模式/筛选/焦点；
- TanStack Query：服务端查询、缓存、失效、任务轮询和 mutation；
- React Hook Form：当前表单草稿；
- Local state：抽屉、选中 tab、临时展开；
- 不引入通用 Redux 业务仓库；
- 不在前端计算最终权限、计划、RiskLevel 或齐套率。

### 4.5 大 BOM 策略

- 服务端筛选、排序和权限投影；
- 首屏只取当前层、祖先链和可见列；
- 树按父节点/目标路径加载；
- 10k occurrence 使用行虚拟化；
- 目标跳转先查询 ancestor path，再展开并滚动到稳定 occurrence ID；
- 管理聚合行与 occurrence 行使用不同 DTO，聚合行禁止作为编辑/审批对象；
- 组合筛选至少覆盖父级总成、类别、风险、采购 Owner 和关键词。

## 5. 后端 Module 开发设计

### 5.1 Module 依赖规则

```mermaid
flowchart TD
    IA["Identity & Access"]
    PC["Project Context"]
    BOM["BOM Versioning"]
    PF["Professional Facts"]
    EV["Evidence"]
    PE["Planning Engine"]
    CO["Calculation Orchestration"]
    CA["Capacity"]
    EQ["Equipment"]
    RI["Risk"]
    PU["Plan Publication"]
    WQ["Workbench Query"]
    AU["Audit"]

    PC --> BOM
    BOM --> PF
    BOM --> PE
    PF --> PE
    PE --> CO
    CA --> CO
    EQ --> CO
    CO --> RI
    CO --> PU
    RI --> WQ
    PU --> WQ
    BOM --> WQ
    EV -. "对象引用" .-> BOM
    IA -. "授权 Interface" .-> PC
    AU -. "追加审计" .-> PC
```

图中箭头表示业务依赖方向。Identity & Access、Evidence、Audit 通过稳定 Interface 被调用，不允许反向依赖具体业务页面。

### 5.2 核心 Interface 草案

#### Identity & Access

```java
AuthorizationDecision authorize(AuthorizationRequest request);
EffectiveCapabilities capabilities(CapabilityQuery query);
MemberSyncResult synchronize(EnterpriseDirectorySnapshot snapshot);
```

不变量：默认拒绝；SuperAdmin 不自动获得项目数据；离职/停用撤销新会话；Leader 不得审核本人或其他专业提交。

#### BOM Versioning

```java
BomDraftId createDraft(CreateBomDraft command, ActorContext actor);
BomCommandResult apply(BomDraftCommand command, ActorContext actor);
BomValidationResult validate(BomDraftId draftId);
BomDiff compare(BomVersionId from, BomVersionId to);
BomVersionId publish(PublishBom command, ActorContext actor);
```

不变量：Published 不可变；只有研发可修改 occurrence；所有修改带基础版本；删除保留历史；聚合行不可作为 command 目标。

#### Professional Facts

```java
FactVersionId record(ProfessionalFactCommand command, ActorContext actor);
SubmissionId submit(CompletionSubmission command, ActorContext actor);
ReviewResult review(ReviewSubmission command, ActorContext reviewer);
```

不变量：FactType 决定 OwnerRole；普通职员提交、同专业 Leader 审核；提交人不能自审；审核绑定事实和 Evidence 版本。

#### Planning Engine

```java
CalculationResult calculate(PlanningInputSnapshot input);
```

不变量：无数据库/网络 I/O；相同输入与规则版本结果可复现；Unknown/缺失数据不能静默变绿；日历和时区显式传入。

#### Calculation Orchestration

```java
CalculationRunId request(RecalculationCommand command, ActorContext actor);
CalculationRunStatus status(CalculationRunId runId);
CancelResult cancel(CancelCalculation command, ActorContext actor);
```

不变量：幂等；旧输入任务可 Obsolete；结果与输入快照绑定；局部变化只计算依赖范围。

#### Risk

```java
RiskEvaluationSet evaluate(CalculationResult result);
RiskId report(ManualRiskCommand command, ActorContext actor);
ActionResult completeAction(CompleteRiskAction command, ActorContext actor);
RiskDecision accept(AcceptRisk command, ActorContext actor);
```

不变量：Action Done 只触发重算；系统风险不能直接人工关闭；人工高风险需确认；风险保存触发规则、偏差、环节和影响链。

#### Evidence

```java
UploadTicket requestUpload(EvidenceUploadRequest request, ActorContext actor);
EvidenceVersionId activate(ActivateEvidence command);
SubmissionId submit(EvidenceSubmission command, ActorContext actor);
ReviewResult review(EvidenceReview command, ActorContext reviewer);
DownloadGrant authorizeDownload(EvidenceDownloadRequest request, ActorContext actor);
```

不变量：隔离区文件未扫描不能 Active；EvidenceVersion 不可覆盖；下载每次重新授权；审核绑定 occurrence、Build 和业务版本。

### 5.3 Module 开发顺序

| 顺序 | Module | 依赖 | 首个可验收结果 |
|---:|---|---|---|
| 1 | Identity & Access | 飞书 Adapter/Fake | 登录、项目成员、角色与拒绝路径 |
| 2 | Project Context | Identity | Project、Build、Gate、URL 上下文 |
| 3 | BOM Versioning | Project | 10k 树、草稿 CRUD、差异与发布保护 |
| 4 | Evidence + Audit | Identity、BOM | occurrence 上传、提交、审核、下载审计 |
| 5 | Professional Facts | BOM、Evidence | LT/完成事实提交与 Leader 审核 |
| 6 | Planning Engine | BOM、Facts、Calendar | 分类模板倒排和可复现 CalculationResult |
| 7 | Calculation Orchestration | Engine | 后台 run、进度、局部重算和重试 |
| 8 | Capacity + Equipment | BOM、Facts | 跨 Build 产能、设备六节点与依赖 |
| 9 | Risk | Calculation、Equipment | 四轴、人工风险、双轨和行动重算 |
| 10 | Publication + Workbench | 全部核心 | 确认发布、驾驶舱、四模式统一口径 |
| 11 | Integration | 各 command Interface | Excel 预检与版本化导入 |

## 6. 数据库实施设计

### 6.1 Schema 分组

一期使用一个 PostgreSQL 数据库，按 Module 划分表名/Schema ownership，不允许跨 Module 任意写表。

| Module | 核心表 |
|---|---|
| Identity | `tenant`、`user_identity`、`platform_role`、`project_membership`、`project_role_assignment`、`reviewer_assignment`、`temporary_grant`、`permission_snapshot`、`user_session` |
| Project | `project`、`build`、`gate`、`business_calendar`、`calendar_day` |
| BOM | `part`、`part_number_rule`、`part_number_request`、`bom_version`、`bom_occurrence`、`alternate_relation` |
| Workflow/Facts | `workflow_template_version`、`workflow_node_definition`、`workflow_instance`、`workflow_task`、`professional_fact_version`、`completion_submission`、`approval` |
| Planning | `project_plan_version`、`plan_unit`、`calculation_run`、`calculation_input_ref`、`task_schedule_result` |
| Supply/Capacity | `supplier`、`supply_route`、`lt_version`、`supply_line`、`supply_allocation`、`capacity_profile`、`capacity_check_result` |
| Equipment | `equipment_requirement`、`equipment_checkpoint`、`equipment_stage_record`、`equipment_material_link` |
| Risk | `risk_evaluation`、`manual_risk`、`supplier_action`、`risk_action`、`risk_acceptance` |
| Evidence/Audit | `evidence`、`evidence_version`、`object_evidence_link`、`audit_event` |
| Integration | `import_batch`、`import_row`、`import_error`、`source_snapshot`、`outbox_event`、`background_job` |

### 6.2 通用字段

业务表至少考虑：

```text
id, tenant_id, created_at, created_by,
updated_at, updated_by, row_version,
status, effective_from, effective_to
```

外部事实增加：

```text
source_system, external_id, source_version,
observed_at, imported_at, confirmed_by, evidence_id
```

时间在数据库统一使用带时区时间戳；业务日期使用 date + business_calendar_id，不以浏览器 Date 推断工作日。

### 6.3 关键约束

- `tenant_key + user_id` 唯一；
- 一个项目至少保留一名有效 PM 或按业务规则阻止无负责人状态；
- 最后一名 SuperAdmin 不可停用/降权；
- Published/Superseded BOM 和计划版本由数据库/Module 双重禁止更新；
- `bom_version_id + occurrence_path` 唯一；
- 审批人不得等于提交人；
- 一个有效事实在相同对象、FactType 和适用区间内不得无规则重叠；
- SupplyAllocation 数量不得超过有效 SupplyLine 可分配数量；
- Evidence 激活前必须有 hash、scan_result 和存储 ID；
- CalculationRun 输入哈希、引擎版本和规则版本不可为空；
- 审计表仅追加，生产业务账号无 update/delete 权限。

### 6.4 Migration 规则

- `V001__baseline.sql` 起按顺序提交 Flyway migration；
- migration 与相应代码在同一 PR；
- 已进入 Integration/UAT/Production 的 migration 禁止修改；
- 删除列采用“停止写入 → 数据迁移 → 停止读取 → 后续版本删除”；
- 大表索引和数据回填分步执行；
- CI 验证空库建库和上一稳定版本升级两条路径。

## 7. REST 与 OpenAPI 设计

### 7.1 端点分组

以下为首轮契约范围，不是完整字段清单：

```text
GET  /api/session
GET  /api/projects
GET  /api/projects/{projectId}/context

GET  /api/projects/{projectId}/bom-versions
POST /api/projects/{projectId}/bom-drafts
POST /api/bom-drafts/{draftId}/commands
POST /api/bom-drafts/{draftId}:validate
POST /api/bom-drafts/{draftId}:submit
POST /api/bom-drafts/{draftId}:publish
GET  /api/bom-versions/{versionId}/occurrences
GET  /api/bom-versions/{versionId}/occurrences/{id}/focus

POST /api/facts
POST /api/completion-submissions
POST /api/completion-submissions/{id}:approve
POST /api/completion-submissions/{id}:return

POST /api/calculation-runs
GET  /api/calculation-runs/{id}
POST /api/calculation-runs/{id}:cancel

GET  /api/projects/{projectId}/risks
POST /api/manual-risks
POST /api/risk-actions/{id}:complete
POST /api/risks/{id}:accept

POST /api/evidence/uploads
POST /api/evidence/{id}:activate
POST /api/evidence/{id}:submit
POST /api/evidence/{id}:review
POST /api/evidence/{id}/download-grants

GET  /api/projects/{projectId}/workbench
GET  /api/admin/members
POST /api/admin/project-role-assignments
POST /api/admin/temporary-grants
```

### 7.2 请求规则

- command 请求包含 `actorProjectRole`、业务版本或 `If-Match`；服务端从会话获得真实 user_id，不接受客户端伪造；
- 导入、重算、提交和发布支持 `Idempotency-Key`；
- 搜索与表格查询使用 cursor、limit、sort 和受控 filter；
- 日期采用 ISO 8601 完整年份；工作日计算只接受 Calendar ID；
- 文件二进制不经过普通 JSON API，先取得上传票据；
- 所有 command 响应返回新版本、审计 ID、受影响对象和是否触发重算。

### 7.3 响应规则

页面查询建议返回：

```json
{
  "data": {},
  "context": {
    "projectId": "...",
    "buildId": "...",
    "dataVersion": "...",
    "calculationRunId": "..."
  },
  "capabilities": {
    "allowedActions": [],
    "fieldAccess": {},
    "deniedReasons": {}
  }
}
```

敏感价格无权限时不出现在 `data`，不能用 `null` 暗示存在。错误使用统一 Problem Details，至少含 `code`、`title`、`detail`、`correlationId`、`fieldErrors` 和可选 `recoveryAction`。

### 7.4 并发与幂等

- 草稿 command 使用 `baseVersion`/`If-Match`；
- 冲突返回 409、当前版本和差异查询地址；
- 重复 Idempotency-Key 返回原 command 结果，不重复创建版本/作业；
- Leader 审核时再次检查提交版本和 EvidenceVersion；
- 发布在一个数据库事务内校验确认、写新基线、取代旧基线并追加 Outbox；
- 文件上传 ticket、下载 grant 和 OAuth state 均有短时有效期。

## 8. 关键状态机实施

### 8.1 计划版本

```text
Forecast → Draft → PendingConfirmation → Published → Superseded
              ↑          ↓ Returned
              └──────────┘
```

- Forecast 可由重算产生但不覆盖 Published；
- Draft 只有项目经理维护项目计划；专业事实仍由对应角色维护；
- Pending 后冻结提交快照；
- 所需专业确认完成后 PM 才能发布；
- Published 只读，新变更创建新 Draft。

### 8.2 专业完成

```text
Draft → InProgress → SubmittedForReview → ApprovedComplete
                         ↓ Returned ─────→ InProgress
InProgress → Waived / Cancelled（需权限、原因、期限和审计）
```

到达计划日期不自动变成高风险。未提交按执行状态和计划偏差评估；SubmittedForReview 使用 Review SLA；只有 ApprovedComplete 才满足完成门禁。

### 8.3 Evidence

```text
Requested → UploadedToQuarantine → Scanning → Active
                                      └──────→ Rejected
Active → Superseded / Revoked
```

Evidence 的业务提交/审核与文件安全状态分开：文件 Active 后才能提交业务审核，审核通过不改变底层文件哈希。

### 8.4 风险

```text
Open → InProgress → PendingRecalculation → Closed
  └→ AcceptedUntil → Open（到期）
Closed → Reopened（事实变化或规则变化）
```

系统风险的 Closed 来自最新 CalculationRun；人工风险由授权人确认关闭。高/中/低和 Unknown 与行动状态分别保存。

### 8.5 导入

```text
Uploaded → Prechecking → PrecheckFailed
                    └→ ReadyForConfirmation → Confirmed → Applied
                                              └→ Cancelled
```

Precheck 不写正式业务表；Applied 通过正式 Module command 创建草稿/事实版本。

## 9. Sprint 开发计划

### 9.1 Gate A：开发启动确认，1 周，可与 Sprint 0 前半并行

交付：

- D-01–D-32、AC-01–AC-46 评审状态；
- 权限矩阵、数据字典、六类流程模板和设备 Excel 8 列映射；
- 飞书测试应用、UAT/生产基础设施、备份位置；
- v15 能力差异表冻结；
- 团队、Owner 和验收节奏确认。

未完成项必须有 Owner 和截止日期；涉及身份、数据主键和模板的缺项阻止相关开发。

### 9.2 Sprint 0：工程与技术验证，第 1–2 周

开发：

- monorepo、React/Spring Boot/PostgreSQL/Flyway/OpenAPI；
- Local Compose、Integration CI、统一错误和 correlation ID；
- Spring Modulith 依赖验证；
- Fake Feishu 和本地 Evidence Adapter；
- 10k/50k BOM 查询 + 前端虚拟滚动 Spike；
- 电子料/包装料计划引擎 Spike；
- Evidence 隔离上传与扫描 Adapter Spike。

退出条件：四个 Spike 有数据和测试结果；脚手架、依赖大版本和 Module 包结构冻结。

### 9.3 Sprint 1：身份、项目与页面框架，第 3–4 周

开发：

- 飞书 OAuth、User/tenant 映射、会话；
- ProjectMembership、ProjectRoleAssignment、职级/审核人、SuperAdmin；
- 项目、Build、Gate、业务日历基本维护；
- AppShell、顶部上下文、路由恢复、CapabilityBanner；
- Audit 追加和权限正反向测试。

演示闭环：不同飞书 user_id 登录；管理员配置项目角色；普通成员只能进入授权项目；SuperAdmin 无项目成员关系时看不到业务数据。

### 9.4 Sprint 2：BOM 版本、层级与物料，第 5–6 周

开发：

- BOM 版本、occurrence、稳定 path、草稿 command；
- 树加载、收折、组合筛选、对象精确定位；
- 物料名称、描述、规格、分类和模块；
- 料号规则、申请、重复校验、研发 Leader 审核；
- 版本差异和 Published 只读保护；
- 10k occurrence 性能基线。

演示闭环：研发新增/编辑/删除草稿 occurrence；采购/PM 被服务端拒绝；跳转精确定位物料；包装与电子分类可区分。

### 9.5 Sprint 3：Evidence 与完成审核，第 7–8 周

开发：

- Evidence 隔离上传、哈希、扫描、版本和下载；
- occurrence/Build/业务版本关联；
- 普通职员保存草稿、提交；Leader 审核/退回；
- 禁止自审、跨专业审核和旧版本审核；
- EvidenceWorkspace、文件错误和进度反馈；
- 上传/下载/替换/撤销审计。

演示闭环：研发普通职员上传并提交 PCBA 证据；研发 Leader 审核；采购和 PM 只读；替换文件后旧审核失效。

### 9.6 Sprint 4：专业事实与计划倒排，第 9–10 周

开发：

- 电子/EE、结构/外观、包装、PCBA、电池模板版本；
- 研发/采购逐节点 LT、计划/承诺/实际和来源；
- BusinessCalendar 和工作日计算；
- PlanningInputSnapshot、纯 Planning Engine；
- CalculationRun、后台作业、局部重算、进度和失败；
- BOM 计划倒排表、KPI 筛选和对象检查器。

演示闭环：Build 日期或 LT 变化创建新 Run；包装不出现电子料 DFM 链；相同输入可复现；缺失数据为 Unknown 而不是绿色。

### 9.7 Sprint 5：供应、产能与设备，第 11–12 周

开发：

- 供应路线、库存/订单/在途、SupplyAllocation；
- 逐物料产能、共享资源、良率、预留和跨 Build 矩阵；
- 设备六节点、LT、计划/实际、前置依赖；
- 方案确认、下单、到货、安装、参数验收、量产放行专用 command；
- 设备附件台账、物料反向定位；
- 设备报价 Excel 8 列 Staging 和预检。

演示闭环：采购更新供应和设备节点；研发提交参数验收证据；设备延误只影响关联 PlanUnit；下单必须有关联订单记录。

### 9.8 Sprint 6：风险与驾驶舱，第 13–14 周

开发：

- 风险四轴、系统/人工来源、高/中/低/Unknown；
- 内部业务流程与供应商动作双轨；
- 人工风险上报和高风险确认；
- Action、接受到期、重新打开和最新重算关闭；
- 项目总览物料/设备双视角、齐套解释、需要我处理；
- BOM、Risk Room、设备的对象级双向跳转。

演示闭环：Action 完成后风险仍等待重算；无开放风险物料不显示风险按钮；设备视角隐藏无关物料区域；从驾驶舱直接定位具体物料/设备/风险。

### 9.9 Sprint 7：确认发布、导入与系统加固，第 15–16 周

开发：

- 计划五态、差异、专业确认、退回和发布门禁；
- BOM/报价/设备 Excel 完整导入流程、错误下载和幂等重试；
- 价格字段级权限、临时授权、导出和审计；
- 浏览器键盘/焦点、移动摘要、空状态和未保存保护；
- 性能、安全、备份和恢复脚本；
- v15 全能力点击矩阵。

演示闭环：PM 创建草稿，采购/研发确认后发布；并发修改返回 409；无价格权限的响应不存在精确值；导入错误可修复重试。

### 9.10 Sprint 8：UAT 与上线，第 17–18 周

工作：

- 17 个 PRD 验收场景和交互场景全量 UAT；
- 真实设备报价与脱敏 BOM 导入演练；
- 10k/50k BOM、并发发布、后台重算和文件容量验证；
- 权限对账、漏洞和依赖扫描；
- 备份恢复、迁移、回退和运维演练；
- 用户培训、操作手册、管理员手册和上线签字；
- 小范围试运行后切换 10 名正式用户。

退出条件：P0/P1 缺陷为 0；P2 有批准的规避方案；恢复演练通过；产品、业务、IT 和安全签字。

## 10. 测试方案

### 10.1 测试金字塔

| 层级 | 内容 | 执行频率 |
|---|---|---|
| 纯领域测试 | Planning Engine、状态机、权限决策、日历、风险规则 | 每次提交 |
| Module Interface 测试 | command/query、PostgreSQL、事件、拒绝路径 | 每次 PR |
| 契约测试 | OpenAPI、错误、DTO、敏感字段缺失 | 每次 PR |
| 前端行为测试 | 表单、表格、路由、权限、焦点、未保存保护 | 每次 PR |
| E2E 冒烟 | 登录、BOM、Evidence、倒排、Risk、发布 | 合并后 |
| E2E 全量 | 全角色、全对象、全状态、v15 能力矩阵 | 每晚/发布前 |
| 性能与安全 | 10k/50k、导入、扫描、权限、恢复 | Sprint 0/7/8 |

### 10.2 必测矩阵

权限维度至少覆盖：

```text
角色：PM / Procurement / RD / SuperAdmin
× 职级：Staff / Leader
× 对象状态：Draft / Pending / Published / Superseded
× 动作：View / Edit / Import / Upload / Submit / Review / Publish / Export
× 数据：普通字段 / 精确价格 / 敏感附件
× 结果：允许 / 禁用且解释 / 服务端 403 / 审计
```

每个允许用例至少有对应拒绝用例。只测试按钮隐藏不算权限测试，必须断言 API 响应和敏感字段。

### 10.3 计划引擎测试集

- 时区、节假日、补班、供应商日历；
- 串行、并行、汇合和 N/A；
- EE、结构、包装、PCBA、电池模板差异；
- 设备依赖、豁免和到期；
- LT Estimate/Committed/Actual 优先级；
- 缺失、过期、冲突输入；
- 相同快照可复现、规则升级不覆盖旧 Run；
- 局部变化只重算受影响 PlanUnit；
- SubmittedForReview 与 ApprovedComplete 的风险差异。

### 10.4 E2E 追溯

测试用例命名包含 PRD AC，例如：

```text
AC-37-RD-STAFF-edit-bom-draft
AC-39-RD-LEADER-review-completion
AC-43-PM-report-manual-high-risk
AC-45-PROC-equipment-order-action
AC-46-dashboard-material-equipment-parity
```

CI 输出 AC 覆盖报告，未映射的 AC 阻止发布候选构建。

### 10.5 缺陷等级

| 等级 | 定义 | 上线要求 |
|---|---|---|
| P0 | 数据丢失、越权、基线破坏、无法登录/发布 | 必须为 0 |
| P1 | 主业务链无法完成、重算错误、Evidence/审核失效 | 必须为 0 |
| P2 | 有规避方案的非核心错误、局部交互问题 | 需 Owner 批准并排期 |
| P3 | 文案、轻微视觉和体验优化 | 可进入后续迭代 |

## 11. CI/CD 与发布方案

### 11.1 Pull Request 门禁

每个 PR 自动执行：

- 前端 lint、format、typecheck、unit、build；
- 后端 compile、unit、Module verification、Testcontainers integration；
- Flyway 空库和升级验证；
- OpenAPI breaking-change 检查和客户端生成一致性；
- 关键 E2E 冒烟；
- 依赖/密钥/容器扫描；
- 能力差异和 AC 追溯检查。

### 11.2 发布流水线

```text
Merge main
→ Integration 自动部署
→ E2E/迁移/扫描
→ 生成 Release Candidate
→ UAT 手工批准
→ 检查备份和 migration
→ 生产维护窗口部署
→ 冒烟 + 数据核对
→ 发布确认或应用版本回退
```

数据库 migration 采用 forward-only。应用回退时必须兼容已执行的新 migration；不可把“回滚数据库”当作日常发布策略。

### 11.3 版本策略

- 产品版本：`1.0.0-rc.N` → `1.0.0`；
- 数据库 migration 独立递增；
- OpenAPI `info.version` 与产品版本同步；
- WorkflowTemplate、RuleSet、BusinessCalendar 和 ImportTemplate 各自有业务版本；
- 任何 CalculationRun 保存使用的上述版本，不依赖当前最新配置。

## 12. 初始数据与迁移

### 12.1 初始配置

上线前导入/配置：

- 飞书租户与首名 SuperAdmin；
- 10 名用户、项目成员关系、项目角色和审核人；
- Ring X1 项目、EVT/DVT1/DVT2/PVT Build；
- 企业/工厂业务日历；
- 六类 WorkflowTemplate；
- 风险规则、Review SLA、料号规则；
- 设备报价 8 列模板和 BOM 导入模板；
- Evidence 类型、大小和扩展名策略。

### 12.2 原始文件使用

- `标准设备报价.xlsx` 作为设备报价导入模板和 UAT fixture 来源；
- 原始 BOM/报价文件先存 Evidence，再进入 ImportBatch；
- 不通过人工 SQL 把 Excel 直接写入正式表；
- 所有转换保留源文件哈希、行号、原始值、标准值和确认人；
- Demo fixture 与生产数据完全隔离，不允许 synthetic 数据进入正式统计。

### 12.3 首次上线迁移步骤

1. 冻结并备份原始文件；
2. 在 UAT 完成模板预检和错误修复；
3. 创建正式项目、Build、日历和成员；
4. 导入 BOM/报价为草稿；
5. 研发、采购分别确认自己的事实；
6. 创建首次 CalculationRun；
7. 核对关键物料、齐套率和风险；
8. PM 完成首次计划确认并发布；
9. 保存对账报告和签字证据。

## 13. 安全开发要求

- OAuth 使用 state + PKCE，回调和 token 交换仅在服务端；
- 浏览器使用 Secure/HttpOnly/SameSite 会话 Cookie；
- 所有 command 服务端鉴权，前端 capability 只改善体验；
- 参数、文件名、Excel 单元格和导出内容均做输入/公式注入防护；
- Evidence 上传采用扩展名白名单、真实文件类型、大小、哈希和扫描；
- 日志、Problem Details、埋点和前端缓存不含 token、手机号、邮箱和精确价格；
- 精确价格查询、下载和导出使用专用投影和审计；
- 数据库 API、migration、备份账号分离；
- 审计事件不可由业务账号修改；
- 每个 Sprint 至少进行一次权限拒绝路径和依赖漏洞复核。

## 14. 10 人部署落地

一期生产部署：

```text
ringflow-app
  = React 静态页面
  + Spring Boot API
  + 后台任务

PostgreSQL 18
Evidence Storage（企业对象存储或本地受控目录）
Off-host Backup
```

默认资源：

- 复用企业 PostgreSQL/对象存储：应用服务器 2–4 vCPU、8 GB；
- 全部一体机：4 vCPU、16 GB、300 GB SSD；
- 不部署 Kubernetes、Redis、消息队列和 Elasticsearch；
- 允许发布维护窗口 5–15 分钟；
- 默认 RPO 4 小时、RTO 4–8 小时，需业务确认；
- UAT 使用独立小环境，禁止在生产验证 migration 或 fixture。

应用和后台任务虽同进程部署，但保持不同线程池、数据库连接配额和持久化作业状态。未来作业影响在线请求时，可在不修改业务 Module Interface 的情况下拆出 Worker。

## 15. 评审与变更治理

### 15.1 每周评审

每周只评审可操作结果：

- 角色是谁；
- 在哪个项目/Build/对象；
- 做了什么 command；
- 数据和状态如何变化；
- 谁能审核或被拒绝；
- 是否产生 Evidence、CalculationRun、Risk 和 Audit；
- 能否从相关页面往返定位具体对象。

不以静态截图或讲解代替交互验证。

### 15.2 能力删除门禁

若页面拥挤或工期紧张：

1. 先记录拟调整能力、来源版本和影响角色；
2. 提供拆页、渐进披露、延期或删除方案；
3. 产品负责人和业务 Owner 选择并签字；
4. 更新 PRD、交互规范、能力差异表和测试；
5. 未签字前保持现有能力。

研发不得以“低频”“10 人使用”“页面太挤”自行删除功能。

### 15.3 ADR 清单

开工时至少建立：

- ADR-001 React SPA 与单应用部署；
- ADR-002 Spring Boot 模块化单体；
- ADR-003 PostgreSQL 与 BOM 树建模；
- ADR-004 REST/OpenAPI 契约；
- ADR-005 飞书身份与服务端会话；
- ADR-006 Planning Engine 纯计算 Interface；
- ADR-007 PostgreSQL 作业队列与事务事件；
- ADR-008 Evidence 本地/S3 Adapter；
- ADR-009 Published 版本不可变；
- ADR-010 前端 capability 与敏感字段投影。

## 16. 风险与缓解

| 风险 | 等级 | 早期信号 | 缓解 |
|---|---|---|---|
| PRD 很完整但数据字典未冻结 | 高 | 同字段多种命名/类型 | Gate A 冻结核心对象和枚举 |
| 飞书权限申请延迟 | 高 | Sprint 1 仍只有模拟登录 | Sprint 0 即提交申请，Fake Adapter 保证开发不中断 |
| 计划引擎规则不断变化 | 高 | 页面中出现手工日期补丁 | 纯快照 Interface、规则版本、业务案例先行 |
| 大 BOM 表格性能不足 | 高 | 1k 行已卡顿 | Sprint 0 用 10k/50k 真实层级 Spike |
| 权限只做在前端 | 高 | API 直接返回价格/允许越权 command | Module authorize、响应投影、反向测试 |
| Evidence 上传被当作普通附件 | 高 | 无哈希/扫描/版本 | Sprint 3 前完成安全状态机和 Adapter |
| UI 重构再次丢能力 | 高 | 新页面按钮/入口变少 | v15 点击矩阵、Design System Owner、删除门禁 |
| 3 名研发同时修改核心模型 | 中 | 冲突和循环依赖增多 | Module ownership、Interface 先行、Spring Modulith 验证 |
| 10 人规模被误解为无需备份 | 高 | 数据/附件仅在单机 | 异机备份、恢复演练、RPO/RTO 签字 |
| UAT 才首次使用真实 Excel | 高 | 导入映射大量返工 | Sprint 0/5 使用原始报价样本持续测试 |

## 17. 交付物清单

### 17.1 代码与运行物

- React 前端、Spring Boot 后端、数据库 migration；
- OpenAPI 契约与生成客户端；
- Local/Integration/UAT/Production 配置模板；
- 单应用镜像/JAR 和部署脚本；
- 备份、恢复、健康检查和发布回退脚本；
- 初始 WorkflowTemplate、RuleSet 和 ImportTemplate。

### 17.2 文档

- ADR；
- 数据字典和 ER 图；
- 权限与敏感字段矩阵；
- 状态机和流程模板；
- OpenAPI/错误码/事件契约；
- 测试策略、AC 追溯和 UAT 记录；
- 部署、备份、恢复和运维手册；
- 普通用户、Leader、PM、管理员操作手册。

### 17.3 质量证据

- 单元/Module/契约/E2E/性能/安全报告；
- v15 能力差异回归结果；
- 角色权限正反向测试报告；
- 10k/50k BOM 性能报告；
- 设备报价与 BOM 导入对账；
- 备份恢复演练记录；
- 产品、业务、IT 和安全上线签字。

## 18. 开发启动清单

以下项目全部完成即可正式开始 Sprint 0：

- [ ] 确认 3 人研发 + QA 投入和 Module ownership；
- [ ] 确认 Java/Spring Boot/PostgreSQL 技术基线；
- [ ] 确认 v15 是能力与交互回归基线；
- [ ] 指定 Design System Owner；
- [ ] 获取飞书测试应用和权限申请 Owner；
- [ ] 确认 UAT/生产服务器、数据库、Evidence 和异机备份方案；
- [ ] 冻结权限矩阵、核心数据字典和流程模板评审时间；
- [ ] 提供脱敏真实 BOM 和设备报价样本；
- [ ] 确认 RPO、RTO、维护窗口和数据保留要求；
- [ ] 建立 Sprint 演示、缺陷分级和上线签字机制。

## 19. 建议的启动决策

建议本轮评审先批准：

1. 17–18 周、Sprint 0–8 + Gate A 的交付节奏；
2. 3 名研发 + 阶段性 QA 的默认团队；
3. 身份/项目 → BOM → Evidence/审核 → 计划 → 产能/设备 → 风险/发布的开发顺序；
4. Module Interface、权限矩阵、状态机和 AC 测试先于页面实现；
5. 单应用部署，但代码内部保持深 Module 和可拆 Adapter；
6. v15 能力只增不减，任何删减必须显式签字。

批准后，第一批实际开发任务应是：建立仓库和 CI、冻结核心数据字典、创建飞书测试应用、准备真实 10k BOM fixture、实现 Planning Engine 与 Evidence 两个技术 Spike。
