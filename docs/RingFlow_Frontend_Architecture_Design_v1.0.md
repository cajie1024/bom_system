# RingFlow 前端架构与开发方案

**版本：** v1.0  
**日期：** 2026-08-07  
**状态：** 前端开发评审候选  
**上位设计：** RingFlow_Development_Solution_Design_v1.1.md  
**产品基线：** PRD v1.5、交互规范 v1.9、HTML Demo v15

> 本文只定义浏览器端的 Module、Interface、状态、交互、性能和测试。权限、计划、风险、齐套率、审批门禁等业务真相来自后端，不在前端复制实现。

## 0. 前端结论

### 0.1 技术栈

```text
Node.js 24 LTS
pnpm 10.x（packageManager 锁定）
TypeScript 6.x
React 19.2
Vite 8
React Router 7
TanStack Query
TanStack Table 8 + TanStack Virtual
Ant Design 6 + RingFlow Design Tokens
React Hook Form + Zod
Vitest + Testing Library + Playwright
```

### 0.2 架构判断

1. RingFlow 是内部登录后的数据密集型 SPA，不需要 SSR。
2. 页面按业务 Feature 划分，不按 PM/采购/研发复制页面。
3. URL 保存可恢复业务上下文，TanStack Query 保存远端状态，表单保存未提交编辑，本地 state 保存纯 UI 状态。
4. 前端 capability 只控制呈现；后端 command 仍是最终授权点。
5. BOM 聚合行、occurrence 行和详情对象使用不同类型，避免把聚合对象误用于编辑和审批。
6. v15 是交互和能力基线；正式前端重写工程，不重写已确认业务链。

## 1. 前端职责

### 1.1 负责

- 项目、Build、BOM 版本、工作模式和焦点对象的导航；
- 驾驶舱、BOM 四模式、Risk Room、成员管理和表单页面；
- 10k BOM 树、组合筛选、虚拟滚动和对象定位；
- capability 的显示、禁用、拒绝解释和只读状态；
- 表单本地校验、未保存保护、并发冲突恢复入口；
- Evidence 上传进度、提交、审核和下载交互；
- 后台导入/重算的进度、失败、重试和取消条件；
- 键盘、焦点、响应式、视觉语义和反馈；
- 埋点、错误边界和 correlation ID 呈现。

### 1.2 不负责

- 判断用户真实身份和有效权限；
- 计算计划日期、工作日、关键路径和风险等级；
- 判断 Leader 是否可审核；
- 过滤精确价格后再隐藏；
- 修改 Published 基线；
- 解析 Excel 并直接生成业务事实；
- 关闭系统风险；
- 把 Action Done 当作风险 Closed；
- 生成可信 Evidence 哈希和扫描结论。

## 2. 前端逻辑架构

```mermaid
flowchart TB
    ENTRY["main.tsx"] --> APP["App Module"]
    APP --> ROUTER["Router / RouteContext"]
    APP --> SESSION["Session / Capability Context"]
    APP --> QUERY["QueryClient / Generated API Client"]
    APP --> ERROR["Global Error & Feedback"]

    ROUTER --> PAGES["Pages · 页面装配"]
    PAGES --> FEATURES["Feature Modules · 业务交互"]
    FEATURES --> ENTITIES["Entity View Models"]
    FEATURES --> SHARED["Shared UI Modules"]
    FEATURES --> QUERY

    SHARED --> TOKENS["RingFlow Tokens / SVG Icons"]
    SHARED --> GRID["DataGrid / Tree / Virtual"]
    SHARED --> FORM["Form / Dialog / Inspector"]
    SHARED --> FEEDBACK["Async / Error / Empty State"]
```

依赖只向下：`app → pages → features → entities/shared`。`shared` 不依赖任何具体业务 Feature，`pages` 不实现业务状态机。

## 3. 工程目录

```text
frontend/
  package.json
  pnpm-lock.yaml
  vite.config.ts
  tsconfig.json
  src/
    app/
      bootstrap/
      router/
      session/
      query/
      error-boundary/
    pages/
      dashboard/
      bom-workspace/
      risk-room/
      plan-publication/
      member-admin/
      material-form/
    features/
      project-context/
      dashboard-overview/
      bom-schedule/
      bom-structure/
      capacity-check/
      equipment-rhythm/
      evidence-workspace/
      completion-review/
      risk-explanation/
      manual-risk/
      plan-confirmation/
      import-wizard/
      member-permission/
    entities/
      project/
      bom/
      occurrence/
      material/
      workflow/
      risk/
      equipment/
      evidence/
      permission/
    shared/
      api/generated/
      api/problem-details/
      routing/
      capabilities/
      ui/
      icons/
      formatting/
      validation/
      telemetry/
  tests/
    unit/
    component/
    integration/
```

目录以 Feature 责任组织。禁止建立 `components/` 大杂烩或 `services/` 透传层；可复用行为必须形成有明确 Interface 的共享 Module。

## 4. 页面架构

### 4.1 App Shell

App Shell 固定提供：

- 品牌与一级导航；
- 当前项目、Build、BOM/计划版本；
- 全局搜索；
- 飞书用户和当前项目角色摘要；
- 数据新鲜度和异步任务状态；
- 全局错误、Toast 和对辅助技术可感知的消息区域。

App Shell 不保存项目业务对象，只消费 Session 和 RouteContext。

### 4.2 页面与 Feature 组合

| Page | 组合 Feature | 主查询 |
|---|---|---|
| Dashboard | `project-context`、`dashboard-overview`、`risk-explanation` | DashboardProjection |
| BOM Workspace | `bom-schedule`、`bom-structure`、`capacity-check`、`equipment-rhythm` | BomWorkspaceProjection |
| Risk Room | `risk-explanation`、`manual-risk`、`completion-review` | RiskRoomProjection |
| Plan Publication | `plan-confirmation`、`import-wizard` | PlanVersionProjection |
| Member Admin | `member-permission` | MemberAccessProjection |
| Material Form | `bom-structure`、`completion-review` | MaterialDraftProjection |

### 4.3 BOM Workspace

一个页面内保留四个稳定工作模式：

```text
schedule   计划倒排
bom        BOM 清单
capacity   产能校核
equipment  设备节奏
```

切换模式时保留 Project、Build、BOM Version 和可能的 occurrence 焦点。不同模式可以有各自筛选，但不能把当前对象无提示替换为第一项。

### 4.4 页面内结构

桌面端使用：

```text
标题/版本/主动作
权限与角色上下文
模式导航/筛选
主工作区                    右侧 ObjectInspector
```

