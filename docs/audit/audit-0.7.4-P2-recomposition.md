---
title: ZCFE-Union 0.7.4 · P2 今天/课表/成绩三页重组与绘制热点复核（只读）
date: 2026-12-20
status: 已完成
tags:
  - 审计
version: "0.7.4"
---

# ZCFE-Union 0.7.4 · P2 今天/课表/成绩三页重组与绘制热点复核（只读）

- 性质：**纯静态复核**。仅阅读源码 + grep 定位，未改源码、未构建、未 commit。
- 日期：2026-12-20
- 基准：路径相对 `app/src/main/java/com/union/campus/`；行号以本次阅读为准。
- 范围：
  1. 今天页 `ui/screens/today/TodayScreen.kt`（Hero / 课程行 / 生活速览 / 待办聚合）
  2. 课表页 `ui/screens/study/TimetableScreen.kt`（网格 / 周切换 / 课程块绘制；含班级选择抽屉相关派生）
  3. 成绩页 `ui/screens/study/GradesScreen.kt`（列表 / GPA 标尺 / 趋势分布与补考标记）
  4. 共享参考（只读不改）：`ui/prism/PrismMesh.kt`、`ui/prism/PrismComponents.kt`、`ui/prism/PrismEdge.kt`、`ui/prism/PrismShadow.kt`、`ui/prism/PrismShape.kt`、`ui/prism/PrismCourseColors.kt`、`ui/prism/PrismGpaRuler.kt`、`ui/common/SharedTransition.kt`
- 分级：
  - **P1**：明显卡顿 / 每帧分配或每帧重组 / 高频（≥1 Hz）扩大到整页根作用域的重组
  - **P2**：可优化（重复派生、重复测量、额外分配、范围过宽的重组）
  - **S**：微调（小对象分配、可读性/一致性、低收益去重）
- 编译前提：Kotlin 2.4.21 + Compose 编译器插件（强跳过默认开启）。下文对「强跳过可能缓解下游 Lazy 项」的判断已按该前提注明，未把它当作可依赖的免疫。
- 结论速览：**P1 = 4，P2 = 12，S = 14，合计 30 条**；其中**低风险可直接改 22 条**。

## 1. 三页覆盖结论

| 页面 | 覆盖文件 | 覆盖结论 |
| --- | --- | --- |
| 今天页 | `TodayScreen.kt`（2053 行，全读） | 结构已较克制：LazyColumn 所有 item 显式稳定 key（`header`/`todos`/`todayCourses`/`life` 等），`scheduleOf`、`courseGroups`、`visibleTodos` 已 `remember`，Hero mesh painter 已 remember。**主要问题是 `heroTick` 在页面根作用域读取**（`TD-1`，P1）：上课期间每秒根重组并让 Hero 卡的 `prismEdge`/`prismMeshBackground` 绘制缓存失效，与代码注释「范围限制在 Hero 一张卡内」不符。其次为每课程行 `BoxWithConstraints` 子组合（`TD-2`）与若干小派生未 remember（`TD-3`~`TD-6`）。未使用 haze/blur。 |
| 课表页 | `TimetableScreen.kt`（2468 行，全读）、`PrismDragSnap.kt`、`domain/TimetableSchedule.kt`（参考） | 拖动手势热路径设计正确：位移只在 `graphicsLayer` 绘制块与 `derivedStateOf liveWeek` 中读取，拖动每帧不重组网格；`WeekSlideSlot` 用普通字段避免任务起停触发重组。**最大热点是三周页面常驻并排组合**（`TT-1`，P1）：非 Lazy 的完整网格 ×3，跨周淡变时新旧两层叠加最多 6 张网格同时组合；其次 `nowTick` 进入所有三页导致每分钟三页全量重算（`TT-2`），以及 `TimetableGrid` 几何/派生/每块课程解析未缓存（`TT-3`、`TT-4`）和 `WeekSwitcher` 每次重组同步测量文本（`TT-6`）。 |
| 成绩页 | `GradesScreen.kt`（985 行，全读）、`PrismGpaRuler.kt`、`SharedTransition.kt` | 分组结果与分布已 `remember`，`filterGrades` 空条件零拷贝。**主要热点是 `arrowAngle` 在 `GradesContent` 作用域读取**（`GR-1`，P1）：折叠箭头 spring 每帧重组整个成绩内容（含 GPA 尺、账本、所有分组与全部 GradeRow），且 `animateContentSize` 与 `AnimatedVisibility` 两套高度动画叠加；另 `PrismGpaRuler` 指针动画同样每帧重组整卡（`PR-1`，P1）。列表整表 eager 组合（`GR-3`）与进入页面强制额外拉原始成绩（`GR-4`）为 P2。 |
| 共享绘制件 | `PrismMesh.kt`、`PrismComponents.kt`、`PrismEdge.kt`、`PrismShadow.kt`、`PrismShape.kt`、`PrismCourseColors.kt` | `PrismGradientPainter` 已按 size 缓存 linear/radial shader 并复用 `Paint`，`PrismGroupedList` 已有路径缓存/测量行缓存，`PrismMotionConfig` 六格 spec 预建并缓存——均为正向实现。需关注：`prismEdge`/`prismInset`/`prismMeshBackground` 的 `drawWithCache` 在宿主重组时仍会因 lambda 重建而失效（`PR-2`）；`PrismShape.createOutline` 每次重建 `RoundedPolygon`+`Path`（`PR-3`）；`prismCoursePalette` 每次调用分配两张 6 元 `List<Pair>`（`PR-4`）。 |

