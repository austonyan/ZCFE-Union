---
title: 00 完整审计报告 — UI 文案与动效统一性（10 模块汇总）
date: 2026-12-10
status: 已完成
tags:
  - 审计
---

# 00 完整审计报告 — UI 文案与动效统一性（10 模块汇总）

> 汇总对象：`docs/audit/ui-audit/01-today.md` ～ `10-prism-baseline.md` 共 10 份分报告。
> 唯一可写文件为本文件；本汇总不改任何代码。分报告行号引用以当前 `master` 工作区源码回读为准（见第 8 节复核记录）。
> 计数纪律：总数以分报告问题条目逐条计数为准；第 2 节系统性问题为主题合并，同一条目可交叉出现在两个系统下，但**不重复计入**第 1 节总数。每条系统问题均注明由哪些分报告条目合并而来。

## 1. 审计范围与计数口径

- 模块划分按分报告：01 今日页、02 课表与空教室、03 成绩与学业、04 学习事务、05 生活与电费、06 淋浴、07 作业、08 我的与设置、09 引导登录与锁屏、10 设计系统基线。
- 04 报告按「类」计数（文案 15 类约 55 处、动效 4 类 5 处），其余 9 份按「条」计数。本报告条目总数 = 15+4 与其余各报告条数之和，处数另行标注，不与条数混算。
- 全部条目逐条数严重度（方法见第 8 节）：**高 15、中 87、低 127，合计 229 条**。02 报告正文自述「中 7、低 16」与逐条计数（中 11、低 12）不符，本报告以逐条计数为准，并记为一处汇总更正（见第 8 节）。

---

## 2. 执行摘要

### 2.1 按模块计数表

| 模块 | 分报告 | 文案 | 动效 | 条目合计 | 高 | 中 | 低 | 处数口径备注 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 01 今日页 | 01-today.md | 14 | 6 | 20 | 3 | 10 | 7 | 文案约 40 处出现 |
| 02 课表与空教室 | 02-study-timetable.md | 16 | 7 | 23 | 0 | 11 | 12 | 按条；自述严重度分布有误，见 §8 |
| 03 成绩与学业 | 03-study-grades.md | 16 | 7 | 23 | 2 | 12 | 9 | 文案约 45 处、动效约 15 处 |
| 04 学习事务 | 04-study-affairs.md | 15 类 | 4 类 | 19 | 1 | 4 | 14 | **按类计数**：约 55 处 + 5 处 |
| 05 生活与电费 | 05-life-electric.md | 19 | 8 | 27 | 1 | 11 | 15 | 按条 |
| 06 淋浴 | 06-shower.md | 15 | 7 | 22 | 0 | 6 | 16 | 按条 |
| 07 作业 | 07-homework.md | 11 | 10 | 21 | 0 | 5 | 16 | 按条 |
| 08 我的与设置 | 08-me-settings.md | 17 | 8 | 25 | 4 | 10 | 11 | 按条 |
| 09 引导登录与锁屏 | 09-onboarding-lock.md | 17 | 8 | 25 | 2 | 12 | 11 | 按条 |
| 10 设计系统基线 | 10-prism-baseline.md | 11 | 13 | 24 | 2 | 6 | 16 | 按条 |
| **合计** | 10 份 | **151**（含 04 的 15 类） | **78**（含 04 的 4 类） | **229** | **15** | **87** | **127** | 04 处数约 60 处单列 |

### 2.2 全仓严重度汇总

| 严重度 | 条数 | 占比 | 说明 |
| --- | --- | --- | --- |
| 高 | 15 | 6.6% | 全部已回读源码核实行号（第 7 节），全部进入 P0 |
| 中 | 87 | 38.0% | 明显不一致、用户可感知的别扭与绕路 |
| 低 | 127 | 55.4% | 体例、维护性与边角一致性问题 |
| 合计 | 229 | 100% | 151 文案条目 + 78 动效条目（04 按类折算为 19 条） |

模块分布特征：高问题集中在 08（4 条，破坏性确认与状态文案）、01（3 条）和 09/10/03（各 2 条）；02、06、07 三个模块无高问题，但中问题不少（02 有 11 条），属「骨架健康、细节漂移」型。

### 2.3 最严重的 10 条问题榜

排名口径：功能阻断与误标优先于观感不一致；同为高的问题内按用户可感知强度排序。榜外另有 5 条高问题（01-T01、03-T1、08-C03、08-C07、10-M2），在 P0 清单中同列，不因未上榜而降级。

| 名次 | 条目 | 问题一句话 | 为何严重 |
| --- | --- | --- | --- |
| 1 | 04-C3 | 评教页未绑定时整页只有「重新加载」，重试必然再失败（死循环） | 功能性阻断：未登录用户在该页无任何出路，与同模块其余三页的登录入口形成断裂 |
| 2 | 09-M1 | 电费绑定选择器选中即清 `pickLevel`，跳过共享退场动画，与本文件注释宣称相矛盾 | 核心绑定流程的面板会瞬间消失且 `pickerVisible` 残留 true，行为与设计意图直接冲突 |
| 3 | 05-A01 | 生活页刷新三分支「haptics + messenger」双响 | 明文基线禁止、今日页已有正确写法作对照，属可当场删除的确定性双响 |
| 4 | 09-M5 | 引导两登录页手工结果触觉 8 处、电费绑定与锁屏全程无触觉、发码失败无而登录失败有 | 同一流程内触觉覆盖不一致，用户无法从震动判断成败；且与唯一出口基线冲突 |
| 5 | 03-M1 | 教务首页首帧以 `week=1` 冒充真实周次（先闪「第 1 周」） | 把未算出的默认值渲染成像真实数据的样子，属误标而非单纯缺动画 |
| 6 | 01-M04 | 今日页电费/洗浴加载中伪装成空态文案（「查看余额与用量」）且仍可点击 | 加载、空态、未绑定三态不可区分，与生活页同格的正确写法（禁点+「正在读取…」）形成同屏对照 |
| 7 | 01-T03 | 今日页把「未选区域」断言为「洗浴未绑定」，且教务/电费/学习通未绑定动词混用 | 对用户账号状态作出错误断言，可能误导用户走错登录路径 |
| 8 | 08-C01 | 破坏性对话框单退与全退确认钮同为单字「退出」，标题问号有无不一 | 不可撤销操作的关键确认钮信息量不足，误触全退与单退无法靠按钮文字分辨 |
| 9 | 08-C02 | 电费入口叫「绑定/重新绑定」、退出却叫「退出电费账号」，与房间级「解绑」动词体系错位 | 同一平台一进一出两套动词，用户容易把账号解绑与房间解绑混为一谈 |
| 10 | 10-M1 | `PrismSpec` 导航转场绕令牌自写 210/240 等魔数，与时长令牌体系双轨 | 改令牌不生效、页面已外泄抄数（`FreeClassroomsScreen.kt:363-364`），属会持续繁殖的系统性双轨 |

---

## 3. 跨页不一致总表（核心）

> 本节按系统性问题合并分报告条目。每条给出全部主要出现位置、涉及模块、严重度（取所合并条目的最高值）与统一建议（定版细则见第 4 节）。条目可交叉出现于两个系统时，只在最贴合的系统下列全位置，另一系统以条目编号交叉引用。