右侧检查器显示当前对象的详情、来源、计划、Evidence、capability 和相关跳转。页面主区只做列表/图/表的上下文选择，避免把所有编辑字段塞入行内。

## 5. 前端 Module 与 Interface

### 5.1 RouteContext

```ts
type RouteContext = {
  projectId: string
  buildId?: string
  bomVersionId?: string
  mode?: 'schedule' | 'bom' | 'capacity' | 'equipment'
  focus?: { type: 'occurrence' | 'material' | 'risk' | 'equipment'; id: string }
  filters?: Record<string, string[]>
}

interface RouteContextModule {
  parse(location: Location): RouteContextResult
  build(target: RouteTarget, current: RouteContext): To
  normalize(context: RouteContext, access: AccessibleContext): RouteContext
}
```

Interface 隐藏查询参数拼接、兼容旧链接、空关系和默认 Build 的 Implementation。所有跨页按钮必须调用该 Module，禁止手写字符串 URL。

### 5.2 CapabilityGate

```ts
interface CapabilityGateModule {
  decision(action: ActionCode, subject?: SubjectRef): CapabilityDecision
}

type CapabilityDecision =
  | { allowed: true }
  | { allowed: false; presentation: 'hidden' | 'disabled'; reason: string }
```

CapabilityGate 只消费后端返回结果，不根据角色字符串自行计算权限。安全敏感动作通常隐藏，不满足业务状态的动作通常禁用并解释；具体策略由交互规范和后端 capability 共同决定。

### 5.3 RingFlowDataGrid

```ts
interface RingFlowDataGridProps<Row> {
  rows: Row[]
  columns: ColumnDefinition<Row>[]
  rowKey(row: Row): string
  tree?: TreeModel<Row>
  virtual?: VirtualModel
  selection?: SelectionModel
  focus?: FocusModel
  loading: LoadingState
  empty: EmptyStateModel
}
```

Implementation 统一处理：

- 表头、列宽、固定列和多级表头；
- 行虚拟化和必要的列虚拟化；
- 树展开、键盘移动和焦点恢复；
- 选中行与右侧检查器联动；
- 加载、空状态、错误和无权限；
- 状态色、文本和图标；
- 行内动作不破坏行选择。

### 5.4 ObjectInspector

```ts
interface ObjectInspectorProps {
  subject: SubjectRef
  sections: InspectorSection[]
  actions: ActionPresentation[]
  dirtyState?: DirtyState
}
```

Inspector 负责详情布局和离开保护，不持有业务保存规则。每个 Feature 提供 section 数据和 command handler。

### 5.5 EvidenceWorkspace

```ts
interface EvidenceWorkspaceProps {
  subject: VersionedSubjectRef
  evidence: EvidenceSummary[]
  capabilities: EvidenceCapabilities
  review?: ReviewSummary
}
```

Implementation 统一上传、进度、失败、版本、提交、审核、退回、下载和撤销交互。BOM、风险、设备和计划不得各写一套 Evidence UI。

### 5.6 AsyncJobFeedback

```ts
interface AsyncJobFeedbackProps {
  job: JobStatus
  onRetry?: () => void
  onCancel?: () => void
  onOpenResult?: () => void
}
```

用于 CalculationRun、ImportBatch 和扫描任务。取消按钮是否可用来自后端状态，不由前端计时推断。

## 6. 路由与状态

### 6.1 路由

```text
/projects/:projectId/dashboard
/projects/:projectId/bom
/projects/:projectId/risks
/projects/:projectId/plans/:planVersionId
/projects/:projectId/materials/:materialId/edit
/admin/members
```

建议查询参数：

```text
build
bomVersion
mode
focusType
focusId
parentAssembly
materialCategory
riskLevel
procurementOwner
q
```

所有查询参数有枚举和长度白名单。未知参数忽略并保留可恢复错误提示，不让非法 URL 造成白屏。

### 6.2 状态归属

| 状态 | 归属 | 示例 |
|---|---|---|
| 可分享业务上下文 | URL | project、build、mode、focus、组合筛选 |
| 服务端事实 | TanStack Query | BOM、风险、权限、任务、Evidence |
| 未提交表单 | React Hook Form | 物料编辑、审核意见、人工风险 |
| 瞬时 UI | Local state | 抽屉宽度、当前 section、hover |
| 跨页面用户偏好 | LocalStorage，可选 | 列宽、密度；不得保存敏感数据 |
| 身份/项目列表 | Session Query | user、memberships、capabilitiesVersion |

禁止把远端对象复制到全局 Store 后长期维护两份状态。

### 6.3 Query Key

Query key 必须包含事实版本和上下文：

```ts
['bom-workspace', projectId, buildId, bomVersionId, mode, filters]
['occurrence-focus', bomVersionId, occurrenceId]
['risk-room', projectId, buildId, riskFilters]
['capabilities', projectId, capabilityVersion]
['calculation-run', runId]
```

mutation 成功后按受影响对象精确 invalidation；不要使用全站 `invalidateQueries()` 造成闪烁和额外负载。

## 7. 跨页面精确定位

### 7.1 定位时序

```mermaid
sequenceDiagram
    actor U as "用户"
    participant S as "来源页面"
    participant R as "RouteContext"
    participant T as "目标页面"
    participant A as "Backend Focus Query"
    participant G as "DataGrid"

    U->>S: "点击查看具体物料风险"
    S->>R: "build(target=risk, focus=occurrenceId)"
    R-->>T: "导航 URL"
    T->>A: "GET target + ancestor path + capabilities"
    A-->>T: "目标对象、祖先链、关联风险"
    T->>G: "加载并展开祖先"
    G->>G: "等待虚拟列表测量"
    G->>G: "scrollToKey + focus row"
    G-->>U: "目标行高亮，Inspector 打开"
```

### 7.2 失败处理

| 场景 | 行为 |
|---|---|
| 对象已 Removed | 显示历史对象和删除状态，提供当前版本映射（若存在） |
| 对象属于另一 Build | 提示并允许切换 Build，不静默改变 |
| 无风险 | 到 BOM 对象，不显示虚假风险按钮 |
| 无设备关联 | 显示“无关联设备”，不默认第一台设备 |
| 无访问权限 | 显示 403 页面或受控摘要，不泄露对象名称/价格 |
| 旧链接参数错误 | 保留项目上下文并给出修复入口 |

## 8. BOM 大表格设计

### 8.1 数据类型分离

