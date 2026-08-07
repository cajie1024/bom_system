# RingFlow 后端架构与开发方案

**版本：** v1.0  
**日期：** 2026-08-07  
**状态：** 后端开发评审候选  
**上位设计：** RingFlow_Development_Solution_Design_v1.1.md  
**产品基线：** PRD v1.5、交互规范 v1.9、HTML Demo v15

> 本文定义后端领域 Module、Interface、依赖、数据、事务、作业、Adapter、安全和测试。后端负责业务真相与服务端授权，但不把页面布局和视觉状态写进领域模型。

## 0. 后端结论

### 0.1 技术栈

```text
Java 25 LTS
Spring Boot 4.1
Spring Modulith 2.1
Spring Security
jOOQ 3.20.x
PostgreSQL 18
Flyway
Apache POI
OpenAPI 3.1.2
JUnit 5 + Testcontainers
```

### 0.2 架构形态

- 一个 Spring Boot 模块化单体；
- 领域按深 Module 组织，不按 Controller/Service/Repository 三层横向堆叠；
- command 模型保证状态、版本、权限和审计；Workbench Query 提供页面投影；
- Planning Engine 是纯计算 Module；
- 后台任务使用 PostgreSQL 持久化作业表和事务 Outbox；
- 飞书、文件存储、病毒扫描和未来外部系统位于真实 Seam，以 Adapter 接入；
- 10 人规模生产由同一进程承载 HTTP 和后台任务，但线程池、连接配额和事务分开。

## 1. 后端职责

### 1.1 负责

- 飞书身份映射、会话和成员同步；
- 项目成员、角色、职级、审核人和临时授权；
- BOM/物料/料号、项目计划、事实、设备、风险和 Evidence 状态机；
- 版本、乐观锁、不可变基线和历史查询；
- 工作日、模板、依赖图、倒排、关键路径和风险解释；
- 精确价格、附件、导入/导出和字段级授权；
- Excel 预检、Staging、错误和幂等应用；
- 页面查询投影、精确对象定位和统一指标；
- 审计、后台作业、Outbox、健康、日志和恢复支持。

### 1.2 不负责

- 页面布局、断点、动画和视觉密度；
- 浏览器列宽、抽屉状态和临时展开；
- 把前端 role 参数当作真实身份；
- 为 Demo 角色切换绕过生产权限；
- 直接充当 PLM/ERP/SRM/QMS/EAM 权威源；
- 在 Risk Room command 中修改 BOM、LT 或设备源事实。

## 2. 应用架构

### 2.1 逻辑分层

```mermaid
flowchart TB
    subgraph Adapters["入站 Adapter"]
        HTTP["REST / OpenAPI"]
        OAuth["Feishu OAuth Callback"]
        Schedule["Scheduled Trigger"]
        Worker["Background Job Runner"]
    end

    subgraph Modules["业务 Module"]
        IAM["Identity & Access"]
        PROJECT["Project Context"]
        BOM["BOM Versioning"]
        FACT["Professional Facts"]
        ENGINE["Planning Engine"]
        ORCH["Calculation Orchestration"]
        CAP["Capacity"]
        EQ["Equipment"]
        RISK["Risk"]
        PUB["Plan Publication"]
        EVD["Evidence"]
        QUERY["Workbench Query"]
        AUDIT["Audit"]
        IMPORT["Integration / Import"]
    end

    subgraph Outbound["出站 Adapter"]
        PG["PostgreSQL / jOOQ"]
        STORE["Local or S3 Evidence Storage"]
        SCAN["Malware Scanner"]
        FS["Feishu Open Platform"]
    end

    Adapters --> Modules
    Modules --> PG
    EVD --> STORE
    EVD --> SCAN
    IAM --> FS
```

HTTP、OAuth、定时任务和 Worker 都是调用方，不拥有领域规则。Repository 是 Module 的内部 Implementation，不构成全局公共层。

### 2.2 Module 包结构

```text
com.ringflow.bom/
  api/                    # 唯一公开 Interface、command/result/event
  application/           # command orchestration、事务入口
  domain/                # aggregate、policy、state machine
  infrastructure/        # jOOQ repository、mapper、内部 adapter
  package-info.java      # Spring Modulith 声明
```

其他 Module 使用同一结构。只允许依赖目标 Module 的 `api` 包；`domain`、`application` 和 `infrastructure` 都是 internal。

### 2.3 Spring Modulith 规则

- Module 依赖图必须无环；
- 所有跨 Module 引用只进入公开 `api`；
- 依赖白名单写入 `@ApplicationModule(allowedDependencies=...)`；
- CI 调用 `ApplicationModules.of(...).verify()`；
- 事务事件使用可靠 publication registry；
- 每个 Module 使用 `@ApplicationModuleTest` 测公开行为和事件；
- 不为测试暴露 internal 类型。

## 3. Module 依赖

```mermaid
flowchart TD
    IAM["IdentityAccess"]
    PROJECT["ProjectContext"]
    BOM["BomVersioning"]
    EVID["Evidence"]
    FACT["ProfessionalFacts"]
    ENGINE["PlanningEngine"]
    ORCH["CalculationOrchestration"]
    CAP["Capacity"]
    EQUIP["Equipment"]
    RISK["Risk"]
    PUB["PlanPublication"]
    QUERY["WorkbenchQuery"]
    AUDIT["Audit"]
    IMPORT["Integration"]

    PROJECT --> IAM
    BOM --> PROJECT
    FACT --> BOM
    FACT --> EVID
    CAP --> BOM
    EQUIP --> BOM
    ORCH --> ENGINE
    ORCH --> BOM
    ORCH --> FACT
    ORCH --> CAP
    ORCH --> EQUIP
    RISK --> ORCH
    PUB --> ORCH
    PUB --> IAM
    QUERY --> BOM
    QUERY --> ORCH
    QUERY --> RISK
    QUERY --> EQUIP
    QUERY --> IAM
    IMPORT --> BOM
    IMPORT --> FACT
    IMPORT --> EQUIP
    BOM -.->|"audit append"| AUDIT
    FACT -.->|"audit append"| AUDIT
    PUB -.->|"audit append"| AUDIT
```

Audit 只提供追加 Interface，不回调业务 Module。Evidence 通过稳定 `SubjectRef` 关联对象，不依赖 BOM/Risk/Equipment 的内部实体。

## 4. Module Interface

### 4.1 Identity & Access

```java
public interface AccessControl {
    AuthorizationDecision authorize(AuthorizationRequest request);
    EffectiveCapabilities capabilities(CapabilityQuery query);
}

public interface EnterpriseIdentityManagement {
    LoginIdentity resolve(EnterpriseIdentityPayload payload);
    MemberSyncResult synchronize(EnterpriseDirectorySnapshot snapshot);
    void disableSessions(UserId userId, DisableReason reason);
}
```

隐藏的 Implementation：

- `tenant_key + user_id` 稳定主键；
- `open_id` 登录映射、`union_id` 辅助；
- PlatformRole、ProjectMembership、ProjectRoleAssignment；
- PositionLevel、ReviewerAssignment、TemporaryGrant；
- 字段、动作、附件、导出和状态策略；
- 权限版本和会话撤销。

不变量：默认拒绝、显式拒绝优先；SuperAdmin 不自动获得项目数据；Staff 不能审核；Leader 不自审或跨专业审核。

### 4.2 Project Context

```java
public interface ProjectContextManagement {
    ProjectId createProject(CreateProject command, ActorContext actor);
    BuildId addBuild(AddBuild command, ActorContext actor);
    ProjectContext updatePlanContext(UpdateProjectContext command, ActorContext actor);
    AccessibleProjectContext getAccessibleContext(ProjectContextQuery query, ActorContext actor);
}
```

封装 Project、Build、Gate、时区、BusinessCalendar 和当前版本关系。所有业务 Module 接受稳定 ID，不接收页面显示名称。

### 4.3 BOM Versioning

```java
public interface BomManagement {
    BomDraftId createDraft(CreateBomDraft command, ActorContext actor);
    BomCommandResult apply(BomDraftCommand command, ActorContext actor);
    BomValidationResult validate(BomDraftId draftId, ActorContext actor);
    BomDiff compare(BomVersionId from, BomVersionId to, ActorContext actor);
    SubmissionId submit(SubmitBomDraft command, ActorContext actor);
    BomVersionId publish(PublishBom command, ActorContext actor);
}
```

Implementation 包含：

- occurrence 树和稳定 path；
- part、描述、规格、分类、模块和用量；
- 料号规则、重复检查和申请审核；
- 替代关系；
- Draft/Imported/Validated/Published/Superseded；
- 行级乐观锁、差异和历史；
- 管理聚合与原子 occurrence 分离。

### 4.4 Professional Facts

```java
public interface ProfessionalFactManagement {
    FactVersionId record(ProfessionalFactCommand command, ActorContext actor);
    SubmissionId submit(CompletionSubmission command, ActorContext actor);
    ReviewResult review(ReviewSubmission command, ActorContext reviewer);
    EffectiveFactSet effectiveFacts(EffectiveFactQuery query, ActorContext actor);
}
```

