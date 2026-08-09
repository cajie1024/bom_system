# RingFlow 变量与密钥

以下名称是一期规范化配置接口，Sprint 0 创建工程时必须写入类型化配置、示例文件和部署模板。Secret 只从环境/企业 Secret Store 注入，不提交真实值。

## 1. 服务端变量

| Name | Used by | Scope | Source | Rotation/Change | Risk |
|---|---|---|---|---|---|
| `SPRING_PROFILES_ACTIVE` | App bootstrap | Server | deploy manifest | 随环境发布 | production 误启 fake adapter |
| `RINGFLOW_ENVIRONMENT` | 日志/运行时配置 | Server→Client safe subset | deploy manifest | 随环境发布 | 环境混淆 |
| `RINGFLOW_PUBLIC_BASE_URL` | OAuth、下载、链接 | Server | deploy config | 域名变化 | redirect/open redirect |
| `RINGFLOW_DATABASE_URL` | jOOQ/Flyway | Server secret/config | Secret Store | DB 迁移/轮换 | 数据库暴露 |
| `RINGFLOW_DATABASE_USERNAME` | App DB pool | Server secret | Secret Store | 定期/事件轮换 | 业务数据访问 |
| `RINGFLOW_DATABASE_PASSWORD` | App DB pool | Server secret | Secret Store | 定期/事件轮换 | 高风险 Secret |
| `RINGFLOW_MIGRATION_USERNAME` | Flyway | CI/ops secret | Secret Store | 定期/事件轮换 | DDL 权限 |
| `RINGFLOW_MIGRATION_PASSWORD` | Flyway | CI/ops secret | Secret Store | 定期/事件轮换 | 高风险 DDL Secret |
| `RINGFLOW_DB_POOL_HTTP_MAX` | HTTP executor | Server | deploy config | 性能评审 | 连接耗尽 |
| `RINGFLOW_DB_POOL_JOB_MAX` | Job executor | Server | deploy config | 性能评审 | Job 挤占在线请求 |
| `RINGFLOW_FEISHU_APP_ID` | OAuth/Directory | Server | Secret/config | App 变更 | 身份接入 |
| `RINGFLOW_FEISHU_APP_SECRET` | Feishu Adapter | Server secret | Secret Store | 至少年度/泄漏即换 | 高风险 OAuth Secret |
| `RINGFLOW_FEISHU_REDIRECT_URI` | OAuth | Server | deploy config | 域名变化 | redirect mismatch |
| `RINGFLOW_FEISHU_DIRECTORY_SCOPE` | Sync Job | Server | config | 组织范围变更审批 | 过度采集/漏同步 |
| `RINGFLOW_SESSION_SIGNING_KEY` | Session | Server secret | Secret Store | 有版本的滚动轮换 | 会话伪造 |
| `RINGFLOW_SESSION_TTL` | Session | Server | config | 安全评审 | 会话过长/频繁登录 |
| `RINGFLOW_CSRF_SECRET` | CSRF | Server secret | Secret Store | 滚动轮换 | mutation 伪造 |
| `RINGFLOW_STORAGE_ADAPTER` | Evidence | Server | profile config | 架构变更 | production 误用 local |
| `RINGFLOW_STORAGE_ROOT` | Local Evidence | Server | deploy config | 存储迁移 | 路径/备份错误 |
| `RINGFLOW_STORAGE_ENDPOINT` | S3 Adapter | Server | deploy config | Provider 变更 | 数据外发 |
| `RINGFLOW_STORAGE_BUCKET` | S3 Adapter | Server | deploy config | Provider 变更 | 环境串桶 |
| `RINGFLOW_STORAGE_ACCESS_KEY` | S3 Adapter | Server secret | Secret Store/role | 90 天或工作负载身份 | 对象读取/写入 |
| `RINGFLOW_STORAGE_SECRET_KEY` | S3 Adapter | Server secret | Secret Store/role | 90 天或泄漏即换 | 高风险存储 Secret |
| `RINGFLOW_SCANNER_ADAPTER` | Evidence scan | Server | profile config | 架构变更 | production 误用 fake |
| `RINGFLOW_SCANNER_ENDPOINT` | Scanner Adapter | Server | deploy config | Provider 变更 | 扫描不可用 |
| `RINGFLOW_SCANNER_API_KEY` | Scanner Adapter | Server secret | Secret Store | Provider 策略 | 文件/服务访问 |
| `RINGFLOW_EVIDENCE_MAX_BYTES` | Upload policy | Server + safe client hint | versioned config | 产品/安全审批 | 资源耗尽 |
| `RINGFLOW_EVIDENCE_ALLOWED_TYPES` | Upload policy | Server + safe client hint | versioned config | 安全审批 | 恶意文件面 |
| `RINGFLOW_JOB_HTTP_THREADS` | Job runtime | Server | deploy config | 压测后调整 | 饥饿/内存 |
| `RINGFLOW_JOB_CALC_CONCURRENCY` | Calculation | Server | deploy config | 压测后调整 | DB/CPU 饱和 |
| `RINGFLOW_JOB_IMPORT_CONCURRENCY` | Import | Server | deploy config | 压测后调整 | 内存/DB 饱和 |
| `RINGFLOW_JOB_LEASE_SECONDS` | All jobs | Server | config | 故障演练 | 重复执行/恢复慢 |
| `RINGFLOW_JOB_MAX_ATTEMPTS` | All jobs | Server | config | 运维评审 | 重试风暴/过早 Dead |
| `RINGFLOW_TELEMETRY_ENDPOINT` | Logs/metrics/traces | Server/client safe endpoint | deploy config | Provider 变更 | PII 外发 |
| `RINGFLOW_LOG_LEVEL` | Logging | Server | deploy config | 临时变更需过期 | DEBUG 泄漏/日志量 |
| `RINGFLOW_BACKUP_STATUS_SOURCE` | Readiness/ops | Server | deploy config | 备份系统变更 | 假健康 |
| `RINGFLOW_FEATURE_FIXTURES_ENABLED` | Local/integration only | Server | profile config | 不在生产启用 | 测试数据/越权后门 |
| `RINGFLOW_FAKE_FEISHU_ENABLED` | Local/integration only | Server | profile config | 不在生产启用 | 身份绕过 |
| `RINGFLOW_DETERMINISTIC_SCAN_ENABLED` | Test only | Server | profile config | 不在生产启用 | 恶意文件激活 |

