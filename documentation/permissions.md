# RingFlow 权限模型与矩阵

## 1. 权限事实源

飞书负责认证和组织身份；RingFlow PostgreSQL 负责业务授权。

```text
Session identity
∩ active account/tenant
∩ active ProjectMembership
∩ ProjectRoleAssignment
∩ Staff/Leader + professional scope
∩ subject project/build/category/state
∩ field/action/attachment policy
∩ valid TemporaryGrant
= AuthorizationDecision
```

姓名、邮箱、手机号、前端角色下拉、飞书部门或职位文案均不是授权主键。服务端使用 `tenant_key + user_id` 映射内部 UserId，并在每个 command 重新校验对象和状态。

## 2. 角色、职级与 Scope

| 维度 | 值 | 说明 |
|---|---|---|
| 平台角色 | TenantAdmin/SuperAdmin | 管成员、映射、策略和 Grant；不自动拥有项目数据 |
| 项目角色 | ProjectManager | 项目输入、计划草稿、确认协调和发布 |
| 项目角色 | RD | BOM 结构、技术事实、研发 Evidence |
| 项目角色 | Procurement | 供应、价格、产能、设备采购/验收事实 |
| 项目角色 | Viewer/审计范围 | 授权范围内只读 |
| 职级 | Staff | 填写、导入、上传、保存 Draft、提交 |
| 职级 | Leader | 可代填/提交，并审核同专业他人提交 |
| Scope | Project/Build/Profession/Category/Object | 限制角色实际作用范围 |
| 临时授权 | Capability + Scope + Reason + Approval + Expiry | 到期/撤销立即失效并审计 |

角色和职级分离。Leader 不是独立项目角色；Leader 也不能自审或跨专业审核。

## 3. Capability 代码

首版至少包含：

```text
PROJECT_VIEW, PROJECT_PLAN_EDIT,
BOM_VIEW, BOM_EDIT_STRUCTURE, BOM_SUBMIT, BOM_PUBLISH,
PART_CREATE, PART_NUMBER_REQUEST, PART_NUMBER_REVIEW,
FACT_EDIT_RD, FACT_SUBMIT_RD, FACT_REVIEW_RD,
FACT_EDIT_PROCUREMENT, FACT_SUBMIT_PROCUREMENT, FACT_REVIEW_PROCUREMENT,
CAPACITY_VIEW, CAPACITY_EDIT,
EQUIPMENT_VIEW, EQUIPMENT_EDIT, EQUIPMENT_BUSINESS_ACTION,
EXACT_PRICE_VIEW, QUOTE_IMPORT, EXPORT_SENSITIVE,
EVIDENCE_VIEW, EVIDENCE_UPLOAD, EVIDENCE_SUBMIT, EVIDENCE_REVIEW, EVIDENCE_DOWNLOAD,
RISK_VIEW, RISK_MANUAL_REPORT, RISK_ESCALATE, RISK_ACTION_COMPLETE,
RISK_ACCEPT, RISK_CLOSE_CONFIRM,
PLAN_CREATE_DRAFT, PLAN_CONFIRM, PLAN_PUBLISH,
MEMBER_VIEW, MEMBER_MANAGE, TEMPORARY_GRANT_MANAGE, AUDIT_VIEW
```

Capability 名称是稳定契约。新增/变更必须同步 OpenAPI、权限矩阵、前端 presentation、审计和测试。

## 4. 静态角色矩阵

下表表示默认角色模板；最终结果仍受 Membership、Scope、Subject State 和 TemporaryGrant 限制。