FactType、OwnerRole、来源、有效区间、EvidenceVersion 和审核状态集中在 Implementation。前端不能决定 Estimate/Committed/Actual 优先级。

完成审核状态固定为：

```text
Draft -> SubmittedForReview -> ApprovedComplete
                           \-> Rejected -> Draft
```

- 普通职员可以保存 `Draft` 并提交为 `SubmittedForReview`；
- 对应专业 Leader 才能迁移为 `ApprovedComplete` 或 `Rejected`；
- 提交人不得自审，除非具备经过审计的临时授权；
- 只有 `ApprovedComplete` 且 Evidence 有效时，事实才能满足完成门禁。

### 4.5 Planning Engine

```java
public interface PlanningEngine {
    CalculationResult calculate(PlanningInputSnapshot input);
}
```

这是最深、最小的核心 Interface。Implementation 包含：

- 分类 WorkflowTemplate 实例化；
- DAG 校验与拓扑排序；
- 项目/供应商业务日历；
- 工作日加减和显式时区；
- 串行、并行、汇合、N/A 和前置依赖；
- Estimate/Committed/Actual/Override；
- 计划窗口、预测可用、余量、关键路径；
- 缺失、过期、冲突输入解释。

该 Module 不依赖 Spring、数据库、HTTP、文件或系统时间。当前时间、规则版本和日历均由 `PlanningInputSnapshot` 显式提供。

### 4.6 Calculation Orchestration

```java
public interface CalculationManagement {
    CalculationRunId request(RecalculationCommand command, ActorContext actor);
    CalculationRunStatus status(CalculationRunId runId, ActorContext actor);
    CancelResult cancel(CancelCalculation command, ActorContext actor);
    CalculationResultView result(CalculationResultQuery query, ActorContext actor);
}
```

Implementation 负责：

- 收集已批准输入并生成不可变快照；
- 计算 input hash 和 idempotency key；
- 确定受影响 PlanUnit；
- 创建、领取、续租、失败、重试、取消和 Obsolete；
- 调用 PlanningEngine；
- 持久化结果并发布 `CalculationRunCompleted`。

### 4.7 Capacity

```java
public interface CapacityManagement {
    CapacityCheckResult evaluate(CapacityInputSnapshot input);
    CapacityProfileId recordProfile(CapacityProfileCommand command, ActorContext actor);
}
```

封装 Need、Available、Gap、良率、预留、共享资源、有效期和完整度。数据不足返回 Unknown，不使用页面简化公式作为事实。

### 4.8 Equipment

```java
public interface EquipmentManagement {
    EquipmentCommandResult applyStageCommand(EquipmentStageCommand command, ActorContext actor);
    EquipmentReadiness readiness(EquipmentReadinessQuery query, ActorContext actor);
}
```

六节点：方案确认、下单、到货、安装、参数验收、量产放行。每节点保存计划开始/完成、实际完成、LT、前置、业务记录、Evidence 和 Owner。

### 4.9 Risk

```java
public interface RiskManagement {
    RiskEvaluationSet evaluate(CalculationResult result);
    RiskId report(ManualRiskCommand command, ActorContext actor);
    RiskActionResult completeAction(CompleteRiskAction command, ActorContext actor);
    RiskDecision accept(AcceptRisk command, ActorContext actor);
}
```

RiskLevel、ReadinessState、ExecutionStatus、DataCompleteness 四轴分别保存。系统风险由最新 Run 关闭；人工风险有上报、确认、修改和关闭审计。

### 4.10 Evidence

```java
public interface EvidenceManagement {
    UploadTicket requestUpload(EvidenceUploadRequest request, ActorContext actor);
    EvidenceVersionId activate(ActivateEvidence command);
    SubmissionId submit(EvidenceSubmission command, ActorContext actor);
    ReviewResult review(EvidenceReview command, ActorContext reviewer);
    DownloadGrant authorizeDownload(EvidenceDownloadRequest request, ActorContext actor);
    void revoke(RevokeEvidence command, ActorContext actor);
}
```

文件存储和扫描位于内部 Seam：生产 Local/S3 Adapter、测试 InMemory Adapter；扫描生产 Adapter 与 deterministic test Adapter。

### 4.11 Plan Publication

```java
public interface PlanPublicationManagement {
    PlanDraftId createDraft(CreatePlanDraft command, ActorContext actor);
    ConfirmationRequestId submit(SubmitPlanForConfirmation command, ActorContext actor);
    ConfirmationResult confirm(ConfirmPlan command, ActorContext actor);
    PublishedPlanVersion publish(PublishPlan command, ActorContext actor);
}
```

项目经理可创建和发布，但不能绕过受影响专业确认。发布事务同时冻结新基线、取代旧基线、保存差异、审计和 Outbox。

### 4.12 Workbench Query

```java
public interface WorkbenchQueries {
    DashboardProjection dashboard(DashboardQuery query, ActorContext actor);
    BomWorkspaceProjection bomWorkspace(BomWorkspaceQuery query, ActorContext actor);
    RiskRoomProjection riskRoom(RiskRoomQuery query, ActorContext actor);
    FocusProjection focus(FocusQuery query, ActorContext actor);
}
```

该 Module 只读，统一各页面的版本、日期、数量和风险统计；敏感字段在 SQL/mapper 投影阶段剔除。

## 5. HTTP Adapter

### 5.1 请求处理管线

```mermaid
sequenceDiagram
    participant C as "HTTP Client"
    participant H as "Controller Adapter"
    participant S as "Session Resolver"
    participant A as "AccessControl"
    participant M as "Business Module"
    participant D as "PostgreSQL"

    C->>H: "request + Cookie + If-Match/Idempotency-Key"
    H->>S: "resolve ActorContext"
    S-->>H: "tenant/user/memberships/permissionVersion"
    H->>H: "OpenAPI request validation"
    H->>A: "authorize(action, subject, actor)"
    A-->>H: "Allowed / Denied"
    alt "Allowed"
        H->>M: "typed command/query"
        M->>D: "transactional implementation"
        D-->>M: "result/version/audit"
        M-->>H: "typed result"
        H-->>C: "response + ETag + correlationId"
    else "Denied"
        H-->>C: "403 Problem Details"
    end
```

Controller 只做 HTTP 映射、会话、请求校验和结果转换，不包含领域 if/else。

### 5.2 ActorContext

```java
public record ActorContext(
    TenantId tenantId,
    UserId userId,
    ProjectId projectId,
    Set<ProjectRole> activeRoles,
    PositionLevel positionLevel,
    PermissionVersion permissionVersion,
    Optional<TemporaryGrantId> grantId,
    CorrelationId correlationId
) {}
```

`userId` 和角色来自会话/数据库。多角色用户可以在 command 中声明责任域，但服务端必须验证该角色有效并写入审计。

### 5.3 REST 规则

- 查询使用 GET 和 cursor；
- 状态变换使用明确 command endpoint，例如 `POST /plans/{id}:publish`；
- mutation 使用 `If-Match` 或 `baseVersion`；
- 导入、重算、提交、发布使用 `Idempotency-Key`；
- command 返回新版本、审计 ID、受影响对象和触发的后台 Run；
- 列表 filter 使用受控枚举，不接收任意 SQL/字段表达式；
- 文件二进制通过上传票据，不进普通 JSON body；
- 响应日期使用 ISO 8601，业务日历 ID 显式返回。

## 6. 数据架构

### 6.1 核心关系

```mermaid
erDiagram
    TENANT ||--o{ USER_IDENTITY : has
    TENANT ||--o{ PROJECT : owns
    USER_IDENTITY ||--o{ PROJECT_MEMBERSHIP : joins
    PROJECT ||--o{ PROJECT_MEMBERSHIP : includes
    PROJECT_MEMBERSHIP ||--o{ PROJECT_ROLE_ASSIGNMENT : grants
    PROJECT ||--o{ BUILD : plans
    PROJECT ||--o{ BOM_VERSION : versions
    BOM_VERSION ||--o{ BOM_OCCURRENCE : contains
    PART ||--o{ BOM_OCCURRENCE : referenced_by
    BOM_OCCURRENCE ||--o{ PLAN_UNIT : creates
    BUILD ||--o{ PLAN_UNIT : scopes
    PLAN_UNIT ||--o{ WORKFLOW_INSTANCE : follows
    WORKFLOW_INSTANCE ||--o{ WORKFLOW_TASK : contains
    WORKFLOW_TASK ||--o{ PROFESSIONAL_FACT_VERSION : records
    PLAN_UNIT ||--o{ CALCULATION_INPUT_REF : snapshots
    CALCULATION_RUN ||--o{ CALCULATION_INPUT_REF : uses
    CALCULATION_RUN ||--o{ TASK_SCHEDULE_RESULT : outputs
    CALCULATION_RUN ||--o{ RISK_EVALUATION : produces
    BOM_OCCURRENCE ||--o{ OBJECT_EVIDENCE_LINK : supports
    EVIDENCE ||--o{ EVIDENCE_VERSION : versions
    EVIDENCE_VERSION ||--o{ OBJECT_EVIDENCE_LINK : links
```