| 编号 | 系统性问题 | 出现位置（文件:行号） | 涉及模块与来源条目 | 严重度 | 统一建议 |
| --- | --- | --- | --- | --- | --- |
| S01 | **结果触觉双响 / 绕 PrismMessenger 唯一出口**（线索 a）。全仓 `haptics.success/warning/error` 页面直调共 **24 处**：双响 11 处、单触无文案 12 处、Info 特殊 1 处；宿主 `PrismMessenger.kt:113-115` 的 3 处为唯一合法播放点，另有 2 处注释文本命中 grep，总 grep 命中 29 行。`messenger.feedback()` 全仓 **0 个调用点**（仅定义 `PrismMessenger.kt:91-93`） | 双响 11：`life/LifeScreen.kt:183,187,191`；`life/ShowerScreens.kt:449,539,598`；`life/ShowerDeviceScreens.kt:267`；`life/ShowerSessionScreens.kt:130-131,160-161,192-193`（messenger 在前、haptics 在后）；`homework/HomeworkLoginScreen.kt:144`。单触无文案 12：`life/ShowerScreens.kt:742`、`life/ShowerDeviceScreens.kt:234`（跳转前触觉）；`homework/HomeworkLoginScreen.kt:150,155`、`onboarding/LoginAcademicScreen.kt:163,168,179,190,195`、`onboarding/LoginShowerScreen.kt:170,175,178`（内嵌错误条/跳转，靠手工补触觉）。Info 特殊 1：`me/CredentialScreens.kt:160-161`（`haptics.success()` + `messenger.info`，宿主 Info 不播声，物理上单响但绕出口） | 05-A01（高）、06-M01（中）、07-M2（中）、09-M5（高）、08-M05（低）、10 报告 §5-1；02-D07 与 03 §4-3 为无双响的正面对照 | 高 | 双响 11 处删页面侧 haptics，只发 messenger；单触 12 处改 `messenger.feedback(Success/Error)`（注意默认 Info 为空操作，必须显式传 tone）；Info 特殊处改 `messenger.success` 并删直调。见 §4.2 |
| S02 | **钱包归属重叠去重**（线索 b）。`ElectricScreens.kt:118-376` 的 `WalletScreen`（118 行起）与 `ShowerOrdersScreen`（237 行起）实为洗浴钱包/订单，与 06 模块的 Shower 系列同域；05 报告已审、06 报告的 6 个文件不含此文件 | 钱包侧证据：`ElectricScreens.kt:185,188-189,218,328` 的 `¥` 写法（05-C01）；`ElectricScreens.kt:141` 钱包加载失败、`264` 消费记录加载失败（05-C06）；充值弹窗 `151-159` 与电费侧 `541-549` 整段重复（05-C18）；钱包无刷新入口（05-A02）、钱包状态硬切 `171`（05-A03）、骨架 `172,298`（05 §5）。06 报告 T08 反向引用 `ElectricScreens.kt:218` 为主流式样 | 05-C01/C06/C18/A02/A03；06-T08 交叉引用 | 中 | **定归属为 06（洗浴域）**，整改责任随 06；计数留在 05 以保持总数可对账，后续审计口径统一按文件内容归域、不按文件名归域。不要求为此拆文件 |
| S03 | **加载反馈多形态**（线索 c）：整页骨架、整页转圈块、纯文本、伪装加载、无反馈、按钮转圈、行内小转圈七形并存 | 整页骨架：经 `StateContent` 的成绩/学籍/通知/选课/作业页、`today/TodayScreen.kt:621`、`life/ElectricScreens.kt:172,298,675,1084`、`life/ShowerScreens.kt:1014`、空教室自绘 `life/ClassroomComponents.kt:576-615`。整页转圈块：`study/EvaluationScreen.kt:279,383`、`study/DetailScreens.kt:414`、`study/TimetableScreen.kt:940`（不可达分支，见 02-D03）、`me/LicensesScreen.kt:58`。纯文本：`study/TimetableScreen.kt:844`、`study/TimetableSettingsScreen.kt:146`、`today/TodayScreen.kt:1474,1544`、`onboarding/BindElectricScreen.kt:642,655,668,681`。伪装加载：`today/TodayScreen.kt:1282-1306`（「查看余额与用量」+ 可点击）、`study/AcademicsScreen.kt:89,168`（`week=1` 冒充）。无反馈：`study/TimetableSettingsScreen.kt:94,181-185`（重试无指示）、`UnionApp.kt:725`（详情 Loading 空白页，10-M4）、`homework/HomeworkScreen.kt:145` 静态同步文案（07-M5）。卡内两形：`life/ShowerComponents.kt:258-260`（转圈+文字）vs `life/ShowerSessionScreens.kt:287`（纯文字） | 01-M04（高）、02-D03/D04（中）、03-M1（高）、04-M1（中）、05-C19/A02（低/中）、06-M04（低）、07-M4/M5（低/中）、09-M4（中）、10-M4（中） | 高 | 按 §4.2 选型表定版：有形状→骨架、无形状整页→`PrismLoadingBlock`、行内→小转圈、纯文本仅限行级占位；伪装加载与空白页禁止。含高子项 01-M04、03-M1 |
| S04 | **刷新失败横幅绕 UiFailureBanner**（线索 d）。统一组件 `ui/common/ScreenScaffold.kt:149-169`（标题模板在 `:122`）全仓仅 1 个调用点 `homework/HomeworkScreen.kt:700`，其余保留内容型失败各自手搓横幅或内联小字，标题至少 5 种句式、tone 与鉴权动作各异 | 手搓横幅：`study/GradesScreen.kt:393`「刷新失败，显示上次成绩」+ Warning + 钮「登录」（鉴权时标题不变）；`study/DetailScreens.kt:436`「刷新失败，显示的是上次结果」；`study/EvaluationScreen.kt:300`「刷新失败，显示上次列表」；`life/ElectricScreens.kt:1102`「刷新失败，仍显示上次结果」及同页内联小字 `753`「本次刷新失败，仍显示…的数据」双通道；`today/TodayScreen.kt:610-611`「课表更新失败」、`741`「更新失败」等同页六式（01-T01）；`life/ShowerDeviceScreens.kt:117,122,160` 设备刷新失败三版本（06-T13）。双通道叠加：成绩页横幅与 Toast 同句重复 `GradesScreen.kt:268,270,272`（03-T2） | 01-T01（高）、03-T1（高）/T2（中）、05-C07（中）、04-C5（低）、06-T13（低）、10 报告 §5-4 | 高 | 保留内容型失败一律走 `UiFailure`+`UiFailureBanner`，标题模板「刷新失败，显示上次内容」/「登录已失效，显示上次内容」，对象名只进正文；横幅与 Toast 二选一单通道（见 §4.1 模板） |
| S05 | **破坏性确认框规范**（线索 e）。全仓 `destructive=true` 共 8 个对话框，标题问号、确认钮全称/单字、标题与确认是否同词三轴各异，与 10 报告 §4 的「危险确认四件套」基线（`DiscardInputGuard.kt:25-31`）对照后，凭证中心一组最离群 | `me/CredentialScreens.kt:117,121`「退出全部账号？」/「退出」；`me/CredentialScreens.kt:145,147`「退出${label}账号？」/「退出」；`me/PrivacyScreen.kt:100,103`「清除缓存」/「清除缓存」（无问号、钮全称）；`me/PrivacyScreen.kt:119,122`「清除全部数据」/「清除全部」（钮缺「数据」）。对照组：`life/ElectricScreens.kt:499-501`「解绑房间」/「解绑」；`life/ShowerScreens.kt:773-775`「取消排队」/「取消排队」；`life/ShowerSessionScreens.kt:180-182`「结束洗浴」/「结束洗浴」；`ui/common/DiscardInputGuard.kt:26-28`「放弃填写？」/「放弃填写」；非破坏组 `onboarding/BindElectricScreen.kt:447-449`「绑定本人房间？」/「确认绑定」、`study/EvaluationScreen.kt:164-166`「提交前确认」/「确认提交」 | 08-C01（高）、04-C15（低）、10 报告 §4-1/§4-2 基线、06 报告 §4-4 正例 | 高 | 定版见 §4.1：破坏性标题一律无问号的「动作+对象」，确认钮一律写全「动作+对象」（单退/全退不得同剩单字），正文后果句以「。」收尾。8 个对话框中 5 个标题本无问号，按多数派定版 |
| S06 | **登录失效动作双标签**（线索 f）。同一「会话失效后去凭证中心」目的地有「去登录」「重新登录」「登录」三种钮名，另有学习通独立体系的「重新登录学习通」例外 | `ui/common/GoLoginButton.kt:18` 默认「去登录」；`ui/common/ScreenScaffold.kt:163` 横幅鉴权钮「重新登录」；同文件鉴权 hint `:209` 第三说「登录入口：「我的 → 凭证中心」」；`study/GradesScreen.kt:397` 横幅钮「登录」（第三种，且与其页 `GoLoginButton` 的「去登录」`383` 同屏并存）；`homework/HomeworkScreen.kt:239`「重新登录学习通」（例外）、`:296`「绑定学习通账号」；凭证中心已绑定行 `me/CredentialScreens.kt:228,241,254`「重新登录」/「登录」为另一语境（已绑定重登），不属本问题；手拼同值：`study/AffairsScreens.kt:279,444` 的 `PrismButton{Text("去登录")}`（04-C12） | 10-C1（中）、03-T4（中）、07-V5/Q8（低）、04-C12（低） | 中 | 定版见 §4.1：未绑定与失效同用「去登录」（横幅鉴权动作改走同一常量），「重新登录」只保留凭证中心已绑定行与学习通失效例外；「登录」单字钮退出横幅 |
| S07 | **未绑定引导话术多式**（线索 g）。路径式、标题式、Toast「才能」式、StateContent hint 式、生活域对象式五套并存；其中两处已造成实质伤害（死循环保护缺失、误断言未绑定） | 路径式「到「我的 → 凭证中心」登录教务」：`study/GradesScreen.kt:189`、`study/TimetableScreen.kt:771`、`life/FreeClassroomsScreen.kt:478-479`、`study/DetailScreens.kt:418`、`study/EvaluationScreen.kt:118`。标题式「登录教务后查看X」：`study/AffairsScreens.kt:223,370`、`study/CourseSelectScreen.kt:115`、`study/TimetableScreen.kt:723` 常量。Toast 才能式：`study/AffairsScreens.kt:224,371`、`study/TimetableScreen.kt:530`、`study/GradesScreen.kt:265`、`study/AcademicsScreen.kt:128`（无宾语）。今日页对象式：`today/TodayScreen.kt:600-603,739,1316-1317,1543`（洗浴由 `263-265` 的 `orgArea` 空触发却称未绑定）。生活域对象式：`life/LifeScreen.kt:267-269`「未绑定房间」、`:339-341`「未连接账号或未选区域」。空态无入口：`life/ShowerScreens.kt:163` 错误态只有重试（06-T14）。完成页四行各异：`onboarding/BindDoneScreen.kt:203,208,213,218`（09-W5）。全未绑定一结果两说：`me/MeScreens.kt:126` vs `me/CredentialScreens.kt:295`（08-C04） | 01-T03（高）、04-C3（高）/C4（低）、03-T4（中）、05-C12（低）、06-T14（低）、09-W5（中）、08-C04（中） | 高 | 定版三件套+生活域对象区分，见 §4.1；错误态必须带 `GoLoginButton` 动作，禁止「重试」作为唯一出路（04-C3 的直接修正） |
| S08 | **动效魔数双轨**（线索 h）。`PrismSpec` 的语义转场自写 210/240 等数字、SnapSheet 双弹簧、基线组件散点魔数与页面外泄抄数并存；令牌在 `:40-46` 只有 90/140/180/220/300/500/1500 七档 | 基线定义：`ui/prism/PrismMotion.kt:99,102` `tween(210)`×2、`:105,108` `tween(90)`×2（非已有 `Instant`）、`:114,117,118,123,124,127` `tween(240)`×6、`:113,126` 裸 `spring(1f,420f)`、`sheetIn:130` 420、`:133-138` press/entrance 弹簧。双弹簧：`ui/prism/PrismSnapSheet.kt:77` `SnapSpring` 333 vs 进场 `138` 用 `sheetIn` 420，吸附 `189-193` 用 333；`sheetIn` 又被 `ui/prism/PrismGpaRuler.kt:86` 借用。页面外泄：`life/FreeClassroomsScreen.kt:363-364` 原样抄 `210/90`（缓动却与 tab 规格不一致）。散点：`ui/prism/PrismAnimatedText.kt:46-47` 160、`ui/prism/PrismRefreshButton.kt:43` 900、`ui/prism/PrismMessenger.kt:146` 停留 5000/3200、`ui/prism/PrismComponents.kt:1110` 关闭等待 `Quick+20`、`ui/prism/PrismControls.kt:405-406` 错峰 50（注释两处写 60）、`ui/prism/PrismSkeleton.kt:61` 裸 `tween`。页面侧：`me/AboutScreen.kt:168` 3200 线性无限、`life/ElectricBarChart.kt:215` 延迟 `index*30` 上限 180 | 10-M1（高）、10-M2（高）、10-M3（中）、02-D01（中）、08-M01（中）、05-A05（低） | 高 | 数值全保留、只收编命名：新增语义常量并全量引用（清单见 §4.2），SnapSheet 只留一套弹簧；禁止页面层裸毫秒数字面量 |
| S09 | 刷新双指示与下拉覆盖不一。注释承诺「只产生一种进度反馈」（`ui/prism/PrismScreenState.kt:72`），实现同时给下拉默认指示器与顶栏旋转图标；下拉入口本身三套并存、无下拉的列表页成串 | 直用原生 `PullToRefreshBox`：`today/TodayScreen.kt:542`、`life/LifeScreen.kt:201`（均与顶栏按钮同屏双转）。用统一容器 `PrismRefreshContainer` 的仅 3 处：`study/TimetableScreen.kt:562`、`study/AcademicsScreen.kt:152`、`study/AffairsScreens.kt:106`。只有顶栏按钮无下拉：`life/FreeClassroomsScreen.kt:294-299`、`homework/HomeworkScreen.kt:199-203`、`life/ShowerScreens.kt:808-813` 与 `ShowerDeviceScreens.kt:316-321`、`life/ElectricScreens.kt:609`（电费页）及用量/钱包/消费记录连顶栏入口都没有（05-A02）。顶栏刷新钮读屏名按状态改写违反组件契约：`life/FreeClassroomsScreen.kt:296`（组件 `PrismRefreshButton.kt:26-27` 明文禁止） | 10-M5（中）、01 报告 §5-1、02-Q01/V15（中）、03 报告 §5-3、05-A02（中）、06-M05（低）、07-Q5 | 中 | 统一收口到 `PrismRefreshContainer` 并删除其一进度（下拉时顶栏钮改静态或反之，见存疑 Q07）；可滚动列表页补下拉；刷新钮传稳定标签 |
| S10 | 状态切换与展开动画参差：同类「状态整棵替换/条件区插拔/展开收起」有的走令牌淡变、有的硬切，高度动画与箭头节奏脱步 | 硬切：`study/EvaluationScreen.kt:276-351,352-430` 列表↔问卷（04-M2）、`study/TimetableScreen.kt:420-422,489-522` 跨周跳转（02-D06）、`life/ShowerScreens.kt:789-800` 与 `ShowerDeviceScreens.kt:295-306` 锁定全屏替换（06-M06）、`onboarding/LoginShowerScreen.kt:236-300` 模式硬换（09-M3）、`ui/lock/LockGate.kt:258-272` 锁定跳切（09-M6）。展开脱步：`homework/HomeworkScreen.kt:482,891` 与 `study/GradesScreen.kt:632` 瞬时 `.rotate` 配 180ms 高度动画（07-M1、03-M2）。缺高度动画：`today/TodayScreen.kt:1412,1440-1453` 待办展开、`life/ShowerScreens.kt:822-829` 首页插拔、`life/ElectricBarChart.kt:257` 数据表（05-A04）。列表入场覆盖不全：今日页四项横幅/骨架无 `animateItem`（01-M01）、生活模块零 `animateItem`（05-A07） | 04-M2/M3、02-D06、06-M02/M03/M06、09-M3/M6、07-M1、03-M2、01-M01/M02、05-A03/A04/A07 | 中 | 统一规格：状态切换 `AnimatedContent` Quick 进/Fast 出，展开 `animateContentSize(Quick)` + 箭头 `animateFloatAsState(springSmooth)` 同步，列表项 `animateItem` 统一封装并覆盖横幅/骨架项（细则 §4.2） |
| S11 | 展开/收起动词三派：对称派、计数派、单向派并存，且「查看全部」在展开与导航两义间混用 | 对称派：`life/ElectricScreens.kt:1195`「展开全部/收起」。计数派：`homework/HomeworkScreen.kt:837`「查看全部通知（还有 N 条）」且展开后入口消失、永不收起（07-M10）。混用派：`today/TodayScreen.kt:1466`「查看全部/收起」、`:1422` 标题计数口径与脚注不一致（01-T07）。不对称派：`life/ElectricBarChart.kt:255`「数据表/收起数据表」（展开侧缺动词，05-C15）。导航义：`life/ElectricScreens.kt:206`「查看全部」跳全量页 | 01-T07（中）、05-C15（低）、07-M10（低）、02 报告 §5-6 | 中 | 定版：页内展开统一「展开全部/收起」；跳全量页才用「查看全部」；按钮可带计数「查看全部（还有 N 项）」时删左侧重复计数句；展开必须可收起（细则 §4.1） |
| S12 | 失败前缀与错误尾词：主流「〈对象〉加载失败：原因」之外，获取失败、无前缀直拼、丢原因、原始异常直出四种分叉；尾词「请稍后重试」一族五式 | 无前缀：`study/AffairsScreens.kt:415`（04-C6）。异前缀：`life/ElectricScreens.kt:491`「电量加载失败」、`:1019`「用量获取失败」（05-C06）。丢原因：`life/LifeScreen.kt:89,126`「账号状态读取失败」无原因。直出原始异常：`me/AboutScreen.kt:249,258` 的 `e.message`（08-C07，高）。尾词五式：`me/AccountHealth.kt:46` / `me/CredentialScreens.kt:467`「，稍后重试」、`me/AboutScreen.kt:249,258` 兜底「请稍后重试」、`me/PrivacyScreen.kt:172` 裸「，重试」、`me/AboutScreen.kt:200`「可重试」、`me/HelpScreen.kt:96` 条件后重试（08-C06）。断网断言：`today/TodayScreen.kt:611` 原因未知时断言「检查网络」（01-T05） | 04-C6（低）、05-C06（中）、08-C06（中）/C07（高）、09-W1（中）、01-T05（中）、07-V10（低） | 高 | 失败句定版「〈对象〉加载失败：〈userFacingMessage 或请稍后重试〉」，错误尾词统一「请稍后重试」，禁止 `e.message` 直出（须走 `userFacingMessage()`），原因未知不得断言网络（细则 §4.1） |
| S13 | 空态与缺值占位三轨：「暂无X」与「还没有X」两式；行级占位「—」与「未提供」同文件混用；错误、空态、小字三种呈现轨 | 标题两式：`study/AffairsScreens.kt:278,477`「还没有X」vs `study/CourseSelectScreen.kt:187`、`study/EvaluationScreen.kt:288`「暂无X」（04-C10）；默认值为「暂无数据」`ui/prism/PrismScreenState.kt:51`。占位混用：`study/DetailScreens.kt:152,163,168,173`「未提供」组 vs 同文件 `:335,342,343,573` 与 `study/GradesScreen.kt:760` 的「—」，且 `study/AffairsScreens.kt:300-304` 相邻行混用（03-T6）。呈现三轨：`life/ShowerScreens.kt:257,352` 入错误轨、`:379` 失败走空态无重试、位置面板纯小字两处（06-T03）。电费空态四版「暂无…数据」（05-C11）。死文案：`homework/HomeworkScreen.kt:140,391` 永不渲染（07-V6） | 03-T6（中）、04-C10（低）、06-T03（中）、05-C11（低）、02-V09（中）、07-V6（低）、08-C17（低） | 中 | 定版：空态标题统一「暂无〈对象〉」；行级缺值统一「—」（「未提供」只许在数据层默认与身份证行级例外、须成文）；空→`NullStatus`、败→`PrismErrorState` 带重试（细则 §4.1/§3.2） |
| S14 | **术语多名总表**：同一概念多套叫法遍布各模块（逐组定版见 §4.1，这里只登记系统性范围） | 课表/课程表：`study/TimetableScreen.kt:575` 孤例（02-V01）。教学评价/评教/评价：`study/EvaluationScreen.kt` 内 15 行「评教」+ 标题「教学评价」+ 动作「评价」（04-C1）。已截止/已过期：`homework/HomeworkScreen.kt:421,536,550` 同屏三名（07-V1）；预约已超时/已过期：`life/ShowerReservationScreen.kt:93` 孤例（06-T09）。设备状态四词：`life/ShowerComponents.kt:359-362`「预约/洗浴」vs `life/ShowerDeviceScreens.kt:350-352`「已预约/使用中/故障/维护」（06-T01）。挂科/不及格：`study/GradesScreen.kt:862` vs `domain/GradeScale.kt:11`（03-T9）。剩余电量链：余额/电量/剩余电量/电费四名轮换（05-C08）。学籍档案/学籍信息（04-C11）、座位/座位号（03-T14）、教学楼/楼栋/栋楼/楼号（02-V08）、我的课/我有课（02-V07）、考试安排入口与页题（03-T10）、开放源代码/开源许可（08-C13）、隐私与数据/隐私与安全（08-C14）、App/应用（08-C15、10-C7） | 02-V01/V07/V08、03-T9/T10/T14、04-C1/C11、05-C08、06-T01/T09、07-V1、08-C13/C14/C15、10-C7/C8 | 中 | 每组定版词见 §4.1 术语表；本行不另计严重度，定版后按组替换 |
| S15 | 金额/度数/计数与时间格式：`¥` 空格与小数、单价三写法、度数精度、图表后缀、量词选择、时间段分隔符六处分叉 | `¥`：钱包侧 `life/ElectricScreens.kt:185,188,218,328` 带空格用原串 vs 电费侧 `life/LifeScreen.kt:303`、`life/ElectricScreens.kt:715` 不空格走 `formatMoney`（05-C01）；单价 `life/LifeScreen.kt:304`「元/度」原串 vs 电费页 `¥x.xx/度`（05-C02）；度数原串直拼 vs `formatKwh`（05-C03）；图表 `life/ElectricBarChart.kt:135,142,281` 数字直贴「元」（05-C04）。量词：作业「项」vs 教务页「条」（07-Q1、03-T7）。时间段：`至`（`study/TimetableScreen.kt:1219`）、无空格 `–`（`ui/common/TimetableSchedulePicker.kt:109`、`life/FreeClassroomsScreen.kt:531`）、空格 `–`（`study/TimetableSettingsScreen.kt:245`）、` - `（`today/TodayScreen.kt:890,1088`）、widget 连字符 `widget/WidgetSnapshot.kt:154`（01-T09、02-V02、10-C4）。学分小数：`study/GradesScreen.kt:831`「12.0」vs `formatCredits` 去尾零（03-T8） | 05-C01～C04（中）、01-T08/T09、02-V02（中）/V03、03-T8、07-V3（中）、10-C4/C5 | 中 | 定版细则 §4.1：`¥` 后不空格、金额走 `formatMoney`（不可解析才保留原串去空格）；可见时间段统一无空格 `–`、读屏保留「至」；枚举用「、」 |
| S16 | 标点体例：句末句号按通道分层未成文、省略号与有无动画指示未绑定（本汇总裁定见 §4.1，并修正 06-T07 的单点定性） | 句号：长句带点组（`study/EvaluationScreen.kt:186,190,196,203,206`）内混无点句 `:198`（04-C7）；同句两点（`study/EvaluationScreen.kt:588` vs `data/repo/EvaluationContract.kt:156`）；横幅组 `life/ShowerDeviceScreens.kt:361,370` 带点 vs 全仓横幅主流不带（06-T07）；锁屏槽位随 hint 来源翻转（09-W16）；单句 toast 离群带点 `me/CredentialScreens.kt:197`（08-C05）。省略号：纯文本组 `onboarding/BindElectricScreen.kt:642` 等带「…」vs 转圈块标签不带（`study/DetailScreens.kt:414`）；同表不对称 `me/AboutScreen.kt:572-573`；今日页 `today/TodayScreen.kt:1474` 带、`:1544` 不带（01-T12） | 01-T12/T13、02-V05/V06、04-C7、06-T06/T07、07-V7、08-C05（中）/C12、09-W16、10-C11 | 中 | 定版：短单句/钮/横幅短语不加句号，多分句含祈使的完整句每句加「。」含末句，对话框正文加句号；省略号绑定动画指示（有转圈/骨架不加、纯文本必加）。06-T07 两处横幅均为含祈使完整句，按定版合规、不再判分叉（汇总裁定） |
| S17 | 字符串重复硬编码与死代码：同文案多处手抄已漂移，死组件携带分叉旧文案；全仓不迁 `strings.xml`（`stringResource` 0 处）的前提下缺收口层 | 重复长句：`study/EvaluationScreen.kt:196,203,206,425,463`（04-C13）；充值弹窗整段两份 `life/ElectricScreens.kt:151-159,541-549`（05-C18）；提醒句两文件双份 `homework/HomeworkScreen.kt:288-289` = `HomeworkLoginScreen.kt:202`（07-V8）；基线默认值字面量复制「重试」四处（10-C3）。死代码：`today/TodayScreen.kt:754-780` `TodayPageHeader` 无调用；`life/ClassroomFilters.kt:82-86` `dateChipLabel` 无调用；`life/ShowerComponents.kt:289-318,431-519,521` `SelectorRow/ReservationCard/align2`；`onboarding/BindElectricScreen.kt:728-755` `BindSheetHint/BindSheetFailure` 未接入（09-M2）；`homework/HomeworkScreen.kt:140,391` 死提示（07-V6）。状态文案三处定义属本类极端形：`me/AccountStatus.kt:70-79`、`me/AccountHealth.kt:41-46`、`me/CredentialScreens.kt:447-469`（08-C03，高，见 P0） | 01-T14、02-V16、04-C13、05-C18、06-T15/M07、07-V6/V8、09-W6/W17/M2、10-C3/C9、08-C03 | 中 | 收口三层（§4.1）：基线常量 `PrismCopy`、文件内 `const`、共享状态映射函数；死代码删除（删前 grep 复核）。本系统严重度取中，08-C03 高子项单列 P0 |
| S18 | 按压/焦点/触觉覆盖不齐与 ripple 口径：组件层有两套反馈矩阵、页面手搓行再缺焦点环，基线文档对 ripple 表述自相矛盾 | 缺焦点环：`study/GradesScreen.kt:479-486,717-723` 手搓行只有缩放无 `prismFocusRing`（03-M3）。缺缩放+触觉：`study/AcademicsScreen.kt:368-374` 四入口原生 `Surface`（03-M4）、`me/SettingsScreen.kt:301-365` 主题瓷砖（08-M04）。基线矩阵分叉：卡片/行有缩放无触觉 `ui/prism/PrismComponents.kt:123-128,262-267`、记录行两者皆无 `ui/prism/PrismRecordTable.kt:194-206`、数值胶囊有触觉无缩放 `ui/prism/PrismControls.kt:194-203`、开关 `indication=null` 无注释 `ui/prism/PrismSwitch.kt:127`（10-M8）。缩放值六档无令牌：0.985/0.96/0.97/0.98/0.94+Dock 自制动画（10-M9）。ripple 文档：`ui/prism/PrismPress.kt:27`「无涟漪」vs `:42` 与 `ui/theme/Theme.kt:94-95`「与 ripple 叠加」（10-M10） | 03-M3/M4（中）、08-M04（中）、10-M8/M9/M10（低）、02-D07（低）、04 报告 §5-4 | 中 | §4.2 按压矩阵定版 + ripple 真机确认后统一文档一句（存疑 Q15）；Dock 改回 `prismPressScale` |
| S19 | 结果反馈通道两派：轻提示（messenger）与结果模态弹窗并存；同类外链/分享失败有的 Toast 有的静默 | 弹窗派：评教成功走弹窗+「关闭」`study/EvaluationScreen.kt:217-226`（04-M4）、解绑失败弹窗 `life/ElectricScreens.kt:536-538`、洗浴结果框三处（06 报告 §4-4）、单钮词「知道了」孤例 `life/ShowerReservationScreen.kt:65`（06-T04）与结果框标题「洗浴操作结果/结束结果」并存（06-T05）。静默派：成绩分享剪贴板无反馈 `study/GradesScreen.kt:343-346,969-985` 对照详情页三分支 Toast `study/DetailScreens.kt:298-313`（03-T3）；作业外链无 `onFailure` `homework/HomeworkScreen.kt:519`（07-M6） | 04-M4（低）、03-T3（中）、07-M6（低）、06-T04/T05（低）、05 报告 §5-3 | 中 | 定版：成功类走 messenger，模态仅留「结果未确认/需抉择」；外链与剪贴板失败必 Toast（细则 §4.1/§3.2） |
| S20 | 骨架双重内边距：`PrismSkeleton.kt:127` 组件自带横向 16dp，调用方容器再叠 16dp，骨架窄一圈、加载→就绪宽度跳变 | 组件侧：`ui/prism/PrismSkeleton.kt:127`。调用方叠加：`homework/HomeworkScreen.kt:225-228`（07-M4，并默认多出指标行）；`today/TodayScreen.kt:552,621`（01 报告 §3 附注）；`life/ElectricScreens.kt:168,172` 同式。正确先例：`ui/common/ScreenScaffold.kt:199-202` 只加顶距、`life/ShowerScreens.kt:1014` 按结构关 `showHero` | 07-M4（低）、01 报告跨页疑问 2、05 报告 §5-6 | 低 | 调用方禁止再叠横向边距，`showHero/showMetricRow/rows` 按真实结构设；组件是否去内边距列存疑 Q22 |
| S21 | 选择器提交模型与弹层形制：单选即时、多选草稿、日期对话框三模型同页并存，全仓唯一 M3 `DatePickerDialog` 与原生菜单混入 Prism 体系 | 三模型：空教室页内教学楼/学期点行即关（`life/ClassroomFilters.kt:401-434`、`study/TimetableSettingsScreen.kt:309-315`）、节次草稿+「应用筛选」（`life/ClassroomFilters.kt:309,362-371`）、日期「确定/取消」（`life/FreeClassroomsScreen.kt:565-585`）（02-D05）。形制：同页选择器走 `PrismSnapSheet` 唯日期走 M3 默认（02-D02）；「更多」菜单原生 `DropdownMenu` vs 同页 `PrismSnapSheet` 切房间并存（05-A08），死代码下拉同理（06-M07）。选中跳退场：`onboarding/BindElectricScreen.kt:514-517`（09-M1，高） | 02-D02/D05（中）、05-A08（低）、06-M07（低）、09-M1（高） | 中 | 三模型保留但成文：单选即时、多选「应用筛选」、日期改「保存」（与滚轮选择器对齐）；日期弹层改 `PrismSnapSheet` 形制；退场走可见性路径 |
| S22 | 骨架/转圈判据外的「状态冒充」：默认值、固定进度、伪装文案三类把未知态渲染成已知态，与 S03 伪装加载同源、单列因改法在数据层 | 假周次：`study/AcademicsScreen.kt:89,168,192`（03-M1 子项）。假进度：`today/TodayScreen.kt:1796-1799` 无作息时固定 20%（01-T11 子项）、`:915` 先「时间未知」又断言「已结束」。伪装文案：`today/TodayScreen.kt:1282-1306`、`homework/HomeworkScreen.kt:145` 静态「正在同步作业…」吞掉仓库分阶段回调（07-M5）。占位注释与实现不符：`study/TimetableScreen.kt:675` 称「轻骨架」实为纯文本 `:830-850`（02-D03 子项） | 03-M1（高）、01-T11（中）、07-M5（中）、02-D03（中） | 高 | 未知态一律显式分支（留空/骨架/「未知」），禁止默认值与固定比例冒充；进度回调须透传到 UI（细则 §4.2） |

