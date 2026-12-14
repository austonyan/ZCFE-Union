---
title: 07 作业模块 UI 文案与动效统一性审计
date: 2026-12-10
status: 已完成
tags:
  - 审计
---

# 07 作业模块 UI 文案与动效统一性审计

## 1. 审计范围

- `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt`（936 行，11 个 `@Composable`，另含 `deadlineBadgeLabel/deadlineBadgeSpoken/homeworkGroups/previewNotices` 等纯函数）
- `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkLoginScreen.kt`（304 行，1 个 `@Composable`）
- 合计 1240 行。下文以 `HS` 指 HomeworkScreen.kt 全路径、`HL` 指 HomeworkLoginScreen.kt 全路径（均在 `app/src/main/java/com/union/campus/ui/screens/homework/` 下）。
- 基线（只作对照，不计入本模块问题数）：`ui/prism/PrismMotion.kt`（`PrismMotion` 时长令牌 Fast=140/Quick=180/Standard=220、`springSmooth/springSnappy`、`rememberPrismMotion` 关闭动效退化 `snap`）、`PrismTokens.kt`、`PrismPress.kt`、`PrismMessenger.kt`（触觉唯一播放点约束）、`PrismDialogActions.kt`、`PrismScreenState.kt`（`PrismRefreshContainer`、默认空态标题「暂无数据」）、`PrismSkeleton.kt`（`PrismSkeletonList` 内部已带横向 16.dp 内边距）。
- 对照搜索范围：全仓 `app/src/main/java` 的同类文案与动效写法（登录校验、展开箭头、骨架调用、外链失败反馈等），引用均给文件:行号。
- 结论计数：文案问题 11 条（中 2、低 9），动效问题 10 条（中 3、低 7），无高严重度条目。

## 2. 文案问题表

