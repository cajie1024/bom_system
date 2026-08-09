# RingFlow 关键业务与信任边界流程

本文只记录涉及授权、数据完整性、外部副作用、隐私、安全或恢复的承重流程。普通筛选、页签和纯展示交互不在此重复。

## F-01 飞书登录、会话和权限加载

| 项目 | 内容 |
|---|---|
| Actor | 企业成员 |
| 前置 | 飞书自建应用可用；用户位于允许范围 |
| 成功结果 | 建立 opaque Session，返回可访问项目和 permissionVersion |
| 主要拒绝 | state/PKCE 错误、缺 user_id、用户停用、租户停用、无项目关系 |

流程：

1. Browser 请求同源 `/oauth/feishu/start`，服务端生成 state、PKCE 和受控 returnTo。
2. Browser 跨信任边界进入飞书授权页。
3. 飞书 callback 返回 code/state；服务端先校验 state/redirect，再服务端换 token。
4. Feishu Adapter 获取 tenant、open_id、user_id、状态和允许的组织字段；token 不返回浏览器。
5. Identity Module 使用 `tenant_key + user_id` 解析/更新企业成员，读取 Account、Membership、Role、Grade、Scope、Grant 和 permissionVersion。
6. 若允许登录，Session Store 创建新 session 并轮换 ID；Browser 只获得 HttpOnly/Secure/SameSite Cookie。
7. SPA 请求 `/api/session/context`，再按 URL 加载项目和对象级 capability。
8. 用户停用、离职、Membership/Role/Grant 变化时递增 session/permission version；后续请求刷新或拒绝。

信任边界与授权点：

- Browser 提交的 user/role 不可信；
- 飞书只证明身份和组织事实，不授予 RingFlow 项目权限；
- 项目查询前必须校验 active Membership；
- SuperAdmin 无 Membership 时不得加载项目导航、搜索或业务投影；
- 失败不得泄漏项目名、价格或附件。

副作用：Identity upsert、Session 创建/撤销、登录审计、可选登录通知。

## F-02 BOM 草稿编辑、校验与发布

| 项目 | 内容 |
|---|---|
| Actor | 研发 Staff/Leader；发布方按产品规则 |
| 前置 | 活跃项目成员；目标是 Draft；具备 BOM 结构 capability |
| 成功结果 | 新 Draft 版本/occurrence 状态落库；Published 历史保持不可变 |
| 主要拒绝 | 无权、Published 编辑、父节点缺失、重复/非法料号、baseVersion 冲突 |

流程：

1. SPA 使用 route 中 project/build/bomVersion/focus 加载 BOM Projection；服务端先按 tenant/project/object 授权并裁剪字段。
2. 用户编辑 occurrence，前端只做格式校验，提交 command + baseVersion/If-Match。
3. HTTP Adapter 解析 ActorContext，再由 BOM Policy 校验研发角色、专业范围、Draft 状态和字段权限。
4. BOM Aggregate 校验父子关系、path、quantity、part/part-number、重复关系和不可变规则。
5. 同一事务写 owner 表、Audit 和 `BomDraftChanged` Outbox；冲突返回 409 和恢复动作。
6. 新 occurrence 创建 Incomplete 的流程/LT/产能占位；删除只影响当前 Draft，不删除历史引用。
7. 校验/提交/发布使用显式 command。发布前固定版本、差异、审批/确认和外部权威版本。
8. 发布事务冻结新版本、取代旧版本、保存差异并触发重算/投影刷新。

授权点：查询投影、每个 occurrence command、料号申请/审核、Draft 提交、发布、导出均分别授权。只在前端禁用按钮不构成控制。

副作用：BOM/PartNumber 版本、审计、Outbox、Calculation Job、Workbench Projection 更新。

## F-03 专业事实提交、Leader 审核与重算

| 项目 | 内容 |
|---|---|
| Actor | 研发/采购 Staff 与同专业 Leader |
| 前置 | 有效项目角色和专业范围；目标 Fact/Task 可编辑 |
| 成功结果 | ApprovedComplete FactVersion 成为计划输入并触发局部重算 |
| 主要拒绝 | 跨专业、Staff 审核、自审、Evidence 非 Active、对象版本变化 |