> 说明：S09 与 S03 在「刷新时双转」一处重叠、S22 与 S03 在伪装加载一处重叠，均为交叉引用，整改时按节点合并施工，不重复计条数。

---

## 4. 统一规范建议稿（可直接落地）

> 每条规范末尾标注依据（分报告条目）。标注「汇总裁定」者为分报告间口径冲突、本汇总拍板一侧并说明理由，产品确认点集中在第 6 节。

### 4.1 文案规范

#### 4.1.1 术语定版表

| 概念组 | 定版词（推荐） | 退役/禁用形 | 依据 |
| --- | --- | --- | --- |
| Tab 与页面名「课表」 | 课表、课表设置 | 课程表 | 02-V01；`navigation/Routes.kt:39,44` |
| 教学评价指称 | 教学评价（名词）；提交评价（动词短语） | 评教（15 行全改）、裸「评价」作名词 | 04-C1；`navigation/Routes.kt:52` 官方名 |
| 作业逾期状态 | 已截止 | 已过期（作业域）、已过截止时间（读屏另定下 row） | 07-V1；`domain/XxtHomework.kt:152` |
| 作业读屏 | 已截止（与可见徽标同词） | 已过截止时间 | 07-V1/V2 方向 |
| 洗浴预约到期 | 已超时 | 已过期（洗浴域） | 06-T09（域内 4:1） |
| 内容过期 | 内容已过期（仅指内容/详情失效） | —— | 10-C2；`ui/common/ExpiredDetailScreen.kt:25` |
| 设备状态四词 | 空闲 / 使用中 / 已预约 / 故障 | 洗浴、预约（指他人设备时）、故障/维护 | 06-T01；`data/repo/ShowerRepository.kt:789` 注释基准 |
| 我的会话状态 | 洗浴中（只用于本人会话，不作设备状态） | —— | 06-T01；`life/ShowerSessionScreens.kt:351` |
| 电量数值名 | 剩余电量；电费只作页面/入口名 | 电量（作数值名时）、余额（电费域） | 05-C08 |
| 低电量句 | 剩余电量低于 $threshold 度 | 剩余电量偏低（无阈值孤例） | 05-C05；域内 2/3 为阈值式 |
| 未绑定（教务） | 未绑定教务 + 正文「登录教务后查看…」+ 钮「去登录」 | 去绑定 | 01-T03；`ui/common/GoLoginButton.kt:18` |
| 未绑定（电费房间） | 未绑定房间 | 电费未绑定 | 01-T03、05-C12；`life/LifeScreen.kt:267` |
| 洗浴区域未选 | 未选区域 / 未连接账号或未选区域 | 洗浴未绑定（仅账号确未连时可用） | 01-T03；`life/LifeScreen.kt:339-341` 已回读属实 |
| 未绑定（学习通） | 未绑定学习通 | 未绑定（无对象裸用） | 01-T03、07-V5 |
| 学籍页页名与正文 | 学籍档案（全页统一） | 学籍信息 | 04-C11 |
| 成绩不及格档 | 不及格 | 挂科（筛选标签；口语档若产品坚持则行副标题同步改，二选一） | 03-T9；`domain/GradeScale.kt:11` |
| 座位字段 | 座位号（页头三处「座位 X」改「座位号 X」） | 座位（作字段名时） | 03-T14（分报告建议座位号，采纳） |
| 教室建筑 | 教学楼（实体）；N 栋（计数） | 栋楼、重试失败楼栋 | 02-V08 |
| 空闲教室状态图例 | 我的课 | 我有课 | 02-V07 |
| 考试页名 | 考试安排（标题与入口同长名） | 考试（作页题时） | 03-T10 |
| 作业计数量词 | 项（待交作业）；条（通知/同步错误）；门（课程） | 条（作业待交） | 07-Q1、03-T7 |
| 本人宿舍限制句 | 只能绑定本人宿舍 | 仅限本人宿舍、只可绑定本人宿舍 | 09-W11 |
| 开源页名 | 开源许可 | 开放源代码 | 08-C13 |
| 隐私页名 | 隐私与安全 | 隐私与数据 | 08-C14；`navigation/Routes.kt:76` |
| 应用指称 | 应用（本应用） | App（中文句内指代本应用时） | 08-C15、10-C7 |
| 课程/通知空名兜底 | 未命名课程 / 未命名通知 | 课程 $i（0 起） | 04-C9 |
| 跟随学期 | 跟随教务（行名）+ 当前：X（详情）；脚注只留当前学期名 | 同页三说法 | 02-V11 |
| 今日页头与空态 | 今天（页名）；今天没有课 / 今天的课已结束 | 今日课程已结束与今天没有课同屏混用 | 01-T04；`navigation/Routes.kt:36` |
| 平台登录页名 | 登录教务 / 登录洗浴 / 绑定电费（顶栏与页内同名，单一名称） | 登录教务系统、登录大白U帮（作页题时）；品牌名只作来源说明一次 | 09-W4 |
| 电费凭证退出 | 解绑电费账号（标题示例「解绑电费账号」、钮「解绑」、结果「已解绑电费账号」） | 退出电费账号全套 | 08-C02（边界确认见存疑 Q01） |
| 其余平台退出 | 退出全部账号 / 退出X账号（标题）、钮写全称 | 单字「退出」作确认钮 | 08-C01 |
| 房间级解除 | 解绑房间（标题）/ 解绑（钮） | ——（与账号级解绑靠正文区分「保留完美校园的房间绑定」） | 08-C02、`life/ElectricScreens.kt:499-501` 已回读 |