| 编号 | 问题（原文与出现位置） | 类型 | 对照依据（全仓主流/基线） | 严重度 | 建议统一写法 |
| --- | --- | --- | --- | --- | --- |
| V1 | 同一「逾期未交」状态三名并存：分组桶 `HS:421` `"已过期"`、徽标 `HS:536` `"已截止"`、读屏 `HS:550` `"已过截止时间"`。Hero 用 `countdownText` 显示「已截止…」（`HS:360` 调 `domain/XxtHomework.kt:152`）——同屏分组头显「已过期」、徽标显「已截止」指同一批作业 | 术语 | 领域倒计时统一用「已截止」：`domain/XxtHomework.kt:152` `"已截止 $text"`；`data/repo/TodoRepository.kt:356-357` 注释亦定「文案由页面重算成『已截止』」。「已过期」在全仓是内容/预约过期语境（`ui/common/ExpiredDetailScreen.kt:25`「内容已过期」） | 中 | 分组桶改「已截止」；读屏保留全称风格可改为「已截止」或「已过截止时间」二选一后全仓（页面+提醒）共用 |
| V2 | 「已完成」状态多名：徽标 `HS:533` `"已交"`、分组 `HS:422` `"已交"`、读屏 `HS:549` `"已提交"`、行副标题直出平台原文 `HS:452-455`（如「已批阅」「已评分」，词表见 `domain/XxtHomework.kt:89`）、展开详情再列 `HS:499` `"状态：${item.status}"` 与副标题重复 | 术语 | 可见徽标与分组头本身一致（已交），分歧在读屏与副标题两处；平台原文在领域注释中定位为「展示兜底」（`domain/XxtHomework.kt:14-15`），不应与自有状态词并列在同一行 | 低 | 读屏改「已交」与徽标对齐；行副标题只留课程名（与 `HS:456-457` 非已交分支一致），平台原文状态只在展开详情 `HS:499` 出现一次 |
| V3 | 倒计时在同屏三套格式：可见徽标无空格 `HS:537` `"不足1分"`、`HS:538` `"${minutesLeft}分钟"`、`HS:539` `"${remainHours.toInt()}小时"`、`HS:540` `"${…}天"`；读屏带空格且单位变长 `HS:551` `"剩余不足 1 分钟"`、`HS:552-554` `"剩余 … 分钟/小时/天"`；分组头带空格 `HS:417` `"24 小时内"`、`HS:418` `"3 天内"`；Hero 经领域函数带空格 `domain/XxtHomework.kt:147-150`。另「不足」（徽标/读屏）与领域 `domain/XxtHomework.kt:150` `"不到 1 分钟"` 用词不一，`HS:544` 注释自称读屏「必须和可见文字一致」实际不一致 | 数字与单位格式 | 全仓计数类写法主流带空格：`HS:686`「未交 N」、领域提醒 `domain/XxtHomework.kt:185` `"${bucket} 小时内截止"`、Hero 本文件 `HS:360` 同屏即带空格学习 | 中 | 定一套：可见徽标若因 44.dp 宽度必须紧缩，至少统一（空格或无空格）与「分钟」全称，并把「不足/不到」统一一词；读屏与可见文字逐字对齐（注释 `HS:544` 的承诺要真正成立） |
| V4 | 字段校验缺「请」：`HL:128` `"输入学习通手机号或学号"`、`HL:129` `"输入学习通密码"`（无句号、全仓登录页亦无句号，此点一致） | 语气/第二人称 | 同族登录页全用「请输入…」：`onboarding/LoginAcademicScreen.kt:143-145`、`onboarding/LoginShowerScreen.kt:118,150,152-153`、`onboarding/BindElectricScreen.kt:315,340` 共 6 处 | 低 | 改「请输入学习通手机号或学号」「请输入学习通密码」 |
| V5 | 同一去向动词混用「绑定/登录」：入口卡按钮 `HS:296` `"绑定学习通账号"`、副标题 `HS:196` `"未绑定账号"`，落地页标题 `HL:164` `"登录学习通"`、主按钮 `HL:285` `"登录学习通"`、跳过 `HL:292` `"稍后绑定"`、成功提示 `HL:145` `"已登录学习通"`、鉴权失败按钮 `HS:239` `"重新登录学习通"`。点「绑定」进到标题为「登录」的页 | 术语/按钮动词 | 仓内绑定态本身用「未绑定」一词（`me/AccountStatus.kt:71,75`），但登录动作统一称「登录」；共用组件默认标签 `ui/common/GoLoginButton.kt:18` `"去登录"`，其余调用方（`study/TimetableScreen.kt:772`、`study/GradesScreen.kt:382` 等）均用默认，本模块是仅有的两处覆盖（`HS:239,296`），且失败横幅内同类动作又叫「重新登录」（`ui/common/ScreenScaffold.kt:163`） | 低 | 入口与落地页统一一词：要么全称「登录学习通」（绑定态仅副标题表达），要么入口按钮明示绑定、页内保留登录并在卡上说明二者关系；鉴权按钮与横幅「重新登录」对齐为同一标签 |
| V6 | 不可见文案两处：① `HS:140` `UiState.Empty("未绑定学习通")` 的 hint 从不渲染——`HS:221` `!bound` 分支先行，兜底 `HS:256` 亦只渲染无参 `BindHomeworkCard`，hint 被丢弃；② `HS:391` `"这里还没有作业"` 永不出现——调用门 `HS:727` 仅 `visible.isEmpty()` 时进入，`showAll` 时 visible 即 items，空时必命中 `HS:389` 第一分支 | 空状态话术/死文案 | 同文件 `HS:388` 注释自述只分两档语义（无作业 / 未交清空），第三档与注释矛盾 | 低 | 删除两处死文案；① 若需保留空态 hint 通道应让兜底分支真正消费 `s.hint`，② 直接移除 |
| V7 | 同句标点自相矛盾：`HS:350` `"部分内容未同步，结果可能不完整"`（无句号，Hero 副行）与 `HS:403` `"部分内容未同步，结果可能不完整。"`（有句号，空态脚注）——同一句话一处带、一处不带 | 标点 | 本模块正文句主流带句号：`HS:400`「已同步课程，课程内暂无作业。」、`HL:297`「…可稍后再试。」 | 低 | 两处统一（建议带句号，与 `HS:403` 及脚注体例一致） |
| V8 | 说明文案两文件复制且信息漂移：提醒句在 `HS:288-289` 与 `HL:202` 逐字重复（`提醒需在「我的 → 提醒中心」开启总开关和作业提醒，并允许系统通知。`，两处一致但双份维护）；「只读」承诺一处 `HS:288`「只读，不改学习通数据。」、一处 `HL:216`「只读同步 · 登录凭证仅加密保存在本机」——登录页（真正要填密码处）缺「不改数据」、绑定卡缺「凭证加密」 | 同一提示多页措辞/硬编码重复 | 仓内已有单点文案先例：`life/LifeScreen.kt:54` 注释「卡片与刷新提示共用一句，两处不能各说各话」 | 低 | 提醒句与「只读」承诺抽为本模块共享常量/助手（或共享组合卡头部），两处引用同一份，避免改一处漏一处 |
| V9 | 同一截止时间三种呈现：Hero `HS:365` `"截止 ${formatDeadline(…)}"`、行尾 `HS:466-467` 裸日期无前缀、展开详情 `HS:497` `"截止时间：${…}"`；展开详情内时间格式不统一——`HS:502` `"开始时间：${item.startRaw}"` 直出原始 `MM-DD HH:MM`（源头 `data/repo/XxtParse.kt:148`），与同列 `HS:497` 的完整日期（`formatDeadline`，领域约定 `domain/XxtHomework.kt:133`）不同；`HS:501` `"总分：${item.fullScore}"` 裸数字无单位（源头 `data/repo/XxtParse.kt:159` 只截数字，与同文件 `162` 行得分带「分」不对称） | 数字与单位格式/标签 | 同列其余标签均「名：值」全角冒号（`HS:495-502`、`HS:904-906`），唯行尾裸日期例外 | 低 | 行尾补「截止」前缀或三处统一其一；`startRaw` 走与截止同一格式化（补年份），`fullScore` 补「分」或在领域层保留单位 |
| V10 | 同步失败固定句无后续引导：`HS:157` 与 `HS:182` 两处兜底均为 `"作业同步失败"`（整页 Failed 时下方有重试按钮，基本可达；但 Toast/横幅语境下无「怎么办」） | 错误/失败提示 | 主流失败句带重试引导：`study/AcademicsScreen.kt:137`「刷新失败，请稍后重试」、`today/TodayScreen.kt:405`「刷新失败：…请稍后重试」、`study/TimetableScreen.kt:730`「课表加载失败，请稍后重试」 | 低 | 兜底句统一为「作业同步失败，请稍后重试」（整页保留重试按钮时亦可读） |
| V11 | 部分同步错误的两种播报互相打架：Toast `HS:168-171` `messenger.info("同步结束 · N 条同步错误（…）")` 用 info 语气；横幅 `HS:714-718` 标题 `"N 条同步错误"`、正文 `take(2).joinToString("；")` 后以 `HS:717` `"；等"` 收尾，渲染为「错A；错B；等」悬空「等」，且不给剩余条数 | 错误/失败提示、标点 | 同类「还有 N 条」显式计数是本模块自身写法（`HS:837`）；横幅 tone 为 Warning（`HS:718`），与 Toast 的 info 对同一结果语气不一致 | 低 | 统一语气（Warning），正文改为「错A；错B；等 N 条错误」显式计数或仅列首条加「等 N 条」，去掉悬空「；等」 |

