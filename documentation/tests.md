# RingFlow 测试覆盖地图

本文区分“仓库今天已有的证据”“建议实现的测试”和“尚无任何验证的缺口”。不得把规划中的测试写成已通过。

可直接分派的包内 mandatory scenarios 位于 [前端工作包](work-packages/frontend-work-packages.md) 和 [后端工作包](work-packages/backend-work-packages.md)；需要多名 Owner 共同签收的逐步场景位于 [跨包验收场景](work-packages/acceptance-scenarios.md)。本文件只维护覆盖地图和发布门禁，不替代场景步骤。

## 1. Existing coverage

当前仓库没有正式前端/后端工程、测试目录、测试运行器、CI 配置、OpenAPI、migration 或机器可复现的测试报告，因此：

| Use case | Rule pinned | Evidence source | Status | CI required |
|---|---|---|---|---|
| Demo v15 交互展示 | 展示既定页面和部分状态变化 | `RingFlow_Project_Risk_Demo_v15.html` | existing manual artifact；不是生产测试 | 否 |
| Demo v15 JavaScript 语法 | 内嵌脚本可被 Node parser 解析 | 本次工作区执行过临时 `node --check`；无提交脚本/报告 | existing ad-hoc；不可作为仓库门禁 | 否 |
| 能力回归数字 | 文档声称 45/45、100/100、38/38、22/22 | capability parity Markdown | none：缺测试代码、命令、fixture 和报告 | 否 |
| 旧版评审问题 | 记录 v6/v1.0/v1.2 的 P0/P1/P2 | `review_sources/RingFlow_review_evidence.json` | existing review evidence；不是 v15 验证 | 否 |

结论：当前自动化覆盖为 0。Sprint 0 首要工作是建立可运行测试基线，而不是继承文档中的“已通过”结论。

## 2. Proposed tests

### 2.1 跨端主链路

