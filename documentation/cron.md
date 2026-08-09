# RingFlow 后台与定时任务

RingFlow 使用 PostgreSQL `background_job` 和事务 Outbox；一期不部署独立消息中间件。10 人规模默认由 `ringflow-app` 同进程的独立线程池执行，未来可用同一镜像拆 `worker` profile。

## 1. 运行模型

```text
Business transaction
→ owner state + audit + outbox (same transaction)
→ outbox dispatcher creates/awakens background job
→ worker claims with SKIP LOCKED + lease
→ idempotent execution
→ success/result, retry/backoff, or Dead + alert
```

HTTP 和 Job 使用不同执行器与连接配额。应用关闭时停止领取新 Job，等待安全检查点或释放租约。

## 2. 任务清单

计划时间是一期推荐默认值，Gate A/Sprint 0 必须由业务和 IT 确认并写入类型化配置。

| Job | Trigger/Schedule | Function | Secrets/Adapter | Limits | Retry |
|---|---|---|---|---|---|
| `CalculationRun` | BOM/Fact/Capacity/Equipment 事件或用户 command | 生成快照、调用 Engine、保存结果、触发 Risk/Projection | DB only | 同项目全量 1；局部 2 | 幂等；指数退避；旧输入 Obsolete |
| `ImportPrecheck` | 上传并创建 ImportBatch | POI 流式解析、Staging、校验、错误报告 | DB + Evidence | 大文件同时 1 | 可重试解析；不写事实表 |
| `ImportApply` | 用户确认 | 调用 owner Module command、对账 | DB | 同 Batch 串行 | Idempotency-Key；禁止半应用 |
| `EvidenceScan` | activate upload | MIME/hash/病毒扫描、promote/reject | Storage + Scanner key | 独立超时/并发 | callback/job 幂等；超限 Dead |
| `ProjectionRefresh` | 领域事件 | 更新 Dashboard/BOM/Risk/Focus 读模型 | DB | 按 project/subject 合并 | eventId 幂等；可重建 |
| `OutboxDispatch` | 每 1–5 秒轮询或事件唤醒 | 投递待处理 Outbox | DB/目标 Adapter | 批量和锁等待受控 | 指数退避；Dead 告警 |
| `FeishuDirectorySync` | 建议每 4 小时 + 手动 | 同步成员状态/组织建议，不覆盖项目角色 | Feishu App Secret | delta/cursor、限流 | 429/5xx 退避；记录 last-success |
| `GrantExpiry` | 建议每 5 分钟 | 失效到期 Grant、递增权限版本 | DB | 小批量 | 幂等；高风险命令另做实时校验 |
| `SessionReconciliation` | 建议每 15 分钟 | 清理撤销/过期 Session | DB | 小批量 | 幂等 |
| `JobLeaseRecovery` | 建议每分钟 | 将过期 Running Job 恢复为可领取 | DB | 按 lease index | 不直接重复非幂等副作用 |
| `NotificationDispatch` | Outbox 事件 | 发送飞书提醒/结果消息 | Feishu App Secret | recipient/rate limit | 幂等 message key；退避 |
| `EvidenceIntegrityCheck` | 建议每日低峰 | DB 与存储对象/hash 对账 | Storage | 分页/限速 | 异常告警，不自动删除 |
| `RetentionCleanup` | 建议每日低峰 | 清理允许过期的 quarantine、技术 Job payload/log metadata | DB + Storage | dry-run/批次 | 显式保留策略；审计 |
| `BackupFreshnessCheck` | 建议每日 | 读取企业备份状态并更新运维健康 | Backup status adapter | 只读 | 失败告警；不伪造成功 |

数据库和 Evidence 正式备份优先由企业备份平台执行，不由应用自行复制；应用只检查新鲜度并提供恢复所需版本信息。

## 3. 幂等与租约

`background_job` 至少包含：

```text
job_id, type, tenant_id, project_id, subject_id,
input_version, idempotency_key, status, priority,
lease_owner, lease_until, attempts, next_attempt_at,
progress, result_ref, error_code, correlation_id,
created_at, started_at, finished_at
```

要求：

- 领取使用 `FOR UPDATE SKIP LOCKED`；
- Worker 定期续租；崩溃后租约到期才重领；
- 幂等 key 包含 job type、subject、input version 和业务范围；
- 远程调用使用稳定 external idempotency key；
- 自动重试只适用于明确可重试错误；
- 达到最大尝试进入 Dead，不静默删除；
- 管理员重试创建审计并复用/派生原 correlation lineage；
- Calculation 新输入到达后旧 Run 成功也只能 Obsolete。

## 4. 内部认证与授权

Job 不伪装成人类用户，也不绕过业务 Policy：

- Job 保存触发 actor、subject/version、permissionVersion 和 correlation；
- 需要读取敏感字段时使用最小系统 capability 和固定用途；
- 由用户发起的 Import/Publish/Download 在执行关键步骤前重新校验当前授权/版本；
- Scheduled Directory/Expiry/Cleanup 使用独立 system actor，并写明 reason/source；
- Job endpoint 不对公网开放；若未来拆 Worker，使用工作负载身份和网络策略。

## 5. 失败与运维

管理员任务视图至少显示：type、subject、status、progress、attempts、oldest wait、last error code、correlation、可否重试/取消和结果入口。

最近运行证据以 PostgreSQL `background_job`/`outbox_event` 为事实源，通过受权限控制的管理员任务查询和监控指标查看；飞书同步、备份与完整性检查还要单独展示 `last_success_at`。日志不是任务完成事实源。

告警：

- Job backlog 和最老等待超过 SLO；
- Dead Job > 0；
- 同类型连续失败；
- Calculation/Import p95 异常；
- Evidence 长时间停留 quarantine/Scanning；
- 飞书同步 last-success 过期；
- GrantExpiry/LeaseRecovery 未运行；
- 备份新鲜度或完整性检查失败。

Kill switch 通过受控配置暂停领取某类 Job，但不删除队列。恢复前先确认幂等、外部副作用和积压容量。

## 6. 任务测试

- 重复事件只产生一个有效结果；
- Worker 崩溃、租约过期和重领；
- 远程成功但本地确认失败后的查询/重试；
- 429、超时、5xx、永久拒绝和最大尝试；
- 新输入使旧 Calculation Obsolete；
- ImportPrecheck 不写正式表；
- Grant 到期在定时任务延迟窗口内，高风险 command 仍实时拒绝；
- Evidence scan callback 重复、乱序和超时；
- Projection 可从事实/事件重建；
- Retention dry-run 不触及 Published、EvidenceVersion、Approval 或 Audit。
