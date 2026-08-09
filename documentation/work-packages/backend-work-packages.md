# RingFlow 后端独立工作包

每个包遵循 [分派规则](assignment-rules.md)。任何业务包只能写自己 owner 的表，并通过目标 Module `api` 调用其他能力。

## 依赖主链

```text
BE-001 → BE-002/003 → BE-004
BE-002/003 → BE-005/007/008/010
BE-005 → BE-006
BE-008 → BE-009/011/014/015/016/018
BE-001 + versioned fixtures → BE-012
BE-004/007/008/011/012/014/015/016 → BE-013
BE-013/016 → BE-017 → BE-018 → BE-019
BE-010 → BE-011
BE-004/008/010/011/016 → BE-020
全部业务包 → BE-021
```

## BE-001 Maven、Boot 与 Module 门禁

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Backend Platform / 3 天 |
| Depends on | 技术版本批准 |
| Can parallel with | FE-001 |
| Owns | Reactor、Wrapper、Boot、Modulith/ArchUnit、CI |
| Consumes | 技术版本决策、仓库布局、OCI 打包约定 |
| Must not change | 业务模型、API、表 |

**Why/What：** 建立可复现 Java 工程；`planning-engine` 纯 Java，`ringflow-app` 承载业务 Module。配置 root `clean verify`、依赖收敛、SCA/SBOM。

**Contract：** 业务 package 只有 `api` 可跨模块；Engine 禁 Spring/JDBC/jOOQ/Jackson/系统时间；local/integration/uat/production profile 可验证。

**Acceptance：** 新 checkout 可构建；故意跨 internal import、形成环、给 Engine 加 Spring 时 CI 失败。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-BE001-A | 全新 checkout / 开发者 | `./mvnw clean verify` | 无全局 Maven；模块报告、测试、SBOM 产生 |
| S-BE001-B | App 引用其他 Module internal / CI | verify | Modulith/ArchUnit 指出具体依赖并失败 |

## BE-002 OpenAPI、HTTP 与 Problem Details

| 字段 | 内容 |
|---|---|
| DRI / Estimate | API Owner / 5 天 |
| Depends on | BE-001 |
| Can parallel with | FE-002（使用版本化 fixture） |
| Owns | `contracts/openapi`、HTTP conventions、wire enum、错误目录 |
| Consumes | PRD AC、Domain 公开 command/query 语义 |
| Must not change | Domain 内部类型/状态迁移 |

**Why/What：** 给所有包一个唯一 HTTP 事实源，定义 Session、Workbench、BOM、Fact、Job、Evidence、Risk、Plan、Import 和 Admin 的首版 schema/fixture。

**Contract：** GET+cursor；command `:action`；baseVersion/If-Match 统一；Idempotency-Key；Problem Details 含 code/messageKey/fieldErrors/recoveryAction/correlationId；敏感 projection 使用不同 schema。

**Acceptance：** 前端可生成；breaking/drift CI 生效；401/403/404/409/413/422/429/5xx 有正反 fixture；无权价格 schema 无精确字段。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-BE002-A | 无权报价 fixture / RD | 请求 projection | 响应 schema/payload 均无 exactPrice |
| S-BE002-B | 删除已发布字段 / CI | contract check | breaking change 阻止合并 |

## BE-003 PostgreSQL、Flyway 与 Shared Kernel

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Data Platform / 5 天 |
| Depends on | BE-001 |
| Can parallel with | BE-002 |
| Owns | DB 连接、Flyway、ID/Version/Clock/Money/Quantity、通用列规范 |
| Consumes | PostgreSQL 版本与部署约束 |
| Must not change | 业务 owner 表语义 |

**Why/What：** 建立真实 PostgreSQL 测试、forward-only migration、类型化值和 application/migration 账号分离。

**Contract：** 所有业务表 tenant scope；项目表 project scope；rowVersion；UTC 审计时间与业务日期分离；JSONB 不替代核心列；empty→latest 和 previous→latest。

