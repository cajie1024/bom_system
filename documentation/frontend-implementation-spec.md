# RingFlow 前端落地 Spec

## 1. 文档定位

本文是 RingFlow 一期前端的架构执行规格，供前端开发、产品、后端、QA 和后续编码代理共同使用。它定义工程目录、全局约束、契约依赖和质量门禁，但**不得作为一个整体直接派工**。实际派工以 [前端独立工作包](work-packages/frontend-work-packages.md) 为准，每个工作包必须满足 [分派规则](work-packages/assignment-rules.md)。

当前仓库尚无正式前端工程；本文描述的是待实现状态，不把 HTML Demo 的内存行为视为已有生产能力。

### 1.1 规范性基线

冲突时按以下顺序裁决：

1. `PRD_RingFlow_Project_Risk_v1.5_Decision_Draft.md`：产品范围、业务规则和 AC；
2. `RingFlow_Development_Solution_Design_v1.1.md`：跨端职责、契约和交付节奏；
3. `RingFlow_Frontend_Architecture_Design_v1.0.md`：前端模块、状态、性能和工程约束；
4. `RingFlow_Project_Risk_Demo_v15.html`：已确认能力、信息层级和交互回归基线；
5. 本文：具体实施顺序和完成定义。

后端业务状态、授权和计算结果与前端展示冲突时，以服务端契约为准；发现产品语义冲突时停止实现并修订上位文档和 OpenAPI。

### 1.2 关键词

- **必须**：不满足即阻止合并或发布；
- **应该**：默认执行，偏离需在 PR 中说明；
- **可以**：实现选择，不构成验收门禁。

### 1.3 派工入口

1. 按 [前后端一体化落地计划](implementation-plan.md) 确认当前 Sprint 和单部署基线；
2. 负责人从 [前端独立工作包](work-packages/frontend-work-packages.md) 认领一个 `FE-*`；
3. 按 [跨包交付矩阵](work-packages/integration-handoffs.md) 确认生产者契约已冻结，或明确使用哪个 fixture；
4. PR 以工作包中的 Owns、Must not change、Acceptance 和 mandatory scenarios 为边界；
5. 本文与工作包冲突时：产品语义回到 PRD，工程全局约束以本文为准，任务边界和验收以工作包为准。

## 2. 目标与非目标

### 2.1 一期目标

- 交付企业登录后的 React SPA；
- 复现 Demo v15 已确认的 Dashboard、BOM 四模式、Risk Room、设备、计划发布、成员权限和 Evidence 主链路；
- 支持 Project、Build、BOM/Plan Version、模式、筛选和焦点对象的 URL 恢复；
- 支持 10k occurrence 常态、50k occurrence 验证规模的大 BOM 浏览与精确定位；
- 以服务端 capability 驱动字段和动作呈现；
- 对 401、403、409、422、429、5xx、任务失败和网络失败提供可操作恢复；
- 满足桌面主工作流、390 px 摘要任务、键盘和基础无障碍要求；
- 建立可复现构建、生成客户端、组件/Feature/E2E/视觉测试门禁。

### 2.2 非目标

- 不实现 SSR、SEO、公网页面或微前端；
- 不在浏览器计算正式计划、风险、齐套率、权限或审核资格；
- 不按 PM、采购、研发复制三套页面；
- 不把远端事实同步到 Redux/Zustand 形成第二事实源；
- 不在前端隐藏已经返回的精确价格或敏感附件元数据；
- 不把 Demo v15 的单文件脚本迁入正式工程；
- 不在一期实现完整移动端大表编辑。

## 3. 开工门禁

以下条件全部满足后，业务 Feature 才能进入开发：

