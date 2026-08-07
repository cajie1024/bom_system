# RingFlow 开发方案总设计

**版本：** v1.1  
**日期：** 2026-08-07  
**状态：** 开发与技术评审候选  
**产品基线：** PRD v1.5、交互规范 v1.9、HTML Demo v15  
**技术输入：** 技术架构 v0.1、10 人部署修订 v0.2  
**替代关系：** 本文替代技术架构 v0.1 的工程、身份、构建与运行结论；部署容量和备份细节继续参考 v0.2  
**上一版本：** RingFlow_Development_Solution_Design_v1.0.md

> v1.1 将原开发方案拆为“总设计、前端设计、后端设计”三个评审面。本文负责系统架构、技术栈、跨端契约、业务流程、关键时序和交付总计划；前后端实现细节分别进入独立文档。

## 0. 文档体系

| 文档 | 评审对象 | 主要内容 |
|---|---|---|
| 本文：开发方案总设计 v1.1 | 产品、架构、前后端、QA、IT | 总体架构、技术栈、跨端流程、时序、迭代和门禁 |
| [RingFlow_Frontend_Architecture_Design_v1.0.md](RingFlow_Frontend_Architecture_Design_v1.0.md) | 前端、产品、QA | 前端 Module、路由、状态、表格、表单、权限呈现、性能和测试 |
| [RingFlow_Backend_Architecture_Design_v1.0.md](RingFlow_Backend_Architecture_Design_v1.0.md) | 后端、架构、QA、IT | 领域 Module、Interface、数据库、事务、作业、权限、Evidence 和集成 |
| [开发方案 v1.0](RingFlow_Development_Solution_Design_v1.0.md) | 项目管理参考 | 原始完整实施清单和 Sprint 细项，保留用于追溯 |
| [部署修订 v0.2](RingFlow_Technical_Architecture_Deployment_Profile_v0.2.md) | IT、运维 | 10 人规模单应用部署、备份和恢复 |

三份新设计使用同一 OpenAPI、状态机、权限矩阵和验收编号。前后端文档不得各自定义同名但语义不同的业务状态。

## 1. 总体结论

### 1.1 架构形态

RingFlow 一期采用：

> **React SPA + Spring Boot 模块化单体 + PostgreSQL + 受控 Evidence 存储。**

代码按前端 Feature 和后端领域 Module 分开，生产按 10 人使用规模合并成一个 `ringflow-app` 部署单元。部署合并不代表代码混合：前后端通过 OpenAPI 契约协作，领域规则只在后端 Implementation 中存在。

### 1.2 开发原则

1. 先稳定对象、状态、权限和 Interface，再实现页面。
2. 按端到端业务切片交付，每个迭代包含前端、后端、数据库、审计和测试。
3. 角色切换只改变 capability、字段和动作，不复制整套页面。
4. Published 基线不可变；任何修改创建新草稿或事实版本。
5. 计划引擎是无 I/O 的深 Module；作业编排处理快照、执行和持久化。
6. Evidence 是业务证据，不是普通附件；上传、扫描、提交、审核和下载均受控。
7. v15 是能力与交互回归基线；未签字不得删除功能。

## 2. 技术栈

### 2.1 前端

| 类别 | 选择 | 用途 |
|---|---|---|
| 工程运行时 | Node.js 24 LTS | 本地开发、CI 和 Vite 构建；不进入生产请求链 |
| 包管理 | pnpm 10.x，`packageManager` 锁定 | 可复现依赖安装、脚本和 lockfile |
| 语言 | TypeScript | 页面、Feature、生成客户端和测试 |
| UI 框架 | React 19.2 | 复杂业务工作台 |
| 构建 | Vite 8 | SPA 开发与构建 |
| 路由 | React Router 7 | 项目/Build/模式/对象级 URL 状态 |
| 服务端状态 | TanStack Query | 查询缓存、mutation、失效、后台任务轮询 |
| 表格 | TanStack Table 8 + TanStack Virtual | BOM 树、大表格、组合筛选和虚拟滚动 |
| 组件底座 | Ant Design 6 + RingFlow Design Tokens | 表单、对话框、抽屉、日期、反馈和无障碍 |
| 表单 | React Hook Form + Zod | 物料、料号、设备、Evidence 和审批表单 |
| 测试 | Vitest + Testing Library + Playwright | Module 行为、页面与端到端验收 |

### 2.2 后端

| 类别 | 选择 | 用途 |
|---|---|---|
| 构建 | Maven Wrapper 3.9.16 | 统一 Windows/CI 构建，不依赖开发机全局 Maven |
| 语言/运行时 | Java 25 LTS | 领域、事务、作业和集成 |
| 应用框架 | Spring Boot 4.1 | Web、安全、配置、健康和任务 |
| 模块验证 | Spring Modulith 2.1 | Module 依赖、公开 Interface 和事务事件 |
| 安全 | Spring Security | 飞书 OAuth、会话、CSRF 和服务端授权 |
| 数据访问 | jOOQ 3.20.x | 类型安全 SQL、递归树、投影和批量查询 |
| 数据迁移 | Flyway | 版本化 DDL/DML |
| Excel | Apache POI 流式读取 | BOM、报价和设备文件预检 |
| 契约 | OpenAPI 3.1.2 | HTTP 契约和 TypeScript 客户端生成 |
| 测试 | JUnit 5 + Testcontainers + ArchUnit/Modulith | 领域、数据库、Interface 和架构规则 |

### 2.3 数据与运行

| 类别 | 选择 | 说明 |
|---|---|---|
| 主数据库 | PostgreSQL 18 | 版本、权限、计划、风险、作业、读模型和审计元数据 |
| 文件 | 企业对象存储；无则本地受控目录 Adapter | quarantine/active/revoked、哈希、扫描和异机备份 |
| 作业 | PostgreSQL 持久化作业表 | 10 人规模不引入消息队列 |
| 会话 | PostgreSQL/JDBC Session | 单应用部署不引入 Redis |
| 部署 | 单 OCI 镜像/JAR | React 静态资源、API 和后台任务同一部署单元 |
| 入口 | 企业网关/Nginx | HTTPS、域名和基础访问控制 |
| 观测 | Actuator、结构化日志、correlation ID；复用企业监控 | 不为 10 人系统单独搭建大型平台 |

### 2.4 明确不采用

- 不使用 Next.js SSR、GraphQL、MongoDB、图数据库；
- 不使用 Kubernetes、Redis、Kafka/RabbitMQ、Elasticsearch；
- 不在浏览器保存生产 JWT 或飞书 access token；
- 不建立 PM、采购、研发三套重复页面；
- 不将审批、风险、日期计算或字段权限写在前端。

