---
title: 03 成绩与学业 — UI 文案与动效统一性审计
date: 2026-12-10
status: 已完成
tags:
  - 审计
---

# 03 成绩与学业 — UI 文案与动效统一性审计

## 1. 审计范围

只审计以下 3 个文件（简称映射：下文 `GradesScreen.kt` / `AcademicsScreen.kt` / `DetailScreens.kt`
均指 `app/src/main/java/com/union/campus/ui/screens/study/` 下同名文件）：

| 文件 | 行数 | 主要界面 |
| --- | --- | --- |
| `app/src/main/java/com/union/campus/ui/screens/study/GradesScreen.kt` | 986 | 成绩页：学期绩点尺、学分账本、分组课程列表、成绩分布、学期选择抽屉 |
| `app/src/main/java/com/union/campus/ui/screens/study/AcademicsScreen.kt` | 414 | 教务首页（Tab）：常用功能四入口、学习通行、教务事务、最近通知 |
| `app/src/main/java/com/union/campus/ui/screens/study/DetailScreens.kt` | 603 | 课程详情、成绩详情、考试列表、考试详情共 4 屏 |
| 合计 | **2003 行** | |

基线对照文件（只作对照，不计入本模块问题数）：`ui/prism/PrismMotion.kt`（241 行，令牌
`PrismMotion`/`PrismSpec` 与 `rememberPrismMotion()` 减少动效退化）、`PrismTokens.kt`
（258 行）、`PrismPress.kt`（167 行）、`PrismMessenger.kt`（222 行）、`PrismDialogActions.kt`
（66 行）、`PrismScreenState.kt`（89 行）、`PrismSkeleton.kt`（160 行），另对照
`ui/common/ScreenScaffold.kt` 的 `StateContent`/`UiFailureBanner`、`ui/common/UiState.kt`、
`domain/GradeScale.kt`（`GradeBand` 标签）、`app/UnionApp.kt` 导航转场、搜索全仓
`messenger.*`（共 88 处调用，含本模块 18 处）、`animateContentSize`（33 处行含导入/注释）、
`prismPressScale`、`stringResource`（全仓 0 处）等。

结论速览：**文案问题 16 条（覆盖约 45 处）；动效问题 7 条（覆盖约 15 处）**。
最严重：刷新失败横幅未走统一组件（T1）、同一失败同时横幅+Toast 重复（T2）、
成绩分享按钮静默无反馈（T3）、三页加载反馈三种形态且教务首页先闪错误周次（M1）。

## 2. 文案问题表