流程：

1. Staff 保存 Draft FactVersion；服务端校验字段 owner、单位、来源、有效期和对象版本。
2. Staff 提交 CompletionSubmission，固定 FactVersion 和 EvidenceVersion。
3. 状态迁移为 SubmittedForReview；执行超期升级停止，但尚不计入齐套。
4. Leader 加载提交详情；服务端再次校验同专业、Leader、非提交人、Membership、permissionVersion 和 Evidence Active。
5. 通过后迁移为 ApprovedComplete；退回则记录原因并回到可修订状态。
6. 同事务写 Audit 和 `ProfessionalFactApproved` Outbox。
7. Calculation Orchestration 解析受影响 PlanUnit，创建不可变快照并入队。
8. Planning Engine 计算，Risk Module 根据最新结果重评；Workbench Projection 更新。

信任边界：Browser 显示的 Leader/Owner 不可信；Evidence 安全状态和 reviewer 资格必须服务端读取。对象/文件在提交后变化会使审核依据失效。

## F-04 Evidence 上传、扫描、提交、审核和下载

| 项目 | 内容 |
|---|---|
| Actor | 有上传权的成员、同专业 Leader、授权查看者 |
| 前置 | SubjectRef 可访问；文件策略和容量允许 |
| 成功结果 | Active EvidenceVersion 与业务对象关联，并可进入业务审核 |
| 主要拒绝 | 无对象权、类型/大小/MIME/hash 失败、恶意文件、自审、下载无权 |

流程：

1. SPA 请求 UploadTicket，提交 SubjectRef、业务元数据、文件基础信息和 checksum；服务端执行对象/附件授权。
2. Evidence Module 创建 Requested 记录和 quarantine 随机键；原文件名不作为存储路径。
3. Browser/应用上传至 quarantine。上传位置不能绕过授权直接成为公开 URL。
4. activate command 校验 ticket、对象大小、真实 MIME/魔数、checksum、压缩限制并创建扫描 Job。
5. Scanner Adapter 跨边界处理对象。Clean 才 promote 并创建 Active EvidenceVersion；Rejected 保留安全状态和审计。
6. 业务提交固定 EvidenceVersion；同专业 Leader 审核，提交人不得自审。
7. 下载先请求短时 DownloadGrant，服务端重新检查当前 subject、field/attachment policy 和 grant validity，并记录下载审计。
8. revoke 创建新状态，不覆盖/删除历史版本。

副作用：存储对象、Evidence/Version/Link、扫描 Job、Audit、审批引用、齐套/风险重算。

故障恢复：票据过期重新申请；重复 activate/scan callback 幂等；Scanner 超时重试但保持不可 Active；存储与 DB 不一致进入管理员对账。

## F-05 CalculationRun 与风险闭环

| 项目 | 内容 |
|---|---|
| Actor | 业务 command 触发或授权用户显式重算 |
| 前置 | 有效 Project/Build/BOM，输入版本可收集 |
| 成功结果 | 不可变 CalculationResult、四轴风险和统一工作台投影 |
| 主要拒绝/失败 | 无权、输入版本冲突、循环依赖、Job 失败、Run Obsolete |

流程：

1. BOM/Fact/Capacity/Equipment 事务提交 Outbox；事件只携带 subject/version 和无敏感摘要。
2. Orchestration 根据依赖索引确定局部/全量范围，计算 input hash 和 idempotency key。
3. 创建 CalculationRun + Job；HTTP 立即返回 Run ID、输入版本和排队状态。
4. Worker 通过 `SKIP LOCKED` 领取并续租，收集已批准、有效的版本化快照。
5. Planning Engine 只对快照执行确定性计算，不访问 DB、系统时间或外部服务。
6. Orchestration 保存不可变结果。若已有新输入，该 Run 标记 Obsolete，不更新当前投影。
7. Risk Module 生成 RiskLevel、Readiness、Execution、Completeness 和解释/影响链。
8. Workbench Projection 刷新；SPA 轮询/订阅 Job 并精确失效 Query。