```ts
type BomAggregateRow = {
  kind: 'aggregate'
  materialId: string
  occurrenceCount: number
  summary: MaterialSummary
}

type BomOccurrenceRow = {
  kind: 'occurrence'
  occurrenceId: string
  parentOccurrenceId?: string
  path: string
  material: MaterialSummary
  quantity: Quantity
  capabilities: OccurrenceCapabilities
}
```

只有 `BomOccurrenceRow` 可进入编辑、Evidence 和审批 command。聚合行只能筛选、展开和下钻。

### 8.2 加载策略

1. 首次加载根节点、筛选统计和当前 focus 祖先链；
2. 展开父节点时按 `parentId` 加载子节点；
3. 搜索命中返回目标及最小祖先链；
4. 服务端返回稳定排序游标；
5. TanStack Virtual 只渲染可见行和 overscan；
6. 右侧 Inspector 单独查询详情，不把所有大字段塞进行 DTO。

### 8.3 性能规则

- 表格数据、columns 和回调引用稳定；
- 固定行高优先，长文本省略并在 Inspector 展示；
- 滚动过程中不计算业务规则或格式化大对象；
- 不在单元格内创建重复 Query；
- 聚合、筛选和排序由后端完成；
- 性能测试使用生产构建和真实层级，不使用开发模式结论。

### 8.4 表格交互

- 单击选择并更新 URL focus；
- 双击不作为唯一编辑入口；
- 行内动作有明确按钮和可访问名称；
- 风险入口仅在存在开放风险时显示；
- 键盘支持上下行、展开/收起、打开 Inspector；
- 选择不因后台刷新丢失；若对象失效，给出原因；
- 多级表头严格对应 Excel/业务字段，不用模糊阶段名替代。

## 9. 表单与编辑

### 9.1 表单层次

| 类型 | 载体 | 示例 |
|---|---|---|
| 简单单字段 | Inspector section | LT、计划日期、Owner |
| 业务 command | Dialog | 提交、审核、退回、接受风险 |
| 复杂主数据 | 独立页面 | 物料 CRUD、料号申请、项目计划 |
| 批量处理 | Wizard | BOM/报价导入 |

### 9.2 保存时序

```mermaid
sequenceDiagram
    actor U as "用户"
    participant F as "React Hook Form"
    participant Z as "Zod"
    participant Q as "Mutation"
    participant A as "Backend Command"

    U->>F: "编辑字段"
    F->>Z: "本地格式校验"
    Z-->>F: "字段错误或可提交"
    U->>F: "保存"
    F->>Q: "command + baseVersion"
    Q->>A: "HTTP request + If-Match"
    alt "保存成功"
        A-->>Q: "newVersion + affectedObjects"
        Q->>Q: "精确更新/失效 Query"
        Q-->>F: "清除 dirty，显示成功"
    else "409 冲突"
        A-->>Q: "Problem Details + diff URL"
        Q-->>F: "保留本地值，打开差异/重建草稿入口"
    else "422 校验失败"
        A-->>Q: "fieldErrors"
        Q-->>F: "映射字段并聚焦首错"
    end
```

### 9.3 未保存保护

- 页面路由、Build/模式切换和浏览器关闭前检测 dirty；
- 对话框明确“继续编辑、放弃并离开”；
- 保存中禁止重复提交但允许用户看到进度；
- 网络失败保留表单值；
- 成功后使用后端返回版本更新 Query，不能假设本地值就是最终值；
- 不自动保存审批、发布、删除、接受风险等高影响 command。

### 9.4 乐观更新

只对低风险、可回滚的展示操作使用乐观更新，例如列表选中和非业务偏好。BOM 结构、完成状态、审核、价格、发布和风险状态等待后端成功后更新。

## 10. 权限呈现

### 10.1 capability 数据

```ts
type CapabilitySet = {
  allowedActions: ActionCode[]
  fieldAccess: Record<FieldCode, 'EDIT' | 'READ' | 'MASKED' | 'HIDDEN'>
  deniedReasons: Partial<Record<ActionCode, ReasonCode>>
  version: string
}
```

### 10.2 呈现规则

| 情况 | 前端表现 |
|---|---|
| 用户与对象无关系 | 隐藏入口，不暴露对象摘要 |
| 有查看权但无编辑权 | 展示只读字段，主按钮禁用并解释 |
| 动作暂不满足状态 | 按钮禁用并显示缺失条件 |
| 安全敏感且无权 | 完全隐藏字段和导出/下载入口 |
| 后端返回 403 | 不将其当普通网络错误；显示拒绝原因和 correlation ID |
| capability 版本变化 | 失效当前 capability Query，重新加载；未保存编辑需提示 |

生产环境不提供角色下拉模拟。测试使用独立 fixture 用户覆盖角色组合。

## 11. Evidence 前端流程

### 11.1 上传流程

```mermaid
sequenceDiagram
    actor U as "用户"
    participant UI as "EvidenceWorkspace"
    participant API as "Generated Client"
    participant UP as "Upload Adapter"
    participant JOB as "Scan Status"

    U->>UI: "选择文件"
    UI->>UI: "校验扩展名/大小，仅作即时反馈"
    UI->>API: "requestUpload(subject, metadata, checksum)"
    API-->>UI: "UploadTicket"
    UI->>UP: "上传 quarantine，显示进度"
    UP-->>UI: "uploaded"
    UI->>API: "activate / complete upload"
    API-->>UI: "Scanning"
    UI->>JOB: "轮询/订阅扫描状态"
    alt "通过"
        JOB-->>UI: "Active + EvidenceVersion"
        UI-->>U: "允许提交审核"
    else "拒绝"
        JOB-->>UI: "Rejected + 安全原因"
        UI-->>U: "禁止提交，允许选择新文件"
    end
```

### 11.2 上传状态

- `Idle`：未选文件；
- `Validating`：计算客户端 checksum/读取基础元数据；
- `Uploading`：显示字节和进度；
- `Scanning`：文件已传但不可提交；
- `Active`：可保存草稿/提交；
- `Rejected`：显示可理解原因，不暴露内部扫描规则；
- `Failed`：区分网络、票据过期和服务异常。

### 11.3 审核

- Staff/Leader 均可上传，只有对应 Leader 可审核；
- 审核页明确显示业务对象版本、EvidenceVersion、提交人和时间；
- Reviewer 是提交人时不显示可执行审核按钮；
- 对象/文件变化导致审批失效时显示“需重新提交”；
- 退回必须填写意见并定位回原对象；
- PM、采购在研发 Evidence 中只读，除非其专业和对象明确允许。

## 12. 后台任务交互

### 12.1 CalculationRun

