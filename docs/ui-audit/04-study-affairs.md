---
title: 04 学习事务模块 UI 文案与动效统一性审计
date: 2026-12-10
status: 已完成
tags:
  - 审计
---

# 04 学习事务模块 UI 文案与动效统一性审计

## 1. 审计范围

只审计以下四个文件（清单外文件仅作全仓对照搜索，不计入本模块问题数）：

| 文件 | 行数 |
| --- | --- |
| `app/src/main/java/com/union/campus/ui/screens/study/AffairsScreens.kt` | 707 |
| `app/src/main/java/com/union/campus/ui/screens/study/EvaluationScreen.kt` | 611 |
| `app/src/main/java/com/union/campus/ui/screens/study/CourseSelectScreen.kt` | 340 |
| `app/src/main/java/com/union/campus/ui/screens/study/NoticeBody.kt` | 160 |
| 合计 | 1818 |

本报告表格中行号均指上表文件行号，简写为 `AffairsScreens.kt:NNN`、`EvaluationScreen.kt:NNN`、`CourseSelectScreen.kt:NNN`、`NoticeBody.kt:NNN`。

动效/状态基线对照（先读后审）：`ui/prism/PrismMotion.kt`（241 行，令牌 `PrismMotion`/`PrismSpec` 与 `rememberPrismMotion()` 减少动效收口）、`PrismTokens.kt`（258 行）、`PrismPress.kt`（按压指示与 `prismPressScale`）、`PrismMessenger.kt`（全局轻提示宿主）、`PrismDialogActions.kt`（对话框动作自适应布局）、`PrismScreenState.kt`（屏幕状态包装，默认空态标题「暂无数据」:51、重试钮「重试」:54）、`PrismSkeleton.kt`（骨架扫光）；另核对了实际渲染入口 `ui/common/ScreenScaffold.kt` 的 `StateContent`（:171-231）与 `UiFailure.bannerTitle`（:119-123）、`ui/common/GoLoginButton.kt`、`PrismComponents.kt` 的 `PrismButton`（:945-1044）、`PrismAlertDialog`（:1090-1183）、`NullStatus`（:858-906）、`PrismControls.kt` 的 `PrismLoadingBlock`（:309-337）、`PrismErrorState`（:341-389）。

取证方法：对每个候选问题在全仓 `rg` 搜索同类写法并计数（「已刷新」7 处、「教学评价」官方名出处、默认重试钮「重试」出处等见下表对照列）。本模块四文件对动画令牌的搜索结果为 **0 命中**：`tween|spring\(|durationMillis|Animated|PrismMotion|rememberPrismMotion|prismPressScale|indication` 在四文件中无任何一处（退出码 1），即本模块没有任何硬编码时长/缓动，动效全部经 Prism 组件进入——此点本身即是基线做法（见第 4 节 B6），动效问题主要出在「绕开统一状态通道」而非私自写参数。

结论计数：**文案问题 15 类（约 55 处）；动效问题 4 类（5 处）。高严重度 1 条（C3）、中严重度 4 条（C1、C2、M1、M2），其余为低。**

## 2. 文案问题表