### 6.2 表 ownership

| Module | 可写表 | 可读外部数据方式 |
|---|---|---|
| Identity | identity/membership/role/grant/session | 自己的公开 query |
| BOM | part/bom_version/bom_occurrence/part_number | Project Interface 或稳定 ID |
| Facts | workflow/fact/submission/approval | BOM snapshot query |
| Planning | plan_unit/calculation_run/input/result/job | 各 Module 提供的 snapshot Interface |
| Capacity | capacity_profile/check_result | BOM/Build stable ID |
| Equipment | equipment_requirement/stage/link | BOM stable ID |
| Risk | risk_evaluation/manual_risk/action/acceptance | Calculation result/event |
| Evidence | evidence/version/link | 通用 SubjectRef |
| Publication | project_plan_version/confirmation | Calculation result/version refs |
| Workbench | projection 表 | 订阅事件或公开 query，不修改事实表 |
| Audit | audit_event | 只接受追加 DTO |

禁止“为了查询方便”让一个 Module 的 Repository 更新另一个 Module 的表。

### 6.3 多租户与主键

- 所有 aggregate root 带 `tenant_id`；
- 项目内对象通过外键继承 tenant，查询仍显式带 tenant 条件；
- 外部展示 ID 与内部 UUID/ULID 分离；
- `tenant_key + user_id` 唯一；
- occurrence 使用稳定 ID 和版本内 path；
- 公开 URL 使用不可猜不代表授权，仍执行对象级检查。

### 6.4 BOM 树

- `bom_occurrence(parent_occurrence_id, path, depth, sort_key)`；
- `bom_version_id + path` 唯一；
- 根、子节点、祖先和目标定位使用专用 jOOQ query；
- Draft command 使用 row_version；
- Published 行禁止修改；
- 同料号聚合在查询投影完成；
- 若真实 50k 树递归成为瓶颈，再增加 closure table，不在一期预设。

### 6.5 版本与时态

- Version 表保存状态和来源版本；
- FactVersion 使用有效区间和审核状态；
- CalculationRun 保存 input hash、rule version、engine version、calendar version；
- Approval 保存 subject version 和 EvidenceVersion 列表；
- TemporaryGrant 和 RiskAcceptance 保存到期时间；
- Superseded/Revoked 不物理删除历史。

### 6.6 数据迁移

- Flyway versioned migration；
- 已进入永久环境的 migration 不修改；
- CI 执行空库和上一稳定版本升级；
- 大数据回填与约束启用分步；
- migration 账号独立，应用账号无 DDL；
- 生产发布前检查备份和剩余磁盘。

## 7. 事务、事件与作业

### 7.1 Command 事务模板

```text
resolve actor
→ authorize
→ load aggregate/version
→ validate invariant
→ apply state transition
→ persist state
→ append audit summary
→ append outbox event
→ commit
```

外部网络调用不放在该事务内。提交成功后由 Outbox consumer 执行通知、投影和重算请求。

### 7.2 Outbox

`outbox_event` 至少保存：

```text
event_id, event_type, aggregate_type, aggregate_id,
aggregate_version, tenant_id, project_id,
payload, occurred_at, actor_id, correlation_id,
status, attempts, next_attempt_at, processed_at
```

消费者以 `event_id` 幂等。失败指数退避并保留最后错误；超过阈值进入 Dead 状态和管理员告警，不静默丢弃。

### 7.3 后台作业

`background_job` 保存：

```text
job_id, type, subject_id, input_version, idempotency_key,
status, priority, lease_owner, lease_until,
attempts, progress, result_ref, error_code,
created_at, started_at, finished_at
```

领取作业使用事务锁与 `SKIP LOCKED`。Worker 定期续租；进程崩溃后租约到期可重领。只在 command 语义明确幂等时自动重试。

### 7.4 单进程隔离

- HTTP executor 与 Job executor 分开；
- JDBC 连接池为在线请求和后台任务设置配额/信号量；
- 同时一个全项目 CalculationRun；
- 局部 Run 并发上限 2；
- 同时一个大 ImportBatch；
- 扫描任务有独立超时；
- 应用关闭时停止领取新作业并等待安全检查点。

## 8. 计划计算设计

### 8.1 输入快照

```java
public record PlanningInputSnapshot(
    SnapshotId id,
    ProjectPlanVersionRef projectPlan,
    BomVersionRef bom,
    BuildSnapshot build,
    BusinessCalendarSnapshot calendar,
    WorkflowTemplateSet templates,
    List<PlanUnitSnapshot> planUnits,
    List<EffectiveFactSnapshot> facts,
    List<CapacitySnapshot> capacities,
    List<EquipmentDependencySnapshot> equipment,
    RuleSetVersion ruleSetVersion,
    EngineVersion engineVersion,
    Instant calculatedAt
) {}
```

快照生成阶段只选择已批准且有效的输入，保留缺失/冲突记录供引擎解释。

### 8.2 计算步骤

```mermaid
flowchart LR
    I["Validate Snapshot"] --> T["Instantiate Workflow Templates"]
    T --> G["Build Dependency DAG"]
    G --> C["Validate Cycles / N/A"]
    C --> B["Backward Schedule by Calendar"]
    B --> A["Apply Committed / Actual / Override"]
    A --> K["Critical Path / Slack"]
    K --> M["Missing / Stale / Conflict"]
    M --> O["Immutable CalculationResult"]
```

### 8.3 可复现

- 不调用系统 `now()`，使用快照 `calculatedAt`；
- 不查询“当前最新”事实；
- 排序和并行节点处理稳定；
- 金额、数量和日期使用明确精度/日历；
- engine/rule/template/calendar 版本写入结果；
- 旧 Run 永不随配置变化被重写。

### 8.4 局部重算

Fact/Equipment/Capacity/BOM 事件包含 subject 和版本。Orchestration 根据依赖索引找到受影响 PlanUnit 和下游 Gate；若 BOM 结构或全局日历变化，则扩大到相应 Build 或项目。无法安全判断时选择较大范围，不能漏算。

## 9. 风险设计

### 9.1 四轴

```text
RiskLevel          Red / Yellow / Green / Unknown
ReadinessState     Ready / NotReady / Unknown
ExecutionStatus    NotStarted / InProgress / Submitted / Done / Blocked
DataCompleteness   Complete / Incomplete / Stale / Conflicted
```

四轴独立存储和解释。`Incomplete/Stale/Conflicted` 阻止 Green，但不自动等于 Red。

风险生命周期固定为 `Open / PendingCloseConfirmation / Closed`。行动的 `ExecutionStatus=Done` 只触发事实复核和重算，不能直接迁移风险状态。

### 9.2 风险来源

- `SystemCalculated`：来自 CalculationRun 和版本化规则；
- `ManualReported`：成员在具体对象/环节上报；
- `SupplierAction`：供应商承诺与履约动作；
- `EquipmentDependency`：设备节点影响物料工艺。

### 9.3 关闭

```mermaid
sequenceDiagram
    participant A as "Action Module"
    participant F as "Source Fact Module"
    participant O as "Calculation Orchestration"
    participant R as "Risk Module"

    A->>A: "Action 标记 Done"
    A-->>F: "提示更新真实事实/证据"
    F->>O: "FactChanged"
    O->>O: "执行新 CalculationRun"
    O->>R: "evaluate(latest result)"
    alt "关闭规则满足"
        R->>R: "Closed / PendingCloseConfirmation"
    else "仍存在异常"
        R->>R: "保持 Open 并更新解释"
    end
```

### 9.4 Risk Room 查询

返回：对象、当前/目标/偏差、规则版本、异常环节、影响链、Owner、Evidence、内部轨、供应商轨、可执行 Action 和 capability。Risk Room command 不修改专业源事实。

## 10. Evidence 与文件

### 10.1 Adapter

```java
public interface ObjectStoragePort {
    UploadLocation createUploadLocation(StorageRequest request);
    StoredObject inspect(StorageObjectId objectId);
    StorageObjectId promote(StorageObjectId quarantined, ControlledKey target);
    InputStream open(StorageObjectId objectId);
}

public interface MalwareScanPort {
    ScanResult scan(StorageObjectId objectId);
}
```

生产可使用 Local 或 S3 Adapter；测试使用 InMemory/Container Adapter。业务只保存 StorageObjectId，不保存可公开路径。

### 10.2 状态时序

```mermaid
sequenceDiagram
    participant H as "HTTP Adapter"
    participant E as "Evidence Module"
    participant S as "ObjectStoragePort"
    participant V as "MalwareScanPort"
    participant D as "PostgreSQL"

    H->>E: "requestUpload(subject, metadata, actor)"
    E->>E: "authorize + validate policy"
    E->>S: "create quarantine location"
    S-->>E: "upload location"
    E->>D: "Evidence Requested"
    E-->>H: "UploadTicket"
    H->>E: "activate(ticket, checksum)"
    E->>S: "inspect size/type/hash"
    E->>V: "scan(object)"
    V-->>E: "Clean / Rejected"
    alt "Clean"
        E->>S: "promote to controlled key"
        E->>D: "create Active EvidenceVersion"
    else "Rejected"
        E->>D: "mark Rejected + audit"
    end
```