| 编号 | 输入 | Owner | 验收证据 |
|---|---|---|---|
| FE-G01 | OpenAPI 3.1.2 初稿及版本策略 | 后端负责人 | `contracts/openapi/openapi.yaml` 可生成客户端 |
| FE-G02 | 状态词典与错误码目录 | 产品 + 后端 | enum、Problem Details fixture 可校验 |
| FE-G03 | capability action/field 枚举和权限矩阵 | 产品 + 安全 + 后端 | 允许与拒绝用例均有 fixture |
| FE-G04 | Project/Build/BOM/Plan/occurrence 等稳定 ID 定义 | 后端 | 路由和 DTO 不使用显示名作主键 |
| FE-G05 | 10k/50k 脱敏 BOM fixture | 产品 + QA | 含层级、重复料号、Removed、无权对象 |
| FE-G06 | 飞书测试身份或受控 FakeFeishu | 后端 + IT | 覆盖 7 类身份组合 |
| FE-G07 | Demo v15 能力清单冻结 | 产品 | 每项映射到 route/feature/API/capability/AC |
| FE-G08 | Design System Owner 与首版 Token | 产品设计 + 前端 | Storybook 可展示状态和密度 |

门禁未完成时可以开发工程底座、共享 Module 和 Spike，但不得用临时角色字符串或手写 DTO推进正式业务页面。

## 4. 技术与工程基线

### 4.1 版本

| 类别 | 基线 | 锁定方式 |
|---|---|---|
| Node.js | 24 LTS | `.nvmrc`/Volta 与 CI 镜像 |
| pnpm | 10.x 的明确 patch | `packageManager` + Corepack |
| TypeScript | 6.x 的明确 minor/patch | lockfile |
| React | 19.2 | lockfile |
| Vite | 8 | lockfile |
| Router | React Router 7 | lockfile |
| 远端状态 | TanStack Query | lockfile |
| 表格 | TanStack Table 8 + TanStack Virtual | lockfile |
| UI 底座 | Ant Design 6 + RingFlow Tokens | lockfile + Storybook |
| 表单 | React Hook Form + Zod | lockfile |
| 测试 | Vitest、Testing Library、MSW、Playwright、axe | lockfile + CI |

禁止在 Spec 中长期保留 `x` 通配版本。Sprint 0 创建工程时写死 patch 版本，并提交 lockfile。

### 4.2 目标目录

```text
frontend/
  package.json
  pnpm-lock.yaml
  vite.config.ts
  tsconfig*.json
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
    fixtures/
    e2e/
    visual/
```

依赖方向固定为 `app → pages → features → entities/shared`。跨 Feature 协作由 Page 装配或抽取真正共享的深 Module；禁止 `shared` 引用 BOM、Risk 等业务 Feature。

### 4.3 强制脚本

```text
pnpm dev
pnpm lint
pnpm format:check
pnpm typecheck
pnpm test
pnpm test:e2e
pnpm test:a11y
pnpm storybook:build
pnpm api:generate
pnpm api:check
pnpm build
pnpm verify
```

`pnpm verify` 至少包含 lint、format、typecheck、unit/component、生成客户端漂移和 production build。E2E、视觉和性能门禁可拆为独立 CI job，但发布前必须全部通过。

## 5. 页面与路由契约

### 5.1 正式路由

| Route | Page | 关键上下文 | 主投影 |
|---|---|---|---|
| `/projects/:projectId/dashboard` | Dashboard | build、overview、focus | DashboardProjection |
| `/projects/:projectId/bom` | BOM Workspace | build、bomVersion、mode、focus、filters | BomWorkspaceProjection |
| `/projects/:projectId/risks` | Risk Room | build、riskLevel、source、focus | RiskRoomProjection |
| `/projects/:projectId/plans/:planVersionId` | Plan Publication | build、diffBase、section | PlanVersionProjection |
| `/projects/:projectId/materials/new` | Material Form | build、bomDraft、parent | MaterialDraftProjection |
| `/projects/:projectId/materials/:materialId/edit` | Material Form | bomDraft、occurrence | MaterialDraftProjection |
| `/admin/members` | Member Admin | member、project、status | MemberAccessProjection |

生产一级导航遵循 PRD；Material Form 和 Plan Publication 是业务子路由，不新增一级导航。

### 5.2 查询参数白名单

```text
build, bomVersion, mode, focusType, focusId,
parentAssembly, materialCategory, riskLevel,
procurementOwner, q, overview, tab
```

要求：

