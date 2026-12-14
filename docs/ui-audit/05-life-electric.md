---
title: 05 生活与电费 — UI 文案与动效统一性审计
date: 2026-12-10
status: 已完成
tags:
  - 审计
---

# 05 生活与电费 — UI 文案与动效统一性审计

## 1. 审计范围与方法

只审计以下 4 个文件（路径相对 `app/src/main/java/com/union/campus/`，下文缩写即指全路径）：

| 缩写 | 文件 | 行数（wc -l） |
| --- | --- | --- |
| LS | `ui/screens/life/LifeScreen.kt` | 420 |
| LSC | `ui/screens/life/LifeServiceCard.kt` | 139 |
| ES | `ui/screens/life/ElectricScreens.kt` | 1228 |
| EBC | `ui/screens/life/ElectricBarChart.kt` | 457（末行无换行，文本共 458 行） |

合计约 2244 行。注意 ES 前 362 行实际是洗浴钱包/消费记录（`WalletScreen`、`ShowerOrdersScreen`），因文件在清单内一并审计，与 06 模块汇总时需去重。

基线对照文件（只作对照，不计入问题数）：`ui/prism/PrismMotion.kt`、`PrismTokens.kt`、`PrismPress.kt`、`PrismMessenger.kt`、`PrismDialogActions.kt`、`PrismScreenState.kt`、`PrismSkeleton.kt`，另核对了 `PrismComponents.kt`、`PrismControls.kt`、`PrismSegmented.kt`、`PrismAnimatedText.kt`、`ui/common/ScreenScaffold.kt`（`StateContent`/`UiFailure`）、`ui/common/UiState.kt`（`formatUpdatedAt`）、`domain/ElectricStats.kt`、`domain/ElectricLowState.kt`、今日页 `TodayScreen.kt` 等全仓主流写法。

结论速览：文案问题 19 条（高 0 / 中 8 / 低 11），动效问题 8 条（高 1 / 中 3 / 低 4）。最集中的是电量/金额的数字与单位格式（C01–C04）、低电量与错误/刷新失败措辞（C05–C07）、以及刷新触觉双响（A01）。

## 2. 文案问题表