登录动词分档定版（合并 10-C1、07-V5、07-Q8、04-C12）：

- 未绑定空态与拦截 Toast：按钮「去登录」（`GoLoginButton` 默认值），正文用「登录〈平台〉后查看〈对象〉」/「登录〈平台〉后才能〈动作〉」模板；
- 失效横幅：鉴权动作同为「去登录」（改 `ScreenScaffold.kt:163` 与 `GradesScreen.kt:397` 的「重新登录」/「登录」）；
- 例外保留：凭证中心已绑定行的「重新登录」（`me/CredentialScreens.kt:228` 等）、学习通失效的「重新登录学习通」（`homework/HomeworkScreen.kt:239`，独立体系且对象明确）；
- 学习通入口：`homework/HomeworkScreen.kt:296`「绑定学习通账号」与落地页「登录学习通」统一为「登录学习通」，绑定态只由副标题「未绑定学习通」表达（汇总裁定，覆盖 07-V5 的二选一）。[依据：10-C1、07-V5/Q8、03-T4、04-C12]

#### 4.1.2 模板句（失败 / 空态 / 未绑定）

- 刷新结论 Toast 三件套（全仓唯一式）：成功「已刷新」；部分失败「部分数据未更新」；全失败「刷新失败：〈原因或请稍后重试〉」；无数据源「没有可刷新的数据源，先绑定账号」。[依据：01-T01/T05、05-C12、03-T5；现行一致点 `today/TodayScreen.kt:402-405`、`life/LifeScreen.kt:181-192`]
- 对象加载失败：`〈对象〉加载失败：〈原因〉`，原因一律经 `userFacingMessage()` 并兜底「请稍后重试」；泛化兜底不得丢对象名、不得直出 `e.message`。[依据：04-C6、05-C06、08-C07、07-V10]
- 保留内容型失败横幅：走 `UiFailureBanner`，标题「刷新失败，显示上次内容」/「登录已失效，显示上次内容」（Error tone），对象名与时间只进正文（正文可带「· HH:mm 更新」，统一走 `formatUpdatedAt`）；横幅与同义 Toast 不双写。[依据：03-T1/T2、05-C07、10 报告 §5-4]
- 页内小字失败（无横幅位）：`〈对象〉更新失败 · 〈原因〉 · HH:mm 更新`，同页只此一式，禁止「未加载/读取失败/最近成功/同步于/显示上次同步」五式并存。[依据：01-T01/T02]
- 空态：标题「暂无〈对象〉」（或筛选后「暂无符合条件的〈对象〉」），副标题一句可执行补救（动词与清单同页同式，统一不加「请」，见 02-V09）；搜索无结果模板「没有匹配的〈对象〉」+「换个关键词」+ 清除钮。[依据：04-C10/B4、05-C11、08-C17、02-V09]
- 未绑定三件套：空态标题「登录〈平台〉后查看〈对象〉」→ 副标题只给路径「我的 → 凭证中心」→ 钮「去登录」；拦截 Toast「登录〈平台〉后才能〈动作〉〈对象〉」（宾语必填，禁 `AcademicsScreen.kt:128` 式无宾语）；错误态 hint「登录入口：「我的 → 凭证中心」」+「去登录」动作。生活域对象区分句：电费「未绑定房间 / 绑定本人宿舍后查看余额与用量」；洗浴「未选区域 / 未连接账号或未选区域」；学习通「未绑定学习通 / 登录后查看通知」。[依据：03-T4、04-C3/C4、01-T03、09-W5、08-C04]
- 同步时间：页头与脚注一律 `formatUpdatedAt` 的「HH:mm 更新」裸式，禁止「数据 HH:mm 更新」「最近成功 HH:mm」「同步于…」变体；电费详情的完整日期时间只许作正文第二行。[依据：01-T02、03-T13、05-C13]
- 行级缺值：副标题统一「—」；「未提供」仅限数据层默认值与身份证一类隐私字段的成文例外，其余清除。[依据：03-T6、04 报告 §5-6]（例外清单需确认，见存疑）

#### 4.1.3 按钮动词规则

- 确认钮写全动作：与标题/主钮同词，格式「〈动词〉〈对象〉」或直接动作原形。反例退役：「退出」（单字，08-C01）、「确认提交」（泛词，改「提交评价」，04-C15）、「清除全部」（缺「数据」）、「登录」（横幅单字，改「去登录」）、「变更类确定」泛词（全仓禁「确定/完成」作确认钮，10 报告 §4-1）。
- 破坏性确认（汇总裁定）：标题一律「动作+对象」陈述式**不带问号**（8 个破坏性对话框中 5 个现状无问号，按多数派定版；`DiscardInputGuard` 的「放弃填写？」同步改「放弃填写」或登记为唯一例外）；确认钮写全称；正文后果句以「。」收尾；`destructive=true`。非破坏确认标题可带「？」（如「绑定本人房间？」），但确认钮仍写全动作，不写「确认+动词」缺对象式。[依据：08-C01、10 报告 §4-2 四件套、04-C15]
- 结果/帮助单钮统一「关闭」（退役「知道了」孤例 06-T04、帮助框「关闭帮助」09-W12）；结果框标题用「〈具体操作〉结果」（如「结束结果」「解绑结果」），无操作语义时统一「洗浴操作结果」。（06-T05）
- 重试家族：失败就地动作统一「重试」（子类可加对象「重试失败教学楼」属合理变体）；「刷新」只作顶栏/下拉动作名；「重新加载」「刷新X」作错误态按钮退役。[依据：04-C2、01-T06、02 报告 §4]
- 展开家族（汇总裁定）：页内展开统一「展开全部 / 收起」；跳转全量页才用「查看全部」；计数式为「展开全部（还有 N 项）」且删重复计数句；展开侧与收起侧必须同词根对称。[依据：01-T07、05-C15、07-M10、02 报告 §5-6]
- 选择器动词：单选即时生效（点行关抽屉，无确认钮）；多选草稿+「应用筛选」；滚轮「保存」；日期改「保存」（退役全仓唯一泛词「确定」，与滚轮对齐）。[依据：02-D05/Q07]
- 清除家族：清筛选组合「清除筛选」、清搜索词「清除搜索」、清草稿「清除」；「清空」退役（可见名与读屏名必须同词）。[依据：02-V04、04 报告 B4]

#### 4.1.4 标点规则

- 句号分长短句型（汇总裁定，合并 01-T13、04-C7、08-C05、06-T06 与 10 报告 §4-3）：短单句（状态词、单分句提示、按钮、徽标、snackbar 短句、横幅短标题）不加「。」；多分句或含祈使/指引的完整句，每句加「。」含末句；对话框正文一律以「。」收尾（疑问句以「？」收尾）。推论：`today/TodayScreen.kt:601` 单分句横幅不加句号合规，`:647` 含指引的长句应加末句号；`life/ShowerDeviceScreens.kt:361,370` 含祈使的横幅带句号合规（06-T07 的两处分叉定性由本裁定吸收，不再单改）；`me/CredentialScreens.kt:197` 单句 toast 的末句号删除（08-C05）。
- 省略号绑定动画指示（采纳 02-V05 规则，汇总裁定）：有转圈/骨架/`PrismLoadingBlock` 指示时标签不加「…」；纯文本加载行必须加「…」；`PrismButton` 加载中标签保持原文不变（像素隐藏、读屏保留），禁止换字为「正在X…」（07-M9、06-T12）。推论：`today/TodayScreen.kt:1474` 纯文本带「…」合规、`:1544` 应随伪装加载改造一并处理（01-T12 的「两处统一无省略号」由此规则修正）；`life/ShowerComponents.kt:260` 带转圈的「正在加载…」去省略号。
- 间隔符：元信息复合用「 · 」（空格+中点）；时间/数值范围用无空格 en dash「–」（见下）；枚举用「、」；楼栋与区域同行用「 · 」（06-T10）；禁止「 \| 」与空格连字符混入（10-C5）。
- 数字与单位：变量数字与单位间半角空格（「10 分钟」「3.5 度」「N 项」）；`¥` 后**不空格**，金额一律 `formatMoney` 两位小数（不可解析的服务端原串只许去空格保留原样，见存疑 Q02）；单价定版「单价 ¥x.xx/度」；度数走 `formatKwh`（1 位小数，失败回退「—」）；图表标签「数字+空格+单位」、费用模式用「¥金额」不用裸数字+「元」；计算学分走 `formatCredits` 去尾零（「12 学分」），服务端原串学分 `trim` 后拼接；绩点 `%.2f`。[依据：05-C01～C04、03-T8/T12、06-T08]
- 时间段（汇总裁定）：可见文案统一无空格 en dash「08:00–09:40」「第 1–2 节」「9月1日–9月5日」；读屏 spoken 保留「至」为唯一例外并注释（02-Q02，确认点见存疑）；widget 同步改「第 3 节」/「第 1–2 节」空格规则（10-C4）；日期显示走 `TimeText` 助手族并抽 `range(start,end)` 收口四式。[依据：02-V02、01-T09、10-C4]
- 更新时间与版本：版本用户可见统一带「v」（08-C11，4:1 主流）；时刻半角冒号；范围「1–60 分钟」无空格 en dash（08 报告 §4-2）。

#### 4.1.5 字符串集中策略（不迁移 strings.xml）

- 结论：维持界面层 Kotlin 字面量（全仓 `stringResource` 0 处、`strings.xml` 仅 app 名与小组件 4 条），不立项资源化迁移；问题定性为「未集中」而非「未资源化」。[依据：01-T14、02-V16、04 报告 B10、07 报告 Q10、08 报告 §5-5、09-W17、10-C3]
- 三层收口：① 基线层建 `PrismCopy` 常量（Retry「重试」、EmptyDefault「暂无数据」、Cancel「取消」、Close「关闭」、Save「保存」、GoLogin「去登录」），各层默认值只引用常量（现「重试」四处复制见 10-C3）；② 模块层抽共享映射/模板（账号状态 `accountStatusText(state,detail,Short|Full)` 收口 08-C03 三处、刷新结论助手收口三份手写聚合、复制文本模板收口 03-T15、时间段助手、洗浴跨页提示常量收口 06-T02 三组）；③ 文件层重复长句提 `private const`（04-C13、05-C18、07-V8、09-W6/W17），同文件已收口先例 `study/TimetableScreen.kt:723 UNBOUND_MESSAGE`、`life/LifeScreen.kt:55,58` 应推广。
- 死文案与死代码删除清单见第 7 节 Q23，删除前以 grep 复核零引用。

### 4.2 动效规范

#### 4.2.1 令牌收编清单（数值保留、只收编命名）

| 魔数/写法 | 现位置 | 定版收编 | 依据 |
| --- | --- | --- | --- |
| 210 / 90（tab） | `PrismMotion.kt:99,102,105,108` | 新增 `NavEnter=210`、`NavExit` 直接引用已有 `Instant=90`；页面层禁抄 | 10-M1、02-D01 |
| 240（push/pop 淡变） | `PrismMotion.kt:114,117,118,123,124,127` | 新增 `PushFade=240` 或写明与 Standard 220 的偏离理由后立常量 | 10-M1 |
| 420 弹簧 | `PrismMotion.kt:113,126,130` | 统一走已有 `springSmooth(420f)` 入口，禁裸 `spring(1f,420f)` | 10-M1 |
| 333 SnapSpring | `PrismSnapSheet.kt:77` | 删除双轨：吸附改用 `sheetIn`(420)；GPA 指针（`PrismGpaRuler.kt:86`）借用 `sheetIn` 改用 `entranceBouncy` 或新 `pointerLand` 规格 | 10-M2 |
| 160（数字文本） | `PrismAnimatedText.kt:46-47` | 定义 `TextSwap=160`（不强行改 Fast 140/Quick 180，保手感） | 10-M3①、03 报告 §5-10 |
| 900（刷新旋转） | `PrismRefreshButton.kt:43` | 定义 `RefreshRotation=900` | 10-M3③ |
| 3200 / 5000（停留） | `PrismMessenger.kt:146` | 定义 `MessageDwell=3200`、`ActionDwell=5000`（与下行品牌 3200 分开命名） | 10-M3④ |
| 3200（品牌扫光） | `me/AboutScreen.kt:168` | 定义 `PrismMotion.BrandScan=3200`，走 `motion.tween(BrandScan, LinearEasing)` | 08-M01 |
| 错峰步进 50（注释写 60） | `PrismControls.kt:391,405-406`、`PrismComponents.kt:855` | 定版 **50**（以代码为准），定义 `StaggerStep=50` 并修正两处注释 | 10-M3② |
| 图表延迟 30/上限 180 | `life/ElectricBarChart.kt:215` | 定义 `ChartStagger=30`（或注明与 `PrismReveal` 50 的关系），数据切换不延迟 | 05-A05 |
| 关闭等待 +20 | `PrismComponents.kt:1110` | 具名常量 `DialogExitExtra=20` | 10-M3⑤ |
| 滚轮刚度透传 | `PrismWheelPicker.kt:311` | 定义语义规格，不透传 Compose 常量 | 10-M3⑥ |
| 骨架裸 tween | `PrismSkeleton.kt:61` | 改走 `motion.tween(Shimmer, LinearEasing)` 入口（10-M13）；若绘制期读取有约束则注释写明 | 10-M13 |
| 页面外泄 210/90 | `life/FreeClassroomsScreen.kt:363-364` | 页面删除裸数：复用 `PrismSpec.tabEnter/tabExit`，或在 `PrismSpec` 新增无缩放 `fadeThrough` 规格（210 进+90 出+进入延迟 90 的命名组合）后引用 | 02-D01、10-M1 |
| 按压缩放五值 | 0.985 卡片行 / 0.96 钮 / 0.97 Chip / 0.98 Segmented / 0.94 Dock（10-M9） | 不强行统一：定义分档令牌并注释尺寸梯度规则；Dock 删除手写动画改回 `prismPressScale(interaction, 0.94f)` | 10-M9 |
| Dock 刚度 560 | `PrismDock.kt:98-102` | 收编为语义规格（与 10-M1 一并处理）；Dock/Rail 双形态见存疑 | 10-M11 |

#### 4.2.2 加载反馈选型表