- 参数解析集中在 `RouteContext`；
- enum、长度、数量和字符集有白名单；
- URL 只使用稳定 ID；
- 未知参数忽略并记录 telemetry，不导致白屏；
- 对象不属于当前 Build 时提示用户选择，不静默切换；
- 403/404 不泄漏目标对象名称、价格或附件；
- 浏览器前进/后退恢复筛选、焦点、模式和 Inspector；
- 旧链接兼容策略通过 fixture 测试，不在页面里散落兼容逻辑。

### 5.3 BOM 四模式

`mode` 固定为：

```text
schedule | bom | capacity | equipment
```

切换模式保留 project、build、bomVersion 和可映射的 focus。目标模式不存在关联对象时显示“无关联”，不得选择第一条记录伪造上下文。

## 6. 前端 Module Spec

### 6.1 App Bootstrap

职责：加载运行时配置、Session Context、QueryClient、Router、Error Boundary、全局 live region 和任务中心。

完成条件：

- 未登录返回 401 时保留 `returnTo` 并发起同源 OAuth；
- 已登录但无项目权限时显示受控 403；
- SuperAdmin 无 ProjectMembership 时只显示平台管理入口；
- Session 不保存飞书 token/JWT；
- permissionVersion 变化时失效 capability 和敏感投影；
- 启动失败显示 correlation ID 和重试入口。

### 6.2 RouteContext

公开 Interface 至少提供 `parse`、`build`、`normalize`。所有跨页动作必须调用该 Module。

必须测试：Dashboard ↔ BOM、BOM ↔ Risk、BOM ↔ Equipment、Risk → BOM、全局搜索 → 目标对象、Removed/Closed/无风险/无设备/无权/旧链接。

### 6.3 CapabilityGate

输入只允许使用服务端返回的 capability：

```ts
type CapabilitySet = {
  allowedActions: ActionCode[]
  fieldAccess: Record<FieldCode, 'EDIT' | 'READ' | 'MASKED' | 'HIDDEN'>
  deniedReasons: Partial<Record<ActionCode, ReasonCode>>
  version: string
}
```

呈现规则：

- 无对象关系：隐藏入口和摘要；
- 可查看不可编辑：只读并解释责任角色；
- 状态条件不满足：禁用并显示缺失条件；
- 敏感无权：字段、数量、导出和下载入口均不渲染；
- 服务端 403：显示明确拒绝原因，不按普通网络错误处理；
- 前端不得通过 `role === ...` 推导最终权限。

### 6.4 RingFlowDataGrid

必须封装：服务端筛选/排序、cursor、树展开、稳定 ID selection、虚拟滚动、固定列、键盘、focus 定位、空/错/无权状态和 Inspector 联动。

大 BOM 规则：

- 首屏只取根、统计和焦点祖先链；
- 展开按 parent 加载；搜索返回目标和最小祖先链；
- occurrence 与 material aggregate 使用不同类型；
- 只有 occurrence 可进入编辑、Evidence 和审批 command；
- 不在单元格内创建 Query；
- 长字段进入 Inspector；
- 10k/50k 使用生产构建和真实层级 fixture 验证。

### 6.5 ObjectInspector

接收稳定 `SubjectRef`，显示版本、路径、来源、业务字段、风险、Evidence、设备关系、capability 和动作。宽屏为右栏，窄屏为 Drawer。

focus 变化时若存在 dirty 表单，必须先进入离开确认。刷新 URL 后可恢复 Inspector；对象失效时显示状态和恢复路径。

### 6.6 EvidenceWorkspace

所有 BOM、Risk、Equipment 和 Plan Evidence 复用同一 Module。状态固定为：

```text
Idle → Validating → Uploading → Scanning → Active
                                      \→ Rejected
任一步骤可进入 Failed，并按后端结果决定是否可重试
```

必须实现：选择、即时格式提示、checksum、上传进度、票据过期恢复、扫描轮询、草稿、提交、Leader 审核/退回、下载、撤销和版本历史。

前端校验只用于即时反馈；Active、哈希、扫描和审核资格以服务端为准。提交人与审核人相同时不显示审核动作，并能处理直接 command 返回的 403。

### 6.7 AsyncJobFeedback

统一处理 CalculationRun、ImportBatch、Evidence Scan 和投影刷新。显示 job ID、输入版本、状态、进度、结果、correlation ID、重试和取消条件。

