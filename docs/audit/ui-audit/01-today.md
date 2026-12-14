---
title: UI 审计 01 · 今日页 — 文案与动效统一性
date: 2026-12-10
status: 已完成
tags:
  - 审计
---

# UI 审计 01 · 今日页 — 文案与动效统一性

## 1. 审计范围

- 本模块文件（唯一计入问题数）：`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt`（全文 1805 行，已分段完整读毕；含中文字符串字面量粗搜约 85 处出现 / 77 个不同字面量）。
- 基线对照文件（只作对照，不计本模块问题）：
  - `app/src/main/java/com/union/campus/ui/prism/PrismMotion.kt`（241 行）：`PrismMotion` 时长令牌 `Instant 90 / Fast 140 / Quick 180 / Standard 220 / Emphasized 300 / Slow 500`（40–46 行）、`StandardEasing/Decelerate/Accelerate`（48–50 行）、`motion.tween/springSmooth/springSnappy` 与减少动效时统一 `snap()`（161–171 行）；`PrismSpec.tabEnter/pushEnter/pressDown/pressUp`（98–138 行）。
  - `app/src/main/java/com/union/campus/ui/prism/PrismTokens.kt`：`PrismSpace.Page=16.dp / Item=12.dp / Bottom=24.dp / RowHorizontal=16.dp`（30–49 行）。
  - `app/src/main/java/com/union/campus/ui/prism/PrismPress.kt`：按压规范为 `prismPressScale` 下按 0.985 + 全局 `LocalIndication` ink/tint（42、148–167 行），关闭动效时直接返回原 Modifier（156 行）。
  - `app/src/main/java/com/union/campus/ui/prism/PrismMessenger.kt`：结果触觉只由 `PrismSnackbarHost` 按 tone 播一次，页面不得再调 `haptics.*`（62–66、110–126 行）；宿主进/退场 `Quick/Fast`（165–166 行）。
  - `app/src/main/java/com/union/campus/ui/prism/PrismScreenState.kt`：默认空标题「暂无数据」（51 行）、默认重试钮「重试」（54 行）、刷新容器「只产生一种进度反馈」（71–73 行）、`updatedLabel` 走 `formatUpdatedAt`（33 行）。
  - `app/src/main/java/com/union/campus/ui/prism/PrismSkeleton.kt`：骨架扫光、关闭动效静态退化（52–65、76、86–87 行）、内部自带横向 16dp padding（127 行）。
  - `app/src/main/java/com/union/campus/ui/prism/PrismDialogActions.kt`：弹窗动作走统一组件（本页无弹窗，仅确认其确认/取消由组件收口）。
  - 另核 `PrismComponents.kt`（`PrismCard` 按压与颜色动画 109–128 行、`PrismNoticeBanner` 570–628 行）、`PrismPageHeader.kt`、`PrismRefreshButton.kt`（忙碌语义「正在刷新」64–66 行）、`PrismControls.kt:309`（`PrismLoadingBlock`）、`ui/common/UiState.kt:80`（`formatUpdatedAt`）、`core/TimeText.kt`（25–28 行统一时间格式），并全仓搜索刷新三件套、低电量、时间段、展开/收起、未绑定、加载中等同类写法作对照。

结论概览：文案问题 14 条（涉及约 40 处出现）、动效问题 6 条。本页令牌化基础好（见第 4 节基线做法），主要问题集中在「同一事件（失败 / 未绑定 / 加载 / 同步时间）在同页多套说法」与「列表动画覆盖不全、展开无过渡」。

## 2. 文案问题表