**Acceptance：** Testcontainers 执行两条升级路径；已执行 migration 修改会失败；production 缺 migration/Secret readiness 失败。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-BE003-A | previous schema / CI | migrate to latest | 数据/约束校验通过 |
| S-BE003-B | application 账号 / 运行 | 尝试 DDL | 权限拒绝且应用查询仍可用 |

## BE-004 Audit、Outbox 与 Job Runtime

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Backend Platform / 5 天 |
| Depends on | BE-003 |
| Can parallel with | 无；BE-005 消费本包审计接口 |
| Owns | audit_event、outbox_event、background_job、dispatcher/lease/retry |
| Consumes | Shared Kernel ID、Clock、事务规范 |
| Must not change | 业务状态和外部 Adapter 语义 |

**Why/What：** 为所有业务包提供原子审计、可靠事件和可恢复异步执行。

**Contract：** state+audit+outbox 同事务；eventId/job key 幂等；SKIP LOCKED+lease；指数退避；Dead 告警；correlation lineage；HTTP/Job 线程和连接配额分离。

**Acceptance：** 崩溃重领不重复副作用；回滚无成功审计/事件；管理员可查 last run、retry/cancel 条件。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-BE004-A | Worker 领取后崩溃 | 等租约→新 Worker 领取 | 只产生一个有效结果 |
| S-BE004-B | 事务校验失败 | 提交 command | owner state/Audit/Outbox 全部不写 |

## BE-005 Identity Policy、Session 与 Capability

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Security Backend / 5 天 |
| Depends on | BE-002、BE-003、BE-004 |
| Can parallel with | 无 |
| Owns | identity/membership/role/grant/session、AccessControl |
| Consumes | HTTP/Problem、Shared Kernel、Audit/Outbox API |
| Must not change | 飞书远程实现、业务 owner 状态 |

**Why/What：** 实现默认拒绝的项目/对象/字段/动作/附件/导出授权、Staff/Leader 职责分离和 opaque session。

**Contract：** tenant+user_id；Membership+Role+Grade+Scope+State+Grant；Admin 不自动项目权；自审/跨专业拒绝；permission/sessionVersion；field projection/constraints/reason。

**Acceptance：** 七身份参数化允许/拒绝；价格在查询选择前裁剪；Grant 到期/撤销和成员停用使高风险 command 立即失败。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-BE005-A | RD Leader 审核本人 | approve command | 403 `FACT_REVIEW_SELF_FORBIDDEN`，有拒绝审计策略 |
| S-BE005-B | SuperAdmin 无 Membership | Dashboard query | 404/403 且不读取项目 projection |

## BE-006 飞书 OAuth 与目录同步 Adapter

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Integration Backend / 4 天 |
| Depends on | BE-004、BE-005、飞书测试应用 |
| Can parallel with | FE-003（使用 OAuth fixture） |
| Owns | Feishu Adapter、OAuth endpoints、sync job |
| Consumes | Identity command、飞书开放平台 API |
| Must not change | 项目角色/授权 Policy |

**Why/What：** 用飞书确认“是谁”和在离职事实，但不让组织字段扩大业务权限。

**Contract：** state+PKCE+redirect allowlist；server token；缺 user_id 不进入项目；delta/cursor/429 退避；离职调用 Identity command；不覆盖人工项目角色。

**Acceptance：** guarded live 覆盖登录、更名、离职、限流；token 不进浏览器/日志；Fake Bean 不进 production。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-BE006-A | 有效测试用户 | OAuth callback | 新 session，内部 user 稳定映射 |
| S-BE006-B | 飞书部门变化 | directory sync | 组织字段更新，ProjectRole 不变 |

## BE-007 Project、Build 与业务日历

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Domain Backend / 4 天 |
| Depends on | BE-002、BE-003、BE-005 |
| Can parallel with | BE-006、BE-008、BE-010（冻结 Interface 后） |
| Owns | project/build/gate/calendar 及 Interface |
| Consumes | AccessControl、Shared Kernel、业务日历来源 |
| Must not change | BOM/Plan/Engine 结果 |

**Why/What：** 给所有业务对象提供稳定项目上下文、时区和版本化工作日历。

**Contract：** 稳定 ID；法定假日/补班/地点/供应商日历；CalendarVersion；显示名称不作 key；PM 项目输入权限。