`Pending/Running/Succeeded/Failed/Obsolete/Cancelled` 必须有文本语义。只有 `cancellable=true` 才显示取消。

### 6.8 ProblemDetails

集中归一化：网络、超时、401、403、404、409、413、422、429、5xx、生成客户端解码、任务和上传错误。

| 状态 | 前端动作 |
|---|---|
| 401 | 保留 returnTo，重新登录 |
| 403 | 展示拒绝原因/correlation；敏感对象不显示摘要 |
| 404 | 区分不存在与不可泄露的受控文案 |
| 409 | 保留草稿，打开 diff/重建/刷新入口 |
| 413 | 文件大小错误并保留元数据输入 |
| 422 | 映射 fieldErrors，聚焦首错 |
| 429 | 展示 retryAfter，禁止自动点击风暴 |
| 5xx/网络 | 保留上下文并提供安全重试 |

Feature 不解析后端自由文本，也不直接拼接用户错误文案。

## 7. 状态、请求与表单规则

### 7.1 唯一 Owner

| 状态 | Owner | 持久化 |
|---|---|---|
| project/build/mode/focus/filter | URL | 浏览器历史 |
| 业务投影/capability | Server + TanStack Query | 服务端 |
| 未提交输入 | React Hook Form | 当前页面 |
| drawer/tab/hover | Local state | 否 |
| 列宽/密度 | UI preference | 可选 localStorage；禁止敏感数据 |
| Job 状态 | Server | PostgreSQL |

禁止复制整个 API 对象到全局 Store。Query key 必须包含所有影响结果的稳定上下文和事实版本。

### 7.2 Mutation 协议

所有业务 mutation：

- 使用生成客户端和 OpenAPI enum；
- 带 `baseVersion` 或 `If-Match`；
- 导入、重算、提交、发布等带 `Idempotency-Key`；
- 成功响应包含新版本、受影响对象、触发 job 和 correlation ID；
- 只精确失效受影响 Query；
- 保持当前 focus，不跳回列表第一项；
- 审核、发布、删除、BOM 结构、产能分配不做乐观更新。

### 7.3 未保存保护

路由跳转、Build/模式/focus 切换和浏览器关闭前检测 dirty。确认框固定提供“继续编辑”和“放弃并离开”；网络失败和 409 必须保留表单值。

审批、发布、删除、风险接受和权限变更禁止自动保存。

## 8. 页面验收规格

### 8.1 Dashboard

- 物料/设备双视角切换同时改变轨道、上下文、关系链和动作落点；
- 齐套卡提供公式、分子、分母、未计入原因、规则版本和更新时间；
- “需要我处理”按当前成员 capability 和责任范围返回；
- 无开放风险对象进入 BOM occurrence，不进入 Risk Room；
- 指标与 BOM 相同筛选下可对账。

### 8.2 BOM Workspace

- 四模式、分类模板、组合 AND 筛选、层级收折、跨 Build 产能和设备附件完整；
- 列表区分 aggregate/occurrence；
- Risk 入口仅对 OpenRisk 渲染；
- 表单显示物料名称、描述、规格、料号预览和审核状态；
- Staff 提交、同专业 Leader 审核，提交人不能自审；
- 修改项目输入或专业事实后显示 CalculationRun，不覆盖 Published；
- 390 px 使用摘要卡/Drawer 完成查看和简单动作，不要求多列表格编辑。

### 8.3 Risk Room

- 默认只显示开放高/中/低/人工风险；
- 四轴、当前/目标/偏差、规则版本、影响链、Owner 和 Evidence 完整；
- 内部业务流程与供应商动作分轨；
- Action Done 显示“等待事实更新/重算”，不直接关闭；
- 关闭风险旧链接显示受控状态并可返回原 occurrence；
- 人工高风险确认、接受和关闭均要求明确 command 与结果反馈。

### 8.4 Plan Publication

- 展示日期、数量、BOM、LT、供应、产能、设备和风险差异；
- 显示受影响角色、已确认、待确认和失效确认；
- 缺必需确认时发布动作禁用且服务端拒绝路径可测试；
- 发布成功显示新基线、旧基线、审计 ID 和回到 Dashboard/BOM 的入口。