### 10.3 安全要求

- 允许扩展名、真实 MIME/魔数和大小；
- 随机对象键和路径规范化；
- checksum 在上传票据和对象元数据中校验；
- 压缩包深度、文件数和解压大小限制；
- Active 前必须扫描；
- 下载重新执行对象、字段和附件授权；
- Local Adapter 下载由应用流式提供，不公开目录；
- 撤销不物理覆盖历史，备份策略按状态处理。

## 11. 飞书身份与权限

### 11.1 OAuth

```mermaid
sequenceDiagram
    actor U as "Browser"
    participant A as "OAuth HTTP Adapter"
    participant F as "Feishu Adapter"
    participant I as "Identity Module"
    participant S as "Session Store"

    U->>A: "GET /login/feishu"
    A->>A: "state + PKCE + redirect context"
    A-->>U: "302 authorize"
    U->>F: "authorize"
    F-->>A: "code + state"
    A->>A: "validate state"
    A->>F: "token(code, verifier)"
    F-->>A: "user access token"
    A->>F: "user_info"
    F-->>A: "tenant/open_id/user_id/status"
    A->>I: "resolve identity"
    I->>I: "account/membership/role checks"
    I->>S: "create opaque session"
    S-->>A: "session id"
    A-->>U: "HttpOnly cookie + redirect"
```

飞书 token 加密存储或仅短时使用，绝不返回前端。若没有 user_id 权限，登录不可进入正式项目数据，只能显示接入错误。

### 11.2 授权决策

```text
Account Active
∩ Tenant Active
∩ ProjectMembership Active
∩ ProjectRoleAssignment
∩ PositionLevel / ReviewerAssignment
∩ Object Ownership / State
∩ Field / Action / Attachment Policy
∩ TemporaryGrant validity
= AuthorizationDecision
```

### 11.3 字段裁剪

Workbench Query 选择投影类型：

- Procurement/有效价格授权：`QuoteExactProjection`；
- PM：`QuoteBudgetProjection`；
- RD：无价格字段 Projection。

不得查询完整报价后在 JSON 序列化阶段用 `null` 隐藏。

### 11.4 会话失效

- 用户离职/停用；
- ProjectMembership 失效；
- 角色或 ReviewerAssignment 变化；
- TemporaryGrant 到期/撤销；
- 安全管理员强制登出。

权限版本进入会话。每次高风险 command 与定期请求检查最新版本；不一致时刷新或拒绝。

## 12. Excel 导入

### 12.1 Import Interface

```java
public interface ImportManagement {
    ImportBatchId create(ImportRequest request, ActorContext actor);
    ImportStatus status(ImportBatchId id, ActorContext actor);
    ImportResult confirm(ConfirmImport command, ActorContext actor);
}
```

### 12.2 处理阶段

1. Evidence Active；
2. 创建 ImportBatch 和模板版本；
3. POI 流式读取，保存原始行与列；
4. 字段、类型、枚举、单位、日期、关系和重复校验；
5. 生成错误码、行列和建议；
6. ReadyForConfirmation 后由用户确认；
7. 调用 BOM/Facts/Equipment 正式 command；
8. 保存新草稿/事实版本和对账摘要。

### 12.3 幂等

`tenant + project + importType + evidenceHash + templateVersion` 形成导入幂等基础。同批次重复确认返回原结果；不同模板版本需显式创建新批次。

### 12.4 设备报价

设备报价 8 列在专用 Staging 和 DTO 中解析。设备计划节点、LT 和验收不进入报价行；应用后通过稳定 EquipmentId 关联。

## 13. Query 与性能

### 13.1 Workbench Projection

- Dashboard：关键物料、四轴统计、齐套分子/分母、设备视角、需要我处理；
- BOM Schedule：按物料/occurrence 的阶段窗口、承诺/实际和风险；
- BOM Structure：树、物料描述/规格、模块、Owner、风险和 Evidence 摘要；
- Capacity：物料 × Build、Need/Available/Gap/Unknown；
- Equipment：设备 × 六节点、计划/实际、关联物料和附件；
- Risk Room：全量开放风险、双轨、影响链、行动和历史。

### 13.2 查询规则

- 过滤、排序和聚合在 SQL；
- cursor 使用稳定 `(sort_key, id)`；
- 所有列表限定 tenant/project/version；
- 只返回当前页面列，详情单独 query；
- 避免 N+1，使用批量 fetch 和显式 projection；
- 慢查询记录 query name、correlation ID、耗时和 rows，不记录敏感参数。

### 13.3 索引首版

- `bom_occurrence(bom_version_id, parent_occurrence_id, sort_key)`；
- `bom_occurrence(bom_version_id, path)`；
- `bom_occurrence(bom_version_id, part_id)`；
- `professional_fact_version(subject_id, fact_type, effective_from, status)`；
- `calculation_run(project_id, build_id, status, created_at)`；
- `risk_evaluation(project_id, build_id, risk_level, status)`；
- `equipment_material_link(equipment_id, occurrence_id)`；
- `background_job(status, priority, next_attempt_at)`；
- `outbox_event(status, next_attempt_at)`；
- `audit_event(project_id, subject_type, subject_id, occurred_at)`。

索引通过真实查询计划验证，不为所有列机械建索引。

## 14. 错误模型

### 14.1 Error Code 命名

```text
IAM_ACCESS_DENIED
IAM_SESSION_REVOKED
BOM_DRAFT_VERSION_CONFLICT
BOM_OCCURRENCE_PARENT_MISSING
BOM_PUBLISHED_IMMUTABLE
FACT_REVIEW_SELF_FORBIDDEN
PLAN_INPUT_INCOMPLETE
PLAN_RUN_OBSOLETE
RISK_CLOSE_REQUIRES_RECALCULATION
EVIDENCE_SCAN_REJECTED
IMPORT_PRECHECK_FAILED
```

### 14.2 HTTP 映射

| 状态 | 场景 |
|---:|---|
| 400 | HTTP 格式或未知枚举 |
| 401 | 未登录/会话失效 |
| 403 | 已登录但动作、字段或对象无权限 |
| 404 | 对象不存在或按策略不可泄露 |
| 409 | 版本冲突、状态不允许、幂等冲突 |
| 413 | 文件过大 |
| 422 | 领域/字段校验失败、导入预检失败 |
| 429 | 上传/登录/高成本 command 限流 |
| 500/503 | 内部或外部依赖失败 |

每个错误返回 correlation ID。对用户可修复错误提供 `fieldErrors` 或 `recoveryAction`，不暴露 SQL、路径、token 和堆栈。

## 15. 审计与可观测

### 15.1 Audit Interface

```java
public interface AuditTrail {
    AuditEventId append(AuditEvent event);
}
```

审计至少保存 actor user_id、项目角色、permissionVersion/grantId、subject/version、command、结果、前后摘要、时间、IP/客户端摘要和 correlation ID。

### 15.2 必审动作

- 登录、会话撤销、成员和权限；
- 精确价格查看/导出；
- BOM/事实导入、修改、删除、覆盖；
- Evidence 上传、下载、替换、撤销和审核；
- 重算、人工覆盖；
- 提交、审核、退回、发布；
- 风险上报、接受、关闭和重开。

### 15.3 技术指标

- HTTP p50/p95/p99、错误率；
- JDBC pool、慢查询、锁等待；
- Job queue depth、wait time、duration、retry；
- CalculationRun 按范围/模板耗时；
- Import 行数、错误率和耗时；
- Evidence upload/scan/download 失败；
- 飞书同步 last-success 和 lag；
- 磁盘、备份和恢复检查。

技术日志与审计分开。结构化日志包含 correlation ID、module、operation、subject ID 和 duration，不包含精确价格、个人联系方式和 token。

## 16. 安全设计

- HTTPS、HSTS、CSP、CSRF、SameSite 和受控 CORS；
- OAuth state + PKCE，redirect URI 白名单；
- 会话固定攻击防护、登录后轮换 session ID；
- command 默认拒绝和对象级授权；
- jOOQ bind 参数，禁止拼接用户 SQL；
- Excel 公式注入防护和导出转义；
- 文件名/path traversal、压缩炸弹和 MIME 欺骗防护；
- 凭证进入 Secret Manager/环境密钥，不入仓库；
- 数据库 application/migration/backup 账号分离；
- 依赖、镜像、SBOM 和许可证扫描；
- 管理员和高影响 command 速率限制、二次确认和审计。

## 17. 测试设计

### 17.1 纯领域

- PlanningEngine 全规则、可复现和 property-based；
- 各状态机允许/拒绝迁移；
- AccessControl 权限矩阵；
- 日历、数量、分配和产能公式；
- Risk 四轴和关闭条件。

### 17.2 Module Interface

- 只通过公开 Interface 驱动；
- Testcontainers PostgreSQL 执行真实 migration；
- Fake Feishu、InMemory Storage、Deterministic Scanner；
- 验证返回结果、持久状态、审计和发布事件；
- 不断言 internal class 或 Repository 调用顺序。

