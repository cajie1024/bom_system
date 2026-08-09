# RingFlow 前端独立工作包

每个包遵循 [分派规则](assignment-rules.md)。Estimate 是一个熟悉技术栈开发者的理想开发日，不含等待外部契约时间。

## 依赖主链

```text
FE-001 → FE-002 → FE-003/FE-004
FE-001 → FE-005 → FE-006
FE-002/003/004/005 → FE-007
FE-002/004/005/006 → FE-008
FE-008 → FE-009
FE-002/004/005/006 → FE-010 → FE-011
FE-002/003/005 → FE-012/013/014/015/016/017/018
全部功能包 → FE-019
```

## FE-001 前端工程与 CI 基线

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Senior Frontend / 3 天 |
| Depends on | Node/pnpm 版本批准 |
| Can parallel with | BE-001 |
| Owns | `frontend/` 工程、pnpm lock、TS/Vite/ESLint/Prettier/Vitest/Playwright 配置、前端 CI |
| Consumes | 根仓库布局、OCI 打包约定 |
| Must not change | 业务 DTO、状态、权限、页面行为 |

**Why：** 所有前端包需要相同、可复现且严格的构建和质量门禁。

**What：** 创建 React/Vite/TypeScript 工程、严格 tsconfig、测试运行器、目录别名和 `pnpm verify`；不实现业务页面。

**Technical contract：** Node 24；明确 pnpm patch；`strict/noUncheckedIndexedAccess/exactOptionalPropertyTypes`；路由级懒加载入口；构建产物 `frontend/dist`；CI 使用 frozen lockfile；禁止生产 source map 公开。

**Acceptance：** 新环境按 README 可在 15 分钟内运行；`pnpm verify` 同时执行 format/lint/typecheck/unit/build；故意引入类型错误、lint warning、lock 漂移时 CI 失败。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-FE001-A | 全新 checkout / 开发者 | 按 README 安装并运行 verify | 无全局依赖；所有命令成功，dist 产生 hash 资源 |
| S-FE001-B | lockfile 与 package.json 不一致 / CI | frozen install | Job 失败并指出漂移，不自动改 lockfile |

## FE-002 OpenAPI 生成客户端与错误适配

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Frontend Platform / 4 天 |
| Depends on | FE-001、BE-002 OpenAPI fixture |
| Can parallel with | FE-005 |
| Owns | `shared/api/generated`、API transport、ProblemDetails normalize、correlation 提取 |
| Consumes | OpenAPI schema/error code/recoveryAction |
| Must not change | 生成 DTO/enum、后端错误语义、Feature 中文业务决策 |

**Why：** 防止各 Feature 手写请求、状态和错误解释造成契约漂移。

**What：** 建立可重复生成、不可手改的客户端和统一错误模型，支持 Cookie/CSRF、If-Match、Idempotency-Key、abort 和 correlation。

**Technical contract：** transport 不自动重试 mutation；401/403/409/413/422/429/5xx 映射为稳定类型；未知 code 保留 correlation 并安全降级；生成代码漂移阻止 CI。

**Acceptance：** fixture 中每个 Problem Details 均得到预期 presentation；字段错误保留 path；无权精确价格 fixture 中生成类型和 payload 均无字段。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-FE002-A | 422 fixture / 任意 | 调用 normalize | fieldErrors 保留，Feature 可聚焦首错 |
| S-FE002-B | OpenAPI 改动但未 regenerate / CI | 运行 api:check | CI 失败并显示生成差异 |

## FE-003 Session、登录回跳与 Capability Context

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Frontend Platform / 5 天 |
| Depends on | FE-002、BE-005 Session API |
| Can parallel with | FE-004、FE-006 |
| Owns | session bootstrap、route guard、CapabilityGate、permissionVersion 刷新 |
| Consumes | `/api/session/context`、capability projection、loginUrl |
| Must not change | 权限 Policy、角色模板、项目 Membership |

**Why：** 所有页面必须使用真实会话和对象 capability，而不是 Demo 角色切换。

**What：** 实现 401 登录回跳、项目访问保护、SuperAdmin 隔离、Allowed/Disabled/Hidden 呈现和权限版本变化。