| 资源/操作 | PM | RD Staff | RD Leader | Procurement Staff | Procurement Leader | SuperAdmin 无 Membership |
|---|---|---|---|---|---|---|
| 项目 Dashboard/BOM/Risk 查看 | 允许 | 允许 | 允许 | 允许 | 允许 | 拒绝 |
| 项目计划输入 | 编辑 | 只读 | 只读 | 只读 | 只读 | 拒绝 |
| 创建/评估计划草稿 | 允许 | 只读 | 只读 | 只读 | 只读 | 拒绝 |
| 专业计划确认 | 协调/按规则确认 | 提交 | 同专业确认 | 提交 | 同专业确认 | 拒绝 |
| 发布计划基线 | 允许；确认齐全 | 拒绝 | 拒绝 | 拒绝 | 拒绝 | 拒绝 |
| BOM Draft 结构 CRUD | 只读 | 允许 | 允许 | 只读 | 只读 | 拒绝 |
| BOM Published 修改 | 拒绝 | 拒绝 | 拒绝 | 拒绝 | 拒绝 | 拒绝 |
| 料号申请 | 只读 | 允许 | 允许 | 只读 | 只读 | 拒绝 |
| 料号审核 | 拒绝 | 拒绝 | 同专业且非本人 | 拒绝 | 拒绝 | 拒绝 |
| RD 技术事实 | 只读 | 编辑/提交 | 编辑/提交/审核他人 | 只读 | 只读 | 拒绝 |
| 采购/供应事实 | 只读 | 只读 | 只读 | 编辑/提交 | 编辑/提交/审核他人 | 拒绝 |
| 产能 Profile | 只读 | 只读 | 只读 | 编辑/提交 | 编辑/审核 | 拒绝 |
| 设备采购/验收事实 | 只读 | 技术结论只读/按 Scope | 技术审核按 Scope | 编辑/提交 | 编辑/审核 | 拒绝 |
| 精确价格 | 默认隐藏 | 隐藏 | 隐藏 | 允许 | 允许 | 隐藏 |
| 普通项目导出 | 允许 | 允许 | 允许 | 允许 | 允许 | 拒绝 |
| 含精确价格导出 | 拒绝 | 拒绝 | 拒绝 | 允许且审计 | 允许且审计 | 拒绝 |
| RD Evidence 上传/提交 | 只读 | 允许 | 允许 | 只读 | 只读 | 拒绝 |
| RD Evidence 审核 | 拒绝 | 拒绝 | 同专业且非本人 | 拒绝 | 拒绝 | 拒绝 |
| 采购 Evidence 上传/提交 | 只读 | 只读 | 只读 | 允许 | 允许 | 拒绝 |
| 采购 Evidence 审核 | 拒绝 | 拒绝 | 拒绝 | 拒绝 | 同专业且非本人 | 拒绝 |
| 风险查看 | 允许 | 允许 | 允许 | 允许 | 允许 | 拒绝 |
| 人工风险上报 | 允许 | 允许 | 允许 | 允许 | 允许 | 拒绝 |
| 人工高风险确认 | 允许 | 拒绝 | 同专业允许 | 拒绝 | 同专业允许 | 拒绝 |
| Action 完成 | 按 Owner/Scope | 按 Owner/Scope | 按 Owner/Scope | 按 Owner/Scope | 按 Owner/Scope | 拒绝 |
| 风险接受/关闭确认 | 允许，受策略限制 | 拒绝 | 同专业按策略 | 拒绝 | 同专业按策略 | 拒绝 |
| 成员/角色管理 | 默认拒绝 | 拒绝 | 拒绝 | 拒绝 | 拒绝 | 允许 |
| 临时授权管理 | 默认拒绝 | 拒绝 | 拒绝 | 拒绝 | 拒绝 | 允许；不能自扩项目权 |
| 授权审计 | 按审计角色 | 自己/业务范围 | 业务范围 | 自己/业务范围 | 业务范围 | 平台授权范围 |

同一账号可同时拥有平台角色和项目角色；每类能力仍分别判定。平台管理页面不得用 SuperAdmin 身份自动加载项目或报价数据。

## 5. 字段级投影