### 17.3 并发与一致性

- 两人修改同一 BOM Draft；
- 审核时对象/文件变化；
- 两个 PM 同时发布；
- 重复 Idempotency-Key；
- Worker 崩溃和租约重领；
- 旧 CalculationRun 完成时已有新输入；
- TemporaryGrant 在请求中途到期；
- SupplyAllocation 并发超分配。

### 17.4 契约

- OpenAPI request/response；
- 无权价格字段不存在；
- Problem Details/error code；
- ETag/If-Match、cursor 和 Idempotency-Key；
- 旧链接 focus 和 Superseded/Removed；
- 文件票据和下载授权过期。

### 17.5 性能

- 10k/50k BOM 真实层级；
- 多条件筛选与精确 focus；
- Dashboard 投影；
- 全项目/局部重算；
- Excel 大文件流式预检；
- Evidence 上传和扫描；
- 3–5 并发用户的编辑/发布冲突。

## 18. 构建与运行

### 18.1 Maven Module

后端明确使用 **Maven Wrapper 3.9.16**。Maven Reactor 只拆两个有真实不同约束的子 Module：

```text
backend/
├─ .mvn/wrapper/
├─ mvnw
├─ mvnw.cmd
├─ pom.xml                       # aggregator、BOM、插件和质量门禁
├─ ringflow-planning-engine/     # 纯 Java；禁止 Spring、JDBC、HTTP、文件
└─ ringflow-app/                 # Spring Boot、业务 Module、Adapter、Flyway
```

不按 BOM、Risk、Equipment 等业务 Module 继续拆 Maven 子工程；它们在 `ringflow-app` 内由 Java package、Spring Modulith 和 ArchUnit 隔离。这样既保证 Planning Engine 的纯度，也避免小团队承受十几个构建工程。

### 18.2 Profile

```text
local        Fake Feishu + Local Storage + deterministic scan
integration Testcontainers/external test services + fixtures
uat         Feishu test app + UAT storage
production  Feishu production app + production storage
```

Demo role switch、fixture reset 和 synthetic 数据端点只在 local/integration profile 注册。

### 18.3 单应用部署

- Spring Boot 同时提供 `/` 静态 SPA、`/api`、`/oauth` 和 jobs；
- 反向代理终止 TLS；
- 应用无用户文件写入镜像层；
- Local Evidence 使用挂载加密数据卷；
- PostgreSQL 和 Evidence 不对用户网络开放；
- 健康检查区分 liveness/readiness；
- 优雅关闭停止领取任务并完成/释放租约；
- 升级前检查备份，数据库 migration forward-only。

## 19. 后端实施顺序

| Sprint | 后端重点 |
|---|---|
| 0 | Spring Boot/Modulith、Flyway、OpenAPI、PG、作业/Evidence/计划 Spike |
| 1 | IAM、飞书、Session、Project Context、Audit |
| 2 | BOM/Part/PartNumber、树、版本、差异、focus query |
| 3 | Evidence、扫描、Submission/Approval、权限拒绝 |
| 4 | Facts、WorkflowTemplate、Calendar、PlanningEngine、Run |
| 5 | SupplyAllocation、Capacity、Equipment、Excel Staging |
| 6 | Risk、SupplierAction、Workbench Projection、Dashboard |
| 7 | Plan Publication、完整导入、价格权限、性能与安全 |
| 8 | 真实迁移、并发、恢复、UAT 修复和上线 |

## 20. 后端评审清单

- [ ] Module 依赖无环且只访问公开 Interface；
- [ ] PlanningEngine 无 Spring/DB/系统时间依赖；
- [ ] Published BOM/Plan 不可修改；
- [ ] command 有授权、版本、审计和事件；
- [ ] 查询投影不成为业务事实；
- [ ] 精确价格在查询阶段剔除；
- [ ] Staff/Leader、自审和跨专业规则服务端执行；
- [ ] Evidence 未扫描不能 Active；
- [ ] Action Done 不直接关闭风险；
- [ ] Import 预检不写正式业务表；
- [ ] Job/Outbox 幂等、可重领、可观测；
- [ ] 飞书 token 不进入浏览器；
- [ ] 所有 migration 可从空库和上一版本运行；
- [ ] 10k/50k、并发发布和恢复测试通过；
- [ ] Demo profile 与 production 注册隔离。

---

# 第二部分：后端工程架构基线

## 21. 架构屋与依赖方向

```mermaid
flowchart TB
    ROOF["目标：业务规则一致、修改可审计、计算可复现、故障可恢复"]

    subgraph INTERFACES["入口 Interface Adapters"]
        HTTP["HTTP / OpenAPI"]
        JOBIN["Job / Scheduler"]
        EVENTIN["Outbox Consumer"]
        IMPORTIN["Excel / File Import"]
    end

    subgraph APPLICATION["Application Layer"]
        COMMAND["Command Handler / Transaction / Authorization"]
        QUERY["Query Handler / Projection"]
        ORCH["Workflow / Orchestration"]
    end

    subgraph DOMAIN["Domain Layer"]
        AGG["Aggregate / Entity / Value Object"]
        POLICY["Policy / State Machine / Domain Rule"]
        EVENTS["Domain Event"]
        ENGINE["Pure Planning Engine"]
    end

    subgraph OUTBOUND["Infrastructure Adapters"]
        PG["jOOQ / PostgreSQL"]
        FS["Feishu Client"]
        FILE["FileStore / VirusScan"]
        OBS["Log / Metrics / Audit"]
    end

    ROOF --> INTERFACES --> APPLICATION --> DOMAIN
    APPLICATION --> OUTBOUND
    OUTBOUND -.->|"implements ports owned inward"| APPLICATION
```

依赖方向以源码 import 为准，而不是运行调用箭头：

```text
interfaceadapter -> application -> domain
infrastructure   -> application/domain 中定义的 Interface
domain           -> Java 标准库 + 极小 Shared Kernel
```

Domain 禁止依赖 Spring、jOOQ、Jackson、Servlet、文件 SDK 和飞书 SDK。Application 可以依赖事务抽象和所属 Module 的 Domain，但不得返回 Controller DTO。Infrastructure 实现 Port；Interface Adapter 负责协议映射。

## 22. DDD 与分层的落地方式

### 22.1 结论

RingFlow 使用：

> **DDD 战术建模 + 模块化单体 + Module 内分层 + 外部系统 Ports/Adapters + 轻量 CQRS。**

不是纯教科书 DDD，也不是全局三层。DDD 用于解决 BOM、事实、审核、计划、风险、设备和发布的状态/规则复杂度；简单 CRUD 投影不强行构造 Aggregate。

### 22.2 Bounded Context 与业务 Module

一期以业务 ownership 为边界，每个 Module 是一个代码边界和数据写入边界：

| Module | 主要语言 | 写模型 ownership | 公开 Interface |
|---|---|---|---|
| Identity & Access | User、Membership、Role、ProfessionalScope、Grant | 用户映射、成员、角色、授权 | 身份映射、会话、授权、字段投影 |
| Project Context | Project、Build、Gate、Calendar | 项目、Build、节点和日历 | 项目上下文与可访问范围 |
| BOM Versioning | Part、PartNumber、Occurrence、BomVersion | BOM 树、物料、料号、版本、差异 | 草稿、变更、校验、比较、发布 |
| Professional Facts | Fact、Submission、Review | 专业事实、提交与审核 | 记录、提交、审核、有效事实 |
| Evidence | Evidence、EvidenceVersion、Link | 文件元数据、扫描和关联 | 上传、提交、审核、下载票据 |
| Capacity | Demand、Allocation、CapacityWindow | 产能需求、分配和承诺 | 需求、分配、冲突与事实输出 |
| Equipment | Equipment、Checkpoint、Acceptance | 设备、节点、计划/实际和验收 | 设备节奏、节点事实和关联物料 |
| Calculation | CalculationRun、Snapshot、Result | 运行、快照、结果、依赖索引 | 请求、状态、取消、结果 |
| Planning Engine | PlanUnit、Dependency、CalendarRule | 无数据库 ownership | 输入快照到不可变结果 |
| Risk | RiskCase、Signal、Action、Closure | 风险、解释、人工标记、行动 | 评估、上报、行动、关闭确认 |
| Plan Publication | PlanDraft、Confirmation、Baseline | 草稿、确认、发布基线 | 建草稿、请求确认、确认、发布 |
| Import | ImportBatch、StagingRow、Reconciliation | 导入批次、暂存、错误与对账 | 预检、验证、确认、应用 |
| Workbench Query | Projection、Cursor、FocusPath | 可重建读投影 | Dashboard、BOM、Risk、设备查询 |
| Audit | AuditRecord | 只追加审计 | append、search、export |

### 22.3 Aggregate 选择

Aggregate 不是数据库表的同义词。选择原则：只有需要在同一事务内维护的不变量才放入同一 Aggregate。

