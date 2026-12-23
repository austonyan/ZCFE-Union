---
title: ZCFE-Union 0.7.4 · 已知问题 / 延后项登记
date: 2026-12-20
status: 现行
tags:
  - 审计
version: "0.7.4"
---

# ZCFE-Union 0.7.4 · 已知问题 / 延后项登记

## 1. 开发分支的处理进展（2026-12-23）

以下变更发生在 v0.7.4 发布后。复测旧包时仍按[真机验收清单](audit-0.7.4-E3-device-acceptance.md)执行；下方计数保留发布时的口径。

- **R-01 / R-02**：应用进入前台时从服务端恢复预约；洗浴页和设备详情均弹启动确认，启动前再核对设备和预约有效性。冷启动、断网重试及双入口取消仍需真机复测。
- **X-03 / X-04**：账号体检、登录、退登与同步共用 `syncLock`；普通加载在锁内复检缓存，同一会话、相同来源范围的并发请求可共享一轮结果。
- **X-05**：同步失败的课程保留旧作业，成功返回空列表的课程清空旧作业。两项实现见 [XxtRepository.kt](../../app/src/main/java/com/union/campus/data/repo/XxtRepository.kt)。
- **X-06**：[TodoRepository.kt](../../app/src/main/java/com/union/campus/data/repo/TodoRepository.kt) 按来源保存成功结果，回退前核对账号与会话代次。复测时覆盖请求途中换号和退登。
- **E-03**：解绑成功先通知房间列表刷新，再检查原页是否仍在；离页后不在原页展示结果，提前重进的页面可观察到变更。
- **F-03**：同账号、同楼栋、同日期共享在途查询；最后一个等待者取消时中止底层请求。
- **DEF-D-5**：选课列表就地预览；独立页仍有导航注册及测试引用，保留。引用与回归证据见 [0.7.6 验收草稿](../record/record-acceptance-0.7.6.md)。

## 2. v0.7.4 登记范围

> 本文汇总 0.7.4 体验走查与边界/竞态复检中**本轮不修或延后处理**的条目，逐条给出 `file:line` 与原因，供后续版本排期与设计评审。收录项均来自下列六份仓库内文档，未新增未记录的判断：
>
> - [`docs/audit/audit-ux-0.7.4-SLIST.md`](audit-ux-0.7.4-SLIST.md)
> - [`audit-ux-0.7.4-walkthrough-A.md`](audit-ux-0.7.4-walkthrough-A.md) / [`audit-ux-0.7.4-walkthrough-B.md`](audit-ux-0.7.4-walkthrough-B.md) / [`audit-ux-0.7.4-walkthrough-C.md`](audit-ux-0.7.4-walkthrough-C.md)
> - [`docs/audit/audit-0.7.4-S2-boundary-static.md`](audit-0.7.4-S2-boundary-static.md)
> - [`docs/audit/audit-0.7.4-S3-race-scan.md`](audit-0.7.4-S3-race-scan.md)
>
> 路径均相对 `app/src/main/java/com/union/campus/`；行号以各来源文档记录为准。大字号基准为 `ui/theme/Theme.kt` 将 `fontScale` 夹在 `[0.8, 2.0]`，本文「2.0×」即该上限。

### 2.1 计数总览

| 分类 | 条目数 |
| --- | --- |
| U5 浅色 primary 对比度已知问题 | 4 |
| 延后到下一版（需设计/产品/较大改造） | 14 |
| 源码既有例外（不改，非缺陷） | 8 组 |

---

## 3. U5 浅色 primary 对比度已知问题（只登记，不改色值）

**背景：** 浅色主题下 `#007AFF`（primary）作小字号前景时对比度约 **4.0:1 < 4.5**（WCAG AA 正文阈值），涉及若干 primary 前景实例。**本轮不改 9 种子 / 18 配色体系**，仅在本文登记；如需修复应作为一次独立的主题配色评审统一处理，而非逐个改色值。

