---
title: ZCFE-Union 0.7.4 · S3 网络竞态再扫（只读）
date: 2026-12-20
status: 已完成
tags:
  - 审计
version: "0.7.4"
---

# ZCFE-Union 0.7.4 · S3 网络竞态再扫（只读）

- 性质：**只读静态审查**。仅阅读源码 + grep 定位，未改源码、未运行 gradle、未 commit。
- 基准：路径相对 `app/src/main/java/com/union/campus/`；行号以本次阅读为准。
- 范围：电费（`ui/screens/life/ElectricScreens.kt`、`ui/screens/onboarding/BindElectricScreen.kt`、`data/repo/ElectricRepository.kt`、`data/remote/electric/**`）；空闲教室（`ui/screens/life/FreeClassroomsScreen.kt`、`ClassroomFilters.kt` + `JwRepository` 对应入口）；成绩（`ui/screens/study/GradesScreen.kt` + `JwRepository` 对应入口）；学习通（`data/remote/xxt/**`、`data/repo/XxtRepository.kt`、`ui/screens/homework/**`、首页/今天页与待办入口）。
- 核查点：请求键/Job 取消、stale response 丢弃、提交中禁用重复提交、取消时 `CancellationException` 先重抛、离开页面取消。
- 分级：
  - **P1**（必修：崩溃 / 数据错误 / 安全绕过 / 账号数据串入）
  - **P2**（建议：行为不严谨、竞态或重复请求、体验不一致）
  - **S**（小打磨 / 取消纪律 / 防御性缺口）
- 原则：只报可辩护、可给 `file:line` 的问题；不臆测。某领域无问题即写「无」。
- 结论速览：**P1 = 2，P2 = 10，S = 5**（共 17 条；按领域：电费 3P2+2S，空闲教室 2P2+1S，成绩 1P2+2S，学习通 2P1+4P2）。

## 1. 范围与覆盖

| 领域 | 覆盖文件（读源码 + grep） | 覆盖结论 |
| --- | --- | --- |
| 1 电费（余额/用量/绑定/充值） | `ui/screens/life/ElectricScreens.kt`（1679 行）、`ui/screens/onboarding/BindElectricScreen.kt`（935 行）、`data/repo/ElectricRepository.kt`（737 行）、`data/remote/electric/ElectricClient.kt`、`ElectricIdentity.kt` | 主查询的代数/请求键与取消重抛基本到位；发现 3 条 P2（解绑重复提交与并发放大、房间查询 `finally` 覆盖新 loading、全局 `launchUi` 离页后收尾）+ 2 条 S（绑定学号查询 `finally` 覆盖、钱包加载吞取消）。 |
| 2 空闲教室 | `ui/screens/life/FreeClassroomsScreen.kt`（660 行）、`ClassroomFilters.kt`（493 行）、`data/repo/JwRepository.kt:648-670`、`data/remote/HttpBase.kt:108-118` | L08 的日期快照 + 取消不落失败 + 结果按 `(楼栋,日期)` 键缓存已落地，未发现旧结果覆盖新日期；发现 2 条 P2（楼栋加载吞取消、筛选切换导致重复请求）+ 1 条 S（节次时间吞取消）。`ClassroomFilters.kt` 无网络/异步，**无问题**。 |
| 3 成绩 | `ui/screens/study/GradesScreen.kt`（983 行）、`data/repo/JwRepository.kt:188-223, 388-416`、`test/.../GradesSwitchRaceContractTest.kt` | 学期/口径主加载的 `loadJob` 取消 + `requestKey` 提交校验已到位，未发现旧学期成绩覆盖 `state`；但**补考标记旁路**未走同一请求键，发现 1 条 P2（旧学期补考码回写覆盖当前学期）+ 2 条 S（自动找学期/初始学期列表吞取消）。 |
| 4 学习通（登录/同步/作业/首页） | `data/remote/xxt/XxtClient.kt`（373 行）、`data/repo/XxtRepository.kt`（421 行）、`ui/screens/homework/HomeworkScreen.kt`、`HomeworkLoginScreen.kt`、`ui/screens/today/TodayScreen.kt:359-493`、`data/repo/TodoRepository.kt`、`work/XxtHomeworkWorker.kt` | 同步提交端有 `syncLock` 与 `isBound()` 复核；但登录换号/退登与 Cookie 会话缺少回滚与互斥，发现 2 条 P1（登录失败/取消后 CookieJar 已切号；退登与在途同步/体检并发回写旧 Cookie 与 VALID 状态）+ 4 条 P2（共享客户端可变状态非线程安全、并发重复全量同步、部分课程失败覆盖完整缓存、退登后待办 `lastGood` 残留学习通旧项）。 |