| Aggregate Root | 必须原子维护的不变量 | 不放入 Aggregate 的内容 |
|---|---|---|
| `BomDraft` | 基础版本、rowVersion、结构命令、发布前校验摘要 | 10k occurrence 全树对象图 |
| `CompletionSubmission` | 提交人、专业、Evidence、审核状态、自审限制 | Evidence 文件二进制 |
| `EquipmentCheckpoint` | 节点计划/实际、状态迁移、前置依赖 | 全项目设备矩阵 |
| `RiskCase` | 来源、级别、生命周期、人工升级、关闭确认 | CalculationResult 全量快照 |
| `PlanDraft` | 来源 Run、差异、确认人集合、发布门禁 | Dashboard 投影 |

大 BOM 通过 command + 受控 SQL 批处理维护，不把整棵树一次加载进内存。Domain rule 可以对结构摘要、局部子树或流式结果工作。

### 22.4 轻量 CQRS

- Command 走 Aggregate/Policy，保证授权、事务、不变量、版本和审计；
- Query 由 Workbench Query 使用 jOOQ 返回页面投影，不还原 Aggregate；
- Query 可以 join 多个 Module 的公开只读 View/Projection，但不能写其表；
- 读投影是可重建缓存，不是业务真相；
- 一期不引入独立 CQRS 基础设施或 Event Sourcing。

## 23. Java Package 与 Module 规范

### 23.1 目录模板

```text
com.ringflow.bom/
├─ package-info.java                       # @ApplicationModule
├─ BomManagement.java                     # Module 外部 Interface
├─ BomQuery.java                           # 必要时独立查询 Interface
├─ api/                                    # 允许跨 Module 使用的 command/result/type
│  └─ package-info.java                    # @NamedInterface("api")
├─ interfaceadapter/
│  ├─ http/
│  ├─ job/
│  └─ event/
├─ application/
│  ├─ command/
│  ├─ query/
│  └─ orchestration/
├─ domain/
│  ├─ model/
│  ├─ policy/
│  ├─ event/
│  └─ port/                                # 仅真实外部变化点
└─ infrastructure/
   ├─ persistence/
   ├─ mapping/
   └─ configuration/
```

### 23.2 可见性

- Module 根 Interface 与 `api` named interface 可以跨 Module 使用；
- `application/domain/infrastructure/interfaceadapter` 默认 package-private；
- 禁止跨 Module 引用 Repository、jOOQ record、JPA entity、Controller DTO 或 Implementation；
- DTO 使用不可变 Java `record`；业务值使用明确 Value Object；
- Mapper 留在所属 Adapter，避免建立全局 `mapper` Module。

### 23.3 Module 验证

CI 必须执行：

```java
ApplicationModules.of(RingFlowApplication.class).verify();
```

同时用 ArchUnit 检查 Domain 的框架依赖、跨 Module 内部包访问、循环依赖和 `..common..` 黑洞包。

## 24. Maven 工程设计

### 24.1 为什么选 Maven

- 团队和企业 Java 环境通常容易标准化；
- Spring Boot 提供成熟 dependency management 和 Maven Plugin；
- Wrapper 让 Windows、CI 与服务器使用相同 Maven；
- 构建声明比自定义 Gradle DSL 更少，适合小团队交接；
- Maven Reactor 足以支撑两个真实构建 Module。

### 24.2 根 POM 基线

示意配置如下，实际版本只在父 POM 一处维护：

```xml
<parent>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-parent</artifactId>
  <version>4.1.0</version>
  <relativePath/>
</parent>

<groupId>com.ringflow</groupId>
<artifactId>ringflow-backend</artifactId>
<version>${revision}</version>
<packaging>pom</packaging>

<modules>
  <module>ringflow-planning-engine</module>
  <module>ringflow-app</module>
</modules>

<properties>
  <java.version>25</java.version>
  <maven.compiler.release>25</maven.compiler.release>
  <revision>0.1.0-SNAPSHOT</revision>
  <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
</properties>
```

Spring Boot BOM 管理范围内不单独声明版本。Spring Modulith、jOOQ codegen 等额外 BOM/插件在父 POM 统一管理。禁止在子 Module 随意覆盖版本。

### 24.3 插件与生命周期

| 插件/阶段 | 用途 | 门禁 |
|---|---|---|
| Maven Enforcer | Maven/Java 版本、dependency convergence、禁止 snapshot 生产依赖 | `validate` 失败即停止 |
| Compiler | `release=25`、参数名和告警 | 编译告警策略统一 |
| Spotless | import/format/license header | `verify` 校验，不靠 IDE |
| Surefire | 单元和 Module Interface 测试 | `test` |
| Failsafe | Testcontainers、迁移、HTTP/E2E 后端测试 | `integration-test/verify` |
| JaCoCo | 覆盖率和变更覆盖率 | 辅助门禁，不以数字替代行为测试 |
| Spring Boot Maven Plugin | 可执行 JAR/OCI image | 只在 `ringflow-app` |
| CycloneDX | SBOM | release 必须产出 |
| Flyway Maven/应用集成 | migration 校验 | CI 不直接修改生产库 |

### 24.4 标准命令

```powershell
.\mvnw.cmd -T 1C clean verify
.\mvnw.cmd -pl ringflow-app -am spring-boot:run -Dspring-boot.run.profiles=local
.\mvnw.cmd -pl ringflow-planning-engine test
.\mvnw.cmd -DskipTests package
```

CI 不使用 `-DskipTests` 产出发布件。开发机可以使用 `-pl/-am` 缩短反馈，但合并门禁始终从 Reactor 根执行 `clean verify`。

### 24.5 Planning Engine Module 规则

`ringflow-planning-engine` 的依赖白名单默认只有 Java 标准库和纯测试库。父 POM/ArchUnit 禁止 Spring、JDBC、jOOQ、Jackson 和日志实现。输入/结果是自己的不可变类型，不复用 `ringflow-app` DTO。

## 25. Module 交互与一致性

### 25.1 同步调用

当前进程内需要即时结果且属于同一业务 command 时，通过目标 Module 的公开 Interface 同步调用。例如 Plan Publication 获取 CalculationRun 结果摘要。调用方不能访问目标 Module 的表。

### 25.2 事务事件

事实变化、BOM 发布、设备节点完成等触发后续重算时，发布领域事件并在事务内写 Outbox。消费者在提交后执行，可失败重试，不拉长用户事务。

### 25.3 禁止的调用

- A Module 的 Repository join/write B Module 私有表；
- Controller 同时拼接多个 Repository 完成业务流程；
- Domain Event Listener 在未提交事务里进行远程调用；
- 通过全局 `CommonService` 绕过 ownership；
- 为了复用一段 SQL 把数据 ownership 移到公共 Module。

## 26. 事务设计

### 26.1 Command 事务模板

```java
@Transactional
public CommandResult handle(Command command, ActorContext actor) {
    authorization.require(actor, command.target(), command.action());
    idempotency.assertFirstOrReturn(command.idempotencyKey(), actor);

    var aggregate = repository.loadForUpdate(command.target(), command.baseVersion());
    var outcome = aggregate.execute(command, domainClock.today());

    repository.save(aggregate);
    audit.append(AuditRecord.from(actor, command, outcome));
    outbox.appendAll(outcome.events());
    idempotency.storeResult(command.idempotencyKey(), outcome.result());
    return outcome.result();
}
```

模板表达责任而非要求所有类继承框架基类。事务应位于 Application command handler；Query 默认只读事务或无事务。

### 26.2 隔离与并发

| 场景 | 策略 |
|---|---|
| 普通单对象编辑 | `READ COMMITTED` + `row_version` 乐观锁 |
| BOM/Plan 发布 | 锁定版本头或 advisory lock，验证 baseVersion 后一次提交 |
| SupplyAllocation 防超分配 | 约束 + 锁定 capacity bucket + 重算 |
| Job 领取 | `FOR UPDATE SKIP LOCKED` + lease owner/expiry |
| 幂等 command | `tenant_id + actor_id + idempotency_key` 唯一约束 |
| Import 应用 | 分批解析；最终应用按业务边界事务化并可对账 |

不把所有事务提升为 Serializable。遇到冲突返回 409 和可恢复信息，而不是静默覆盖。

### 26.3 远程副作用

远程调用采用“先持久化意图，再异步执行”：

```mermaid
sequenceDiagram
    participant C as "Command Handler"
    participant DB as "PostgreSQL"
    participant W as "Outbox Worker"
    participant X as "External Adapter"

    C->>DB: "业务变更 + Outbox（同事务）"
    DB-->>C: "commit"
    C-->>C: "返回业务结果"
    W->>DB: "claim event"
    W->>X: "idempotent external call"
    X-->>W: "result"
    W->>DB: "mark delivered / retry"
```

飞书通知、外部系统同步和长文件扫描都不占用用户事务。

### 26.4 回滚与补偿

- 数据库事务失败：整体回滚，不产生成功审计；
- 外部调用失败：保留 Outbox/Job，指数退避并告警；
- 已产生外部副作用但本地确认失败：用同一 idempotency key 查询/重试；
- Published 基线不做物理回滚：创建新版本恢复；
- 管理员补偿必须是显式 command 并记录原因。

