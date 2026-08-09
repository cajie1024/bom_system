# RingFlow 跨包验收场景

以下场景是多人交付时的 mandatory integration checks。每个步骤都指定唯一责任包；失败归属于最早偏离已冻结契约的包。包内单元/组件场景仍以各 `FE-*`/`BE-*` 工作包为准。

## X-01 深链登录与权限恢复

**Objective：** 未登录用户打开具体 occurrence，登录后恢复同一 Project/Build/version/focus，且项目外用户不泄漏对象。

**Starting conditions：** BE-005 七身份 fixture；BE-006 OAuth fixture；BE-008 有深层 occurrence；BE-018 Focus fixture；浏览器无 session。

**Roles：** 项目内 RD Staff、项目外用户。**Owners：** BE-005/006/018，FE-003/004/008。

| Step | Responsible | Action | Expected outcome |
|---|---|---|---|
| 1 | FE-004 | 生成含 project/build/bomVersion/focus/source 的 BOM URL | URL 可序列化并通过 allowlist，不含角色或敏感值 |
| 2 | FE-003 + BE-006 | 无 session 加载 URL，完成 OAuth | state/PKCE 校验；opaque session 建立；returnTo 保持原上下文 |
| 3 | BE-005 + BE-018 | 以项目内身份请求 session 和 focus | 返回 capability、目标和最小祖先链 |
| 4 | FE-008 | 展开祖先并聚焦目标 | 不选择第一行；刷新、Back/Forward 仍一致 |
| 5 | BE-005 + FE-003 | 换项目外身份重复 URL | 403/404 受控页；网络/DOM/telemetry 无对象名和摘要 |

**Evidence：** Playwright trace、两身份 HAR 脱敏摘要、Focus contract result。

## X-02 BOM Draft 并发编辑与料号审核

**Objective：** 两人编辑不静默覆盖，新料号必须经非本人 Leader 审核后才能进入可发布 Draft。

**Starting conditions：** Draft BOM baseVersion=7；RD Staff A/B；RD Leader C；一条候选重复物料。

**Roles：** RD Staff、RD Leader。**Owners：** BE-008/009，FE-008/009。

| Step | Responsible | Action | Expected outcome |
|---|---|---|---|
| 1 | FE-009 + BE-008 | A、B 同时载入 version 7；A 保存 occurrence 修改 | A 成功并得到 version 8、审计和差异 |
| 2 | FE-009 + BE-008 | B 用 version 7 保存 | 409 + currentVersion + recoveryAction；B 本地输入保留 |
| 3 | FE-009 + BE-009 | A 提交新料号申请 | 重复候选展示；非法字段精确映射，不在前端生成料号 |
| 4 | BE-009 | A 尝试审核本人申请 | 403 `PART_REVIEW_SELF_FORBIDDEN`，状态不变 |
| 5 | FE-009 + BE-009 | C 审核通过，A 重新应用差异 | 唯一 Active 料号进入 Draft；Published 快照仍未变化 |

**Evidence：** 两请求 correlation、409 payload、审核审计、发布前后 DB invariant test。

## X-03 Evidence 上传、扫描、提交与非本人审核

**Objective：** 文件只有 Active 后才能支持专业完成，下载和审核均重新授权。

**Starting conditions：** RD Staff A、RD Leader A/B；clean PDF、伪 MIME 文件；有效项目 Membership。

**Roles：** RD Staff、RD Leader。**Owners：** BE-005/010/011，FE-011/012。