## 2. 问题清单

| 编号 | 领域 | 位置（file:line） | 现象 | 级别 | 低风险可修 | 建议 |
| --- | --- | --- | --- | --- | --- | --- |
| E-01 | 电费 | `ui/screens/life/ElectricScreens.kt:826-854`、`:944-948`；`data/repo/ElectricRepository.kt:598-617` | 解绑二次确认后 `unbindConfirm = false` 并直接 `launchUi { electric.unbindRooms(...) }`；解绑进行中菜单项只判断 `currentRoom != null && session != PENDING`，未禁用以 `unbinding` 状态，也没有等待/防重入。第一次请求未回前可再次打开菜单→解绑，向 `unbindroom` 重复发送写请求；仓储层 `unbindRooms` 无写互斥，且与刷新/房间切换并发时对 `roomsKey` 缓存的读改写相互覆盖。 | P2 | 是 | 页面加 `unbinding` 同步置位（菜单项 `enabled`、确认按钮 loading），仓储层对电费写操作（bind/unbind/select）加同一把写互斥锁，重复解绑按幂等处理。 |
| E-02 | 电费 | `ui/screens/life/ElectricScreens.kt:742-786`（`:784-786`）、对比余额分支 `:789-818`（`:816-818`） | 房间列表 `LaunchedEffect(roomsTick, refreshKey)` 的 `finally { roomsLoading = false }` 未校验请求键/代数；余额分支已用 `if (currentRoom?.roomVerify == key)` 守卫，房间分支没有。解绑成功（`:847 roomsTick += 1`）或宿主换 `refreshKey` 恰好打断在途房间请求时，旧协程取消后的 `finally` 可晚于新协程的 `roomsLoading = true` 执行，把新查询的 loading 清成 false：顶栏刷新按钮提前可用、`loading` 派生的反馈 `LaunchedEffect(loading)`（`:733-738`）可能提前提示“已刷新”，页面在房间为空且 `error==null` 时闪成“未绑定/暂无绑定房间”。 | P2 | 是 | 与余额分支同样捕获 `tickKey`/`refreshKeyKey`（或 `roomQueryId` 递增代次），`finally` 仅当键仍匹配时清 `roomsLoading`；解绑触发的新查询也应等旧查询收尾。 |
| E-03 | 电费 | `ui/screens/life/ElectricScreens.kt:828-853`；全局作用域 `ui/common/UiState.kt:16-18` | 解绑提交使用进程级 `launchUi`（`UiScope` 永不随页面销毁取消）。确认后立刻返回离开电费页时，解绑仍会在后台完成，更新已销毁页面的 Compose 状态，并向全局 `LocalPrismMessenger` 弹“已解绑房间”；若用户马上重新进入电费页，新实例的查询可能早于旧解绑收尾完成（看到已解绑的旧房间与余额），且旧实例的 `roomsTick += 1` 不会通知新实例刷新，后续没有任何自动重载。 | P2 | 否（中：需仓库事件/页面恢复刷新，或把写收尾与 UI 状态解耦） | 解绑写请求保留在仓库级幂等操作（可 `NonCancellable` 完成落盘），但 UI 导航与提示改为由仓库状态/事件或返回电费页时重新读取决定；避免向已销毁页面状态和全局 messenger 写结果。 |
| E-04 | 电费 | `ui/screens/onboarding/BindElectricScreen.kt:243-262`（`:260-262`） | 学号变化/重试时 `LaunchedEffect(account, boundRequest)` 取消旧请求，但旧协程 `finally { boundLoading = false }` 无请求键守卫；新协程已在 `:248` 把 `boundLoading` 置 true 后，旧 `finally` 可将其覆盖为 false（新协程还在 400ms 防抖/查询中），导致加载文案提前消失、`submitEnabled = canEdit && !boundLoading` 提前可提交、`chooseBoundRoom` 的 `boundLoading` 门禁失效。其他四级列表 effect 没有 `finally`，仅此地存在该模式。 | S | 是 | 捕获本次 `account`/请求代次，`finally` 仅在仍匹配时清 `boundLoading`（或改用单独递增的 `boundQueryId`）。 |
| E-05 | 电费 | `ui/screens/life/ElectricScreens.kt:237-252`（`:247-250`）、由 `LaunchedEffect(Unit)` `:254` 启动 | `WalletScreen.loadWallet()` 的 `catch (e: AppError)` 后接无差别的 `catch (e: Exception)`，未先重抛 `CancellationException`。离开钱包页时 `LaunchedEffect(Unit)` 取消，若 `shower.wallet()` 在挂起处抛出取消，会被当成“钱包加载失败：…”写回 `error` 并 `finally` 改 `loading`（虽页面已销毁，但违背取消纪律，也影响复用/日志）。（充值仅打开外链弹窗 `:200-214`，无提交竞态。） | S | 是 | 在 `AppError` 前加 `catch (e: CancellationException) { throw e }`（与同文件 `ShowerRecordPager :472-473`、Electric 查询一致）。 |
| F-01 | 空闲教室 | `ui/screens/life/FreeClassroomsScreen.kt:166-186`（`:172-178`） | 楼栋列表 `LaunchedEffect(buildingReloadTick)` 只区分 `AppError` 与通用 `Exception`，通用 `catch` 会捕获 `CancellationException`：key 变化（快速连续重试）或离页取消后不重抛，旧协程继续把 `buildingsError` 写成“教学楼加载失败…”、清空 `buildings` 并执行 `:185 buildingsLoading = false`；旧协程的 `finally` 式收尾可能覆盖新请求的 `buildingsLoading = true`/错误态。 | P2 | 是 | 在 `catch (e: AppError)` 前加 `catch (e: CancellationException) { throw e }`（查询结果循环 `:247-249` 已正确处理，保持一致）。 |
| F-02 | 空闲教室 | `ui/screens/life/FreeClassroomsScreen.kt:198-202`（`:200`） | `sectionTimes = runCatching { jw.sectionTimes() }.getOrDefault(emptyList())` 用 `runCatching` 吞掉 `CancellationException`；离页取消后还会把空列表写回状态，且网络失败与取消、空响应都不可区分。 | S | 是 | 改用 `try { jw.sectionTimes() } catch (e: CancellationException) { throw e } catch (_: Exception) { emptyList() }`，必要时在失败时保留空态并提供重试。 |
| F-03 | 空闲教室 | `ui/screens/life/FreeClassroomsScreen.kt:223-245`；`data/remote/HttpBase.kt:108-118` | 日期/楼栋筛选变化时 `LaunchedEffect` 取消旧协程并整体重启 `pending` 查询，但底层 `executeText` 在 `withContext(Dispatchers.IO)` 里执行**阻塞** `newCall(request).execute()`，协程取消不会中断已发出的 OkHttp 请求（返回后 `withContext` 才抛取消，结果被丢弃）。因此快速切日期再切回、或在楼栋/全部之间切换时，同一 `(楼栋,日期)` 会同时存在旧请求与新请求，重复打到教务；并发 6 栋批查会放大为多倍流量。 | P2 | 否（中：需按 `(dm,date)` 做 in-flight 共享/真正 `Call.cancel()`） | 建议以 `(dm, date)` 维护 in-flight `Deferred` 或请求任务，同一键复用结果/任务；筛选切换只影响订阅展现，不重复发同键请求；条件允许时把 OkHttp `Call` 与协程取消挂钩。 |
| G-01 | 成绩 | `ui/screens/study/GradesScreen.kt:154-171`（`:159-165`） | 补考标记旁路 `LaunchedEffect(semesterDm, effective)` 用 `runCatching { jw.grades(..., effective = false, forceRefresh = true) }.getOrNull()`，会吞掉 `CancellationException`；且 `:165 rawFailCodes = ...` 提交前没有像主加载那样校验请求键。切学期/切口径时旧 effect 被取消，但 `jw.grades` 在阻塞 IO 返回后抛出的取消被 `runCatching` 当成 `null`，旧协程继续读**旧学期**原始成绩缓存并回写 `rawFailCodes`，若晚于新 effect 完成则会用旧学期的不及格课程码覆盖当前学期，导致当前学期课程错误出现/消失“补考”徽标。 | P2 | 是 | 显式 `catch (e: CancellationException) { throw e }`（不要用 `runCatching` 包挂起调用），并在写 `rawFailCodes` 前校验 `semesterDm`/`effective` 与捕获的键一致；或把 `rawFailCodes` 并入主请求键状态。 |
| G-02 | 成绩 | `ui/screens/study/GradesScreen.kt:240-260`（`:252`） | “查看最近有成绩的学期”扫描使用 `runCatching { jw.grades(candidate.dm, mode) }.getOrNull()` 吞掉 `CancellationException`。用户退页或切学期取消扫描后，若取消原因不是 `semesterDm != startDm`（例如离页），循环仍可能继续遍历剩余候选并在最后 `:259 messenger.info("其余学期暂无成绩")`；被取消协程没有及时停止。 | S | 是 | 捕获 `CancellationException` 并 `throw`，循环每轮用 `ensureActive()` 或显式取消判断；扫描结束提示仅在仍处于当前页面/起始选择时发。 |
| G-03 | 成绩 | `ui/screens/study/GradesScreen.kt:298-316`（`:302-304`、`:315`）、`load()` `:217-225` | 初始 `LaunchedEffect(Unit)` 里 `runCatching { jw.semesterList() }.getOrDefault(emptyList())` 吞掉 `CancellationException`。离页取消后仍继续写 `semesters` 并调用 `:315 load(force=false)`；`load()` 走全局 `launchUi`（`UiState.kt:18`，不随页面取消），会在离页后继续发起成绩网络请求并写已销毁页面的 `state`，浪费请求且可能触发全局提示。 | S | 是 | `semesterList()` 的取消先重抛；`load()` 是当前页面加载时改用组合内 `rememberCoroutineScope()` 的 `launch`，或至少在被取消后不启动新的全局请求。 |
| X-01 | 学习通 | `data/remote/xxt/XxtClient.kt:207-239`（`postForm` `:167-184`、CookieJar `:32-59`）；`data/repo/XxtRepository.kt:97-112` | `XxtClient.login` 直接向共享 `XxtCookieJar` 写入新账号的登录 Cookie，并在 `:234` 清空 `signatureCache`；而 `XxtRepository.login` 只有在 `:102 client.login` 与 `:103 client.checkLogin` 都完成后才在 `:104-108` 提交账号/密码并清空旧快照。若登录过程中退页取消（`HomeworkLoginScreen` 返回确认会销毁 `rememberCoroutineScope`）、或 `checkLogin()`/网络失败抛错，CookieJar 已经切到新账号而凭证仍是旧账号（或未绑定）且旧快照仍在。此后旧账号的下一次同步因 `cookieJar` 非空不会恢复旧 Cookie（`XxtRepository:135-137`），会直接用新账号 Cookie 拉取课程作业并写入**旧账号**缓存/快照；同时 `XxtClient.login` 登录前未清空旧 Jar，旧账号 Cookie 可与新账号混合导出。 | P1 | 否（中：需临时 CookieJar/旧会话快照与失败回滚） | 登录使用临时 `XxtCookieJar`/独立 `XxtClient`（或登录前导出旧 session、失败/取消恢复），确认 `login`+`checkLogin` 成功且凭证原子提交后再切换共享会话；`XxtClient.login` 提交成功路径前显式清理旧 Cookie/签名缓存，避免跨账号混合。 |
| X-02 | 学习通 | `data/repo/XxtRepository.kt:78-81`、`:114-127`、`:129-149`；`data/remote/xxt/XxtClient.kt:35-37`、`:263-273`；全局刷新 `ui/screens/today/TodayScreen.kt:430-493` | `logout()` 只在 `@Synchronized(this)` 内清会话/缓存，不走 `syncLock`、不取消在途同步任务；而 `checkAccount()`（`AccountHealth` 在 IO 并行调用）完全不走 `syncLock`，后台 Worker / 今天页全局 `launchUi` 刷新也不随退页取消。退登发生在 `ensureLogin()`（`:129-149`）的网络检查或自动登录期间时：`persistSession()`（`:123-127`）会把旧账号 Cookie 重新写回已清空账号的凭证；`ensureLogin` 的 `:139/:148 _sessionState.value = VALID` 会在 `logout()` 的 `NOT_BOUND` 之后覆盖为 VALID；在途 OkHttp 响应还可在 `client.clearSession()` 之后通过 `XxtCookieJar.saveFromResponse`（`:35-37`）把旧 Cookie 重新塞回内存 Jar。结果是退登后仍残留有效旧会话 Cookie/`VALID` 状态，后续再登录/切换账号可能串入旧会话数据。 | P1 | 否（中：需把退登/体检纳入同步串行或会话代次校验并取消在途任务） | 给学习通会话增加 generation/账号快照：`persistSession`/`_sessionState` 落写前校验当前账号与代次；`logout()` 与 `login()`/`checkAccount()`/同步统一通过 `syncLock`（或同代次 token）串行，退登时取消/作废在途同步与体检任务；`clearSession` 后忽略旧代次响应写 Cookie。 |
| X-03 | 学习通 | `data/remote/xxt/XxtClient.kt:32-39`、`:90-94`、`:130-134`、`:234`、`:270-273`、`:297-310`；`data/repo/XxtRepository.kt:78-81` 对比 `:170-176` | `XxtClient` 是共享单例，`XxtCookieJar` 用非线程安全 `LinkedHashMap` 且 `loadForRequest/saveFromResponse/clear/export` 无锁；`throttle()` 对 `lastRequestAt` 非原子读改写（并发请求可同时通过 600ms 间隔限制，绕过学习通限速）；`signatureCache` 同样是非线程安全 `mutableMapOf`，会与 `login/clearSession` 的 `clear()` 并发。`checkAccount()` 不持 `syncLock`，可与同步/后台 Worker 并发使用同一客户端，实际可触发上述数据竞争。 | P2 | 是 | CookieJar 与 `signatureCache` 改为 `ConcurrentHashMap`/加锁（或 `Mutex`），`throttle()` 用 `Mutex`/原子令牌串行计算并更新 `lastRequestAt`；同时让 `checkAccount` 与同步进入同一会话互斥。 |
| X-04 | 学习通 | `data/repo/XxtRepository.kt:157-172`、`:176-182`；调用方 `ui/screens/today/TodayScreen.kt:458`、`ui/screens/homework/HomeworkScreen.kt:230`、`:167` | `snapshot(refresh=false)` 在进入 `syncLock` **之前**读取缓存并判定 TTL（`:162-165`），随后才 `sync(onProgress)` 进入 `syncLock.withLock`（`:166-171`）。当今天页手动刷新正持有锁跑全量同步时，作业页 `ON_RESUME` 的 `snapshot(refresh=false)` 读到旧缓存，会在锁上等待；首个同步完成后第二个调用不会在锁内重查 TTL，而是再次执行一轮完整 `ensureLogin`+课程+作业+通知同步。Worker 的 `syncForReminders` 与手动同步同样有“排队后再全量跑一遍”的重复拉取放大。 | P2 | 是 | 在 `syncLock` 内对 `refresh=false` 再检查一次缓存新鲜度；如需合并强制刷新（`refresh=true`），可记录在途 `Deferred`/代次，让并发调用共享同一轮同步结果，而不是顺序重复整轮。 |
| X-05 | 学习通 | `data/repo/XxtRepository.kt:295-345`（`:299-312`）、提交 `:238-256` | `syncHomework` 对每门课单独 catch 并跳过失败课程，但只要有一门课成功就把 `updated = true`（`:312`），最终 `items` 只由成功课程拼成；提交时 `work = homework?.takeIf { ... it.updated }` 且 `items = work?.items ?: base.items`（`:252-254`）。因此部分课程拉取失败时，会用**不完整结果整体覆盖**上次完整快照，失败课程原有作业（含截止时间/提醒）从缓存和待办中消失，直到后续同步成功；背景同步同样触发。 | P2 | 是 | 记录失败课程标识，合并时对失败课程保留 `previous.items` 中对应项（并保留其 deadline/detail 元数据），仅用成功课程结果替换对应课程集合；或仅在全部课程成功时整体替换，部分失败走合并。 |
| X-06 | 学习通 | `data/repo/TodoRepository.kt:203-219`、`:404-424`；`data/repo/XxtRepository.kt:114-121` | `XxtRepository.logout()` 会清磁盘快照，但 `TodoRepository.lastGood` 进程内存快照未清；`localTodos` 的失败兜底把 `previous.items` 保留下来时只排除 `electric`、`exam`、以及部分 `progress`（`:211-214`），没有排除 `source == "xxt"` 的作业项。退登学习通后若今天页聚合时另一来源失败（离线/上游异常常见），旧的 `xxt_homework` 待办会被 `lastGood` 捡回并继续显示在今天页学习通入口上（`TodayScreen.kt:1706-1708` 将其合并进入口），属于退登后旧数据串入。 | P2 | 是 | `lastGood` 兜底过滤同时排除未绑定/已退登来源的项（至少 `item.source == "xxt"`），并在凭证变更/退登事件时清空或重建 `lastGood`；评价等无缓存来源也应按绑定/开关状态统一处理，避免同类残留。 |