## 2. 逐条问题清单

### 2.1 今天页（Today）

| 编号 | 页面 | 位置（file:line） | 现象 | 级别 | 低风险可改 | 建议 |
| --- | --- | --- | --- | --- | --- | --- |
| TD-1 | 今天 | `ui/screens/today/TodayScreen.kt:211,587,614-621`（Hero 传参 `:794-817`，注释 `:210`） | `heroTick` 是每秒写入的 `mutableLongStateOf`；`val heroNow = ... maxOf(heroTick, nowTick)` 在 `TodayScreen` 根组合作用域读取，因此**正在上课且允许动效时整页根每秒重组**。Hero 每秒收到新 `now`：`NextClassHero` → `PrismCard` 重组使 `prismEdge`/`prismMeshBackground` 的 `drawWithCache` 缓存失效并重建 `Outline`/`Brush`/`Path`；`HeroProgress` 的 `fillMaxWidth(progress)` 每秒触发布局重排。强跳过可让下游 Lazy 项部分跳过，但根派生（`hasUnknownClassTime`、`classReminder`、`todaySubtitle` 等）仍每秒重跑，且与 `:210` 注释「范围限制在 Hero 一张卡内」不符。 | P1 | 否（需调整状态归属） | 把 `heroTick` 的持有与读取下沉到 Hero 内部（或向 Hero 传 `State<Long>`/读取 lambda，根只读分钟级 `nowTick`）；进度条改 `drawBehind`/`Canvas` 按 progress 画矩形，不靠 `fillMaxWidth` 重排。收益：上课期间每秒根重组归零，仅进度条层重绘；风险：中（Hero 签名与进度绘制调整，需回归减少动效分支）。 |
| TD-2 | 今天 | `ui/screens/today/TodayScreen.kt:1343` | `TodayCourseRow` 每行使用 `BoxWithConstraints` 判断窄屏/大字号，每门今日课程创建一个 `SubcomposeLayout` 子组合；分钟 tick、刷新、待办展开等导致页面重组时逐行重建子组合。今日 5-10 门课时成本线性放大。 | P2 | 否 | 把宽度/字号判断上提到 `TodayCourseGroup` 的一次 `BoxWithConstraints`（或由外层传入 compact 布尔），行内只做 `if (compact)` 布局。收益：每行省一次子组合与约束回调；风险：中低（需确认 `pageWidth()` 限宽与分屏宽度取值一致）。 |
| TD-3 | 今天 | `ui/screens/today/TodayScreen.kt:532-537` | `hasUnknownClassTime` 每次重组遍历 `todayCells` 并逐门调用 `SemesterCalc.timeToMillisToday`，未 `remember`；分钟 tick/任意状态变化都会重算。 | S | 是 | 改为 `remember(scheduleOf, nowTick) { ... }`，或直接并入 `resolution` 派生。收益：小（去重遍历与时间换算）；风险：低。 |
| TD-4 | 今天 | `ui/screens/today/TodayScreen.kt:1933-1934` | `todaySectionsText` 每次调用新建两个 `Regex`（`\s*[-–至]\s*`、`\s*[·,，、]\s*`）；每个课程行每次重组都会调用。 | S | 是 | 提升为文件顶层 `private val` 常量（与 `TimetableScreen.kt:2426/2429` 做法一致）。收益：消除每行每次重组的 Regex 编译；风险：极低。 |
| TD-5 | 今天 | `ui/screens/today/TodayScreen.kt:675,704,1949-1950` | `todayDate = remember(nowTick) { LocalDate.now() }` 每分钟重建一次日期对象；`todaySubtitle(today, nowTick)` 每次重组调用 `TimeText.date(now)` 重新格式化日期，尽管两者都只按「天」变化。 | S | 是 | 用按天稳定的 key（如 `nowTick / 86_400_000L`，注意本地时区边界）缓存 `LocalDate` 与页头日期文案；收益：每分钟少一次日期解析/格式化；风险：低（跨零点/时区需用本地日界，不可简单用 UTC 毫秒除法，建议 `LocalDate.now()` 结果做相等键）。 |
| TD-6 | 今天 | `ui/screens/today/TodayScreen.kt:1715-1719,1720` | `TodayTodoSection` 每次重组重新 `filter`/`filterNot` 生成 `homeworkTodo`、`rows`、`shown` 新列表，并 `joinToString` 拼错误文案；分钟 tick（`now` 变化）与待办刷新都会触发。 | S | 是 | `rows`/`shown` 用 `remember(visibleTodos, expanded)`，`homeworkTodo` 用 `remember(visibleTodos)`，`errorText` 用 `remember(todos.errors)`。收益：小（减少每次重组列表与字符串分配）；风险：低。 |