| 场景 | 定版形态 | 禁止形态 | 依据 |
| --- | --- | --- | --- |
| 整页首次加载（有内容形状） | `StateContent` → `PrismSkeletonList`（`rows`/hero/metric 按真实结构；调用方不叠横向 16dp） | 转圈块整页、纯文本、空白页、假周次 | 04-M1、03-M1、07-M4、10-M4 |
| 详情恢复态 Loading | `PrismSkeletonList`（或至少转圈+语义） | 空白 `Box`（`UnionApp.kt:725`） | 10-M4 |
| 整页无现成形状 | `PrismLoadingBlock(label)`，label 不带「…」 | 骨架硬凑多行假结构 | 02-D03、04-M1 |
| 块级/卡内加载 | `PrismLoadingBlock` 或行内 `PrismLoadingIndicator(16dp)`+文字（不带「…」） | 纯文字一行与转圈行同模块混用 | 06-M04 |
| 行级占位（级联筛选等） | 纯文本「〈对象〉加载中…」（本表唯一允许纯文本+省略号的形态） | 伪装成空态的可点击行 | 02-V05、09 报告 §4-6 |
| 按钮提交中 | `PrismButton(loading)`：标签不变、像素藏字转圈 | 换字「正在X…/提交中」（用户看不见，06-T12/07-M9） | 06-T12、07-M9 |
| 进行中检查/小状态 | `PrismLoadingIndicator`（12dp 行内式）+ 状态词 | 纯文字「检查中」裸行与转圈行并存 | 08-M02 |
| 已有内容刷新 | 内容保留+顶栏/下拉单一进度（见 S09） | 先闪默认值、旧列表静默替换无指示 | 02-D04、03-M1 |
| 伪装加载（红线） | 加载副标题必须写「正在读取〈对象〉」且该格限时禁点（对齐 `life/LifeScreen.kt:255-263,326-334` 的 `onClick=null`） | 「查看…」文案+可点击 | 01-M04 |

#### 4.2.3 结果反馈唯一出口规则

- 页面只发消息：`messenger.success/warning/error/info(text)`，由 `PrismSnackbarHost` 按 tone 播一次触觉（`PrismMessenger.kt:110-118`，Info 不播）；页面禁止自调 `haptics.success()/warning()/error()`（含与 messenger 相邻双调、与 `info` 搭配的自播）。
- 无文案纯触觉：用 `messenger.feedback(Success|Warning|Error)`；**禁止用默认参数**——默认 Info 在宿主为无声（`PrismMessenger.kt:116`）。
- 内嵌错误条页面（引导登录等）：二选一全模块统一——保留内嵌条时用 `feedback(Error/Success)` 保条补触觉，或改 messenger 通道；禁止「登录失败有触觉、发码失败无触觉」式覆盖不齐（09-M5）。最终取舍见存疑 Q06。
- 普通点击触觉（tap/select/toggle）不在禁列，继续由组件内建（`PrismButton/Chip/Segmented` 等）；结果 tone 是唯一收口对象。[依据：05-A01、06-M01、07-M2、09-M5、08-M05、10 报告 §4-7]

#### 4.2.4 转场与状态切换要求

- 状态切换（Loading/Error/Empty/Content）统一 `AnimatedContent`：进场 `fadeIn(Quick)`、退场 `fadeOut(Fast)`（`ScreenScaffold.kt:188-197` 规格），经 `StateContent` 或同规格手写；`when` 硬切整棵内容树禁止（04-M2、09-M3、06-M03/M06）。
- 跨多周跳转、「返回本周」、列表↔问卷、锁定页替换补淡入淡出；相邻翻页的跟手滑动属刻意手感，不在此列（02-D06 注）。
- 展开收起：容器 `.animateContentSize(motion.tween(Quick))`（或 `AnimatedVisibility` fade+expand），展开箭头 `animateFloatAsState + motion.spec(springSmooth())` 与高度同步，禁止瞬时 `.rotate` 配缓动高度（07-M1、03-M2）。
- 条件区插拔（阻断卡、提交条、结果区）：`AnimatedVisibility` 或父容器 `animateContentSize`，禁止列表高度硬跳（08-M03、04-M3）。
- 列表项出现：统一 `animateItem(fadeIn=Quick, placement=springSmooth, fadeOut=Fast)`，并在 prism 层封装 `Modifier.prismAnimateItem()` 收口复制（02-Q08、07-M7）；横幅/骨架项同样挂载（01-M01）。分组 key 禁含可变条数（07-M8）。非 Lazy 的 Column 网格是否强制入场见存疑（06 报告 §5-7）。
- 详情页禁止自搓入场叠加导航 `pushEnter`（03-M5：删课程详情手搓入场，0.98 系数改为引用规格或删除）。
- 选择器选中必须走关闭路径播退场：`visible=false` → `onHidden` 回调清状态，禁止选中回调直清导致整块离开组合（09-M1）。
- 秒级时钟不加补间、只保 `tnum`；减少动效时秒级进度轨冻结/按分钟取整（01-M03）。倒计时数字禁用 `PrismAnimatedText`（09 报告 §4-9）。
- 全部动画只经 `rememberPrismMotion()` 取规格，关闭动效统一退化 `snap()`；原生 M3 动效缺口清单见 10-M7，暂登记例外并真机验证（存疑 Q14）。

#### 4.2.5 按压 ripple 口径（待确认项定版）

- 暂行定版：页面可点面用 `prismPressScale` + `clickable(indication = LocalIndication.current)` + `prismFocusRing` 三件套（对齐 `PrismRow` 基线，03-M3）；不叠加原生 ripple。
- 组件矩阵补齐：可点卡片/行补 `haptics.tap()` 或在基线文档明示「行级点击免触觉」二选一（10-M8）；`PrismRecordTable`/`PrismValueChip` 显式传 indication 并补缩放；`PrismSwitch` 的 `indication=null` 补注释说明例外。
- ripple 文档冲突（`PrismPress.kt:27` vs `:42`、`ui/theme/Theme.kt:94-95`）须真机确认 `DelegatingNode` 是否自动叠加后统一为一句（10-M10，存疑 Q15）。

---

## 5. 分级整改清单

> P0 按高条目逐条列（15 项，与 §2.2 高数一致）。P1/P2 按可同批施工的批次分组，括号内为该批覆盖的中/低条目编号；P1 批次并集 = 87 条、P2 批次并集 = 127 条（复核方法见第 8 节）。「处数」为该批主要改动落点数（以文件:行计）。同批施工提示：触觉批（P0-03/P0-04 与 P1 触觉批）应一次删净，魔数批 P0-14/P0-15 与 P1 魔数项同批收编。

### 5.1 P0（高严重度，15 项）

| 项 | 问题（来源条目） | 涉及文件 | 改法要点 | 预估范围 |
| --- | --- | --- | --- | --- |
| P0-01 | 评教未绑定死循环（04-C3） | `study/EvaluationScreen.kt:118,281-285` | 未绑定时错误态加 `GoLoginButton(onClick=onOpenCredentials)`（或迁 `StateContent.authAction`）；保留路径文字作 hint，不得为唯一出路 | 2 处 |
| P0-02 | 选择器选中跳过退场（09-M1） | `onboarding/BindElectricScreen.kt:514-517,423-425,488-491` | 选中后走 `pickerVisible=false` 关闭路径，由 `onHidden` 清 `pickLevel`；与本文件注释 `:162-163` 对齐 | 1 处（3 行联动） |
| P0-03 | 生活页刷新双响三分支（05-A01） | `life/LifeScreen.kt:183,187,191` | 删三行页面侧 `haptics.*`，只发 messenger（宿主单播） | 3 行 |
| P0-04 | 引导登录触觉双轨且覆盖不齐（09-M5） | `onboarding/LoginAcademicScreen.kt:163,168,179,190,195`；`onboarding/LoginShowerScreen.kt:170,175,178`（发码失败 `130-141` 无触觉） | 按 S01 出口规则收口：成功/失败/发码/绑定/解锁同走 `messenger` 或 `feedback(tone)`（保内嵌条），全模块一次补齐；`LoginAcademicScreen.kt:416` 现行 messenger 式为正例 | 8 处直调 + 3 处缺失点 |
| P0-05 | 教务首页假周次与三页加载三形态（03-M1） | `study/GradesScreen.kt:377`；`study/DetailScreens.kt:413-414`；`study/AcademicsScreen.kt:88-90,168,192,299` | 三页统一 `StateContent` 骨架+交叉淡化；`week` 初值不得渲染，加载中副标题留空/骨架；通知区进入加 `animateContentSize(Quick)` | 3 文件约 6 处 |
| P0-06 | 今日页生活格伪装加载（01-M04） | `today/TodayScreen.kt:621,1282-1306,1474,1544` | 电费/洗浴加载副标题改「正在读取余额/正在读取空闲设备」且加载中禁点（对齐 `life/LifeScreen.kt:255-263`）；待办加载改 `PrismLoadingBlock` 或骨架行 | 4 个来源格 |
| P0-07 | 今日页未绑定误断言与动词混用（01-T03） | `today/TodayScreen.kt:263-265,600-603,739,1316-1317,1543` | 教务正文改「登录教务后查看今日课程…」+ 钮「去登录」；电费脚注改「未绑定房间」；洗浴改「未选区域」/「未连接账号或未选区域」；学习通改「未绑定学习通 · 登录后查看通知」 | 4 组 |
| P0-08 | 破坏性确认单字钮（08-C01） | `me/CredentialScreens.kt:117,121,145,147`；`me/PrivacyScreen.kt:100,103,119,122` | 四对话框统一：标题无问号「动作+对象」，确认钮写全称（退出全部账号/退出X账号/清除缓存/清除全部数据） | 4 个对话框 |
| P0-09 | 电费绑定/退出动词配对错位（08-C02） | `me/CredentialScreens.kt:142,145-147,161,163,267`；对照 `life/ElectricScreens.kt:499-501` | 单平台电费退出改「解绑电费账号？→无问号版/解绑/已解绑电费账号/解绑电费失败」全套，保留 `:142` 后半句区分房间解绑（边界确认 Q01） | 约 4 串 |
| P0-10 | 账号状态三套字面量、结论行丢 detail（08-C03） | `me/AccountStatus.kt:70-79`；`me/AccountHealth.kt:41-46`；`me/CredentialScreens.kt:447-469` | 收口 `accountStatusText(state,detail,Short|Full)`：徽标短档、全文档透传 detail；删结论行重复字面量 | 3 文件 |
| P0-11 | 原始异常直出可能泄英文技术信息（08-C07） | `me/AboutScreen.kt:249,258` | 两处 `e.message` 改 `e.userFacingMessage()`，兜底「请稍后重试」 | 2 行 |
| P0-12 | 今日页更新失败六套表述（01-T01） | `today/TodayScreen.kt:405,610-611,741,1488,1514,1546` | 页内统一「〈对象〉更新失败 · 〈原因〉 · HH:mm 更新」模板（对象表见 §4.1），Snackbar 三件套保留；「未加载/读取失败」近义词退役 | 6 处 |
| P0-13 | 刷新失败横幅未走统一组件（03-T1） | `study/GradesScreen.kt:392-399,268`；`study/DetailScreens.kt:434-441`；基线 `ui/common/ScreenScaffold.kt:122,149-169` | 两页改走 `UiFailure`+`UiFailureBanner`（标题模板化、Error tone、鉴权钮「去登录」）；成绩页同义 Toast 随之消除（与 P1 中 03-T2 同批） | 2 页横幅 |
| P0-14 | PrismSpec 时长魔数双轨（10-M1） | `ui/prism/PrismMotion.kt:99-138` | 新增 `NavEnter/PushFade` 等语义常量、tab 退场直用 `Instant`、裸 spring 改 `springSmooth(420f)`（清单 §4.2） | 约 15 处定义 |
| P0-15 | SnapSheet 双弹簧（10-M2） | `ui/prism/PrismSnapSheet.kt:77,138,189-193`；`ui/prism/PrismMotion.kt:130`；`ui/prism/PrismGpaRuler.kt:86` | 只留一档：吸附改用 `sheetIn`（或统一改名 `sheetSettle` 两用），GPA 指针改语义规格 | 2 定义 + 3 使用点 |

### 5.2 P1（中严重度，按批次分组，共 87 条）