| # | 问题与全部出现位置 | 原文（摘录） | 类型 | 对照依据（全仓主流写法） | 严重度 | 建议统一写法 |
| --- | --- | --- | --- | --- | --- | --- |
| C1 | 同一功能三套叫法：标题/入口用「教学评价」，页内列表与按钮用「评教」，动作与结果用「评价」。语言学上的「评教」字样在 `EvaluationScreen.kt` 共 15 行：128、190、196、203、206、219、260、279、282、288、294、356、392、414、424；「教学评价」在同文件 253（页标题）、315（分组头兜底）；「评价」在 165、186、190、198、383、474、588 等动作/结果句中。行尾状态标签另用裸动词「评价/查看」:328 | 页标题「教学评价」:253；「评教列表加载失败：…」:128；对话框标题「评教结果」:219；加载标签「评教列表加载中」:279 vs「评价问卷加载中」:383；主按钮「提交评价」:474 | 术语不一致（同一概念多名） | 官方名见 `navigation/Routes.kt:52` `Evaluation("evaluation", "教学评价")`；`AcademicsScreen.kt:254` 入口标题、`AffairsScreens.kt:140` 入口标题均为「教学评价」；全仓「评教」仅本模块 EvaluationScreen 占 15 行（其余为提醒模块的截止提醒语境） | 中 | 页标题与各入口不动；页内指称统一为「教学评价」全称（如「教学评价列表加载中」），或反之统一短称并改页标题——二选一全仓定调后替换 15 处「评教」；动作句「提交评价」可保留为动词短语但与名词指称区分 |
| C2 | 同一「重试/刷新」动作在评教页出现四种标签：整页错误钮「重新加载」:283；横幅动作「重试」:303；空态与不确定态整宽按钮「刷新评教列表」:294、:424；问卷错误整宽按钮「重新加载问卷」:389。另问卷错误未用 `PrismErrorState` 自带重试（:385 只渲染文案），而是下方另拼整宽 `PrismButton` | `retryText = "重新加载"`:283；`actionLabel = "重试"`:303；`Text("刷新评教列表")`:294/:424；`Text("重新加载问卷")`:389 | 按钮动词不统一 | 默认重试钮文案全仓统一为「重试」：`PrismControls.kt:345`、`ScreenScaffold.kt:182`、`PrismScreenState.kt:54`；`TimetableScreen.kt:822` 显式传 `retryText = "重试"`；全仓显式写「重新加载」的只有本文件 :283 | 中 | 列表/问卷两处错误态都走 `PrismErrorState` 自带 `onRetry`+`retryText`，文案统一「重试」（可加对象语境时用横幅的「重试」样式）；「刷新评教列表」只保留给顶栏刷新语义（:260 描述），不再作错误态按钮 |
| C3 | 未绑定教务时评教页是死循环：`isBound()` 为假只写一条文字错误（:118），随后整页错误态只给「重新加载」按钮（:281-285），重试必然再次得到同一句未绑定提示，全页没有去登录/去凭证中心的入口。同一模块其余三页都有一步登录 | `listError = "到「我的 → 凭证中心」登录教务"`:118；`PrismErrorState(message = …, retryText = "重新加载", onRetry = ::refreshCourses)`:281-285（无登录动作） | 错误提示无出路（同类页面行为不一致） | `ui/common/GoLoginButton.kt:15-23` 统一「去登录」按钮（默认文案 :18）；`ScreenScaffold.kt:213` 鉴权失败错误态自动挂 `authAction`；本模块 `AffairsScreens.kt:281`、`CourseSelectScreen.kt:174,189` 均提供 `GoLoginButton` | **高** | 未绑定时列表错误态加 `GoLoginButton(onClick = 凭证中心)`（或改用 `StateContent`+`authAction` 通道）；文字路径句可保留为提示，但不能是唯一出路 |
| C4 | 「没登录去哪儿」在本模块三种说法并存：空态副标题式「登录教务后查看 X」（`AffairsScreens.kt:223` 学籍档案、:370 通知；`CourseSelectScreen.kt:115` 可选课程）、轻提示式「登录教务后才能查看 X」（`AffairsScreens.kt:224`、:371；`CourseSelectScreen.kt:116`）、路径式「到『我的 → 凭证中心』登录教务」(`EvaluationScreen.kt:118`) | 「登录教务后查看学籍档案」:223；「登录教务后才能查看通知」:371；「到『我的 → 凭证中心』登录教务」:118 | 同义提示多措辞 | 路径式是全仓主流未绑定引导：`GradesScreen.kt:189`、`TimetableScreen.kt:771`、`FreeClassroomsScreen.kt:478-479`、`DetailScreens.kt:418`；且 `StateContent` 鉴权提示固定为「登录入口：『我的 → 凭证中心』」(`ScreenScaffold.kt:209`)。模块内「登录教务后查看 X」仅与 `TimetableScreen.kt:723` 的课表常量同式 | 低 | 二选一：空态副标题统一路径式「到『我的 → 凭证中心』登录教务」+ 按钮「去登录」；或统一「登录教务后查看 X」。与 C3 一并收口 |
| C5 | 刷新失败保留旧内容时动词在相邻分支间变化：`AffairsScreens.kt:389`「已保留上次的内容」、:391「已保留上次的内容」，:396 同场景却作「已显示上次的内容」；学籍页 :205 用「已显示上次的学籍信息」 | 「没取到新通知，已保留上次的内容」:389；「暂时没取到新通知，已显示上次的内容」:396 | 同义提示措辞漂移 | 统一横幅标题文案为「显示上次内容」式：`ScreenScaffold.kt:122`「刷新失败，显示上次内容」/「登录已失效，显示上次内容」；`GradesScreen.kt:393`「刷新失败，显示上次成绩」；`:268`「登录已失效，显示上次成绩。…」——主流用「显示」不用「保留」 | 低 | 389、391 改「已显示上次的内容」与横幅口径对齐；若保留轻提示通道，句式统一为「（暂时）没取到新通知，已显示上次的内容」 |
| C6 | 通用异常兜底文案缺少模块内其余三页都有的「X 加载失败：」前缀：通知页 generic catch 只透传原始信息（`AffairsScreens.kt:415`），而学籍页 :237「学籍信息加载失败：」、选课页 `CourseSelectScreen.kt:144`「选课加载失败：」、评教页 :128「评教列表加载失败：」、:155「问卷加载失败：」都带前缀，用户看通知页失败时不知失败对象 | `reportFailure(e.userFacingMessage())`:415（无前缀） | 错误提示格式不一致 | 「X 加载失败：${}」前缀式是全仓主流：`ElectricScreens.kt:141`「钱包加载失败：」、:461「电费加载失败：」、:491「电量加载失败：」、`FreeClassroomsScreen.kt:169`「教学楼加载失败：」等十余处 | 低 | :415 改 `reportFailure("教务通知加载失败：${e.userFacingMessage()}")` |
| C7 | 句末句号在同一结果弹窗通道内不一致，有句号五处（`EvaluationScreen.kt:186`「评价已提交。」、:190 末句、:196、:203、:206 均以「。」收尾），同通道的兜底句 :198「教务未接受本次评价」无句号；且同一句「暂不支持的题型…」在本页 :588 带句号「无法提交评价。」，在校验层 `data/repo/EvaluationContract.kt:156` 无句号（该校验文案经页底提示条 `EvaluationScreen.kt:462-467` 与弹窗 :200 两种通道露出，同一句话两种标点） | 「评价已提交。」:186 vs「教务未接受本次评价」:198；「暂不支持的题型，无法提交评价。」:588 vs `EvaluationContract.kt:156` 同句无句号 | 标点不一致 | 本页弹窗通道内主流为带句号的完整句（186、190、196、203、206 五处，并见对话框正文 :165「…无法修改。」、页内说明 :411「当前不可修改评价。」、:425）；`GradesScreen.kt:268` 轻提示完整句亦以「。」收尾。轻提示通道模块内则普遍不带句号（见 B 节），两通道须分开定调 | 低 | 弹窗通道统一带「。」（补 :198 句号）；「暂不支持的题型，无法提交评价。」两处抽同一常量或统一标点 |
| C8 | 「没拿到数据」修饰词两式：选课页「当前未获取到可选课程」(`CourseSelectScreen.kt:134`、复用于轻提示 :137)；其余两页用「暂未获取到 X」(`EvaluationScreen.kt:392`「暂未获取到评价题目」、`AffairsScreens.kt:688`「暂未获取到通知正文」) | 「当前未获取到可选课程」:134 vs「暂未获取到通知正文」:688 | 同义提示措辞不一致 | 全仓同式主流为「暂未获取到」：`TimetableSettingsScreen.kt:147,150`「暂未获取到学期列表」；「当前未获取到」仅选课页两处 | 低 | 选课页统一「暂未获取到可选课程」 |
| C9 | 课程名兜底用「课程 $i」且序号从 0 起（`mapIndexed` 第 3 行起直接截取下标），用户在列表标题会看到「课程 0」「课程 1」式假名，位置 `CourseSelectScreen.kt:128` | `.ifBlank { "课程 $i" }`:128 | 空值兜底文案不规范（且序号怪异） | 全仓主流兜底是「未命名课程」：`data/repo/JwRepository.kt:601`、`data/repo/XxtParse.kt:98`；本模块内通知兜底亦为「未命名通知」(`AffairsScreens.kt:504`) | 低 | 改 `.ifBlank { "未命名课程" }` |
| C10 | 空态标题句式两式：学籍/通知页用「还没有 X」(`AffairsScreens.kt:278`「还没有学籍信息」、:477「还没有教务通知」)，选课页与评教页用「暂无 X」(`CourseSelectScreen.kt:187`「暂无可选课程」、`EvaluationScreen.kt:288`「暂无评教课程」) | 「还没有教务通知」:477 vs「暂无可选课程」:187 | 空状态话术不统一 | 组件默认空态标题为「暂无数据」(`PrismScreenState.kt:51`、`ScreenScaffold.kt:177`)；全仓显式 `emptyTitle` 仅五处（本模块四处 + `GradesScreen.kt:380`「登录教务后查看成绩」），模块内即自成两式 | 低 | 四处统一「暂无 X」式（或统一「还没有 X」并记录为全仓基线待汇总定调） |
| C11 | 同一页对象在标题与正文中的叫法漂移：标题与入口称「学籍档案」(`AffairsScreens.kt:137` 入口、:258 页标题），空态与错误文案却称「学籍信息」(:278「还没有学籍信息」、:205「已显示上次的学籍信息」、:237「学籍信息加载失败：」） | 页标题「学籍档案」:258 vs「还没有学籍信息」:278 | 术语不一致 | 同页内主流应与标题一致；全仓搜索「学籍信息」仅出现于此页三句（:205、:237、:278），「学籍档案」为 :137、:258 及文件注释口径 | 低 | 278、205、237 的「学籍信息」统一改「学籍档案」，或全页改称「学籍信息」并同步 :137、:258 |
| C12 | 同一文件内「去登录」按钮手工拼接与统一组件混用：空态动作两处用 `PrismButton { Text("去登录") }` 手拼（`AffairsScreens.kt:279`、:444)，鉴权动作却正确使用 `GoLoginButton`（:281、:480)。选课页 :174、:189 两处都用组件 | `emptyAction = { PrismButton(onClick = onOpenCredentials) { Text("去登录") } }`:279、:444 | 未走统一助手函数（功能等价，纯一致性） | 统一助手在 `ui/common/GoLoginButton.kt:15-23`，默认文案「去登录」:18；全仓调用点含 `GradesScreen.kt`、`TimetableScreen.kt`、`HomeworkScreen.kt`、`CourseSelectScreen.kt:174,189` | 低 | :279、:444 改 `GoLoginButton(onClick = onOpenCredentials)` |
| C13 | 同一长句字面量在文件内重复手写、已出现近似变体，后续改一处易漂移：「提交后通常无法修改，提交前核对全部答案。」重复两处（`EvaluationScreen.kt:425`、:463）；「提交结果未确认。刷新评教列表核对，避免重复提交。」完整重复两处（:196、:206）另有带括号变体 :203 与页内先行版 :414「上次提交结果未确认，先刷新评教列表核对，不要重复提交。」；按钮文案「刷新评教列表」:294、:424 两处 | 「提交后通常无法修改，提交前核对全部答案。」:425/:463；「提交结果未确认。刷新评教列表核对，避免重复提交。」:196/:206 | 字符串重复硬编码、无收口 | 全仓同类重复长句多以文件内常量或组件参数收口（如 `TimetableScreen.kt:723` `UNBOUND_MESSAGE` 常量）；对话框结果钮「关闭」亦靠 `PrismAlertDialog` 参数统一 | 低 | 抽文件内 `private const`（如提交须知句、不确定态句），`EvaluationScreen.kt:203` 的括号变体改为拼接常量 |
| C14 | 范围连接号同一文件两种规则：时间范围用「 — 」（空格+全角破折号）两处 `EvaluationScreen.kt:321`、:375；分值范围用「–」（无空格半角 en dash）一处 :537，渲染为「分值 0–100 · 必答」 | `joinToString(" — ")`:321/:375 vs `joinToString("–")`:537 | 标点/连接号不一致 | 全仓 `ui/` 内带空格的「 — 」范围连接仅本页这两处，分值 en dash 亦仅 :537 一处，无更强主流可依；页内自洽应优先——同一文件出现两套规则即为不一致点本身 | 低 | 统一其一（建议「–」不带空格用于数值/时间范围，与 :537 对齐，并核对语言规范后全仓定调） |
| C15 | 确认弹窗确认钮与页底主钮动词不一致：页底提交钮「提交评价」(:474），弹窗确认钮却用泛动词「确认提交」(:166)，弹窗正文 :165 又作「提交『X』的评价？」。三处两种说法指同一动作 | `confirmText = "确认提交"`:166 vs `Text("提交评价")`:474 | 按钮动词用法不一致 | 全仓确认钮主流为「确认+对象」且与主动作同词：`BindElectricScreen.kt:449`「确认绑定」（主钮为绑定）、`PrivacyScreen.kt:103`「清除缓存」、`ShowerDeviceScreens.kt:254`「预约」直接用动作词——均无「确认提交」式泛词 | 低 | 确认钮改「确认提交评价」或直接「提交评价」（与 :474 同词），弹窗正文保持对象式表述 |

补充（不单独立项）：「暂不支持的题型」在页内题目卡片与校验层双写已计入 C7；「当前不可修改评价。」(`EvaluationScreen.kt:411`) 与校验层「该问卷当前不可提交」(`EvaluationContract.kt:135`) 语义相近但通道不同（只读提示 vs 提交校验），暂不计问题，见第 5 节。

## 3. 动效问题表

前提：四文件 0 处硬编码 `tween/spring/毫秒数`（见第 1 节），页面转场由根部 `PrismSpec`（`UnionApp.kt:760-778`）统一提供，`PrismButton` 按压缩放/加载转圈（`PrismComponents.kt:960-1010`）、`PrismAlertDialog` 进出场（:1118-1130）、`PrismRefreshContainer` 下拉刷新均走 `rememberPrismMotion()` 令牌并尊重减少动效——这些都不计问题。下列问题均为「绕开统一状态/转场通道」类：

| # | 问题与位置 | 原文（代码形态） | 类型 | 对照依据 | 严重度 | 建议 |
| --- | --- | --- | --- | --- | --- | --- |
| M1 | 评教页两处整页加载用转圈块而非骨架屏：列表加载 `EvaluationScreen.kt:279`、问卷加载 :383，与同模块其余三页经状态通道呈现的骨架扫光观感、布局占位不一致，加载完成时内容整块跳位 | `PrismLoadingBlock(label = "评教列表加载中")`:279；`PrismLoadingBlock(label = "评价问卷加载中")`:383 | 加载反馈不统一 | 同模块 `AffairsScreens.kt`（学籍 :275、通知 :474 走 `PrismScreenStateContent`）与 `CourseSelectScreen.kt:184` 走 `StateContent`，其 Loading 一律渲染 `PrismSkeletonList`（`ScreenScaffold.kt:199-202`）；`HomeworkScreen.kt:225-228` 同。注：全仓 `TimetableScreen.kt:940`、`DetailScreens.kt:414` 亦用 `PrismLoadingBlock` 作整页加载，属仓库级两派（见第 5 节），但模块内 3:1 不一致成立 | 中 | 列表加载改 `PrismSkeletonList`（或整体迁入 `StateContent`，见 M2）；问卷加载可保留块式但需全仓定调后统一 |
| M2 | 评教页列表↔问卷、加载/错误/内容三态靠 `when` 硬切整棵内容树，无淡入淡出：列表分支 `EvaluationScreen.kt:276-351` 与详情分支 :352-430 一帧互换，滚动位置重置的同时画面硬跳 | `if (item == null) { when { … } } else { … }`:276/:352（无 `AnimatedContent`） | 页面内状态切换无转场 | 统一通道 `StateContent` 以 `AnimatedContent`+`fadeIn(PrismMotion.Quick)`/`fadeOut(PrismMotion.Fast)` 切换四态（`ScreenScaffold.kt:188-197`，`contentKey = { it::class }`）；`HomeworkScreen.kt:208-219` 为同规格手写版（淡入 Quick、淡出 Fast + 稳定 key）。本模块四文件搜索 `AnimatedContent` 为 0 命中，但学籍/通知/选课页实际经 `StateContent` 获动画，唯评教页整页绕开 | 中 | 评教页三态（列表/加载/错误）迁入 `AnimatedContent`（规格同 `StateContent`：`motion.tween(PrismMotion.Quick/Fast)`），列表↔问卷至少给 fade-through；问卷内层（加载/错误/题目）在 :382 的 `when` 可同法处理 |
| M3 | 页底粘性提交条显隐硬切：`showSubmitBar` 布尔一翻，提交条整块出现/消失，列表区 `weight(1f)` 高度随之硬跳（`EvaluationScreen.kt:433-439`，提交条本体 :444-478） | `if (showSubmitBar) { EvaluationSubmitBar(…) }`:433-439 | 条件区出现/消失无动画 | 条件区显隐主流用 `AnimatedVisibility`（如 `RemindersScreen.kt:249,301`）或高度变化走 `animateContentSize(motion.tween(PrismMotion.Quick))`（`GradesScreen.kt:611`、`DetailScreens.kt:109,323,556` 的展开收起） | 低 | 提交条包 `AnimatedVisibility`（进场 fade+自下而上、退场反向），或给列表容器加 `animateContentSize` 平滑高度变化 |
| M4 | 提交结果成功也走打断式模态弹窗且需手动点「关闭」：成功句「评价已提交。」(:186）在 `submitResult` 弹窗呈现（:217-226），与本模块其余成功反馈的轻提示通道不一致（`AffairsScreens.kt:230,408`、`CourseSelectScreen.kt:137` 均为 `messenger.success("已刷新")`） | `PrismAlertDialog(title = "评教结果", confirmText = "关闭", dismissText = null)`:217-226 | 结果反馈通道不统一（点击后反馈） | `PrismMessenger.kt:57` 组件定位即「全局轻提示：替代『已取消排队』『解绑完成』这类打断式弹窗」，成功结果类触觉由宿主按 tone 统一播报（:110-118）；与 C2 的仓库内另一派（洗浴/解绑结果弹窗，如 `ShowerScreens.kt:782`）冲突，需汇总定调，故只列低 | 低 | 成功（:186、:190 前半）改 `messenger.success` 轻提示；仅「提交结果未确认」类（:196、:203、:206）保留弹窗，弹窗标题可改为更具体的「提交结果未确认」 |

已核查但不列问题：选项行按压反馈——评教单选/多选行（`EvaluationScreen.kt:520`、`556`）与选课课程行（`CourseSelectScreen.kt:220`）均用裸 `selectable/toggleable`+M3 单选钮/复选钮，仅落全局 `LocalIndication`（`PrismPressIndication`），无 `prismPressScale`；但全仓同式行（如 `SettingsScreen.kt:324-331`、`ClassroomFilters.kt:233`）亦无缩放，故判为仓库主流而非本模块问题（见第 5 节存疑）。通知筛选胶囊的选中变色由 `PrismChip` 内部令牌动画承担（`PrismControls.kt:86-113`），搜索过滤列表的即时换内容与各页 `StateContent` 对 Ready→Ready 不动画（`ScreenScaffold.kt:190`）一致，不计问题。

## 4. 做得统一、可作全仓基线的做法

- **B1 刷新成功轻提示全仓同词**：「已刷新」共 7 处一字不差——本模块 `AffairsScreens.kt:230`、:408、`CourseSelectScreen.kt:137`（成功分支），对照 `TimetableScreen.kt:554`、`AcademicsScreen.kt:135`、`TodayScreen.kt:403`、`LifeScreen.kt:184`；空结果不报假成功（`CourseSelectScreen.kt:137`「已刷新，当前未获取到可选课程」走 info tone，与 `GradesScreen.kt:276`「已刷新，暂无成绩」同式）。
- **B2 顶栏刷新可达性命名统一**：四页刷新钮描述均为「刷新+X」——「刷新学籍档案」(`AffairsScreens.kt:265`)、「刷新教务通知」(:454)、「刷新可选课程」(`CourseSelectScreen.kt:159`)、「刷新评教列表」(`EvaluationScreen.kt:260`)；且均为 `PrismRefreshButton`+`PrismRefreshContainer` 同一刷新通道，刷新中按钮转圈、已有内容不回骨架（`PrismScreenState.kt:27-28` 的 `initialLoading` 契约）。
- **B3 数字+单位格式与全仓一致**：学分一律「数值+空格+学分」（`EvaluationScreen.kt:331,361`、`CourseSelectScreen.kt:226,329`），与 `GradesScreen.kt:957`、`DetailScreens.kt:335` 同式；计数行结构一致——「匹配 N 条 · 共 M 条」(`AffairsScreens.kt:524`)、「匹配 N 门 · 共 M 门」(`CourseSelectScreen.kt:198`)、「待评 N 门 · 共 M 门」(`EvaluationScreen.kt:308`) 均用「 · 」分隔且无千分位（全仓 `ui/` 无 `NumberFormat`/%,d 习惯）。
- **B4 搜索无结果空态成对文案与成绩页一致**：「没有匹配的通知/课程」+副标题「换个关键词」+清除动作（`AffairsScreens.kt:489-497`、`CourseSelectScreen.kt:207-210`)，与 `GradesScreen.kt:598`「没有匹配的课程」及清除钮成对模式（`GradesScreen.kt:544` 描述「清除搜索」、:601 按钮「清除筛选」）同构——清查询用「清除搜索」、清筛选组合用「清除筛选」的区分全仓一致。
- **B5 对话框结果单钮与标题范式合规**：结果弹窗「评教结果」+单钮「关闭」(`EvaluationScreen.kt:219,221`) 与全仓主流一致（`ElectricScreens.kt:536`「解绑结果」/「关闭」、`ShowerScreens.kt:782`、`ShowerDeviceScreens.kt:288`）；取消钮「取消」由 `PrismAlertDialog` 默认提供（`PrismComponents.kt:1097`)，动作布局走 `PrismDialogActions` 自适应（`PrismDialogActions.kt:31-65`)，本模块未自拼弹窗按钮。
- **B6 动效零硬编码、令牌收口（本节最重要）**：四文件 `rg` 搜索 `tween|spring(|durationMillis|Animated|delay(` 为 0 命中；所有动效经组件：状态切换淡入淡出（`ScreenScaffold.kt:192-193`)、骨架扫光 1500ms（`PrismSkeleton.kt:61`)、按压指示与缩放（`PrismPress.kt:63,158-161`)、按钮加载转圈保留标签语义（`PrismComponents.kt:998,1004-1010`)、提交中防重复（`EvaluationScreen.kt:229,235,472` 拦返回并禁用钮）、下拉刷新（`PrismRefreshContainer`）。减少动效设置统一经 `rememberPrismMotion()` 退化为 `snap()`/静态环（`PrismMotion.kt:161-171`、`PrismControls.kt:290-305`)，本模块无一处自读系统动画开关。可直接作全仓「页面层不写动画参数」的样板引用。
- **B7 登录入口文案与组件默认值一致**：手工拼接处（`AffairsScreens.kt:279,444`）文案同为「去登录」，与 `GoLoginButton.kt:18` 默认值一致，故 C12 仅属代码收口问题、无用户可见差异。
- **B8 语气基线**：全模块无第二人称「您」（全仓 `ui/` 亦 0 处）、无中英混排、无省略号；加载标签两处同为「X 加载中」(`EvaluationScreen.kt:279,383`)，与 `TimetableScreen.kt:940`「课表加载中」、`DetailScreens.kt:414`「考试安排加载中」同式；未绑定/失效双通道（空态「去登录」+错误态 `GoLoginButton`)在学籍、通知、选课三页完整（`AffairsScreens.kt:279-281`、:480；`CourseSelectScreen.kt:174,189`)。
- **B9 长文排版基线（NoticeBody）**：`NoticeBody.kt` 零硬编码 UI 文案（全部渲染服务端 spans)，段落用长文阅读档 `readingStyle()`（`NoticeBody.kt:65,99,106,130`），其定位即「通知、协议等连续段落」（`PrismTokens.kt:145-147`)；标题用 `semantics { heading() }`（:59-61）分级、无障碍友好；枚举与引用行保留悬挂缩进与链接可达性（:85-95）。通知详情正文空兜底「暂未获取到通知正文」(`AffairsScreens.kt:688`) 与卡片内居中呈现，口径见 C8。
- **B10 硬编码字符串是全仓现状、本模块不另类**：全仓 kt 文件 `stringResource`/`R.string` 搜索 0 命中，`res/values/strings.xml` 仅含应用名与桌面小部件文案——四文件文案硬编码于界面层与仓库惯例一致，不单列问题（重复字面量漂移风险另见 C13）。