### 2.2 课表页（Timetable）

| 编号 | 页面 | 位置（file:line） | 现象 | 级别 | 低风险可改 | 建议 |
| --- | --- | --- | --- | --- | --- | --- |
| TT-1 | 课表 | `ui/screens/study/TimetableScreen.kt:880-964`（三页循环 `:914-960`，`graphicsLayer` `:918-921`） | 当前周前后三页始终同时组合：每页都是完整 `TimetableGrid`（非 Lazy：10 节时间栏 + 每节网格线 + 所有课程块与 Text），即使邻页在屏外（仅靠 `translationX` 平移）也照常组合、测量并保留 RenderNode。周跳（`weekTransitionToken++`：跨多周按钮、返回本周、换班、刷新模式）触发 `AnimatedContent` 淡变时旧层与新层同时存在，每层 3 张网格 → **最多 6 张完整网格同时组合**；首次进页也会一次组合 3 张。 | P1 | 否 | 邻周内容按需组合：仅在 `weekOffsetState` 非 0（拖动/吸附中）或页面切换动画进行中组合邻周网格，静止时邻页只保留占位容器；或在 `graphicsLayer` 旁加 `derivedStateOf` 门控。收益：首屏/周跳/返回本周的组合与测量量降到约 1/3（少 ~100+ 文本节点与 2 套网格），显著降低掉帧；风险：中（拖动开始时需在同一帧或首帧尽快组合邻页，可能出现 1 帧占位；需回归滑动可见性）。 |
| TT-2 | 课表 | `ui/screens/study/TimetableScreen.kt:891,947-955,1672-1683` | `nowTick` 被放进 `TimetableWeekContent` 并传给全部三页 `TimetableGrid`；每分钟 tick 使 `AnimatedContent` 的 targetState 变化，**三张网格全部重组**。但 `TimetableGrid` 中 `nowTick` 只在 `isCurrentWeek` 为真时用于 `today` 高亮与「现在」线（`:2020-2027`）；非当前周页 `today=0`、`nowY=null`，完全不消费 `nowTick`。 | P2 | 是 | 向子页传 `nowTick = if (pageWeek == content.currentWeek) content.nowTick else 0L`（或把 `nowTick` 从 `TimetableWeekContent` 移出，只由当前周网格单独读取）；`today`/`nowMinutes` 在网格内 `remember(nowTick, weekStart, isCurrentWeek, dayCount)`。收益：分钟级重组范围从 3 页缩到 1 页，邻周零重算；风险：低（需确认当前周页切换时 nowTick 传递正确）。 |
| TT-3 | 课表 | `ui/screens/study/TimetableScreen.kt:2032-2102` | `TimetableGrid` 每次重组重算全部几何/派生：`displayedDays` filter、`visibleEndOf` 三次扫描（`:1702-1712`）、`groupForSection` 每节扫描全部课程（≤10 节 × N 门）、`times = (1..visibleEnd).associateWith { sectionTimes(...) }` 每节复制 10 个 `SectionTime` 并建 map、`sectionTop`/`blockHeight` 循环重算、`nowY` 逐节解析时间；这些只随 `timetable`/`dayCount`/`config`/`nowTick`/`maxHeight`/字号变化。 | P2 | 是 | 在 `BoxWithConstraints` 内用 `remember(timetable, dayCount, config, maxHeight, gridScale, isCompact, nowTick, isCurrentWeek)` 缓存 `displayedDays`、`visibleEnd`、`times`、`rowHeight`、`totalHeight`、`nowY`、`today`；把 `groupForSection` 结果并入同一缓存。收益：分钟 tick、父级重组、拖周跨半页重组时几何计算命中缓存，省去重复扫描/复制/建表；风险：低-中（key 必须覆盖 `maxHeight`/密度/字体缩放/配置，避免旋转或分屏后几何陈旧）。 |
| TT-4 | 课表 | `ui/screens/study/TimetableScreen.kt:1984-2015,2237-2240,2246-2254` | 每个课程块每次重组重复做重活：`TimetableSchedule.courseSchedule(cell, config)`（内部 `sectionTimes` 复制+`associateBy`）、`displayLocation(cell.location)`（内部每次编译 Regex）、`prismCoursePalette(cell.name)`（每次新建两张 6 元 `List<Pair>`）、`spoken` 读屏字符串拼接；`TimetableGrid` 还每次重组 `copy` 6 个 `TextStyle`。三页同时存在时按「3 页 × 课程块数」放大。 | P2 | 是 | 在网格内 `remember(timetable, config)` 预计算 `Map<CourseCellId, CellPresentation>`（scheduleInfo、shownLocation、palette、spoken 所需字段），按 `isCompact`/`fontScale`/`density` remember 6 个 `TextStyle`；`prismCoursePalette` 常量表提升（见 `PR-4`）。收益：每个课程块每次重组从多次 Regex/列表/map 分配降为查表；风险：低（`CourseCell` 需稳定 id 或直接用引用/下标做 key；注意 `scheduleInfo` 为空时仍显示未知）。 |
| TT-5 | 课表 | `ui/screens/study/TimetableScreen.kt:743-751` | `visiblePages` 每次重组重建 Map（我的模式 `weekPages.toMap()`）；班级模式还会对每个已缓存周执行 `classDataForDisplay` → `data.copy(week=..., weekStart=...)` 复制 `TimetableData`。该 Map 同时作为 `AnimatedContent` targetState 内容，每次父级重组都参与数据类相等比较。 | P2 | 否 | 用 `derivedStateOf`（或 `remember` 配合快照 Map 读取）收敛 `visiblePages`，仅在 `weekPages`/`classWeekPages` 实际变化或模式/学期/班级切换时重建；班级模式的 `classDataForDisplay` 结果按 `(semesterDm, classCode, week, data)` 缓存。收益：减少每次重组 Map 分配与班级模式整周数据复制；风险：中（需保留退场层快照语义，避免 `AnimatedContent` 退场层读到已清空的新 Map）。 |
| TT-6 | 课表 | `ui/screens/study/TimetableScreen.kt:1888` | `WeekSwitcher` 每次重组都在组合期同步调用 `rememberTextMeasurer().measure("返回本周", ...)`；拖动跨过半页（`liveWeek` 变化）、分钟 tick、数据回填、刷新、切模式都会触发 `TimetableScreen` 重组，从而重复文本测量并分配 `TextLayoutResult`。 | P2 | 是 | 用 `remember(density, fontScale, buttonLabelStyle()) { measurer.measure(...).size.width }` 缓存宽度（或若设计允许，直接用固定最小宽 88dp 不测量）；收益：每次标题栏重组省一次文本测量；风险：低（字体缩放/主题排版变化需进 key）。 |
| TT-7 | 课表 | `ui/screens/study/TimetableScreen.kt:2442` | `displayLocation` 每次调用都新建 `Regex("""\s{2,}""")`；被 `TimetableGrid` 每课程块（每次重组）、`TodayScreen` 每课程行/横幅每次重组调用。同文件 `locationBracketRegex`/`cjkRegex` 已是顶层常量，唯独这条漏提。 | S | 是 | 提升为顶层 `private val multiSpaceRegex = Regex("""\s{2,}""")`。收益：消除每块/每行每次重组的 Regex 编译与对象分配；风险：极低。 |
| TT-8 | 课表 | `ui/screens/study/TimetableScreen.kt:250-253` | `scheduleConfig = TimetableScheduleConfig(...)` 每次重组新建实例（今天页 `TodayScreen.kt:507-512` 已 `remember(jLate, fallbackValue)`）；它被传入 `TimetableWeekContent`、`TimetableGrid` 与 `courseSchedule`，新实例会让依赖实例身份的派生缓存失效。 | S | 是 | 改为 `remember(jLate, fallbackValue) { ... }`。收益：避免不稳定新实例向下传递、配合 `TT-3`/`TT-4` 的 remember 命中；风险：极低。 |
| TT-9 | 课表 | `domain/TimetableSchedule.kt:130-140`（调用点 `TimetableScreen.kt:2238`、`TodayScreen.kt:529-531`） | `TimetableSchedule.courseSchedule` 每次调用都 `sectionTimes(slot)`（复制 10 个 `SectionTime`）再 `associateBy` 建 Map；网格每课程块每次重组调用一次，`groupForSection` 每节再调用一次 `sectionTimes`。 | S | 是 | 在 `TimetableSchedule` 内按 `MorningSlot` 预建不可变 `Map<Int, SectionTime>`（顶层 `val`），`courseSchedule`/网格查表即可；或提供 `sectionTime(slot, section)` 直接查询。收益：单块解析不再分配 list+map；风险：低（`sectionTimes` 现有返回 List 语义保持）。 |
| TT-10 | 课表 | `ui/screens/study/TimetableScreen.kt:2246-2254` | 每个课程块每次重组都 `listOfNotNull(...).joinToString("，")` 拼读屏描述 `spoken`，即使无障碍服务未开启也执行。 | S | 是 | 在 `TT-4` 的预计算里一并生成（`remember(timetable, config, weekStart)`），或把拼接放进 `semantics` 的 `contentDescription` 回调（按需求值）。收益：减少每块每次重组的字符串与列表分配；风险：低。 |
| TT-11 | 课表 | `ui/screens/study/TimetableScreen.kt:272-279,608-618,640-647` | `pageOf` lambda 每次重组新建；`dayCountOf` 在 `AnimatedContent` 内容重组时对每页扫描 `days` 找周六/周日课程；`livePage`/`LocalDate.parse`/`weekRange` 每次重组解析日期字符串并格式化。 | S | 是 | `dayCount` 随 `WeekPage.Ready` 缓存（或 `remember(data)`）；`weekStartDate` 用 `remember(livePage?.weekStart)` 缓存；`pageOf` 改普通函数或 `remember`。收益：小-中（减少日期解析与扫描）；风险：低。 |