## 3. 系统架构

### 3.1 上下文架构

```mermaid
flowchart LR
    USER["10 名项目成员"]
    ADMIN["平台管理员"]
    FEISHU["飞书 OAuth / 通讯录"]
    RING["RingFlow"]
    FILES["BOM / 报价 / 验收文件"]
    EXT["PLM / ERP / SRM / QMS / EAM（后续）"]

    USER -->|"计划、BOM、风险、设备、Evidence"| RING
    ADMIN -->|"成员、角色、临时授权"| RING
    RING <-->|"登录与组织身份"| FEISHU
    FILES -->|"版本化导入"| RING
    RING -.->|"外部 ID、版本和后续 Adapter"| EXT
```

RingFlow 是计划与风险编排层，不替代外部权威系统。所有外部事实必须保存来源、版本、时间和确认人。

### 3.2 逻辑架构

```mermaid
flowchart TB
    subgraph Browser["浏览器 · React SPA"]
        Shell["App Shell / Route Context"]
        Pages["Dashboard / BOM / Risk / Admin"]
        Features["Feature Modules"]
        Query["Query + Generated Client"]
        Shell --> Pages --> Features --> Query
    end

    subgraph Application["RingFlow App · Spring Boot"]
        HTTP["HTTP Adapter / OpenAPI"]
        IAM["Identity & Access"]
        BOM["BOM Versioning"]
        FACT["Professional Facts"]
        PLAN["Planning Engine"]
        JOB["Calculation Orchestration"]
        CAP["Capacity"]
        EQ["Equipment"]
        RISK["Risk"]
        PUB["Plan Publication"]
        EVD["Evidence"]
        QUERY["Workbench Query"]
        AUDIT["Audit"]
        HTTP --> IAM
        HTTP --> BOM
        HTTP --> FACT
        HTTP --> CAP
        HTTP --> EQ
        HTTP --> RISK
        HTTP --> PUB
        HTTP --> EVD
        HTTP --> QUERY
        FACT --> JOB
        BOM --> JOB
        CAP --> JOB
        EQ --> JOB
        JOB --> PLAN
        JOB --> RISK
        RISK --> QUERY
        PUB --> QUERY
    end

    subgraph Storage["数据与外部 Adapter"]
        PG[("PostgreSQL 18")]
        OBJ["Evidence Storage"]
        FS["Feishu Adapter"]
        IMP["Excel Import Adapter"]
    end

    Query --> HTTP
    Application --> PG
    EVD --> OBJ
    IAM --> FS
    IMP --> BOM
    IMP --> FACT
```

### 3.3 10 人生产部署

```mermaid
flowchart LR
    B["Chrome / Edge"] -->|"HTTPS"| G["企业网关 / Nginx"]
    G --> APP["ringflow-app\nReact + API + Jobs"]
    APP --> PG[("PostgreSQL 18")]
    APP --> EV["Evidence Storage"]
    APP --> F["Feishu Open Platform"]
    PG --> BK["异机备份"]
    EV --> BK
```

默认只有一个 App 实例。后台任务与在线请求使用不同线程池、连接配额和持久化状态；若后续作业影响在线请求，可拆 Worker，而不改变业务 Module Interface。

## 4. 前后端职责

| 责任 | 前端 | 后端 |
|---|---|---|
| 身份 | 发起登录、显示当前用户 | OAuth 回调、会话、user_id 映射和停用 |
| 权限 | 消费 capability，显示/禁用并解释 | 最终授权、字段裁剪、拒绝和审计 |
| 路由 | 保存 Project/Build/模式/对象焦点 | 校验上下文，返回对象祖先链和可访问状态 |
| 表格 | 虚拟化、交互、键盘、视图状态 | 筛选、排序、树查询、聚合和权限投影 |
| 表单 | 本地校验、草稿、未保存保护 | 最终校验、版本、并发和状态机 |
| 计划 | 展示输入、进度、结果和解释 | 快照、倒排、关键路径、局部重算 |
| 风险 | 展示四轴、双轨、行动和跳转 | 规则、定级、关闭门禁和影响链 |
| Evidence | 选择文件、进度、提交和审核交互 | 上传票据、扫描、版本、授权和审计 |
| 敏感价格 | 不缓存无权字段 | 查询阶段剔除、临时授权和导出审计 |
| 导入 | 向导、预检结果、错误下载 | 流式读取、Staging、校验、幂等应用 |

核心原则：前端不推断业务真相，后端不决定视觉布局。两端只在 OpenAPI、状态枚举、capability 和错误码这些真实 Seam 上协作。

## 5. 后端 Module 与数据流

### 5.1 核心 Module

| Module | 小 Interface | 深 Implementation |
|---|---|---|
| Identity & Access | `authorize`、`capabilities`、`synchronize` | 飞书身份、成员、角色、职级、临时授权、会话和权限版本 |
| BOM Versioning | `createDraft`、`apply`、`validate`、`compare`、`publish` | 树、occurrence、物料、料号、版本、差异和并发 |
| Professional Facts | `record`、`submit`、`review` | LT、承诺、实际、来源、有效期、Staff/Leader 审核 |
| Planning Engine | `calculate(snapshot)` | 模板、日历、依赖图、倒排、关键路径和缺失输入 |
| Calculation Orchestration | `request`、`status`、`cancel` | 输入快照、作业、幂等、局部范围、结果持久化 |
| Capacity | `evaluate` | Need、Available、Gap、良率、共享资源和 Unknown |
| Equipment | `applyStageCommand`、`readiness` | 六节点、LT、前置、订单、验收和物料依赖 |
| Risk | `evaluate`、`report`、`completeAction`、`accept` | 四轴、人工风险、供应商动作、影响链和关闭规则 |
| Evidence | `requestUpload`、`activate`、`submit`、`review`、`authorizeDownload` | 隔离、扫描、哈希、版本、审核和下载授权 |
| Plan Publication | `createDraft`、`submit`、`confirm`、`publish` | 五态、差异、受影响角色和发布门禁 |
| Workbench Query | `dashboard`、`bomWorkspace`、`riskRoom` | 页面读模型、统一统计和敏感字段投影 |

### 5.2 事务边界

- 一个业务 command 在一个 Module 事务内完成状态、审计摘要和 Outbox；
- Module 之间通过公开 Interface 或事务事件协作，不跨 Module 直接更新表；
- Planning Engine 无事务和 I/O，只处理不可变输入；
- Workbench Query 只读，不成为事实权威；
- 外部飞书、文件扫描和未来 PLM/ERP 调用不放进长数据库事务。