字符串硬编码说明：两文件全部文案为界面层硬编码字符串，全仓 `java` 源码检索 `stringResource(/R.string.` 为 0 命中——硬编码是本仓既定约定而非本模块偏差，不列为问题（见跨页疑问 Q10）。

## 3. 动效问题表

| 编号 | 问题（参数原文与出现位置） | 类型 | 对照依据（基线/主流） | 严重度 | 建议统一写法 |
| --- | --- | --- | --- | --- | --- |
| M1 | 展开箭头瞬时翻转：`HS:482` 与 `HS:891` 均为 `.rotate(if (expanded) 180f else 0f)`，无动画 spec——图标瞬间跳 180°，而同行展开内容以 `animateContentSize(motion.tween(PrismMotion.Quick))`（180ms，`HS:758-759,813-814`）缓动，箭头与内容节奏脱钩（共 2 处：作业行、通知行） | 展开收起/按压反馈 | 已落地的标准写法：`me/HelpScreen.kt:402-406` `animateFloatAsState(targetValue = if (expanded) 180f else 0f, animationSpec = motion.spec(PrismMotion.springSmooth()))` + `HS` 同款语义 `已展开/已收起`（`HelpScreen.kt:422-424` 与 `HS:487,896` 一致），且自动尊重减少动效（`PrismMotion.kt:161-171` snap 退化）。注：`study/GradesScreen.kt:632` 有同款瞬时 rotate，属仓外同类问题，汇总时一并核对 | 中 | 两处箭头改 `animateFloatAsState + motion.spec(PrismMotion.springSmooth())`（对齐 HelpScreen），rotate 读动画值 |
| M2 | 登录成功触觉双响：`HL:144` `haptics.success()` 紧跟 `HL:145` `messenger.success("已登录学习通")`，而宿主会再按 tone 播一次 `success`（`prism/PrismMessenger.kt:111-114`） | 点击后即时反馈/触觉 | 基线明文约束：`PrismMessenger.kt:62-67` 与 `120-126`「页面不要再自己调 `haptics.success()/warning()/error()`，否则同一次结果会响两遍」；同族登录页均只触觉一次：`LoginAcademicScreen.kt:163-164`（`haptics.success()` 后 `onNext()`，无 messenger）、`LoginShowerScreen.kt:170-171`。本模块错误路径 `HL:150,155` 的 `haptics.error()` 配内嵌 `formError`（无 messenger）属单次，不在此列；`HS` 内同步成功只发 messenger（`HS:166,168`）是正例 | 中 | 删除 `HL:144` 手动触觉，成功触觉只留 messenger 一条出口 |
| M3 | 表单错误瞬时插入：`HL:268-277` `formError?.let { Text(…liveRegion…) }` 直接进出组合，把下方按钮瞬间顶开，无入场动画 | 加载与错误反馈 | 同族登录页共用已动画化组件：`onboarding/OnboardingIntro.kt:52-63`「出现时淡入并轻微上移」`animateTo(1f, motion.tween(PrismMotion.Quick))`，调用方 `LoginAcademicScreen.kt:392-394`、`LoginShowerScreen.kt:301` | 低 | 本页错误改用 `OnboardingError`（或同款 Animatable 淡入+上移 Quick），保留现有 polite liveRegion |
| M4 | 骨架屏双倍横向内边距且形状不匹配：`HS:225-228` 调用 `PrismSkeletonList(rows = 5, modifier = …padding(horizontal = 16.dp))`，而组件内部 `prism/PrismSkeleton.kt:127` 已有 `.padding(horizontal = 16.dp)`，实际左右各 32.dp；Ready 内容为 16.dp（`HS:661`），加载→就绪宽度跳变。且默认 `showHero/showMetricRow = true`（`PrismSkeleton.kt:117-118`）多出双指标行，本页真实结构无指标行（Hero+筛选+分组） | 页面进入转场/加载反馈 | 主流调用不叠横向边距：`ui/common/ScreenScaffold.kt:199-202`「仅 padding(top = 8.dp)」、`today/TodayScreen.kt:621`、`life/ElectricScreens.kt:172` 仅 `fillMaxWidth()`；`life/ShowerScreens.kt:1014` 示范按结构关 `showHero = false` | 低 | 去掉调用方横向 padding；按真实结构设 `rows` 与 `showMetricRow = false`（或按结构定制），使骨架与列表同宽 |
| M5 | 分阶段同步进度未接通：页面只发静态 `HS:145` `"正在同步作业…"` 并在 Hero 以单行省略展示（`HS:372-375`）。仓库明明逐阶段回调 `data/repo/XxtRepository.kt:172`「正在获取课程列表…」、`:180`「正在同步 i/n · 课程名」、`:247`「正在补全截止时间 · 标题」，但页面走 `HS:148` `repo.snapshot(refresh)`，其实现 `XxtRepository.kt:155-162` 直接 `sync()`（默认 `onProgress = {}`，`:165`），回调被吞；全仓另一调用方 `work/XxtHomeworkWorker.kt:34` 同样不传 | 加载反馈 | 仓库已提供分阶段进度接口（`XxtRepository.kt:165,172,180,247`），页面侧仅静态文案，长同步全程不变；重试时（Failed 态）Hero 又不在场，`progress` 无处显示，仅剩刷新按钮旋转 | 中 | `snapshot` 增加进度回调透传（或页面改调 `sync(onProgress)`），Hero 展示阶段文案；Failed/Loading 态也要有可见进度出口（与 M4 一并） |
| M6 | 外链点击失败静默：`HS:519` `openExternalLink(item.url)` 未传 `onFailure`，默认空实现（`ui/common/ExternalLinks.kt:25`），无可用浏览器等失败时按钮无任何反馈 | 点击后即时反馈 | 其余 4 个调用方均传失败反馈：`me/HelpScreen.kt:377-379`「无法打开反馈页面」、`life/ElectricScreens.kt:156,546`「无法打开充值页面」、`me/AboutScreen.kt:177`、`LoginAcademicScreen.kt:415-417`「找回密码页面未打开，可重试」 | 低 | 传 `onFailure = { messenger.error("无法打开作业页面") }` 与他页对齐 |
| M7 | `animateItem` 规格三连复制 7 处：`HS:669-673, 704-708, 719-723, 732-736, 744-748, 790-794, 852-856` 每处重复 `fadeInSpec = motion.tween(PrismMotion.Quick), placementSpec = motion.springSmooth(), fadeOutSpec = motion.tween(PrismMotion.Fast)`（令牌本身正确、尊重减少动效） | 列表出现动画（可维护性） | 全仓另一 animateItem 页 `today/TodayScreen.kt:569,586,635,659,687,707` 同样逐处写 spec，说明仓内尚无封装——此为本模块内「复制最完整」处，后续调时长需改 7 处易漏 | 低 | 汇总阶段考虑在 prism 层加 `Modifier.prismAnimateItem()` 封装；本模块先抽本地扩展函数收敛 7 处 |
| M8 | 分组列表项 key 含可变条数：标题在 `HS:438` 拼为 `"$title · ${list.size}"`，列表项 key 在 `HS:741` 用 `"group-${group.title}"`——同步后任一组条数变化即整组换 key、重挂载并重播淡入（展开状态因外置保存不丢，但列表闪一下）。同文件通知行 key 是稳定的 `"notice:${notice.noticeId}"`（`HS:810`） | 列表项出现动画 | 同文件内正例：`HS:810` 稳定 id key；Hero/横幅等静态项 key 亦为常量字面量（`HS:664,699,713,728,783`） | 低 | 分组 key 改用不含条数的稳定桶名（如桶 enum 名），条数仅留在标题文案 |
| M9 | 登录主按钮 loading 换字不可见且缺图标：`HL:285` `Text(if (loading) "正在登录…" else "登录学习通")`，但 `PrismButton` 加载时把标签像素 alpha 置 0 只留转圈（`prism/PrismComponents.kt:995-998,1004-1009`），「正在登录…」用户永远看不到（仅读屏可能读到）；按钮亦无前置图标，而同族登录按钮均有 `Login` 图标+静态「登录」：`LoginAcademicScreen.kt:402-404`、`LoginShowerScreen.kt:309-311`（全仓「正在登录」仅此一处） | 加载反馈 | `PrismComponents.kt:995` 注释明示加载时保留标签测宽/播报、隐藏像素；两登录页标签均静态不换字 | 低 | 标签固定「登录学习通」，loading 交给组件转圈（与同族一致）；可补 `Icons.AutoMirrored.Rounded.Login` 前置图标 |
| M10 | 通知「查看全部」单向展开无收起：`HS:832-838` 点「查看全部通知（还有 N 条）」后入口消失、`noticesExpanded` 永不复位（`HS:834` 只置 true），且切换筛选不重置；预览上限逻辑本身有单测口径（`HS:616-628`），此处仅指交互闭环 | 展开收起 | 同类预览展开均为可收起切换：`today/TodayScreen.kt:1466`「查看全部/收起」、`life/ElectricScreens.kt:1195`「展开全部/收起」 | 低 | 入口改切换式（展开后显「收起」，或与筛选切换时重置 `noticesExpanded`），与 Today/Electric 对齐 |