| Use case | Rule | Expected behavior / negative case | Evidence source | Test type | Status | CI gate |
|---|---|---|---|---|---|---|
| 飞书登录 | user_id 是稳定身份；token 不进浏览器 | 正常登录建立 opaque session；错误 state/缺 user_id/停用用户拒绝 | PRD AC-38；flows F-01 | integration + guarded live | proposed | main/release |
| Session 失效 | 权限变化立即影响高风险操作 | Role/Grant/离职后旧 session 被拒绝，前端重新加载 capability | permissions §6/8 | integration + E2E | proposed | main |
| SuperAdmin 隔离 | 管理权不等于项目权 | 无 Membership 不返回项目导航、搜索、价格和对象摘要 | PRD AC-32 | API contract + E2E | proposed | main |
| BOM occurrence | 同料号不同位置不合并 | 不同 occurrence/Build 产生不同 PlanUnit；aggregate 只能下钻 | PRD AC-01 | domain + DB + E2E | proposed | main |
| BOM Draft CRUD | Published 不可修改 | RD Draft 可增改删；Proc/PM/Published command 返回 403/409 | AC-25/37 | Module + E2E | proposed | main |
| 并发编辑 | 不静默覆盖 | 两人基于相同 baseVersion，第二次返回 409 + recoveryAction | backend spec §6.3 | DB integration + E2E | proposed | main |
| 料号申请 | 规则和审核可追溯 | 重复/非法规则拒绝；Staff 不可审核；Leader 不自审 | AC-42 | domain + Module + E2E | proposed | main |
| 分类模板 | 电子/结构/包装不同 | 包装无电子认证链；N/A 有原因；模板变化不覆盖其他类型 | AC-03/41 | Engine + UI contract | proposed | main |
| 计划确定性 | 相同输入可复现 | 相同快照 hash 输出相同；系统时间/DB 不影响结果 | AC-07/08 | pure unit/property | proposed | PR |
| 缺失输入 | 缺数据不显示 Green | Incomplete/Stale/Conflict → 非 Green 并返回补数解释 | AC-09/10 | pure domain + UI | proposed | PR/main |
| 局部重算 | 不漏算/不覆盖基线 | Fact 变化只影响依赖 PlanUnit；不能安全判断时扩大范围 | AC-08/27 | integration | proposed | main |
| 旧 Run | 新输入优先 | 旧 Run 完成标记 Obsolete，不更新当前投影 | backend spec §7.6 | concurrency integration | proposed | main |
| 完成审核 | Submitted 不等于完成 | Submitted 停止执行超期但不计齐套；Leader 通过才解锁 | AC-39/40 | domain + Module + E2E | proposed | main |
| 自审/跨专业 | 职责分离 | Staff、本人 Leader、跨专业 Leader 均返回稳定拒绝码 | permissions §6 | policy + API + E2E | proposed | PR/main |
| SupplyAllocation | 不重复覆盖 | 并发分配不能超量；释放后才可复用 | AC-11 | DB concurrency/property | proposed | main |
| Capacity Unknown | 缺共享资源数据不能满足 | 数据缺失返回 Unknown；前端展示原因 | AC-13 | domain + contract | proposed | PR |
| Equipment 六节点 | 专用业务动作 | 每阶段记录计划/实际/Evidence；无权和非法前置拒绝 | AC-14/29/45 | Module + E2E | proposed | main |
| Risk 四轴 | 四个维度独立 | InProgress 可 Green；Incomplete 不 Green；状态文案一致 | AC-10/15 | domain + UI component | proposed | PR |
| Action Done | 不直接关闭风险 | 完成 Action 后仍 Open，直到新事实/Run 解除规则 | AC-16 | Module + E2E | proposed | main |
| 人工风险 | 高风险需确认 | 任一成员可上报；Staff 不能单独确认高风险；全审计 | AC-43 | policy + Module + E2E | proposed | main |
| 风险双轨 | 内部与供应商动作分离 | 两轨独立保存计划/承诺/实际/Evidence，不混写 | AC-44 | contract + E2E | proposed | main |
| Evidence upload | Active 前必须扫描 | MIME/hash/恶意/压缩炸弹拒绝；重复 callback 幂等 | AC-19 | adapter + security integration | proposed | main/release |
| Evidence review | 文件版本和审核分离 | 非 Active 不可提交；本人/跨专业审核拒绝；退回留历史 | AC-39/40 | Module + E2E | proposed | main |
| Evidence download | 每次重新授权 | 过期 Grant/票据/撤销版本拒绝且审计；无真实路径泄漏 | AC-17/19 | API security + E2E | proposed | release |
| 精确价格 | 响应中不存在 | PM/RD/Admin 无 Membership 的 API、导出、附件均无精确值 | AC-17/34 | schema/DB projection/E2E | proposed | main/release |
| Plan 发布 | 确认齐全且版本固定 | 缺确认、失效确认、Obsolete Run、并发发布拒绝 | AC-04/05/06/30 | domain + concurrency + E2E | proposed | main |
| Import precheck | 预检不写事实表 | 格式/关系/权限错误结构化；确认前 owner 表不变 | AC-02 | DB integration + E2E | proposed | main |
| Import idempotency | 重复文件/确认不重复事实 | 同 key 返回首次结果；语义不同 key 冲突 | AC-02 | integration | proposed | main |
| Dashboard 对账 | 同一事实口径 | 与 BOM 相同上下文的分子/分母/风险数量一致 | AC-20 | API contract + E2E | proposed | main |
| URL/focus | 对象级上下文可恢复 | 刷新/分享/前后退恢复；无关系不回退第一项；无权不泄漏 | AC-21/36 | Route unit + API + E2E | proposed | main |
| 10k/50k BOM | 性能目标真实 | 服务端筛选/focus 达标；前端虚拟滚动无持续长任务 | AC 非功能 | performance | proposed | release |
| 390 px/键盘 | 关键任务可完成 | 摘要、Risk、Evidence、简单审核无需超宽表；焦点正确 | AC-22/23 | Playwright + axe/manual | proposed | main/release |
| Job 恢复 | 崩溃不丢/不重复副作用 | lease 到期重领、幂等、Dead 告警、kill switch | cron.md | integration/chaos | proposed | release |
| Migration | 可升级和恢复 | empty→latest、previous→latest；失败不破坏已发布数据 | backend spec §8 | Testcontainers + restore drill | proposed | main/release |
| 备份恢复 | 备份可用 | PG + Evidence 恢复后版本/hash/引用一致 | architecture §恢复 | guarded live/manual drill | proposed | release |