## 6. 核心业务流程

### 6.1 建立项目与受控基线

```mermaid
flowchart LR
    A["飞书用户同步"] --> B["管理员配置项目成员/角色/审核人"]
    B --> C["PM 创建 Project、Build、Gate、Calendar"]
    C --> D["研发导入或创建 BOM Draft"]
    D --> E["结构/物料/料号校验"]
    E --> F["研发提交，Leader 审核"]
    F --> G["BOM Published"]
```

### 6.2 专业事实与计划重算

```mermaid
flowchart LR
    B["Published BOM + Build"] --> T["实例化分类 Workflow"]
    T --> RD["研发事实 / Evidence"]
    T --> PR["采购 LT / 供应 / 产能 / 设备"]
    RD --> S["PlanningInputSnapshot"]
    PR --> S
    S --> C["CalculationRun"]
    C --> P["计划窗口 / 预测 / 关键路径"]
    P --> R["风险四轴 / 影响链"]
    R --> W["Dashboard / BOM / Risk Room"]
```

### 6.3 风险行动闭环

```mermaid
flowchart LR
    O["系统或人工风险 Open"] --> A["创建并执行 Action"]
    A --> D["Action Done"]
    D --> U["更新源事实或 Evidence"]
    U --> C["新 CalculationRun"]
    C --> Q{"关闭条件满足？"}
    Q -->|"是"| X["Closed / 待确认关闭"]
    Q -->|"否"| O
```

Action Done 不等于风险关闭；用户必须修改真实来源或提交有效证据，系统再按最新输入计算。

### 6.4 计划确认与发布

```mermaid
flowchart LR
    F["Working Forecast"] --> D["PM 创建 Draft"]
    D --> DIFF["计算差异与受影响专业"]
    DIFF --> P["PendingConfirmation"]
    P --> RD["研发确认/退回"]
    P --> PR["采购确认/退回"]
    RD --> G{"必需确认齐全？"}
    PR --> G
    G -->|"否"| D
    G -->|"是"| PUB["PM 发布 Published Baseline"]
    PUB --> OLD["旧基线 Superseded"]
```

## 7. 关键时序图

### 7.1 飞书登录与权限加载

```mermaid
sequenceDiagram
    actor U as "用户"
    participant W as "React SPA"
    participant A as "RingFlow App"
    participant F as "飞书 OAuth"
    participant I as "Identity & Access"
    participant D as "PostgreSQL"

    U->>W: "访问业务页面"
    W->>A: "GET /api/session"
    A-->>W: "401 + 登录地址"
    W->>A: "GET /login/feishu"
    A->>A: "生成 state + PKCE"
    A-->>U: "重定向飞书"
    U->>F: "授权登录"
    F-->>A: "callback(code, state)"
    A->>F: "交换 token 并获取用户身份"
    F-->>A: "tenant_key/open_id/user_id"
    A->>I: "resolveIdentity + createSession"
    I->>D: "校验账号、成员和角色"
    D-->>I: "身份与权限版本"
    I-->>A: "安全会话"
    A-->>W: "HttpOnly Cookie + redirect"
    W->>A: "GET /api/session"
    A-->>W: "用户、项目、capabilities"
```

### 7.2 BOM 编辑、Evidence 提交与 Leader 审核

```mermaid
sequenceDiagram
    actor S as "研发 Staff"
    actor L as "研发 Leader"
    participant W as "React SPA"
    participant B as "BOM Module"
    participant E as "Evidence Module"
    participant V as "Scan Adapter"
    participant D as "PostgreSQL"

    S->>W: "编辑 BOM occurrence"
    W->>B: "apply(command, baseVersion)"
    B->>D: "鉴权、乐观锁、保存新草稿版本"
    D-->>B: "newVersion + auditId"
    B-->>W: "保存成功"
    S->>W: "选择证据文件"
    W->>E: "requestUpload(subject, metadata)"
    E-->>W: "upload ticket"
    W->>E: "上传至 quarantine"
    E->>V: "文件校验与扫描"
    V-->>E: "clean + checksum"
    E->>D: "激活 EvidenceVersion"
    E-->>W: "Active"
    S->>W: "提交完成审核"
    W->>E: "submit(objectVersion, evidenceVersions)"
    E->>D: "冻结提交快照"
    E-->>W: "SubmittedForReview"
    L->>W: "打开待审核项"
    W->>E: "review(approve/comment)"
    E->>D: "校验同专业、非本人、版本未变化"
    D-->>E: "ApprovedComplete + audit"
    E-->>W: "审核完成"
```

### 7.3 事实变更、局部重算与风险更新

```mermaid
sequenceDiagram
    actor P as "采购/研发"
    participant W as "React SPA"
    participant F as "Professional Facts"
    participant O as "Calculation Orchestration"
    participant J as "Background Job"
    participant E as "Planning Engine"
    participant R as "Risk Module"
    participant Q as "Workbench Query"

    P->>W: "保存 LT/承诺/实际/设备节点"
    W->>F: "record(command, evidenceVersion)"
    F-->>W: "FactVersion + affectedObjects"
    F->>O: "FactChanged event"
    O->>O: "确定受影响 PlanUnit，创建快照与 Run"
    O-->>W: "CalculationRunId"
    W->>O: "轮询状态"
    J->>O: "领取 Pending Run"
    J->>E: "calculate(snapshot)"
    E-->>J: "预测、关键路径、缺失输入"
    J->>O: "保存不可变结果"
    O->>R: "evaluate(latest result)"
    R->>Q: "刷新风险和工作台投影"
    O-->>W: "Succeeded"
    W->>Q: "刷新当前对象"
    Q-->>W: "新计划与风险解释"
```

### 7.4 计划确认与发布

```mermaid
sequenceDiagram
    actor PM as "项目经理"
    actor RD as "研发 Leader"
    actor PR as "采购 Leader"
    participant W as "React SPA"
    participant P as "Plan Publication"
    participant A as "Identity & Access"
    participant D as "PostgreSQL"
    participant Q as "Workbench Query"

    PM->>W: "从预测创建计划草稿"
    W->>P: "createDraft(forecastRunId)"
    P->>D: "保存 Draft 与差异"
    P-->>W: "Draft + affectedRoles"
    PM->>W: "提交确认"
    W->>P: "submit(version)"
    P-->>RD: "研发确认任务"
    P-->>PR: "采购确认任务"
    RD->>W: "确认技术/BOM 影响"
    W->>P: "confirm(RD, version)"
    PR->>W: "确认供应/价格/LT 影响"
    W->>P: "confirm(PROC, version)"
    PM->>W: "发布"
    W->>P: "publish(version, If-Match)"
    P->>A: "authorize + validate confirmations"
    A-->>P: "Allowed"
    P->>D: "事务写 Published，旧基线 Superseded，追加审计/Outbox"
    D-->>P: "PublishedVersion"
    P->>Q: "刷新投影"
    P-->>W: "发布成功 + 差异摘要"
```