## 3. 各领域详述（含「无问题」项）

### 3.1 电费

**已到位（无 P1）**
- 房间/余额请求键与取消：`ElectricScreens.kt:696-699` 注释与 `:742-787`、`:791-819` 两条 `LaunchedEffect` 以 `roomsTick`/`balanceTick`/`refreshKey` 和 `roomVerify` 为键，余额写回前校验 `currentRoom?.roomVerify == key`（`:804-816`），取消分支 `:778-779`、`:808-809` 先重抛；`:733-738` 手动刷新反馈只汇总一次。
- 用量明细请求键：`ElectricScreens.kt:1343-1422` 捕获 `startKey/endKey/tickKey`，成功/失败/`finally` 全部按键校验（`:1400`、`:1412-1420`），取消先重抛（`:1409-1410`）；滑块 `onValueChangeFinished` 只在松手提交（`:1476-1482`）。`electric.balance` 取单价失败被捕获但不影响用量主结果（`:1392-1398`）。
- 绑定向导写提交：`BindElectricScreen.kt:420-445` 的 `loading` 同步置位 + 防重入，`currentCoroutineContext().ensureActive()`（`:429`）阻止离页后导航；仓储层 `ElectricRepository.kt:462-523` `submissionLock` + `issued` + `inFlightSubjects` + `results` 幂等，先落盘 pending（`:474-489`），写请求与收尾包在 `NonCancellable`（`:490-517`），失败保守保留待核实记录（`:512-515`）；恢复只读 `getbindroom`（`:525-545`）。
- 请求上下文隔离：`ElectricRepository.kt:650-664` `withCurrent` 在请求前后校验账号/代次/customerCode/command，旧主体响应不能写缓存/状态；`setState` 失败静默丢弃旧代次（`:666-671`）。
- 充值：`ElectricScreens.kt:200-214` 仅二次确认后打开支付宝外链，无应用内网络提交，未发现充值并发/重复提交竞态。