### 2.3 成绩页（Grades）

| 编号 | 页面 | 位置（file:line） | 现象 | 级别 | 低风险可改 | 建议 |
| --- | --- | --- | --- | --- | --- | --- |
| GR-1 | 成绩 | `ui/screens/study/GradesScreen.kt:599-603,627,607,648-654` | `val arrowAngle by animateFloatAsState(...)` 位于 `groupedGrades.forEach` 内（`forEach` 为 inline，状态读取归属 `GradesContent` 作用域），在 `:627` 读取后**折叠/展开箭头的 spring 动画期间每帧重组整个 `GradesContent`**（含 `PrismGpaRuler`、`LedgerMeshCard`、所有分组标题、全部 `GradeRow`、`GradeDistribution`、footer）。同时 `:607` 的 `animateContentSize` 与 `:648-654` 的 `AnimatedVisibility(expandVertically/shrinkVertically)` 两套高度动画叠加驱动同一段高度变化。 | P1 | 是（箭头隔离） | 把箭头拆成独立小 Composable（内部 `animateFloatAsState` 并 `graphicsLayer { rotationZ = angle }`），或只把 state 读取放进 `graphicsLayer`/`drawBehind` lambda；高度动画只保留 `AnimatedVisibility` 一套（去掉外层 `animateContentSize` 或反之，视分组连接外观回归决定）。收益：动画期间每帧重组从整页缩到单个图标，消除双重高度动画的布局竞争；风险：低（箭头隔离局部改动；删双动画需看分组切换观感）。 |
| GR-2 | 成绩 | `ui/screens/study/GradesScreen.kt:422` | `GradesContent(..., summary = computeGpa(current.grades), ...)` 在 `StateContent` 内容 lambda 中每次 `GradesScreen` 重组都重新计算 GPA（搜索输入、刷新状态、学期弹窗开关、`rawFailCodes` 回写都会触发）；`computeGpa` 含逐门字符串解析、分段判断与格式化。 | P2 | 是 | 在 `GradesScreen` 或 `GradesContent` 内 `remember(current.grades) { computeGpa(current.grades) }`。收益：避免每次搜索输入/弹窗开关/状态回写重算整学期 GPA；风险：低（`Grade`/`GradesData` 不可变，列表引用随新数据替换）。 |
| GR-3 | 成绩 | `ui/screens/study/GradesScreen.kt:358,389,596,655-664` | 成绩内容放在 `ScrollablePageColumn`（`Column + verticalScroll`）中，分组内用 `PrismGroupedList` eager 组合全部 `GradeRow`；所有分组、所有课程行在进入页面/切学期/过滤时一次性组合、测量与挂共享元素/按压缩放修饰符，无 Lazy 复用与 item key。40-60 门课的学期首屏与每次过滤都会重建整表。 | P2 | 否 | 改为 `LazyColumn`：头部（学期行/筛选/绩点尺/账本/分布）与分组头/行作为 item，`items(grades, key = { it.courseCode + index })`；保留 `PrismGroupedList` 的连接外形需评估改用 `PrismRecordRow` 或保留分组包裹但内部 Lazy。收益：仅组合可见行，显著降低长学期首屏与过滤时的组合/测量成本；风险：中（需处理分组折叠动画、连接圆角与 `prismSharedBounds` 在 Lazy 中的表现）。 |
| GR-4 | 成绩 | `ui/screens/study/GradesScreen.kt:154-171` | （非重组，属页面加载性能）`LaunchedEffect(semesterDm, effective)` 每次进入页面/切学期/切口径都会 `jw.grades(semesterDm, effective = false, forceRefresh = true)` **强制联网**取原始成绩，再回写 `rawFailCodes` 触发一次重组；进入成绩页时与主请求并发多打一次网络。 | P2 | 否 | 复用主成绩请求的原始口径结果，或缓存优先（`forceRefresh = false`）并纳入页面 `loadJob` 的取消/请求键校验；仅在需要刷新时随下拉刷新一起更新。收益：进入/切换成绩页网络请求减半、少一次状态回写重组；风险：中（补考标记依赖原始口径数据新鲜度，需产品/口径确认）。 |
| GR-5 | 成绩 | `ui/screens/study/GradesScreen.kt:743`（`ui/common/SharedTransition.kt:57-69`） | 每个 `GradeRow` 每次重组调用 `prismSharedBounds(gradeSharedKey(grade))`，其默认参数每次新建 `fadeIn(tween(Quick))` 与 `fadeOut(tween(Instant))` 过渡对象；`sharedBounds` 还按行调用 `rememberSharedContentState` 并叠加 modifier。 | S | 是 | 把默认 `enter`/`exit` 提升为顶层 `val`（或把 `prismSharedBounds` 默认参数改为复用常量）；收益：减少每行每次重组的动画规格对象分配；风险：低。 |
| GR-6 | 成绩 | `ui/screens/study/GradesScreen.kt:332,888-910` | `visibleGrades = filterGrades(allGrades, searchQuery, scoreFilter)` 每次重组都调用；空查询+全部口径时已零拷贝返回原列表，但输入关键词/切换档位期间会随每次重组（含无关状态变化）重复遍历并构造新列表。 | S | 是 | `remember(allGrades, searchQuery, scoreFilter) { filterGrades(...) }`；收益：过滤态下避免无关重组重复遍历；风险：低。 |
| GR-7 | 成绩 | `ui/screens/study/GradesScreen.kt:817-835` | `GradeDistribution` 每次重组直接构造 `PrismShape(Float.MAX_VALUE)` 并作为 `clip` 形状；`entries` 已 `remember(grades)` 很好，但形状每次重组新建（每次 `createOutline` 还要构 `RoundedPolygon`）。 | S | 是 | 改用 `@Composable prismShape(Float.MAX_VALUE)`（内部 remember）或 `remember { ... }` 形状。收益：微（少一次形状/Outline 重建）；风险：极低。 |
| GR-8 | 成绩 | `ui/screens/study/GradesScreen.kt:596-598` | 分组循环内 `remember { MutableInteractionSource() }` 无 key；当过滤导致分组集合顺序/数量变化时，`remember` 槽位按位置复用，交互源可能错配到另一分组；分组 `Column` 也未使用 `key(title)`。 | S | 是 | 改为 `remember(title) { MutableInteractionSource() }` 或用 `key(title) { ... }` 包裹每个分组；收益：避免按压/焦点状态串组，提升重组稳定性；风险：低。 |