**Technical contract：** 不保存 token/JWT；不根据角色字符串授权；敏感 Denied 完全不渲染；permissionVersion 变化先保护 dirty form，再刷新敏感 Query。

**Acceptance：** 七类 fixture 身份均进入正确入口；无项目 SuperAdmin 只能访问 Admin；直接打开无权 route 不加载项目投影。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-FE003-A | 无 session，深链到 BOM / 成员 | 加载页面→完成 OAuth | returnTo 恢复原 URL 与 focus |
| S-FE003-B | 无 Membership / SuperAdmin | 打开项目 URL | 403/管理入口；网络记录无项目投影请求 |

## FE-004 RouteContext 与对象级导航

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Frontend Platform / 5 天 |
| Depends on | FE-001、BE-018 Focus schema fixture |
| Can parallel with | FE-003、FE-005 |
| Owns | URL schema、parse/build/normalize、旧链接兼容、返回上下文 |
| Consumes | FocusProjection、稳定 ID |
| Must not change | 目标对象关系、祖先链、访问权限 |

**Why：** Dashboard/BOM/Risk/Equipment 由不同人开发时仍必须使用同一上下文语义。

**What：** 实现 project/build/version/mode/focus/filter 编解码和跨页导航 API；Feature 只能调用该 API。

**Technical contract：** query 白名单；数组排序规范化；非法参数不白屏；无关系不回退首项；对象属于另一 Build 时要求用户确认；浏览器 back/forward 恢复。

**Acceptance：** 所有来源/目标组合、刷新、分享、旧链接、Removed、Closed、无风险、无设备和无权 fixture 通过。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-FE004-A | Risk 指向 occurrence / 项目成员 | Risk→BOM→Back | BOM 展开祖先并聚焦；Back 恢复 Risk filter |
| S-FE004-B | 无设备关系 / 项目成员 | 请求 Equipment target | 显示无关联，不打开第一台设备 |

## FE-005 Design System 与 App Shell

| 字段 | 内容 |
|---|---|
| DRI / Estimate | UI Platform / 5 天 |
| Depends on | FE-001、Design Owner |
| Can parallel with | FE-002、FE-003、FE-004 |
| Owns | RingFlow tokens、SVG icons、状态 presentation、Shell 布局、Dialog/Drawer/Toast/live region |
| Consumes | wire enum；不消费业务迁移 |
| Must not change | 页面业务能力、权限、风险/审核状态语义 |

**Why：** 不同页面开发者必须复用相同密度、状态、图标、焦点和反馈。

**What：** Storybook 固化 App Shell 和共享视觉组件，不实现业务 Feature。

**Technical contract：** 四轴与审核状态分离；Unknown/Incomplete/Stale/Conflicted 不为绿；受控 SVG；Dialog focus trap/Escape/restore；1366/1920/390 断点。

**Acceptance：** Storybook 覆盖所有状态、长中文、空/错/禁用和图标失败；axe 无阻断问题；Feature 不直接定义第二套状态色。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-FE005-A | Dialog story / 键盘用户 | 打开→Tab 循环→Escape | 焦点不离层，关闭后回触发按钮 |
| S-FE005-B | Unknown enum / 任意 | 渲染状态 | 显示“未知状态”、禁高影响动作并上报 telemetry |

## FE-006 RingFlowDataGrid 与大 BOM Spike

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Senior Frontend Performance / 5 天 |
| Depends on | FE-001、FE-005、BE-018 cursor/focus fixture |
| Can parallel with | FE-003、FE-004 |
| Owns | Grid Interface、树/virtual/cursor/selection/focus/keyboard |
| Consumes | Row DTO、server sort/filter/cursor |
| Must not change | BOM 聚合逻辑、权限、业务列 schema |

**Why：** 10k/50k 表格是高风险共享能力，不能由 BOM/Capacity/Equipment 各自实现。

**What：** 交付通用 Grid 和性能报告；Feature 只提供 columns、query adapter 和 actions。

**Technical contract：** stable rowKey；aggregate/occurrence type-safe；lazy child load；focus ancestor load；固定行高优先；无 cell Query；行内动作不触发行选择。