### 8.5 Member Admin

- 飞书身份信息只读；项目角色、Staff/Leader、专业范围和临时授权分区；
- SuperAdmin 不暗示项目数据或价格权限；
- 停用、Leader、价格、发布和临时授权变更二次确认；
- 最后一名管理员保护有明确错误；
- 保存后 permissionVersion 变化，当前会话按策略刷新或失效。

## 9. Design System、无障碍与响应式

必须冻结字体、4/8 px 间距、表格行高、Inspector 宽度、风险四轴、完成审核、Unknown/Incomplete/Stale/Conflicted、focus、disabled、遮罩、断点和 SVG 图标映射。

要求：

- 统一受控 SVG，不以问号、字符箭头或 Emoji 作为正式图标；
- 状态同时使用文字、图标和颜色；
- Dialog 焦点进入、陷阱、Escape、关闭后恢复；
- 虚拟列表焦点不因卸载丢失；
- live region 宣告异步状态；
- 表格具备表头、树层级、行级语义；
- 1366×768 主布局通过，1920×1080 优化；
- 390 px 支持 Dashboard、Risk、详情、Evidence 和简单审核。

## 10. 性能与安全预算

### 10.1 性能

| 指标 | 门禁 |
|---|---:|
| 初始 JS gzip | 建议不超过 500 KB；按路由拆包 |
| Dashboard 可交互 | 典型环境 3 秒内 |
| 缓存命中模式切换 | 300 ms 内有可见反馈 |
| Inspector | 立即骨架，详情目标 1 秒 |
| 输入反馈 | 100 ms 内 |
| 10k/50k Grid | 无持续主线程长任务，滚动和 focus 可用 |

### 10.2 浏览器安全

- 同源 HttpOnly/Secure/SameSite Session；
- mutation 使用 CSRF token/header；
- token、权限快照、业务对象不得进入 localStorage；
- 禁止未经净化的 `dangerouslySetInnerHTML`；
- 下载使用短时票据，不拼真实文件路径；
- 无权价格不进入 payload、cache、日志、telemetry 或 source map；
- 外链采用允许列表和 `rel=noopener`；
- 生产不公开 source map；
- 日志只记录脱敏 ID、操作、结果、耗时、错误码和 correlation ID。

## 11. 交付切片

| ID | Sprint | 前端交付物 | 依赖 | 退出标准 |
|---|---:|---|---|---|
| FE-00 | 0 | pnpm/Vite/TS 工程、CI、生成客户端、Storybook | FE-G01 | `pnpm verify` 可运行，版本锁定 |
| FE-01 | 0 | Tokens、SVG、ProblemDetails、基础反馈 | 状态/错误目录 | Storybook + axe 通过 |
| FE-02 | 0 | RouteContext、Query key factory、DataGrid Spike | 10k/50k fixture | 树、筛选、focus 性能报告通过 |
| FE-10 | 1 | App Shell、Session、OAuth 回跳、项目上下文 | IAM API | 401/403/Admin 隔离 E2E |
| FE-11 | 1 | CapabilityGate、成员权限基础页 | capability API | 允许/拒绝/敏感隐藏均测试 |
| FE-20 | 2 | BOM Tree/Grid、组合筛选、Inspector、精确定位 | BOM Query | AC-01/21/25/26/36 |
| FE-21 | 2 | Material Form、料号申请、409 恢复 | BOM Command | AC-25/37/42 |
| FE-30 | 3 | EvidenceWorkspace、上传扫描、提交审核 | Evidence API | AC-19/39/40 + 拒绝路径 |
| FE-40 | 4 | 分类模板、计划倒排、完成审核、Run 反馈 | Planning/Facts | AC-03/08/27/39/40/41 |
| FE-50 | 5 | Capacity、Equipment、Import Wizard | Capacity/Equipment/Import | AC-13/14/28/29/45 |
| FE-60 | 6 | Risk Room、双轨、人工风险、Dashboard 双视角 | Risk/Workbench | AC-10/15/16/43/44/46 |
| FE-70 | 7 | Plan Publication、差异、确认、导出 | Publication | AC-04/05/06/30 |
| FE-71 | 7 | Admin 完整权限、临时授权、会话失效 | IAM | AC-17/32/33/34/35/38 |
| FE-80 | 8 | UAT、浏览器、a11y、性能、视觉、恢复验证 | 全链路 | P0/P1 为 0，发布门禁通过 |