| 编号 | 位置（文件:行号） | 原文 | 类型 | 对照依据（全仓主流写法） | 严重度 | 建议统一写法 |
| --- | --- | --- | --- | --- | --- | --- |
| T01 | TodayScreen.kt:405；610–611；741；1488；1514；1546 | `刷新失败：…` / `课表更新失败`+`请检查网络后重试` / `更新失败` / `待办未加载：…` / `部分来源未更新：…` / `通知读取失败` | 同一「更新失败」事件同页 6 套表述与 3 种拼接（全角冒号 / 横幅标题+正文 / `·` 拼接） | Snackbar 三件套本身与 `ui/screens/life/LifeScreen.kt:184,188,192` 逐字一致（`已刷新`/`部分数据未更新`/`刷新失败：请稍后重试`）属基线；页面内主流横幅为 `ui/common/ScreenScaffold.kt:122`「刷新失败，显示上次内容」、`ui/screens/life/ElectricScreens.kt:753`「本次刷新失败，仍显示 … 的数据」 | 高 | 页内统一模板：`&lt;对象&gt;更新失败 · &lt;原因&gt; · &lt;HH:mm 更新&gt;`（对象：课表 / 电费 / 洗浴 / 待办 / 学习通通知）；Snackbar 保留现有三件套，勿再混入「未加载 / 读取失败」近义词 |
| T02 | TodayScreen.kt:742；1548；1554 | `最近成功 ${TimeText.time(updatedAt)}` / `显示上次同步 …` / `同步于 …` | 同一「上次成功时间」三种说法，且绕过统一助手 | `ui/common/UiState.kt:80` `formatUpdatedAt` = `${TimeText.time(ms)} 更新`；`PrismScreenState.kt:33` `updatedLabel` 即用此式；`ui/screens/homework/HomeworkScreen.kt` 页尾亦为「HH:mm 更新」式 | 中 | 三处全改走 `formatUpdatedAt(...)`：失败脚注 `更新失败 · 14:30 更新`、学习通失败 `通知读取失败 · 14:30 更新`、成功副标题以 `14:30 更新` 开头或用 `·` 衔接 |
| T03 | TodayScreen.kt:600–603；739；1316–1317；1543（触发条件 263–265） | `未绑定教务` / `绑定后显示…` / `去绑定`；`电费未绑定`；`洗浴未绑定`；`未绑定 · 点此绑定并查看通知` | 未绑定对象称谓（教务/账号/房间）与动词（绑定/登录）混用；洗浴在「未选区域」时被断言为「未绑定」 | 登录动词主流为「去登录」：`ui/common/GoLoginButton.kt:18` 默认文案 `去登录`，`ui/screens/study/AffairsScreens.kt:279,444` 同；未绑定说明式主流 `ui/screens/study/TimetableScreen.kt:723`「登录教务后查看课表」；生活页区分对象：`LifeScreen.kt:267–269`「未绑定房间 / 绑定本人宿舍后查看余额与用量」、`:339–341`「未连接账号或未选区域 / 登录洗浴账号并选择区域后…」。本页洗浴 `Unbound` 实际由 `orgArea.isBlank()`（263–265 行）触发，并不能证明账号未绑定 | 高 | 教务横幅改 `未绑定教务` 可保留对象，但正文与按钮对齐主流：`登录教务后查看今日课程…` + `去登录`；电费脚注改 `未绑定房间`；洗浴脚注改 `未选区域`（账号状态未知时写「未连接账号或未选区域」，与 LifeScreen:339 对齐）；学习通入口 `未绑定 · 点此绑定并查看通知` 改 `未绑定学习通 · 登录后查看通知` |
| T04 | TodayScreen.kt:915；917（对照 559、601、1285、1422） | `今日课程已结束` 紧邻 `今天没有课`；页标题 `今天`（559） | 同组页面状态标题内「今日 / 今天」混用 | 页名以「今天」为准：`ui/navigation/Routes.kt:36` Tab 标签 `今天`，本页标题 559 行同；桌面小组件同状态用「今天没有课」：`widget/TimetableWidget.kt:98` | 中 | 页标题保持 `今天`；Hero 空态二选一统一到「今天」：`今天没有课` / `今天的课已结束`（或二者皆改「今日…」并同步小组件，二选一全仓对齐） |
| T05 | TodayScreen.kt:243；364；405；611 | `电费余额未返回，稍后重试`（无「请」）；`请稍后重试`（364、405）；`请检查网络后重试`（611） | 语气助词「请」同文件内不一致；611 行在原因未知时断言「检查网络」 | 全仓兜底主流带「请」：`LifeScreen.kt:192`、`ui/screens/study/TimetableScreen.kt:547,730`、`ui/screens/study/AcademicsScreen.kt:137` 均为 `请稍后重试`；`ui/screens/me/AccountHealth.kt:46` 为「网络或服务暂不可用，稍后重试」（仅在确知网络/服务不可用分支） | 中 | 243 行改为 `电费余额未返回，请稍后重试`；611 行原因未知时不要断言网络，改用已有 `timetable.error` 或兜底 `请稍后重试`（仅确知断网分支才写检查网络） |
| T06 | TodayScreen.kt:613（动作 614）；649（动作 650）；1323；1493 | 横幅按钮 `重试`、过期周横幅按钮 `刷新`、生活脚注 `重试`、待办错误 `重试` | 同一动作（整页 `refresh()`）两种按钮动词：`重试`×3 处、`刷新`×1 处 | 失败重试钮主流默认 `重试`：`PrismScreenState.kt:54`、`PrismControls.kt:345`（`PrismErrorState retryText` 默认）；`刷新` 在全仓作页头/下拉动作名（本页 565 行刷新按钮） | 中 | 来源失败就地动作统一 `重试`；649 行「课表不是本周的」横幅按钮改 `重试`，或把该横幅归类为同步动作并全页统一（失败类一律重试、周次类一律刷新，二选一写清） |
| T07 | TodayScreen.kt:1422；1460；1466 | 章节标题 `今日待办 · ${visibleTodos.size}`（无量词、含学习通作业）；`还有 $hiddenCount 项` / `共 ${rows.size} 项`；按钮 `查看全部` / `收起` | 计数口径不一致（标题数含作业待办、展开行数不含，相差 1）；量词有无不一；`查看全部/收起` 动词不对称 | 对称对：`ui/screens/life/ElectricScreens.kt:1195` `展开全部` / `收起`；含计数式：`ui/screens/homework/HomeworkScreen.kt:837`「查看全部通知（还有 $n 条）」按钮内带数量与量词；学习通计数式见 `data/repo/TodoRepository.kt:156`「学习通 ${n} 项作业待交」 | 中 | 展开对改对称式 `展开全部` / `收起`（或按钮带计数 `查看全部（还有 N 项）` 并删左侧重复计数句）；章节标题计数与脚注统一口径：要么标题数=行数（排除已合并的学习通作业），要么标题不带数字 |
| T08 | TodayScreen.kt:1280；1282；1285；1303；1305；1306 | `电费 · 余量偏低`；`${kwh} 度` / `—`；`今日用量未知` 或 `今日 ${todayUse} 度`；`${idleNum} / ${totalNum}`；`空闲 · 排队 ${queueNum} 人` 或裸 `空闲`；`查看空闲设备与排队` | 生活速览与生活页同对象异口径：低电量独有「余量」一词且丢可执行提示；洗浴斜杠数值无单位/无对象读屏含糊；未知时电费丢单位改整句、与他页占位式不一致 | 生活页：`LifeScreen.kt:307`「剩余电量偏低 · 及时充值」、`ElectricScreens.kt:769`「剩余电量低于 $threshold 度」；洗浴：`LifeScreen.kt:364–365`「${idle} 个空闲」+「共 ${total} 个位置 · 排队 ${queue} 人」；未知占位：`LifeScreen.kt:302`「今日 — 度」保留单位结构 | 中 | 低电量标签对齐 `剩余电量偏低`（需要可执行性时副标题加「及时充值」）；洗浴数值改 `LifeScreen` 式带对象写法（`N 个空闲`，副标题 `共 N 个 · 排队 N 人`，无排队时写 `共 N 个 · 暂无人排队` 而非裸「空闲」）；今日用量未知与他页一致保留占位结构或统一整句，二选一 |
| T09 | TodayScreen.kt:890；1088；1084 | `${it.start} - ${it.end}`（半角连字符+空格，×2）；`第$it`（节次无「节」字） | 时间段分隔符自成一格；节次截断丢名词 | 全仓至少四式并存（跨页疑问）：课表页 `TimetableScreen.kt:1219`「${start} 至 ${end}」；课表设置 `TimetableSettingsScreen.kt:245`「${start} – ${end}」；挑选器 `ui/common/TimetableSchedulePicker.kt:109`「第 3 节 ${start}–${end}」；空闲教室 `FreeClassroomsScreen.kt:531`「${start}–${end}」 | 低 | 本页两处先统一为课表页主流的 `至`（读屏友好）：`08:00 至 09:40`；节次改 `第1-2节` 式（`第${sections}节`）；全仓分隔符待汇总阶段定一种并抽助手 |
| T10 | TodayScreen.kt:600–604 ↔ 913–921；646–649 ↔ 914、920 | 未绑定教务横幅与 Hero「课表未同步 / 查看本周课表」同屏重复；过期周横幅标题 `课表不是本周的`（646）与 Hero 同标题（914）同屏重复，副标题 `下拉刷新获取本周课程`（920）与横幅 `…下拉刷新即可同步`（647）同义双写 | 同一状态同屏双写、动作指引冲突（横幅指「去绑定」去课表页，Hero 指「查看本周课表」整卡亦去课表页；过期周既提示下拉刷新又整卡可点去课表页） | 本页自身单状态单入口原则：学习通作业已合并防双写（1413–1415 行）；他页状态横幅与主体内容分工见 `ScreenScaffold.kt:122` 失败横幅 + 保留内容式（横幅只报失败，内容区不再重复标题） | 中 | Hero 空态只保留一条信息：未绑定时 Hero 标题写 `未绑定教务`、副标题删或与横幅二选一；过期周时保留横幅（带 `重试` 钮）则 Hero 标题改为课程内容本身（如显示旧周首节课）或删副标题，避免同标题同指引双写 |
| T11 | TodayScreen.kt:837；876；915；1796–1799 | 倒计时兜底 `时间未知`（×2）；`今日课程已结束`（915）；`classProgress` 无作息时返回 `0.2f`（1796–1799） | 作息解析不出时（`computeCurrentNext` 1755–1763 行因时间为空返回 null）先写「时间未知」又断言「已结束」；进度以固定 20% 冒充 | 未知显式分支主流：`HomeworkScreen.kt:534–548` 对截止未知单列「未知 / 截止时间未知」不冒充临近状态；对照之下本页 1796–1799 行的 0.2f 无注释依据（1801–1803 行「最近一小时」轨道式对下一节尚有说明并归零，当前课的 0.2f 兜底则无说明） | 中 | 若 `todayCells` 非空但作息全为空，空态标题改 `今日课程时间未知`（与 837/876 行口径一致）；进度未知时返回 `0f` 或隐藏轨，不要固定 20%；若上游能保证作息非空则应删兜底并在代码注释写明保证点 |
| T12 | TodayScreen.kt:1474；1544 | `正在读取待办…`（带省略号 `…`）；`正在读取缓存`（无省略号、对象模糊） | 同页两处加载文案省略号有无不一致；「缓存」非用户对象词 | 块加载主流无省略号：`LifeScreen.kt:257`「正在读取余额」、`328`「正在读取空闲设备」；`PrismLoadingBlock` 各页标签如 `DetailScreens.kt:414`「考试安排加载中」均无省略号（带省略号式见 `BindElectricScreen.kt:642` 等，属跨页分裂，见第 5 节） | 低 | 两处统一无省略号且写明对象：`正在读取待办` / `正在读取学习通通知`（1544 行替掉「缓存」） |
| T13 | TodayScreen.kt:601；647；920 | `绑定后显示今日课程、上课提醒与考试倒计时`；`当前显示第 ${data?.week} 周 · 现在第 $weekNow 周，重新打开或下拉刷新即可同步`；`下拉刷新获取本周课程` | 较长完整说明句无句末句号，与全仓长句收尾式不一致（短提示无句号属主流，不计） | 长句主流带 `。`：`GradesScreen.kt:268`「登录已失效，显示上次成绩。重新登录后更新。」、`RemindersScreen.kt:93`「无法打开通知设置。请在手机设置中…允许通知。」；短 Snackbar 如 `已刷新`（本页 403）无句号为全仓主流 | 低 | 仅完整句子的横幅正文补句号（601、647 行）；短状态词/短提示维持无句号 |
| T14 | TodayScreen.kt（全文，如 579↔1781、402–405） | 全部界面字符串为 Kotlin 字面量（粗搜含中文约 85 处），如 `距上课 $minutes 分钟`/`即将上课` 在 579 行与 1781 行重复手写两遍 | 界面文案硬编码在屏幕文件，未走资源或统一文案助手；同文案重复拼接 | 全仓同病，非本页独有：`app/src/main/res/values/strings.xml:3–9` 仅 app 名与 4 条小组件字符串，全仓 `stringResource`/`R.string` 搜索为 0 处；但本页内 579 行与 `countdownText` 1781 行已是可当场收口的重复 | 低 | 不要求本页单独资源化（须全仓统一决策，见第 5 节）；本页内先收口重复拼接：上课提醒横幅（579 行）改调用既有 `countdownText(nextInfo, nowTick)`，删第二份手写 `距上课…分钟` |