### 7.5 Excel 导入

```mermaid
sequenceDiagram
    actor U as "研发/采购"
    participant W as "React SPA"
    participant E as "Evidence Module"
    participant I as "Import Module"
    participant S as "Staging Tables"
    participant M as "Business Module"

    U->>W: "选择 BOM/报价文件"
    W->>E: "上传、扫描、激活"
    E-->>W: "EvidenceVersionId"
    W->>I: "create ImportBatch(type, templateVersion, evidence)"
    I->>S: "流式解析并保存原始行"
    I->>I: "字段、类型、枚举、关系和重复校验"
    I-->>W: "Precheck result + errors"
    alt "存在错误"
        W-->>U: "下载错误明细并重新上传"
    else "预检通过"
        U->>W: "确认应用"
        W->>I: "confirm(batch, idempotencyKey)"
        I->>M: "调用版本化 command"
        M-->>I: "Draft/Fact versions"
        I-->>W: "Applied + 对账摘要"
    end
```

## 8. 跨端契约

### 8.1 OpenAPI 是 HTTP 唯一事实源

- OpenAPI 文件进入版本控制并先于两端代码评审；
- 后端根据契约实现，前端生成 TypeScript client 和 DTO；
- CI 检查 breaking change、生成结果是否最新；
- 前端不得手写另一套同名 DTO；
- API 不暴露数据库表结构，返回页面所需的稳定业务投影。

### 8.2 页面响应包

```json
{
  "data": {},
  "context": {
    "projectId": "P-001",
    "buildId": "DVT2",
    "dataVersion": "v18",
    "calculationRunId": "RUN-123"
  },
  "capabilities": {
    "allowedActions": ["VIEW", "SUBMIT"],
    "fieldAccess": {"exactPrice": "HIDDEN"},
    "deniedReasons": {"APPROVE": "REQUIRES_RD_LEADER"}
  }
}
```

capability 用于呈现，command 仍必须重新鉴权。无权精确价格不出现在 `data`、缓存、日志和埋点中。

### 8.3 错误契约

统一 Problem Details 扩展字段：

```json
{
  "type": "https://ringflow/errors/version-conflict",
  "title": "草稿版本已变化",
  "status": 409,
  "code": "BOM_DRAFT_VERSION_CONFLICT",
  "detail": "当前草稿已由其他成员更新",
  "correlationId": "...",
  "fieldErrors": [],
  "recoveryAction": {"type": "OPEN_DIFF", "href": "..."}
}
```

### 8.4 事件契约

一期事件保存在事务 Outbox，由同应用后台任务消费：

- `BomVersionPublished`；
- `ProfessionalFactChanged`；
- `CompletionApproved`；
- `EquipmentCheckpointChanged`；
- `CalculationRunCompleted`；
- `RiskStateChanged`；
- `PlanBaselinePublished`；
- `PermissionChanged`。

事件包含 `eventId`、`tenantId`、`projectId`、`subjectId`、`subjectVersion`、`occurredAt`、`actorId` 和 `correlationId`。消费者必须幂等。

### 8.5 共享状态词典

以下状态名属于跨端契约。后端负责迁移合法性，前端只按返回状态与 capability 呈现，不自行推导：

| 对象 | 标准状态 | 关键约束 |
|---|---|---|
| BOM Version | `Draft / Imported / Validated / Published / Superseded` | `Published` 不可原位修改 |
| 完成审核 | `Draft / SubmittedForReview / ApprovedComplete / Rejected` | 提交不等于完成；Leader 审核后才形成有效事实 |
| Evidence | `Uploading / Scanning / Active / Rejected / Superseded` | 非 `Active` 版本不得满足门禁 |
| 后台作业 | `Pending / Running / Succeeded / Failed / Obsolete / Cancelled` | 新输入可使旧运行变为 `Obsolete` |
| 风险 | `Open / PendingCloseConfirmation / Closed` | Action `Done` 不直接等于风险 `Closed` |
| 计划版本 | `Draft / PendingConfirmation / Confirmed / Published / Superseded` | 发布前必须完成受影响角色确认 |

状态显示文案可以本地化，枚举值、迁移规则和审计语义不得由前后端分别命名。

## 9. 非功能架构

### 9.1 性能

| 场景 | 目标 | 责任 |
|---|---|---|
| 驾驶舱首屏 | 典型项目 3 秒内可交互 | 后端投影 + 前端渐进加载 |
| 10k occurrence 树/筛选 | 2 秒内返回首批 | 服务端索引/查询 + 前端虚拟化 |
| 对象精确定位 | 1 秒内返回目标和祖先链 | 后端 focus query + 前端展开滚动 |
| 普通 command | p95 500 ms 内 | 短事务、无外部长调用 |
| 重算/导入 | 立即返回 Job ID | 后台作业和状态轮询 |

### 9.2 安全

- 飞书 OAuth state + PKCE，token 不进入浏览器；
- HttpOnly/Secure/SameSite 会话 Cookie；
- 服务端默认拒绝、对象/字段/动作/附件统一授权；
- Evidence 隔离、扫描、哈希和短时下载授权；
- SQL、Excel 公式、文件名、导出和日志注入防护；
- 审计只追加，价格与个人信息脱敏。

### 9.3 可恢复

- 单应用允许 5–15 分钟计划维护；
- 默认 RPO 4 小时、RTO 4–8 小时；
- 数据库与 Evidence 异机备份；
- 每季度恢复演练；
- Published 数据、EvidenceVersion 和 CalculationRun 可按版本还原。

## 10. 交付流程

### 10.1 开发流水

```mermaid
flowchart LR
    R["Story Ready\n对象/权限/状态/交互/AC"] --> C["契约与 Interface 评审"]
    C --> D["前后端 + Migration 并行开发"]
    D --> T["Module/组件/契约测试"]
    T --> I["Integration 自动部署"]
    I --> E["正式页面 E2E"]
    E --> V["每周业务演示"]
    V -->|"通过"| M["合并验收基线"]
    V -->|"不通过"| D
```

### 10.2 迭代总表

