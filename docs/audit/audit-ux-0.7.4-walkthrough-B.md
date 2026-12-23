---
title: 体验静态走查（0.7.4）· 学习模块 B 组
date: 2026-12-20
status: 已完成
tags:
  - 审计
version: "0.7.4"
---

# 体验静态走查（0.7.4）· 学习模块 B 组

> 方式：仅静态代码走查（读取 Compose 源码 + grep 定位），**未运行构建、未上机、未做 2.0× 实机渲染、未改任何源码**。
> 结论均给出可定位的 `文件:行`；不确定项不臆测。分级遵循「S 级＝单点低风险纯 UI 打磨、≤30 行、无需产品决策」。

## 1. 范围（负责页面 14 个）

| # | Screen（route） | 主实现文件 | 关键子组件 |
| --- | --- | --- | --- |
| 1 | Grades（`grades`） | `study/GradesScreen.kt` | `SemesterSelectorRow`、`PrismSegmented`、`PrismGpaRuler`、`PrismRow`、`PrismChip` |
| 2 | GradeDetail（`grade-detail`） | `study/DetailScreens.kt:174` | `DetailHeroCard`、`PrismSection`、`PrismRow` |
| 3 | Progress（`academic-progress`） | `study/AcademicProgressScreen.kt` | `PrismScreenStateContent`、`SemesterSelectorRow`、`GradeTrendSection`、`PrismSegmented` |
| 4 | SchoolCalendar（`school-calendar`） | `study/SchoolCalendarScreen.kt` | `SemesterSelectorRow`、`PrismScreenStateContent`、`PrismRow` |
| 5 | Exams（`exams`） | `study/DetailScreens.kt:214`（+`RouteWrappers.kt:30`） | `PrismRefreshContainer`、`StateContent`、`PrismRow`、`PrismNoticeBanner` |
| 6 | ExamDetail（`exam-detail`） | `study/DetailScreens.kt:395` | `DetailHeroCard`、`PrismRow`、`PrismButton` |
| 7 | CourseSelect（`course-select`） | `study/CourseSelectScreen.kt:73` | `StateContent`、`PrismRow`、`PrismAlertDialog` |
| 8 | ConfirmSelection（`confirm-selection`） | `study/CourseSelectScreen.kt:311` | `DetailHeroCard`、`PrismTextButton` |
| 9 | Evaluation（`evaluation`） | `study/EvaluationScreen.kt` | `StateContent`、`PrismSection`、`PrismRow`、`EvaluationQuestionEditor` |
| 10 | StudentRecord（`student-record`） | `study/AffairsScreens.kt:127` | `PrismScreenStateContent`、`PrismCard`、`PrismRow` |
| 11 | Notices（`notices`） | `study/AffairsScreens.kt:290` | `PrismScreenStateContent`、`StudySearchField`、`PrismChip`、`PrismRow` |
| 12 | Homework（`homework`） | `homework/HomeworkScreen.kt` | `PrismScreenStateContent`、`PrismRow`、`DeadlineBadge`、`PrismChip` |
| 13 | HomeworkLogin（`homework-login`） | `homework/HomeworkLoginScreen.kt`（+`onboarding/LoginFormScaffold.kt`） | `HomeworkIntroCard`、`PrismTextField`、`PrismToggleRow` |
| 14 | NoticeDetail（`notice-detail`） | `study/AffairsScreens.kt:631`（正文 `study/NoticeBody.kt`） | `NoticeBody`、`PrismCard`、`PrismButton` |

## 2. 逐页清单

> 「亮/暗」列：本组页面整体**未发现硬编码色值/`copy(alpha)` 压正文/非 token 前景色**，故逐条与亮暗无关者标「亮/暗均（token）」；本文件不提议改任何色值（`#007AFF` 类 issue 属 U5，按约定仅登记不改，本组未出现需登记的色彩实例）。

