---
title: 02 课表与空教室 · UI 文案与动效统一性审计
date: 2026-12-10
status: 已完成
tags:
  - 审计
---

# 02 课表与空教室 · UI 文案与动效统一性审计

## 1. 审计范围与方法

只审计以下 6 个文件（全仓其他文件仅作对照搜索，不计入本模块问题数）：

| 文件 | 行数 |
| --- | --- |
| `app/src/main/java/com/union/campus/ui/screens/study/TimetableScreen.kt` | 1431 |
| `app/src/main/java/com/union/campus/ui/screens/study/TimetableSettingsScreen.kt` | 370 |
| `app/src/main/java/com/union/campus/ui/common/TimetableSchedulePicker.kt` | 115 |
| `app/src/main/java/com/union/campus/ui/screens/life/FreeClassroomsScreen.kt` | 598 |
| `app/src/main/java/com/union/campus/ui/screens/life/ClassroomComponents.kt` | 615 |
| `app/src/main/java/com/union/campus/ui/screens/life/ClassroomFilters.kt` | 441 |
| 合计 | 3570 |

基线（先读，后对照）：`ui/prism/PrismMotion.kt`（241 行，令牌 `PrismMotion`/`PrismSpec`、`rememberPrismMotion` 减少动效退化 `snap`）、`PrismTokens.kt`、`PrismPress.kt`（按压指示与 `prismPressScale`）、`PrismMessenger.kt`（轻提示与触觉唯一播放点）、`PrismDialogActions.kt`、`PrismScreenState.kt`（默认空态「暂无数据」:51、重试「重试」:54）、`PrismSkeleton.kt`；另读 `ui/common/ScreenScaffold.kt` 的 `StateContent`（:173-231，Loading→`PrismSkeletonList` :199、状态切换淡入淡出 :192-193）、`ui/common/GoLoginButton.kt`、`ui/common/UiState.kt`（`formatUpdatedAt` :80）、`core/TimeText.kt`（日期格式基准）。

方法：逐行通读 6 文件并抽取全部中文 UI 字面量、全部动画 API 调用；每一行问题均给出本模块文件:行号 + 原文 + 全仓对照文件:行号（grep 核实，非印象）。无行号/无对照的推断不进问题表，集中放第 5 节「存疑待汇总核对」。

计数：文案问题 16 条（V01–V16），动效问题 7 条（D01–D07）。严重度：高 0、中 7、低 16（按条计，含两表）。

## 2. 文案问题表