### 2.2 前端组件与契约

| Area | Positive | Negative/edge | Tool | Gate |
|---|---|---|---|---|
| RouteContext | 所有正式来源/目标生成稳定 URL | 旧参数、非法 enum、Removed、无关系、无权 | Vitest | PR |
| CapabilityGate | Allowed/ReadOnly 正确 | Hidden/Disabled/reason/version change | Vitest/RTL | PR |
| DataGrid | 树、cursor、selection、focus | 空、错误、刷新失效、虚拟焦点卸载 | RTL/Playwright | main |
| EvidenceWorkspace | 上传/扫描/审核/下载 | 票据过期、Rejected、网络中断、自审 | RTL/MSW/E2E | main |
| ProblemDetails | 401/403/409/422/429/5xx | 未知 code、缺 field mapping | Vitest/RTL | PR |
| Design System | 四轴、审核、Unknown 状态 | 图标失败、仅颜色、长中文 | Storybook/visual/axe | main |
| Bundle | route split 和预算 | 依赖体积回归、首包引入 Excel | build analyzer | main |

### 2.3 后端 Module 与基础设施

| Area | Required proof | Tool | Gate |
|---|---|---|---|
| Module boundary | 无环、只访问 api、Planning Engine 纯度 | Modulith + ArchUnit | PR |
| Database | 真实 migration、约束、索引和 owner 写边界 | Testcontainers + jOOQ | PR/main |
| AccessControl | 角色×职级×Scope×状态×Grant 的允许/拒绝 | JUnit parameterized/property | PR |
| Transactions | state+audit+outbox 原子；外部调用不在事务 | Module integration | main |
| Outbox/Job | 幂等、lease、retry、Dead、correlation | integration/chaos | release |
| OpenAPI | request/response/enum/error、breaking change | schema + generated client drift | PR |
| Security | OAuth/CSRF/session、upload、SQL/Excel、PII logging | integration + SAST/DAST/manual | release |
| Observability | correlation 贯穿 HTTP→Audit→Outbox→Job | integration | main |

## 3. Gaps

### P0 — 穿越后会暴露敏感数据或破坏正式事实

1. 当前没有可执行 AccessControl 矩阵，精确价格、附件、Admin 隔离均未验证；
2. 当前没有 Published 不可变、Plan 发布确认和并发冲突测试；
3. 当前没有 Evidence 扫描、下载授权、路径/压缩/MIME 安全测试；
4. 当前没有飞书 OAuth、user_id、停用和 session revoke 证据；
5. 当前没有 migration、备份恢复或生产 profile 防 Fake Adapter 证据。

### P1 — 穿越后会造成计划/风险错误或无法恢复

1. Planning Engine 尚无代码、确定性/property test；
2. 10k/50k BOM 查询和前端虚拟化尚无真实 fixture 报告；
3. Calculation Job、Outbox、lease、Obsolete 和故障重领未实现；
4. SupplyAllocation、Capacity Unknown、设备依赖和风险关闭未验证；
5. Import Staging、幂等和预检不写正式表未验证；
6. Dashboard/BOM 指标统一投影未验证。

### P2 — 穿越后会影响可用性、维护和审计效率

1. URL/focus、390 px、键盘、焦点和 axe 无测试；
2. Demo v15 能力没有可执行 traceability 清单；
3. Bundle、浏览器、视觉、日志脱敏和 correlation 无门禁；
4. 文档中的历史回归数字没有机器可复现来源。

## 4. 证据保存规则

每个 CI/发布证据至少保存：git SHA、OpenAPI version、DB migration version、fixture version、Engine/Rule/Calendar version、身份 fixture、命令、测试结果和适用的 trace/screenshot/report。

只有仓库中可运行或 CI 中可追溯的证据可以从 `proposed/none` 改为 `existing`。人工 UAT 和恢复演练需记录执行人、环境、输入版本、结论和缺陷链接。