| 序号 | 页面 | 位置(file:line) | 现象 | 类型 | 亮/暗 | 建议修改 | 级别 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | Grades | `study/GradesScreen.kt:721-727` | 学分账本三列（`LedgerRow` 每列 `weight(1f)`，约屏宽 1/3）里 `LedgerCell` 的标签 `maxLines = 1` **未设 `overflow`**（默认 Clip）。2.0× 字号下「课程（门）」「优秀（门）」约 4–5 个全角字宽 > 列宽，会被**硬裁切**（非省略号，直接切字）；数值 `metricSmallStyle` 在长数值时同样易换行。 | 截断 | 亮/暗均（token） | 给标签补 `overflow = TextOverflow.Ellipsis`；更保读法可去掉 `maxLines = 1` 让其换行（三列窄标签 2.0× 需换行才完整）。 | **S** |
| 2 | GradeDetail | `study/DetailScreens.kt:179-206` | 详情用 `DetailHeroCard` + 两行字段 + 失败提示条；文本无固定高度、无 `maxLines=1` 无省略，2.0× 下正常换行。 | — | 亮/暗均（token） | 无（本页未发现可辩护问题）。 | — |
| 3 | Progress | `study/AcademicProgressScreen.kt:437-444` | 「入学以来修读情况」主卡内一行并列三项指标（`weight(1f) ×3`）。2.0× 下「当前应修/已获学分/未获学分」四字标签必然换行，`metricSmallStyle` 大数字在三位数（如 `160.0`）时于约 1/3 列宽内也可能折行，观感参差。 | 大字号挤压 | 亮/暗均（token） | 需调整三列布局（如 2.0× 时改两列/纵向排布，或给数值与标签换行策略），属布局调整、非单点，登记后统一评估。 | 登记 |
| 4 | SchoolCalendar | `study/SchoolCalendarScreen.kt:291-311` | 校历行为「标签-值」`PrismRow`，备注行 `subtitleMaxLines = Int.MAX_VALUE`，其余 2 行省略；2.0× 下正常。 | — | 亮/暗均（token） | 无（本页未发现可辩护问题）。 | — |
| 5 | Exams | `study/DetailScreens.kt:250`（配合 `:386`） | 冲突提醒文案为 `message = "$conflict 请与教务确认"`，而 `findExamConflict` 返回值已以全角逗号 `，` 结尾（`:386`），拼接后得到「…时间冲突， 请与教务确认」——逗号后多一个空格。 | 文案/标点 | 亮/暗均（token） | 去掉模板里的空格：`message = "${conflict}请与教务确认"`（≤1 行）。 | **S** |
| 6 | ExamDetail | `study/DetailScreens.kt:409-411` | 「考试信息」三条字段行（考试地点 / 考试性质 / 座位号）统一用 `IconBadge(Lucide.Info)`；地点与座位用「信息」图标无语义，且与学籍档案页（Tag/Landmark/School/CircleCheck/Lock）的语义图标口径不一致。 | 图标语义/一致性 | 亮/暗均（token） | 换成已有语义图标：地点 `Lucide.MapPin`、座位 `Lucide.Hash`、性质保留 `Lucide.Info`（或 `FileText`）；补 import 即可。 | **S** |
| 7 | CourseSelect | `study/CourseSelectScreen.kt:241-243` | 课程行手写了 `trailing = { Icon(Lucide.ChevronRight, contentDescription = null) }`。`PrismRow` 在 `onClick != null && trailing == null` 时本会自动渲染尾部箭头（`PrismComponents.kt:463-473`，**18dp / onSurfaceVariant**）；此处手写覆盖后变成**默认 24dp / 继承 onSurface（更深）**，与全部其它 `PrismRow` 的尾部箭头尺寸、色调都不一致。 | 一致性/图标 | 亮/暗均（token） | 删掉该 `trailing` 块，让 `PrismRow` 用默认箭头（`onClick` 已具备）。 | **S** |
| 8 | ConfirmSelection | `study/CourseSelectScreen.kt:309-334` | CourseSelect 现改为「点行就地弹 `PrismAlertDialog` 预览」，本页仅剩 `DetailHeroCard + 一个「返回课程列表」文字按钮`，实际是残留的独立确认页；是否保留/移除属导航层决策。 | 结构/导航 | 亮/暗均（token） | 若确认不再需要独立页，移除路由与页面；保留则评估其与内嵌预览的信息重复。需产品/导航决策，登记。 | 登记 |
| 9 | Evaluation | `study/EvaluationScreen.kt:107-530` | 列表/表单双态，选项行 `heightIn(min=48dp)`、`selectable/toggleable` 语义齐全；文本均无固定高度、无硬裁切；`PrismTextField` 支持多行。2.0× 下换行正常。 | — | 亮/暗均（token） | 无（本页未发现可辩护问题）。 | — |
| 10 | StudentRecord | `study/AffairsScreens.kt:242-255` | 顶部身份卡用**标准 `PrismCard`（Card 圆角 + 16dp 内距）**，而成绩/考试/选课详情的头部统一用共享 `DetailHeroCard`（Hero 圆角 + 左侧 3dp 主色竖条 + 标题 heading 语义）。本页标题未走该共享组件，也未打 `heading()`。 | 一致性/组件 | 亮/暗均（token） | 是否统一为 Hero 语汇需设计确认（`DetailHeroCard` 标题为 headline 18sp，与现 `pageTitleStyle` 32sp 差异大，直接替换会改观感）。登记。 | 登记 |
| 11 | Notices | `study/AffairsScreens.kt:290-518` | 列表/筛选/空错态齐全，类型 chip 横向滚动；`PrismRow` 默认尾部箭头。2.0× 下正常。 | — | 亮/暗均（token） | 无（本页未发现可辩护问题）。 | — |
| 12 | Homework | `study/HomeworkScreen.kt:397` 与 `:460` | 概览卡（Hero）与空态卡可能**同时**展示同一状态文案：未同步时两处都为「作业尚未同步」；已同步但无待交时两处都为「暂无未交作业」（Hero `:397`、Empty `:460-462`）。 | 文案重复 | 亮/暗均（token） | 空态卡改用中性引导标题（如「没有可显示的作业」），或在概览已表达状态时省略空态主标题，避免同屏复读。 | **S** |
| 13 | Homework | `study/HomeworkScreen.kt:426-440, 528-543` | 概览 Hero 右侧「截止 日期 时间」为不参与 `weight` 的 `Column`；作业行 `trailing` 同样放「截止 2026.09.30 14:30」（约 16 字符）+ 箭头，左有 `DeadlineBadge`（≥44dp）+ 徽标。2.0× 下这些不缩宽的元素会挤占标题列，标题/副标题被大比例省略。 | 大字号挤压 | 亮/暗均（token） | 需重排行内信息（如行尾改短日期或把截止移到标题下方、概览右列换权重/换行），属布局调整、非单点，登记后统一评估。 | 登记 |
| 14 | HomeworkLogin | `homework/HomeworkLoginScreen.kt:57-228` | 复用 `LoginFormScaffold`/`PrismTextField`/`PrismToggleRow`；说明卡 `onPrimaryContainer` 配对、输入框错误内联、密码显隐 48dp。2.0× 下按钮/输入正常。 | — | 亮/暗均（token） | 无（本页未发现可辩护问题）。 | — |
| 15 | NoticeDetail | `study/AffairsScreens.kt:631-683`（正文 `study/NoticeBody.kt`） | 标题 `pageTitleStyle` + heading，元信息单行换行，正文 `readingStyle` 段落/列表/引用，链接保留；无固定高度硬裁切。 | — | 亮/暗均（token） | 无（本页未发现可辩护问题）。 | — |