**Acceptance：** 10k/50k production fixture 滚动/focus/展开可用；选择在 refresh 后保持；虚拟卸载不丢键盘焦点；性能报告记录环境和 p95。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-FE006-A | 50k 树、深层 focus / 用户 | 载入 URL→等待→键盘上下移动 | 只加载必要数据，目标进入视口并获焦 |
| S-FE006-B | 选中行被 Removed / 用户 | 后台刷新 | 不改选第一行；显示失效原因与历史入口 |

## FE-007 Dashboard 双视角与齐套解释

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Product Frontend / 4 天 |
| Depends on | FE-002、FE-003、FE-004、FE-005、BE-018 DashboardProjection |
| Can parallel with | FE-008、FE-010 |
| Owns | Dashboard Page、物料/设备视角、需要我处理、齐套抽屉 |
| Consumes | 后端指标/关系/capability |
| Must not change | 齐套公式、风险数量、任务归属 |

**Why：** 管理者需要在不改变事实口径的前提下快速定位当前风险与责任对象。

**What：** 实现 Demo v15 双视角、对象轨道、上下文和精确动作落点。

**Technical contract：** 视角切换同时替换对象/关系/动作；齐套抽屉显示公式、分子/母、排除原因、版本/时间；Ready 下钻 BOM，不进入 Risk。

**Acceptance：** 与 BOM 相同上下文对账；无 OpenRisk 不渲染 Risk 按钮；“需要我处理”随当前身份变化。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-FE007-A | 当前 Build 有物料/设备风险 / PM | 切换物料→设备 | 轨道、上下文、关系链和动作全部变化 |
| S-FE007-B | Ready occurrence / 成员 | 点击已齐套指标 | 精确进入 BOM occurrence，无 Risk 占位 |

## FE-008 BOM 树、筛选与 Inspector

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Product Frontend / 5 天 |
| Depends on | FE-002、FE-003、FE-004、FE-005、FE-006、BE-008、H-005 fixture-frozen |
| Can parallel with | FE-010、FE-012 |
| Owns | BOM read mode、AND filters、tree columns、occurrence Inspector |
| Consumes | BomStructureProjection、FocusProjection |
| Must not change | 树关系、aggregate 口径、BOM command |

**Why：** 不同角色需要在同一受控 BOM 上精确查看 occurrence，而非物料级静默合并。

**What：** 实现根/总成/occurrence 层级、四类筛选、命中祖先链、focus 和对象动作入口。

**Technical contract：** filter URL 标准化；服务端 AND；aggregate 不提供 edit/evidence command；OpenRisk 才显示入口；Inspector 显示版本/path/capability/关联。

**Acceptance：** AC-01/21/26/36；清空筛选恢复完整数量；搜索命中保留祖先；无权字段不进 DOM/cache。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-FE008-A | 组合筛选有 3 个命中 / 成员 | 设置四条件→刷新 | 祖先+3 occurrence、命中数和 URL 一致 |
| S-FE008-B | aggregate 行 / RD | 尝试编辑/Evidence | 只能展开/下钻，不产生 command |

## FE-009 BOM Draft、物料和料号表单

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Product Frontend / 5 天 |
| Depends on | FE-002、FE-003、FE-004、FE-005、FE-008、BE-008、BE-009 |
| Can parallel with | FE-011 |
| Owns | Material route form、BOM Draft CRUD UI、part-number request/review UI |
| Consumes | BOM/Part command、field capability、409/422 |
| Must not change | 料号规则、重复判定、Published 可变性 |

**Why：** 研发需要显式、可恢复地维护 Draft，同时其他角色看到明确只读原因。

**What：** 提供新增/编辑/删除 occurrence、料号预览/申请、提交/审核和 dirty/冲突恢复。

**Technical contract：** command 带 baseVersion；删除二次确认；Published 不显示编辑入口；409 保留值并打开 diff；422 聚焦首错；保存后使用服务端版本。