- command 成功后立即显示 Run ID、输入版本和排队状态；
- 页面离开后可从全局任务状态恢复；
- `Pending/Running/Succeeded/Failed/Obsolete/Cancelled` 使用文本和图标，不只依赖颜色；
- 只有后端 `cancellable=true` 时显示取消；
- Succeeded 后失效受影响工作台 Query；
- Obsolete 显示“已有更新输入”，默认打开最新 Run；
- Failed 显示错误摘要、correlation ID 和是否可重试。

### 12.2 ImportBatch

向导步骤固定：

```text
选择类型/模板
→ 上传并扫描
→ 预检
→ 查看/下载错误
→ 确认应用
→ 对账摘要
```

预检结果按 Sheet、行、列、错误码分组；不能只显示“导入失败”。应用前明确将创建的 BOM/报价/事实草稿版本和受影响 Build。

## 13. 错误与反馈

### 13.1 Error Module

```ts
interface ProblemDetailsModule {
  normalize(error: unknown): RingFlowProblem
  presentation(problem: RingFlowProblem): ErrorPresentation
}
```

Implementation 统一处理 HTTP、网络、超时、409、422、403、任务失败和上传错误。Feature 不直接拼接后端错误字符串。

### 13.2 反馈层级

| 类型 | 载体 |
|---|---|
| 字段错误 | 字段下方 + 首错聚焦 |
| 当前 section 保存失败 | Inspector 内联错误 |
| 页面查询失败 | 页面错误状态 + 重试 |
| command 成功 | 短 Toast + 页面状态变化 |
| 高影响成功 | 对话框结果/发布摘要 |
| 后台任务 | 全局任务中心 + 页面局部状态 |
| 应用崩溃 | Error Boundary + correlation ID |

“无数据”“无权限”“无关联”“加载失败”使用不同 Empty/Error State，不能统一显示空白。

## 14. Design System

### 14.1 Token

至少冻结：

- 字体、字号和数字等宽策略；
- 4/8 px 间距尺度；
- 桌面密度、表格行高和 Inspector 宽度；
- 风险/就绪/执行/数据完整度颜色和文本；
- 边框、背景、选中、hover、focus 和 disabled；
- 阴影、层级和遮罩；
- 响应式断点；
- 图标尺寸、描边和状态图标映射。

### 14.2 图标

- 统一受控 SVG 图标集；
- 不使用问号、字符箭头、Emoji 充当正式图标；
- 图标按钮必须有 `aria-label` 和 Tooltip；
- 相同动作在所有页面使用相同图标；
- 图标加载失败时保留文字或可理解降级。

### 14.3 状态

- 风险等级与完成状态分开；
- 颜色之外同时使用文本/图标；
- `Unknown/Incomplete/Stale/Conflicted` 不能显示绿色；
- SubmittedForReview 与 ApprovedComplete 视觉不同；
- 没有风险不显示可点击风险按钮。

跨端枚举以总设计“共享状态词典”和生成的 OpenAPI 类型为准。前端只维护状态到中文文案、颜色、图标和可访问性提示的映射，不定义新的业务迁移。

## 15. 响应式与无障碍

### 15.1 桌面优先

主要工作台目标分辨率从 1366×768 起，优化 1920×1080。超宽表格允许横向滚动、固定列和列配置。

### 15.2 移动端

移动端提供：

- 驾驶舱摘要和需要我处理；
- 风险查看、行动更新和 Evidence 提交；
- 物料/设备详情摘要；
- 简单审核。

移动端不要求完成完整 BOM 多列编辑和跨 Build 产能矩阵。

### 15.3 无障碍

- 所有操作可键盘完成；
- 对话框焦点进入、陷阱、Escape 和关闭后恢复；
- 虚拟列表焦点不因卸载丢失；
- 表格表头、行级、树层级有语义；
- 异步状态通过 live region 宣告；
- 字段错误与控件关联；
- 触控目标和对比度符合交互规范。

## 16. 前端性能预算

| 指标 | 目标 |
|---|---:|
| 初始 JS gzip | 建议 ≤ 500 KB；Feature 路由拆包 |
| Dashboard 可交互 | 典型网络 3 秒内 |
| 10k 虚拟表格滚动 | 主线程无持续长任务，交互保持流畅 |
| 模式切换 | 缓存命中时 300 ms 内给出可见反馈 |
| Inspector 打开 | 立即骨架，详情 1 秒目标 |
| 输入响应 | 100 ms 内视觉反馈 |

措施：路由/Feature 懒加载、稳定引用、精确 Query invalidation、SVG 按需、日期/Excel 库不进入不相关首包、生产构建性能测试。

## 17. 前端测试

### 17.1 Module 测试

- RouteContext：所有来源/目标、旧链接和空关系；
- CapabilityGate：allowed/hidden/disabled/reason；
- RingFlowDataGrid：树、虚拟化、键盘、focus、空状态；
- EvidenceWorkspace：上传、扫描、提交、审核和失败；
- ProblemDetails：409/422/403/5xx；
- 状态组件：四轴和完成审核状态。

### 17.2 Feature 测试

- 使用 MSW 或生成客户端 Adapter 模拟 OpenAPI；
- 测用户行为和可见结果，不断言内部 Hook；
- 每个允许动作有服务端拒绝后的 UI 路径；
- 表单测试未保存保护、字段错误和冲突；
- 大表测试稳定 ID，不以 DOM 行数等同总数据量。

### 17.3 E2E

Playwright 覆盖：

- 飞书测试身份/fixture 登录；
- PM、采购、研发 Staff/Leader、SuperAdmin；
- Dashboard/BOM/Risk/Equipment 双向定位；
- BOM CRUD、筛选、Evidence 和料号申请；
- 计划重算、风险、确认和发布；
- 无风险/无关系/无权限/冲突/离线；
- Chrome/Edge 主通道，关键路径补 Firefox/WebKit；
- 390 px 摘要任务和完整键盘路径。

### 17.4 视觉回归

- Dashboard 双视角；
- BOM 四模式和各物料模板；
- Risk 四轴、双轨和空状态；
- Evidence 各状态；
- 权限 banner、禁用和敏感字段；
- 对话框、Inspector、表格和移动摘要。

视觉回归不能替代点击和状态测试。

## 18. 前后端协作契约

前端开工前必须从后端获得：

1. OpenAPI 路由、DTO 和错误码；
2. Project/Build/BOM/Plan 稳定 ID；
3. 聚合行与 occurrence DTO；
4. capability action/field 枚举；
5. 计划、审核、Evidence、风险和导入状态枚举；
6. 409 recoveryAction、422 fieldErrors 和 403 reason；
7. focus query 的祖先链和历史对象响应；
8. CalculationRun/ImportBatch 状态和取消条件；
9. 数据新鲜度、版本和 correlation ID；
10. fixture 用户与 AC 场景。