## 3. S 级汇总（本轮值得做）

- **S1（截断）· Grades** — 学分账本标签 `maxLines=1` 无 `overflow`，2.0× 硬裁切。改：`GradesScreen.kt` `LedgerCell`（`:721-727`）补 `overflow = TextOverflow.Ellipsis`（或去掉 `maxLines=1` 允许换行）。
- **S2（文案/标点）· Exams** — 冲突提醒「时间冲突， 请与教务确认」多余空格。改：`DetailScreens.kt:250` 去掉模板空格（返回值 `:386` 已带全角逗号）。
- **S3（图标语义/一致性）· ExamDetail** — 地点/座位/性质三行都用 `Info` 图标。改：`DetailScreens.kt:409-411` 地点→`MapPin`、座位→`Hash`、性质→`Info`。
- **S4（一致性/图标）· CourseSelect** — 行尾手写 `ChevronRight`（24dp、onSurface）与 `PrismRow` 默认箭头（18dp、onSurfaceVariant）不一致。改：`CourseSelectScreen.kt:241-243` 删掉 `trailing` 依赖默认渲染。
- **S5（文案重复）· Homework** — 概览卡与空态卡重复同一状态文案。改：`HomeworkScreen.kt:460-462` 空态标题改中性引导，或概览已表状态时省略空态主标题。