| # | 页面 / 位置 | 位置（file:line） | 实例说明 |
| --- | --- | --- | --- |
| U5-1 | Today · 课程时间 | `ui/screens/today/TodayScreen.kt:1361-1364`、`1409-1413` | 课程行时间 `timeText`（`footnoteStyle()` 13sp）以 `MaterialTheme.colorScheme.primary` 作前景，浅色约 4.0:1。 |
| U5-2 | Electric / UsageDetail · 电费/用量柱状图当前柱标签 | `ui/screens/life/ElectricBarChart.kt:136-139` | 当前选中柱摘要「12.20 · 1.23 度」用 `caption1Style()`（12sp），前景取 `barColor`，用量模式下即 `primary`；浅色约 4.0:1。 |
| U5-3 | FreeClassrooms · 空闲教室「今天 / 周几」日期 | `ui/screens/life/ClassroomFilters.kt:131-144` | 「今天」的 `dateText`（caption1 12sp）与 `weekday`（caption2 11sp）前景取 `accent = primary`，底为 `SurfaceLevel.Inset`；浅色约 4.0:1，小字号未达大字阈值。 |
| U5-4 | About · 关于页下载进度 | `ui/screens/me/AboutScreen.kt:720-725` | 更新面板「正在下载 N%」用 `footnoteStyle()`（13sp），前景 `MaterialTheme.colorScheme.primary`；浅色 4.0:1 < 4.5。 |

---

## 4. 延后到下一版（需设计 / 产品 / 较大改造）

### 4.1 S2 边界复检 · 预约锁定（P2，需设计）

| # | 条目 | 位置（file:line） | 原因（为何延后） |
| --- | --- | --- | --- |
| DEF-S2-1 | **R-01 预约锁跨进程恢复** | `data/repo/ShowerRepository.kt:72-74,78-83,572-577`；`app/UnionApp.kt:139,174-178`；`ui/screens/life/ShowerScreens.kt:230-237` | `activeSession` 会落盘并在启动 `restore()` 恢复，但**预约 `reservation` 只存在内存**，进程被系统回收后冷启动停在今天页、不显示预约锁定，直到用户主动打开洗浴页才恢复。修复需在启动路径做受控 `refreshReservation`（成功且未过期才落锁定页、网络失败保持现状不误锁），属启动期流程改造，需设计确认，P2 非安全绕过。 |
| DEF-S2-2 | **R-02 设备详情启动二次确认** | `ui/screens/life/ShowerDeviceScreens.kt:201-228`（对比 `ui/screens/life/ShowerScreens.kt:752-777`、`680-730`） | 从设备详情预约锁定页点「启动设备」直接 `performStart` 开洗，无「开始计费」二次确认；从洗浴页同一操作会先弹确认框，两条启动路径确认步骤不一致。统一走同一确认弹窗属交互一致性调整，**需产品确认是否要二次确认**，故延后。 |

### 4.2 S3 竞态再扫 · 中危竞态（需较大改造）

> 本轮 S3 的 **P1 = 2（X-01、X-02）作为热修复处理**，不在本文；下列为登记下一版的中危竞态项。