| 编号 | 问题类型 | 证据（文件:行号 + 原文） | 对照依据 | 严重度 | 建议统一写法 |
| --- | --- | --- | --- | --- | --- |
| C01 | 数字与单位格式：`¥` 后空格有无、金额小数位分裂 | 洗浴钱包侧带空格且用服务端原始字符串：ES:185 `余额 ¥ ${w?.balance}`、ES:188 `可用 ¥ … · 押金 ¥ …`、ES:189 `赠送 ¥ $it`、ES:218 `¥ ${o.amount}`、ES:328 `¥ ${it.amount}`（共 6 个 `¥`）。电费侧不带空格且统一 `%.2f`：LS:303 `约 ¥${ElectricStats.formatMoney(todayCost)}`、ES:715 `单价 ¥${…}/度 · 剩余估值 ¥${…}`、ES:792/840/915/1127（×2）/1216（共 9 个 `¥`） | 同文件内两侧即不一致；格式化入口唯一：`domain/ElectricStats.kt:43` `String.format(Locale.CHINA, "%.2f", value)`。全仓 `¥` 仅出现在本模块文件（另见 `PrismRecordTable.kt:41` 注释示例 `¥ 0.5` 带空格），无外部主流可依，须模块内自统一 | 中 | 全模块统一为 `¥` 后不空格、金额走 `formatMoney` 两位小数；钱包原始金额若无法解析为数值则保留原样但去掉空格（小数位见 §5 存疑 1） |
| C02 | 同一概念（单价）三种写法 | LS:304 `单价 ${b.price} 元/度`（原始字符串、无 `¥`、`元/度`）；ES:715 `单价 ¥${ElectricStats.formatMoney(price)}/度`；ES:792 `按 ¥${ElectricStats.formatMoney(price)}/度估算` | 同一 `balance.price` 经 `ElectricStats.unitPrice`（`ElectricStats.kt:12`）解析后在 ES 侧统一为 `¥x.xx/度`，LS 侧绕过解析直拼原文 | 中 | 只保留 ES 写法 `单价 ¥{formatMoney(price)}/度`，LS 改走同一助手函数 |
| C03 | 度数：原始字符串与 `%.1f` 混用、小数位跳变 | 原始直拼：LS:299 `${b.kwh} 度`、LS:302 `${b.todayUse…} 度`、ES:711 `${b.kwh} 度`、ES:713 `今日 ${b.todayUse…} 度`、ES:1213 `${d.use} 度`、ES:1214 `剩余电量 ${d.balance} 度`。格式化：ES:840 `formatKwh(weekTotal)`、ES:1118/1125/1138 `formatKwh(…)`、EBC:75 默认 `ElectricStats.formatKwh` | `ElectricStats.kt:45` 定义 `formatKwh = "%.1f"`；同一电费页内卡片原始值（ES:711）与下方合计格式化值（ES:840）并存，用户会看到 `12.345 度` 与 `12.3 度` 两种精度 | 中 | 可解析的度数统一走 `formatKwh`（1 位小数）；解析失败回退 `—`；原始字符串仅作模型层存疑对照（`domain/Models.kt:345-347`） |
| C04 | 图表数值后缀：数字与单位间无空格、费用模式用裸 `元` | EBC:135 `峰值 ${valueFormat(actualMax)}$valueSuffix`、EBC:142 `${activeBar.label} · ${…}$valueSuffix`、EBC:281 `${valueFormat(bar.value)}$valueSuffix`、读屏汇总 EBC:319/322/326 同样无空格；后缀在 ES:826/860/1178 定义为 `"元"`/`"度"`，费用模式实际显示 `峰值 12.34元` | 模块其余所有度数/金额均带空格或带 `¥`：LS:299 `度` 前空格、ES:840 `… 度 · 约 ¥…`、ES:915 `¥${formatMoney}`。图表是全模块唯一「数字直贴单位」处 | 中 | 图表标签统一 `数字<空格>单位`，与卡片一致；费用模式改显示 `¥{formatMoney}` 而非裸数字+`元`（或标题注明「单位：元」） |
| C05 | 低电量措辞：生活页孤例 + 同屏重复 | LS:307 `剩余电量偏低 · 及时充值`（无阈值数字）。电费页 ES:723 与 ES:769 均为 `剩余电量低于 $lowThreshold 度`，且两者在 `isLow` 时同屏出现（卡片状态行 + 下方横幅标题各说一遍） | 全仓主流均为阈值式：`data/repo/TodoRepository.kt:274`、`work/ReminderWorker.kt:42` 均为 `剩余电量低于 $threshold 度`；`domain/ElectricLowState.kt:15` `低于 $threshold 度时每天 20:00 提醒`；设置页 `RemindersScreen.kt:393` `剩余电量低于该值时提醒…` | 中 | 生活页改 `剩余电量低于 $lowThreshold 度`（模块内已占 2/3）；电费页卡片状态行与横幅二选一保留，避免同句同屏重复（横幅保留动作「充值」） |
| C06 | 错误前缀动词不一致、部分失败丢原因 | ES:141 `钱包加载失败：${…}`、ES:264 `消费记录加载失败：${…}`、ES:461 `电费加载失败：${…}` 为主流式；但 ES:491 `电量加载失败：${…}`（同一电费页另一条查询用「电量」）；ES:1019 `用量获取失败：${…}` 为全模块唯一「获取失败」；LS:89、LS:126 `SourceState.Failed("账号状态读取失败")` 直接丢弃底层异常原因 | 主流为 `<对象>加载失败：${e.userFacingMessage()}`：本模块 ES:141/264/461 自身即主流；仓外 `ui/screens/life/ShowerScreens.kt:189` `洗浴加载失败：…`、`study/CourseSelectScreen.kt:144` `选课加载失败：…` 同式 | 中 | 统一 `<对象>加载失败：<原因>`；ES:491 改 `电费加载失败：`（与同页 ES:461 一致）、ES:1019 改 `用量加载失败：`；LS:89/126 补 `：${error.userFacingMessage()}`（注意脱敏，与其它处一致即可） |
| C07 | 刷新失败保留旧数据的文案三套 | ES:753 `本次刷新失败，仍显示 ${TimeText.dateTime(b.fetchedAt)} 的数据`（电费首页内联小字）；ES:1102 横幅标题 `刷新失败，仍显示上次结果`（用量明细）；LS 侧无内联说明、仅靠闪信结论 LS:188 `部分数据未更新` / LS:192 `刷新失败：…` | 全仓统一横幅标题定义在 `ui/common/ScreenScaffold.kt:122`：`刷新失败，显示上次内容` / 鉴权版 `登录已失效，显示上次内容`；同式见 `study/DetailScreens.kt:436` `刷新失败，显示的是上次结果`、`study/GradesScreen.kt:393` `刷新失败，显示上次成绩`（对象名可变、句式不变） | 中 | 两页统一为 `刷新失败，显示上次{余额/用量}` 句式，电费首页保留时间戳作第二行 `· {时间} 数据`；通道差异见 A02 |
| C08 | 术语：同一电量数值四种叫法 | 量名在同一数据上轮换：「余额」LS:257 `正在读取余额`、LS:276 `余额读取失败`；「电量」ES:491 `电量加载失败：`、ES:688 `暂无电量数据`；「剩余电量」ES:709 卡片标题 `剩余电量`、LS:307 `剩余电量偏低`；页面名「电费」LS:256、ES:605 页标题 `电费` | 模块自身最新/最完整处为 ES:709 `剩余电量` 与全仓待办/通知的 `剩余电量低于…度`（`TodoRepository.kt:274`、`ReminderWorker.kt:42`）；「电费」在仓内只作页面/服务名（`widget/…LifeWidget.kt:136` 低电胶囊亦配电费数值） | 中 | 数值统一叫「剩余电量」，「电费」仅作页面/入口名；加载/失败对象名统一「剩余电量」（与 C06 合并改 ES:491） |
| C09 | 按钮动词：同一绑定入口三种叫法 | 同一回调 `onOpenBind` 三种标签：ES:620 菜单 `添加房间`、ES:685 与 ES:1072 按钮 `绑定房间`、ES:527 解绑成功闪信动作 `重新绑定` | 仓内绑定页主流为 `绑定房间`（`onboarding/BindElectricScreen.kt:708`）；`重新绑定` 仅在「已绑定语境」出现（`me/CredentialScreens.kt:267` 按绑定状态在 `重新绑定`/`绑定` 间切换） | 低 | 入口统一 `绑定房间`；仅解绑成功后的闪信动作保留 `重新绑定`（语境成立）；菜单 ES:620 改 `绑定房间` |
| C10 | 术语：用量查看入口四种叫法 | ES:735 按钮 `查看用量`、ES:876 行标题 `用量明细`（副标题 ES:877 `查看每日用量与费用估算`）、ES:1026 页标题 `用量明细`、ES:1191 分区标题 `每日明细`；另 ES:799 分区标题固定 `用量趋势`（费用模式下内层标题已切换为费用，见 ES:802） | 目标页页标题 ES:1026 `用量明细` 是最稳定的一种；「查看…」为主流入口动词式（本模块 ES:206 `查看全部`） | 低 | 入口统一 `用量明细`（动词需要时 `查看用量明细`）；ES:1191 `每日明细` 与 ES:799 `用量趋势` 二选一命名同一明细区，避免三名并存 |
| C11 | 空状态话术：同义「暂无…数据」四版 | ES:688 `暂无电量数据`（电费无数据）、ES:816 `暂无每日用量数据`（首页近7天图空）、ES:1089 `暂无用量数据`（用量页空）、EBC:82 `暂无用量数据`（图表组件兜底）、EBC:315-317 读屏兜底 `柱状图，暂无数据`（三处 return 同一句） | 全仓通用默认空态为 `暂无数据`（`ui/prism/PrismScreenState.kt:51`、`ui/common/ScreenScaffold.kt:177`），具体页在此之上加对象名；本模块 `暂无消费记录` 两处（ES:211/310）即为正确范例（同名词语境一致） | 低 | 空态统一 `暂无{对象}数据`：电量→`暂无剩余电量数据` 或随 C08 定稿；周图与用量页统一为 `暂无用量数据`（删 ES:816 的「每日」或反之全仓同步） |
| C12 | 未绑定引导副标题两版 + 刷新归零提示孤例 | ES:681 与 LS:269 同为 `绑定本人宿舍后查看余额与用量`，但 ES:1066 为 `绑定本人宿舍后查看每日用量与费用估算`；LS:181 `请先绑定账号`；ES:1076 `先到「生活 → 电费」绑定房间，再回来看每日用量`（全模块唯一「再回来…看」口语顺序句） | 同为「尝试刷新但无数据源」场景，今天页同型代码为 `没有可刷新的数据源，先绑定账号`（`TodayScreen.kt:402`），且 LS:184/188/192 的其余三条与今天页逐字相同（Today:403-405），仅此条分叉 | 低 | 副标题按目标页内容二选一并全模块对齐（电费页与生活卡共用一句、用量页一句）；LS:181 改齐今天页 `没有可刷新的数据源，先绑定账号` |
| C13 | 数字与单位格式：更新时间两种格式且生活页缺失 | ES:761 `更新于 ${TimeText.dateTime(b.fetchedAt)}`、ES:1146 `更新于 ${TimeText.dateTime(updatedAt)}`（模块内两处一致、带全日期）；生活页卡片详情 LS:300-305 无任何更新时间，尽管与电费页同一份 `balance` | 全仓助手 `ui/common/UiState.kt:80` `formatUpdatedAt` 输出 `${TimeText.time(ms)} 更新`（只到时分），经 `PrismScreenState.kt:33 updatedLabel` 供页头使用；模块两页未走该助手、且格式与之不同 | 低 | 模块内统一一种：或全走 `formatUpdatedAt`，或保留 `更新于 {dateTime}` 并在生活卡补同款小字（数据新鲜度对低电量判断尤为关键） |
| C14 | 标点：对话框正文句号有无不一致 | ES:500 `解绑后将无法查看该房间的余额与用量。` 带全角句号；充值弹窗正文 ES:152/542 共用 `ExternalLinks.TopUpTip`（`ui/common/ExternalLinks.kt:18`）`将跳转支付宝官方小程序完成充值，本应用不处理支付密码` 无句号；错误态 hint ES:175/303 长句同样无句号 | 对话框正文主流带句号：`onboarding/BindElectricScreen.kt:437` `…写入当前完美校园账号。`、`:448`、`me/CredentialScreens.kt:118/146` 等均为句号结尾；模块内 ES:500 亦带句号 | 低 | 对话框正文统一以 `。` 结尾：`TopUpTip` 末尾补 `。`（改共享常量、两处 ES 弹窗同时生效）；hint 类短副标题可维持无句号（与仓内主流一致，不必改） |
| C15 | 按钮动词：展开/收起两种命名体系 | EBC:255 `数据表` / `收起数据表`（收起态标签缺动词、不对称）；ES:1195 `展开全部` / `收起`；栈外另有导航义 `查看全部` ES:206 | 仓内同型内联展开为 `收起` / `查看全部`（`TodayScreen.kt:1466`）；本模块 ES:1195 与之只差展开侧措辞，属同体系 | 低 | 内联展开统一 `展开全部`/`收起`（或全仓定稿的 `查看全部`）；EBC:255 收起态改 `展开数据表`，与展开侧对称 |
| C16 | 预计可用天数：不可用时拼出「预计可用 — 天」+ 分隔符不一 | LS:301 与 ES:713 均拼 `预计可用 $days 天`，而 `estimateDays`（LS:412-419）在无数据时返回 `"—"`，实际显示 `预计可用 — 天`；详情行分隔 LS:302-304 用 ` · ` 横排，ES:713-718 用 `\n` 换行 | 同一详情行在两页排版不一致；仓内缺省值占位主流为单独 `—`（如 ES:915 `else "—"`），不会拼进完整句 | 低 | `days == "—"` 时整段省略或改 `预计可用天数暂不可估`；两页详情行统一一种分隔（横排 `·` 或换行） |
| C17 | 措辞：估算值「约」的标注有无不一 | 带「约」：LS:303 `约 ¥${…}`、ES:840 `约 ¥${…}`；不带「约」：ES:715 `剩余估值 ¥${…}`、ES:1127 `估算 ¥${…} · 日均 ¥${…}`、ES:1216 纯 `¥${…}`、ES:786-788 三格费用仅靠 ES:792 脚注 `按 ¥…/度估算` 兜底 | 上述金额同为「用量×单价」估算（`ElectricStats.kt:25 cost`），标注口径应一致；模块内已用「估算」字样者（ES:1127）与仅用「约」者（LS:303）混杂 | 低 | 统一口径：估算金额一律带 `约` 或一律注 `估算`（费用卡保留 ES:792 脚注时首页格内可免） |
| C18 | 字符串硬编码重复：字面量与整段弹窗复制未抽共用 | 充值弹窗整段重复：ES:151-159 与 ES:541-549（标题 `充值`、共用 `TopUpTip`、`去充值`、失败提示 `无法打开充值页面` ES:156/546 全同，仅外链不同）；`暂无电价，暂不估算费用` ES:717/1129；提示 hint ES:175/303 双份；`暂无消费记录`+`洗浴结束后显示账单` ES:211/310 双份；`电费未绑定` ES:681/1065 双份（副标题已因此漂移，见 C12）；`绑定房间` ES:685/1072 双份 | 模块内已有正面范例：LS:55/58 常量 `ELECTRIC_NO_ROOM`/`SHOWER_NO_AREA` 被卡片与刷新提示共用并注释「两处不能各说各话」；全仓界面文案硬编码为现状（`stringResource` 使用数为 0），此条仅指模块内重复字面量未抽常量 | 低 | 将跨页共用字面量抽为模块级常量/助手（充值弹窗、暂无电价、hint、未绑定标题），与 LS:55/58 同一做法 |
| C19 | 加载提示：仅生活卡有可见文字、其余页面纯骨架 | LS:257 `正在读取余额`、LS:328 `正在读取空闲设备`（位置行兼作加载叙述，骨架仍在值区 LSC:76-78）；ES:172/298/675/1084 四处骨架均无可见文字 | 基线骨架仅有语义进度、无可见文字：`PrismSkeleton.kt:129-130` `progressBarRangeInfo = Indeterminate`（读屏可闻）、`PrismScreenState.kt` 同样不渲染加载文字 | 低 | 二选一：生活卡去掉「正在读取…」改与他页一致的纯骨架，或其余页面骨架上方补同款一行加载说明；建议前者（骨架行位置行在加载完成时语义由「状态」变「房间名」，见 LSC:68-69 同一行复用） |

