---
title: ZCFE-Union 0.7.4 · S2 边界静态复检（只读）
date: 2026-12-20
status: 已完成
tags:
  - 审计
version: "0.7.4"
---

# ZCFE-Union 0.7.4 · S2 边界静态复检（只读）

- 性质：**纯静态复检**。仅阅读源码 + grep 定位，未改源码、未运行 gradle、未 commit。
- 基准：路径相对 `app/src/main/java/com/union/campus/`；行号以本次阅读为准。
- 分级：
  - **P1**（必修：崩溃 / 数据错误 / 安全绕过）
  - **P2**（建议：行为不严谨、边界体验不一致）
  - **S**（小打磨 / 文案 / 一致性）
- 原则：只报可辩护、可给 `file:line` 的问题；不臆测。某领域无问题即写「无」。
- 结论速览：**P1 = 0，P2 = 3，S = 4**。

## 1. 范围与覆盖

| 领域 | 覆盖文件（读源码 + grep） | 覆盖结论 |
| --- | --- | --- |
| 1 深链 | `navigation/Routes.kt`、`app/UnionApp.kt`、`MainActivity.kt`、`app/AppState.kt`、`work/UnionNotifications.kt`、`work/XxtNotifications.kt`、`work/ReminderWorker.kt`、`widget/*`、`ui/screens/homework/HomeworkScreen.kt` | 参数解析/非法/过期/编码异常均安全降级（见 1.A 覆盖说明）；发现 1 条 P2（配置变更重放）+ 1 条 S（注释计数）。 |
| 2 预约/洗浴锁定 | `ui/screens/life/ShowerReservationScreen.kt`、`ShowerLockedScaffold.kt`、`ShowerSessionScreens.kt`、`ShowerDeviceScreens.kt`、`ShowerScreens.kt`、`ShowerComponents.kt`、`data/repo/ShowerRepository.kt` | 锁定态不可绕过、重复提交幂等充分；发现 2 条 P2（进程重建后预约锁不恢复、设备详情启动跳过计费确认）+ 1 条 S（`verifyEnded` 脆弱）。 |
| 3 锁屏恢复 | `ui/lock/LockGate.kt`、`MainActivity.kt` | 进程重建/配置变更的锁定态恢复稳健（`LockSession` + 落盘时间）；发现 1 条 S（时钟回拨）。 |
| 4 无障碍 TalkBack 语义 | `ui/prism/PrismDock.kt`、`PrismComponents.kt`、`PrismControls.kt`、`ui/screens/today/TodayScreen.kt`、`ui/screens/study/TimetableScreen.kt`、`ui/screens/life/ShowerScreens.kt`、`ShowerComponents.kt`、`ShowerLockedScaffold.kt`、`ShowerReservationScreen.kt`、`ShowerSessionScreens.kt` | 主路径语义完备（role/heading/stateDescription/mergeDescendants/clearAndSetSemantics/selectableGroup 均到位），**无 P 级问题**；1 条 S（标题重复播报）。 |

## 2. 问题清单