**Acceptance：** 同日期在不同日历得到可解释结果；日历版本变化事件扩大相应 Build 重算。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-BE007-A | 含补班日历 / PM | 查询工作日 | 补班计入且返回 CalendarVersion |
| S-BE007-B | 项目外用户 | Build query | 不泄漏项目/Build 名称 |

## BE-008 BOM Versioning 与 occurrence 树

| 字段 | 内容 |
|---|---|
| DRI / Estimate | BOM Backend / 5 天 |
| Depends on | BE-002、BE-003、BE-005、BE-007 |
| Can parallel with | BE-010 |
| Owns | bom_version/bom_occurrence、Draft command、diff/publish snapshot |
| Consumes | Project/Build、AccessControl、HTTP contract |
| Must not change | PartNumber、Planning 算法、Workbench UI |

**Why/What：** 实现原子 occurrence、树、Draft CRUD、校验、差异和 Published 不可变。

**Contract：** version+path 唯一；rowVersion；删除保留历史；aggregate 不入 command；新行发 Incomplete 初始化事件；10k/50k parent/path/cursor query。

**Acceptance：** AC-01/25；同料号不同位置不合并；两人编辑冲突 409；Published update/delete 永远拒绝。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-BE008-A | 同料号两父节点 / RD | 创建→查询 | 两 occurrence/PlanUnit refs 独立 |
| S-BE008-B | Published / RD | PATCH occurrence | 409 `BOM_PUBLISHED_IMMUTABLE`，数据不变 |

## BE-009 Part、料号申请与 BOM 校验

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Master-data Backend / 4 天 |
| Depends on | BE-008、BE-010 |
| Can parallel with | FE-009（使用 fixture） |
| Owns | part/part_number_request、规则/重复校验、审核 |
| Consumes | BOM public API、Evidence API、AccessControl |
| Must not change | BOM 树事务、PLM Adapter |

**Why/What：** 让物料名称/描述/规格和新料号按版本规则受控进入 BOM。

**Contract：** prefix/category/module/sequence 规则版本；候选重复；Staff submit、RD Leader 非本人 review；未批料号不能发布。

**Acceptance：** AC-42；重复/非法字段 422；并发取号不重复；审核保存 user_id/版本/Evidence refs。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-BE009-A | 合法申请 / RD Staff→Leader | submit→approve | 唯一料号 Active，可供 Draft 引用 |
| S-BE009-B | 同时两申请 | allocate | DB 约束保证不同 sequence，无重复 |

## BE-010 Evidence 文件、安全与审核

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Security/File Backend / 5 天 |
| Depends on | BE-002、BE-003、BE-004、BE-005 |
| Can parallel with | BE-007、BE-008 |
| Owns | evidence/version/link、Storage/Scanner Port、上传下载 API |
| Consumes | AccessControl、Audit/Job API、对象引用规范 |
| Must not change | 专业完成状态、具体业务对象表 |

**Why/What：** 将文件从普通附件提升为受控、版本化、可授权和可审计 Evidence。

**Contract：** Requested→Uploaded→Scanning→Active/Rejected→Revoked；随机 key；size/MIME/magic/hash/zip limit；scan 幂等；短时下载再授权；业务 review 与文件状态分离。

**Acceptance：** AC-19；恶意/伪 MIME/路径/压缩炸弹拒绝；无权/过期 Grant 下载拒绝；Local/S3 使用同一 Interface。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-BE010-A | Clean PDF / RD | ticket→upload→activate | Active EvidenceVersion/hash，审计完整 |
| S-BE010-B | 恶意/伪 MIME | activate | Rejected，不 promote/下载/提交 |

## BE-011 Professional Facts、提交与审核

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Workflow Backend / 5 天 |
| Depends on | BE-005、BE-008、BE-010 |
| Can parallel with | BE-009 |
| Owns | workflow/fact_version/submission/approval、状态机 |
| Consumes | BOM、Evidence、AccessControl public API |
| Must not change | Planning 日期、Risk 关闭 |

**Why/What：** 版本化研发/采购事实并严格分离填写、提交和 Leader 审核。