### 2.4 共享绘制件（仅参考，不修改）

| 编号 | 页面 | 位置（file:line） | 现象 | 级别 | 低风险可改 | 建议 |
| --- | --- | --- | --- | --- | --- | --- |
| PR-1 | 共享（成绩页 GPA 尺） | `ui/prism/PrismGpaRuler.kt:84-89,138-191`（指针 `offset` `:167-189`） | `val animated by animateFloatAsState(...)` 在 `PrismGpaRuler` 组合内读取并换算成 `pointer`，再作为参数传给 `RulerTrack`；指针入场/绩点变化的 spring 动画期间**每帧重组整张绩点尺卡**（`PrismCard`、两段 Text、`BoxWithConstraints` 轨道、指针）。 | P1 | 是 | 保留 `State<Float>` 引用，把读取下沉到 `Modifier.offset { ... pointerState.value ... }`（placement lambda 只失效放置，不重组、不重测），或把指针拆成独立小 Composable 内部读 state；减少动效关闭时直接传常量。收益：动画期间整卡每帧重组 → 0 重组，只更新指针偏移；风险：低（注意 `offset` lambda 中 `maxWidth` 与 `roundToInt` 保持等价）。 |
| PR-2 | 共享（卡片边缘/内凹/Mesh） | `ui/prism/PrismEdge.kt:30-53`、`ui/prism/PrismShadow.kt:81-98`、`ui/prism/PrismMesh.kt:153-166` | 三处 `drawWithCache` 注释均称「尺寸与主题不变时复用」，但 Modifier 工厂在宿主每次重组时都会重新执行并传入新的 cache lambda，`CacheDrawModifierNode` 随即失效，下一次绘制重建 `Stroke`、`Brush.linearGradient`、`shape.createOutline`（`RoundedPolygon`+`Path`）；`prismMeshBackground` 同理会重建 `Path`。今天 Hero 每秒重组、成绩页箭头每帧重组时，这些卡片的描边/Mesh 缓存同步每秒/每帧失效。 | P2 | 是 | 用 `remember(shape, bright, faint, brightAlpha, faintAlpha) { Modifier.drawWithCache { ... } }`（及对应 Mesh/Painter 参数）把 modifier 本身记住，使 cache lambda 身份稳定；收益：宿主重组不再触发 Outline/Brush/Path 重建；风险：低（key 必须含颜色/dark/alpha/shape；density 变化体现在 `size` 与 `toPx`，无需额外 key 但需回归深浅色切换）。 |
| PR-3 | 共享（形状） | `ui/prism/PrismShape.kt:66-100` | `PrismShape.createOutline` 每次调用都分配 `List(4) { CornerRounding }`、`floatArrayOf` 顶点、`RoundedPolygon` 与 `Path`；每个 `clip`/`background`/`Surface`/`prismEdge`/`prismInset` 在布局或缓存失效时都会调用。三页课表格子 `clip(blockShape)`、卡片 `Surface`、行 clip 都会反复触发。 | P2 | 否 | 在 `PrismShape` 实例内做单-entry 缓存（key: `size`、`layoutDirection`、`density`，仅主线程；命中返回同一 `Outline`/`Path`），或对高频固定形状（课程块 10dp、行 6dp、卡片 20dp）按尺寸预缓存；收益：滚动/重组/动画中大量圆角路径构建降为命中；风险：中（`Shape` 实例可能被多尺寸/多线程使用，缓存需保证返回不可变 Outline 且不跨线程写）。 |
| PR-4 | 共享（课程色源） | `ui/prism/PrismCourseColors.kt:18-45` | `prismCoursePalette(name)` 每次调用都新建 `light` 与 `dark` 两张 6 元 `List<Pair<Color, Color>>`（共 12 个 Pair + 2 个 List），再取一项；被 `TimetableGrid` 每课程块每次重组、`TodayScreen` Hero（`prismCourseContainer`/`prismCourseOnContainer`）与课程行相关调用反复执行。 | P2 | 是 | 把 light/dark 两张色表提升为文件顶层 `private val` 常量（或 `@Immutable` 数据容器），调用处只做 `abs(name.hashCode()) % palette.size` 取色；收益：每块每次重组省 12 个 Pair + 2 个 List 分配；风险：极低（颜色值不变）。 |
| PR-5 | 共享（连接分组） | `ui/prism/PrismComponents.kt:326-354` | `PrismGroupedList` 对每一行 `placeRelativeWithLayer { shape = connectedShapes[...]; clip = true }`，成绩页 N 行即 N 个带圆角裁剪的 RenderNode 层；同时外层整组已 `clip(shape)`。连接角/按压 ink 需要按行裁剪，但长列表下独立层数量与内存随行数增长。 | S | 否 | 评估仅首/末行需要连接角裁剪、中间行复用整组外层裁剪（或仅在按压时启用行层），可减少 RenderNode 层数；收益：长成绩列表内存/合成层减少；风险：中（按压缩放/ink 裁剪边界与连接缝隙需回归）。 |