| 编号 | 领域 | 位置（file:line） | 现象 | 级别 | 低风险可修 | 建议 |
| --- | --- | --- | --- | --- | --- | --- |
| D-01 | 深链 | `MainActivity.kt:97-104`（配合 `:60`、`:91-95`；消费逻辑 `app/UnionApp.kt:184-221`） | 非作业类深链（系统通知/小组件）在 Activity 因配置变更（旋转、深浅色、字号）重建时，`onCreate` 会再次调用 `consumeDeepLink(intent)` 重新读取仍留在 intent 里的 `EXTRA_DEEP_LINK`，`AppState.deepLink` 被重新置入并再次导航；用户已离开通知目标页时会被拽回。仅 homework 链接在 `:102` `removeExtra` 规避，其余（电费/课表/考试/通知/成绩/评价/进度/今天/洗浴/关于）都会重放。 | P2 | 是 | 对所有已消费链接统一 `intent.removeExtra(EXTRA_DEEP_LINK)`（或加「本次 intent 已消费」标记），不要只对 homework 处理；`onNewIntent` 同此。 |
| S-01 | 深链 | `app/UnionApp.kt:104-105`（集合体 `:107-121`，`:119-120`） | 注释写「十个目标（电费/学习通/课表/考试/通知/成绩/评价/学业进展/今天/洗浴）」，但白名单实际含 11 项（`:119-120` 又加了关于/About）。注释与代码不一致，后续维护易误判白名单范围。 | S | 是 | 更新注释为 11 项并补「关于」，或改为「见下方集合」不硬编码数量。 |
| R-01 | 预约锁定 | `data/repo/ShowerRepository.kt:72-74`、`:78-83`（仅 `restore` 会话）、`:572-577`；`app/UnionApp.kt:139`、`:174-178`；`ui/screens/life/ShowerScreens.kt:230-237` | 洗浴会话 `activeSession` 落盘并在启动 `restore()` 恢复（冷启动可立即落回洗浴中全屏页），但**预约 `reservation` 只在内存**，且 `refreshReservation()` 仅由洗浴页/设备详情页进入时调用。进程被系统回收后冷启动，应用停在今天页不显示预约锁定，用户可自由浏览其它页，直到主动打开洗浴页才恢复锁定。 | P2 | 否（需设计） | 在启动路径（`UnionApplication` 或 `UnionApp` 首帧）做一次受控的 `refreshReservation`：成功且未过期才落锁定页；网络失败保持现状不误锁。因服务端仍会拒绝「无预约启动 / 重复预约」，非安全绕过，故不列 P1。 |
| R-02 | 预约锁定 | `ui/screens/life/ShowerDeviceScreens.kt:201-228`（`onReadyToConfirm` 内直接 `ops.performStart`）对比 `ui/screens/life/ShowerScreens.kt:752-777`、`:680-730` | 从**设备详情**的预约锁定页点「启动设备」→ `startFromLocked` 刷新后**直接** `performStart` 开洗，无二次确认；从**洗浴页**同一操作会先弹「设备…·启动设备将开始计费」确认框。两条启动路径确认步骤不一致，详情页单击即开始计费。 | P2 | 是（需产品确认是否要二次确认） | 统一走同一确认弹窗（设备详情也先置 `startConfirm` 再 `performStart`），至少补计费提示，避免两条路径语义不同。 |
| S-02 | 预约锁定 | `data/repo/ShowerRepository.kt:427-432` | `verifyEnded()` 用 `data.toString().lowercase().contains("true"/"false")` 判断是否存在未完成订单，一旦 JSON 任一字段名/文案含 `true`/`false` 子串即可能误判「设备仍在运行」或「已结束」。 | S | 是 | 解析明确的布尔字段（如 `outstanding`/`hasOrder`）再判定；无法可靠解析时返回 `null`（现状已能返回 null，收紧 `contains` 即可）。 |
| L-01 | 锁屏恢复 | `ui/lock/LockGate.kt:91-94`（`AutoLockClock.awayTooLong`） | `nowMs - at >= minutes*60_000`：若系统时钟被回拨（`nowMs < at`），差值恒为负，`awayTooLong` 一直返回 false，自动锁定在时钟追平前失效。 | S | 是 | 记录/比较同时容忍回拨：`delta = nowMs - at`，`delta < 0`（异常回拨）时按「已离开」处理或取 `abs`/上限，避免静默放行。 |
| L-02 | 无障碍 | `ui/screens/life/ShowerReservationScreen.kt:54`（对话框 `title="已预约"`）与 `:68`（`ShowerLockedScaffold(title="已预约")`） | 预约锁定页页面标题与「按返回键」拦截提示对话框标题同为「已预约」，TalkBack 进入页面读一次标题、弹框时再读一次同标题，重复且不说明「为何不能返回」。 | S | 是 | 返回拦截对话框改更明确的标题（如「无法返回」）或直接以正文表达，避免与页面标题重复。 |