| 阶段 | 周期 | 端到端成果 |
|---|---:|---|
| Gate A | 1 周，可并行 | 权限、数据字典、模板、样本、环境和 Owner |
| Sprint 0 | 第 1–2 周 | 工程、CI、10k BOM、计划和 Evidence Spike |
| Sprint 1 | 第 3–4 周 | 飞书登录、项目、角色、页面框架和审计 |
| Sprint 2 | 第 5–6 周 | BOM 版本、层级、物料、料号和精确定位 |
| Sprint 3 | 第 7–8 周 | Evidence、Staff 提交、Leader 审核和权限闭环 |
| Sprint 4 | 第 9–10 周 | 专业事实、分类模板、业务日历和计划倒排 |
| Sprint 5 | 第 11–12 周 | 供应、产能、设备六节点和 Excel 预检 |
| Sprint 6 | 第 13–14 周 | 全量/人工风险、双轨和驾驶舱双视角 |
| Sprint 7 | 第 15–16 周 | 计划确认发布、完整导入、安全与性能加固 |
| Sprint 8 | 第 17–18 周 | UAT、真实数据、恢复演练和 10 人上线 |

详细 Story、DoR、DoD、测试和迁移步骤保留在开发方案 v1.0；前后端任务拆分以两份架构设计为准。

## 11. 评审门禁

### 11.1 开发前

- 技术栈和单应用部署确认；
- 前后端文档的 Module、Interface 和目录评审完成；
- OpenAPI、权限矩阵、数据字典和状态机有 Owner；
- 飞书测试应用和脱敏真实 BOM/报价样本就绪；
- v15 能力清单冻结，Design System Owner 明确。

### 11.2 合并前

- Module 依赖无环且只通过公开 Interface；
- OpenAPI 生成客户端无差异；
- 页面、API、导入、导出和附件权限正反向测试通过；
- migration 可从空库和上一版本升级；
- 相关 PRD AC、交互场景和 v15 回归通过。

### 11.3 上线前

- 17 个 PRD 主场景和交互验收矩阵通过；
- P0/P1 为 0，P2 有批准的规避方案；
- 10k/50k BOM、导入、重算和发布冲突测试通过；
- 精确价格响应、Evidence 安全、备份恢复和权限审计通过；
- 产品、项目、研发、采购、IT 和安全签字。

## 12. 文档责任边界

### 总设计负责

- 为什么选这些技术和架构；
- 前后端怎样协作；
- 系统主流程和关键时序；
- 共同非功能指标和总体交付节奏。

### 前端设计负责

- 页面/Feature/共享 UI Module；
- 路由和状态归属；
- 大 BOM、表单、Evidence、权限和错误交互；
- 前端性能、无障碍、测试和构建。

### 后端设计负责

- 领域 Module、Interface 和依赖；
- command/query、事务、事件、作业和 Adapter；
- 数据库、授权、计划、风险、Evidence 和导入；
- 后端测试、安全、观测和运行。

同一规则只能有一个事实源：业务规则在后端设计，呈现规则在前端设计，跨端数据形状在 OpenAPI。若三份文档冲突，先修订总设计和契约，再进入开发。

---

# 第二部分：工程架构基线

前半部分回答“RingFlow 要交付哪些业务能力、主要流程如何闭环”；本部分回答“代码如何组织、依赖怎样受控、系统怎样运行、以后怎样扩展”。两部分共同构成开发基线，不能只评审其中一部分。

## 13. 架构决策摘要

| 决策 | 结论 | 主要理由 |
|---|---|---|
| 代码仓 | 单 Git Repository | 10 人产品团队需要一次变更可同时修改 OpenAPI、前端、后端、迁移和文档 |
| 前后端 | 源码分工程、运行同部署单元 | 保持工程边界，同时降低部署和运维复杂度 |
| 后端形态 | DDD 战术建模的模块化单体 | 业务复杂度高、运行规模小，优先保证领域清晰和事务一致性 |
| 后端分层 | 每个业务 Module 内部采用 Interface Adapter / Application / Domain / Infrastructure | 保持业务 Locality；不采用全局 Controller/Service/DAO 横切目录 |
| 构建 | 前端 pnpm；后端 Maven Wrapper | 锁定工具链，开发机与 CI 一致 |
| 数据 | 一个 PostgreSQL 实例、按 Module ownership 管表 | 一期不做分布式事务；禁止跨 Module 直接写表 |
| 异步 | PostgreSQL Job + Outbox | 支撑重算、导入、扫描；10 人规模无需消息中间件 |
| 身份 | 飞书 OAuth + RingFlow 本地业务授权 | 飞书确认“是谁”，RingFlow 决定“在什么项目能做什么” |
| 文件 | Evidence Port + 受控存储 Adapter | 隔离具体文件系统/对象存储，统一扫描、版本和授权 |
| 契约 | OpenAPI、共享状态词典、Problem Details、领域事件 | 前后端不各自发明 DTO、状态和错误 |
| 部署 | 单 OCI 镜像/可执行 JAR + PostgreSQL + Evidence 存储 | 适合 10 人，备份、恢复和升级路径清晰 |

### 13.1 为什么不是传统全局三层架构

传统的 `controller/ service/ dao/` 顶层目录会把同一业务规则分散到整个工程。RingFlow 采用“按业务 Module 垂直组织，Module 内部分层”：

```text
不采用：                         采用：
controller/                     bom/
  BomController                  interfaceadapter/
service/                         application/
  BomService                     domain/
dao/                             infrastructure/
  BomDao                        risk/
                                  ...
```

因此结论不是“DDD 或三层架构二选一”，而是：

> 用 DDD 定义业务 Module、聚合、值对象和业务语言；在每个 Module 内，用清晰分层控制依赖方向；在外部系统处使用 Port/Adapter。

### 13.2 为什么不是微服务

一期没有独立扩缩容、独立发布和团队自治需求。提前拆微服务只会引入网络失败、分布式事务、链路追踪和多环境部署。代码 Module 先保持可提取，但不为假想的未来支付当前复杂度。

## 14. RingFlow 架构屋

