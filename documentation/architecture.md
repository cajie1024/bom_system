# RingFlow 可交付架构总览

## 当前状态

RingFlow 当前完成了 PRD、可执行 Demo 和前后端架构设计，尚未创建正式 React/Spring Boot 工程、OpenAPI、migration 或自动化测试。本目录记录的是开发准备阶段的 intended state，用于后续代码审查、验收和安全/性能审计。

本轮采用的六份基线为：PRD v1.5、Demo v15、技术架构决策 v0.1、开发方案总设计 v1.1、前端架构 v1.0、后端架构 v1.0。技术架构决策 v0.1 是选型来源；具体工程执行以总设计 v1.1 及前后端子设计为准。

## 产品概览

RingFlow 是硬件研发与试产项目的 BOM 计划和风险编排层。系统围绕 Project、Build、BOM occurrence、供应路线和专业流程形成：

```text
版本化事实/承诺
→ 计划输入快照
→ 逐 occurrence 倒排与齐套/产能计算
→ 风险四轴与影响链
→ 行动、Evidence 和专业审核
→ 项目计划确认与 Published Baseline
```

RingFlow 不替代 PLM、ERP、SRM、QMS、EAM、MES、正式订单和财务系统。外部事实必须保存 source、external ID、版本、时间和确认人。

## 技术形态

```mermaid
flowchart LR
    U["Browser · React SPA"] -->|"HTTPS + Session + CSRF"| G["Gateway / Nginx"]
    G --> A["ringflow-app · Spring Boot"]
    A --> M["Modular Monolith"]
    M --> P[("PostgreSQL")]
    M --> E["Controlled Evidence Storage"]
    M --> F["Feishu OAuth / Directory"]
    M --> J["Persistent Jobs + Outbox"]
    J --> M
    P --> B["Off-host Backup"]
    E --> B
```

生产使用一个应用部署单元；源码仍保持前后端、Planning Engine 和业务 Module 边界。后台任务与 HTTP 使用不同线程池和连接配额。

## 核心架构判断

- React SPA，不使用 SSR；
- Java/Spring Boot 模块化单体，不拆微服务；
- PostgreSQL 是唯一业务数据库；
- OpenAPI 是 HTTP 契约唯一事实源；
- Planning Engine 是无 I/O、无系统时间的纯计算深 Module；
- Workbench Query 是投影，不是业务事实；
- Session、对象/字段/动作/附件/导出授权全部在服务端执行；
- Published BOM/Plan、CalculationRun、EvidenceVersion 和 Audit 不可原地覆盖；
- 文件必须经过 quarantine、校验、扫描和授权后才能成为 Active Evidence；
- 外部调用通过 Adapter，并在本地事务提交后由 Outbox/Job 执行。

## 信任边界

| 边界 | 不可信输入 | 服务端硬控制 | 失败结果 |
|---|---|---|---|
| Browser → API | URL、角色声明、字段、版本、文件元数据 | Session、CSRF、OpenAPI 校验、对象授权、版本/状态校验 | 401/403/409/422 |
| API → PostgreSQL | command/query | bind 参数、tenant/project scope、约束、事务、rowVersion | 回滚 + Problem Details |
| API → Feishu | OAuth code、目录数据 | state/PKCE、redirect allowlist、server token、身份映射 | 登录/同步失败，不扩大权限 |
| API → Evidence Storage | 文件名、类型、对象键 | 随机 key、quarantine、MIME/magic/hash/size | Rejected/Failed |
| Storage → Scanner | 上传对象 | 扫描 Adapter、超时、幂等回调 | 不进入 Active |
| Job/Outbox → App | 事件、租约、重试 | event/job ID 幂等、lease、attempt limit | Retry/Dead + 告警 |
| RingFlow → 外部系统 | 外部 ID/版本 | Adapter、限流、幂等、对账 | 本地意图保留，异步恢复 |

## 身份与授权链

```text
Feishu OAuth confirms identity
→ RingFlow maps tenant_key + user_id
→ active account and tenant
→ active ProjectMembership
→ ProjectRoleAssignment + Staff/Leader + professional scope
→ object state and field/action policy
→ valid TemporaryGrant
→ AuthorizationDecision + field projection + reason
```

飞书组织关系只用于身份和同步建议，不自动产生项目角色。平台管理员不自动获得项目、精确价格或专业审核权限。

## 数据和状态原则

- PlanUnit = Project + BOM Version + Build + occurrence + supply/substitute route；
- Forecast、Draft、Pending、Published、Superseded 分离；
- RiskLevel、ReadinessState、ExecutionStatus、DataCompleteness 分离；
- SubmittedForReview 不等于 ApprovedComplete；
- Action Done 不等于 Risk Closed；
- Incomplete/Stale/Conflicted 不得显示 Green；
- 相同输入、规则、模板、日历和 Engine 版本必须可复现；
- 历史版本、审批、证据和审计不因当前删除而物理消失。

## 关键假设与风险

| 项目 | 当前假设/风险 | 关闭方式 |
|---|---|---|
| 正式代码 | 当前不存在 | Sprint 0 建仓并建立 CI |
| 技术版本 | Java 25、Node 24、PG 18 需企业认证 | Gate A ADR/镜像验证 |
| 大 BOM | 10k 常态、50k 验证，尚无真实报告 | 真实 fixture Spike |
| 自动化证据 | 仓库只有文档声明，没有测试代码/报告 | 建立测试目录和 CI 证据 |
| 飞书权限 | user_id、状态和必要职级授权待确认 | 测试应用端到端 Spike |
| Evidence | 对象存储/本地存储和扫描服务待选 | Adapter Spike + 威胁模型 |
| 外部数据 | PLM/ERP 品牌、ID 和版本口径待确认 | 一期先版本化导入 |
| 范围 | 46 条 PRD AC、60 条交互矩阵，交付面较大 | 端到端切片和每 Sprint 验收 |

## 条件文档判断

- 系统有后台和定时任务，因此提供 `cron.md`；
- 一期不发送 Email，不创建 `emails.md`；通知优先走飞书 Adapter；
- 系统无公开/indexable route，不创建 `seo.md`；
- 一期不嵌入 LLM/Agent/Tool-calling 自动化，不创建 `automation.md`。

## Related Documents

- [前后端一体化落地计划](implementation-plan.md)
- [前端落地 Spec](frontend-implementation-spec.md)
- [后端落地 Spec](backend-implementation-spec.md)
- [工作包分派规则](work-packages/assignment-rules.md)
- [总骨架工作包](work-packages/foundation-work-packages.md)
- [前端独立工作包](work-packages/frontend-work-packages.md)
- [后端独立工作包](work-packages/backend-work-packages.md)
- [跨包交付矩阵](work-packages/integration-handoffs.md)
- [跨包验收场景](work-packages/acceptance-scenarios.md)
- [关键业务与信任边界流程](flows.md)
- [权限模型与矩阵](permissions.md)
- [变量与密钥](variables.md)
- [测试覆盖地图](tests.md)
- [后台与定时任务](cron.md)

上位产品和架构基线位于仓库 `docs/` 及根目录 Demo v15。若实现与本目录冲突，应先确认是否为上位产品决策变更，再同步 Spec、OpenAPI、测试和代码。