## 3. 各领域详述（含「无问题」项）

### 3.1 深链

**安全降级（无问题）**
- 作业 key/notice id 编解码：`navigation/Routes.kt:33-49`。`link()` 对 key 做 `URLEncoder.encode`；`parse()` 用 `runCatching { URLDecoder.decode(...) }` 包裹，非法百分号编码返回 null；空串/空白 key 视为无效返回 null；未知参数名（非 `noticeId`/`homeworkKey`）返回 null。均安全降级不崩溃。
- 落到作业页后目标找不到（过期/已删除作业或通知）：`ui/screens/homework/HomeworkScreen.kt:738-754`（`homeworkLanding`）返回空落地，`:822-845` 找不到分组时 `scrollToItem(0)` 并消费，不崩溃、不误跳。
- 白名单过滤：`app/UnionApp.kt:107-125`。所有实际会发深链的入口（`ReminderWorker` 电费、`ClassLive` 课表、`JwChangeWorker` 通知/成绩、`ExamReminderWorker` 考试、`UpdateCheckWorker` 关于、`ShowerQueueWorker` 洗浴、`TodoRepository` 评价/作业/电费/考试、`Life/Todo/Timetable` 小组件今天/电费/课表）都落在白名单内，未发现「通知点了没反应」的断链。
- 锁定期间深链不丢：`app/UnionApp.kt:199-201` 保留 `AppState.deepLink`，解锁后再消费；引导流程内暂存 `:195-198`。
- 订单详情缺标识：`app/UnionApp.kt:644-655`（`openShowerOrder`）、`:673-685`（`ShowerOrderDetail` 缺参走 `ExpiredDetailScreen`）均做了空值兜底。
- `openCredentials(returnRoute)` 回跳：`app/UnionApp.kt:948-951`、`:960-971`。来源路由为空或已不在返回栈时回落 `popBackStack()`，不崩溃（详见下条无问题判定）。

**问题**：D-01（配置变更重放，P2）、S-01（注释计数，S）。

> 说明：`openCredentials`/`finishCredentialLogin` 的 `authReturnRoute` 为进程内存态，但进入凭证中心必先经 `openCredentials` 重设（业务页传 route、我的页传 null），未发现可触发「陈旧回跳」的入口组合，本轮不列问题。

### 3.2 预约/洗浴锁定

**不可绕过与幂等（无问题）**
- 应用级锁定守卫：`app/UnionApp.kt:174-178`（`lockedPage`）、`:225-237`（始终回锁定页）、`:243-251`（`onSelect` 忽略 tab 切换）；`navigateToLocked` 去重不叠层 `:925-929`。
- 返回键：预约锁定页 `ui/screens/life/ShowerReservationScreen.kt:52`（`BackHandler { backAttempted = true }`）；洗浴中页 `ShowerSessionScreens.kt:186-188`（拦截返回走结束确认，待确认态不响应）。
- 重复提交：预约 `ShowerComponents.kt:637-675`（`reserving` 同步置位 + `writeMutex`）、启动 `:759-787`/`ShowerScreens.kt:694-726`（`busy` + `performStart`）、取消 `:677-702`（`busy`）；仓储层 `ShowerRepository.kt:546-569`、`:347-408`、`:599-602` 均 `writeMutex` 串行。
- 结束幂等：`ShowerRepository.kt:410-421` 对「您没有正在使用的设备」按幂等成功清会话；结束结果不明转只读核对页 `ShowerSessionScreens.kt:98-133`、`:227-328`，可回「继续洗浴」再走幂等结束，不会卡死。
- 设备详情仅命中本机预约才锁：`ShowerDeviceScreens.kt:194`、`:295-303`（他机预约走提示条，返回可退出）；洗浴页对瞬断不会误解锁：`ShowerScreens.kt:745`（`ops.reservation ?: repoReservation`）在 `refreshReservation` 抛错时仍以 repo 权威值兜底。