## 5. 存疑待汇总核对（跨页疑问）

1. **整页加载两派之争（M1 根源）**：仓库内「骨架屏」（`StateContent` 系：成绩/学籍/通知/选课/作业）与「转圈块」（`PrismLoadingBlock`：课表 `TimetableScreen.kt:940`、考试 `DetailScreens.kt:414`、评教本页）并存。汇总时需定调何种页面层级用哪派；若定调骨架派，评教页需改造（M1/M2），若定调按「有无现成形状」分工，需在基线文档写明判据。
2. **结果反馈通道两派之争（M4 根源）**：轻提示（`PrismMessenger` 定位 :57）与结果模态弹窗（洗浴/解绑/评教）并存。需汇总定调：成功类走轻提示、仅「结果未确认/需抉择」走弹窗是否成立；评教页「提交结果未确认」三分支的弹窗是否保留。
3. **必答后缀在只读模式仍显示**：题目类型标签「单选题 · 必答」等四处（`EvaluationScreen.kt:513`、:541、:547、:576）在查看已评问卷（不可编辑，:396、:410）时照样渲染。需与作业页只读作答卡（`HomeworkScreen.kt` 题目卡）对照后定调：只读时应隐藏「· 必答」还是保留题型说明。因缺全仓只读题型标签的明确主流写法，本报告未列入问题表。
4. **选项行无按压缩放是否可接受**：评教选项行与选课课程行用裸 `selectable`（`EvaluationScreen.kt:520,556`、`CourseSelectScreen.kt:220`），只有全局指示 ink/ripple，无 `prismPressScale` 的 0.985 缩放（`PrismComponents.kt:260`）；全仓同式行（`SettingsScreen.kt:324`)亦如此。汇总时确认是否接受「可点行有缩放、单选行只有指示」的分工，或要求单选行统一走 `PrismRow` 点击通道。
5. **筛选/搜索列表即时换内容**：通知与选课页过滤后列表整树替换无动画（`AffairsScreens.kt:486-529`、`CourseSelectScreen.kt:203-213`)，与 `StateContent` 对 Ready→Ready 数据变化同样不动画（`ScreenScaffold.kt:190` contentKey 只看类）一致。跨页确认：是否要求列表增删走 `animateItem`/淡入，全仓目前无此基线。
6. **空值兜底「—」vs 文字**：学籍卡内学号/院系/专业缺值显「—」(`AffairsScreens.kt:300-302`)，身份证缺值却显「未提供」(:304），且学籍状态行（:303）无兜底直透传服务端空串。`GradesScreen` 系缺值多用「—」（`DetailScreens.kt:335`)。汇总时定调缺值兜底用符号还是短语，避免一卡两式。
7. **计数无千分位**：通知/课程计数直接输出原始整数（`AffairsScreens.kt:524`、`CourseSelectScreen.kt:198`、`EvaluationScreen.kt:308`)，全仓无千分位格式习惯；通知量级若上千需汇总定调是否引入格式化，暂不列问题。
8. **「当前不可修改评价。」(EvaluationScreen.kt:411) 与校验层「该问卷当前不可提交」(EvaluationContract.kt:135) 及「暂时无法提交，返回评教列表核对课程状态」(:170)**：三句同指不可提交，因分属只读提示、表单校验、提交前置检查三通道，未列问题；汇总时确认是否需统一动词（修改/提交）口径。

## 6. 自查记录（行号回读抽查）

撰写后回读源码逐条核对（每条均与本报告引用一致）：

1. `AffairsScreens.kt:205`「已显示上次的学籍信息」、:389「已保留上次的内容」、:396「已显示上次的内容」——C5 属实。
2. `AffairsScreens.kt:415` `reportFailure(e.userFacingMessage())` 无前缀——C6 属实；同文件 :237 前缀式对照属实。
3. `EvaluationScreen.kt:118` 未绑定仅写错误串、:281-285 错误态仅「重新加载」无登录动作——C3 属实。
4. `EvaluationScreen.kt:283`「重新加载」、:303 横幅「重试」、:294/:424「刷新评教列表」、:389「重新加载问卷」四标签并存——C2 属实。
5. `EvaluationScreen.kt:198`「教务未接受本次评价」无句号 vs :186「评价已提交。」带句号——C7 属实；:588 带句号版与 `EvaluationContract.kt:156` 无句号版同句双写属实。
6. `CourseSelectScreen.kt:128` `.ifBlank { "课程 $i" }` 0 起始兜底——C9 属实。
7. `EvaluationScreen.kt:279`、:383 两处 `PrismLoadingBlock`，及四文件动画令牌搜索 0 命中——M1、B6 属实。