补充存疑（不计入上表）：`TodayScreen.kt:754–780` 的 `TodayPageHeader` 私有组件全仓仅此一处定义、无调用点（搜索仅命中定义行），其居中「周X」大标题与实际使用的 `PrismPageHeader`（558–574 行）是两套页头文案路径；属死代码，是否删除留汇总阶段确认（见第 5 节）。

## 3. 动效问题表

| 编号 | 位置（文件:行号） | 原文（动画参数原文） | 类型 | 对照依据（全仓基线） | 严重度 | 建议统一写法 |
| --- | --- | --- | --- | --- | --- | --- |
| M01 | TodayScreen.kt:597–617；618–622；643–652（缺失）对照 569–573、586–590、635–639、659–663、687–691、707–711 | 已有 6 项均为 `fadeInSpec = motion.tween(PrismMotion.Quick), placementSpec = motion.springSmooth(), fadeOutSpec = motion.tween(PrismMotion.Fast)`；未绑定横幅（599–605）、失败横幅（609–615）、骨架（621）、过期周横幅（645–651）四项无任何 `animateItem` | 列表项出现动画覆盖不全：同层级横幅/骨架啪地插入与消失，邻居却淡入淡出 | `HomeworkScreen.kt:669,704,719,732,744,790,852` 逐项 `animateItem`；令牌出处 `PrismMotion.kt:41–42,65–66`、`PrismMotionConfig:161–171`（Quick=180ms、Fast=140ms、关闭动效 snap） | 中 | 抽页面级 `val lazyItemModifier = Modifier.animateItem(fadeInSpec=motion.tween(PrismMotion.Quick), placementSpec=motion.springSmooth(), fadeOutSpec=motion.tween(PrismMotion.Fast))`，全部 Lazy item（含横幅、骨架）统一挂载 |
| M02 | TodayScreen.kt:1412；1440–1453；1465–1466 | `var expanded by remember` 切换后行列直接增减；全文 `AnimatedVisibility`/`animateContentSize` 搜索 0 处 | 待办「查看全部 / 收起」展开无高度动画，卡片瞬间跳高 | `HomeworkScreen.kt:753,758,807,813` 展开详情用 `.animateContentSize(motion.tween(PrismMotion.Quick))`；`GradesScreen.kt:592` 同类分段收放走 `animateContentSize` | 中 | 待办卡内容容器加 `.animateContentSize(motion.tween(PrismMotion.Quick))`（经 `rememberPrismMotion()` 取令牌，关闭动效自动 snap），或新增行用 `AnimatedVisibility(fadeIn+expandVertically(Quick))` 配合 M01 的 `animateItem` |
| M03 | TodayScreen.kt:828；866；906；950–965（进度轨），489–496 秒级时钟 | 三态分支 `if (current)…else if (next)…else…` 直接替换；`HeroProgress` 以 `fillMaxWidth(progress)` 每秒直写宽度（`delay(1_000L)`，494 行），无动画规格、无 `motion.enabled` 判断 | Hero 状态切换（分钟级事件）无过渡；秒级进度在减少动效模式下仍每秒跳变 | 状态切换基线：`ScreenScaffold.kt:188–197`、`HomeworkScreen.kt:211–219` 用 `AnimatedContent + fadeIn(Quick) togetherWith fadeOut(Fast)`；减少动效基线：`PrismSkeleton.kt:76,86–87` 关闭时静态、`PrismPress.kt:156` 关闭时不缩放。注意：每秒倒计时数字不加动画、只保 `tnum` 为既定克制线（本页 988、1005 行已做），不建议给秒级数字加补间 | 低 | 仅状态分支与倒计时文案（分钟粒度变化时）走 `AnimatedContent`（Quick/Fast，经 `rememberPrismMotion()`）；秒级进度轨保持不动画但在 `!motion.enabled` 时按分钟取整或冻结，避免减动效下每秒跳宽 |
| M04 | TodayScreen.kt:621；1282–1306；1474；1544 | 课表加载：`PrismSkeletonList(rows = 4)`；电费/洗浴加载：数值 `—` + 副标题 `查看余额与用量` / `查看空闲设备与排队`（与空态/未绑定不可区分、仍可整格点击）；待办加载：纯文字 `正在读取待办…`；学习通加载：副标题 `正在读取缓存` | 同页四来源加载反馈四种呈现，两种「加载中」分别伪装成空态与纯文字 | 统一基线：整页/块级骨架 `PrismSkeletonList`（`PrismSkeleton.kt:114–160`）、块加载 `PrismLoadingBlock`（`PrismControls.kt:309–337`）；生活页同两格：`LifeScreen.kt:255–263,326–334` 加载时显示 `正在读取余额`/`正在读取空闲设备`、`—` 且 `onClick = null` | 高 | 电费/洗浴加载副标题改 `正在读取余额` / `正在读取空闲设备` 并在加载中禁点（对齐 LifeScreen）；待办加载改 `PrismLoadingBlock(label = "正在读取待办")` 或骨架行，与横幅文字行不再混杂（文案省略号问题见 T12） |
| M05 | TodayScreen.kt:1036–1050；1440–1453 | 课程行、待办行均在 `Column` 内 `forEach/forEachIndexed` 平铺，非 Lazy item | 内层行无逐项出现动画，仅外层整块淡入（659、707 行），数据到达时整组行同时出现 | 逐项动画基线：`HomeworkScreen.kt:669–852` 每项 `animateItem`，`ClassroomComponents.kt:218,228,246` 同；整块淡入为克制式亦可见于本页分组 | 低 | 可接受整块淡入则保持，但须与 M02 展开动画二选一收口：若加 `animateContentSize` 则行块级淡入可保留；此处仅登记粒度不一致，不建议为四行列表强行逐项错峰 |
| M06 | TodayScreen.kt:552–553；1102；1351 对照 1568、1643 | `PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp)`、`Arrangement.spacedBy(12.dp)` 字面量；课程行/生活格横向内边距 `14.dp`，学习通行/待办行 `16.dp` | 间距未走 `PrismSpace` 令牌（值相同但引用缺位）；同页卡内行横向对齐基准 14dp 与 16dp 并存 | 令牌：`PrismTokens.kt:30`（Page 16）、`36`（Item 12）、`46`（Bottom 24）、`49`（RowHorizontal 16）；使用方例：`LifeScreen.kt:211–212`（`PrismSpace.Page/Item`）、`241`（`PrismSpace.Bottom`） | 低 | 列表容器边距改引 `PrismSpace.Page/Item/Bottom`；行横向内边距统一 `PrismSpace.RowHorizontal`（16.dp），课程行与生活格由 14.dp 收到 16.dp 对齐待办行 |