**Contract：** Draft→SubmittedForReview→ApprovedComplete 或 Rejected→Draft；FactType/OwnerRole/source/effective/Evidence；Estimate/Committed/Actual 优先级在 Domain；非 Active Evidence 不通过。

**Acceptance：** AC-18/39/40；Staff/自审/跨专业拒绝；对象或 Evidence 变化使提交失效；Approved 发事件。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-BE011-A | RD Staff 提交、另一 Leader | approve | ApprovedComplete，审核人/版本/证据记录 |
| S-BE011-B | 提交后 Evidence revoke | approve | 409/422，状态不迁移 |

## BE-012 Planning Engine

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Algorithm Backend / 5 天 |
| Depends on | BE-001；BE-007、BE-008、BE-011 的冻结输入 fixture |
| Can parallel with | BE-007、BE-008、BE-011 的实现 |
| Owns | 纯 `calculate(snapshot)`、模板/DAG/日历/关键路径 |
| Consumes | 版本化 PlanningInput fixture；不消费运行时服务 |
| Must not change | DB、HTTP、Job、Risk 状态 |

**Why/What：** 提供可复现的电子/结构/包装等分类倒排和缺失解释。

**Contract：** 输入显式含版本/Clock；无 I/O；DAG/环/N/A/串并行/汇合；Estimate/Committed/Actual/Override；稳定排序；不可变结果。

**Acceptance：** AC-03/07/08/09；相同 hash bit-for-bit 等价；property tests；循环和冲突输入给稳定错误/解释。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-BE012-A | 固定电子+包装快照 | 重复 calculate 100 次 | 结果完全一致，无系统时间依赖 |
| S-BE012-B | DAG 有环 | calculate | 明确 cycle path，不产生部分结果 |

## BE-013 Calculation Orchestration

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Planning Platform / 5 天 |
| Depends on | BE-004、BE-007、BE-008、BE-011、BE-012、BE-014、BE-015、BE-016 |
| Can parallel with | 前端工作包可使用 BE-002 的 Run fixture |
| Owns | calculation_run/input_ref/result、影响索引、Job handler |
| Consumes | 各 Domain 公开 snapshot API、Planning Engine |
| Must not change | Engine 算法、Risk 规则 |

**Why/What：** 把批准输入固化为不可变快照，可靠执行全量/局部重算。

**Contract：** input hash/idempotency；Pending/Running/Succeeded/Failed/Obsolete/Cancelled；全量并发1、局部2；无法证明范围时扩大；旧输入不更新 current projection。

**Acceptance：** AC-08/27；崩溃重领；新输入使旧 Run Obsolete；结果保存 engine/rule/template/calendar 版本。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-BE013-A | Fact 仅影响一个 PlanUnit | request | 只重算该单元和下游，范围可解释 |
| S-BE013-B | 旧 Run 执行中输入变化 | 两 Run 完成 | 旧 Obsolete，新结果成为 current |

## BE-014 SupplyAllocation 与替代料占用

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Supply Backend / 4 天 |
| Depends on | BE-003、BE-005、BE-007、BE-008 |
| Can parallel with | BE-015 |
| Owns | supply_source/allocation/substitute_decision、占用事务 |
| Consumes | Build、BOM occurrence、AccessControl public API |
| Must not change | Capacity、Planning、Risk 和 UI 公式 |

**Why/What：** 防止同一供应批次或替代料被多个 Build 重复覆盖，并保留人工替代决策依据。

**Contract：** `allocate(buildId, occurrenceId, sourceId, qty, baseVersion)`；以 tenant+source+time bucket 锁定并用约束防超分；释放后才能复用；替代料审批只记录决策，不修改 BOM/Part 私表；所有数量使用 Shared Kernel Quantity。

**Acceptance：** AC-11/12；并发不超分；重复 Idempotency-Key 返回原结果；替代料未批准不参与可用量；分配/释放发精确影响事件。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-BE014-A | 两需求并发抢同一 supply | allocate | 最多一个成功，另一个 409 指明冲突 |
| S-BE014-B | 未批准替代料有库存 | evaluate allocation | 不计入 Available，返回 `SUBSTITUTE_NOT_APPROVED` |