| 批次 | 覆盖条目（中） | 主要涉及文件 | 改法要点 | 预估范围 |
| --- | --- | --- | --- | --- |
| P1-01 触觉单出口（与 P0-03/04 同批） | 06-M01、07-M2（2） | `life/Shower*.kt` 系列、`life/ShowerSessionScreens.kt`、`homework/HomeworkLoginScreen.kt:144-155` | 删 7 组双响的页面侧 haptics；2 处跳转触觉改 `feedback(Success)`；07 的 `150,155` 内嵌错误触觉随 09 口径统一 | 10 处 |
| P1-02 刷新失败横幅补齐 | 05-C07（1） | `life/ElectricScreens.kt:753,1102` | 两页统一「刷新失败，显示上次{余额/用量}」，电费首页时间戳作第二行；与 P0-13 同模板施工，去闪信+小字双通道 | 2 处 |
| P1-03 魔数页面外泄 | 02-D01（1） | `life/FreeClassroomsScreen.kt:363-364` | 删裸 210/90，复用 `PrismSpec` 或新 `fadeThrough` 规格（与 P0-14 同批） | 1 处 |
| P1-04 加载形态收口 | 02-D03、02-D04、05-A02、09-M4（4） | 课表周占位/不可达转圈、学期重试、电费/用量刷新通道、引导次级加载 | 按选型表：整页骨架、删除不可达分支、重试给进度、次级动作统一策略、刷新收口 `PrismRefreshContainer`（评教转圈块在 P1-19 同批施工） | 约 12 处 |
| P1-05 状态/展开动画补齐 | 01-M01、01-M02、03-M2、04-M2、05-A03、05-A04、06-M02、07-M1、08-M03（9） | 今日/成绩/评教/电费/洗浴/作业/我的各页 | `AnimatedContent`/`animateContentSize(Quick)`+箭头弹簧同步；`animateItem` 覆盖横幅骨架项；数据表补高度动画 | 约 15 处 |
| P1-06 登录失效与状态页标题 | 03-T4、10-C1、10-C2（3） | `study/GradesScreen.kt:189,265,380,397`、`ui/common/ScreenScaffold.kt:163,209`、`ui/common/ExpiredDetailScreen.kt:25,40,42` | 三件套模板（§4.1）一次落地；横幅鉴权钮改「去登录」；过期页正文标题由参数派生、返回钮统一「返回」 | 约 10 处 |
| P1-07 失败前缀/尾词/原因 | 01-T05、05-C06、08-C06、09-W1（4） | 今日页 243/611、电费三前缀、`me/` 尾词五式、引导双格式 | 统一「〈对象〉加载失败：原因」+尾词「请稍后重试」；引导同函数两分支二选一不再拼接成句 | 约 14 处 |
| P1-08 术语定版批一 | 02-V01、02-V04、02-V07、03-T9、03-T11、04-C1、05-C05、05-C08、06-T01、06-T08、07-V1、08-C10（12） | 课表页头、空教室筛选、成绩筛选、电费状态行、洗浴设备卡、作业分组、提醒命名链 | 按术语表逐组替换（课程表→课表、清空→清除、我有课→我的课、挂科→不及格、通识归组、评教 15 行、剩余电量统一口径、设备四词、账单金额加¥、已过期桶→已截止、电量三级命名对齐） | 约 45 处 |
| P1-09 数字单位格式批 | 01-T08、02-V02、05-C01、05-C02、05-C03、05-C04、07-V3（7） | 生活速览、课表时间段、电费金额/度数/图表、作业倒计时 | `¥` 不空格+`formatMoney`、单价统一式、度数 `formatKwh`、图表空格+`¥`、时间段 `–` 统一、倒计时可见/读屏逐字对齐 | 约 25 处 |
| P1-10 今日页同页收口 | 01-T02、01-T04、01-T06、01-T07、01-T10、01-T11（6） | `today/TodayScreen.kt` | 同步时间统一走 `formatUpdatedAt`；今天/今日二选一；失败钮统一「重试」；展开对改对称式且删重复计数；Hero 与横幅同屏双写二选一；时间未知不冒充已结束、假进度去 0.2f | 约 16 处 |
| P1-11 空态/占位呈现 | 02-V09、03-T6、06-T03（3） | 空教室空态、成绩详情缺值、洗浴三轨呈现 | 标题三档统一、副标题动词清单统一；缺值统一「—」；空→`NullStatus` 失败→`PrismErrorState` 带重试 | 约 12 处 |
| P1-12 详情交互反馈 | 03-T3、03-M3、03-M4、03-M5、07-M5（5） | 成绩分享、课程/学期行、教务四入口、课程详情入场、作业同步进度 | 分享/复制二选一定版且失败必 Toast；手搓行补焦点环、入口改 `PrismCard` 体系；删课程详情手搓入场；同步进度透传阶段文案 | 约 12 处 |
| P1-13 刷新话术与双通道 | 03-T2、03-T5、03-T7、04-C2、02-V15（5） | 成绩页、教务页、评教页、空教室刷新钮 | 横幅/Toast 单通道；成功统一「已刷新」、失败统一冒号格式、单句去句号；作业量词「项」对齐；评教四标签收敛「重试」；刷新钮传稳定名 | 约 14 处 |
| P1-14 引导登录文案与错误通道 | 09-W2、09-W3、09-W4、09-W5、09-W7、09-W8、09-W9、09-W10（8） | 三登录页+绑定页+完成页 | 学号/选择校验挂字段错误、请求失败统一错误条；验证码失败单通道；平台名单一名称；完成页四行统一去处；本机保存口径统一句；刷新验证码统一说法并改方位中性句；发码按钮拆标签；学号门槛明示（规则待确认 Q17） | 约 22 处 |
| P1-15 引导动效补齐 | 09-M2、09-M3（2） | `onboarding/BindElectricScreen.kt:493-520,728-755`；三页状态区 | 面板三态接入 `BindSheetHint/Failure` 或删除未用代码；模式/验证码/已绑定区加 `animateContentSize(Quick)` | 约 8 处 |
| P1-16 我的页文案体系 | 08-C04、08-C05、08-C08、08-C09（4） | 全未绑定句、轻提示句号、预设说明、开关副标题 | 只留一句全未绑定句；句号分长短定版；当前预设收口一句式；开关副标题只写条件、释义移 footnote | 约 12 处 |
| P1-17 我的页动效 | 08-M01、08-M02、08-M04（3） | `me/AboutScreen.kt:162-171`、`me/MeScreens.kt:249`、`me/CredentialScreens.kt:285-304,456`、`me/SettingsScreen.kt:301-365` | 3200 收编 `BrandScan`；检查动作三处统一 Crossfade+转圈；主题瓷砖补缩放/触觉/边框动画 | 约 10 处 |
| P1-18 基线加载与原生动效 | 10-M3、10-M4、10-M5、10-M7（4） | `ui/prism/` 组件、`UnionApp.kt:725`、主题原生件 | 魔数散点逐项收编（§4.2 清单）；详情 Loading 改骨架；刷新双反馈二选一并改注释；原生 M3 缺口登记例外清单 | 约 15 处 |
| P1-19 事务页骨架迁移 | 04-M1（1） | `study/EvaluationScreen.kt:279,383` | 列表加载改骨架（或迁 `StateContent`），问卷块式待选型确认后定（与 P1-04 同批，不重复计数） | 2 处 |
| P1-20 洗浴跨页漂移收口 | 06-T02（1） | `life/ShowerScreens.kt:693,706,750`；`life/ShowerDeviceScreens.kt:201,242,253` | 三组各保留一份定版并抽共享常量（超时警告合成为一版、启动失败带指引版、预约框带楼栋版+句号） | 3 组 6 处 |
| P1-21 选择器模型与弹层 | 02-D02、02-D05（2） | `life/FreeClassroomsScreen.kt:565-585`；`life/ClassroomFilters.kt:309-434` | 日期弹层改 Prism 形制、钮改「保存」；三档提交模型成文并在选择器文档标注 | 约 8 处 |

> 注：P1-04 与 P1-19 的条目在分报告编号上不重叠（04-M1 只列在 P1-19，P1-04 列其余四条），施工合并但计数不重复。

### 5.3 P2（低严重度，按批次分组，共 127 条）

| 批次 | 覆盖条目（低） | 改法要点 | 预估范围 |
| --- | --- | --- | --- |
| P2-01 时间/枚举格式 | 01-T09、02-V03、10-C4、10-C5（4） | 时间段统一 `–` 后删页内自成式；节次枚举改「、」；widget 节次/分隔符随 §4.1 同步 | 约 10 处 |
| P2-02 省略号体例 | 01-T12、02-V05、08-C12（3） | 按「省略号绑定动画指示」逐处对齐（纯文本加、带转圈去） | 约 10 处 |
| P2-03 句号体例 | 01-T13、02-V06、04-C7、05-C14、06-T06、06-T07、07-V7、09-W16、10-C11（9） | 按长短句型规则逐处增删（含 `TopUpTip` 末补「。」、同句两点抽常量统一；06-T07 两处横幅依裁定合规、无需改动，仍计入本批核对） | 约 16 处 |
| P2-04 重复字面量与死代码 | 01-T14、02-V16、04-C13、05-C18、06-T15、07-V6、07-V8、09-W6、09-W17、10-C3（10） | 提常量/助手收口（§4.1 五层）；删死文案与死代码（删前 grep 复核） | 约 25 处 |
| P2-05 间距与数字文本 | 01-M06、03-M6、05-A06、07-M4、08-M08（5） | 边距改 `PrismSpace` 令牌、行内边距统一 16dp；尺寸动画按「会变高才加」收敛；图表标签数字动画、柱色过渡；骨架去双 padding；缓存数值走 `PrismAnimatedText` 或登记豁免 | 约 14 处 |
| P2-06 状态切换细节 | 01-M03、01-M05、02-D06、03-M7、04-M3、07-M10、08-M07、09-M6（8） | Hero/粘性条/搜索空态/锁定切换补过渡或注明刻意硬切；内层行动画与展开动画二选一收口；刷新钮 `enabled` 策略统一交组件门控；查看全部改可收起切换 | 约 14 处 |
| P2-07 列表与图表动画 | 05-A05、05-A07、07-M7、07-M8（4） | 图表延迟收编 `ChartStagger`；消费记录/生活卡补入场（或待基线定版后随 S10 一并）；`animateItem` 封装收口；分组 key 去条数 | 约 12 处 |
| P2-08 按压/触觉细节 | 02-D07、08-M05、10-M8、10-M9、10-M10（5） | 课程格补点击触觉、翻周触觉即时；退出成功改 messenger 单出口；反馈矩阵补齐+缩放分档令牌+ripple 文档统一（待 Q15） | 约 12 处 |
| P2-09 基线组件细节 | 10-M6、10-M11、10-M12、10-M13、10-C10（5） | `strokeWidth` 参数语义标注/透传；Dock/Rail 双形态登记或对齐；弹窗规格纳入 `PrismSpec`；骨架改走 motion 入口；Dock 令牌启用或删除 | 约 9 处 |
| P2-10 弹层与结果框文案 | 04-M4、05-A08、06-M07、06-T04、06-T05、09-W12（6） | 成功类结果弹窗改 messenger（未确认类保留弹窗）；原生菜单补触觉或改动作行；死下拉随删；「知道了」→「关闭」；结果框标题统一口径；帮助框标题与读屏名同串 | 约 9 处 |
| P2-11 电费生活页低项 | 05-C09、C10、C11、C12、C13、C15、C16、C17、C19（9） | 绑定房间统一入口词；用量明细统一口径；空态四版收一；未绑定副标题两页对齐；更新时间走助手并生活卡补小字；展开数据表对称化；预计天数不可用整段省略；「约」口径统一；生活卡加载文字去留与骨架二选一 | 约 18 处 |
| P2-12 洗浴低项文案 | 06-T09、T10、T11、T12、T13、T14（6） | 已超时统一；楼栋区域「·」分隔；未知楼栋词定版；预约钮 loading 不换字；设备刷新失败收敛一模板；首页错误态补登录动作 | 约 13 处 |
| P2-13 成绩详情低项 | 03-T8、T10、T12、T13、T14、T15、T16（7） | 学分格式统一 `formatCredits`+补单位；入口/页题同词、「全部」→「全部通知」；账本标签改「课程（门）/优秀（门）」；去「数据」前缀；座位号统一；复制模板抽一份；不及格横幅去 Info 图标、阈值走档位判定（刷新钮策略 03-M7 列在 P2-06） | 约 13 处 |
| P2-14 课表设置低项 | 02-V08、V10、V11、V12、V13、V14（6） | 教学楼称谓收口；图例补「未知」；跟随教务两档；学期兜底「学期未同步」；「其余节次」改 `SectionHeader`、节次徽章去重；全天空闲删复述、日期动态化 | 约 14 处 |
| P2-15 事务低项文案 | 04-C4、C5、C6、C8、C9、C10、C11、C12、C14、C15（10） | 未绑定三式收口三件套；保留/已显示统一「已显示」；通知失败补前缀；暂未获取到统一；未命名课程；空态统一「暂无X」；学籍档案统一；去登录改走组件；长句抽常量（与 P2-04 同批）；范围连接号统一「–」；确认提交改「提交评价」 | 约 20 处 |
| P2-16 作业低项 | 07-V2、V4、V5、V9、V10、V11、M3、M6、M9（9） | 已交读屏对齐、副标题去重复原文；校验补「请输入」；绑定/登录统一（随 §4.1 定版）；截止时间三呈现统一、「分」补齐；同步失败统一句；部分同步统一 Warning+显式计数；表单错误改动画组件；外链失败 Toast；登录钮标签不换字 | 约 16 处 |
| P2-17 我的低项 | 08-C11、C13、C14、C15、C16、C17、M06（7） | 版本号带 v 统一；开源许可/隐私与安全/应用三词定版；无安装包双说留一（短/全分档待 Q03）；搜索空态对齐模板；确定进度条封装或登记豁免 | 约 12 处 |
| P2-18 引导低项 | 09-W11、W13、W14、W15、M7、M8（6） | 本人宿舍一式；「账号设置」顶栏页题同名；跳过文案明示后果；校验文案与 label 对齐；错误条退场与位移换算；欢迎页入场与转场取舍二选一 | 约 12 处 |
| P2-19 widget 低项 | 10-C6、C7、C8、C9（4） | 今日用量/距下课措辞抽共用格式化；「打开应用同步X」补宾语；洗浴 widget 卡头改状态词；`Screen.title` 数据删留二选一并修注释计数 | 约 10 处 |
| P2-20 洗浴动效低项 | 06-M03、M04、M05、M06（4） | 位置面板层级切换补 `AnimatedContent`；卡内加载两形收一；首页/详情补下拉（随 S09 裁定）；全屏替换补过渡或注明刻意硬切（M06 与 P2-06 的 09-M6 同类，施工合并） | 约 10 处 |

> 03-M7 只在 P2-06 计数（刷新钮 enabled 策略统一），成绩页文案侧无额外落点。
> P2-06 与 P2-20 的锁定硬切为同类问题、不同文件，施工合并、计数分列（09-M6 在 P2-06，06-M06 在 P2-20）。

---

## 6. 各模块索引

> 每模块只列「编号 · 标题 · 严重度」，全文见对应分报告条目。本节条目与 §2 计数、§5 批次一一对应。

### 6.1 模块 01 今日页（01-today.md，20 条：高 3 / 中 10 / 低 7）

| 编号 | 标题 | 严重度 |
| --- | --- | --- |
| T01 | 刷新失败同页六套表述 | 高 |
| T02 | 上次同步时间三式 | 中 |
| T03 | 未绑定称谓与动词混用（洗浴误断言） | 高 |
| T04 | 今日/今天混用 | 中 |
| T05 | 请字不一与断网断言 | 中 |
| T06 | 重试/刷新钮动词两式 | 中 |
| T07 | 待办计数口径与展开动词 | 中 |
| T08 | 生活速览数值与副标题口径 | 中 |
| T09 | 时间分隔符与节次格式 | 低 |
| T10 | 同屏双写（横幅与 Hero 重复） | 中 |
| T11 | 时间未知冒充已结束、假进度 | 中 |
| T12 | 加载省略号与缓存词 | 低 |
| T13 | 长说明句句末句号 | 低 |
| T14 | 硬编码与重复拼接 | 低 |
| M01 | animateItem 覆盖不全 | 中 |
| M02 | 待办展开无高度动画 | 中 |
| M03 | Hero 切换无过渡、秒轨减动效 | 低 |
| M04 | 四来源加载四形态（伪装加载） | 高 |
| M05 | 内层行无逐项动画 | 低 |
| M06 | 间距未走 PrismSpace 令牌 | 低 |

### 6.2 模块 02 课表与空教室（02-study-timetable.md，23 条：高 0 / 中 11 / 低 12）

| 编号 | 标题 | 严重度 |
| --- | --- | --- |
| V01 | 课程表/课表页头不一致 | 中 |
| V02 | 时间分隔符四式 | 中 |
| V03 | 节次枚举用间隔号 | 低 |
| V04 | 清空/清除混用 | 中 |
| V05 | 纯文本加载省略号 | 低 |
| V06 | 说明句句号有无 | 低 |
| V07 | 我有课/我的课图例分叉 | 中 |
| V08 | 教学楼/楼栋/栋楼/楼号 | 低 |
| V09 | 空态标题三式与指称错位 | 中 |
| V10 | 未知状态图例缺项 | 低 |
| V11 | 跟随教务三说法 | 低 |
| V12 | 未同步裸兜底 | 低 |
| V13 | 分区标题手搓与节号重复 | 低 |
| V14 | 全天空闲标题正文复述 | 低 |
| V15 | 刷新按钮读屏名按状态改写 | 中 |
| V16 | 重复字面量与死文案 | 低 |
| D01 | 结果区 210/90 魔数外泄 | 中 |
| D02 | DatePickerDialog 非 Prism 弹层 | 中 |
| D03 | 加载四分与不可达转圈分支 | 中 |
| D04 | 学期重试无进度反馈 | 中 |
| D05 | 选择确认三模型与动词三套 | 中 |
| D06 | 跨周跳转与状态硬切 | 低 |
| D07 | 课程格无缩放、翻周触觉延迟 | 低 |