涉及文件：`study/GradesScreen.kt`、`study/DetailScreens.kt`、`study/CourseSelectScreen.kt`、`homework/HomeworkScreen.kt`。

## 4. 登记 / 不改（本轮不动）

| 编号 | 页面 | 位置 | 原因（为何不改） |
| --- | --- | --- | --- |
| R1 | Homework | `homework/HomeworkScreen.kt:426-440, 528-543` | 概览右列与作业行尾截止信息在 2.0× 下挤压标题，修复需重排行内信息（改截止位置/权重/换行），属布局调整而非单点打磨，登记后统一评估。 |
| R2 | Progress | `study/AcademicProgressScreen.kt:437-444` | 三列指标在 2.0× 下数字/四字标签折行参差，修复需改三列布局（列数或换行策略），非单点，登记后统一评估。 |
| R3 | StudentRecord | `study/AffairsScreens.kt:242-255` | 身份卡未走共享 `DetailHeroCard`（Hero 圆角+主色竖条+heading）。统一会改变标题字阶观感（32sp→18sp），需设计确认是否纳入 Hero 语汇。 |
| R4 | ConfirmSelection | `study/CourseSelectScreen.kt:309-334` | CourseSelect 改为内嵌弹窗预览后，本独立确认页近乎残留；是否移除属导航/产品决策。 |
| 不改 | 全组 | — | 1）亮/暗对比：本组前景色均走主题 token（`onSurface`/`onSurfaceVariant`/`prismTextMuted`/`prismTextFaint`/`PrismStatus` 配对），**未发现**硬编码色、正文 `copy(alpha)`、非 token 前景；未提议任何改色值。2）触达：可点击项均 ≥48dp（`PrismRow` 56、`PrismChip` `minimumInteractiveComponentSize`、`PrismSegmented` 48、选项行 `heightIn(min=48)`、`PrismButton`/`PrismIconButton` 48、学期选择行 48），未发现 <48dp 命中。3）`PrismRow` 标题/副标题「至多 2 行省略」及 `PrismChip`/`PrismValueChip` 单行省略为**既有已登记**的 2.0× 截断行为，本轮不重复上报、不改。4）课程卡 sharedBounds（U2）、大屏双栏（U6）按约定不涉及。 |

## 5. 补充：状态覆盖

本组 14 页状态覆盖口径统一：列表页（Grades / Exams / CourseSelect / Evaluation / Notices / StudentRecord / SchoolCalendar / Progress / Homework）均走 `StateContent` / `PrismScreenStateContent`，加载=骨架、空=图标+标题+可选动作、失败=错误态/失败横幅，风格一致；四个详情页（GradeDetail / ExamDetail / NoticeDetail / ConfirmSelection）由路由直传已就绪对象，页面自身无 Loading/Error 分支（源码注释已注明），非缺陷。