附带确认（不单列）：骨架横向缩进叠加——`PrismSkeleton.kt:127` 骨架自带 `padding(horizontal = 16.dp)`，本页 LazyColumn 已有 16.dp 内容边距（552 行），骨架实际缩进 32dp、比其余内容窄一圈；但全仓同式（`ElectricScreens.kt:168+172`、`HomeworkScreen.kt:227`）亦然，属组件级问题，列入第 5 节不计本模块账。

## 4. 做得统一、可作全仓基线的做法

1. **列表动画全部走令牌且参数一致**：6 处 `animateItem(fadeIn=Quick, placement=springSmooth(), fadeOut=Fast)` 字面重复但值全对（569–573、586–590、635–639、659–663、687–691、707–711 行，均经 165 行 `rememberPrismMotion()`），关闭系统动画时自动 `snap()`（`PrismMotion.kt:161–171`）；全文无任何硬编码 `tween/spring` 毫秒参数（494 行 `delay(1_000L)`、485 行分钟对齐均为时钟轮询，非动画规格）。
2. **页面转场不自造**：本页无自写 `EnterTransition`，Tab 进入走导航层 `PrismSpec.tabEnter`（`app/UnionApp.kt:760–762` 引用 `PrismMotion.kt:98–109`，210ms 减速淡入 + 0.98 微缩放，`animationsEnabled` 时才挂载），与 `PrismScreenState` 的「一种进度反馈」口径一致。
3. **按压反馈路径正确**：四组手写可点行（课程行 1095–1101、生活格 1344–1350、学习通行 1561–1567、可点待办行 1629–1635）统一 `prismPressScale(interaction)` + `clickable(indication = LocalIndication.current)`，与 `PrismCard` 内部（`PrismComponents.kt:119–128`）同式；Hero 与横幅整卡点击走 `PrismCard/PrismNoticeBanner` 自带按压与容器色 `animateColorAsState(Standard)`（109–113 行）；没有跳转目标的待办行不挂按压、不显箭头（1627–1638、1669–1677 行）。
4. **刷新反馈不双响、忙碌语义单一来源**：下拉（542–546 行 `PullToRefreshBox`）与页头按钮（562–567 行 `PrismRefreshButton`）共用同一 `refreshing`；刷新结论只发 Messenger 一次、不自调触觉（400–406 行注释明示），遵守 `PrismMessenger.kt:62–66,110–126`「触觉只由宿主播一次」；按钮忙碌时自带「正在刷新」状态描述（`PrismRefreshButton.kt:64–66`），本页只给稳定标签「刷新」不按状态改名。
5. **刷新结果三件套与生活页逐字对齐**：`已刷新`（403）/ `部分数据未更新`（404）/ `刷新失败：${firstError ?: "请稍后重试"}`（405）与 `LifeScreen.kt:184,188,192` 一致，仅「一次都没请求」分支文案不同（见 T05 相邻问题，402 行 vs LifeScreen:181「请先绑定账号」）。
6. **各来源失败保留内容、就地重试**：课表失败横幅（607–616 行）、生活脚注失败+最近成功时间+重试（1312–1324 行）、待办失败保留旧行并标「部分来源未更新：…」（1511–1520 行），与 `UiState.kt:37–40`「Ready 可带 failedMessage 并存」契约同向；待办空态严格区分加载/失败/真空（1472–1508 行），不把失败说成「暂无待办」。
7. **数字与单位间距主流对齐**：`${kwh} 度`（1282 行）与 `LifeScreen.kt:299`、`ElectricScreens.kt:711` 同式；`距上课 $minutes 分钟`（579、1781 行）数字与单位均半角空格；`排队 ${queueNum} 人`（1305 行）与 `LifeScreen.kt:365` 同式；倒计时与时段数字统一 `tnum`（988、1005、1123、1168 行），秒级刷新只动进度轨不动数字字形（1784–1789 行只出分钟粒度文本）。
8. **时间文本走统一助手**：页头副标题 `周X · yyyy.MM.dd`（1702–1703 行经 `TimeText.date`）、同步时间均经 `TimeText.time`（742、1548、1554 行）取 `HH:mm`，符合 `TimeText.kt:14–21` 基准（问题只在前缀词，见 T02）。