## 3. 汇总

| 维度 | 数量 | 条目 |
| --- | --- | --- |
| P1 | 4 | TD-1、TT-1、GR-1、PR-1 |
| P2 | 12 | TD-2；TT-2、TT-3、TT-4、TT-5、TT-6；GR-2、GR-3、GR-4；PR-2、PR-3、PR-4 |
| S | 14 | TD-3、TD-4、TD-5、TD-6；TT-7、TT-8、TT-9、TT-10、TT-11；GR-5、GR-6、GR-7、GR-8；PR-5 |
| 合计 | 30 | — |
| 低风险可直接改 | 22 | TD-3、TD-4、TD-5、TD-6；TT-2、TT-3、TT-4、TT-6、TT-7、TT-8、TT-9、TT-10、TT-11；GR-1（箭头隔离）、GR-2、GR-5、GR-6、GR-7、GR-8；PR-1、PR-2、PR-4 |
| 需结构调整/回归 | 8 | TD-1、TD-2、TT-1、TT-5、GR-3、GR-4、PR-3、PR-5 |

### 3.1 每页计数

| 页面 | P1 | P2 | S | 合计 | 低风险可改 |
| --- | --- | --- | --- | --- | --- |
| 今天页（TD） | 1 | 1 | 4 | 6 | 4 |
| 课表页（TT） | 1 | 5 | 5 | 11 | 9 |
| 成绩页（GR） | 1 | 3 | 4 | 8 | 6 |
| 共享绘制件（PR） | 1 | 3 | 1 | 5 | 3 |
| 合计 | 4 | 12 | 14 | 30 | 22 |