| Step | Responsible | Action | Expected outcome |
|---|---|---|---|
| 1 | FE-012 + BE-010 | A 为 clean PDF 取 ticket 并上传 | quarantine version=Uploaded；页面显示进度，不可提交 |
| 2 | BE-010 + FE-012 | Scanner 回调 Clean | 幂等转 Active，hash/version 可见，storage key 不返回浏览器 |
| 3 | FE-011 + BE-011 | A 绑定 Active Evidence 并提交 Fact | 状态 SubmittedForReview，不计 ApprovedComplete |
| 4 | BE-011 | Leader A 审核本人提交 | 403，自审拒绝审计，Fact 不迁移 |
| 5 | FE-011 + BE-011 | Leader B 审核通过 | ApprovedComplete；版本、Evidence、审核人固定 |
| 6 | BE-010 + FE-012 | 撤销 Evidence 后使用旧下载票据 | 下载拒绝；后续依赖提交/审核显示失效原因 |
| 7 | BE-010 + FE-012 | 上传伪 MIME | Rejected，不能下载、绑定或提交 |

**Evidence：** 状态转换测试、上传/扫描 trace、拒绝码、审计链。

## X-04 可复现计划、旧 Run 与风险关闭

**Objective：** 相同输入产生相同计划；新输入使旧 Run 失效；Action Done 不直接关闭风险。

**Starting conditions：** 固定 BOM/Fact/Calendar/Capacity/Equipment snapshot；一个 Open system risk；一个进行中的旧 Run。

**Roles：** PM、Risk Owner。**Owners：** BE-012/013/017/018，FE-007/010/015。

| Step | Responsible | Action | Expected outcome |
|---|---|---|---|
| 1 | BE-012 | 对同一 input hash 重复 calculate | result bit-for-bit 等价，记录 engine/rule/template/calendar version |
| 2 | BE-013 | Fact 变化后启动新 Run；旧 Run 随后完成 | 旧 Run=Obsolete 且不更新 current；新 Run 才更新 projection |
| 3 | FE-015 + BE-017 | Owner 把 Action 标 Done | Action 完成但 Risk 仍 Open，UI 显示等待事实/重算 |
| 4 | BE-013/017/018 | 新事实经新 Run 消除规则 | Risk 才进入 PendingClose/Closed；Dashboard 与 BOM 同 Run 对账 |
| 5 | FE-007/010/015 | 在三页间沿 impact chain 导航 | context/focus 保持；均显示相同 Run/version |

**Evidence：** golden result hash、Run 状态历史、risk event、跨页 E2E trace。

## X-05 供应占用与产能 Unknown

**Objective：** 供应和产能是两个独立责任域；并发不超分，缺关键输入绝不显示满足。

**Starting conditions：** 两个 Build 争抢同一 supply bucket；Capacity Profile 缺 yield；未经批准替代料有库存。

**Roles：** 采购 Staff、PM。**Owners：** BE-014/015/018，FE-013。

| Step | Responsible | Action | Expected outcome |
|---|---|---|---|
| 1 | BE-014 | 两个 allocation command 并发提交 | 至多一个成功；另一方 409 含 source、remaining、rowVersion |
| 2 | BE-014 | 计算可用供应 | 未批准替代料不进入 Available，并给缺失决策原因 |
| 3 | BE-015 | 对缺 yield 的窗口执行 check | Status=Unknown，返回 `YIELD_MISSING` 和 input ref |
| 4 | FE-013 | 渲染矩阵并以 PM 尝试修改 | Unknown 非绿色；PM 只读；直接 command 403 可解释 |
| 5 | BE-015 + FE-013 | 采购补 yield 后重检 | 仅相关 resource/window/build 刷新，Need/Available/Reserved/Gap 可对账 |

**Evidence：** DB 并发测试、Capacity contract fixture、UI screenshot/trace。

## X-06 设备六节点对物料风险的影响

**Objective：** 设备阶段使用专用动作，延期只影响已关联物料；无关系时不误选设备。

**Starting conditions：** 一台设备关联 occurrence O1，不关联 O2；参数验收晚于 O1 门禁。

**Roles：** 采购 Staff、PM。**Owners：** BE-016/013/017/018，FE-004/014/015。