## BE-015 Capacity Profile、Reservation 与 Check Result

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Capacity Backend / 5 天 |
| Depends on | BE-003、BE-005、BE-007、BE-008 |
| Can parallel with | BE-014（通过冻结的 `SupplyAllocationApi`） |
| Owns | capacity_profile/reservation/check_result、产能计算 |
| Consumes | Calendar/Build/BOM API、`SupplyAllocationApi` |
| Must not change | SupplyAllocation、Planning、Risk 和 UI 聚合 |

**Why/What：** 独立计算跨 Build 的 Need、Available、Reserved、Gap，并在关键输入缺失时明确返回 Unknown。

**Contract：** `check(resourceId, window, buildIds, inputVersion)`；输入含 resource/calendar/yield/downtime/reservation/source/validity；结果含 Need/Available/Reserved/Gap/Status/MissingInputs/InputRefs；Profile 与 Reservation 使用 rowVersion；不得读取 Supply 私表，所需供应数据经 `SupplyAllocationApi` 获取。

**Acceptance：** AC-13/28；缺共享资源、良率、停机或预留任一必要输入时为 Unknown 而非 Ready；并发预留不超容量；输入变化只失效相关 window/build。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-BE015-A | 缺 yield / PM | check | `Unknown` + `YIELD_MISSING` + 对应 input ref |
| S-BE015-B | 两 Build 并发预留同 bucket | reserve | 总预留不超 Available；失败方 409 含剩余量和版本 |

## BE-016 Equipment 六节点与物料依赖

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Equipment Backend / 5 天 |
| Depends on | BE-005、BE-008、BE-010 |
| Can parallel with | BE-014、BE-015 |
| Owns | equipment/stage/business_record/material_link、专用 command |
| Consumes | BOM occurrence、Evidence、AccessControl API |
| Must not change | 完整 EAM、报价 Staging |

**Why/What：** 用受控设备采购/验收节点阻塞或解锁关联工艺。

**Contract：** 方案/下单/到货/安装/参数验收/放行；计划开始/完成、实际、LT、前置、Evidence、Owner；每节点专用动作；双向稳定 link。

**Acceptance：** AC-14/29/45；非法前置/无权拒绝；节点延期发影响事件；不管理维修折旧。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-BE016-A | 参数验收晚于物料门禁 | 完成/重算 | EquipmentDependency 风险关联正确 occurrence |
| S-BE016-B | PM 调采购动作 | command | 403，设备状态/记录不变 |

## BE-017 Risk、人工风险与供应商动作

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Risk Backend / 5 天 |
| Depends on | BE-005、BE-010、BE-013、BE-016 |
| Can parallel with | 无 |
| Owns | risk/manual/action/acceptance/supplier_action、规则/生命周期 |
| Consumes | CalculationResult、Equipment、Evidence、AccessControl API |
| Must not change | 源 Fact/BOM/Equipment |

**Why/What：** 把最新计算和人工事实转为四轴风险、影响链和可审计行动闭环。

**Contract：** 四轴独立；Open/PendingClose/Closed；System/Manual/Supplier/Equipment 来源；Action Done 不关闭；高风险确认；accept 原因/期限/替代方案。

**Acceptance：** AC-10/15/16/43/44；Ready 无 OpenRisk；旧 Run 不关风险；Risk command 不写源事实。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-BE017-A | Open risk，Action Done | complete action | 仍 Open，等待 Fact/Run |
| S-BE017-B | 普通成员上报 High | report | 先待确认；Leader/PM 确认后等级生效并审计 |

## BE-018 Workbench Projection 与 Focus Query

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Query Backend / 5 天 |
| Depends on | BE-005、BE-008、BE-013、BE-015、BE-016、BE-017 |
| Can parallel with | 无；前端使用 BE-002 fixture |
| Owns | Dashboard/BOM/Capacity/Equipment/Risk/Focus projection |
| Consumes | 各业务 Module public query/event、AccessControl |
| Must not change | 业务 owner 状态、前端路由 |

**Why/What：** 给所有页面统一版本、指标、字段投影和对象级定位。