| 编号 | 问题 | 证据（文件:行号 + 原文） | 类型 | 对照依据（全仓主流写法） | 严重度 | 建议统一写法 |
| --- | --- | --- | --- | --- | --- | --- |
| V01 | 「课程表」与「课表」两种叫法；页头与底栏/路由不一致 | `TimetableScreen.kt:575` `title = "课程表"`；同文件注释 `:349`「课程表设置」（实际设置页名不带「课程」）；本模块其余文案均用「课表」：`:277` 登录教务后才能加载**课表**、`:723` 登录教务后查看**课表**、`:730` **课表**加载失败、`:844/:940` **课表**加载中；`TimetableSettingsScreen.kt:126` `title = "课表设置"` | 术语一致性 | 底栏与路由用「课表」：`navigation/Routes.kt:39` `"课表"`、`:44` `"课表设置"`；`me/SettingsScreen.kt:216` `title = "课表设置"`；`me/HelpScreen.kt:101`「课表设置」。全仓 UI 字面量中「课程表」仅此 1 处（:575） | 中 | 统一为「课表」：页头改「课表」；注释 :349 同步改「课表设置」 |
| V02 | 时间/日期范围分隔符四种形态并存：无空格 en-dash、空格 en-dash、空格 hyphen、「至」 | 无空格 `–`：`TimetableSchedulePicker.kt:109` `"第 3 节 ${third.start}–${third.end} · 第 4 节 …"`、`FreeClassroomsScreen.kt:531` `"${time.start}–${time.end}"`、`TimetableSettingsScreen.kt:252` `"晚休 $dinnerStart–$dinnerEnd"`、`TimetableScreen.kt:1321` `"晚休 $start–$end"`、`:1208` `"第 $start–$end 节"`；空格 en-dash：`TimetableSettingsScreen.kt:245` `"${time.start} – ${time.end}"`（同文件 :252 却无空格）；hyphen：`TimetableScreen.kt:479` `"${TimeText.monthDay(it)} - ${TimeText.monthDay(it.plusDays(4))}"`；「至」：`TimetableScreen.kt:1219` `"${it.start} 至 ${it.end}"`（读屏 spoken）；另斜杠无标签并列：`TimetableSettingsScreen.kt:220` `"午休 $sEnd4 / $jEnd4 起"`（两个时刻无 S/J 标签，须回看上方卡片猜顺序） | 标点/格式 | 无空格 `–` 为主流：`study/EvaluationScreen.kt:537` `joinToString("–")`、`me/PrivacyScreen.kt:252`「（1–60 分钟）」、`domain/TimetableSchedule.kt:15-16` 楼组名「J1–J6」；hyphen 空格形在课时文案仅见 `today/TodayScreen.kt:890/:1088` `"${it.start} - ${it.end}"`，与课表域内写法不同 | 中 | 可见文案统一无空格 `–`（日期范围 :479 与节次时间同形）；:245 删两侧空格；:220 改为带标签「午休 S 组 … / J 组 … 起」或分别成行；读屏 :1219「至」可保留为唯一例外并注释（见第 5 节） |
| V03 | 节次枚举用间隔号「·」而非顿号「、」，与模块内其他枚举不一致 | `FreeClassroomsScreen.kt:598` `"第 ${sections.sorted().joinToString("·")} 节"`（显示如「第 1·3·5 节」）；连带 `ClassroomComponents.kt:324` `"${filterLabel}空闲"`（渲染「第1·3节空闲」，无分隔） | 标点 | 同模块枚举用「、」：`TimetableSettingsScreen.kt:220`「第 3、4 节」、`ClassroomComponents.kt:508` 楼名 `joinToString("、")`；`domain/TimetableSchedule.kt:83`「第 1、2 节」 | 低 | 枚举统一「、」：「第 1、3、5 节」；筛选结果行（:324）随之变为「第 1、3 节空闲」并加谓语分隔如「第 1、3 节 · 空闲」 |
| V04 | 清除类动词「清空」与「清除」混用 | 「清空」：`ClassroomComponents.kt:531` `Text("清空筛选")`、`ClassroomFilters.kt:362` `Text("清空")`；同文件读屏却用「清除」：`ClassroomFilters.kt:278/:288` `"清除$label"`（contentDescription / onClickLabel）——同一动作可见名与读屏名动词不同 | 动词一致性 | 全仓主流为「清除筛选/清除搜索」：`study/AffairsScreens.kt:497` `Text("清除筛选")`、`study/GradesScreen.kt:601` `Text("清除筛选")`、`study/CourseSelectScreen.kt:210` `Text("清除搜索")` | 中 | 统一「清除」：:531 改「清除筛选」、:362 改「清除」，与 :278/:288 读屏一致 |
| V05 | 纯文本加载提示的省略号有无不统一 | 无省略号：`TimetableScreen.kt:844` `"课表加载中"`（纯 `Text`，无转圈）；带省略号：`TimetableSettingsScreen.kt:146` `"正在加载学期列表…"`（纯 `Text`）；括号附注式：`FreeClassroomsScreen.kt:436/:454` `"（查询中）"` | 标点/加载提示 | 带转圈的 `PrismLoadingBlock` 标签无省略号（`study/DetailScreens.kt:414`「考试安排加载中」、`study/EvaluationScreen.kt:279`「评教列表加载中」），省略号用于纯文本：`onboarding/LoginAcademicScreen.kt:333`「图形验证码加载中…」、`onboarding/BindElectricScreen.kt:642/:655/:668/:681`「园区/楼栋/楼层/房间加载中…」——即省略号与否应与「有无动画指示」绑定 | 低 | 二分规约：有转圈/骨架→标签不加「…」；纯文本行→加「…」。据此 :844 改「课表加载中…」或改走骨架（见 D03）；:940 的 `PrismLoadingBlock` 标签保持无省略号 |
| V06 | 说明性短句句号有无不统一 | 带「。」：`TimetableSettingsScreen.kt:147/:150`「暂未获取到学期列表。当前：…」`:152`「登录教务后选择学期。当前：…」、`ClassroomFilters.kt:320`「所选节次须同时空闲。」；不带句号的同类提示：`TimetableScreen.kt:818`「第 $week 周 · 会话已失效，重新登录后再重试」`:820`「第 $week 周 · 本地也没有这一周的缓存」、`ClassroomComponents.kt:529`「调整节次或更换教学楼」`:546`「请更换日期或教学楼」、`FreeClassroomsScreen.kt:498/:500`「所有/部分楼栋查询失败，请稍后重试」 | 标点 | 全仓长句消息带句号分句：`life/ShowerScreens.kt:601`「预约已提交，结果待确认。稍后查看预约状态，勿重复预约。」短标签/短提示普遍不加句号（见各页空态副标题，如 `ScreenScaffold.kt:209`「登录入口：…」无句号） | 低 | 定规约「完整句加句号、短语提示不加」，按此收敛 :818/:820/:529/:546/:498/:500 五处为短语式（现状即短语，只需 :147/:150/:152/:320 四处确认归入完整句式或删句号）；汇总阶段定一次，全仓套用 |
| V07 | 同一状态视觉名「我有课」与读屏名「我的课」不一致 | 读屏：`ClassroomComponents.kt:100` `Mine -> "我的课"`（用于 :126 摘要「我的课 $mine 节」、:408 逐节动作）；视觉图例：`ClassroomComponents.kt:146` `LegendItem(ClassroomCellState.Mine, "我有课")` | 术语/图例 | 同枚举其余两态视觉与读屏同名：`Free->"空闲"`（:98 / :144）、`Occupied->"有课"`（:99 / :145），唯 Mine 分叉 | 中 | 二选一统一（建议「我的课」，与摘要句式「我的课 N 节」一致）：:146 改「我的课」 |
| V08 | 建筑指称「教学楼/楼栋/栋楼/楼号」四形混用；「栋楼」为「量词+名词」叠加赘词 | 教学楼：`FreeClassroomsScreen.kt:169`「教学楼加载失败：…」`:341`「全部教学楼」、`ClassroomFilters.kt:385/:397`「选择教学楼」、`TimetableSettingsScreen.kt:189`「教学楼作息」；楼栋（计数/查询单位）：`FreeClassroomsScreen.kt:435`「已查 $finishedCount/${targetBuildings.size} 栋」`:498/:500`「所有/部分楼栋查询失败」、`ClassroomComponents.kt:502`「$count 栋查询失败」`:516`「重试失败楼栋」；栋楼：`FreeClassroomsScreen.kt:454`「$matchingGroups.size 栋楼」（全仓 UI 仅此 1 处；同文件 :435 已用干净计数「X 栋」）；楼号：`TimetableSchedulePicker.kt:71`「课程地点未识别出楼号时」（与分区标题「教学楼作息」同页不同称） | 术语一致性 | 实体名主流为「教学楼」：`me/HelpScreen.kt:111`「按日期、节次和教学楼查询」；「楼栋」在全仓主要用于洗浴/电费的宿舍楼栋语境（`life/ShowerComponents.kt:168`「楼栋 · $buildingName」），与教室的教学楼不是同一实体称谓 | 低 | 实体统一「教学楼」：:454 改「X 栋」（与 :435 一致）；:516「重试失败楼栋」→「重试失败教学楼」或「重试失败的楼栋」；:71 楼号可保留（指 J1–J6 代码语境）但建议与 :189 对齐为「教学楼」族称谓 |
| V09 | 空态标题三种句式 + 「全部」分支指称错位 + 副标题动词/补救项不一致 | 标题：`ClassroomComponents.kt:528`「暂无符合条件的教室」 vs `:545`「所选教学楼暂无教室数据」/「该教学楼暂无教室数据」（「教室」vs「教室数据」）；分支错位：`FreeClassroomsScreen.kt:508` `allBuildings = buildingId.isBlank()`，即未选楼（全部查询）时用「所选教学楼」——用户并未选楼；副标题：`:529`「调整节次或更换教学楼」（无「请」、无日期项） vs `:546`「请更换日期或教学楼」（有「请」、无节次项） | 空状态话术 | 基线空标题为「暂无数据」（`PrismScreenState.kt:51`、`ScreenScaffold.kt:177`），模块自定义标题可接受但应在模块内自洽；同为「暂无X」句式时主语应平行 | 中 | 标题统一三档：「暂无符合条件的教室」（筛选后）/「暂无教室数据」（全部）/「该教学楼暂无教室数据」（单楼）；副标题统一动词与清单，如「更换日期、节次或教学楼」并统一不加「请」 |
| V10 | 「未知」节次状态在读屏摘要中有名、视觉图例中无名 | 读屏有：`ClassroomComponents.kt:127` `add("未知 $unknown 节")`（:470-483 未知为虚线空心块）；视觉图例只有三项：`:144-146` 空闲/有课/我有课，无未知项；调用方也只传三态：`FreeClassroomsScreen.kt:466-472` `ClassroomLegend(showFree, showOccupied, showMine)` | 空状态/状态文案完整性 | 同文件读屏与视觉在其它维度对齐（见 V07），未知是唯一「读屏能解释、视觉用户看不懂」的格子形态 | 低 | 图例补「未知」项（虚线块样例），`ClassroomLegend` 增加 `showUnknown`，由 `FreeClassroomsScreen` 在存在未知节次时传入；或在图例行加注「虚线为未知」 |
| V11 | 「跟随教务（当前学期）」同一概念三种说法挤在一页 | `TimetableSettingsScreen.kt:166` 副标题「跟随教务当前学期」/「已固定此学期」；`:266` 条目标题「跟随教务」+ `:268` 详情「当前：$currentSemesterLabel」；`:299` 脚注「跟随教务使用当前学期：$currentSemesterLabel」 | 术语/句式一致性 | 同类学期选择抽屉详情只用短标记：`study/GradesScreen.kt:437` `detail = "当前学期"`；模块内当前学期标记另有 `:279`「 · 当前学期」拼在学期简称后（与「跟随」是两个概念，勿混） | 低 | 定一短一长两档：行内统一「跟随教务」+ 详情「当前：X」；脚注 :299 改「跟随教务时使用当前学期：X」或删与副标题重复信息，只留当前学期名 |
| V12 | 学期名兜底文案「未同步」裸用为学期名，读不懂指什么未同步 | `TimetableSettingsScreen.kt:85/:88` `ifBlank { "未同步" }`，渲染为学期行标题（:165）及「当前：未同步」（:147/:150/:152） | 空状态/兜底话术 | 全仓同词均带主语：`today/TodayScreen.kt:916`「课表未同步」；模块自身失败文案用「暂未获取到学期列表」（:147），兜底名与失败句式不呼应 | 低 | 改带主语或与失败句对齐：「学期未同步」或「暂未获取到学期」 |
| V13 | 分组标题写法不统一：同一页两个分区用组件、一个手搓行；节次行编号重复呈现 | `TimetableSettingsScreen.kt:138` `SectionHeader("学期")`、`:189` `SectionHeader("教学楼作息")`；但 `:204-213`「其余节次」为手搓 `Row{ Icon + Text("其余节次", headlineStyle()) }`（无 `SectionHeader` 的 heading 语义与 T24/B8 间距令牌）；行内编号重复：`:234-239` 圆形数字徽章 + `:242`「第 ${time.section} 节」同行双份节号 | 组件/层级一致性 | `SectionHeader` 定义在 `PrismComponents.kt:349-369`（含 `semantics { heading() }` :366；间距令牌 `PrismSectionHeaderPadding` `PrismTokens.kt:253-258`） | 低 | :212 改 `SectionHeader("其余节次")`（图标如需保留可走其 action 槽或移到卡内首行）；节次行二选一：留徽章数字删「第N节」文字，或删徽章保留文字 |
| V14 | 「全天空闲」标题与正文重复，且「所选日期」在默认今天时指代不清 | `ClassroomComponents.kt:563` `CardHeader("全天空闲")` + `:566`「…间教室在所选日期全天空闲」（同词同行两现）；「本楼」分支说「本楼」，「全部」分支说「已查询」，两分支平行结构不同；日期常量默认是今天（`FreeClassroomsScreen.kt:114`），文案「所选日期」暗示用户已主动选择 | 句式/指代 | 对照同页计数行 `:454`「X 间教室 · Y 栋楼」为短句式；模块计数句式总体简洁（见第 4 节） | 低 | 正文删尾词：「已查询 X 间教室全天空闲」/「本楼 X 间教室全天空闲」；「所选日期」改为动态日期（同 :315 的 `TimeText.monthDay`）或「所选日期」统一为「该日期」 |
| V15 | 刷新按钮读屏名按 refreshing 状态改写，违反组件契约、状态被读两遍 | `FreeClassroomsScreen.kt:296` `contentDescription = if (refreshing) "正在刷新空闲教室" else "刷新空闲教室"`；组件本身在刷新时已追加状态描述「正在刷新」（`PrismRefreshButton.kt:64-67` `refreshingSemantics`） | 读屏文案/组件契约 | 组件文档明文禁止此写法：`PrismRefreshButton.kt:26-27`「contentDescription 传稳定的动作标签…不要自己按 refreshing 改文案，否则忙碌状态会被读两遍」；模块内正确先例：`TimetableScreen.kt:587` 传稳定名「刷新课表」。（模块外 `ShowerScreens.kt:810`、`ShowerDeviceScreens.kt:318` 有同类写法，不计入本模块） | 中 | 改传稳定名「刷新空闲教室」，忙碌状态交给组件的「正在刷新」状态描述 |
| V16 | 同一文案字面量多处重复硬编码、无收敛常量；一处已成死文案且与现行显示不一致 | 重复字面量：「选择节次」`ClassroomFilters.kt:307/:318`、「选择教学楼」`:385/:397`（paneTitle 与可见标题各一份，语义上可接受但字面量双写）、「课表加载中」`TimetableScreen.kt:844/:940`、`第 $week 周` `:818/:820/:838/:890`、「暂未获取到学期列表。当前：…」`TimetableSettingsScreen.kt:147/:150`、「未同步」`:85/:88`；死文案：`ClassroomFilters.kt:82-86` `dateChipLabel()` 全仓仅此 1 处定义、0 调用（grep 核实），其文案「今天 · 周一 09.30」与现行 `DateFilterControl`「不再写今天」（:116 注释）相抵触；模块内已有正确收敛先例：`TimetableScreen.kt:723` `UNBOUND_MESSAGE` 常量两处共用 | 维护性/一致性 | 全仓 UI 文案普遍硬编码于界面文件（`res/values/strings.xml` 仅 app_name 与小组件文案，`stringResource` 全仓 0 处），故不以资源化为要求；但同文件内重复字面量应收敛，正如 `UNBOUND_MESSAGE`（:723）与 `WeekdayLabels`（`ClassroomFilters.kt:73`）的既有做法 | 低 | 同文件重复字面量提常量（如 `其余节次` 标题、加载标签、重复失败句各提炼一处）；删除无调用的 `dateChipLabel`（:82-86） |