| Step | Responsible | Action | Expected outcome |
|---|---|---|---|
| 1 | FE-014 + BE-016 | 采购依次完成合法阶段动作 | 每阶段记录 actor/time/Evidence；非法跳级 409 |
| 2 | BE-016/013/017 | 参数验收延期触发影响和重算 | O1 出现 EquipmentDependency risk；O2 不受影响 |
| 3 | FE-015/004 | 从 O1 风险打开设备再返回 | 精确设备/occurrence focus 和 source context 恢复 |
| 4 | FE-014 + BE-018 | 从 O2 请求设备 focus | typed no-relation；页面不选择第一台设备 |
| 5 | BE-005/016 | PM 直接执行采购阶段动作 | 403，设备状态和业务记录不变 |

**Evidence：** material_link 查询、影响范围、E2E trace、拒绝审计。

## X-07 计划确认失效与并发发布

**Objective：** 发布只基于固定有效 Run 和当前确认；双 PM 不能产生两个当前基线。

**Starting conditions：** Forecast、current Run R8、受影响角色确认齐全、两个 PM 同 baseVersion=12。

**Roles：** PM、专业 Leader。**Owners：** BE-013/019，FE-016。

| Step | Responsible | Action | Expected outcome |
|---|---|---|---|
| 1 | FE-016 + BE-019 | PM 查看 R8 diff 和确认清单 | UI 展示的 diff/confirmation/baseVersion 均来自同一 snapshot |
| 2 | BE-013/019 | 专业输入变化产生 R9 | R8 Obsolete；相关确认失效并指出角色/输入 |
| 3 | FE-016 + BE-019 | PM 用旧页面发布 | 409 confirmation invalid；页面保留上下文并刷新 diff |
| 4 | BE-019 | 重新确认后两个 PM 并发 publish version 13 | 一成功、一 409；只有一个 Published current，旧版 Superseded |
| 5 | BE-019 + FE-016 | 查询历史和审计 | diff、确认、actor、Run、Audit/Outbox 引用完整且不可改 |

**Evidence：** 并发 integration test、版本约束、发布 E2E trace、审计事件。

## X-08 Excel 预检、敏感裁剪与幂等确认

**Objective：** 预检不写正式表；错误按单元格定位；无权用户看不到精确价格；重复确认不重复写入。

**Starting conditions：** 含一条关系错误和精确报价的设备模板；采购 Staff 有价格权，PM 无价格权；Active Evidence。

**Roles：** 采购 Staff、PM。**Owners：** BE-005/010/020，FE-017，以及 BE-008/011/016 command owners。

| Step | Responsible | Action | Expected outcome |
|---|---|---|---|
| 1 | FE-017 + BE-020 | 采购上传并预检 | 返回 sheet/row/column/code；batch 非 Ready；owner 表零变化 |
| 2 | BE-005/020 + FE-017 | PM 查看同一错误报告 | schema/payload/DOM/导出均无 exactPrice，非仅掩码 |
| 3 | FE-017 + BE-020 | 修正文件并重新预检 | 新 batch=ReadyForConfirmation，展示将新增/更新/跳过摘要 |
| 4 | FE-017 + BE-020 | 连续双击并重放同 Idempotency-Key | 只执行一次；后续返回首次 result/version |
| 5 | BE-020 → BE-008/011/016 | confirm 调正式 public commands | 各 owner 表由所属 Module 写入，Audit/Outbox/correlation 连贯 |

**Evidence：** 预检前后表快照、两角色响应 schema、幂等测试、跨 Module 审计链。

## 验收签收规则

- 每个场景由列出的所有 Owner 签收，QA 维护 Evidence 链接；
- 任一步骤未通过，场景整体为 Failed，不得用后续步骤成功抵消；
- UI 隐藏不算权限通过，必须包含直接 command 拒绝；
- 手工截图不能替代可自动执行的 contract/domain/concurrency test；
- Evidence 必须带前后端 SHA、OpenAPI、migration、fixture 和适用的 Engine/Rule/Calendar version。