**问题**：E-01（解绑可重复/无互斥，P2）、E-02（`roomsLoading` 旧 `finally` 覆盖新查询，P2）、E-03（全局 `launchUi` 解绑离页后收尾与新页不刷新，P2）、E-04（绑定学号 `boundLoading` 旧 `finally`，S）、E-05（钱包加载吞取消，S）。

### 3.2 空闲教室

**已到位（无 P1）**
- 日期快照与结果键：`FreeClassroomsScreen.kt:223-260` 启动时捕获 `queryDate = dateIso`（`:226`），`pending` 按 `(dm to queryDate)`（`:233`），结果/失败全部写回启动日期键位（`:245-253`），不读取可变 `dateIso`；已由 `FreeClassroomCancelContractTest` 锁定。
- 取消不落失败：查询子协程 `catch (e: CancellationException) { throw e }` 排在 `AppError/Exception` 前（`:247-249`），取消不会写入 `failures`。
- 结果按 `(楼栋, 日期)` 缓存（`:142-147`），`retryFailed` 只清当前日期失败键（`:267-270`），`refreshAll` 只在非加载态清当前日期并 bump 两个 tick（`:272-281`）。
- 筛选控件 `ClassroomFilters.kt` 仅本地草稿/选择回调，无网络请求与异步写回，**无问题**；日期/节次/楼栋切换本身只改状态，结果层按 `ClassroomQuery(dateIso, sections, buildingId)` 过渡（`:383-399`）各层使用自己的快照，未发现旧筛选结果覆盖新筛选展示。