| # | 条目 | 位置（file:line） | 原因（为何延后） |
| --- | --- | --- | --- |
| DEF-S3-1 | **X-03 学习通共享客户端可变状态非线程安全** | `data/remote/xxt/XxtClient.kt:32-39,90-94,130-134,234,270-273,297-310`；`data/repo/XxtRepository.kt:78-81` 对比 `:170-176` | `XxtCookieJar`（`LinkedHashMap`）、`signatureCache`、`throttle()` 的 `lastRequestAt` 均无锁，`checkAccount()` 不以 `syncLock` 串行，真实可触发数据竞争。需把 CookieJar / 缓存改并发容器或加锁、`throttle` 串行化，并让体检与同步进入同一会话互斥，属并发架构改造，P2。 |
| DEF-S3-2 | **X-04 锁外 TTL 检查导致并发重复全量同步** | `data/repo/XxtRepository.kt:157-172,176-182`；调用方 `ui/screens/today/TodayScreen.kt:458`、`ui/screens/homework/HomeworkScreen.kt:230,167` | `snapshot(refresh=false)` 在进入 `syncLock` 前读缓存判 TTL，锁上等待后不再复检，会顺序再跑整轮 `ensureLogin`+课程+作业+通知同步；Worker 手动同步同样放大。需在锁内复检新鲜度并让并发调用共享同一轮同步结果，P2。 |
| DEF-S3-3 | **X-05 部分课程失败覆盖完整缓存** | `data/repo/XxtRepository.kt:295-345`（`:299-312`），提交 `:238-256` | `syncHomework` 单门课程失败被跳过，但只要有成功课程就 `updated = true`，最终用不完整 `items` 整体覆盖上次完整快照，失败课程的作业/截止/提醒从缓存与待办消失。需记录失败课程并保留其 `previous.items` 合并，P2。 |
| DEF-S3-4 | **X-06 退登后待办 `lastGood` 残留旧学习通项** | `data/repo/TodoRepository.kt:203-219,404-424`；`data/repo/XxtRepository.kt:114-121` | 退登清磁盘快照，但 `TodoRepository.lastGood` 进程内存快照未清，失败兜底过滤只排除 `electric`/`exam`/部分 `progress`，未排除 `source == "xxt"`，退登后旧作业待办会经 `lastGood` 继续显示在今天页。需在兜底过滤排除未绑定/已退登来源并随凭证变更清空重建，P2。 |
| DEF-S3-5 | **E-03 解绑提交走全局 `launchUi`，离页后收尾/新页不刷新** | `ui/screens/life/ElectricScreens.kt:828-853`；全局作用域 `ui/common/UiState.kt:16-18` | 解绑用进程级 `launchUi`（不随页面销毁取消），确认后立即离开会向已销毁页面状态与全局 messenger 写结果；重进电费页新实例可能先于旧解绑收尾查询且无自动重载。需改为仓库级幂等完成 + 由仓库状态/事件或返回时重读决定导航与提示，**低风险可修=否（中）**，P2。 |
| DEF-S3-6 | **F-03 取消不真正中断 OkHttp + 同键重复请求** | `ui/screens/life/FreeClassroomsScreen.kt:223-245`；`data/remote/HttpBase.kt:108-118` | `executeText` 在 `Dispatchers.IO` 执行阻塞 `newCall().execute()`，协程取消不中断已发出的 OkHttp 请求，快速切日期/楼栋会让同一 `(楼栋,日期)` 同时存在多份在途请求，6 栋批查放大流量。需按 `(dm,date)` 维护 in-flight `Deferred`/真正 `Call.cancel()`，**低风险可修=否（中）**，P2。 |

### 4.3 走查「登记」类设计项（需设计/产品确认）

| # | 条目 | 位置（file:line） | 原因（为何延后） |
| --- | --- | --- | --- |
| DEF-D-1 | **进度轨 5 标签 2.0× 换行策略** | `ui/prism/PrismProgressRail.kt:94-102` | 5 个标签各 `weight(1f)`、无 `maxLines`，2.0× 窄屏下「学习通」折两行、与其余单行标签高度不齐。统一两行 / 圆点+当前步 / 缩小属视觉取舍，**需设计定**。 |
| DEF-D-2 | **Academics「最近通知」首载失败无错误/空/重试态** | `ui/screens/study/AcademicsScreen.kt:128-138,348-368` | `noticesError` 仅用于手动下拉刷新的 toast，冷启动失败静默无反馈；是否在通知区补错误态/重试属产品确认。 |
| DEF-D-3 | **Progress 三列指标 2.0× 折行** | `ui/screens/study/AcademicProgressScreen.kt:437-444` | 「当前应修 / 已获学分 / 未获学分」三列各 `weight(1f)`，2.0× 下四字标签必折行、三位数数值亦易折，观感参差；改三列布局（列数或换行策略）属布局调整、非单点。 |
| DEF-D-4 | **StudentRecord 身份卡未走 Hero 语汇** | `ui/screens/study/AffairsScreens.kt:242-255` | 顶部身份卡用标准 `PrismCard`，与成绩/考试/选课详情的 `DetailHeroCard`（Hero 圆角+主色竖条+heading）不一致；统一会改变标题字阶观感（32sp→18sp），需设计确认是否纳入 Hero 语汇。 |
| DEF-D-5 | **ConfirmSelection 疑似残留独立页** | `ui/screens/study/CourseSelectScreen.kt:309-334` | CourseSelect 改为「点行就地弹 `PrismAlertDialog` 预览」后，本页仅剩 `DetailHeroCard` + 一个「返回课程列表」按钮，近乎残留；是否保留/移除属导航/产品决策。 |
| DEF-D-6 | **Homework 大字号 Hero / 行尾挤压（如仍残留）** | `ui/screens/homework/HomeworkScreen.kt:426-440,528-543` | 概览 Hero 右侧截止信息、作业行尾「截止 日期 时间」+箭头为不参与 `weight` 的固定宽元素，2.0× 下挤占标题列造成大比例省略。修复需重排行内信息（截止位置/权重/换行），属布局调整、非单点，登记后统一评估；若本轮已随其他改动消解则关闭此条。 |