> 已核对且**不构成问题**的动效点（避免汇总误判）：本模块无硬编码毫秒数/`tween/spring` 私自定义参数（检索 `ui/screens/homework/` 仅命中令牌调用：`HS:215-216,670-855` 等共 20 处 tween + 多处 `springSmooth()`）；页面级 `AnimatedContent` 规格与 `StateContent` 逐字一致（`HS:215-216` vs `ui/common/ScreenScaffold.kt:191-194`）；展开详情以纯 `if` 插入 + 父级 `animateContentSize(Quick)`（`HS:758-772,813-827`）与 help 页同构（`me/HelpScreen.kt:350,362`），属仓内主流；`HomeworkLoginScreen` 本体无 motion 调用系因控件内部（`PrismButton`/`PrismTextField`）自带，表单错误除外（见 M3）。

## 4. 做得统一、可作全仓基线的做法

1. **状态转场与减少动效**：`HS:117,215-216` 经 `rememberPrismMotion()` 取规格、Quick 淡入/Fast 淡出，关闭系统动画自动退化 `snap`（`PrismMotion.kt:161-171`）；`contentKey = { it::class }`（`HS:213`）让 Ready→Ready 复用内容树，与 `StateContent` 同一手感（`ScreenScaffold.kt:190-194`）。全模块动效时长/弹簧只走 `PrismMotion` 令牌，零硬编码毫秒。
2. **失败不清空已读内容**：`HS:129-133,698-711` 用统一 `failWith` 契约（`ScreenScaffold.kt:137-142`）——有快照只叠 `UiFailureBanner` 横幅、保留列表位置与展开项（`HS:598-614` 状态外置），无快照才整页 `PrismErrorState`+重试，符合 `PrismScreenState.kt:14-20` 的页面契约。
3. **列表出现动画成体系**：Hero/横幅/错误条/空态/分组/通知/页脚 7 类列表项统一 `animateItem` 三规格（数值见 M7，令牌本身与仓内 animateItem 页一致），展开/收起统一 `animateContentSize(Quick)`（`HS:753,758,807,813`），与 `me/CredentialScreens.kt:231`、`study/DetailScreens.kt:109` 等主流页相同档位。
4. **轻提示语气与主流一致**：`HS:166`「作业已同步」、`HL:145`「已登录学习通」短句无句号，与仓内「已刷新」族（`study/TimetableScreen.kt:554` 等 9 处）同体例；部分成功用 `·` 连接计数，与 `me/PrivacyScreen.kt:111`「已清除业务缓存 · 当前缓存 …」同式。`HS` 侧只发 messenger、不手动触觉，是 M2 的正面对照组。
5. **核心术语大面统一**：「未交/暂无未交作业」与教务页摘要逐字相同（`study/AcademicsScreen.kt:345,349`、`me/HelpScreen.kt:120`）；「截止未知」在 Hero/行尾/分组/领域函数四处同词（`HS:344,420,466`、`domain/XxtHomework.kt:135`）；通知「未读/已读」成对（`HS:788,798,879,906`）；计数「N 条同步错误/N 条未读/N 条」在本模块内量词一致（`HS:169,715,788,837`）；页脚更新时间走共用 `formatUpdatedAt`（`ui/common/UiState.kt:80`）。
6. **登录引导与全仓同族页同构**：跳过按钮「Schedule 图标 + 稍后绑定」抄自 `LoginAcademicScreen.kt:408-411`（其默认值 `skipLabel = "稍后绑定"` 在 `:83`）；通用失败前缀「登录失败：…」与 `LoginAcademicScreen.kt:196`、`LoginShowerScreen.kt:179` 逐字相同；返回守卫走共用 `rememberDiscardInputGuard`（`ui/common/DiscardInputGuard.kt:25-36`「放弃填写？/继续填写」）；提醒中心路径句两文件逐字相同（`HS:288-289`、`HL:202`，一致性好、维护风险见 V8）。
7. **读屏语义与展开状态**：行展开状态 `已展开/已收起`（`HS:487,896`）与 help 页一致（`HelpScreen.kt:422-424`）；徽标读屏数值补「剩余」语境（`HS:544-557`，写法差异见 V3）；表单错误挂字段 + 焦点定位首个错误字段（`HL:104-139`）、服务端错误 polite liveRegion 不抢焦点（`HL:267-277`），与教务登录页字段级校验同思路。