## 27. 日志、审计与可观测

### 27.1 结构化日志

生产使用 SLF4J + Logback JSON encoder。每条日志尽可能包含：

```text
timestamp, level, service, environment, instanceId,
correlationId, requestId, jobId, eventId,
tenantId, projectId, buildId, actorIdHash,
module, operation, outcome, durationMs, errorCode
```

业务对象名称、文件名和人员姓名按敏感性决定是否脱敏；飞书 token、Cookie、Authorization、精确价格、文件内容、SQL 参数默认禁止记录。

### 27.2 日志级别

| Level | 使用规则 |
|---|---|
| ERROR | 请求/Job 最终失败且需要处理；同一异常只在拥有处理责任的一层记录一次 |
| WARN | 可恢复异常、重试、权限异常峰值、数据过期、降级 |
| INFO | 启停、版本、迁移、Job 生命周期、高影响业务操作摘要 |
| DEBUG | 本地/短期开启的诊断，不在生产长期记录大对象 |
| TRACE | 默认关闭，禁止作为业务审计 |

### 27.3 业务审计

AuditRecord 至少包含：

```text
auditId, occurredAt, tenantId, projectId, actorId,
actorRolesSnapshot, action, subjectType, subjectId,
beforeVersion, afterVersion, reason, evidenceIds,
correlationId, sourceIpHash, userAgentClass
```

不在单行存完整 before/after 大 JSON；差异保存关键字段摘要和版本引用。审计表只追加，业务 Repository 无 update/delete 权限。

### 27.4 指标与告警

- HTTP p50/p95/p99、错误码、拒绝率；
- DB pool、慢查询、锁等待、Flyway 状态；
- Job backlog、最老等待、重试、dead letter；
- CalculationRun 时长、obsolete 比例、受影响单元数；
- Import 行数、错误率、应用耗时；
- Evidence quarantine 时长、扫描失败、下载拒绝；
- OAuth 失败、会话失效、权限拒绝异常峰值；
- 备份新鲜度和恢复演练结果。

### 27.5 Correlation 时序

```mermaid
sequenceDiagram
    participant UI as "Browser"
    participant HTTP as "HTTP Adapter"
    participant APP as "Application"
    participant DB as "DB / Outbox"
    participant JOB as "Worker"

    UI->>HTTP: "request + optional X-Correlation-ID"
    HTTP->>HTTP: "validate/generate correlationId, bind MDC"
    HTTP->>APP: "command + ActorContext + correlationId"
    APP->>DB: "business + audit + outbox(correlationId)"
    APP-->>UI: "response + correlationId"
    JOB->>DB: "claim outbox"
    DB-->>JOB: "event + original correlationId"
    JOB->>JOB: "new span, same correlation lineage"
```

## 28. 枚举、值对象与状态机规范

### 28.1 枚举定义

```java
public enum CompletionReviewStatus {
    Draft,
    SubmittedForReview,
    ApprovedComplete,
    Rejected
}
```

规则：

1. Java 名与 OpenAPI wire value 保持稳定 PascalCase；
2. 数据库存字符串，不使用 `ordinal()`；
3. 中文显示名不放 Java enum，不写入数据库；
4. enum 不携带可频繁变化的权限和流程规则；
5. 外部系统枚举先映射到本地类型，不直接传播；
6. API 读到未知历史值时由兼容 Adapter 映射 `Unknown` 或返回明确兼容错误；
7. enum 新值属于契约变更，必须更新 OpenAPI、前端映射、数据约束和测试。

### 28.2 状态迁移

状态机属于 Domain：

```java
public final class CompletionSubmission {
    public ReviewOutcome approve(Reviewer reviewer, EvidenceSet evidence) {
        requireStatus(SubmittedForReview);
        requireLeaderOfSameProfession(reviewer);
        requireNotSelfReview(reviewer);
        requireActiveEvidence(evidence);
        status = ApprovedComplete;
        return ReviewOutcome.approved(...);
    }
}
```

Controller/Application 不得 `setStatus`。非法迁移返回稳定业务错误码，如 `COMPLETION_REVIEW_INVALID_TRANSITION`。

### 28.3 值对象

- ID 使用不同 record，禁止所有参数都是 `String`；
- 日期区分 `Instant`、`LocalDate`、`BusinessDate`；
- 数量声明单位和精度，Money 带 currency；
- LT 使用 `WorkingDays`，不能裸 `int`；
- Percentage 明确 0–1 或 0–100；
- Version/RowVersion 不能混用。

### 28.4 数据库约束

```sql
completion_review_status varchar(32) not null
  check (completion_review_status in
    ('Draft','SubmittedForReview','ApprovedComplete','Rejected'))
```

Flyway migration 先扩展约束再发布产生新值的代码；删除值走兼容迁移，不使用 PostgreSQL enum type。

## 29. 飞书身份与 RingFlow 权限

### 29.1 飞书能做什么

- OAuth 登录，获得稳定的企业身份标识；
- 读取授权范围内的用户基础信息、部门、在离职状态；
- 作为成员同步、通知和审批提醒渠道；
- 管理 RingFlow 飞书应用的可见范围。

飞书不能直接表达以下 RingFlow 权限：某项目的采购 Owner、某 Build 的研发专业 Leader、能否审核本人提交、能否查看精确价格、临时代理审批、只读历史 Build。因此飞书不是最终 PDP（Policy Decision Point）。

### 29.2 身份数据模型

```mermaid
erDiagram
    ENTERPRISE_USER ||--o{ PROJECT_MEMBERSHIP : has
    PROJECT ||--o{ PROJECT_MEMBERSHIP : contains
    PROJECT_MEMBERSHIP ||--o{ ROLE_ASSIGNMENT : grants
    PROJECT_MEMBERSHIP ||--o{ TEMPORARY_GRANT : delegates
    ROLE_ASSIGNMENT }o--|| ROLE_DEFINITION : uses

    ENTERPRISE_USER {
      uuid id PK
      uuid tenant_id
      string feishu_open_id UK
      string feishu_union_id
      string employee_no
      string status
      bigint session_version
    }
    PROJECT_MEMBERSHIP {
      uuid id PK
      uuid project_id
      uuid user_id
      string membership_status
      timestamp effective_from
      timestamp effective_to
    }
    ROLE_ASSIGNMENT {
      uuid id PK
      uuid membership_id
      string role_code
      string grade
      string professional_scope
      string object_scope
    }
    TEMPORARY_GRANT {
      uuid id PK
      uuid membership_id
      string capability_code
      string scope
      timestamp expires_at
      string reason
      uuid approved_by
    }
```

`feishu_open_id` 必须按应用/租户语义保存；不要将姓名或手机号当稳定主键。内部业务表只引用 `enterprise_user.id`。

### 29.3 角色与职级

角色与职级分开：

```text
Role:  ProjectManager / RD / Procurement / Quality / Equipment / Viewer
Grade: Staff / Leader
Scope: profession + project + optional build/object category
```

平台另有：

- `TenantAdmin`：飞书应用、租户成员、系统配置；
- `ProjectAdmin`：项目成员和角色分配；
- `BreakGlassAuditor`：有时限、需审批、全审计的紧急只读/修复权限。

`TenantAdmin` 不自动拥有精确价格、BOM 发布或专业审核权限，避免“超管天然看所有业务数据”。

### 29.4 Capability 模型

Capability 使用稳定代码：

```text
BOM_VIEW, BOM_EDIT_STRUCTURE, PART_CREATE, PART_NUMBER_REQUEST,
FACT_EDIT_RD, FACT_SUBMIT_RD, FACT_REVIEW_RD,
PROCUREMENT_EDIT, PROCUREMENT_REVIEW, EXACT_PRICE_VIEW,
EVIDENCE_UPLOAD, EVIDENCE_REVIEW,
RISK_MANUAL_REPORT, RISK_ESCALATE, RISK_CLOSE_CONFIRM,
PLAN_CREATE_DRAFT, PLAN_CONFIRM, PLAN_PUBLISH,
MEMBER_MANAGE, TEMPORARY_GRANT_MANAGE, AUDIT_VIEW
```

授权结果不是简单 Boolean：

```java
public sealed interface AuthorizationDecision {
    record Allowed(FieldProjection fields, ConstraintSet constraints)
        implements AuthorizationDecision {}
    record Denied(DenialCode code, String messageKey)
        implements AuthorizationDecision {}
}
```

`ConstraintSet` 可包含可编辑字段、专业范围、最大对象范围、是否需要 Leader、是否禁止自审等。

### 29.5 授权算法

```text
1. 校验会话、租户、用户 active 和 sessionVersion
2. 校验项目 Membership 在有效期内
3. 合并角色 Assignment 与未过期 TemporaryGrant
4. 根据对象的 project/build/profession/category/state 缩小 scope
5. 执行职责分离：自审、跨专业、发布人/确认人限制
6. 产生 action Allow/Deny + reason + field projection
7. command 执行前再次校验对象当前状态和 rowVersion
```