### 6.3 模块 03 成绩与学业（03-study-grades.md，23 条：高 2 / 中 12 / 低 9）

| 编号 | 标题 | 严重度 |
| --- | --- | --- |
| T1 | 刷新失败横幅未走统一组件 | 高 |
| T2 | 横幅与 Toast 同失败双通道 | 中 |
| T3 | 分享按钮复制语义与静默失败 | 中 |
| T4 | 登录引导四种措辞 | 中 |
| T5 | 成功变体、失败两式与句号 | 中 |
| T6 | 缺值占位 —/未提供混用 | 中 |
| T7 | 作业条/项与空快照句 | 中 |
| T8 | 学分小数三态 | 低 |
| T9 | 挂科与不及格同页两套 | 中 |
| T10 | 入口名与页题对不上 | 低 |
| T11 | 通识组头误导 | 中 |
| T12 | 账本「门」标签歧义 | 低 |
| T13 | 数据更新前缀变体 | 低 |
| T14 | 座位/座位号两叫法 | 低 |
| T15 | 复制文本模板两套 | 低 |
| T16 | 不及格横幅图标与阈值重复 | 低 |
| M1 | 加载三形态与假周次 | 高 |
| M2 | 展开箭头瞬时与高度脱步 | 中 |
| M3 | 手搓行焦点与按压残缺 | 中 |
| M4 | 四入口原生 Surface 按压不一致 | 中 |
| M5 | 课程详情手搓入场叠加转场 | 中 |
| M6 | animateContentSize 粘贴不一 | 低 |
| M7 | 刷新钮 enabled 三策略 | 低 |

### 6.4 模块 04 学习事务（04-study-affairs.md，19 条目：高 1 / 中 4 / 低 14；按类计，约 60 处）

| 编号 | 标题 | 严重度 |
| --- | --- | --- |
| C1 | 教学评价/评教/评价三名 | 中 |
| C2 | 重试/刷新四标签 | 中 |
| C3 | 未绑定评教死循环无登录入口 | 高 |
| C4 | 没登录去哪儿三式 | 低 |
| C5 | 保留/已显示上次内容 | 低 |
| C6 | 通知失败无对象前缀 | 低 |
| C7 | 弹窗通道句号不一致 | 低 |
| C8 | 当前/暂未未获取到 | 低 |
| C9 | 课程 $i 兜底（0 起） | 低 |
| C10 | 还没有/暂无空态两式 | 低 |
| C11 | 学籍档案/学籍信息 | 低 |
| C12 | 去登录手拼未走组件 | 低 |
| C13 | 长句重复手写 | 低 |
| C14 | 范围连接号两式 | 低 |
| C15 | 确认提交泛词 | 低 |
| M1 | 整页转圈块非骨架 | 中 |
| M2 | 三态硬切无转场 | 中 |
| M3 | 提交条显隐硬切 | 低 |
| M4 | 成功走结果弹窗 | 低 |

### 6.5 模块 05 生活与电费（05-life-electric.md，27 条：高 1 / 中 11 / 低 15）

| 编号 | 标题 | 严重度 |
| --- | --- | --- |
| C01 | ¥空格与金额小数分裂 | 中 |
| C02 | 单价三写法 | 中 |
| C03 | 度数原始串与格式化混用 | 中 |
| C04 | 图表后缀无空格与裸元 | 中 |
| C05 | 低电量措辞与同屏重复 | 中 |
| C06 | 失败前缀异动词与丢原因 | 中 |
| C07 | 刷新失败保留三套 | 中 |
| C08 | 余额/电量/剩余电量轮换 | 中 |
| C09 | 绑定入口三标签 | 低 |
| C10 | 用量查看四叫法 | 低 |
| C11 | 暂无数据四版 | 低 |
| C12 | 未绑定副标题两版与孤例句 | 低 |
| C13 | 更新时间格式与生活页缺失 | 低 |
| C14 | 对话框正文句号不一 | 低 |
| C15 | 数据表展开名不对称 | 低 |
| C16 | 预计可用 — 天 | 低 |
| C17 | 约字标注有无不一 | 低 |
| C18 | 充值弹窗与字面量复制 | 低 |
| C19 | 生活卡加载文字孤例 | 低 |
| A01 | 刷新结果触觉双响 | 高 |
| A02 | 加载/刷新通道四页四样 | 中 |
| A03 | 仅电费首页有阶段淡变 | 中 |
| A04 | 数据表硬弹出 | 中 |
| A05 | 图表延迟硬编码毫秒 | 低 |
| A06 | 柱弹簧、标签色硬切 | 低 |
| A07 | 模块零 animateItem | 低 |
| A08 | 抽屉与原生菜单两套语言 | 低 |

### 6.6 模块 06 淋浴（06-shower.md，22 条：高 0 / 中 6 / 低 16）

| 编号 | 标题 | 严重度 |
| --- | --- | --- |
| T01 | 设备状态三套叫法 | 中 |
| T02 | 首页/详情三组提示漂移 | 中 |
| T03 | 暂无/失败三种呈现轨 | 中 |
| T04 | 知道了/关闭单钮词 | 低 |
| T05 | 结果框标题不统一 | 低 |
| T06 | 长句提示句号不一 | 低 |
| T07 | 横幅句号与主流相反 | 低 |
| T08 | 账单金额裸数字无币种 | 中 |
| T09 | 已过期/已超时二义 | 低 |
| T10 | 楼栋区域分隔符不一 | 低 |
| T11 | 未知楼栋三叫法 | 低 |
| T12 | 预约钮 loading 换字 | 低 |
| T13 | 设备刷新失败三版本 | 低 |
| T14 | 首页错误态无登录入口 | 低 |
| T15 | 死代码携带分叉文案 | 低 |
| M01 | 结果触觉双响绕出口 | 中 |
| M02 | 首页无高度动画 | 中 |
| M03 | 位置面板层级硬切 | 低 |
| M04 | 卡内加载反馈两形 | 低 |
| M05 | 无下拉刷新 | 低 |
| M06 | 全屏替换硬切 | 低 |
| M07 | 死代码原生下拉动画 | 低 |

### 6.7 模块 07 作业（07-homework.md，21 条：高 0 / 中 5 / 低 16）

| 编号 | 标题 | 严重度 |
| --- | --- | --- |
| V1 | 已过期/已截止三名 | 中 |
| V2 | 已完成多名与原文重复 | 低 |
| V3 | 倒计时三套格式 | 中 |
| V4 | 校验缺请 | 低 |
| V5 | 绑定/登录动词混用 | 低 |
| V6 | 两处不可见死文案 | 低 |
| V7 | 同句标点自相矛盾 | 低 |
| V8 | 说明文案双份与承诺漂移 | 低 |
| V9 | 截止时间三呈现与裸数字 | 低 |
| V10 | 同步失败固定句无引导 | 低 |
| V11 | 部分同步双播报语气打架 | 低 |
| M1 | 展开箭头瞬时翻转 | 中 |
| M2 | 登录成功触觉双响 | 中 |
| M3 | 表单错误瞬时插入 | 低 |
| M4 | 骨架双倍横边距与形状不符 | 低 |
| M5 | 分阶段进度未接通 | 中 |
| M6 | 外链失败静默 | 低 |
| M7 | animateItem 规格七连复制 | 低 |
| M8 | 分组 key 含可变条数 | 低 |
| M9 | 登录钮 loading 换字不可见 | 低 |
| M10 | 通知查看全部单向展开 | 低 |

### 6.8 模块 08 我的与设置（08-me-settings.md，25 条：高 4 / 中 10 / 低 11）

| 编号 | 标题 | 严重度 |
| --- | --- | --- |
| C01 | 破坏性标题问号与确认钮全称 | 高 |
| C02 | 电费绑定/退出动词配对错位 | 高 |
| C03 | 账号状态三套字面量 | 高 |
| C04 | 全未绑定两页两说 | 中 |
| C05 | 轻提示句号混用 | 中 |
| C06 | 重试尾词五式 | 中 |
| C07 | 原始异常直出（e.message） | 高 |
| C08 | 当前预设五种引入式 | 中 |
| C09 | 开关副标题策略页间相反 | 中 |
| C10 | 提醒命名后缀与三级链不齐 | 中 |
| C11 | 版本号 v 前缀不一 | 低 |
| C12 | 进行时省略号不一 | 低 |
| C13 | 开放源代码孤例 | 低 |
| C14 | 隐私与数据孤例 | 低 |
| C15 | App/半角点中英混用 | 低 |
| C16 | 无安装包钮文同屏双说 | 低 |
| C17 | 搜索无结果空态离群 | 低 |
| M01 | 品牌扫光 3200 裸 tween | 中 |
| M02 | 检查动作反馈三形态 | 中 |
| M03 | 通知阻断卡硬插入 | 中 |
| M04 | 主题瓷砖无按压选中反馈 | 中 |
| M05 | 单平台退出自播触觉 | 低 |
| M06 | 更新进度条裸 M3 指示 | 低 |
| M07 | 搜索空态与列表硬切 | 低 |
| M08 | 缓存数值普通文本直换 | 低 |

### 6.9 模块 09 引导登录与锁屏（09-onboarding-lock.md，25 条：高 2 / 中 12 / 低 11）

| 编号 | 标题 | 严重度 |
| --- | --- | --- |
| W1 | 失败提示双格式与叠词 | 中 |
| W2 | 错误通道四分 | 中 |
| W3 | 验证码失败双通道重复 | 中 |
| W4 | 平台名双轨 | 中 |
| W5 | 未绑定四行目的地与动词异 | 中 |
| W6 | 步骤标签五处复制 | 低 |
| W7 | 本机保存口径三句 | 中 |
| W8 | 刷新验证码四说法与方位误 | 中 |
| W9 | 发送验证码三标签 | 中 |
| W10 | 学号 6 位门槛不可见 | 中 |
| W11 | 本人宿舍三措辞 | 低 |
| W12 | 帮助框关闭词与标题读屏名 | 低 |
| W13 | 账号设置三名混指 | 低 |
| W14 | 暂不绑定/稍后绑定 | 低 |
| W15 | 校验限定词与字段名不对齐 | 低 |
| W16 | 锁屏提示句号随来源变 | 低 |
| W17 | 重复字面量 | 低 |
| M1 | 选中跳过选择器退场 | 高 |
| M2 | 面板三态未接线 | 中 |
| M3 | 状态区高度突变无动效 | 中 |
| M4 | 加载反馈三轨 | 中 |
| M5 | 触觉双轨且覆盖不齐 | 高 |
| M6 | 锁定/内容硬切换 | 低 |
| M7 | 错误条无退场与位移过小 | 低 |
| M8 | 欢迎页零入场与尾页不一致 | 低 |

### 6.10 模块 10 设计系统基线（10-prism-baseline.md，24 条：高 2 / 中 6 / 低 16）

| 编号 | 标题 | 严重度 |
| --- | --- | --- |
| C1 | 去登录/重新登录双标签 | 中 |
| C2 | 过期页双标题与返回双标签 | 中 |
| C3 | 基线默认值字面量复制 | 低 |
| C4 | widget 节次格式离群 | 低 |
| C5 | widget 分隔符三套 | 低 |
| C6 | widget 今日用电措辞 | 低 |
| C7 | 打开 App 同步 | 低 |
| C8 | 洗浴 widget 卡头层级错位 | 低 |
| C9 | Screen.title 双数据源 | 低 |
| C10 | dockLabelStyle 无人使用 | 低 |
| C11 | TopUpTip 缺句号 | 低 |
| M1 | PrismSpec 时长魔数双轨 | 高 |
| M2 | SnapSheet 双弹簧 | 高 |
| M3 | 基线组件魔数散点 | 中 |
| M4 | 详情 Loading 空白页 | 中 |
| M5 | 刷新反馈双指示矛盾 | 中 |
| M6 | LoadingIndicator 参数动效关失效 | 低 |
| M7 | 原生 M3 动效未接入减少动效 | 中 |
| M8 | 点击反馈覆盖不齐 | 低 |
| M9 | 按压缩放六档魔数 | 低 |
| M10 | ripple 口径文档打架 | 低 |
| M11 | Dock/Rail 动效语言不同 | 低 |
| M12 | 弹窗族规格未收口 | 低 |
| M13 | 骨架裸 tween 绕入口 | 低 |

---

## 7. 存疑与需产品确认项（去重后待确认清单）

> 来源为各分报告「跨页疑问/存疑」节，重复项已合并；每项写明确认什么、影响条目。标「本文暂定」的为第 3 节已先行定版、仍需产品点头的项。