风险关闭：

1. Action Done 只记录行动完成；
2. Owner 必须更新真实 Fact/Evidence；
3. 新 Run 重算；
4. 只有最新结果不再触发规则时，Risk 才 Closed/PendingCloseConfirmation；
5. 仍异常则保持 Open 并更新解释。

## F-06 计划确认与 Published Baseline

| 项目 | 内容 |
|---|---|
| Actor | PM 发起/发布；受影响专业角色确认 |
| 前置 | 固定 CalculationRun、BOM/Plan 输入版本和差异 |
| 成功结果 | 新 PublishedBaseline，不可变；旧基线 Superseded |
| 主要拒绝 | 缺确认、确认失效、无权、Run Obsolete、并发发布 |

流程：

1. PM 从最新可用 Run 创建 ProposedDraft，固定输入 refs 和差异。
2. 服务端计算受影响角色，创建 ConfirmationRequest。
3. 各专业确认 command 校验 Membership、专业、对象范围、当前版本和职责分离。
4. 任一相关输入、角色或 Evidence 变化使相应确认失效。
5. PM 发布时重新授权并锁定版本头，验证所有必需确认、Run 和 baseVersion。
6. 单事务创建 PublishedBaseline、Supersede 旧基线、保存 diff/Audit/Outbox。
7. 事务后刷新投影和发送飞书通知；远程失败不回滚已发布事实，而由 Outbox 重试。

## F-07 Excel 导入预检与应用

| 项目 | 内容 |
|---|---|
| Actor | 有对应专业导入权的成员 |
| 前置 | 上传文件已成为 Active Evidence；模板版本受支持 |
| 成功结果 | 预检后显式确认，创建版本化 Draft/Fact，而非直接覆盖正式数据 |
| 主要拒绝 | 模板不支持、字段无权、公式/类型错误、重复、关系缺失、幂等冲突 |

流程：

1. 创建 ImportBatch，绑定 EvidenceVersion、类型、模板版本、项目/Build 和 actor。
2. Import Job 使用 POI 流式读取到 Staging，保留 sheet/row/column 和原始值；不写事实 owner 表。
3. 校验字段、类型、枚举、单位、日期、关系、重复、公式注入和角色字段权限。
4. 返回 ReadyForConfirmation 或结构化错误；用户可下载经过转义的错误报告。
5. 用户确认后，Import Module 调用 BOM/Facts/Equipment 公开 command，不能直写其表。
6. 应用使用 Idempotency-Key；结果返回创建版本、跳过/失败行和对账摘要。
7. 写 Audit/Outbox，并按影响范围触发重算。

设备报价严格使用源 8 列 Staging；设备计划节点和验收字段不进入报价行。

## F-08 权限变更、临时授权与停用

| 项目 | 内容 |
|---|---|
| Actor | 有 Member/Grant 管理 capability 的管理员 |
| 前置 | 目标成员和项目可管理；操作人不是通过前端自称管理员 |
| 成功结果 | 新权限版本立即生效，旧会话按策略失效，变更可审计 |
| 主要拒绝 | 最后管理员、越出管理范围、缺原因/审批/到期、自授高敏权限 |

流程：

1. 管理页面读取飞书身份只读信息、本地 Membership/Role/Grade/Scope/Grant 和 capability。
2. command 明确表达 AddMember、AssignRole、ChangeGrade、GrantTemporaryCapability、Revoke、Disable。
3. 服务端校验操作者管理范围、目标项目、敏感 capability、审批依据、原因和有效期。
4. 阻止停用/撤销最后一名有效平台管理员；平台管理员不能借管理权自动获得项目/价格权。
5. 单事务写权限状态、Audit、PermissionChanged Outbox 并递增 permission/session version。
6. 高风险请求在下一次服务端校验时拒绝旧会话；SPA 重新加载 capability，保护未保存表单。
7. 飞书离职同步走同一 Identity command 语义，不静默覆盖人工项目角色。