| 字段组 | PM | RD | Procurement | 无项目关系 Admin |
|---|---|---|---|---|
| BOM 结构/物料规格 | READ | EDIT on Draft by Scope | READ | HIDDEN |
| 研发事实 | READ | EDIT/REVIEW by Grade/Scope | READ | HIDDEN |
| 供应/产能/设备采购事实 | READ | READ | EDIT/REVIEW by Grade/Scope | HIDDEN |
| 精确单价/总价/报价附件 | HIDDEN 或临时授权 | HIDDEN 或临时授权 | READ/EDIT by Scope | HIDDEN |
| 预算区间/状态 | READ | 按产品策略 READ | READ | HIDDEN |
| Evidence 元数据 | READ by subject | READ/EDIT by Scope | READ/EDIT by Scope | HIDDEN |
| 敏感附件下载 | 独立授权 | 独立授权 | 独立授权 | HIDDEN |
| Audit | 业务范围 | 业务范围 | 业务范围 | 平台授权范围 |

后端使用不同 SQL/mapper projection 选择字段；禁止读取精确价格后在 JSON 序列化或前端置空。`MASKED` 只用于产品明确要求展示区间/摘要的字段，不用于掩盖本应完全缺失的数据。

## 6. 动态约束

即使角色模板允许，也必须检查：

- Account/Tenant/Membership 是否 active 且在有效期；
- Subject 是否属于 actor 可访问的 tenant/project/build；
- BOM/Plan 是否为可变 Draft；
- Fact/Evidence 是否属于相同专业和对象版本；
- Reviewer 是否 Leader、同专业、非提交人；
- 发布确认是否齐全且未因输入变化失效；
- TemporaryGrant 是否在 Scope 内、已审批、未到期/撤销；
- permissionVersion、rowVersion 和 baseVersion 是否仍有效；
- 价格、导出、下载、Grant、发布是否需要额外审计/限流/二次确认。

## 7. 数据库与行级隔离

一期默认不依赖 PostgreSQL Row-Level Security 作为唯一业务授权层。应用层必须在所有 Query/Command 显式加入 tenant/project/subject scope，并由 AccessControl 统一决策。

| 数据类别 | 隔离方式 |
|---|---|
| 业务表 | `tenant_id` + `project_id` 条件、外键和对象级 Policy |
| Identity/Grant | tenant scope + 管理 capability |
| Workbench Projection | 按授权选择 projection 和字段；不可直接暴露全量表 |
| Audit | append-only；独立查询授权 |
| Evidence 二进制 | 应用授权 + 受控 Storage key；存储不公开 |
| Migration | 独立 DB 账号；应用账号无 DDL |
| Backup | 运维账号；不等同业务查看权 |

是否增加 PostgreSQL RLS 作为纵深防御应在 Sprint 0 形成 ADR，并评估 jOOQ、后台 Job、migration 和恢复路径。无论是否启用 RLS，都不能移除应用对象级授权。

## 8. 临时授权与 Break-glass

临时授权必须包含 capability、project/object scope、原因、审批依据、approvedBy、effectiveFrom、expiresAt 和状态。精确价格、敏感下载、代理审核等高敏授权禁止无期限。

到期/撤销时：

1. 权限版本递增；
2. 高风险请求立即拒绝旧权限；
3. 前端 capability/cache 失效；
4. 下载票据和会话按策略撤销；
5. 产生不可变审计。

Break-glass 只用于明确的紧急只读/修复场景，必须时限、理由、批准、全量审计和事后复核，不能作为日常管理员便利入口。

## 9. 必测拒绝路径

- 项目外用户直接访问已知对象 ID；
- SuperAdmin 无 Membership 查询项目、价格、附件；
- 前端伪造 role/userId/Leader；
- RD/PM 通过页面、API、导出、附件读取精确价格；
- Staff 审核、Leader 自审或跨专业审核；
- 非 owner 修改专业事实；
- 修改 Published BOM/Plan；
- 过期/撤销 Grant 和旧 permissionVersion；
- 未扫描或已撤销 Evidence 下载；
- 导入绕过字段权限；
- 通过全局搜索、错误信息、日志或 URL 泄漏无权对象。