### 2.1 本模块做对了、未计入问题的文案点（防误报）

- 「已刷新」成功提示（`TimetableScreen.kt:554`）与全仓主流一致（`life/LifeScreen.kt:184`、`today/TodayScreen.kt:403`、`study/AffairsScreens.kt:230`）。
- 「重试」按钮词（`TimetableSettingsScreen.kt:184`、`TimetableScreen.kt:822`）与基线默认一致（`PrismScreenState.kt:54`、`PrismControls.kt:345`、`ScreenScaffold.kt:153/:182`）；「重试失败楼栋」(`ClassroomComponents.kt:516`) 带对象后缀属合理变体。
- 登录拦截句式「登录教务后才能 X」（`TimetableScreen.kt:277/:530`）与全仓一致（`study/AffairsScreens.kt:224/:371`、`study/CourseSelectScreen.kt:116`），且目的地句「到「我的 → 凭证中心」登录教务」两页逐字相同（`TimetableScreen.kt:771`、`FreeClassroomsScreen.kt:479`）。
- 失败前缀「X失败：原因」(`TimetableScreen.kt:513/:547`、`FreeClassroomsScreen.kt:169/:247`) 与主流一致（`life/LifeScreen.kt:192`、`today/TodayScreen.kt:405` 均为「刷新失败：…」）。
- 日期/时间本体格式走统一助手：`TimeText.monthDay`（`TimetableScreen.kt:479/:1115/:1214`、`FreeClassroomsScreen.kt:316`）与 `formatUpdatedAt`（`TimetableScreen.kt:482`→`UiState.kt:80`），无自拼「M月d日」。