```mermaid
flowchart TB
    ROOF["屋顶：Build 计划可承诺、风险可解释、过程可追溯、权限可审计"]

    subgraph VALUE["业务能力层"]
        V1["项目 / Build / Gate"]
        V2["BOM / 物料 / 料号"]
        V3["专业事实 / Evidence / 审核"]
        V4["计划倒排 / 产能 / 设备"]
        V5["Risk Room / 行动 / 发布"]
    end

    subgraph PILLARS["架构支柱"]
        P1["版本化与不可变基线"]
        P2["服务端授权与职责分离"]
        P3["可复现计算与解释链"]
        P4["端到端审计与证据"]
        P5["契约优先与自动化测试"]
    end

    subgraph PLATFORM["平台与通用能力"]
        A1["Identity / Access / Session"]
        A2["Audit / Logging / Observability"]
        A3["Job / Outbox / Idempotency"]
        A4["Import / File / Virus Scan"]
        A5["OpenAPI / Error / Capability"]
    end

    subgraph FOUNDATION["工程与运行基础"]
        F1["React + TypeScript + Vite"]
        F2["Java + Spring Boot + Modulith"]
        F3["PostgreSQL + jOOQ + Flyway"]
        F4["Maven / pnpm / CI / OCI"]
        F5["HTTPS / Backup / Restore / Secrets"]
    end

    ROOF --> VALUE --> PILLARS --> PLATFORM --> FOUNDATION
```

架构评审从上向下检查“技术是否服务业务”，故障分析从下向上检查“基础故障影响哪些能力”。任何新框架若不能增强至少一个支柱，不进入一期技术栈。

## 15. C4 视图

### 15.1 System Context

RingFlow 位于项目成员、平台管理员、飞书身份平台和未来 PLM/ERP/SRM/QMS/EAM 之间。飞书与外部系统都是外部依赖，不能成为领域模型内部对象；集成通过明确 Seam 进入。

### 15.2 Container 视图

```mermaid
flowchart LR
    U["项目成员 / 管理员"]
    FS["飞书 OAuth / 通讯录"]
    VS["病毒扫描"]
    EXT["未来 PLM / ERP / SRM / QMS / EAM"]

    subgraph RF["RingFlow System"]
        WEB["Web SPA\nReact / TypeScript"]
        APP["Application\nSpring Boot Modular Monolith"]
        ENGINE["Planning Engine Library\nPure Java"]
        DB[("PostgreSQL\n业务 / 作业 / 审计元数据")]
        STORE[("Evidence Store\nquarantine / active / revoked")]
    end

    U -->|"HTTPS"| WEB
    WEB -->|"same-origin /api"| APP
    APP -->|"OAuth / Directory Adapter"| FS
    APP -->|"in-process Interface"| ENGINE
    APP -->|"jOOQ / JDBC"| DB
    APP -->|"FileStore Interface"| STORE
    APP -->|"Scan Interface"| VS
    APP -.->|"future adapters + outbox"| EXT
```

生产中 SPA 静态资源由 APP 提供，因此只有一个域名和同源 Cookie。`Planning Engine Library` 是独立 Maven Module，但不是独立进程。

### 15.3 Application Module 视图

```mermaid
flowchart TB
    HTTP["HTTP / OpenAPI Adapters"]
    QUERY["Workbench Query"]
    IAM["Identity & Access"]
    PROJECT["Project Context"]
    BOM["BOM Versioning"]
    FACT["Professional Facts"]
    CAP["Capacity"]
    EQUIP["Equipment"]
    CALC["Calculation Orchestration"]
    ENGINE["Planning Engine"]
    RISK["Risk"]
    PLAN["Plan Publication"]
    EVD["Evidence"]
    IMPORT["Import"]
    PLATFORM["Platform: Audit / Job / Outbox / Idempotency"]

    HTTP --> IAM
    HTTP --> PROJECT
    HTTP --> BOM
    HTTP --> FACT
    HTTP --> CAP
    HTTP --> EQUIP
    HTTP --> RISK
    HTTP --> PLAN
    HTTP --> EVD
    HTTP --> IMPORT
    HTTP --> QUERY

    FACT --> EVD
    CAP --> EVD
    EQUIP --> EVD
    CALC --> ENGINE
    CALC --> PROJECT
    CALC --> BOM
    CALC --> FACT
    CALC --> CAP
    CALC --> EQUIP
    RISK --> CALC
    PLAN --> CALC
    IMPORT --> BOM
    IMPORT --> CAP
    IMPORT --> EQUIP

    IAM --> PLATFORM
    BOM --> PLATFORM
    FACT --> PLATFORM
    CAP --> PLATFORM
    EQUIP --> PLATFORM
    CALC --> PLATFORM
    RISK --> PLATFORM
    PLAN --> PLATFORM
    EVD --> PLATFORM
    IMPORT --> PLATFORM
```

箭头表示只通过被依赖 Module 的公开 Interface 调用。业务 Module 不得通过数据库表、Spring Bean 实现类或内部 DTO 绕过 Interface。

### 15.4 代码仓视图

```text
ringflow/
├─ frontend/                         # React SPA 独立工程
│  ├─ package.json
│  ├─ pnpm-lock.yaml
│  ├─ src/
│  └─ tests/
├─ backend/                          # Maven Reactor
│  ├─ .mvn/wrapper/
│  ├─ mvnw / mvnw.cmd
│  ├─ pom.xml                        # aggregator / dependency / plugin baseline
│  ├─ ringflow-planning-engine/      # 纯 Java 深 Module
│  └─ ringflow-app/                  # Spring Boot + 业务 Modules + Adapters
├─ api/
│  ├─ openapi.yaml                   # HTTP 唯一事实源
│  └─ examples/
├─ deploy/
│  ├─ Dockerfile
│  ├─ compose/
│  └─ nginx/
├─ docs/
│  ├─ architecture/
│  ├─ adr/
│  ├─ api/
│  ├─ data/
│  ├─ operations/
│  └─ testing/
├─ scripts/                          # 受评审的开发/迁移/校验脚本
└─ README.md                         # 10 分钟开发启动入口
```

这是一份 Repository，不引入跨语言 monorepo 框架。根目录脚本只编排 `pnpm` 与 `mvnw`，不隐藏它们的标准行为。

## 16. 运行与网络架构

```mermaid
flowchart LR
    USER["企业浏览器"]
    GATE["企业网关 / Nginx\nTLS / 域名 / 请求大小限制"]

    subgraph HOST["RingFlow 主机 / 容器环境"]
        APP["ringflow-app\nSPA + API + Worker"]
        VOL[("Evidence 加密卷\n或企业对象存储")]
    end

    PG[("PostgreSQL 18")]
    BACKUP[("异机备份")]
    MON["企业日志与监控"]
    SECRET["Secret Store / 环境注入"]
    FEISHU["飞书开放平台"]

    USER -->|"HTTPS"| GATE --> APP
    APP -->|"JDBC TLS / 内网"| PG
    APP -->|"受控文件 Interface"| VOL
    APP -->|"OAuth / HTTPS"| FEISHU
    SECRET -->|"启动注入"| APP
    APP -->|"JSON log / metrics"| MON
    PG --> BACKUP
    VOL --> BACKUP
```