**问题**：F-01（楼栋加载吞取消并覆盖新状态，P2）、F-02（节次时间吞取消，S）、F-03（取消不真正中断 OkHttp + 重启导致同键重复请求，P2）。

### 3.3 成绩

**已到位（无 P1）**
- 主加载竞态：`GradesScreen.kt:150-151` 保存 `loadJob`，`load()`（`:217-225`）先捕获 `requestKey = "$semesterDm/$effective"`、取消旧 Job 再 `launchUi { loadInner(force, requestKey) }`；`loadInner` 成功提交前校验当前键（`:203-205`），未绑定缓存回读校验键（`:195-198`）；`commitFailure` 先校验键（`:177-186`），失败保留快照并带 `failedMessage/failedAuth`。`GradesSwitchRaceContractTest` 已锁定成功/失败/刷新/自动找学期。
- 顶栏刷新：`refresh()`（`:264-295`）`refreshing` 同步守卫、保留快照、取消旧 Job、再次校验 `requestKey` 后才回报成功/失败，失败不把整页清空。
- 自动找学期：`openLatestGradedSemester()`（`:240-260`）记录 `startDm`，每轮检查 `semesterDm != startDm`（`:244`），提交候选前再次检查（`:248/:254`），不会把用户新选择改回去。
- 学期/口径切换统一由 `LaunchedEffect(semesterDm, effective)`（`:320-327`）触发一次 `load(force=true)`，避免回调与 effect 双触发（`:364-366`、`:448-454`）。