## 2. 前端运行时配置

前端只允许读取无 Secret 的同源 `/api/runtime-config`：

| Name | Purpose | Allowed value |
|---|---|---|
| `environment` | 环境标签 | local/integration/uat/production |
| `appVersion` | 错误与发布追踪 | build SHA/version |
| `apiBasePath` | 同源 API 路径 | 默认 `/api` |
| `telemetryEndpoint` | 浏览器脱敏 telemetry | 受控 endpoint 或 disabled |
| `maxEvidenceBytes` | 选择文件即时提示 | 服务端策略副本，不是安全边界 |
| `allowedEvidenceTypes` | UI 提示 | 服务端策略副本 |
| `featureFlags` | 已批准的渐进发布 | 不得改变业务状态/权限/算法 |

严禁进入前端构建产物、runtime config、localStorage、日志或 source map：飞书 token/App Secret、Session/CSRF Secret、数据库凭证、存储/扫描凭证、精确价格数据、权限规则私有配置。

## 3. 规则与 Secret 的边界

以下内容是版本化业务数据，不应伪装成环境变量：WorkflowTemplate、BusinessCalendar、Risk Rule、PartNumber Rule、Capacity Rule、价格字段策略、审批矩阵。

环境差异只能改变 Adapter、endpoint、容量和观测，不得改变同一产品版本的业务语义。

## 4. 本地开发

仓库只提交 `.env.example`，使用占位值并说明获取方式。Local profile 可以使用 FakeFeishu、Local Storage 和 deterministic scanner，但这些 Bean/endpoint 必须由 profile/ArchUnit/启动校验保证无法进入 production。

开发者不得共享个人生产凭证；UAT 和 Production 使用不同飞书应用、数据库账号、存储位置和 Session key。

## 5. 上线前检查

- [ ] 所有变量由类型化配置读取并 fail-fast；
- [ ] 真实 Secret 不在 Git 历史、镜像层、构建日志或前端产物；
- [ ] Production profile 禁止 FakeFeishu、fixture reset 和 deterministic scanner；
- [ ] OAuth redirect、公开域名和 Cookie 属性正确；
- [ ] App、Migration、Backup 数据库账号分离；
- [ ] UAT/Production 的数据库、存储、飞书应用和密钥完全隔离；
- [ ] Storage/Scanner 凭证使用最小权限；
- [ ] Session/CSRF/Feishu/Storage Secret 有 owner、轮换和应急撤销流程；
- [ ] Telemetry/logging 的字段白名单经过隐私检查；
- [ ] 备份状态、磁盘、Evidence 可写和 Flyway 状态进入 readiness；
- [ ] Secret 扫描、SCA、SBOM 和镜像扫描通过。