前端向后端承诺：

- 不手写业务 DTO 和角色判断；
- 不传客户端自称 user_id；
- command 带正确 baseVersion/If-Match/Idempotency-Key；
- 无权字段不落前端缓存或埋点；
- 路由只使用稳定 ID；
- 对后端错误提供可操作恢复，不吞错。

## 19. 前端实施顺序

| Sprint | 前端重点 |
|---|---|
| 0 | App、路由、Query、生成客户端、Tokens、DataGrid Spike |
| 1 | Shell、登录回跳、项目上下文、CapabilityGate、Admin 基础 |
| 2 | BOM Tree/Grid、组合筛选、Inspector、物料/料号表单 |
| 3 | EvidenceWorkspace、提交/审核、文件状态和权限视图 |
| 4 | 计划倒排、模板列、任务详情、CalculationRun 反馈 |
| 5 | 产能矩阵、设备六节点、导入预检 |
| 6 | Risk Room、双轨、人工风险、Dashboard 双视角和跨页 focus |
| 7 | 计划确认发布、差异、导出、无障碍和视觉回归 |
| 8 | UAT 修复、真实数据、性能、浏览器和上线验证 |

## 20. 前端评审清单

- [ ] 页面没有按角色复制；
- [ ] RouteContext 可恢复全部关键上下文；
- [ ] 跨页跳转定位具体对象；
- [ ] 状态归属没有重复远端事实；
- [ ] capability 不自行根据角色计算；
- [ ] 无权精确价格不进入前端；
- [ ] BOM 聚合与 occurrence 类型分离；
- [ ] 10k 表格使用真实虚拟化和服务端筛选；
- [ ] Evidence 共用一个深 Module；
- [ ] 409/422/403 有可操作反馈；
- [ ] 未保存保护、键盘和焦点完整；
- [ ] 统一 SVG、Token 和状态语义；
- [ ] v15 所有主控件映射到实现或批准删除记录；
- [ ] E2E 覆盖角色、对象、状态和跨页面链路。

---

# 第二部分：前端工程架构基线

## 21. 前端架构屋

```mermaid
flowchart TB
    ROOF["屋顶：信息密集但可理解、操作可完成、权限可解释、跨页不断链"]

    subgraph EXPERIENCE["体验能力层"]
        E1["Dashboard 双视角"]
        E2["BOM 四工作模式"]
        E3["Risk Room / 设备风险室"]
        E4["表单 / Evidence / 审核"]
        E5["成员与权限管理"]
    end

    subgraph PILLARS["前端架构支柱"]
        P1["URL 可恢复上下文"]
        P2["服务端状态唯一事实源"]
        P3["Capability 驱动呈现"]
        P4["对象级精确定位"]
        P5["统一状态与反馈语义"]
    end

    subgraph MODULES["深 Module"]
        M1["RouteContext"]
        M2["RingFlowDataGrid"]
        M3["ObjectInspector"]
        M4["EvidenceWorkspace"]
        M5["AsyncJobFeedback / Error"]
    end

    subgraph FOUNDATION["工程基础"]
        F1["React / TypeScript / Vite"]
        F2["Router / Query / Generated Client"]
        F3["Ant Design / Tokens / SVG"]
        F4["pnpm / ESLint / Tests / Storybook"]
        F5["Same-origin Session / Telemetry"]
    end

    ROOF --> EXPERIENCE --> PILLARS --> MODULES --> FOUNDATION
```

业务页面可以变化，但五个架构支柱不能被绕过。新页面若自行解析 URL、自建请求缓存、自算权限或另造文件上传流程，应在评审时拒绝。

## 22. 工具链与构建工程

### 22.1 版本基线

| 类别 | 选择 | 决策 |
|---|---|---|
| Node | Node.js 24 LTS | 本地和 CI 唯一支持线，不使用 Current/EOL |
| 包管理 | pnpm 10.x | `packageManager` 固定；只提交一个 lockfile |
| 语言 | TypeScript 6.x | 开启 strict；major 升级走 ADR |
| UI | React 19.2 | SPA，不启用 SSR/RSC |
| 构建 | Vite 8 | 开发、代码拆分、静态产物 |
| 路由 | React Router 7 | URL 驱动业务上下文 |
| 请求 | TanStack Query | 远端状态、缓存、mutation、Job 轮询 |
| Grid | TanStack Table 8 + Virtual | BOM 树/矩阵逻辑与虚拟化 |
| 组件 | Ant Design 6 | 可访问的基础控件，不直接承担业务语义 |
| 表单 | React Hook Form + Zod | 交互校验与 DTO 适配 |
| 测试 | Vitest、Testing Library、MSW、Playwright | Module、Feature、契约和 E2E |
| 组件文档 | Storybook | Design Token、共享 Module、状态示例 |

### 22.2 package.json 基线

```json
{
  "name": "ringflow-frontend",
  "private": true,
  "packageManager": "pnpm@10.x",
  "engines": { "node": "24.x" },
  "scripts": {
    "dev": "vite",
    "build": "tsc -b && vite build",
    "lint": "eslint . --max-warnings=0",
    "format:check": "prettier --check .",
    "test": "vitest run",
    "test:watch": "vitest",
    "test:e2e": "playwright test",
    "storybook": "storybook dev",
    "storybook:build": "storybook build",
    "api:generate": "openapi-generator-cli generate",
    "api:check": "node scripts/check-generated-client.mjs",
    "verify": "pnpm lint && pnpm format:check && pnpm test && pnpm build"
  }
}
```

实际 pnpm patch 版本在建仓时写死，不能长期保留 `10.x`。依赖升级由 Renovate/人工 PR 完成，一次 PR 只处理一个关联升级组并附回归结果。

### 22.3 TypeScript 基线

至少开启：

```json
{
  "compilerOptions": {
    "strict": true,
    "noUncheckedIndexedAccess": true,
    "exactOptionalPropertyTypes": true,
    "useUnknownInCatchVariables": true,
    "noImplicitOverride": true,
    "noFallthroughCasesInSwitch": true,
    "verbatimModuleSyntax": true
  }
}
```

禁止用全局 `any` 逃逸 OpenAPI 不一致。确需兼容外部数据时先接收 `unknown`，在 Adapter 处用 schema 收窄。

### 22.4 依赖规则