**Contract：** tenant/project/build/version 必选；SQL filter/sort/aggregate；stable cursor；无 N+1；敏感 projection 前置；Focus 返回目标/祖先/历史/关系，不回退第一项；投影可重建。

**Acceptance：** AC-20/21/36；Dashboard/BOM 对账；10k/50k EXPLAIN 达标；无权对象不泄漏名称/数量。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-BE018-A | 深层 occurrence focus | query | 目标+最小祖先链+capability |
| S-BE018-B | 无设备关系 | focus equipment | typed no-relation，不返回任意设备 |

## BE-019 Plan Publication

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Plan Domain Backend / 5 天 |
| Depends on | BE-005、BE-008、BE-013、BE-018 |
| Can parallel with | FE-016（使用发布 fixture） |
| Owns | plan_version/confirmation/diff、五态和发布事务 |
| Consumes | BOM snapshot、CalculationRun、Workbench、AccessControl API |
| Must not change | Engine/Fact/BOM owner 数据 |

**Why/What：** 让 PM 基于固定 Run 和专业确认发布不可变基线。

**Contract：** Forecast→Draft→Pending→Published→Superseded；受影响角色计算；输入/角色/Evidence 变化使确认失效；锁版本头；发布原子写 diff/Audit/Outbox。

**Acceptance：** AC-04/05/06/30；缺/失效确认、Obsolete Run、双 PM 并发均拒绝；旧基线保留。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-BE019-A | 确认齐全 / PM | publish | 新 Published、旧 Superseded、diff/Audit/Event 同事务 |
| S-BE019-B | 两 PM 同 baseVersion | 并发 publish | 一个成功，一个 409；只有一个当前基线 |

## BE-020 Excel Import/Staging

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Import Backend / 5 天 |
| Depends on | BE-004、BE-005、BE-008、BE-010、BE-011、BE-016 |
| Can parallel with | FE-017（使用 import fixture） |
| Owns | import_batch/staging/error、POI Adapter、confirm orchestration |
| Consumes | Evidence、BOM、Fact、Equipment public command |
| Must not change | BOM/Fact/Equipment 私表 |

**Why/What：** 在用户确认前完成结构化预检，并通过正式 Module command 幂等应用。

**Contract：** Active Evidence；streaming；sheet/row/column/code；字段权限；ReadyForConfirmation；8 列设备报价；公式导出转义；同文件/hash/template/target 幂等。

**Acceptance：** AC-02/45；预检不写 owner 表；重复确认不重复事实；错误报告不泄漏无权价格。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-BE020-A | 含关系错误文件 | precheck | Staging+精确错误，事实表无变化 |
| S-BE020-B | Ready batch 重复 confirm | 两次调用 | 第二次返回首次结果，无重复版本 |

## BE-021 安全、性能、恢复与上线包

| 字段 | 内容 |
|---|---|
| DRI / Estimate | Tech Lead + QA/IT / 5 天 |
| Depends on | BE-001～BE-020 |
| Can parallel with | FE-019；联调完成后汇合验收 |
| Owns | production profile、限流/headers、性能/恢复报告、Runbook |
| Consumes | 全部发布候选、fixture、migration、SBOM |
| Must not change | 业务规则以“优化”名义变更 |

**Why/What：** 把各包集成为可安全部署、可观测、可恢复的单应用发布件。

**Contract：** HTTPS/HSTS/CSP/CSRF；Secret fail-fast；Fake/fixture 禁 production；结构化脱敏日志；健康/readiness；10k/50k、3–5 并发；PG+Evidence 异机备份和恢复。

**Acceptance：** P0/P1=0；完整权限拒绝、SCA/SBOM/镜像扫描、性能、migration、Job 故障和季度恢复演练通过；报告带 SHA/fixture/version。

| Scenario | Start / Role | Steps | Expected |
|---|---|---|---|
| S-BE021-A | production 配置启用 FakeFeishu | 启动 | readiness/启动失败，不提供服务 |
| S-BE021-B | 恢复到新主机 | 执行 Runbook | Published/Evidence hash/Calculation/Audit 引用一致 |