### 16.1 网络和进程规则

- 仅网关暴露给用户网络；PostgreSQL、Evidence 和管理端点不直接暴露；
- `/api`、`/oauth`、`/assets` 同源，生产不配置宽泛 CORS；
- HTTP 请求、后台 Job、文件扫描使用独立线程池和连接配额；
- Worker 可与 Web 同进程，但 Job 必须持久化、租约化和幂等；
- Actuator 管理端点置于内网或独立管理端口；
- 应用镜像无状态，用户文件不得写入镜像层或临时目录后即视为完成。

### 16.2 环境

| 环境 | 身份 | 数据 | 文件 | 目的 |
|---|---|---|---|---|
| local | Fake Feishu Adapter | 本地 PG/Testcontainers | 本地隔离目录 | 快速开发、确定性测试 |
| integration | Fixture 身份 | CI PostgreSQL | Fake Scan + 临时存储 | 契约、迁移、并发和 E2E |
| uat | 飞书测试应用 | 脱敏/验收数据 | UAT 存储 | 业务验收与权限演练 |
| production | 飞书生产应用 | 生产 PostgreSQL | 生产受控存储 | 真实使用 |

禁止 production 配置回退到 Fake Adapter；启动时必须执行 profile 与 Adapter 组合校验。

## 17. 业务、通用与基础设施边界

### 17.1 业务 Module

业务 Module 拥有业务状态和规则，例如 BOM、Professional Facts、Capacity、Equipment、Risk、Plan Publication。它们可以依赖稳定平台 Interface，但不依赖具体 PostgreSQL、飞书 SDK、文件目录或 HTTP 框架。

### 17.2 平台 Module

平台 Module 提供跨业务但仍有明确语义的能力：

- Identity & Access：身份、成员、角色、专业范围、授权决策；
- Audit：只追加的业务审计；
- Job/Outbox：持久化异步执行和可靠事件；
- Evidence：文件版本、扫描、授权和证据关联；
- Idempotency：重复 command 检测与结果复用；
- Observability：correlation、指标和健康状态。

平台 Module 不能包含 `BomUtils`、`RiskCommonService` 这类业务杂物。

### 17.3 Shared Kernel

Shared Kernel 只允许极少数稳定值类型：`TenantId`、`ProjectId`、`ActorId`、`Version`、`BusinessDate`、`Money`、`CorrelationId`。任何带业务行为的对象优先归属具体 Module。新增 Shared Kernel 类型必须经过架构评审。

### 17.4 Infrastructure Adapter

Infrastructure 是对外部技术的实现：jOOQ Repository、Feishu Client、Local/S3 FileStore、Virus Scanner、Clock、ID Generator、JSON Logger。业务 Module 依赖它们的 Interface，而不是实现。

`Clock` 和 `IdGenerator` 虽只有一个生产实现，仍需要测试 Adapter，因为确定性时间和 ID 是业务测试的真实变化点。不要为了“看起来六边形”给每个 Repository 再造一层无行为接口。

## 18. 横切工程策略

### 18.1 事务

- 一个用户 command 对应一个本地数据库事务；
- Application 层建立事务，Domain 不感知 Spring Transaction；
- 同一事务内允许通过公开 Interface 调用其他本地 Module；
- 飞书、对象存储、病毒扫描等远程调用不得放在数据库事务中；
- 数据库写入与 Outbox 在同一事务提交；
- Published/Approved 等高影响迁移必须使用行版本或显式锁；
- 重试只针对明确可重试错误，并保留相同 idempotency key。

### 18.2 日志、审计与追踪

三者分开：

| 类型 | 回答的问题 | 示例 | 是否业务记录 |
|---|---|---|---|
| 技术日志 | 系统发生了什么故障 | SQL 超时、文件扫描失败 | 否，可按保留期清理 |
| 业务审计 | 谁在何时对哪个对象做了什么 | Leader 驳回完成、PM 发布计划 | 是，只追加 |
| Trace/Correlation | 一次操作经过哪些步骤 | HTTP → command → outbox → job | 否，用于关联排查 |

日志默认结构化 JSON，所有请求、Job 和 Outbox 消费均带 `correlationId`；不得记录飞书 token、Cookie、精确价格、文件正文和未脱敏个人信息。

### 18.3 枚举和状态

- 代码枚举使用稳定英文 PascalCase 名，线上值使用稳定字符串，不存 ordinal；
- 显示中文由前端 i18n/label map 负责；
- 数据库使用 `varchar + check constraint` 或受控 lookup，不使用 PostgreSQL enum 阻碍演进；
- 状态迁移集中在所属 Domain，不允许 Controller 直接赋值；
- OpenAPI 明确 enum，未知值由前端降级为 `Unknown` 并上报；
- 删除枚举值必须经历“停止产生 → 数据迁移 → 兼容读取 → 删除”四阶段。

### 18.4 配置和 Secret

- 非敏感配置使用类型化 `@ConfigurationProperties`；
- Secret 只由环境/Secret Store 注入，不进入 Git、日志或前端构建产物；
- 规则模板、业务日历和风险阈值是版本化业务配置，不是普通 application properties；
- 环境差异不得改变领域规则语义。

## 19. 身份、飞书与权限总设计

### 19.1 责任划分

```text
飞书：认证、用户 open_id/user_id、姓名头像、部门和在离职状态
RingFlow：项目成员、角色、Staff/Leader、专业范围、字段权限、临时授权、职责分离
```

飞书群、部门或职位可以作为成员同步和默认建议的来源，但不能直接成为最终授权规则。原因是项目角色、研发专业、采购范围、Leader 审核权和价格字段权限都具有 RingFlow 上下文。

### 19.2 授权维度

一次授权决策至少包含：

```text
Actor + Tenant + Project + Build + BusinessObject + ProfessionalScope
+ Role + Grade(Staff/Leader) + Action + Field + ObjectState + GrantValidity
```

后端返回 capability 供前端解释，但每个 command 再次授权。平台超管只管理租户、成员映射和紧急授权，不默认获得项目价格与业务审批权；需要查看时必须显式授予并审计。

### 19.3 生命周期