## 5. 跨页疑问（留汇总阶段跨页比对，本模块不下结论）

1. **下拉指示与页头按钮的双重进度**：本页 `PullToRefreshBox`（542 行）+ `PrismRefreshButton`（562 行）与生活页 `LifeScreen.kt:201,219` 同式，刷新时两处同时呈现（下拉圈 + 按钮旋转）。`PrismScreenState.kt:71–73` 文档要求「只产生一种进度反馈」——全仓是否应改 `PrismRefreshContainer` 并只留其一？
2. **骨架自带 16dp 横边距的双重缩进**：`PrismSkeleton.kt:127` 与调用方容器边距叠加（本页 552+621 行、钱包页 `ElectricScreens.kt:168+172`、作业页 `HomeworkScreen.kt:227`）。组件应去掉内边距由调用方控制，还是骨架改满宽由外层统一？
3. **刷新三件套的代码重复与首分歧**：Today（401–406 行）、Life（179–194 行）、课表（`TimetableScreen.kt:547,554`）三份手写聚合；仅 attempted==0 分支 Today「没有可刷新的数据源，先绑定账号」 vs Life「请先绑定账号」。是否抽共用刷新反馈助手（返回 attempted/succeeded/failed 后统一发声）？
4. **加载省略号全仓分裂**：无省略号派（`PrismLoadingBlock` 各标签、`LifeScreen.kt:257`）vs 带省略号派（`BindElectricScreen.kt:642,655,668,681`「园区加载中…」）。本页 T12 只是其中一块。
5. **时间段分隔符四式并存**：`至`（课表页）、`–`（设置/挑选器/空闲教室）、` - `（本页）。需定一种全仓格式并抽 `TimeText` 级助手（含「第N–M节」节次式，见 T09）。
6. **展开动词全仓两派**：对称派 `展开全部/收起`（电费）、计数派 `查看全部通知（还有 N 条）`（作业）、本页 `查看全部/收起`；且展开动画亦两派（作业/成绩有 `animateContentSize`，本页无）。汇总时定统一动词对 + 统一是否带计数。
7. **字符串资源化与否**：全仓 `strings.xml` 仅 5 条、`stringResource` 0 处。本页约 85 处硬编码与全仓同病；若不做资源化，至少需一份「状态模板表」（失败/未绑定/同步时间/空态）收口，汇总阶段建议先定模板后全仓替换。
8. **死代码 `TodayPageHeader`**（754–780 行）：无调用，与现行 `PrismPageHeader` 并存两套页头样式；确认后删除或改作大字号备选？
9. **每秒进度轨的减动效口径**：既定方针「每秒倒计时不动画、只保 tnum」（`docs/redesign/redesign-ui-polish-direction.md:293,318`），但本页进度轨在减少动画设置下仍每秒跳宽（494、961 行）。全仓秒级指示（洗浴预约倒计时等）是否统一冻结口径，需要汇总确认。

## 6. 自查记录

已回读源码复核行号（≥5 条）：569–573、586–590（animateItem 参数）、597–621（横幅/骨架缺动画）、646–650（过期周横幅与刷新钮）、739–743（`problemNote` 三件套原文）、1280–1306（生活格数值与副标题）、1422 与 1460–1466（待办标题/计数/按钮）、1543–1555（学习通副标题三式）、1796–1799（0.2f 进度兜底）均与报告引用一致。