**Acceptance：** RD Staff 可保存/提交但不可审核；RD Leader 审核他人；采购/PM 只读；新增后显示 Incomplete 默认流程。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-FE009-A | Draft / RD Staff | 新增→申请料号→提交 | 新 occurrence/申请 ID 返回，dirty 清除，进入待审 |
| S-FE009-B | 同 Draft 被他人修改 / RD | 保存旧 baseVersion | 409；本地值保留，可打开差异，不覆盖 |

## FE-010 分类计划与逐节点事实

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Planning Frontend / 5 天 |
| Depends on | FE-002、FE-003、FE-004、FE-005、FE-006、BE-011、BE-012、BE-013 |
| Can parallel with | FE-008、FE-012 |
| Owns | schedule mode、模板列 renderer、节点 Inspector、Run feedback hook |
| Consumes | template/Fact/Calculation projections |
| Must not change | 模板阶段、日期计算、OwnerRole、风险规则 |

**Why：** 电子、结构和包装必须展示各自流程，并让责任人只维护自己的事实。

**What：** 实现项目倒排输入、分类表头、LT/计划/实际/承诺、状态和局部重算反馈。

**Technical contract：** 模板由后端元数据和受控 renderer 组合；N/A 显示原因；PM 输入与专业事实分离；mutation 后显示 Run ID/版本/Obsolete。

**Acceptance：** AC-03/07/08/27/41；改 LT 不覆盖 Published；无权节点只读并说明 Owner。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-FE010-A | 包装物料 / RD | 打开计划 | 显示包装节点，无电子认证/DFM 占位 |
| S-FE010-B | 采购节点 / RD | 修改 LT | 控件只读；直接 command 403 被正确解释 |

## FE-011 完成提交与 Leader 审核

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Workflow Frontend / 4 天 |
| Depends on | FE-002、FE-003、FE-005、FE-010、BE-011 |
| Can parallel with | FE-009、FE-012 |
| Owns | completion submission/review action UI、review SLA presentation |
| Consumes | review state/capability/errors |
| Must not change | 审核资格、状态迁移、齐套计入 |

**Why：** “完成填写”和“事实获批”必须分离，避免到期或自审造成错误齐套。

**What：** 实现 Draft→Submitted、Leader approve/reject、提交人与审核人展示及重新提交。

**Technical contract：** Submitted 停止执行超期视觉但不显示齐套；approve 等待服务端成功；对象/Evidence 变化显示失效；reject 必填意见。

**Acceptance：** AC-39/40；Staff 无审核按钮；Leader 本人提交也无审核按钮；通过后显示 reviewer user_id/time/version。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-FE011-A | Draft task / RD Staff | 填实际+Evidence→提交 | Submitted，显示审核 SLA，不计齐套 |
| S-FE011-B | 本人提交 / RD Leader | 打开审核 | 无 approve；直接调用返回 self-forbidden 并解释 |

## FE-012 EvidenceWorkspace

| 字段 | 内容 |
|---|---|
| DRI / Estimate | File Workflow Frontend / 5 天 |
| Depends on | FE-002、FE-003、FE-005、BE-010 |
| Can parallel with | FE-008、FE-010 |
| Owns | 通用 Evidence UI、upload adapter、scan polling、review/download UI |
| Consumes | UploadTicket/Evidence state/capability |
| Must not change | 安全校验、hash/scan、审核资格、下载授权 |

**Why：** BOM/Risk/Equipment 不应各造一套不一致的文件流程。

**What：** 交付可嵌入共享 Workspace，覆盖选择、上传、扫描、提交、审核、退回、下载、撤销和历史。

**Technical contract：** 状态机完整；abort/票据过期/网络恢复；Scanning 不可提交；下载先取 grant；文件名安全展示；不缓存二进制/真实路径。

**Acceptance：** AC-19/39/40；四业务上下文可复用；无权角色只读/隐藏；所有失败保留元数据和恢复动作。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-FE012-A | RD 有上传权 | 选择→上传→扫描 Clean→提交 | 进度可见，Active 后才可提交 |
| S-FE012-B | 扫描 Rejected / RD | 等待结果 | 禁提交/下载，显示安全原因和换文件入口 |