## 3. 动效问题表

| 编号 | 问题类型 | 证据（文件:行号 + 原文） | 对照依据 | 严重度 | 建议统一写法 |
| --- | --- | --- | --- | --- | --- |
| A01 | 点击后即时反馈：结果触觉双响（违反唯一播放点） | LS:183 `haptics.success()` + LS:184 `messenger.success("已刷新")`；LS:187 `haptics.warning()` + LS:188 `messenger.warning("部分数据未更新")`；LS:191 `haptics.error()` + LS:192 `messenger.error("刷新失败：…")`，三分支全双响 | 基线明文禁止：`PrismMessenger.kt:62-67`「页面不要再自己调 `haptics.success()/warning()/error()`，否则同一次结果会响两遍」，`:120-126` 宿主为唯一播放点；同型刷新代码今天页照办并注释：`TodayScreen.kt:400-405`「触觉统一交给 PrismSnackbarHost：这里只发消息，不自己再响一次」 | 高 | 删 LS:183/187/191 三行，只发 messenger（宿主按 tone 播放一次）；`info` 分支 LS:181 本就不响触觉，保持 |
| A02 | 加载/刷新反馈通道四页四样 | 生活页：下拉刷新 LS:201 + 顶栏按钮 LS:219 + 闪信结论 LS:181-193，内容保留无页内标注；电费页：仅顶栏按钮 ES:609（无下拉）、失败时闪信 ES:415 `messenger.error(message)` + 页内小字 ES:741-758 双通道；用量明细：页内横幅 ES:1100-1110 单通道且无任何手动刷新入口（脚手架 ES:1026 无 actions、仅区间芯片/错误重试可触发）；钱包 ES:162、消费记录 ES:279 同样无刷新入口（靠错误态重试 ES:176/304 与「加载更多」ES:338-344） | 基线契约：`PrismScreenState.kt:76-89 PrismRefreshContainer`「顶栏刷新与下拉刷新共用同一个 refreshing，只产生一种进度反馈」，课表/学籍/通知页在用（`TimetableScreen.kt:562`、`AcademicsScreen.kt:152`、`AffairsScreens.kt:106`）；刷新失败保留契约见 `ScreenScaffold.kt:131` 附近注释 | 中 | 以 `PrismRefreshContainer` 收口：电费/用量两页补下拉或顶栏刷新统一入口；保留旧内容时的失败只走一种通道（建议页内横幅带时间戳，与 C07 定稿一致），去掉电费页闪信+小字双通道 |
| A03 | 页面/列表转场：仅电费首页有阶段淡入淡出，其余状态页硬切 | ES:665-671 `AnimatedContent` + `fadeIn(motion.tween(PrismMotion.Quick)) togetherWith fadeOut(motion.tween(PrismMotion.Fast))` 只包电费首页四态；同文件其余屏硬切：钱包 ES:171 `when { loading -> … error -> … }`、消费记录 ES:296-313、用量明细 ES:1060-1089；生活页卡片 LSC:73-79 `if (loading) skeleton else if…` 就地替换 | 基线同款规格即 `ui/common/ScreenScaffold.kt:188-194 StateContent`（Quick 淡入 + Fast 淡出，注释「切换时淡入淡出」），ES:665-670 与之逐字相同——说明项目既有规范是状态切换淡入淡出，模块内只有一页遵守 | 中 | 钱包/消费记录/用量明细的状态 `when` 与生活卡四态统一包同规格 `AnimatedContent`（Quick/Fast 经 `rememberPrismMotion`），或抽用 `StateContent`/`PrismScreenStateContent` |
| A04 | 展开收起：数据表硬弹出，与明细展开动画不一致 | EBC:257 `if (tableExpanded) { Column(…)` 无任何高度动画，整表瞬间撑开（按钮本身 EBC:249-256 有 `stateDescription` 已展开/已收起，但无动效）；而 ES:1202-1205 每日明细展开走 `.animateContentSize(motion.tween(PrismMotion.Quick))` | 全仓展开主流即 `animateContentSize(motion.tween(PrismMotion.Quick))`：`me/CredentialScreens.kt:231`、`study/DetailScreens.kt:109`、`homework/HomeworkScreen.kt:753` 等多处，模块内 ES:1205 自己即遵循 | 中 | 数据表外层补 `animateContentSize(motion.tween(PrismMotion.Quick))`（或 `AnimatedVisibility` 配合同规格），与 ES:1205 一致；按钮文案同时按 C15 改对称 |
| A05 | 图表动画参数：入场延迟硬编码毫秒、且数据切换重跑延迟 | EBC:215 `delay((index * 30L).coerceAtMost(180L))` 私有写死 30ms/根、上限 180ms，未走任何 `PrismMotion` 令牌；EBC:211 `LaunchedEffect(target)` 使每次数据变化（含用量/费用切换 ES:807-812）都重新逐根延迟，柱子最长迟到 180ms 才开始过渡 | 基线 stagger 走 `PrismReveal`：`PrismControls.kt:405-406` 以 `motion.tween(Standard, delayMillis = 50 * index)` 统一规格并经 motion 开关退化；EBC:219 柱体规格本身合规（`motion.springSmooth()`），仅延迟参数私自写死且挂在协程 `delay` 而非动画 spec 的 `delayMillis` 上 | 低 | 延迟改走 `motion.tween(…, delayMillis = …)` 并将间隔抽为模块常量（或注明与 `PrismReveal` 的 50ms 步进关系）；区分「首次入场 stagger」与「数据变化过渡」，后者不延迟 |
| A06 | 切换动画割裂：柱体弹簧动、标签/柱色/主指标硬切 | 图表数值标签 EBC:135 `峰值 …`、EBC:142 选中值均为普通 `Text`，指标切换时文字跳变，而柱体 EBC:217-220 走弹簧；费用/用量柱色 ES:832、ES:866、ES:1184 在 `primary`/`tertiary` 间无过渡直切；主指标数值 LSC:89-95 普通 `Text`，刷新后数字硬换，但同页费用格 ES:914、用量总量 ES:1117 已用 `PrismAnimatedText` 做数字滚动 | 基线颜色过渡：`PrismComponents.kt:109-113` 卡片容器色 `animateColorAsState(motion.tween(Standard))`；数字变化基线：`PrismAnimatedText.kt:43-48`（160ms 经 motion），模块 ES:914/1117 已在用 | 低 | 图表标签改 `PrismAnimatedText`、柱色改 `animateColorAsState(motion.tween(Quick/Fast))`（或注明故意硬切的理由）；生活卡/电费卡主指标数字是否上 `PrismAnimatedText` 与 ES:1117 对齐后定一处口径 |
| A07 | 列表项出现动画：本模块零 `animateItem` | ES:323-331 消费记录分页追加项、ES:213-222 钱包最近记录、LS:228-239 两张生活卡均无入场/插入动画；模块内搜索 `animateItem(` 为 0 处 | 已有先例（仅三文件、尚非全仓强制）：`TodayScreen.kt:569` 起多处、`homework/HomeworkScreen.kt:669` 起、`life/ClassroomComponents.kt:218-221` 均为 `fadeInSpec = motion.tween(Quick), placementSpec = motion.springSmooth(), fadeOutSpec = motion.tween(Fast)` | 低 | 消费记录追加与生活卡入场按上述三文件规格补 `animateItem`/入场淡入；若汇总阶段认定该动画非强制，则降为存疑统一决策（见 §5） |
| A08 | 弹出方式：同页两套动效语言（底部抽屉 vs 原生菜单） | 切房间走 ES:552 `PrismSnapSheet(…, paneTitle = "切换房间")`（基线弹簧经 motion，`PrismSnapSheet.kt:138`）；同页「更多」ES:619-627 用原生 `DropdownMenu`/`DropdownMenuItem`（ES:620 `添加房间`、ES:622 `解绑房间`），其默认展开动画不经 `rememberPrismMotion`，菜单项点击也无 `haptics.tap()` | 基线触觉：`PrismButton`（`PrismComponents.kt:991`）与 `PrismTextButton`（`:1066`）点击均 `haptics.tap()`；但基线抽屉的原生菜单先例 `PrismControls.kt:446-461` 同样无触觉——故此条仅就「同页抽屉弹簧 vs 菜单默认动画」不一致立项 | 低 | 汇总阶段二选一：菜单保留原生但补点击触觉，或「更多」两项改走 `PrismSnapSheet`/页面内动作行与切房间同语言 |

