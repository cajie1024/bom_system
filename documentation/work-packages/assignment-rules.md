# RingFlow 工作包分派规则

## 1. 使用方式

`foundation-work-packages.md`、`frontend-work-packages.md` 和 `backend-work-packages.md` 中每个 `RF-*`/`FE-*`/`BE-*` 是一个独立估算、独立认领、独立验收的工作包。一个工作包只能有一个 DRI；可有 Reviewer，但不能有两个共同 Owner。

现有前后端 Implementation Spec 是架构约束和索引，不得直接整体分派给某个人。

## 2. 工作包完成所需字段

每个包必须明确：

| 字段 | 含义 |
|---|---|
| DRI profile | 需要的主要技能和唯一责任人类型 |
| Estimate | 1–5 个理想开发日；超过必须继续拆分 |
| Depends on | 必须完成并冻结的输入包 |
| Can parallel with | 可安全并行的包 |
| Owns | 该包唯一可定义的代码、schema、状态或文档 |
| Consumes | 只能读取、不能重新定义的外部契约 |
| Must not change | 明确禁止越界修改的内容 |
| Why / What | WWA 的战略原因与可交付增量 |
| Technical contract | 输入、输出、状态、错误、观测和文件边界 |
| Acceptance | 用户/系统可观察结果 |
| Test scenarios | 起始条件、角色、步骤和期望结果 |
| Evidence | PR 合并时必须附带的机器证据 |

任何字段缺失，该包状态为 `Not Ready`。

## 3. 单一事实源与 Owner

| 契约/语义 | 唯一 Owner | 消费方不得做什么 |
|---|---|---|
| 产品规则、AC、范围 | 产品负责人 / PRD | 开发不得静默删减或改语义 |
| 根仓、集成、单部署和晋级 | 对应 RF 工作包 | 前后端不得另建独立生产部署链 |
| HTTP schema、wire enum、Problem Details | BE-002 | 前端不得手写平行 DTO/enum |
| Domain 状态迁移 | 对应后端业务包 | Controller/前端不得 setStatus 或推导迁移 |
| 权限 Policy/field projection | BE-005 | 前端只做 presentation，不根据 role 计算 |
| Route/query 参数和返回上下文 | FE-004 | 其他前端包不得手拼 URL |
| Focus Projection 数据语义 | BE-018 | 前端不得回退第一项或猜祖先链 |
| Design Token、共享状态视觉 | FE-005 | Feature 不得自定义第二套颜色/图标 |
| DataGrid 行/树/虚拟化行为 | FE-006 | Feature 不得另造大表组件 |
| 数据表写 ownership | 对应后端 Module 包 | 其他 Repository 不得写/join 私表完成 command |
| Planning 算法 | BE-012 | UI、Orchestrator、Query 不得复制算法 |
| Job/Outbox 基础设施 | BE-004 | 业务包只发布事件/请求 Job，不自建线程队列 |
| 测试 fixture 身份与数据版本 | QA Owner | 各包不得私自造语义冲突 fixture |

## 4. 跨包交付协议

生产者完成前，消费者可以使用契约 fixture/Mock，但不得把 Mock 行为写成业务真相。生产者合并时必须提供：

1. 版本化契约或公开 Interface；
2. 正向与拒绝 fixture；
3. 错误码和 recoveryAction；
4. 兼容性/迁移说明；
5. 可由消费者 CI 运行的契约测试。

消费者发现契约缺项时，在生产者包修订；不得在自己的包里补一个不同字段或状态。

## 5. PR 边界

- 一个 PR 默认只完成一个工作包；同一原子契约必须跨端同步时，可用关联 PR，但仍分别验收；
- PR 标题包含包 ID，例如 `[FE-008] BOM Draft 表单`；
- 修改非 Owns 路径必须获得对应 Owner Review，并在 PR 说明原因；
- DB migration、OpenAPI breaking change、权限矩阵、状态 enum 和 Demo 能力删除必须单独标记；
- 不允许以“顺手重构”扩大包范围；新问题创建后续包。

## 6. 状态

```text
Draft → Ready → In Progress → In Review → Accepted
                   ↘ Blocked
```

- `Ready`：前置契约、fixture 和场景齐全；
- `Accepted`：Acceptance 与全部 mandatory scenarios 通过，Evidence 已归档；
- `Blocked`：具体缺失输入和 Owner 明确；不能用本地假设绕过。

## 7. 通用完成证据

每个工作包 PR 至少附：

- 包 ID、commit SHA、实现路径；
- 对应 PRD AC、Demo 能力和 API/Module 版本；
- 自动化测试命令与结果；
- mandatory scenario 的 trace/screenshot/report；
- 允许与拒绝路径；
- 日志/telemetry/审计样例的脱敏检查；
- 若涉及数据：migration version 与 upgrade test；
- 若涉及性能：fixture 版本、机器/环境和 p50/p95；
- 未完成项必须创建新包，不能写“后续优化”后直接 Accepted。