- 生产依赖、开发依赖明确区分；
- 不引入第二套路由、请求缓存、表格或表单框架；
- 日期使用统一 Adapter，不允许页面各自混用 Date/dayjs 字符串；
- 引入依赖前评估许可证、体积、维护状态、可访问性和替代成本；
- UI 小工具优先自实现，复杂且通用能力才引入库；
- OpenAPI 生成代码不手改，漂移由 CI 拒绝。

## 23. 前端分层与 Module 规则

### 23.1 依赖图

```mermaid
flowchart TB
    APP["app\nbootstrap / providers / router"]
    PAGES["pages\nroute composition"]
    FEATURES["features\nuser workflows"]
    ENTITIES["entities\nserver projections / view models"]
    SHARED["shared\napi / ui / routing / telemetry"]

    APP --> PAGES
    APP --> SHARED
    PAGES --> FEATURES
    PAGES --> ENTITIES
    PAGES --> SHARED
    FEATURES --> ENTITIES
    FEATURES --> SHARED
    ENTITIES --> SHARED
```

`shared` 不得引用业务；`entities` 不发起高层业务动作；`features` 不互相任意 import；跨 Feature 协作由 Page 编排或抽成真正共享的深 Module。

### 23.2 各层责任

| 层 | 负责 | 不负责 |
|---|---|---|
| app | Provider、启动、顶级 Router、Error Boundary、Session bootstrap | 具体业务表单和状态机 |
| pages | 按路由装配 Feature、布局和焦点对象 | 业务规则、请求细节、共享控件实现 |
| features | 一段用户可完成的业务工作流 | 跨项目全局单例、后端领域真相 |
| entities | 业务对象投影、格式化、稳定 View Model | command 授权和状态迁移 |
| shared | 无业务含义的 UI/路由/API/错误/telemetry 深 Module | BOM/Risk 等领域判断 |

### 23.3 Feature 模板

```text
features/completion-review/
├─ index.ts                        # 唯一公开 Interface
├─ model/
│  ├─ types.ts
│  ├─ query-keys.ts
│  └─ use-completion-review.ts
├─ ui/
│  ├─ completion-review-panel.tsx
│  └─ review-action-bar.tsx
├─ adapter/
│  ├─ completion-review-api.ts
│  └─ completion-review-mapper.ts
└─ test/
   ├─ completion-review.test.tsx
   └─ fixtures.ts
```

`index.ts` 只暴露页面真正需要的入口。禁止外部 import Feature 内部 hook、mapper 和具体子控件。

### 23.4 Module 深度

例如 `EvidenceWorkspace` 的调用方只需提供 subject、evidenceType、capability 和回调；上传队列、哈希前置、扫描轮询、失败重试、审核状态、下载和错误恢复都封装在 Implementation。若每个页面仍需自己拼这些步骤，该 Module 就不够深。

## 24. 应用启动、登录和权限

### 24.1 启动时序

```mermaid
sequenceDiagram
    participant B as "Browser"
    participant SPA as "React App"
    participant API as "RingFlow API"
    participant FS as "Feishu"

    B->>SPA: "加载静态资源"
    SPA->>API: "GET /api/session/context"
    alt "已有有效会话"
        API-->>SPA: "User + accessible projects + permissionVersion"
        SPA->>SPA: "构建 Router/Query/Session Context"
        SPA->>API: "按 URL 加载项目上下文与 capability"
        API-->>SPA: "page projection"
    else "未登录"
        API-->>SPA: "401 + loginUrl"
        SPA->>API: "same-origin OAuth start"
        API->>FS: "OAuth redirect"
        FS-->>API: "callback code"
        API-->>B: "HttpOnly session + returnTo"
        B->>SPA: "恢复原 URL"
    end
```

前端不保存飞书 token/JWT，不读取 HttpOnly Cookie。Session Context 只保存展示身份、可访问项目摘要和 permissionVersion。

### 24.2 路由保护

Route guard 的作用是改善体验：未登录跳登录、无项目显示 403 页面、无 Feature capability 不加载昂贵资源。它不是安全控制；用户直接请求 API 时仍由后端鉴权。

### 24.3 Capability 呈现

统一处理四种状态：

| 后端结果 | 前端呈现 |
|---|---|
| `Allowed` | 显示并允许动作 |
| `Denied` 且应可发现 | 禁用并展示具体原因/申请入口 |
| `Denied` 且敏感 | 完全不渲染，不暴露字段和数量 |
| 当前状态不适用 | 不渲染动作或显示“当前阶段不可用” |

Capability 必须带对象和数据版本。切换 Project/Build/焦点对象时丢弃旧 capability，不能复用角色级布尔值。

### 24.4 权限管理页面

页面分四区：

1. 飞书身份：姓名、open_id 摘要、部门、在离职与同步状态，只读；
2. 项目成员：成员有效期、项目状态；
3. 业务授权：Role、Staff/Leader、专业范围、对象范围；
4. 临时授权：capability、原因、审批人、到期时间和撤销。

新增/变更权限使用表单 command，保存后显示影响摘要；Leader、价格、发布和临时授权变化需要二次确认。前端不允许通过修改飞书部门来间接改变项目权限。

## 25. 状态所有权与数据流

### 25.1 状态分类

```mermaid
flowchart LR
    URL["URL State\nproject/build/mode/focus/filter"]
    REMOTE["Remote State\nTanStack Query"]
    FORM["Form Draft\nReact Hook Form"]
    UI["Ephemeral UI\ndrawer/selection/column width"]
    JOB["Async Job State\nserver + polling"]

    URL --> QUERY["Query Key Factory"]
    QUERY --> REMOTE
    REMOTE --> FORM
    FORM --> MUTATION["Command Mutation"]
    MUTATION --> REMOTE
    MUTATION --> JOB
```

| 状态 | 唯一 owner | 是否持久化 |
|---|---|---|
| Project/Build/mode/focus | URL | 浏览器历史/可分享链接 |
| 业务投影和 capability | Server + Query cache | 服务器 |
| 未提交输入 | Form | 默认只在当前页面；离开保护 |
| 列宽/密度/折叠偏好 | UI Preference | 可存 localStorage，无敏感数据 |
| Job/Import/Run 状态 | Server | 数据库 |
| Toast/Dialog 开关 | local UI | 否 |

禁止把整个业务 store 放进 Zustand/Redux 再与 Query cache 双向同步。一期没有此需要。

### 25.2 Query Key Factory