策略代码采用显式 Policy 类和组合，不在数据库存可执行表达式。一期不引入通用 RBAC/ABAC 规则引擎。

### 29.6 登录和同步

```mermaid
sequenceDiagram
    participant B as "Browser"
    participant O as "OAuth Adapter"
    participant F as "Feishu"
    participant I as "Identity Module"
    participant D as "Directory Sync Job"
    participant DB as "PostgreSQL"

    B->>O: "GET /oauth/feishu/start"
    O->>F: "authorize(state, PKCE, redirectUri)"
    F-->>O: "authorization code"
    O->>F: "server-side token exchange"
    O->>F: "get current user identity"
    O->>I: "login(FeishuIdentity)"
    I->>DB: "upsert identity; load memberships; create session"
    I-->>B: "HttpOnly/Secure/SameSite cookie"

    D->>F: "periodic authorized directory delta"
    F-->>D: "users/departments/status"
    D->>I: "reconcile identities"
    I->>DB: "disable departed users; increment sessionVersion"
```

飞书 tenant access token 只保存在服务端短期缓存/加密 Secret 中。Browser 从不接触飞书 access token。

### 29.7 权限管理页面对应 command

管理员页面调用显式 command：

```text
AddProjectMember
AssignProjectRole
ChangeMemberGrade
SetProfessionalScope
GrantTemporaryCapability
RevokeTemporaryGrant
DisableMembership
SyncIdentityFromFeishu
```

每个 command 需要授权、原因、有效期、审计和通知。批量导入成员必须先预检差异，不能按飞书部门静默覆盖人工项目角色。

### 29.8 缓存与失效

一期授权查询可使用进程内短 TTL 缓存，key 至少包含 `userId/projectId/permissionVersion`。角色或 Grant 变化时递增 permissionVersion 并发布 `PermissionChanged`；高影响 command 不依赖过期缓存，必要时直读。

## 30. 通用与基础设施 Module

### 30.1 Shared Kernel 白名单

```text
TenantId, ProjectId, BuildId, ActorId, CorrelationId,
RowVersion, BusinessDate, WorkingDays, Percentage, Money
```

禁止出现：`CommonService`、`BaseController`、`BaseEntity`、`CommonRepository`、全局业务 Exception、万能 `Map<String,Object>`。

### 30.2 Platform Interfaces 与 Adapters

| Interface/Seam | 生产 Adapter | 测试 Adapter | Interface owner |
|---|---|---|---|
| EnterpriseIdentityProvider | Feishu OAuth/Directory | FakeFeishu | Identity & Access |
| FileStore | 企业对象存储或加密 Local Store | InMemory/Temp Store | Evidence |
| VirusScanner | 企业扫描服务/ClamAV | Deterministic Fake | Evidence |
| DomainClock | System UTC + BusinessCalendar | FixedClock | Shared platform |
| IdGenerator | UUIDv7 | Deterministic IDs | Shared platform |
| NotificationSender | Feishu message Adapter | Capturing Fake | Notification |
| ExternalMasterData | 后续 PLM/ERP Adapter | Stub Fixture | Import/Integration |

Repository 通常只有 PostgreSQL 实现，但 Testcontainers 可以运行真实 PostgreSQL，因此不为每张表创建纯 Mock Repository。聚合存取 Interface 仅在确实隐藏复杂持久化语义时建立。

### 30.3 配置 Module

配置按 owner 分包并使用 `@ConfigurationProperties`：

```text
ringflow.security.*
ringflow.feishu.*
ringflow.evidence.*
ringflow.jobs.*
ringflow.planning.*
ringflow.imports.*
ringflow.observability.*
```

配置启动时 fail-fast 校验；生产缺 Secret、使用 fake Adapter、Evidence 不可写、数据库 migration 未完成时拒绝 ready。

## 31. HTTP、错误与文档规范

### 31.1 URI 与 command

- 查询资源：`GET /api/projects/{projectId}/builds/{buildId}/...`；
- 状态迁移使用业务动作：`POST .../submissions/{id}:approve`；
- command body 含 `baseVersion`，高风险重试含 `Idempotency-Key`；
- 分页使用 cursor，不依赖易漂移 offset；
- ETag/If-Match 可用于编辑资源，不能与 body version 语义冲突；
- 时间统一 ISO-8601，业务日期明确时区/日历。

### 31.2 DTO

- Request/Response 与 Domain 类型分离；
- OpenAPI 生成前端类型，后端 DTO 可由契约校验但不生成 Domain；
- 响应不泄漏内部表 ID、栈、SQL 和无权字段；
- `null`、缺失字段和空数组含义写入 schema；
- 聚合行、occurrence、Material、PartNumber 使用不同 schema。

### 31.3 Error Code

格式：`<MODULE>_<SUBJECT>_<REASON>`，例如：

```text
BOM_DRAFT_VERSION_CONFLICT
FACT_REVIEW_SELF_APPROVAL_FORBIDDEN
IAM_PROFESSIONAL_SCOPE_MISMATCH
PLAN_CONFIRMATION_MISSING
EVIDENCE_SCAN_REJECTED
IMPORT_TEMPLATE_VERSION_UNSUPPORTED
```

错误码一经发布不复用语义；HTTP status 表达协议类别，error code 表达业务原因。

### 31.4 后端必须维护的文档

```text
docs/architecture/backend/
  modules.md                  # Module、owner、Interface、依赖
  transactions.md             # command 事务和并发策略
  jobs-and-outbox.md           # 状态、租约、重试、告警
docs/data/
  erd.md
  dictionary.md
  retention.md
docs/security/
  identity-feishu.md
  permission-matrix.md
  threat-model.md
docs/api/
  state-catalog.md
  error-codes.md
docs/operations/
  deploy.md
  backup-restore.md
  incident-runbook.md
```

公开 Module Interface 写 Javadoc，重点描述不变量、授权、事务、错误、幂等和性能，而不是重复方法名。

## 32. 数据库和 migration 细则

### 32.1 Schema 命名

- 表/列 `snake_case`，主键 `<entity>_id`；
- 所有业务表含 `tenant_id`，项目域表含 `project_id`；
- 可变记录含 `row_version`；
- 审计时间使用 `created_at/updated_at` UTC instant；业务日期单独 `*_date`；
- 软删除只在业务确实需要恢复/历史显示时使用，不能替代版本模型；
- JSONB 仅用于稳定性低的外部原文/快照，不代替可查询核心列。

### 32.2 Flyway

- 文件名 `Vyyyy_mm_dd_HHmm__meaningful_name.sql`；
- 已进入共享环境的 migration 不修改，只追加；
- DDL 与大数据回填分阶段；
- 新非空列使用“加 nullable → 回填 → 校验 → not null”；
- 索引评估锁表和并发创建能力；
- destructive migration 需要 ADR、备份、验证查询和回滚/前滚方案；
- CI 验证 empty → latest 和 previous-production → latest 两条路径。

### 32.3 数据保留

Published 基线、审核、EvidenceVersion 和业务审计按业务要求长期保留；技术日志、Job payload、导入原始文件和临时 quarantine 分别配置保留期。清理使用受审计 Job，禁止级联误删审计/证据链。

## 33. 后端扩展路径

### 33.1 新业务 Module

新增 Module 的顺序：定义业务语言和 owner → 设计小 Interface → 定义表 ownership → 写 Module Interface 测试 → 实现 Application/Domain → 加 Adapter → 添加 OpenAPI/事件/审计 → 通过 Modulith/ArchUnit。

### 33.2 新外部系统

1. 在拥有业务语义的 Module 定义 Port；
2. 将外部 DTO 映射为本地 command/value；
3. 生产 HTTP/SDK Adapter + 测试 Fake Adapter；
4. 保存 external id/version/source；
5. 设计幂等、限流、重试、对账和告警；
6. 远程失败不污染本地事务。

### 33.3 拆 Worker

若 Job backlog 持续超过 SLO，可使用同一 `ringflow-app` 镜像以 `web`/`worker` profile 分进程部署。代码和数据库 Job Interface 不变，只调整线程池和部署拓扑。

### 33.4 拆服务

只有当某业务 Module 需要独立发布/扩容/安全域，并已经具备稳定 Interface、独立表 ownership 和契约测试时才提取。先通过 Outbox 将跨 Module 同步副作用改为异步，再迁移数据和 Adapter；禁止直接从模块化单体一步改成共享数据库微服务。

## 34. 后端 Definition of Done

每个后端 Story 合并前至少确认：

- 所属 Module 和数据 owner 明确；
- Interface 小而完整，调用方不需要了解 Implementation；
- command 的授权、状态、事务、并发、幂等和审计已定义；
- enum/错误码/OpenAPI/数据库约束一致；
- 外部调用不在数据库事务内；
- 日志不含敏感信息且 correlation 可贯穿；
- migration 可从空库和上一基线运行；
- Module Interface、数据库集成和拒绝路径有测试；
- 文档、权限矩阵、状态目录和 Runbook 已按变化更新；
- `mvnw clean verify`、Modulith、ArchUnit、SCA 和 SBOM 门禁通过。