## 5. 跨页疑问（需汇总阶段跨页比对拍板）

- Q1【量词】待交计数本页用「项」：`HS:330`「未交 N 项」，而教务页同一数据用「条」：`study/AcademicsScreen.kt:349,351`「未交 N 条作业」；今日页与待办用「项待交」：`today/TodayScreen.kt:1553`、`data/repo/TodoRepository.kt:156,243`。全仓存在「条作业」与「项作业待交」两套，汇总需定一词并回改其一（本页 `HS:686,691` 筛选标签无量词不受影响）。
- Q2【部分同步】同一 `errors.isNotEmpty()` 条件，教务页短句「同步不完整」`AcademicsScreen.kt:345`（且 `me/HelpScreen.kt:121` 文档化为既定提示），本页长句「部分内容未同步，结果可能不完整」`HS:350,403`。汇总需二选一并同步改 Help 文档口径。
- Q3【鉴权失效】失效文案有两版并经本页 `:178` 直出用户：`data/remote/xxt/XxtClient.kt:185`「学习通会话已失效」vs `data/repo/XxtRepository.kt:143`「会话已失效，请重新登录学习通」（另有 `:132`「还没有绑定学习通账号」走 AuthExpired 通道）。汇总需统一失效句，本模块 `HS:239` 按钮标签随之对齐。
- Q4【未知截止】页面/领域函数用「截止未知」（`HS:344,420,466`、`domain/XxtHomework.kt:135,139`），新作业提醒通知用「未获取到截止时间」`domain/XxtHomework.kt:231`；另 `HS:456`「课程名称未知」为全仓单例。汇总定「未知」系列词表（页面 vs 系统通知可否各一套）。
- Q5【下拉刷新】本页列表只有顶栏刷新按钮（`HS:199-203`），无下拉。统一容器已存在（`PrismScreenState.kt:76-89`，注释 `:71-73`「顶栏与下拉共用同一个 refreshing」），但全仓仅 5 页采用（`today/TodayScreen.kt:542`、`life/LifeScreen.kt:201` 直用 PullToRefreshBox；`study/TimetableScreen.kt:562`、`study/AcademicsScreen.kt:152`、`study/AffairsScreens.kt:106` 用容器）。是否要求全部列表页补下拉、或仅首页类补，需汇总统一决策后再回改本页。
- Q6【展开箭头】M1 的标准写法（help 页动画箭头）与瞬时写法（本页+`study/GradesScreen.kt:632`）并存，全仓展开箭头最终统一哪一档，需汇总时连 Grades 页一并定。
- Q7【验证码提示】同义句两版：`HL:297`「应用内暂无输入入口，可稍后再试。」vs `me/HelpScreen.kt:129`「应用内没有输入入口，请稍后再试。」汇总定稿后两处同步。
- Q8【去登录标签】同一去向三标签：组件默认「去登录」`ui/common/GoLoginButton.kt:18`（其余页面均用默认）、本页「重新登录学习通」`HS:239`、失败横幅「重新登录」`ui/common/ScreenScaffold.kt:163`。是否收敛为「去登录/重新登录」二档（空态 vs 失效），汇总拍板。
- Q9【配色瞬时切换】Hero 紧急配色 `HS:323-324`、徽标配色 `HS:563-576` 为瞬时换色；仓内有 `animateColorAsState` 先例（`me/AccountStatus.kt:224-225` 用 `motion.tween(PrismMotion.Standard)`）。跨越 6 小时阈值时是否要求过渡，单模块体感弱，汇总时统一口径。
- Q10【字符串资源】全仓无 `stringResource`（检索 0 命中），硬编码即约定；是否引入资源、或至少把跨页重复句（V8、Q2、Q7）抽为共享常量，需全仓层面决策，本模块不单列问题。