```ts
const bomKeys = {
  all: ['bom'] as const,
  workspace: (context: BomRouteContext, filters: BomFilters) =>
    [...bomKeys.all, 'workspace', context.projectId, context.buildId,
     context.bomVersionId, context.mode, normalize(filters)] as const,
  occurrence: (id: OccurrenceId, version: BomVersionId) =>
    [...bomKeys.all, 'occurrence', version, id] as const,
};
```

Key 必须包含影响结果的稳定上下文。禁止把整个非稳定对象直接放 key；筛选先标准化顺序和空值。

### 25.3 Mutation

```mermaid
sequenceDiagram
    participant U as "User"
    participant F as "Feature"
    participant A as "Generated Client"
    participant Q as "Query Client"
    participant R as "Router/UI"

    U->>F: "提交 command"
    F->>F: "Zod/UI validation + confirmation"
    F->>A: "request + baseVersion + idempotencyKey"
    alt "success"
        A-->>F: "result + newVersion + correlationId"
        F->>Q: "invalidate exact affected keys"
        F->>R: "保持 focus，显示结果摘要"
    else "409"
        A-->>F: "ProblemDetails + OPEN_DIFF"
        F->>R: "保留草稿，打开差异/重新应用"
    else "422/403"
        A-->>F: "fieldErrors / deniedReason"
        F->>R: "聚焦字段或解释权限"
    end
```

默认不对审核、发布、删除、产能分配做乐观更新。轻量且易回滚的备注/偏好可使用 optimistic update。

### 25.4 Enum 与状态

- 业务 enum 由 OpenAPI 生成，前端不另写同名 TypeScript enum；
- `label/color/icon/help` 由集中 `status-presentation` map 维护；
- `switch` 必须有 `assertNever` 或 Unknown 降级；
- 未识别状态显示“未知状态”，禁用高影响动作并上报 telemetry；
- 不比较中文文案决定逻辑；
- `SubmittedForReview`、`ApprovedComplete`、`Done`、`Closed` 必须保持不同语义。

## 26. 页面与共享 Module 房间图

```mermaid
flowchart LR
    subgraph SHELL["App Shell"]
        NAV["Navigation"]
        CTX["Project / Build Context"]
        SEARCH["Global Search"]
        TASK["Async Task Center"]
        USER["User / Permission Summary"]
    end

    subgraph PAGE["Business Page"]
        HEAD["Title / Version / Primary Actions"]
        FILTER["Mode / Filter / View Preset"]
        MAIN["DataGrid / Timeline / Risk Map"]
        INSPECT["ObjectInspector"]
        ACTION["Action Bar / Form / Evidence"]
    end

    subgraph SYSTEM["System Feedback Layer"]
        ERROR["Error Boundary / Inline Error"]
        TOAST["Toast / Dialog"]
        A11Y["Focus / Live Region"]
    end

    SHELL --> PAGE
    HEAD --> FILTER --> MAIN
    MAIN --> INSPECT --> ACTION
    PAGE --> SYSTEM
```

### 26.1 Page 只负责装配

Page 解析 RouteContext、启动 Page Query、选择布局并组合 Feature。BOM 行操作、Evidence 上传、审核和风险行动由 Feature/共享 Module 承担，不能堆在一个 3000 行页面 TSX。

### 26.2 ObjectInspector

Inspector 是对象上下文保持器：

- 接收稳定 `subjectRef`；
- 展示版本、路径、业务字段、关联风险/Evidence/设备；
- 根据 capability 装配动作；
- focus 变化时处理未保存保护；
- 宽屏为右栏，窄屏为 Drawer；
- 深链刷新后仍可由 RouteContext 恢复。

### 26.3 RingFlowDataGrid

Grid Interface 负责：服务端排序/筛选、虚拟化、树展开、固定列、列配置、键盘、selection、focus 定位和可访问性。业务列 schema 由 Feature 提供，Grid 不知道“采购/研发/风险”的规则。

### 26.4 表单页面与 Drawer

以下操作使用独立路由表单或大 Drawer，而不是表格内塞满字段：

- 新增/编辑物料、料号申请；
- 设备采购/验收详情；
- 风险人工上报和升级；
- 计划发布差异与确认；
- 成员角色、Leader 与临时授权；
- 大型 Excel 导入预检。

小范围单元格编辑仅适用于字段少、无跨字段依赖、可即时校验且低风险的事实。

## 27. 前端错误、日志与观测

### 27.1 Error Module

Error Module 将以下来源统一为前端错误模型：

```text
HTTP Problem Details
network/timeout/abort
generated client decode error
render Error Boundary
async job failure
file upload/scan failure
unknown enum/contract drift
```

Interface 返回：用户标题、说明、严重度、是否可重试、recoveryAction、fieldErrors 和 correlationId。页面不直接解析 status code。

### 27.2 浏览器日志

生产只记录结构化、脱敏的必要事件：

```text
timestamp, level, appVersion, routeName,
correlationId, projectIdHash, buildId,
feature, operation, outcome, durationMs, errorCode
```

禁止记录：Cookie/token、精确价格、表单原文、文件内容、完整姓名/手机号、整个 API response、BOM 大对象。浏览器日志不是业务审计，业务成功动作由后端审计。

### 27.3 Correlation

- 请求自动携带/接收 correlation ID；
- 错误页面和任务详情向用户显示可复制的短 ID；
- 前端 telemetry 关联 app version、route 和 correlation；
- 不把 correlation ID 当安全凭据；
- 一个用户 command 后续 Job 保持同一 lineage，前端可在任务中心查询。

### 27.4 指标

- Web Vitals、首屏可交互、route 切换；
- BOM 首批、滚动、展开和 focus 定位耗时；
- Query 失败/重试/取消；
- 409、403、422 分布；
- Evidence 上传/扫描等待；
- CalculationRun/Import 完成等待；
- 未知 enum、Error Boundary、白屏；
- 关键流程完成率，而非只统计点击。

## 28. 前端安全设计

- Session 使用同源 HttpOnly/Secure/SameSite Cookie；
- mutation 使用 CSRF token/header，后端校验 Origin/Referer；
- 不把 token、权限快照和业务数据放 localStorage；
- React 默认转义文本，禁止未经净化的 `dangerouslySetInnerHTML`；
- 下载通过短时一次性票据，页面不拼文件真实路径；
- 文件名只展示经过服务端返回的安全名称；
- 精确价格未授权时响应中不存在，前端不做“收到后隐藏”；
- 外链使用允许列表并加 `rel=noopener`；
- CSP、frame-ancestors、nosniff、Referrer-Policy 由网关/后端配置；
- Source map 上传到受控错误平台，生产静态目录不公开 source map。

## 29. 开发、联调与生产构建

### 29.1 本地开发