## 3. 动效与交互反馈问题表

| 编号 | 问题 | 证据（文件:行号 + 原文） | 类型 | 对照依据 | 严重度 | 建议 |
| --- | --- | --- | --- | --- | --- | --- |
| D01 | 结果区过渡硬编码 210/90 毫秒，数值复制了 tab 规格却不用规格本身，且缓动与规格不一致 | `FreeClassroomsScreen.kt:363-364`：`fadeIn(motion.tween(210, delayMillis = 90)) togetherWith fadeOut(motion.tween(90))`（无缩放、默认 StandardEasing） | 时长/缓动令牌 | 210/90 的出处是 tab 规格：`PrismMotion.kt:98-109` `tabEnter`（210 + Decelerate + 0.98 缩放）/`tabExit`（90 + Accelerate）；全模块唯一的字面量时长段。合规先例：`ScreenScaffold.kt:192-193` 状态切换用 `motion.tween(PrismMotion.Quick/Fast)`，全局导航直接用规格 `app/UnionApp.kt:760-777`（`PrismSpec.tabEnter/pushEnter/popEnter`）。注：`motion.tween` 经 `PrismMotionConfig`（`PrismMotion.kt:161-165`）退化 snap，减少动效仍生效，本条只指参数漂移风险 | 中 | 二选一：直接复用 `PrismSpec.tabEnter/tabExit` 做 `transitionSpec`；或在 `PrismMotion` 增命名规格（fade-through + 进入延迟）后引用。禁止页面层再写裸毫秒数字面量 |
| D02 | 日期选择用 M3 默认 `DatePickerDialog`，是模块内唯一的非 Prism 弹层；弹入动画、形状、按钮排版全走 M3 默认 | `FreeClassroomsScreen.kt:565-585` `DatePickerDialog(...)`（内含 :576「确定」/:580「取消」两个 `PrismTextButton`，但容器动画/形状非 Prism） | 弹窗出现方式 | Prism 基线：`PrismComponents.kt:1090` `PrismAlertDialog` 进场 fade + 0.92→1 `springSnappy`（:1121-1125）、退场 `Quick+Accelerate` + 关闭延迟 `Quick+20`（:1110、:1126-1130）、按钮等宽/堆叠自适应（`PrismDialogActions.kt:54-64`）；全仓对话框调用均为 `PrismAlertDialog`，M3 `DatePickerDialog` 仅此一处（import :18、调用 :565）。模块内其余选择器（学期/节次/教学楼）均走 `PrismSnapSheet`（`TimetableSettingsScreen.kt:287`、`ClassroomFilters.kt:307/:385`） | 中 | 日期弹层改走 Prism 体系：包进 `PrismSnapSheet`（与同页节次/教学楼选择器同形）或为 `PrismAlertDialog` 增内容槽；按钮词随之与 D05 一并定规约 |
| D03 | 加载反馈四分：纯文本卡、转圈块（且为不可达分支）、手搓骨架行、纯文本行；周页占位注释称「轻骨架」实为纯文本 | `TimetableScreen.kt:830-850` `TimetablePagePlaceholder` 纯文本「第 $week 周」「课表加载中」无骨架无转圈（调用点 :653 绑定预读、:676 邻周未就位；:675 注释却称「给一块轻骨架」）；`TimetableScreen.kt:938-942` `TimetableGrid` 空数据走 `PrismLoadingBlock(label = "课表加载中")` 转圈——该函数全仓仅 :685 一个调用点且恒传 Ready 数据，此分支不可达，与占位逻辑重复表意；`TimetableSettingsScreen.kt:146` 纯文本「正在加载学期列表…」；合格先例在本模块内：`FreeClassroomsScreen.kt:488` → `ClassroomComponents.kt:576-615` `ClassroomSkeleton` 用 `PrismSkeleton` 块按真实行形排布 | 加载反馈/骨架统一 | 基线：`ScreenScaffold.kt:199-202` Loading→`PrismSkeletonList`（`PrismScreenState.kt:28`「首次加载才铺骨架屏」）；骨架组件规范 `PrismSkeleton.kt:68/:107-111`「形状越接近内容越好；扫光共享进度」 | 中 | 定两档：整页/整周加载→`PrismSkeletonList` 式骨架（周页占位 :830 改骨架块，与 :675 注释相符）；局部小块→`PrismLoadingBlock`。删除不可达的 :938-942 分支或让占位与网格共用同一实现，消除「课表加载中」双实现 |
| D04 | 设置页学期列表「重试」点击后无进度反馈（已有旧列表时连加载态都不进） | `TimetableSettingsScreen.kt:94` `if (previous.isEmpty())` 才置 Loading（有旧列表则 :139-171 继续显示旧行、无任何指示）；`:181-185` 重试为普通 `PrismTextButton`「重试」，无转圈、无禁用态；成功后列表静默替换 | 点击即时反馈 | 同模块基线：顶栏刷新走 `refreshing` 旗标 + 旋转图标（`TimetableScreen.kt:534` 置位、:585-589 `PrismRefreshButton`，组件旋转实现 `PrismRefreshButton.kt:37-47`）；`FreeClassroomsScreen.kt:268/:294-299` 刷新期间按钮以 `enabled` 收敛。基线组件契约见 `PrismRefreshButton.kt:19-27` | 中 | 重试期置位 refreshing 并给按钮转圈/禁用（复用 `PrismRefreshButton` 或给行内按钮加忙碌语义）；至少点击瞬间显示「正在加载学期列表…」行内提示，结束后撤下 |
| D05 | 同页三种选择确认模型并存（即时生效关抽屉 / 草稿后「应用」/ 对话框「确定」），确认动词三套 | 即时：教学楼 `ClassroomFilters.kt:401-404`/`417-420`/`431-434` 点行即 `onSelect+onDismiss`，学期 `TimetableSettingsScreen.kt:309-315` 点行即存即关；草稿：节次 `ClassroomFilters.kt:309` draft、:362「清空」只清草稿、:364-371「应用筛选」才提交关抽屉；对话框：日期 `FreeClassroomsScreen.kt:565-577` 选完点「确定」才生效（:580「取消」放弃）。三者同在空闲教室页 | 选择器提交模式/动词 | Prism 滚轮选择器为草稿式且词为「保存」（`PrismWheelPicker.kt:102` `confirmLabel = "保存"`）；模块内单选抽屉即时式与全局学期抽屉一致（`study/GradesScreen.kt:446-454` 点行即关），多选草稿式本身合理——问题在「即时/应用/确定」无成文分工、且日期用全仓唯一的泛词「确定」（UI 内 `Text("确定")` 仅 :576 一处） | 中 | 汇总定规约并写进组件文档：单选=点即生效关抽屉，多选=草稿+「应用筛选」，日期=确定——三档可保留，但须成文且动词归一：建议日期按钮改「保存」与滚轮选择器对齐，或三档分别命名「选择/应用/保存」并在各选择器入口处提示是否即时生效 |
| D06 | 跨多周跳转与状态整页替换为硬切，无过渡（与同模块淡入淡出基线不一致） | `TimetableScreen.kt:420-422` 相邻一页才滑动画，跨周直接 `changeWeek`；`:489-522` `goThisWeek` 先 `:495` 位移归零再整页换周数据；`TimetableSettingsScreen.kt:139-171` 学期卡在「文本行↔可点行」间直接互换，均无淡入淡出 | 状态切换动画 | 基线 `StateContent` 状态间淡入淡出（`ScreenScaffold.kt:188-194`，Quick 进/Fast 出经 reduced-motion 退化）；本模块内 `FreeClassroomsScreen.kt:360-369` 结果层已按此做 `AnimatedContent`。注：相邻周拖动/按钮滑页（`TimetableScreen.kt:393-397` 弹簧 + :627-649 跟手拖动）是刻意的连续手感设计，不在此列 | 低 | 多周跳转（键盘式连跳、「返回本周」）补一层淡入淡出（复用 `StateContent` 同款 Quick/Fast）；设置页卡片互换可加 `AnimatedContent` 或 `animateContentSize`（先例：`ClassroomFilters.kt:314/:393`） |
| D07 | 按压缩放与触觉反馈不齐：课程格无缩放无触觉，翻周触觉在动画完成后才响 | 课程格：`TimetableScreen.kt:1241-1243` 裸 `.clickable` 打开课程（有全局按压 ink，`ui/theme/Theme.kt:95` `LocalIndication provides PrismPressIndication`，但无 `prismPressScale`、无 haptics）；翻周触觉延迟：`TimetableScreen.kt:366` `haptics.select()` 在 `changeWeek` 内，按钮路径经 :427-431 动画结束后才触发（同文件 :490 `goThisWeek` 则是点击即响）；对照本模块其余控件均有缩放+触觉：`ClassroomFilters.kt:128/:175/:261/:283` `prismPressScale` 配 `:172 tap`/`:239/:253 select`/`:280 tap`，`ClassroomComponents.kt:396` 按下松开响 `haptics.tap()` 且 :420-425 方块缩放 | 按压/触觉即时性 | 基线：`PrismPress.kt:148-162` `prismPressScale`（0.985 缩放 + `PrismSpec.pressDown/Up` 弹簧 + reduced-motion 豁免）；结果触觉只经宿主一处（`PrismMessenger.kt:111-117/:123-125`）——本模块无双响问题，仅即时性问题 | 低 | 课程格补点击瞬间触觉（`select` 或 `tap`，与节次方块 :396 对齐）；翻周按钮路径在点击启动动画时即响、滑到位不再补响；缩放可视网格密度豁免（格子过密），但触觉不应豁免 |