## 4. Top 优先项（按收益/风险排序）

1. **TD-1（今天页 heroTick 根作用域）**：上课主场景每秒整页根重组 + Hero 卡 `prismEdge`/Mesh 绘制缓存失效；把 tick 下沉到 Hero/进度层，收益最直接。与 `PR-2` 联动：即使暂时不改 Hero 结构，记住 `prismEdge` modifier 也能挡住每秒 Outline/Brush 重建。
2. **GR-1 + PR-1（成绩页每帧重组）**：两处都是「动画状态在整块组合作用域读取」：箭头每帧重组整个 `GradesContent`、GPA 尺指针每帧重组整张卡；改动局部、低风险，收益立竿见影。GR-1 顺手去掉 `animateContentSize` 与 `AnimatedVisibility` 的双重高度动画。
3. **TT-1（课表三页常驻 + 跨周双层 = 最多 6 张网格）**：首次进页与周跳/返回本周的组合、测量尖峰；把邻周网格改为拖动/转场时按需组合，收益最大但需回归拖动首帧与占位观感。
4. **TT-2 + TT-3 + TT-4 + PR-4（课表分钟 tick 与每块重复解析）**：分钟 tick 目前让三张网格全部重组，且每块课程重复 `courseSchedule`（内部 list+map）、`displayLocation` Regex 编译、调色板 List/Pair、TextStyle copy；按 `TT-2` 缩范围 + `TT-3/4` remember 缓存后，分钟 tick 基本只剩当前周查表。
5. **TT-6 + TT-7 + PR-2 + PR-4（低风险小刀）**：`WeekSwitcher` 文本测量 remember、`displayLocation`/`todaySectionsText` 正则提升、`prismEdge` modifier remember、调色板常量提升——全部低风险，可合并成一笔直接改。