```text
Browser :5173 -> Vite dev server
Vite /api,/oauth proxy -> Spring Boot :8080
Spring Boot -> local PostgreSQL/Testcontainers
```

开发代理保持 same-origin 语义，Cookie 配置针对 local profile。Fake Feishu 只由后端 local profile 提供；前端不内置角色切换后门。

### 29.2 CI 构建

```mermaid
flowchart LR
    SRC["Git Commit"]
    PNPM["pnpm install --frozen-lockfile"]
    VERIFY["lint + unit + typecheck + api drift"]
    BUILD["vite build -> frontend/dist"]
    MVN["mvnw clean verify"]
    PACK["copy dist at process-resources -> Boot JAR"]
    E2E["start packaged app + Playwright"]
    IMAGE["OCI image + SBOM + scan"]

    SRC --> PNPM --> VERIFY --> BUILD --> MVN --> PACK --> E2E --> IMAGE
```

推荐使用多阶段 Dockerfile或 CI pipeline，而不是 `frontend-maven-plugin` 在 Maven 生命周期内自动下载 Node。Node/pnpm 版本由前端工程管理，Maven 只在 `process-resources` 接收已验证的 `dist`。

### 29.3 生产静态资源

- `dist` 打入 Spring Boot JAR 的受控 static 目录；
- 文件名 content hash，静态资产长期缓存；`index.html` 不长期缓存；
- `/api`、`/oauth` 不落 SPA fallback；
- 前端运行时配置从同源 `/api/runtime-config` 或注入的小配置文件读取，不在构建时写 Secret；
- 发布件记录 frontend git SHA、backend git SHA、OpenAPI version 和 build time；
- 回滚使用完整旧镜像，不单独替换静态目录。

### 29.4 环境配置

允许变化：API base path、telemetry endpoint、环境名称、功能开关。禁止变化：业务状态迁移、角色权限、风险规则和计划算法；这些属于后端版本化业务配置。

## 30. 测试和质量门禁深化

### 30.1 测试金字塔

| 层 | 测什么 | 工具 |
|---|---|---|
| 纯 Module | RouteContext、status map、format、filter、selection | Vitest |
| UI Module | DataGrid、Inspector、Evidence、Error State | Testing Library + Storybook |
| Feature | 查询、表单、capability、409/403/422、未保存保护 | MSW + Testing Library |
| 契约 | OpenAPI generated client、enum、Problem Details | schema/fixture tests |
| E2E | 登录、角色、BOM、审核、风险、设备、发布、导入 | Playwright |
| 视觉/无障碍 | 关键页面状态、键盘、ARIA、对比度 | Storybook/Playwright/axe |

### 30.2 E2E 角色矩阵

至少覆盖：PM、研发 Staff、研发 Leader、采购 Staff、采购 Leader、平台管理员、项目外用户。每个角色同时测试允许动作和拒绝动作；不能只检查按钮是否隐藏，还要直接调用/触发 command 验证 403。

### 30.3 Demo 回归清单

把 Demo v15 每个已确认控件映射到：正式路由、Feature、OpenAPI、capability 和 AC。删除/拆页必须有产品决策记录；“页面拥挤”不是静默删除能力的理由。

### 30.4 Bundle 和性能门禁

- 路由级代码拆分；Dashboard、BOM、Risk、Admin 不互相首屏加载；
- 依赖体积变化在 PR 展示；
- BOM 数据不写进全局 Context；
- 10k/50k fixture 性能测试纳入发布门禁；
- 长任务不阻塞主线程，必要时 Web Worker 只做展示级纯计算，不能复制后端业务算法；
- 首屏和 focus 定位指标达到总设计 SLO。

## 31. 前端扩展方式

### 31.1 新页面

新增 route schema → Page 装配 → 复用/新增 Feature → 定义 Query projection → capability → E2E。Page 不能直接越过 Feature 调用十几个 endpoint。

### 31.2 新角色

前端不新增角色分支页面。后端权限矩阵产生不同 capability/field projection；前端只补充新的拒绝说明或字段呈现测试。若因角色新增整套页面，必须证明其工作流和信息架构确实不同。

### 31.3 新 BOM 分类模板

列、阶段和校验元数据由后端版本化模板返回；前端使用受控 renderer registry。新增模板可组合现有 cell renderer，不能从后端下发任意 JavaScript/HTML。

### 31.4 新业务模式

BOM Workspace 新模式必须有稳定 route value、独立 Feature、查询投影和保留 focus 的切换规则。不能在原模式里堆大量条件分支后再隐藏旧能力。

### 31.5 替换 UI 库

RingFlow 业务 Feature 依赖共享 UI Module 和 Design Token，不到处直接使用 Ant Design 私有实现。若未来替换基础库，优先替换 `shared/ui` Adapter；但不为了假想替换封装每个 `<div>`。

### 31.6 微前端门槛

一期明确不使用微前端。只有出现独立团队、独立发布、路由域稳定且共享状态可契约化时才评估；10 人业务系统不因页面数量多就拆微前端。

## 32. 前端文档体系

```text
frontend/README.md                    # 安装、命令、代理、调试
docs/architecture/frontend/
  architecture-house.md
  module-dependencies.md
  routing-and-focus.md
  state-ownership.md
  auth-and-capabilities.md
  error-and-telemetry.md
docs/design-system/
  tokens.md
  status-presentation.md
  accessibility.md
docs/testing/
  frontend-test-strategy.md
  demo-v15-traceability.md
api/openapi.yaml
frontend/src/shared/api/generated/   # 生成，不手改
Storybook                            # 活组件和状态文档
```

Feature 的 README 只在其 Interface、不变量、特殊性能或操作顺序需要解释时建立，禁止每个文件夹复制模板产生无价值文档。

## 33. 前端 Definition of Done

每个前端 Story 合并前至少确认：

- 路由可恢复 Project/Build/mode/focus；
- 使用生成 DTO/enum，没有角色字符串和业务 magic value；
- Query key、失效范围和未保存保护正确；
- capability 的允许、拒绝、敏感隐藏和状态不适用均有处理；
- 409/403/422/500、空数据、无关联和超时可恢复；
- 键盘、焦点、ARIA、中文文案和 1366px 布局通过；
- 日志/telemetry 不含敏感业务数据；
- Module Interface 没有泄漏 Implementation；
- 单元/Feature/E2E/视觉测试按风险补齐；
- Demo v15 能力映射、OpenAPI、Storybook 和架构文档同步；
- `pnpm verify`、E2E、bundle、a11y 和生成代码漂移门禁通过。