### 3.1 经核实合规、未计入问题的动效点（防误报）

- 令牌化总体良好：6 文件无裸 `tween()`/`spring()` 调用（grep 核实）。翻周弹簧走 `motion.springSmooth(stiffness)`（`TimetableScreen.kt:395`，默认 `Spring.StiffnessMediumLow` :386）与滚轮吸附同源（`PrismWheelPicker.kt:311` 同款写法、`PrismDragSnap.kt:61-66` 明示共用），且关闭动效时在 :387-392 直接落位——属项目既定范式，非私自定义。
- 列表项动画合规：`ClassroomComponents.kt:218-222/:228-232/:246-250` 三处 `animateItem(fadeIn=Quick, placement=springSmooth(), fadeOut=Fast)` 全走 `rememberPrismMotion`，与 `today/TodayScreen.kt:571`、`homework/HomeworkScreen.kt:671` 等主流写法一致（规格在三处重复字面，见第 5 节存疑）。
- `animateContentSize` 均用 `motion.tween(PrismMotion.Quick)`（`FreeClassroomsScreen.kt:430`、`ClassroomFilters.kt:314/:393`）；数字计数用 `PrismAnimatedText`（`FreeClassroomsScreen.kt:453`，组件内 reduced-motion 直接渲染 `PrismAnimatedText.kt:33-41`）。
- 三个选择抽屉统一 `PrismSnapSheet`，进场 `PrismSpec.sheetIn`、退场 `Quick+Accelerate` 且关闭动效 snap（`PrismSnapSheet.kt:138-147`）；学期抽屉刻意保持组合等收起动画（`TimetableSettingsScreen.kt:261-262`），符合组件 :95-98 契约。
- 页面转场由导航层统一承担（`app/UnionApp.kt:760-777` tab/push/pop 规格 + 动画开关门控），本模块页面无私自转场定义。
- 刷新反馈已单点收敛：下拉与顶栏共用同一 `refreshing`（`TimetableScreen.kt:162` 注释、:562-565 `PrismRefreshContainer` + :585-589 按钮），符合 `PrismScreenState.kt:71-88` 契约；课表无 `haptics.success/error` 双响（:547/:554 只发消息，触觉由宿主 `PrismMessenger.kt:111-117` 播放）。