```mermaid
sequenceDiagram
    participant U as "用户"
    participant RF as "RingFlow"
    participant FS as "飞书"
    participant IAM as "Identity & Access"
    participant DB as "PostgreSQL"

    U->>RF: "登录"
    RF->>FS: "OAuth Authorization Code + PKCE"
    FS-->>RF: "code"
    RF->>FS: "服务端换 token 并查询身份"
    RF->>IAM: "upsert enterprise identity"
    IAM->>DB: "映射 User + Membership + status"
    IAM-->>RF: "ActorContext + sessionVersion"
    RF-->>U: "HttpOnly session Cookie"
    U->>RF: "访问项目/执行 command"
    RF->>IAM: "authorize(context, object, action)"
    IAM->>DB: "读取有效成员、角色、专业和临时授权"
    IAM-->>RF: "Allow / Deny(reason) + field projection"
```

成员离职、被移出项目、Leader 资格变化或临时授权到期时，递增 `sessionVersion`/权限版本，使旧会话在下一请求失效。

## 20. 扩展与演进路线

### 20.1 先扩部署，不先拆代码

| 信号 | 首选动作 | 不立即做的事 |
|---|---|---|
| 用户从 10 增至 50 | 增加 APP CPU/内存、连接池和索引；压测 | 拆微服务 |
| 查询影响 command | 建独立读投影或只读副本 | 引入 Elasticsearch |
| Job 排队持续超过目标 | 同一镜像独立启动 worker profile | 重写成消息驱动微服务 |
| Evidence 容量增加 | Local Adapter 切换到企业对象存储 Adapter | 改业务 Evidence 模型 |
| 接入 PLM/ERP/SRM | 新增外部系统 Port、Adapter、对账和 Outbox consumer | 让外部 DTO 进入 Domain |
| 某 Module 需独立发布/扩容且团队独立 | 以现有 Interface 与 owned tables 为提取 Seam | 按技术层拆服务 |

### 20.2 服务提取门槛

同时满足以下条件才提出微服务 ADR：

1. 该业务 Module 已有稳定 Interface、独立表 ownership 和契约测试；
2. 存在真实的独立扩缩容、发布节奏或安全隔离需求；
3. 可以接受最终一致性并定义补偿/对账；
4. 运维具备日志、指标、Trace、部署、备份和 on-call 能力；
5. 提取收益大于新增网络和数据一致性成本。

## 21. 工程文档体系

| 文档 | 位置 | 更新触发 | 责任人 |
|---|---|---|---|
| 总架构与架构屋 | `docs/architecture/` | 总体形态、技术栈、部署变化 | 总架构师 |
| 前端架构 | `docs/architecture/frontend/` | 路由、状态、依赖或构建变化 | 前端负责人 |
| 后端架构 | `docs/architecture/backend/` | Module、事务、数据或集成变化 | 后端负责人 |
| ADR | `docs/adr/ADR-NNN-*.md` | 重要且难逆转的决策 | 提案人 + 架构评审 |
| OpenAPI | `api/openapi.yaml` | HTTP Interface 变化 | 前后端共同 |
| 状态与错误目录 | `docs/api/` | enum、状态迁移、错误码变化 | 所属 Module Owner |
| 数据字典与 ERD | `docs/data/` | migration/ownership 变化 | 后端 + DBA |
| 权限矩阵 | `docs/security/` | 角色、专业、字段或审批变化 | 产品 + 安全 + 后端 |
| Runbook | `docs/operations/` | 部署、告警、备份、恢复变化 | IT/运维 |
| 测试策略与 AC 映射 | `docs/testing/` | 需求或质量门禁变化 | QA |
| Release Notes | `docs/releases/` | 每次发布 | 项目负责人 |

### 21.1 ADR 模板

每条 ADR 至少包含：背景、决策、备选方案、为什么拒绝、正负后果、迁移/回滚、验证方式、状态与日期。技术版本升级、引入中间件、拆 Module/服务、改变身份源、改变数据 ownership 都必须写 ADR。

### 21.2 Definition of Done 中的文档

以下变化没有同步文档时不能合并：

- 新增或改变公开 Interface/OpenAPI；
- 新增状态、错误码、角色、capability 或字段权限；
- 新增表、索引、数据保留和迁移；
- 新增外部集成、Secret 或网络访问；
- 新增告警、后台 Job 或恢复步骤；
- 删除 Demo v15 已确认能力。

## 22. 架构治理与检查

### 22.1 自动检查

- Maven Enforcer 固定 Java/Maven 和依赖收敛；
- Spring Modulith/ArchUnit 检查 Module 依赖和禁止访问内部包；
- ESLint/import 规则检查前端 Feature 依赖；
- OpenAPI breaking-change 和生成客户端漂移检查；
- Flyway 从空库和上一生产版本升级检查；
- Secret、许可证、SCA、SBOM 和镜像扫描；
- Mermaid/Markdown 链接与代码块检查。

### 22.2 人工检查

- Domain 规则是否集中在有 ownership 的 Module；
- 新 Interface 是否有真实变化点和至少生产/测试 Adapter；
- command 是否声明事务、权限、幂等、审计、事件和并发策略；
- 查询是否泄漏无权字段或依赖其他 Module 私有表；
- 新技术是否提升架构屋支柱，还是仅增加维护面；
- 扩展是否能通过现有 Seam 完成，若不能则先修订上位设计。

## 23. 工具版本与升级策略

当前工程基线固定为 Java 25 LTS、Spring Boot 4.1、Maven Wrapper 3.9.16、Node.js 24 LTS、React 19.2 和 Vite 8。依赖版本进入 lockfile/BOM，不使用动态版本。Spring Boot 管理范围内的依赖不单独覆盖版本，除非 ADR 记录原因。

每月进行安全补丁评估，每季度评估 minor 升级；major 升级必须有兼容性 Spike、迁移说明和回归结果。Maven 4、Node Current 和 TypeScript 新 major 不在首发前追新，待生态与工具链验证后通过 ADR 升级。

## 24. 技术基线依据

- Spring Boot 4.1 官方文档与构建系统说明：<https://docs.spring.io/spring-boot/documentation.html>；
- Apache Maven 发布历史与 Wrapper：<https://maven.apache.org/docs/history.html>、<https://maven.apache.org/tools/wrapper/>；
- Node.js 发布与 LTS 状态：<https://nodejs.org/en/about/previous-releases>；
- React 版本：<https://react.dev/versions>；
- Vite 8 与 Node 要求：<https://vite.dev/blog/announcing-vite8>；
- TypeScript 版本与迁移说明：<https://www.typescriptlang.org/docs/>。

以上链接用于确认工具兼容性，不代表自动采用“最新”。RingFlow 以本文固定版本和 lockfile/BOM 为准，升级必须走依赖评估和 ADR。