---

## 5. 源码既有例外（不改，非缺陷）

以下为源码中**已登记并明确保留**的既有行为，属设计取舍或固定几何，不计为缺陷，本轮不动：

| # | 例外 | 位置（file:line） | 说明 |
| --- | --- | --- | --- |
| EX-1 | 课表网格密度 / 单节块触达 <48dp（D2/S37） | `ui/screens/study/TimetableScreen.kt:166-171`（`PrismFontScale.Grid` 锁字号） | 网格几何与字号锁定维持现状：行高 42-56dp×gridScale、时间栏 33/38dp、字号 9-13.5sp 按 dp 锁死、单节块触摸面积可 <48dp，为网格密度例外。 |
| EX-2 | `PrismRow` 标题/副标题 ≤2 行省略 | `ui/prism/PrismComponents.kt:391-393` | 2.0× 下长文案至多 2 行省略号，已登记行为。 |
| EX-3 | `PrismChip` 标签 1 行省略 | `ui/prism/PrismControls.kt:121` | 标签恒 1 行省略号，2.0× 窄屏长标签截断，已登记。 |
| EX-4 | `PrismValueChip` 数值 1 行省略 | `ui/prism/PrismControls.kt:227` | 数值恒 1 行省略号，2.0× 长数值截断，已登记。 |
| EX-5 | `PrismRecordTable` 行标题/明细 2 行省略 | `ui/prism/PrismRecordTable.kt:47` | 沿用 `PrismRow` 至多 2 行省略，已登记。 |
| EX-6 | 图表 / 节次表头固定字号（Q7） | `ui/screens/life/ElectricBarChart.kt:99-105,348-353`；`ui/screens/life/ClassroomComponents.kt:183` | 图表 180dp 绘图区与 20dp 轴带按 dp 算死、标签字号按 dp 反向锁 sp（有效字号可低于 11sp 下限）；节次数字固定方块同属豁免。 |
| EX-7 | 电费自定义行圆角 / 顶栏原生 `DropdownMenu`（R6） | `ui/screens/life/ElectricScreens.kt:356`、`:937` | 行圆角与 `PrismRecordRow` 连接式分组一致（裁剪不改变视觉）；顶栏小菜单保留原生 `DropdownMenu`。 |
| EX-8 | 我的页若干已校准边距 / 圆角 | `ui/screens/me/MeScreens.kt:145`（Tab 顶 8dp P03）、`:167`（品牌头像圆角 P18）；`ui/screens/me/CredentialScreens.kt:91-92,399-404`（Hero 遮罩 alpha）；`ui/screens/me/SettingsScreen.kt:390`（迷你预览圆角 P20）；`ui/screens/me/PrivacyScreen.kt:141`（双组无标题 P13/D5）；`ui/screens/me/AboutScreen.kt:371`（品牌卡数值 P04）；`ui/screens/me/HelpScreen.kt:275`（2dp 间距 P15）；`ui/screens/me/LicensesScreen.kt:50`（第三方 LibrariesContainer 边距 P12/D8） | 均为已校准视觉参数，保留。 |

---

## 6. 附：未纳入本文的项

- **S 级打磨项（22 条）** 属本轮可做的单点低风险改动，见 [`audit-ux-0.7.4-SLIST.md`](audit-ux-0.7.4-SLIST.md) 第一节，不在「已知问题/延后」范围。
- **S3 的 P1（X-01、X-02）** 作为本轮热修复处理，不登记为延后。
- **S3 其余 P2 低风险可修项（E-01、E-02、F-01、G-01）与 S 级项（E-04、E-05、F-02、G-02、G-03）** 见 [`audit-0.7.4-S3-race-scan.md`](audit-0.7.4-S3-race-scan.md)，非「需设计/较大改造」的延后项，按该文档排期处理。