## 5. 建议实施批次

- **批次 A（低风险、可独立合入）**：TD-3~TD-6、TT-2、TT-3、TT-4、TT-6~TT-11、GR-1（仅箭头隔离）、GR-2、GR-5~GR-8、PR-1、PR-2、PR-4。特点：不改页面信息架构，逐条可回归 Compose 预览/截图。
- **批次 B（需设计与交互回归）**：TD-1（Hero tick 归属与进度绘制）、TT-1（邻周按需组合与拖动首帧）、TT-5（visiblePages 派生与退场层快照）、GR-3（成绩列表 Lazy 化与分组外形）、GR-4（原始成绩请求策略）、PR-3（形状 Outline 缓存）、PR-5（分组行裁剪层）。

## 6. 复核边界与已确认的正向点

- **未做**：未运行任何构建/基准测试/Compose 编译器报告（按只读要求）；行号基于当前工作区源码；强跳过（Kotlin 2.4.21 默认）对 Lazy 子项重组范围的影响按静态推断标注，未以运行时 trace 验证。
- **三页均未使用** haze/blur 或 `RenderEffect`，无过度模糊开销。
- **今天页正向点**：LazyColumn item 全部稳定 key（`TodayScreen.kt:700-899`）；`scheduleOf` 按 `(todayCells, scheduleConfig)` remember（`:529-531`）；`visibleTodos`/`courseGroups` remember（`:578-580`、`:676-678`）；Hero `meshPainter` remember（`:1058`）；`AnimatedContent` 以 `contentKey` 限定转场（`:1068-1076`）；`classReminder`/`resolution` 派生 key 完整。
- **课表页正向点**：拖动位移只在 `graphicsLayer` 绘制块（`:918-921`）与 `derivedStateOf liveWeek`（`:625-638`）读取，拖动每帧不重组；`WeekSlideSlot` 普通字段避免动画任务触重组（`:2466-2468`）；时钟按分钟边界醒来（`:514-522`）；`TimetableWeekContent` 用 `transitionToken` 作 `contentKey` 避免邻周回填播整屏动画（`:893-894`）。
- **成绩页正向点**：`groupedGrades` 按 `visibleGrades` remember（`:583`）；`GradeDistribution` 的 `entries` 按 `grades` remember（`:818`）；`PrismGpaRuler` 的 `LaunchedEffect(gpa, animations)` 只在绩点/动效开关变化时重新落位（`:76-83`）。
- **共享件正向点**：`PrismMesh.kt:87-130` 的 `PrismGradientPainter` 按 `size` 缓存 linear/radial shader 并复用 `Paint`，`onDraw` 仅两次 native `drawRect`；`PrismComponents.kt:275-389` 的 `PrismGroupedList` 有 `PrismGroupPathCache` + `PrismMeasuredRows` 复用路径；`PrismMotion.kt:362-367` 六格 spec 在配置内预建缓存；`PrismShadow.kt`/`PrismEdge.kt` 已从软件阴影/每帧 Outline 改为硬件阴影 + `drawWithCache`（见 `PR-2` 的进一步收口）。