## 4. 做得统一、可作全仓基线的做法

1. **登录引导句逐字统一**：未登录空态副标题「到「我的 → 凭证中心」登录教务」两页相同（`TimetableScreen.kt:771`、`FreeClassroomsScreen.kt:479`），动作统一走 `GoLoginButton` 默认词「去登录」(`ui/common/GoLoginButton.kt:18`，调用点 `TimetableScreen.kt:772/:814`、`FreeClassroomsScreen.kt:480`)。
2. **登录拦截提示句式统一**：「登录教务后才能＋动词＋对象」(`TimetableScreen.kt:277` 加载课表、`:530` 刷新课表)，与成绩/通知/学籍页一致（见上表注）；失败句式「X失败：原因」(`TimetableScreen.kt:513/:547`、`FreeClassroomsScreen.kt:169/:247`) 与今日/生活页一致。
3. **日期时间走助手不自拼**：`TimeText.monthDay`（MM.dd 基准，见 `core/TimeText.kt:46-49` 及其规范注释）覆盖课表头、周范围、空格教室日期；页头更新时间走 `formatUpdatedAt`(`TimetableScreen.kt:482`)。这是全仓时间文案唯一推荐路径，本模块零违规。
4. **数字与单位间距统一**：量词前留空格——「X 间教室 · Y 栋」(正确写法 `FreeClassroomsScreen.kt:454` 除「栋楼」词形外间距合规）、「$capacity 座」(`ClassroomComponents.kt:364`)、「共 $maxWeek 周」(`TimetableScreen.kt:897`)、「空闲 $free 节」(`ClassroomComponents.kt:124`)，无「10节」「3栋」式粘连。聚合计数行 `PrismAnimatedText` 叠等宽数字防抖（`FreeClassroomsScreen.kt:453`）。
5. **时段词与全仓对齐**：筛选预设上午/下午/晚上/全天（`ClassroomFilters.kt:76-79`）与今天页分组词一致（`today/TodayScreen.kt:1728`「上午课程/下午课程/晚上课程」）；午休/晚休与作息域定义一致（`domain/TimetableSchedule.kt:90/:93`），两页（设置 `TimetableSettingsScreen.kt:220/:252`、课表 `TimetableScreen.kt:1313/:1321`）用词相同。
6. **周切换手感双路合一**：拖动翻页与按钮翻页共用同一弹簧路径与同帧换页（`TimetableScreen.kt:413-416` 注释与实现 :427-432），关闭动效时双路同为直落（:387-392）；周末列数、今天高亮、当天「现在」线只按当前周生效（:989-999、:1058-1074），无跨周误亮。
7. **返回本周占位不跳动**：按钮与「本周」状态词同槽位（`TimetableScreen.kt:912-924`），宽度按「返回本周」文案实测预留（:864-865），状态切换零布局位移。
8. **节次方块的读屏等价实现**：10dp 方块以横坐标点按定位（`ClassroomComponents.kt:387-401`）同时给出摘要 + 逐节具名动作（:403-413「第 N 节，状态」），课表格子同理拼完整 spoken 描述（`TimetableScreen.kt:1215-1222`，含星期+日期+地点+教师），是「图形信息必须有文字等价」的好范例。
9. **无第二人称、语气一致**：6 文件全部中文文案无「你」字，指令式与陈述式混排稳定（按钮用动词原形如「重试/清空筛选（应为清除，见 V04）」，提示用「登录教务后…」式），无口语化突变。
10. **骨架按真实形状**：`ClassroomSkeleton`（`ClassroomComponents.kt:576-615`）按「表头数字 + 教室行 + 10 方块」排布并共用 `PrismSkeleton` 扫光，符合 `PrismSkeleton.kt:107-111` 规范，是 D03 整改时应抄的模块内范例。

## 5. 跨页疑问（需汇总阶段跨页比对，本模块不单独定论）

以下条目有行号证据但定性依赖跨页规约，单列存疑，不计入 V/D 计数：

| 编号 | 疑问 | 证据 | 需汇总确认的点 |
| --- | --- | --- | --- |
| Q01 | 下拉刷新覆盖不一致 | 课表有下拉+顶栏双刷新（`TimetableScreen.kt:562-565/:585-589`）；空闲教室只有顶栏按钮无下拉（`FreeClassroomsScreen.kt:294-299`，文件内无 `PullToRefresh`）；课表设置两者皆无（仅失败行「重试」`TimetableSettingsScreen.kt:181-185`） | 全仓列表页规约：是否「可滚动页必须下拉刷新」。注意成绩/选课页也只有顶栏刷新（`study/GradesScreen.kt:336` 附近无下拉容器），需统一裁定后再定空闲教室是否补下拉 |
| Q02 | 读屏范围用「至」是否应豁免统一 | `TimetableScreen.kt:1219` spoken 用「至」，其余可用 `–` 读作「到」亦可 | 汇总定：读屏长句是否统一「至」；若豁免，V02 的建议范围收窄为可见文案 |
| Q03 | 日期前后词「前一天/后一天」 | `ClassroomFilters.kt:115`「前一天」/`:148`「后一天」，全仓无「下一天」先例；模块内方向词范式为「上一周/下一周」(`TimetableScreen.kt:880/:905`) | 汇总定方向词表：天用「前一天/下一天」还是维持「前一天/后一天」这对固定搭配 |
| Q04 | 标题式登录句无「才能」，与拦截句式差一拍 | 标题：`TimetableScreen.kt:723`「登录教务后查看课表」、`FreeClassroomsScreen.kt:478`「登录教务后查询空闲教室」；拦截消息带「才能」（:277/:530）。且同一页内动词不同：标题「查看」vs 重试拦截「加载」 | 标题可豁免「才能」（省字），但同页动词建议统一：查看/加载二选一 |
| Q05 | 周次数字无数字动画 | 周次标签为裸 `Text`（`TimetableScreen.kt:889-895`），liveWeek 跨半页即换值（:461-474）；同模块计数用 `PrismAnimatedText`（`FreeClassroomsScreen.kt:453`，基线见 `PrismAnimatedText.kt:17-22`） | 拖动场景数字滚动可能与手势打架，需在真机手感验证后定；若豁免拖动态，静止态按钮翻周可启用 |
| Q06 | 结果层双层动画叠加 | `FreeClassroomsScreen.kt:360-369` 父层淡入淡出 + `ClassroomComponents.kt:218-250` 列表项 `animateItem` 同步播放 | 汇总抽查观感：双层同放是否显重复；若需收敛，定「整页过渡与列表项动画不同时启用」的档位 |
| Q07 | 选择器动词分工未成文 | 「确定」(`FreeClassroomsScreen.kt:576`)、「保存」(`PrismWheelPicker.kt:102`)、「应用筛选」(`ClassroomFilters.kt:370`) 三词并存，语义各有道理 | 汇总需产出选择器动词表（单选即时/多选应用/滚轮保存/日期确定）后本模块 D05 才能逐条落字 |
| Q08 | `animateItem` 规格三处复制 | `ClassroomComponents.kt:218-222/:228-232/:246-250` 同一规格写三遍；全仓 `animateItem` 写法多为同款复制（如 `homework/HomeworkScreen.kt:671` 起七处） | 非一致性问题，属可维护性；汇总可考虑在 Prism 增 `Modifier.prismAnimateItem()` 扩展统一收口 |

## 6. 自查记录

撰写后回读源码抽查 ≥5 条，逐条核对行号与原文（核对结果见交付回复）。重点复核项：V01（:575 与 Routes:39 对照）、V02（:245/:479/:1219 三形态原文）、V04（:531/:362 与 Filters:278/:288）、V07（:100/:146）、V15（:296 与 `PrismRefreshButton.kt:26-27`）、D01（:363-364 与 `PrismMotion.kt:98-109`）、D03（:675 注释与 :830-850 实现、:940 不可达分支的唯一调用点 :685）、D04（:94 与 :181-185）。