**问题**：G-01（补考标记旁路 stale 回写，P2）、G-02（自动找学期吞取消，S）、G-03（初始学期列表吞取消 + 全局加载，S）。

### 3.4 学习通

**已到位（主同步快照有串行与退登复核）**
- 同步串行：`XxtRepository.kt:50-51` `syncLock`，`snapshot/sync/syncForReminders`（`:157-182`）在互斥锁内执行，避免手动刷新、待办刷新与后台 Worker 同时写快照。
- 提交前复核绑定：`syncSources` 落盘段 `synchronized(this)`（`:238-277`）重新读 `isBound()`（`:239`），退登后不让旧同步直接写快照；失败/跳过的来源不参与投递（`:246-252`），基线/日志按来源分别维护。
- 页面侧取消：`HomeworkScreen.kt:155-207` `screen.refreshing` 同步防重入，`catch (e: CancellationException) { throw e }` 在 `AppError` 前（`:193-194`），离页 `rememberCoroutineScope` 取消；`HomeworkLoginScreen.kt:100-128` `runLoginSubmit` 对取消原样重抛（`LoginSubmitRunner.kt:46-47`），`loading` 禁用重复提交（`:161-165`）。
- 后台 Worker：`XxtHomeworkWorker.kt:49-62` 对取消重抛（`:52-53`），异常返回 false 等下一轮；`XxtRepository` 内部对取消分支均先重抛（`:212-213`、`:227-228`、`:301-302`、`:362-363`）。