**问题**：R-01（进程重建预约锁不恢复，P2）、R-02（详情启动跳过计费确认，P2）、S-02（`verifyEnded` 脆弱，S）。

### 3.3 锁屏恢复

**稳健（无问题）**
- 进程内锁定态 `LockSession` 抵抗配置变更重建，避免「转屏即绕过」：`ui/lock/LockGate.kt:104-108`、`:185-192`。
- 冷启动/进程回收按落盘离开时间判定：`LockGate.kt:183-190`、`:83-95`；`onPause` 落盘 `MainActivity.kt:106-110`。
- 回到前台只升不降，锁定只由验证通过/关闭开关解除：`LockGate.kt:218-236`、`:200-215`、`:240-271`。
- 解锁不重建导航树（返回栈/表单经 `rememberSaveableStateHolder` 保留）：`LockGate.kt:178-181`、`:299-300`。
- 首帧/锁屏期间不暴露业务内容：`LockGate.kt:136-147`、`:281-297`。

**问题**：L-01（时钟回拨，S）。

### 3.4 无障碍（TalkBack 语义）

**语义完备（无 P 级问题）** — 抽查主路径：
- 导航 Tab：`ui/prism/PrismDock.kt:410-442`、`:594-617`（`role = Role.Tab`、`selected`、`Text(tab.title)`；图标 `contentDescription=null` 为装饰）。
- 可点击卡片/行：`PrismComponents.kt:156-164`（`PrismCard` `role=Role.Button`，`clickable` 合并子树）、`:416-429`（`PrismRow` `mergeDescendants`）、`PrismControls.kt:610-619`（`selectable` + `Role.RadioButton`）、`PrismComponents.kt:761-770`（`toggleable` + `Role.Switch`）。
- 今天页课程行/生活格：`TodayScreen.kt:1328-1339`、`:1637-1638`（`mergeDescendants` + `Role.Button`，整行为一个读屏节点）。
- 课表课程块：`TimetableScreen.kt:2244-2276`（`clearAndSetSemantics` 给完整「课名/星期日期/节次/时间/地点/教师」描述 + `onClick` + `role=Role.Button`）。
- 洗浴位置选择：`ShowerComponents.kt:248-257`、`:282-290`（`selectableGroup` + `SelectableOptionRow`）。
- 禁用原因可读：`ShowerDeviceScreens.kt:371-388` 不可用按钮挂 `stateDescription`。
- 锁定页计时：`ShowerLockedScaffold.kt:177-178`、`:196`、`:212`（`clearAndSetSemantics { contentDescription = "$label $value" }`，环形进度为 Canvas 装饰，不重复朗读）；标题 `heading()` `:111`；锁定页说明变化用 `liveRegion=Polite` `LockGate.kt:358-368`。

**问题**：L-02（标题重复播报，S）。

## 4. 汇总

- **P1：0 条**（未发现崩溃 / 数据错误 / 安全绕过级边界面）。
- **P2：3 条**
  1. **D-01** 非作业深链在 Activity 配置变更重建后重放导航（`MainActivity.kt:97-104`）。
  2. **R-01** 预约锁不落盘，进程回收后冷启动不恢复预约锁定页（`ShowerRepository.kt:72-83`、`ShowerScreens.kt:230-237`）。
  3. **R-02** 从设备详情启动洗浴跳过「开始计费」二次确认，与洗浴页路径不一致（`ShowerDeviceScreens.kt:201-228`）。
- **S：4 条**：S-01（深链白名单注释计数）、S-02（`verifyEnded` 字符串判布尔）、L-01（时钟回拨绕过自动锁）、L-02（预约锁定页标题重复播报）。
- **Top 优先**：D-01（明确、低风险、可读屏/体验影响面广）→ R-01（锁定态跨进程恢复缺口，需补启动期 refreshReservation）→ R-02（启动确认一致性）。
- 深链解析/过期/编码异常、作业落地、锁定态不可绕过与重复提交幂等、锁屏恢复主流程、以及四大领域的 TalkBack 主路径语义，均**未发现 P1 问题**。