## FE-013 跨 Build 产能矩阵

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Supply Frontend / 4 天 |
| Depends on | FE-002、FE-003、FE-004、FE-005、FE-006、BE-015 |
| Can parallel with | FE-014、FE-015 |
| Owns | capacity mode、Build matrix、profile editor |
| Consumes | CapacityProjection/command |
| Must not change | Need/Available/Gap/Unknown 计算 |

**Why：** 采购需按物料和多个 Build 识别资源缺口，其他角色可核对但不可写。

**What：** 实现矩阵、当前 Build editor、完整度解释和局部重算状态。

**Technical contract：** Unknown 与满足视觉不同；采购 edit capability；数字单位来自 DTO；选择物料保留 focus。

**Acceptance：** AC-13/28；EVT–PVT 同屏；缺数据不显示满足；修改后只失效受影响对象。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-FE013-A | 缺良率/预留 / 采购 | 查看矩阵 | Unknown + 缺失项，不显示绿色满足 |
| S-FE013-B | PM | 修改 profile | UI 只读；直接 command 403 显示责任说明 |

## FE-014 设备节奏与专用动作

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Equipment Frontend / 5 天 |
| Depends on | FE-002、FE-003、FE-004、FE-005、FE-012、BE-016 |
| Can parallel with | FE-013、FE-015 |
| Owns | equipment mode/detail、六节点、业务动作、附件台账、反向定位 |
| Consumes | EquipmentProjection/commands |
| Must not change | 节点前置、Readiness、业务记录语义 |

**Why：** 设备延期必须通过正式节点和 Evidence 传播到关联物料。

**What：** 实现六节点计划/实际/LT/依赖、专用动作和 BOM 双向定位。

**Technical contract：** 每个业务动作单独 command；附件复用 FE-012；无关联不伪造；角色只读原因明确。

**Acceptance：** AC-14/29/45；报价 8 列与计划节点分区；采购可操作，PM/RD 按 Scope 只读。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-FE014-A | 设备关联 CNC / 采购 | 完成参数验收→返回 BOM | 节点结果和关联物料 focus 一致，Run 可见 |
| S-FE014-B | 无关联设备 / 成员 | 从物料打开设备 | 显示无关联，未选择其他设备 |

## FE-015 Risk Room、人工风险与双轨

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Risk Frontend / 5 天 |
| Depends on | FE-002、FE-003、FE-004、FE-005、FE-012、BE-017、BE-018 |
| Can parallel with | FE-013、FE-014 |
| Owns | Risk list/detail、四轴、影响链、双轨、manual/action/accept UI |
| Consumes | RiskRoomProjection/commands |
| Must not change | 风险等级、关闭规则、Owner、供应商动作状态 |

**Why：** 成员必须看清风险为何产生、影响哪里、谁行动，而不是操作静态红黄绿列表。

**What：** 实现 OpenRisk 全量列表、解释、内部/供应商双轨、人工上报、高风险确认、Action 和接受。

**Technical contract：** Ready 不进入列表；Closed 深链受控；Action Done 显示等待重算；人工高风险按 capability 确认；accept 必填原因/到期/替代方案。

**Acceptance：** AC-10/15/16/43/44；无风险无按钮；当前/目标/偏差/规则/版本完整；返回 BOM 精确 focus。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-FE015-A | Open system risk / Owner | 完成 Action | 状态为等待事实/重算，Risk 不立即关闭 |
| S-FE015-B | Closed risk 旧 URL / 成员 | 打开 | 受控“无开放风险”并可回 occurrence，不跳其他风险 |

## FE-016 计划差异、确认与发布

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Plan Frontend / 5 天 |
| Depends on | FE-002、FE-003、FE-004、FE-005、BE-019 |
| Can parallel with | FE-017、FE-018 |
| Owns | Plan Publication route、diff、confirmation、publish result |
| Consumes | PlanVersionProjection/commands |
| Must not change | 受影响角色、确认有效性、发布门禁 |

**Why：** PM 需要在不覆盖正式基线的情况下评估变化并获得专业确认。

**What：** 实现从 Run 创建 Draft、全维差异、确认状态、缺失原因和发布结果。