每个切片必须同时提交实现、测试、Storybook/视觉状态、OpenAPI 使用、Demo 能力映射和必要文档更新。

## 12. 测试规格

### 12.1 层级

| 层 | 必测内容 |
|---|---|
| Unit | RouteContext、status map、format、filter normalization、query keys |
| UI Module | DataGrid、Inspector、Evidence、AsyncJob、ProblemDetails |
| Feature | query/mutation、dirty、capability、409/403/422、空/错/无关系 |
| Contract | 生成客户端、enum、Problem Details、fixture schema、无权字段缺失 |
| E2E | 登录、BOM、审核、风险、设备、发布、导入和跨页定位 |
| Visual/A11y | 双视角、四模式、状态、Dialog、390 px、键盘、axe |
| Performance | 10k/50k 树、focus、滚动、route bundle、首屏 |

### 12.2 身份矩阵

至少包含：PM、研发 Staff、研发 Leader、采购 Staff、采购 Leader、SuperAdmin、项目外用户。每个身份既测试允许操作，也直接触发被拒绝 command，不能只检查按钮隐藏。

### 12.3 CI 门禁

- PR 必须：lint、format、typecheck、unit/component、contract、build、api drift；
- 合并主分支必须：核心 E2E、axe、视觉差异审批；
- 发布必须：完整角色矩阵、10k/50k、Chrome/Edge、关键 Firefox/WebKit、390 px、bundle budget；
- 失败报告保留截图、trace、video、correlation ID 和 fixture 版本。

## 13. Definition of Ready

一个前端 Story 开始前必须具备：

- PRD AC 和 Demo 能力编号；
- 目标 route、focus 和返回路径；
- OpenAPI request/response/error fixture；
- capability、字段访问和拒绝原因；
- Loading/Empty/Denied/Error/Conflict/Success 状态；
- 桌面、窄屏、键盘和焦点说明；
- 数据量和性能假设；
- 测试身份与 fixture；
- 后端依赖版本和可联调环境。

## 14. Definition of Done

一个前端 Story 完成时必须满足：

- route 可恢复 Project/Build/mode/focus/filter；
- 只使用生成 DTO/enum，无角色字符串或业务 magic value；
- Query key、精确 invalidation 和 dirty 保护正确；
- capability 的允许、拒绝、敏感隐藏和状态不适用均覆盖；
- 401/403/404/409/422/429/5xx、空、无关联和超时可恢复；
- 无权字段不出现在 DOM、payload、cache、日志和 telemetry；
- 键盘、焦点、ARIA、中文文案、1366 px 和适用的 390 px 通过；
- 单元、Feature、契约、E2E、视觉/无障碍测试按风险补齐；
- Demo v15 映射和架构文档同步；
- `pnpm verify`、生成代码漂移和适用发布门禁通过。

## 15. 交叉审查与未决项

前端不得自行决定以下事项，必须由跨端评审关闭：

1. OpenAPI 生成器、代码生成目录和日期/金额序列化策略；
2. cursor、focus ancestor path 和 Removed/Superseded 响应结构；
3. capability 是页面级、对象级还是字段级返回，以及版本失效策略；
4. `If-Match` 与 body `baseVersion` 的统一规则；
5. Idempotency-Key 的生成、有效期和冲突响应；
6. UploadTicket 的传输方式、本地存储与对象存储 Adapter 差异；
7. Job 轮询退避、超时、取消和 Obsolete 的 UI 契约；
8. 生产 telemetry 平台、source map 存储和 PII 脱敏规则；
9. 10k/50k fixture 的真实层级、字段宽度和权限投影；
10. Demo v15 控件到正式 Feature 的完整映射及任何批准迁移/删除记录。

这些问题应在 Gate A/Sprint 0 形成 ADR 或契约，不允许页面实现以临时约定长期运行。