| 编号 | 待确认什么 | 影响条目 | 本文暂定 |
| --- | --- | --- | --- |
| Q01 | 电费「解绑账号」与「解绑房间」是否会被用户混淆；凭证中心清本机账号+房间选择（保留完美校园房间绑定）与生活页服务端解绑房间的边界文案如何区分 | 08-C02（P0）、08-C01、S05/S14 | 改「解绑电费账号」全套，正文保留「保留完美校园的房间绑定」一句 |
| Q02 | `formatMoney`/`formatKwh`（`%.2f`/`%.1f`）对服务端原始字符串（`kwh/todayUse/price`、钱包金额、洗浴 `amount`）是否会丢精度；洗浴金额原串是否本已带 `¥`/单位 | 05-C01/C03、06-T08、03-T8、S15 | 可解析走格式化、不可解析保留原串去空格；加 `¥` 前须取真实回包核对去重 |
| Q03 | 账号状态「短档徽标/全档全文」两档是否正式认可；无安装包「暂无安装包/本次更新暂无可用」短/全分档是否同规则 | 08-C03（P0）、08-C16 | 认可分档（`Short|Full`），全文档必须透传 `detail` |
| Q04 | 整页骨架（`StateContent`）vs 转圈块（`PrismLoadingBlock`）按什么判据分工；列表页切换是否要求交叉淡化 | 04-M1/M2、03-M1、02-D03、10-M4、S03 | 有形状→骨架、无形状→转圈块，见 §4.2 选型表 |
| Q05 | 成功类结果走轻提示、仅「未确认/需抉择」走弹窗，是否成立；评教「提交结果未确认」三分支弹窗是否保留 | 04-M4、05 报告 §5-3、S19 | 成立：成功改 messenger，未确认类保留弹窗并改具体标题 |
| Q06 | 触觉以基线文档为准（页面禁自调、走 `feedback()`），还是以引导页「内嵌错误条+手工触觉」既成惯例为准并回改基线表述；`feedback()` 是否全仓启用 | S01 全部（05-A01、06-M01、07-M2、09-M5、08-M05） | 以基线为准，`feedback(tone)` 收口；内嵌条保留与否随 Q06 一并定 |
| Q07 | 下拉刷新覆盖规约（哪些页必补）与同屏双进度（下拉圈+顶栏旋转）保留其一还是承认分工；`PrismRefreshContainer` 是否为唯一入口 | 10-M5、01 报告 §5-1、02-Q01、03 报告 §5-3、05-A02、06-M05、07-Q5、S09 | 收口 `PrismRefreshContainer`，同屏只留一种进度 |
| Q08 | 刷新失败横幅标题是否允许对象词（「显示上次成绩/列表/结果」），还是统一通用「内容」 | 03-T1（P0）、05-C07、10 报告 §5-4、S04 | 统一「内容」，对象只进正文 |
| Q09 | 横幅句号最终口径：按长短句型（本文裁定）还是按通道一刀切（横幅一律不带） | 06-T07、01-T13、S16 | 按长短句型；06-T07 两处依此合规 |
| Q10 | 读屏时间段「至」是否豁免统一 `–`；日期方向词「前一天/后一天」还是「前一天/下一天」 | 02-V02/Q02/Q03、01-T09、S15 | 读屏保留「至」唯一例外；方向词待定（建议「前一天/下一天」与周次「上一周/下一周」成对） |
| Q11 | 选择器动词表最终版（即时/应用筛选/保存/确定四词分工）；日期弹层是否改 Prism 形制 | 02-D05/Q07、04-C15、S21 | 日期改「保存」+ Prism 形制 |
| Q12 | 成绩分享的产品定义：接系统分享面板，还是改复制图标语义（现状 Share 图标做剪贴板） | 03-T3、03-T15 | 二选一后两页共用同一反馈文案；未定前先补失败 Toast |
| Q13 | 绩点尺三档（较差/中等/优秀）与成绩五档是否接受双口径；分布图是否给未知/缺考显式一段 | 03 报告 §5-4/§5-8、03-T9/T11 | 待产品确认（涉及 `PrismGpaRuler` 与数据口径） |
| Q14 | 魔数收编改名是否可动数值（160/333→420 等手感变化）；减少动效下原生 M3 动画与 snap 交叉帧、顶栏转场开关运行期生效需真机验证 | 10-M1/M2/M3/M7、05-A05、02-D01、S08 | 先只收编命名不改数值，333 的去留除外 |
| Q15 | 按压矩阵定版：行级点击是否加 tap；`RecordRow/ValueChip` 是否补缩放；Switch 例外注释；ripple 是否实际叠加 | 10-M8/M9/M10、04 报告 §5-4、03-M3/M4 | 暂行三件套+不叠 ripple，真机确认后改文档一句 |
| Q16 | 只读问卷是否仍显示「必答」后缀；筛选/搜索即时换内容是否要求列表动画；计数是否引入千分位 | 04 报告 §5-3/§5-5/§5-7 | 待定，本文不列问题 |
| Q17 | 学号「至少 6 位」的真实后端规则；未知截止系列词表（截止未知 vs 未获取到截止时间）；验证码提示两版统一句 | 09-W10、07-Q4/Q7、07-V3 | 学号规则先与后端对齐再补明示文案 |
| Q18 | 步骤 3（`HomeworkLoginScreen`）是否以引导三步口径回改（版式/かを「请输入」/钮标签/触觉）；凭证中心复用态标题是否换组；「验证身份/解锁」三名统一哪词；品牌名在按钮禁用还是只作来源说明 | 09 报告 §5-1/§5-2/§5-5/§5-6、09-W4、07-V5 | 步骤 3 随引导口径回改；品牌名只作来源说明 |
| Q19 | 欢迎页「零入场」是否算问题（页面转场即入场 vs 补 stagger）；锁定全屏硬切是否刻意体感；计时环逐秒直跳与变色无过渡是否接受 | 09-M8/M6、06-M06/§5-6 | 先登记刻意硬切并注释，观感验证后再定 |
| Q20 | 帮助页路径文案（`me/HelpScreen.kt:78,101,166,187,384`）与真实导航逐条准确性；`TopUpTip`「支付宝官方小程序」渠道真实性；Licenses 空库/失败无错误态 | 08 报告 §5-8、05 报告 §5-7、08 报告存疑（Licenses） | 路径与渠道事实核对后定，Licenses 失败态补错误占位 |
| Q21 | 字符串长期策略：接受「字面量+助手集中」（本文暂定）还是立项 strings.xml 迁移 | 全部模块 T14/V16/C13 等重复项 | 接受集中策略，不迁资源 |
| Q22 | 骨架横边距归属：组件去掉内边距由调用方控，还是调用方停叠、组件保持 | 07-M4、01 报告 §5-2、S20 | 本轮先停调用方叠加；组件改版另议 |
| Q23 | 死代码删除确认：`TodayPageHeader`（01）、`dateChipLabel`（02）、`SelectorRow/ReservationCard/align2`（06）、`BindSheetHint/Failure` 接入或删除（09）、作业两处死提示（07） | 01 报告 §5-8、02-V16、06-T15、09-M2、07-V6 | 删除（`BindSheet*` 二选一接入或删除，见 P1-15） |
| Q24 | 生活卡无更新时间戳是否总览页刻意精简；拖动态周次数字动画与结果双层动画（父层淡变+项动画）观感 | 05-C13/§5-6、02-Q05/Q06 | 真机手感验证后定 |
| Q25 | 路由 `Screen.title` 删数据还是改数据流（页面标题统一读枚举）；Profile 页 tab/push 视觉衔接是否有意 | 10-C9、08 报告 §5-7 | 待定；标题双数据源不得长期并存 |

---

## 8. 复核记录

### 8.1 计数复核

- 逐条数 severity：10 份分报告表格逐行计数，得高 15、中 87、低 127（方法：按条目标题行 severity 列计数，10 报告文案/动效表以「类型·严重度」合列格式单独核对）。与各报告自述核对：01 无自述分布（逐条得 3/10/7）、03 无自述分布（逐条得 2/12/9）、06 无高与逐条（0/6/16）一致、09 无自述分布（逐条得 2/12/11）。
- **汇总更正 1（计数）**：02 报告正文称「高 0、中 7、低 16」，逐条实数高 0、中 11、低 12（中：V01/V02/V04/V07/V09/V15/D01～D05；低：其余 12 条）。本报告以逐条为准，总中低数相应为 87/127。

### 8.2 高条目全量回读（15 条）

下列条目已逐行回读当前工作区源码，行号与原文均属实，全部保留高严重度并进 P0：

| 条目 | 回读证据（已核） |
| --- | --- |
| 01-T01 | `TodayScreen.kt:405` 三件套、`:610-611`「课表更新失败」+「请检查网络后重试」、`:741`「更新失败」、`:1488/1514/1546` 三式，均与报告一致 |
| 01-T03 | `TodayScreen.kt:600-603`「未绑定教务/去绑定」、`:739`「未绑定」、`:1316-1317` 电费/洗浴裸拼、`:1543` 学习通句、触发条件 `:263-265` `orgArea.isBlank()`，一致 |
| 01-M04 | `TodayScreen.kt:621` 骨架、`:1282-1306` 两格「查看…」副标题且 `onClick` 常挂、`:1474` 纯文字、`:1544`「正在读取缓存」，一致 |
| 03-T1 | `GradesScreen.kt:393-397` Warning 横幅+鉴权钮「登录」、`DetailScreens.kt:436-439`「显示的是上次结果」、`ScreenScaffold.kt:122,149-169` 统一件仅 `HomeworkScreen.kt:700` 在用，一致 |
| 03-M1 | `GradesScreen.kt:377 StateContent`、`DetailScreens.kt:413-414` 转圈块硬切、`AcademicsScreen.kt:89` `week=1`、`:168` 渲染、`:192` 空学期回退「当前学期」、`:299` 通知直插，一致 |
| 04-C3 | `EvaluationScreen.kt:118` 仅写路径句、`:281-285` 错误态仅「重新加载」重试 `refreshCourses`，一致（重试路径 `:115-118` 必再得同句） |
| 05-A01 | `LifeScreen.kt:183,187,191` 三分支 haptics 紧邻同 tone messenger，一致 |
| 08-C01 | `CredentialScreens.kt:117,121,145,147` 两组「？+退出」、`PrivacyScreen.kt:100,103,119,122` 两组无问号全称/缺数据，一致 |
| 08-C02 | `CredentialScreens.kt:267` 电费「绑定/重新绑定」对照 `:228,241,254` 登录组、`:142,145-147,161,163` 退出全套、对照 `ElectricScreens.kt:499-501` 解绑房，一致 |
| 08-C03 | `AccountStatus.kt:70-79` 短档三词、`AccountHealth.kt:45-46` 全文档（Unavailable 透传 detail）、`CredentialScreens.kt:455,461,467` 结论行另写一份且丢 detail，一致 |
| 08-C07 | `AboutScreen.kt:249,258` 直出 `e.message`，一致（同模块 `CredentialScreens.kt:163` 用 `userFacingMessage()`） |
| 09-M1 | `BindElectricScreen.kt:514-517` 选中直清 `pickLevel=null`、`:423-425 closePicker`、`:488-491` 退场回调清理、注释 `:162-163`，矛盾属实；`PrismSnapSheet.kt:138-152` 退场机制一致 |
| 09-M5 | `LoginAcademicScreen.kt:163,168,179,190,195` 手工触觉 5 处、`LoginShowerScreen.kt:170,175,178` 3 处（合计 8）、发码分支 `:130-141` 无触觉、同文件 `:416` messenger 正例，一致 |
| 10-M1 | `PrismMotion.kt:99,102` 210×2、`:105,108` 90×2、`:114,117,118,123,124,127` 240×6、`:113,126` spring 420、`sheetIn:130`、press/entrance `:133-138`，令牌 `:40-46` 无 210/240，一致 |
| 10-M2 | `PrismMotion.kt:130 sheetIn` 420 vs `PrismSnapSheet.kt:77 SnapSpring` 333，进场 `:138` 与吸附 `:189-193` 分用，`PrismGpaRuler.kt:86` 借用，一致 |

### 8.3 中低条目抽查（20 处，均属实）

02-V01（`TimetableScreen.kt:575`「课程表」）、02-V15（`FreeClassroomsScreen.kt:296` 读屏名改写，及 `PrismRefreshButton.kt:26-27` 契约）、02-D01（`FreeClassroomsScreen.kt:363-364` 210/90 且缓动与 tab 规格不一致，与 10-M1 互证）、03-T9（`GradesScreen.kt:862`「挂科」vs `GradeScale.kt:11`「不及格」）、03-M2（`GradesScreen.kt:632` 瞬时 `rotate`）、04-C9（`CourseSelectScreen.kt:128`「课程 $i」）、04-C12（`AffairsScreens.kt:279,444` 手拼「去登录」vs `:281,480` 组件）、05-C01（`ElectricScreens.kt:185`「¥ 」带空格 vs `LifeScreen.kt:303` 不空格）、05-C05（`LifeScreen.kt:307` 无阈值 vs `ElectricScreens.kt:723,769` 同屏双说）、06-T01（`ShowerComponents.kt:359-362`「预约/洗浴」vs `ShowerDeviceScreens.kt:350-352`「使用中/已预约/故障/维护」）、06-T09（`ShowerReservationScreen.kt:93`「已过期」）、07-V1（`HomeworkScreen.kt:421,536` 已过期/已截止同屏）、07-M4（`HomeworkScreen.kt:225-228` 双 padding，组件侧 `PrismSkeleton.kt:127` 已核）、08-C13（`AboutScreen.kt:461,464` 开放源代码/开源许可）、08-C17（`HelpScreen.kt:330-331` 离群空态）、09-W4（`LoginAcademicScreen.kt:219,247` 教务系统/教务同页双名）、09-W10（`BindElectricScreen.kt:170` `length>=6` 无门槛提示）、10-C4（`WidgetSnapshot.kt:154` 无空格连字符节次）、10-M3（`PrismAnimatedText.kt:46-47` 裸 160）、骨架内边距（`PrismSkeleton.kt:127`）。

### 8.4 全仓 grep 复核（本汇总新增核查）

- 触觉：`haptics.(success|warning|error)` 页面直调 24 处，已在 S01 全部分类列明（双响 11 / 单触 12 / Info 特殊 1）；连同宿主合法 3 处与注释 2 行共 29 行命中。**汇总更正 2**：10 报告 §5-1 称「直接调用计 29 处」混入了宿主与注释，页面直调实数 24 处；06-M01 对会话页三组「相邻两行」的描述顺序在该文件实际为 messenger 在前、haptics 在后（`ShowerSessionScreens.kt:130-131` 等），组数无误、顺序以源码为准。本汇总另核：`messenger.feedback(` 全仓 0 调用点。
- 横幅：`UiFailureBanner` 调用点仅 `HomeworkScreen.kt:700` 1 处（grep 核），其余手搓点已在 S04 列全；`messenger.*` 调用共 88 处（与 03 报告口径一致）。
- 魔数：页面裸数落点 `FreeClassroomsScreen.kt:363-364`、`AboutScreen.kt:168` 3200、`ElectricBarChart.kt:215` 延迟式，基线内 PrismSpec/SnapSheet/AnimatedText/RefreshButton/Dialog 等已在 S08/§3.2 列全。
- 加载：`PrismRefreshContainer` 调用点 3 处（课表/教务/事务）、直用原生 `PullToRefreshBox` 2 处（今日/生活），与 S09 一致；`PrismLoadingBlock` 与 `PrismSkeletonList` 落点见 S03。
- 破坏性对话框 `destructive=true` 共 8 处，已在 S05 列全（洗浴结束/取消排队、电费解绑、隐私两处、凭证两处、放弃填写守卫）。

### 8.5 汇总裁定（非更正，口径冲突拍板）

- 句末句号：06-T07（横幅带句号判分叉）与 01-T13（长句横幅应补句号）冲突，本报告按「长短句型」统一（§4.1），06-T07 两处横幅依此改判合规，条目保留在第 5 节索引中不删除（定性由汇总覆盖）。
- 加载省略号：01-T12 建议「两处统一无省略号」与 02-V05「绑定动画指示」规则冲突，本报告采后者（§4.1）；`TodayScreen.kt:1474` 带省略号据此合规。
- 「查看全部/收起」：01-T07 与 05-C15 的对称派建议被采纳为页内展开定版，作业页计数式「查看全部通知（还有N条）」改「展开全部（还有N条）」并补收起。

### 8.6 自查记录

- 第 4 节覆盖校验：P1 批次条目并集与中严重度 87 条逐一对账、P2 批次并集与低严重度 127 条逐一对账（对账缺口为零，方法见交付前脚本复核记录于会话）。
- 随机回读本报告引用的 5 处源码行号：`TodayScreen.kt:610-611`、`GradesScreen.kt:393`、`BindElectricScreen.kt:514-517`、`PrismMotion.kt:99-130`、`LifeScreen.kt:339-341`——与 §3/§3 引用一致。
- 未改动任何分报告与代码文件；本文件为唯一写入。