| 编号 | 位置（文件:行） | 原文 | 类型 | 对照依据（全仓主流/令牌） | 严重度 | 建议统一写法 |
| --- | --- | --- | --- | --- | --- | --- |
| T1 | `GradesScreen.kt:393`；`DetailScreens.kt:436` | 标题「刷新失败，显示上次成绩」（Warning，`GradesScreen.kt:395,397`）；标题「刷新失败，显示的是上次结果」（Warning，`DetailScreens.kt:438,439`），动作「登录」/「重试」 | 术语/语气：同概念两页标题互不一致（成绩 vs 的是…结果），且绕开统一横幅组件自行拼装；鉴权失败时横幅标题仍只写「刷新失败」（`GradesScreen.kt:393`），与 Toast「登录已失效…」（`GradesScreen.kt:268`）同屏矛盾 | 统一组件 `UiFailureBanner`（`ui/common/ScreenScaffold.kt:149-169`）已规定：标题 `UiFailure.bannerTitle`（`ScreenScaffold.kt:122`）「刷新失败，显示上次内容」/「登录已失效，显示上次内容」，tone=Error（`:160`），动作「重新登录」/「重试」`（`:161-165`）；全仓仅 `HomeworkScreen.kt:700` 在用该组件。横幅标题全仓变体还有 `EvaluationScreen.kt:300`「显示上次列表」、`ElectricScreens.kt:1102`「刷新失败，仍显示上次结果」 | 高 | 改走 `UiFailure` + `UiFailureBanner`（或至少统一标题模板「刷新失败，显示上次内容」+ Error tone + 鉴权动作「重新登录」）；对象词（成绩/结果）只进正文不进标题 |
| T2 | `GradesScreen.kt:268,270,272`（横幅在 `:392-399`） | 刷新失败保留快照时：横幅 `message = drift`（`:394`）与 `messenger.warning(current.failedMessage)`（`:272`）同屏重复同一句；无快照走整页 Failed 时 `messenger.error(current.message)`（`:270`）与整页错误态正文重复；鉴权走缓存时 Toast「登录已失效，显示上次成绩。重新登录后更新。」（`:268`）再与横幅叠加 | 错误提示重复通道：同一失败消息在横幅与 Toast 双写，用户读两遍 | 统一契约注释 `ui/common/ScreenScaffold.kt:130-136`「只把失败提示交回页面叠加横幅」——单通道；本模块内 `DetailScreens.kt:434-441` 考试页只用横幅、不再 Toast，为单通道做法 | 中 | 成绩页二选一：保留横幅时不再发同义 Toast（顶栏转圈已是刷新反馈）；整页 Failed 时也不再 Toast。Toast 只保留「登录教务后才能同步成绩」类无快照 info（`:265`） |
| T3 | `GradesScreen.kt:343-346`（实现 `:969-978,984`）；`DetailScreens.kt:298-313` | 两处图标均为 Share 但 `contentDescription` 均为「复制成绩」；成绩页点按仅 `launchUi { shareGrades(...) }`（`:346`），实现里 `clipboard?.setPrimaryClip(...)`（`:984`）无 else、无任何 `messenger` 反馈，剪贴板不可用时静默无反应；详情页同动作却有三分支 Toast「成绩已复制，可粘贴分享」`:309` /「复制失败，系统剪贴板不可用」`:304` /「复制失败，可重试」`:311` | 按钮动词与图标不一致（Share 图标 + 复制语义）；点击后即时反馈缺失且两页不对等（同功能一页静默一页有 Toast） | Share 图标全仓仅此 2 处（搜索 `Icons.Outlined.Share` 共 2 命中，均在本模块）；Toast 结果反馈规范见 `PrismMessenger.kt:110-118`（宿主按 tone 播报，页面只发消息） | 中 | 二选一统一：真分享走系统分享面板；复制则换复制图标且两页共用同一反馈文案「成绩已复制，可粘贴分享」/「复制失败，系统剪贴板不可用」，失败必须 Toast |
| T4 | `GradesScreen.kt:189,265,276,380,397`；`AcademicsScreen.kt:128`；`DetailScreens.kt:418` | 登录引导 7 处四种措辞：「到「我的 → 凭证中心」登录教务」`:189`（作 Empty 副标题，`ScreenScaffold.kt:223`）叠在标题「登录教务后查看成绩」`:380` 之下，两行都在说登录；「登录教务后才能同步成绩」`:265,276`；「登录教务后才能刷新」`AcademicsScreen.kt:128`（无宾语）；横幅动作「登录」`GradesScreen.kt:397`；考试页 hint「到「我的 → 凭证中心」登录教务」`DetailScreens.kt:418` | 同一去向（凭证中心登录教务）措辞漂移；空态标题与副标题语义重复；动词「同步/刷新/查看」混指同一动作 | 主流模板：空态标题「登录教务后查看X」（`AffairsScreens.kt:223,370`、`CourseSelectScreen.kt:115`、`TimetableScreen.kt:723`），Toast「登录教务后才能查看X」（`AffairsScreens.kt:224,371`、`CourseSelectScreen.kt:116`）、「登录教务后才能刷新课表」（`TimetableScreen.kt:530`，带宾语）；按钮默认「去登录」`ui/common/GoLoginButton.kt:18`、统一横幅「重新登录」`ScreenScaffold.kt:163`；整页失败 hint「登录入口：「我的 → 凭证中心」」`ScreenScaffold.kt:209` 与上三者亦不一致（本模块 :189/:418 用了其中第三种） | 中 | 定死三件套模板：空态标题「登录教务后查看成绩」+ 副标题只给路径「我的 → 凭证中心」（删重复的登录句）；Toast「登录教务后才能刷新成绩」/「…查看成绩」二选一并全页一致；横幅鉴权动作统一「重新登录」 |
| T5 | `GradesScreen.kt:273`；`AcademicsScreen.kt:135,137,140`；句号见 `GradesScreen.kt:268` | ①成功 Toast「成绩已刷新」`:273` 为全仓唯一带对象变体；②`AcademicsScreen.kt:137`「刷新失败，请稍后重试」（逗号、无原因）与同函数 `:140`「刷新失败：${cause}」（冒号、带原因）两套格式并存，load() 返回 false 的通知失败路径丢原因；③本模块 18 处 `messenger.*` 中仅 `:268` 以全角句号「。」结尾，其余 17 处无结尾句号 | 刷新结果话术与标点：成功短语独创变体；失败格式一函数两制；句号单独不一致 | 成功主流「已刷新」共 8 处（`LifeScreen.kt:184`、`TodayScreen.kt:403`、`AffairsScreens.kt:230,408`、`CourseSelectScreen.kt:137`、`AcademicsScreen.kt:135`、`TimetableScreen.kt:554`）；失败主流「刷新失败：${原因 ?: "请稍后重试"}」（`LifeScreen.kt:192`、`TodayScreen.kt:405`、`TimetableScreen.kt:547`） | 中 | 成功统一「已刷新」；失败统一「刷新失败：${原因 ?: "请稍后重试"}」；Messenger 短提示统一不加结尾句号（`:268` 删尾句号或改双短句无句号） |
| T6 | `DetailScreens.kt:152,163,168,173`（对照组 `:335,342,343,573`、`GradesScreen.kt:760`） | 课程详情缺值占位用文字：「周次未提供」`:152`、「暂未提供」`:168,173`（2 处）、「以教务课表为准」`:163`；同文件成绩详情缺值用「—」`:335,342,343`、考试详情座位号用「—」`:573`、成绩行分数缺值用「—」`GradesScreen.kt:760` | 空值占位三套策略（未提供/暂未提供/—）在同一文件内并行，课程行与成绩行观感不一致 | 行副标题占位主流为「—」：`AffairsScreens.kt:300-303` 四行（学号/院系/专业/学籍状态）皆「—」，仅身份证 `:304` 用「未提供」；数据层默认「未提供」`data/repo/JwRepository.kt:553`。注：全仓本身在 `AffairsScreens.kt:300-304` 相邻行混用，定规时需连带该页一起定 | 中 | 定一条行级规则并全模块执行：建议 `PrismRow` 副标题统一「—」、空缺语义靠标题已表达；若选「未提供」则四屏（含 `AffairsScreens.kt:300-304`）一并改，二选一不混用 |
| T7 | `AcademicsScreen.kt:343,349,351` | 学习通副标题：「还没有同步到作业」`:343`、「未交 ${pending.size} 条作业」`:349`、同句带截止 `:351`（共 2 处用「条」） | 计数单位与空态话术跨页不一致：教务首页预览作业用「条」，作业页本体用「项」 | `ui/screens/homework/HomeworkScreen.kt:330`「未交 ${pending.size} 项」；空快照时作业页为「课程里还没有作业」`HomeworkScreen.kt:389`/「这里还没有作业」`:391`，教务页写「还没有同步到作业」指代同一 snapshot 空态 | 中 | 与作业页对齐：「未交 X 项作业」；快照为空统一一句话（如「还没有同步到作业」可保留但需作业页同步采用同一句） |
| T8 | `GradesScreen.kt:831`；对照 `:957,966-967,974`、`DetailScreens.kt:335` | 成绩分布图例「${band.label} ${String.format("%.1f", credits)}」`:830-831` 只给数字无单位且保留「.0」；账本学分走 `formatCredits`（`%.1f` 后 `removeSuffix(".0")`，`:966-967`）显示「3 学分」；分享文本学分原样拼接 `${it.credits} 学分` `:974` 与详情「${grade.credits} 学分」`DetailScreens.kt:335` 未格式化、未 trim | 数字与单位格式：同一「学分」数值在同页出现「12.0 / 12 学分 / 3.0 学分」三种小数形态；分布图例缺单位 | 上游原串直拼「$it 学分」本身为全仓主流（`EvaluationScreen.kt:331,361`、`CourseSelectScreen.kt:226,329`），单条课程学分可维持原串；但分布的学分是本页计算值（Double 求和 `:800-801`），应走本页已有的 `formatCredits` | 低 | 分布图例改用 `formatCredits(credits)` 并补单位：「优秀 12 学分」； `:974` 与 `DetailScreens.kt:335` 的学分至少 `trim()` 后再拼（源串带空格时会出现双空格） |
| T9 | `GradesScreen.kt:858-863`（标签 `:860-862`） | 筛选 Chip 标签：「全部」/「及格」/「挂科」`:860-862`；而同页行副标题等级走 `band.label`，不及格课程显示「不及格」`:962`，分布图例同用 `band.label` `:830` | 状态术语同页两套：「挂科」（口语）指的正是标签体系里的「不及格」（正式档名），用户在筛选与结果行之间对不上词；「及格」一侧却用档名 | 档名唯一来源 `domain/GradeScale.kt:11` `Fail("不及格")`、`:10` `Pass("及格")`；`GradesScreen.kt:880-881` 的筛选实现本身按 `GradeBand` 判定，文案与实现不同源 | 中 | 筛选标签改用档名「不及格」，与行副标题、图例、判定逻辑同词；若产品坚持「挂科」则行副标题同步改口语——须二选一 |
| T10 | `AcademicsScreen.kt:174,228,236,246,303`；`GradesScreen.kt:331`；`DetailScreens.kt:376` | 入口名与落地页标题对不上 3 组：「成绩查询」`AcademicsScreen.kt:228` → 页题「成绩」`GradesScreen.kt:331`；「考试安排」`AcademicsScreen.kt:236` → 页题「考试」`DetailScreens.kt:376`（页内却自称「考试安排加载中」`:414`、「暂无考试安排」`:423`）；「选课」`AcademicsScreen.kt:246` → 页题「选课预览」`CourseSelectScreen.kt:153`。另刷新描述「刷新教务首页」`AcademicsScreen.kt:174` 无对应标题（页题为「教务」`:166`）；「全部」裸按钮 `AcademicsScreen.kt:303` 指代最近通知列表 | 导航命名一致性：点进前后名称变化；裸「全部」缺宾语 | 同层对照可对齐者：入口「教学评价」`AcademicsScreen.kt:254` → 页题「教学评价」`EvaluationScreen.kt:253` 一致；`RouteWrappers.kt:52` 未登录文案用「登录教务后查看考试安排」亦以「考试安排」为准 | 低 | 入口与标题取同一词：建议页题统一长名（「考试安排」）或入口统一短名（「考试」），含 `RouteWrappers.kt:52`、`AcademicsScreen.kt:174` 的「刷新教务」；「全部」改「全部通知」 |
| T11 | `GradesScreen.kt:917,922,934-936` | 分组顺序表含「通识/其他」`:917`，但 `categoryGroupOf` 只产出「选修/必修」二值 `:936`（注释自承通识等一律算必修 `:935`）；组头直接把该字符串渲染为 `SectionHeader` 标题 `:614-615` | 分组标题误导：通识课程被归入「必修」组头，与教务类别字面冲突；顺序表后两项（通识/其他）永不出现 | 组头文案即用户可见的分类结论（`:606-615`），无其他副标题澄清映射规则 | 中 | 映射补齐「通识」分支（categoryGroupOf 识别通识归通识组），或组头改中性词（如只显示 Subtitle 原类别）；顺序表与产出集保持一致 |
| T12 | `GradesScreen.kt:681-683` | 账本三列标签：「学分」/「门」/「门优秀」`:681-683`；「门」为纯单位裸标，且 `courseCount` 只统计可折算课程（`GradeScale.kt:80-85`），与页内「共 ${data.grades.size} 门」`:585`、「${grades.size} 门」`:622` 的总数口径不同 | 标签歧义：单位后置颠倒（门优秀）、同页「门」两口径（账本子集 vs 列表总数） | 页内主流为「数字+门」作量词（`:585,622,663`「${n} 门成绩」）；账本第三列语序与之相反 | 低 | 标签改「学分 / 课程（门） / 优秀（门）」或「学分总数 / 课程数 / 优秀课程」，量词位置与页内统一；口径差在脚注首句（`:661-663`）已说明可保留 |
| T13 | `GradesScreen.kt:332` | 页题副标题「数据 ${formatUpdatedAt(updatedAt)}」→「数据 14:30 更新」 | 全仓唯一的「更新时间」前缀变体 | 主流为裸 `formatUpdatedAt`（即「14:30 更新」`ui/common/UiState.kt:80`）：`AffairsScreens.kt:259,448`、`HomeworkScreen.kt:847`、`TimetableScreen.kt:482` 均无「数据」二字 | 低 | 去掉「数据 」前缀统一裸格式；若要保留语义，页头组件层统一加而非单页加 |
| T14 | `DetailScreens.kt:261,452,567,573` | 考试详情行标题「座位号」`:573`，而页头 `:567`、列表页头 `:452`、日历详情串 `:261` 三处均写作「座位 ${exam.seatNo}」 | 同一字段两种叫法（座位号 vs 座位），行与页头不一致 | 三处「座位 X」为多数（3:1） | 低 | 统一为「座位号」：页头改为「座位号 ${seatNo}」，或行标题降为「座位」与页头一致 |
| T15 | `GradesScreen.kt:972-975`；`DetailScreens.kt:301` | 复制文本模板两套：成绩页多行「学期成绩（学号已隐藏）/汇总绩点 X · 加权平均 Y/课程名：分数 · 学分。/— 来自 郑财校园」`:972-975`；详情单行「课程名：分数 · 学分（学号已隐藏）— 来自 郑财校园」`:301` | 同一复制产物格式分叉：抬头、汇总行、落款分隔（换行 vs 空格）均不同 | 两处均为「复制成绩」动作（T3），对外粘贴文本应为稳定模板；页内展示词为「绩点/加权平均」（`PrismGpaRuler.kt:96,98,115`）与模板用词大体一致，仅结构分叉 | 低 | 抽一个复制文本模板（单门/全学期两形态规则化）：落款统一「— 来自郑财校园」写法（现两处均为「— 来自 郑财校园」带空格，保留其一即可） |
| T16 | `DetailScreens.kt:346-352` | 成绩 <60 横幅：标题「课程成绩低于 60 分」`:348`、正文「补考或重修安排见教务通知」`:349`、tone=Error 但显式 `icon = Icons.Rounded.Info` `:351` | 语义图标与 tone 不匹配（Error 横幅配 Info 图标，弱化错误语义）；阈值 60 在界面层另写一份与档位判定重复 | `PrismNoticeBanner` 默认图标为 Notifications（`PrismComponents.kt:575`），tone 的 Error 容器色在 `:584`；不及格档位来源 `GradeScale.kt:108-114`（`<60 → Fail`），行副标题已显示「不及格」`GradesScreen.kt:962` | 低 | 去掉显式 Info 图标走默认，或 Error 横幅统一用错误语义图标；「低于60分」判定改用 `gradeBandOf(...) == Fail` 与行内同源（数字分 <60 与等级制不及格一并覆盖） |

## 3. 动效问题表

| 编号 | 位置（文件:行） | 原文（动效参数/写法） | 类型 | 对照依据（基线令牌/全仓写法） | 严重度 | 建议统一写法 |
| --- | --- | --- | --- | --- | --- | --- |
| M1 | `GradesScreen.kt:377`；`DetailScreens.kt:413-414`；`AcademicsScreen.kt:88-90,122,299` | 三页加载反馈三种形态：成绩页走 `StateContent`（`GradesScreen.kt:377`）→ 骨架列表；考试页 `loading -> PrismLoadingBlock(label = "考试安排加载中")` `:414` 且 `when` 分支硬切无转场 `:413-471`；教务首页根本无加载态——首帧以默认值渲染（`week` 初值 1 `:89` → 副标题先闪「第 1 周」`:168`，`courseCount` 初值 0 `:90`，`semesterLabel` 空 →「当前学期」`:192`），通知区加载后直接弹出 `:299-325` 无高度动画 | 加载反馈不统一；教务首页默认值冒充真实数据闪烁（周次未算出先显示第 1 周）；考试页状态切换无淡入淡出 | 基线：`PrismScreenState.kt:27-28`「首次加载才铺骨架屏」+ `StateContent` 用 `AnimatedContent` 按状态类淡入淡出（`ScreenScaffold.kt:188-202`，进场 `PrismMotion.Quick` / 退场 `PrismMotion.Fast`）；全仓另一形态 `PrismLoadingBlock` 亦存在（`EvaluationScreen.kt:279,383`、`TimetableScreen.kt:940`），即仓库本身两种并行——但本模块三页各取一种外加一种「无」 | 高 | 三页统一走 `StateContent`/`PrismScreenStateContent`（骨架+交叉淡化）；教务首页首帧不得用 `week=1` 冒充，加载中副标题留空或铺骨架，通知区进入加 `animateContentSize(motion.tween(Quick))` |
| M2 | `GradesScreen.kt:626-633`；对照组 `:499-504` | 分段展开箭头 `.rotate(if (expanded) 0f else -90f)` `:632` 为瞬时跳转，无 `animateFloatAsState`；同页学期選擇箭头为静态 `ArrowDropDown` 无旋转 `:499-504`，高度变化却走 180ms `animateContentSize` `:611`，箭头跳变与高度补间脱步 | 展开指示动画缺失/脱步；同页两种下拉指示行为不一致 | 动画化正例：`HelpScreen.kt:403-407` `animateFloatAsState(..., motion.spec(PrismMotion.springSmooth()))` 再 `.rotate(arrowAngle)` `:419`。注：瞬时 `.rotate` 在作业页亦出现 2 处（`HomeworkScreen.kt:482,891`），全仓 2:1 为瞬时——此条按「与本页容器 180ms 补间脱步」定性，非单纯指责瞬时写法 | 中 | 分组箭头改 `animateFloatAsState` + `motion.spec(PrismMotion.springSmooth())`（与高度同用 `rememberPrismMotion()`）；学期行箭头若保留静态，视觉上与可展开组头区分开（换图标或加旋转同步） |
| M3 | `GradesScreen.kt:479-486,636-642,717-723` | 手搓可点行三处按压反馈残缺：学期行 `:479-486`、课程行 `:717-723` 有 `prismPressScale`+`LocalIndication` 但无焦点环；分段头展开点击 `:636-642` 仅 `clickable(role,onClickLabel)`，无 `prismPressScale`、无焦点环、无显式 indication | 按压/焦点反馈不齐：键盘/DPad 聚焦时无可见环；分段头点击零形变反馈（仅靠高度动画事后反馈） | 组件基线 `PrismRow`（`PrismComponents.kt:258-267`）= `prismPressScale(0.985)` + `prismFocusRing` + `clickable(indication=LocalIndication.current)` 三件齐；`PrismCard` 点击态同款 `:119-127`；`prismFocusRing` 全仓 11 处均在组件层 | 中 | 课程行/学期行补 `.prismFocusRing(interaction, RoundedCornerShape(6.dp))`（与 `PrismRow` 同参）；分段头补 `MutableInteractionSource` + `prismPressScale` 或直接改用 `SectionHeader` 的可点形态与其他页展开头（如 `HelpScreen.kt:408` 的 `PrismRow`）对齐 |
| M4 | `AcademicsScreen.kt:368-374`（四入口调用 `:227-261`） | 四宫格入口 `AcademicAction` 用原生 `Surface(onClick=...)` `:368`，无 `prismPressScale`、无焦点环；同页头卡却用 `PrismCard(onClick=...)` `:180-186`，自带缩放按压 | 同页两类大入口按压反馈不一致（上卡缩放、下方四格仅默认 indication） | `PrismCard` 点击态内部实现见 `PrismComponents.kt:114-128`（`prismPressScale(interaction, 0.985f)` + `prismFocusRing` + `clickable`）；`Surface(onClick)` 为 M3 默认涟漪路径，与项目「无涟漪、ink+缩放」按压体系（`PrismPress.kt:26-31` 注释及 `PrismPressIndication:42-49`）不符 | 中 | 四入口改走 `PrismCard(onClick=...)` 或给 `Surface` 外层补 `prismPressScale`+`prismFocusRing`；与头卡同体系 |
| M5 | `DetailScreens.kt:96-118`（对照 `:290,544` 无入场动画；导航层 `app/UnionApp.kt:400,427,449`） | 仅课程详情手搓入场：`entered` 状态 `:96-97` → `animateFloatAsState(..., motion.spec(PrismSpec.sheetIn), label="course-detail-enter")` `:99-103` → 头卡 `scale = 0.98f + 0.02f * enter` `:114-118`；成绩详情 `:290`、考试详情 `:544` 只取了 `motion` 未做入场；三屏本身均已在 NavHost 走 `pushRoute`（`UnionApp.kt:775` → `PrismSpec.pushEnter` 滑入+淡入，`PrismMotion.kt:112-114`），课程详情为叠加第二段动画 | 详情入场动画仅一屏有、且与导航转场双写叠加；借用抽屉弹簧 `PrismSpec.sheetIn`（面板规格，`PrismMotion.kt:129-130`）驱动卡片缩放，语义借用；0.98 系数与 `tabEnter` 的 0.98→1（`PrismMotion.kt:98-103`）数值巧合但未引令牌 | 导航转场已统一：Tab 用 `tabEnter/tabExit`、push 用 `pushEnter/pushExit`（`UnionApp.kt:753-780`），详情页不应再各屏自制入场 | 中 | 删除课程详情手搓入场（信任 `pushEnter`）；若保留微缩放，抽为共享的详情入场规格并四屏一致启用、数值引用 `PrismSpec` 而非手写 0.98/0.02 |
| M6 | `DetailScreens.kt:109,323,556` vs `:389-395` | `animateContentSize(motion.tween(PrismMotion.Quick))` 出现在课程详情 `:109`、成绩详情 `:323`、考试详情 `:556` 三屏根 Column，唯考试列表屏根 Column 无（`:389-395`）；其中考试详情内容全静态（`:551-601` 无任何尺寸变化源），成绩详情仅不及格横幅一处条件增高（`:346-353`） | 尺寸动画粘贴不一致：有用/无用混排，列表页反而缺席（切换状态时整列高度突变无补间，与 M1 叠加） | 令牌用法本身正确（`motion.tween(PrismMotion.Quick)` = `rememberPrismMotion()` 的 180ms，尊重减少动效退化为 snap，`PrismMotion.kt:161-165`），与全仓 `animateContentSize(motion.tween(PrismMotion.Quick))` 主流一致（33 处行） | 低 | 按「会变高才加」收敛：成绩详情保留；考试详情去掉；考试列表屏若保留状态切换布局，加在内容区并同步 M1 的交叉淡化 |
| M7 | `GradesScreen.kt:339`；`DetailScreens.kt:384`；`AcademicsScreen.kt:172-176` | 顶栏刷新按钮可用策略三页不一：成绩页 `enabled = state !is UiState.Loading` `:339`；考试页 `enabled = !loading && !refreshing` `:384`；教务首页不传 `enabled`（默认 true）`:172-176`，首屏加载期也可点，仅靠 `refresh()` 内 `if (refreshing) return` `:126` 静默拦截 | 禁用策略不一致：教务页加载期按钮可点无反馈（静默吞点击） | 组件本身已有忙碌兜底（`PrismRefreshButton.kt:59` `enabled && !refreshing`，旋转在 `:37-50` 且减少动效时静止 & 语义状态「正在刷新」`:64-67`），调用方再叠加各自条件导致三页行为分叉 | 低 | 调用方统一只传数据态条件（如成绩页仅 `state !is Loading`），或全部省略 `enabled` 交给组件的 `refreshing` 门控；静默拦截处补忙碌语义已由组件承担，不再另写 |

## 4. 做得统一、可作全仓基线的做法

1. **零硬编码动画参数（目标文件内）**：3 文件内全部动画均经 `rememberPrismMotion()`
   取令牌——`animateContentSize(motion.tween(PrismMotion.Quick))` 共 4 处（`GradesScreen.kt:611`、
   `DetailScreens.kt:109,323,556`）、`motion.spec(PrismSpec.sheetIn)` 1 处（`DetailScreens.kt:101`），
   无裸 `tween(数字)`/`spring(...)`。系统关闭动画时由 `PrismMotionConfig` 统一退化为 `snap`
   （`PrismMotion.kt:158-171`），减少动效合规。
2. **导航转场全仓统一、目标页零自制**：教务为 Tab 路由走 `tabEnter/tabExit`（`UnionApp.kt:357,760-763`），
   成绩/考试/三详情均为 `pushRoute` 走 `pushEnter/pushExit`（`UnionApp.kt:417,427,440,449,775-778`），
   详情页本身不写转场（课程详情的例外见 M5）。
3. **按压体系主体合规**：学期行与课程行均用 `prismPressScale(interaction)` + `clickable(indication =
   LocalIndication.current)`（`GradesScreen.kt:479-482,717-720`），与 `PrismCard`/`PrismRow` 同款；
   3 文件内 `PrismHaptics` 直接调用 0 处，结果触觉统一由 Snackbar 宿主按 tone 播放
   （`PrismMessenger.kt:111-118`），无双响风险。列表走 `PrismRow`/`PrismCard` 的屏幕（教务首页、
   详情两屏）按压自动合规。
4. **刷新不整页替换（成绩页为范例）**：已有内容时顶栏转圈、内容保留（`GradesScreen.kt:139,250-256`），
   失败用横幅叠加（`:391-399`）而非整页 Failed——与 `UiState.failWith` 契约（`ScreenScaffold.kt:130-136`）
   一致；考试页 wrapper 同理（`RouteWrappers.kt:45-47` 注释与实现）。三页刷新按钮文案均为稳定的
   「刷新成绩」`GradesScreen.kt:338`、「刷新考试安排」`DetailScreens.kt:383`、「刷新教务首页」
   `AcademicsScreen.kt:174`，符合 `PrismRefreshButton`「忙碌时不改文案」约定（`PrismRefreshButton.kt:26-27`）。
5. **状态文案分层清晰（成绩页）**：未绑定空态、已登录无成绩（「暂无成绩」`GradesScreen.kt:404`）、
   筛选无命中（「没有匹配的课程」`:598`，与 `CourseSelectScreen.kt:207` 逐字相同）三态分开；
   失败横幅与整页错误的取舍逻辑有注释说明（`GradesScreen.kt:165-168,387-390`）。
6. **数字与单位主干一致**：全仓界面只用「绩点」不用「GPA」（目标 3 文件无 UI 层「GPA」字样，
   绩点小数尺由 `PrismGpaRuler` 用 `%.2f` 统一 `PrismGpaRuler.kt:205`）；「$it 学分」空格单位
   （`GradesScreen.kt:957`）与 `EvaluationScreen.kt:331`、`CourseSelectScreen.kt:226` 相同；
   「第 $week 周」`AcademicsScreen.kt:168` 与 `TimetableScreen.kt:890`、`WidgetDataLoader.kt:84` 相同；
   间隔符全用全角「·」+空格，冒号全用全角「：」。
7. **时间格式走统一助手**：通知/考试时间均经 `TimeText.normalize`（`AcademicsScreen.kt:310`、
   `DetailScreens.kt:462,567`），截止时间经 `TimeText.dateTime`（`AcademicsScreen.kt:356`），
   更新时间经 `formatUpdatedAt`（`GradesScreen.kt:332`，除 T13 的前缀外）。
8. **重复文案逐字一致处**：日历双按钮「在日历中创建」+ 成功/失败 Toast 在课程详情
   （`DetailScreens.kt:195-210`）与考试详情（`:585-599`）逐字相同；空态「暂无未交作业」
   （`AcademicsScreen.kt:345`）与作业页本体（`HomeworkScreen.kt:330,390`）相同；
   「同步不完整」`AcademicsScreen.kt:345` 与帮助页引述一致（`HelpScreen.kt:121`）。
9. **硬编码字符串为全仓约定**：`stringResource`/`R.string` 全仓 0 命中，三文件与全仓一致
   未走资源（短板在抽象层缺失短语常量，见跨页疑问，不在本模块单独定罪）。
10. **成绩页组件复用度高**：绩点尺 `PrismGpaRuler`（`GradesScreen.kt:577`，内部指针弹簧与
    减少动效退化见 `PrismGpaRuler.kt:70-89`）、数字滚动 `PrismAnimatedText`（`:693`，内部
    减少动效直接换文本 `PrismAnimatedText.kt:32-42`）、学期抽屉 `PrismSnapSheet`（`:426`）、
    口径切换 `PrismSegmented`（`:506`）均为令牌化组件原生动画，本模块未重写。

## 5. 跨页疑问（需汇总阶段跨页比对后裁定）

1. **横幅标题模板**：统一组件定为「显示上次内容」（`ScreenScaffold.kt:122`），但成绩/列表/结果
   等对象化变体在 4 页并存（见 T1 对照）。汇总时定：标题用通用「内容」还是允许对象词进标题；
   若允许，模板须抽为带参函数而非各页手写。
2. **加载形态二选一**：仓库并行骨架（`StateContent` 成绩/事务/选课页）与转圈块
   （`PrismLoadingBlock` 考试/评教/课表/许可页）两种基线（见 M1）。汇总定标准后本模块
   考试页与教务首页一并迁移；另需裁定列表型页面是否要求跨页交叉淡化（考试页 `when` 硬切）。
3. **下拉刷新边界**：Tab 页教务（`AcademicsScreen.kt:152`）、课表（`TimetableScreen.kt:562`）有
   `PrismRefreshContainer`，push 页成绩/考试/评教/选课仅顶栏按钮，而事务页（push）却有
   `PrismRefreshContainer`（`AffairsScreens.kt:106`）。汇总定「push 页是否一律不下拉」再评本模块。
4. **绩点尺档名 vs 成绩档名**：尺上「较差/中等/优秀」（`PrismGpaRuler.kt:52-54,129-131`，2.0/3.0 切档）
   与行内档名「优秀/良好/中等/及格/不及格」（`GradeScale.kt:7-12`）对同一课程可给出不同词
   （如绩点 2.5 尺上「中等」、分数 75 分行内「中等」尚同，80 分/绩点 3.0+ 时段则错位）。是否接受
   尺的三档简化口径，汇总裁定；涉及 `PrismGpaRuler`（清单外）与 T9 一并定。
5. **占位符规则**：行内「—」与「未提供」在 `AffairsScreens.kt:300-304` 相邻行混用，
   数据层默认「未提供」（`JwRepository.kt:553`）。汇总定一条规则后，T6 与事务页同步整改。
6. **分享 vs 复制的产品定义**：Target 两处 Share 图标实际均为剪贴板（`GradesScreen.kt:980-985`
   注释自承「MVP 用剪贴板 + 系统分享入口」但入口并未接系统分享）。汇总定：接系统 `ACTION_SEND`
   或改复制图标语义，T3 随之定稿。
7. **抽屉选学期后的转场**：`GradesScreen.kt:448` 关抽屉 → `:212` 整页骨架，与其它
   `PrismSnapSheet` 选择器（项目内多处）是否同为「先关后骨架」，汇总比对后定是否需要
   「抽屉关闭动画走完再切骨架」或保留快照淡入。
8. **分布图对未知档的处理**：`DistributionBands` 不含 Unknown（`GradesScreen.kt:850-856`），
   缺考/缓考课程在分布条中静默消失，仅页脚一句「N 门成绩无法折算」（`:663`）交代。
   是否需要在图例中显式给「未知/缺考」一段，汇总阶段与成绩数据口径一并确认。
9. **时钟类长连接文案残项**（存疑待汇总核对，不计入问题表）：搜索框标签「搜索课程、代码或教师」
   （`GradesScreen.kt:534`）教师一词与详情行「授课教师」（`DetailScreens.kt:172`）长短不一，
   但搜索标签缩略可接受，仅记录；冲突横幅「请与教务确认」（`DetailScreens.kt:401`）的「请」字
   与全仓「请稍后重试」族（`LifeScreen.kt:192` 等）同义，未见反例，记录待语气规范汇总时定。
10. **基线组件自身的硬编码毫秒**（清单外、供汇总时转交 prism 审计）：`PrismAnimatedText.kt:46-47`
    用裸 `tween(160)`、`PrismRefreshButton.kt:43` 用裸 `tween(durationMillis = 900)`，
    与 `PrismMotion` 令牌（90/140/180/220/300/500）无对应档。本模块三文件对这两组件的使用
    本身合规（均经 `rememberPrismMotion()` 门控开关系见 `PrismAnimatedText.kt:32-33`、
    `PrismRefreshButton.kt:36-37`），问题在组件层。

---
自查：本报告行号已于撰写后抽查回读（见最终回复），抽查条数 ≥5。