## 4. 做得统一、可作全仓基线的做法

1. **动效规格全走令牌、零私有 tween/spring。** 模块四文件无裸 `tween()`/`spring()` 调用；ES:387、ES:934、EBC:100 均经 `rememberPrismMotion()`，ES:669-670 的 Quick/Fast 组合与基线 `StateContent`（`ScreenScaffold.kt:192-193`）逐字相同，ES:1205 的 `animateContentSize(motion.tween(Quick))` 与全仓展开主流一致。系统关闭动画时 tween 退化 `snap()`（`PrismMotion.kt:161-165`），EBC:214 还额外以 `motion.enabled` 门控延迟，全部尊重减少动效设置。
2. **骨架屏形态贴合内容。** 钱包/消费记录/电费/用量四页统一 `PrismSkeletonList`（ES:172 rows=4、ES:298 rows=6、ES:675 rows=4、ES:1084 rows=4），生活卡在原卡内嵌贴合读数区的骨架（LSC:76-78），加载完成高度不跳；骨架语义进度由基线统一提供（`PrismSkeleton.kt:129-130`）。
3. **按压反馈不自造。** 可点卡片（LSC:58-64 走 `PrismCard`）、按钮、文字按钮、分段（ES:807、ES:1163）、区间芯片（ES:1051-1057）全部复用基线组件，ink/tint 按压、0.985 缩放、弹簧节奏均由 `PrismPress`/`PrismComponents` 内部统一（全局指示见 `theme/Theme.kt:95`），模块内无第二套按压实现。
4. **弹窗与轻提示通道规范。** 充值/解绑确认/解绑结果四处均走 `PrismAlertDialog`（ES:150、498、536、540），解绑确认正确使用破坏性动作样式（ES:501 `destructive = true`）；结果类反馈走 `PrismMessenger`（LS:181-192、ES:524-529 带「重新绑定」动作的闪信）。
5. **刷新结论文案与今天页同源。** LS:184 `已刷新`、LS:188 `部分数据未更新`、LS:192 `刷新失败：…请稍后重试` 与 `TodayScreen.kt:403-405` 逐字一致，且 LS:113-118、150-153 刻意保证「卡片已失败时不能报已刷新」，语义严谨（仅 LS:181 一句与 A01 的触觉待对齐，见 C12/A01）。
6. **共用常量防漂移（局部范例）。** LS:55/58 的 `ELECTRIC_NO_ROOM`/`SHOWER_NO_AREA` 卡片与刷新提示共用并有注释锁定；两张失败卡状态行 `可重试，或检查网络与账号状态` LS:281/352 逐字相同；`暂无消费记录`+`洗浴结束后显示账单` ES:211/310 逐字相同；充值提示共用 `ExternalLinks.TopUpTip`（ES:152/542）。
7. **图表可访问性细节统一。** EBC:253 `stateDescription` 已展开/已收起、EBC:262-270 数据表集合语义、EBC:309-329 读屏汇总（共 N 项/峰值/最低/当前）、LSC:84-87 数字与单位合并语义（读屏一次读出「12.34 度」）均为同模块一致做法；费用/用量三图柱色均为 `primary`/`tertiary` 同一映射（ES:832、866、1184）。
8. **相对时间格式模块内自洽。** `更新于 {dateTime}` 两页逐字同式（ES:761、ES:1146），`近 $r 天` chips（ES:1053）、`近 7 天合计`（ES:840）区间叫法在电费模块内一致（跨页格式问题见 C13）。

