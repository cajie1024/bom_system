# RingFlow 跨包交付矩阵

本表只描述包与包之间的可交付接口。`Ready for consumer` 不是口头通知；生产者必须提交列出的 artifact、正反 fixture 和可运行验证命令。消费者不得复制生产者逻辑来解除阻塞。

## 1. 冻结级别

| 级别 | 含义 | 允许消费者做什么 |
|---|---|---|
| Draft | 字段、状态或错误仍可能变化 | 只评审，不写正式 Feature |
| Fixture-frozen | request/response/error fixture 和语义已由双方批准 | 可并行实现；必须通过 consumer contract test |
| Implemented | 生产者实现通过自己的 mandatory scenarios | 可联调，不能据此宣称端到端完成 |
| Accepted | 生产者与所有指定消费者的跨包场景通过 | 可进入发布候选 |

任何 breaking change 都把受影响交接降回 Draft，并由生产者列出消费者和迁移方式。

## 2. 交付矩阵

| Handoff | Producer | Consumer | Producer artifact | Ready for consumer | Consumer obligation |
|---|---|---|---|---|---|
| H-001 HTTP 基线 | BE-002 | FE-002、全部 HTTP 包 | `contracts/openapi/openapi.yaml`、Problem catalog、允许/拒绝 fixtures | lint、breaking check、fixture schema check 均通过；标注 contract version | 只使用生成类型；CI 检查生成漂移 |
| H-002 Session/Capability | BE-005 | FE-003、所有业务页 | `/session` schema；Action/FieldCapability enum；401/403/404 fixtures | 七身份 fixture 同时含 allowed、readOnly、hidden、denied | UI 不按 role 推导；直接拒绝路径也要测试 |
| H-003 OAuth | BE-006 | FE-003 | authorize/callback/logout contract、state error catalog | 正常、state 错误、缺 user_id、停用用户 fixture 齐全 | `returnTo` 只能用 FE-004 parser 生成并防开放重定向 |
| H-004 Route/Focus | FE-004 | FE-007～FE-017 | RouteContext codec、route factory、back-stack API | 单测覆盖刷新/分享/前后退/非法参数；类型导出冻结 | 不手拼 URL；保留 source context |
| H-005 Focus projection | BE-018 | FE-004、FE-006～FE-015 | FocusRequest/Response、typed no-relation/removed/denied fixtures | 深层祖先、无关系、Removed、无权四类契约通过 | 不猜祖先、不退回第一项；精确渲染 typed result |
| H-006 Design System | FE-005 | FE-003～FE-019 | tokens、状态组件、Dialog/Drawer、Storybook stories | 四轴状态、Unknown、Denied、长中文、键盘 story 通过 | 不新建平行 token/状态色；差异提回 FE-005 |
| H-007 DataGrid | FE-006 | FE-008、FE-010、FE-013、FE-014、FE-015 | Grid/Tree API、selection/focus contract、50k spike report | selection 失效、虚拟焦点、cursor、tree ancestor 测试通过 | Feature 只提供 column/row adapter，不 fork 核心组件 |
| H-008 BOM | BE-008 | FE-008、FE-009、BE-009/011/014/015/016/018 | BomApi、事件、OpenAPI、10k/50k fixture | occurrence/version/path/rowVersion 语义冻结；Draft/Published 正反 fixture 齐全 | 使用 occurrence ID；不得按料号合并或改 Published |
| H-009 Part number | BE-009 | FE-009 | request/review command、rule version、error fixture | 重复/非法/并发/自审 fixtures 和唯一约束测试通过 | 表单显示服务端字段错误，不在前端复制编号规则 |
| H-010 Evidence | BE-010 | FE-012、BE-009/011/016/017/020 | EvidenceApi、Storage/Scanner ports、状态事件 | clean/rejected/revoked/expired/denied fixtures；下载再授权测试通过 | Active 前禁提交；不得缓存真实 storage key |
| H-011 Professional facts | BE-011 | FE-010/011、BE-012/013/019 | FactApi、versioned snapshot、approval event | Staff/Leader/自审/跨专业/Evidence revoke 场景通过 | Submitted 不显示为完成；只展示服务端状态 |
| H-012 Planning engine | BE-012 | BE-013 | `PlanningInput/Result` Java API、golden fixtures、version | 纯度门禁、确定性、DAG cycle、分类模板 tests 通过 | Orchestrator 只组装快照和保存结果，不重写算法 |
| H-013 Calculation run | BE-013 | BE-017/018/019、FE-007/010/013/014/015/016 | Run API/event、input refs、Obsolete semantics | 全量/局部/崩溃重领/旧 Run fixtures 通过 | 只使用 current accepted projection；旧 Run 不触发关闭/发布 |
| H-014 Supply allocation | BE-014 | BE-015/013/017、FE-013 | `SupplyAllocationApi`、allocation event | 并发不超分、释放、替代未批准测试通过 | 不直读 supply 私表；显示服务端冲突和剩余版本 |
| H-015 Capacity | BE-015 | BE-013/018、FE-013 | Capacity API、Need/Available/Reserved/Gap/Unknown schema | 缺 yield/resource/downtime/reservation fixtures 齐全 | Unknown 不着绿色；不在 UI 重算 Gap |
| H-016 Equipment | BE-016 | BE-013/017/018/020、FE-014 | EquipmentApi、六节点状态、material link event | 非法前置、无权、延期、无关联 fixtures 通过 | 只调用阶段专用 command；无关联不选第一台 |
| H-017 Risk | BE-017 | BE-018/019、FE-007/015 | RiskApi、四轴、source、lifecycle/event | Action Done、旧 Run、人工 High 确认、双轨 fixtures 通过 | 不通过 Action 状态推导关闭；保留 source/impact chain |
| H-018 Plan publication | BE-019 | FE-016 | diff/confirmation/publish API、五态 fixture | 缺确认、确认失效、Obsolete、双 PM 并发测试通过 | 发布前展示同一 baseVersion diff；409 后重新取数 |
| H-019 Import | BE-020 | FE-017、BOM/Fact/Equipment Owners | batch/staging/error/confirm API、模板 version | 预检零正式写入、重复确认、价格裁剪测试通过 | 有 error 禁确认；不按 Excel 本地解析结果写页面状态 |
| H-020 Release evidence | FE-019、BE-021 | RF-007 / 发布负责人 | 前后端 SHA、报告索引、SBOM、migration/restore/perf evidence | 所有 mandatory scenario 有可追溯结果，P0/P1=0 | 只晋级同一 image digest；不混用不同 SHA 的报告 |

## 3. 交接记录模板

每个 Handoff 在关联 PR 中填写：

```text
Handoff ID:
Producer package / SHA:
Contract or interface version:
Artifacts:
Positive fixtures:
Negative fixtures:
Verification command and result:
Breaking changes:
Consumer package acknowledgements:
Remaining blockers and owner:
```

只有 Producer 与表中 Consumer 的 DRI 都确认后，状态才能从 Implemented 变为 Accepted。