**Technical contract：** 固定 run/input refs；高影响 command 二次确认；并发/失效 409 保留上下文；成功显示新旧版本和 Audit ID。

**Acceptance：** AC-04/05/06/30；缺确认按钮禁用且直接 command 被拒绝；Published 只读。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-FE016-A | 确认齐全 / PM | 查看 diff→发布 | 新基线/旧基线/Audit 展示，返回 Dashboard |
| S-FE016-B | 确认后输入变化 / PM | 发布 | 409 confirmation invalid；刷新差异/重提入口 |

## FE-017 Import Wizard

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Integration Frontend / 4 天 |
| Depends on | FE-002、FE-003、FE-005、FE-012、BE-020 |
| Can parallel with | FE-016、FE-018 |
| Owns | import wizard、预检错误、确认/对账 UI |
| Consumes | ImportBatch API/Evidence |
| Must not change | 模板解析、字段权限、Staging/应用规则 |

**Why：** 版本化导入必须让用户在写正式事实前看到准确错误和影响范围。

**What：** 固定六步向导：类型→上传扫描→预检→错误→确认→对账。

**Technical contract：** 轮询 AsyncJob；错误按 sheet/row/column/code；报告下载受授权；确认显示将创建版本/Build；重复确认幂等。

**Acceptance：** AC-02；预检失败不出现“已应用”；无权字段明确拒绝；设备报价显示源 8 列。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-FE017-A | 1 行错误报价 / 采购 | 上传→预检 | 具体 sheet/row/column/code，可下载报告，不能确认 |
| S-FE017-B | Ready batch / 采购 | 连续双击确认 | UI 单次提交；服务端首次结果复用，无重复版本 |

## FE-018 成员、角色与临时授权

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Admin Frontend / 5 天 |
| Depends on | FE-002、FE-003、FE-004、FE-005、BE-005、BE-006 |
| Can parallel with | FE-016、FE-017 |
| Owns | Member Admin Page、role/grade/scope/grant forms、权限解释 |
| Consumes | IAM projection/commands |
| Must not change | 飞书身份、授权 Policy、最后管理员规则 |

**Why：** 平台管理员需要配置项目权限且不能因此获得业务数据。

**What：** 分区展示身份、Membership、Role/Grade/Scope、Grant；支持预检、二次确认和审计结果。

**Technical contract：** 飞书字段只读；高敏 Grant 必填 project/scope/reason/approval/expiry；permissionVersion 更新；不在浏览器合并最终权限。

**Acceptance：** AC-32/33/34/35/38；最后管理员停用阻止；无 Membership 时网络层无项目请求。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-FE018-A | 有管理权 / SuperAdmin | 给成员 RD Staff project scope | 保存后显示 before/after/Audit，成员 capability 生效 |
| S-FE018-B | 最后一名管理员 / SuperAdmin | 停用自己 | 二次确认后服务端拒绝，页面保留原状态 |

## FE-019 前端发布质量包

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Frontend QA/Performance / 5 天 |
| Depends on | FE-001～018 |
| Can parallel with | BE-021；联调完成后汇合验收 |
| Owns | E2E 编排、视觉/axe、bundle/performance 报告、Demo traceability |
| Consumes | 全部正式 route/API/fixture |
| Must not change | 业务实现以绕过失败测试 |

**Why：** 分包开发只有在全链路、角色矩阵和 v15 能力回归统一验证后才可发布。

**What：** 建立发布测试套件、7 身份矩阵、Chrome/Edge/关键 Firefox/WebKit、390 px、10k/50k、bundle 和 traceability 报告。

**Technical contract：** 测试使用正式 API/页面；拒绝路径直接触发 command；报告保存 SHA、OpenAPI/fixture/DB/Engine 版本；P0/P1 阻止发布。

**Acceptance：** PRD 46 AC 和 v15 控件均有自动化/明确人工证据；无“文档声称通过但无法运行”的项目。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-FE019-A | 打包应用 / QA | 执行 release suite | 角色、跨页、a11y、视觉、性能和 bundle 全报告 |
| S-FE019-B | 删除一个 v15 已确认入口 / CI | 运行 traceability/E2E | 发布失败并指向能力 ID |