## 5. 跨页疑问（存疑待汇总核对）

1. **服务端原始字符串的真实格式未知。** `kwh`/`todayUse`/`price`（`domain/Models.kt:345-347`）与钱包金额（`Models.kt:273-285`）均为服务端字符串，模块内无法确认其小数位与千分位样态；C01/C03 的「统一为 `formatMoney`/`formatKwh`」需先取真实样本确认不会丢失服务端精度，再定稿。
2. **钱包/订单归属。** ES:118-362 的 `WalletScreen`/`ShowerOrdersScreen` 为洗浴钱包，与 06 模块的 Shower 系列同域；本报告已审，汇总时请与 06 分工去重，避免双报或漏报 C01 的钱包侧证据。
3. **结果反馈通道：成功闪信 vs 失败弹窗。** 解绑成功走闪信（ES:524-529）、失败走模态「解绑结果」弹窗（ES:536-538）；该「结果弹窗+关闭」形态在仓内多处出现（`ShowerScreens.kt:782`、`BindElectricScreen.kt:438`），疑为既定范式，是否统一改闪信待汇总阶段跨页定调，本报告不列为问题。
4. **减少动效的真机表现。** ES:665-671 的 `AnimatedContent` 未设 `EnterTransition.None` 分支（异于基线 `PrismMessenger.kt:164-167`、`PrismAnimatedText.kt:33-42` 的显式分流写法），仅依赖 `motion.tween` 在关闭动画时退化 `snap()`；功能上应等价，但淡入淡出在 snap 下是否仍产生一帧交叉需真机/截图验证。
5. **图表拖动触觉。** EBC:168/175 点按与拖动起点均 `haptics.tap()`，但 EBC:177-180 拖动逐格切换 `selected` 无触觉；是否为防震的刻意设计，或应按 `PrismChip`（`PrismControls.kt:132` 仅变化时 `haptics.select()`）逐格反馈，待定。
6. **骨架行数与生活页时间戳。** 消费记录骨架 rows=6（ES:298）与其余三页 rows=4 是否纯按内容形状定，无统一基线可对照；生活卡无更新时间（C13）可能是总览页刻意精简，需产品确认。
7. **`TopUpTip` 的「支付宝官方小程序」表述真实性。** 本报告仅就该文案缺句号立项（C14）；其渠道/官方属性的事实核对超出本模块文件范围（常量在 `ui/common/ExternalLinks.kt:18`），汇总时与既有文案审计结论合并处理。
8. **列表项动画是否强制。** `animateItem` 目前仅今天页、作业页、教室组件在用（见 A07 对照），尚未成为全仓强制规范；建议汇总阶段决定是否升为基线，再回填本模块。

---

自查记录：完稿后已按行号回读 LS:55、LS:183-192、LS:307、ES:491、ES:500、ES:669-670、ES:1102、ES:1205、EBC:135、EBC:215、EBC:255，原文与行号均属实（对照处 `TodayScreen.kt:400-405`、`PrismMessenger.kt:62-67`、`ScreenScaffold.kt:188-194` 亦已复核）。问题计数：文案 19 条（C01–C19），动效 8 条（A01–A08）。