**问题**：X-01（登录失败/取消后 CookieJar 已切新账号，P1）、X-02（退登与在途同步/体检并发回写旧会话，P1）、X-03（客户端共享可变状态非线程安全，P2）、X-04（锁外 TTL 检查导致并发重复全量同步，P2）、X-05（部分课程失败覆盖完整缓存，P2）、X-06（退登后待办 `lastGood` 残留旧学习通项，P2）。

## 4. 汇总

- **P1：2 条**（均在学习通会话/账号隔离）
  1. **X-01** 登录失败/取消后共享 CookieJar 已写入新账号 Cookie 且不回滚，旧账号凭证/快照继续使用新账号会话（`XxtClient.kt:207-239`、`XxtRepository.kt:97-112`）。
  2. **X-02** `logout()` 未与 `syncLock`/在途 `checkAccount`/后台 Worker 互斥，旧任务可在退登后回写旧 Cookie、`sessionState = VALID` 并重新种入 CookieJar（`XxtRepository.kt:78-81,114-127,129-149`、`XxtClient.kt:35-37`）。
- **P2：10 条**
  - 电费：E-01（解绑重复/无互斥）、E-02（`roomsLoading` 旧 `finally` 覆盖新查询）、E-03（全局 `launchUi` 解绑离页后收尾/新页不刷新）。
  - 空闲教室：F-01（楼栋加载吞取消）、F-03（取消不中断阻塞请求 + 同键重复拉取）。
  - 成绩：G-01（补考标记旁路旧学期 stale 回写）。
  - 学习通：X-03（共享客户端非线程安全）、X-04（并发重复全量同步）、X-05（部分失败覆盖完整缓存）、X-06（退登后 `lastGood` 残留旧学习通待办）。
- **S：5 条**：E-04（绑定学号 `boundLoading` 旧 `finally`）、E-05（钱包加载吞取消）、F-02（节次时间吞取消）、G-02（自动找学期吞取消）、G-03（初始学期列表吞取消 + 全局加载）。
- **Top 优先**：X-01（换号/登录失败后账号数据串入的根因，先做会话隔离/回滚）→ X-02（退登后旧 Cookie/状态复活，补齐注销与同步串行/取消）→ G-01（用户可见的当前学期“补考”徽标被旧学期覆盖，低风险可修）→ E-01 / E-02（电费解绑写请求重复与新查询 loading 误清，低风险可修）→ X-05（部分课程失败丢失已有作业/提醒，影响待办完整性）。
