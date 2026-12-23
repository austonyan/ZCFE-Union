---
title: ZCFE-Union 体验静态走查 · 0.7.4 · C 组（生活 11 页 + 我的 8 页）
date: 2026-12-20
status: 已完成
tags:
  - 审计
version: "0.7.4"
---

# ZCFE-Union 体验静态走查 · 0.7.4 · C 组（生活 11 页 + 我的 8 页）

- 走查方式：**仅静态阅读源码**（不跑设备、不改任何源码、不 commit）。以 `navigation/Routes.kt` 的 `enum class Screen` 为权威页面表；下表路径均相对 `app/src/main/java/com/union/campus/`。
- 大字号基准：`ui/theme/Theme.kt:67-73` 将 `fontScale` 夹在 `[PrismFontScale.Min=0.8, Body=2.0]`，下文「2.0×」即该上限。
- 亮/暗基准：页面主体只用 `MaterialTheme.colorScheme.*`、`PrismStatus.*` 与 `prismTextMuted/prismTextFaint`；未发现硬编码色值或 `copy(alpha=…)` 压暗正文。小字号 `primary` 前景的 U5 已知问题仅登记、不提议改色值。

## 1. 范围（本组负责 19 页）

- 生活（11）：`Life`、`Shower`、`ShowerSession`、`DeviceDetail`、`Wallet`、`ShowerBalanceLog`、`ShowerOrders`、`ShowerOrderDetail`、`Electric`、`UsageDetail`、`FreeClassrooms`
  - 实现：`ui/screens/life/LifeScreen.kt`、`LifeServiceCard.kt`、`ShowerScreens.kt`、`ShowerComponents.kt`、`ShowerDeviceScreens.kt`、`ShowerSessionScreens.kt`、`ShowerLockedScaffold.kt`、`ShowerReservationScreen.kt`、`ShowerOrderDetailScreen.kt`、`ElectricScreens.kt`（Wallet / ShowerOrders / ShowerBalanceLog / Electric / UsageDetail 同文件）、`ElectricBarChart.kt`、`ElectricUsageMetricSelector.kt`、`FreeClassroomsScreen.kt`、`ClassroomComponents.kt`、`ClassroomFilters.kt`。
- 我的（8）：`Profile`、`Credentials`、`Reminders`、`Settings`、`Privacy`、`About`、`Licenses`、`Help`
  - 实现：`ui/screens/me/MeScreens.kt`、`AccountStatus.kt`、`CredentialScreens.kt`、`RemindersScreen.kt`、`SettingsScreen.kt`、`PrivacyScreen.kt`、`AboutScreen.kt`、`LicensesScreen.kt`、`HelpScreen.kt`。

## 2. 共享组件核对（触达 / 字号）

| 组件 | 结论 |
| --- | --- |
| `PrismIconButton`、`PrismButton`、`PrismTextButton`、`PrismRefreshButton` | 分别 `size(48)`、`minWidth=64/minHeight=48 + minimumInteractiveComponentSize`、`defaultMinSize(48,48)`，达标。 |
| `PrismRow`、`PrismToggleRow`、`PrismSegmented` | 整行点击区 ≥56dp、开关行 ≥56dp；分段每段 ≥48dp 且 2.0× 放不下时自动改纵向，达标。 |
| `PrismChip` / `PrismValueChip` | `minimumInteractiveComponentSize()` 补足 48dp 触达；1 行省略属源码已登记截断（见文末）。 |
| `LockedMetricCard`（预约/洗浴中） | 用 `rememberTextMeasurer` 实测计时宽度，2.0× 放不下时环形与文字改上下排布，达标。 |
| 自绘控件：`FilterPill` / `DateArrow` / `SectionCells` / `ElectricBarChart` | 48dp 命中区；图表格子/柱状图手势区分别为 48dp、118×48dp、180dp 高，达标。 |
| 例外 | `UsageDetail` 的异常明细文字直接 `clickable` 未补 48dp（明细 #10）。 |

## 3. 逐页明细

| 序号 | 页面 | 位置（file:line） | 现象 | 类型 | 亮/暗 | 建议修改 | 级别 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | Life / Electric（共用 `LifeServiceCard`） | `ui/screens/life/LifeServiceCard.kt:230-246`（拆段 `:252-257`；Electric 传入见 `ElectricScreens.kt:1074`） | `MetricLine` 两段数字/单位均 `maxLines=1` 且无 `overflow`，默认硬裁；2.0× 下长读数（如 `123.45 度`）单位被裁。另 `formatElectricKwh` 的非数字状态「无法识别 / 暂无记录」无空格，被整段按 36sp `metricStyle` 渲染（4 个汉字约 288dp，320dp 屏卡片内宽约 248dp）硬裁尾字 | 大字号 / 截断 | 亮暗均 | 两段 `Text` 补 `overflow = TextOverflow.Ellipsis`；`MetricLine` 判断 `number.any { it.isDigit() }` 为假时改用 `headlineStyle()`（或调用方传 `value="—"` 把状态放 detail），避免非数字状态按指标大字号硬裁 | **S** |
| 2 | Shower | `ui/screens/life/ShowerScreens.kt:865-893` | 位置卡单行 `Row` 同放「洗浴位置」标签、权重区域名与「空闲 x/y」；2.0× 下标签约 104dp、空闲数约 104dp，360dp 屏区域名仅剩约 72dp（320dp 屏约 32dp），被省略成 1–2 字，主信息几乎不可读；且「洗浴位置」`maxLines=1` 无 `overflow` | 大字号 / 截断 | 亮暗均 | 改两行：上行放「洗浴位置」+「空闲 x/y」（标签补 `Ellipsis`），下行区域名独占整行 `maxLines=2 + Ellipsis`；或 `FlowRow` 自动换行 | **S** |
| 3 | Shower | `ui/screens/life/ShowerScreens.kt:1042-1044`、`:1078-1080`；`ui/screens/life/ShowerComponents.kt:397-416` | 设备网格固定每行 4 张；2.0× 下 360dp 屏每格内宽约 60dp（320dp 屏约 50dp），`IconBadge(40dp)+设备名(18sp→36sp, maxLines=2)+MetaChip` 同挤一格：长设备名被压成 1–2 字省略，`MetaChip` 状态文案单行不足时折成两行撑高卡片 | 大字号 / 截断 | 亮暗均 | 按字号切列数：`val columns = if (LocalDensity.current.fontScale >= 1.5f) 2 else 4`，`chunked(columns)` 与占位 `repeat(columns - rowDevices.size)` 同步；`ShowerDevicesSkeleton` 的 `SkeletonGrid` 同步列数 | **S** |
| 4 | Shower | `ui/screens/life/ShowerScreens.kt:988-1002` | 排队卡按钮禁用态文案「请先取消其他区域排队」10 个汉字，2.0× 下约 300dp，超过按钮内容区（360dp 屏约 280dp、320dp 屏约 240dp），`maxLines=1 + Ellipsis` 截成「请先取消其他区…」 | 大字号 / 按钮文案 | 亮暗均 | 去掉 `maxLines=1`/`overflow` 允许折两行（按钮最小高度非固定），或把文案缩为「先取消其他排队」 | **S** |
| 5 | Shower / DeviceDetail / Electric / UsageDetail / Reminders（共用 `PrismNoticeBanner`） | `ui/prism/PrismComponents.kt:652-680`；调用点例：`ShowerScreens.kt:926-933`、`ElectricScreens.kt:1036-1041`、`:1445-1450`、`RemindersScreen.kt:217-226`、`ScreenScaffold.kt:271-281` | 横幅单行 `Row`：40dp 图标 + `weight(1f)` 标题/说明 + 右侧文字动作。2.0× 下「取消排队 / 只读核对」等动作宽约 144–174dp，360dp 屏文案列只剩约 52–92dp，标题折 4–5 行、`message` 因 `maxLines=2` 被提前省略 | 大字号 / 截断 | 亮暗均 | 组件内按 `LocalDensity.fontScale >= 1.5f` 或 `BoxWithConstraints` 切为上下布局：上行图标 + 标题/说明，动作独占下一行右对齐或整行按钮，避免与文案同行争宽 | **S** |
| 6 | DeviceDetail | `ui/screens/life/ShowerDeviceScreens.kt:350-388` | 主按钮文案 2.0× 超宽：「先启动或取消其他预约」「设备已被他人预约，暂不可用」约 300–360dp，按钮扣掉 icon 与内边距后内容区约 248dp，`maxLines=1 + Ellipsis` 截断不可预约的关键原因 | 大字号 / 按钮文案 | 亮暗均 | 去掉 `maxLines=1`/`overflow` 让文案自然折两行（`PrismButton` 高度自适应），或缩短为「先处理其他预约」「设备暂不可用」 | **S** |
| 7 | DeviceDetail | `ui/screens/life/ShowerDeviceScreens.kt:277-282` | 主 Hero 副标题直接拼 `"$areaName · "`；`areaName` 为空时渲染成「 · 空闲 · 可预约」的前导分隔点，与 `ShowerDeviceInfoCard`（`:442-449`）过滤空值再 `joinToString(" · ")` 的口径不一致 | 文案 / 一致性 | 亮暗均 | 改为 `listOf(areaName, status).filter { it.isNotBlank() }.joinToString(" · ")`，与 `ShowerDeviceInfoCard` 复用同一过滤 | **S** |
| 8 | Wallet | `ui/screens/life/ElectricScreens.kt:261-273` | 顶栏同时放返回 48dp、刷新 48dp 与文字按钮「余额流水」（2.0× 约 144dp）；标题「钱包与账单」5 字约 200dp，360dp 屏标题区仅剩约 104dp 被省略为「钱包与账…」，320dp 屏更窄 | 大字号 / 截断 | 亮暗均 | 顶栏只留刷新图标；「余额流水」入口移到正文（充值按钮下方一行 `PrismGroupedList { PrismRow(title="余额流水", leading=IconBadge(Lucide.ReceiptText), onClick=onOpenBalanceLog) }`），标题恢复完整 | **S** |
| 9 | Wallet | `ui/screens/life/ElectricScreens.kt:276-295`（`loadWallet` 见 `:237-252`） | 已有余额内容时刷新失败，`loadWallet` 保留旧 `wallet/orders` 却置 `error != null`；阶段判断 `error != null -> Error` 整页换成错误态，已加载余额与最近消费被清掉；与同段注释「已有内容刷新只转顶栏按钮」及电费/用量/设备详情「保留快照 + 横幅」不一致 | 状态覆盖 / 一致性 | 亮暗均 | 阶段改为 `error != null && wallet == null -> Error`；`wallet != null` 保持 Ready 并在顶部叠 `UiFailureBanner(UiFailure(error), onRetry = { launchUi { loadWallet() } })`，保留旧数据 | **S** |
| 10 | UsageDetail | `ui/screens/life/ElectricScreens.kt:1569-1586`（`clickable` 在 `:1582`） | 「有效 X 天 · 估算 ¥Y · 数据异常（N 项）」直接 `Modifier.clickable` 挂在 footnote `Text` 上：1.0× 命中高度约 18dp（2.0× 单行约 36dp），远小于 48dp；且无按钮角色、点击标签与展开/收起提示，外观看不出可点 | 触达 / 可发现性 | 亮暗均 | 改用 `PrismTextButton` 承载该行（自带 48dp 最小尺寸），或包 `minimumInteractiveComponentSize()` + `clickable(role = Role.Button, onClickLabel = "展开/收起数据异常明细")`，并在文案末尾补「展开 / 收起」或箭头 | **S** |
| 11 | FreeClassrooms | `ui/screens/life/ClassroomFilters.kt:366-378` | 节次筛选面板底部「清空 + 取消 + 应用筛选」同行且无换行；2.0× 下最小宽约 84 + 84 + 168 = 336dp，超过 360dp 屏可用 328dp（320dp 屏 288dp），「应用筛选」被压至约 120–160dp 后折成两行、按钮高约 104dp，与左侧文字按钮错位 | 大字号 / 布局 | 亮暗均 | 改纵向操作区：主按钮「应用筛选」整行在上，下方一行放「清空」「取消」（或 `FlowRow` 自动换行），保持 48dp 触达 | **S** |
| 12 | Credentials | `ui/screens/me/CredentialScreens.kt:416-437`（徽标 `AccountStatus.kt:284-298`） | 平台卡头部单行 `Row`：40dp 徽标 + 标题/脱敏账号 `weight(1f)` + 状态徽标。体检结果为「登录已失效」时 2.0× 徽标约 140dp，360dp 屏标题列仅约 84dp（320dp 屏约 44dp），「学习通」折两行、脱敏账号折 2–3 行 | 大字号 / 挤压 | 亮暗均 | 复用同文件 `CheckResultRow`（`:491-504`）的堆叠判定：`fontScale >= 1.5f` 或窄宽时把 `AccountStatusPill` 放到标题/账号下一行，头部改 `Column` | **S** |
| 13 | Licenses | `ui/screens/me/LicensesScreen.kt:56-59` | 顶栏副标题「第三方库与许可证 · 含 MiSans 字体（© Xiaomi Inc.）」较长，Scaffold 对副标题 `maxLines=1 + Ellipsis`；2.0× 下约需 >2 行，尾部的 MiSans 署名/版权被省略掉（1.0× 360dp 屏也临近上限），法定署名不可完整阅读 | 大字号 / 文案 | 亮暗均 | 副标题收短为「第三方库与许可证」；将「含 MiSans 字体（© Xiaomi Inc.）」移到页内底部脚注（`Column` + 列表 `weight(1f)` + `Text(footnote)`），或去掉长副标题并保留 `AboutScreen:546-551` 的完整 MiSans 署名 | **S** |
| 14 | Electric / UsageDetail | `ui/screens/life/ElectricBarChart.kt:127-140`（当前柱标签 `:136-139`） | 当前选中柱摘要「12.20 · 1.23 度」用 `caption1Style()`（12sp）且前景取 `barColor`，用量模式下为 `primary`；浅色下 #007AFF 在卡片面约 4.0:1 < 4.5（U5 已知） | 对比度 | 亮（暗可） | 属 U5 已知，**只登记、不改色值** | 登记 |
| 15 | FreeClassrooms | `ui/screens/life/ClassroomFilters.kt:131-144` | 「今天」日期 `dateText`（caption1 12sp）与 `weekday`（caption2 11sp）前景取 `accent = primary`，底为 `SurfaceLevel.Inset`；浅色下约 4.0:1 < 4.5，小字号未达大字阈值 | 对比度 | 亮（暗可） | 属 U5 已知，**只登记、不改色值** | 登记 |
| 16 | About | `ui/screens/me/AboutScreen.kt:720-725` | 更新面板下载进度「正在下载 N%」用 `footnoteStyle()`（13sp）且前景 `MaterialTheme.colorScheme.primary`；浅色下 4.0:1 < 4.5 | 对比度 | 亮（暗可） | 属 U5 已知，**只登记、不改色值** | 登记 |

未发现独立新增问题的页面（0 条）：**ShowerSession、ShowerBalanceLog、ShowerOrders、ShowerOrderDetail、Profile、Reminders、Settings、Privacy、Help**。这些页面的加载/空/错误态齐全，触达尺寸由共享组件保证；`Reminders` 的横幅挤压归入共享组件 #5，`ShowerOrders / ShowerBalanceLog` 的 2 行截断属源码既有登记（见文末）。

## 4. S 级汇总

- **S1（明细 #1）· Life/Electric 主指标不硬裁且非数字状态降字号**：`LifeServiceCard.MetricLine` 两段 `Text` 补 `Ellipsis`；`number` 不含数字时改用 `headlineStyle()`（或调用方以 `value="—"` 走 detail），避免「无法识别/暂无记录」在 2.0× 以 36sp 硬裁。涉及 `ui/screens/life/LifeServiceCard.kt:230-246`、`ElectricScreens.kt:1074`。
- **S2（明细 #2）· Shower 位置卡改两行**：「洗浴位置」与「空闲 x/y」置上行（标签补 `Ellipsis`），区域名独占下行 `maxLines=2 + Ellipsis`。涉及 `ui/screens/life/ShowerScreens.kt:865-893`。
- **S3（明细 #3）· Shower 设备网格按字号降列**：`fontScale >= 1.5f` 时每行 2 张（否则 4 张），按 `columns` 做 `chunked` 与占位。涉及 `ui/screens/life/ShowerScreens.kt:1042-1044,1078-1080`、`ShowerComponents.kt:397-416`。
- **S4（明细 #4）· Shower 排队按钮允许折行**：去掉 `maxLines=1`/`overflow`（或缩短禁用文案为「先取消其他排队」）。涉及 `ui/screens/life/ShowerScreens.kt:988-1002`。
- **S5（明细 #5）· PrismNoticeBanner 大字号上下布局**：`fontScale >= 1.5f` 或窄宽时动作独占下一行，避免文案列被挤到 52–92dp。涉及 `ui/prism/PrismComponents.kt:652-680`（Shower / DeviceDetail / Electric / UsageDetail / Reminders 共用）。
- **S6（明细 #6）· DeviceDetail 按钮文案允许折行**：去掉两处 `maxLines=1`/`overflow`（或缩短文案）。涉及 `ui/screens/life/ShowerDeviceScreens.kt:350-388`。
- **S7（明细 #7）· DeviceDetail Hero 副标题过滤空区域**：`listOf(areaName, status).filter(::isNotBlank).joinToString(" · ")`。涉及 `ui/screens/life/ShowerDeviceScreens.kt:277-282`。
- **S8（明细 #8）· Wallet「余额流水」移出顶栏**：顶栏只留刷新，正文加一行入口，恢复「钱包与账单」标题完整。涉及 `ui/screens/life/ElectricScreens.kt:261-273`。
- **S9（明细 #9）· Wallet 刷新失败保留旧内容**：仅在 `wallet == null` 时整页错误，已有内容叠 `UiFailureBanner` 并保留旧数据。涉及 `ui/screens/life/ElectricScreens.kt:276-295`（`loadWallet` `:237-252`）。
- **S10（明细 #10）· UsageDetail 异常明细补 48dp 触达与可发现性**：改 `PrismTextButton` 或补 `minimumInteractiveComponentSize` + 按钮角色 + 展开/收起提示。涉及 `ui/screens/life/ElectricScreens.kt:1569-1586`。
- **S11（明细 #11）· FreeClassrooms 节次面板底部改纵向操作区**：「应用筛选」整行在上，清空/取消下行（或 `FlowRow`）。涉及 `ui/screens/life/ClassroomFilters.kt:366-378`。
- **S12（明细 #12）· Credentials 平台卡头部大字号改上下排布**：复用 `CheckResultRow` 的 `fontScale >= 1.5f` 堆叠，把 `AccountStatusPill` 移到下一行。涉及 `ui/screens/me/CredentialScreens.kt:416-437`、`AccountStatus.kt:284-298`。
- **S13（明细 #13）· Licenses 顶栏副标题去长署名**：副标题收短为「第三方库与许可证」，MiSans 署名放页内脚注（或保留 About 署名行）。涉及 `ui/screens/me/LicensesScreen.kt:56-59`。

按类型：大字号 10 条（S1–S6、S8、S11–S13）、触达 1 条（S10）、状态覆盖 1 条（S9）、文案/一致性 1 条（S7）。

## 5. 登记 / 不改

- **①（明细 #14）电费/用量柱状图当前柱标签 primary 前景 4.0:1**（`ui/screens/life/ElectricBarChart.kt:136-139`）：#007AFF 浅色 primary 的 U5 已知对比度问题，**只登记、不提议改色值**。
- **②（明细 #15）空闲教室「今天」日期/周几 primary 前景 4.0:1**（`ui/screens/life/ClassroomFilters.kt:131-144`）：同上，U5 已知，**只登记、不改色值**。
- **③（明细 #16）关于页更新下载进度 primary 前景 4.0:1**（`ui/screens/me/AboutScreen.kt:720-725`）：同上，U5 已知，**只登记、不改色值**。
- **不改（源码既有登记例外，本轮不动）**：
  - `PrismRow` 标题/副标题各至多 2 行省略（`ui/prism/PrismComponents.kt:393`）与 `PrismRecordTable` 同上（`ui/prism/PrismRecordTable.kt:47`）：2.0× 下长文案截断为已登记行为，涉及 ShowerOrders、ShowerBalanceLog、Profile、Privacy、Reminders、About 列表行。
  - `PrismChip` / `PrismValueChip` 标签/数值恒 1 行省略（`ui/prism/PrismControls.kt:121,227`）：已登记行为，涉及 Reminders、Privacy、ShowerLocationSheet。
  - Shower 位置卡紧凑内边距 16×8（`ShowerScreens.kt:860` S4）、DeviceCard 4 列紧凑内边距 8×12（`ShowerComponents.kt:397`）：既有登记，S2/S3 只调排布/列数、不扩大卡片内边距。
  - 电费自定义行圆角（`ElectricScreens.kt:356`）、顶栏原生 `DropdownMenu`（`ElectricScreens.kt:937` R6）：既有登记。
  - 固定字号图表与节次表头：`ElectricBarChart.kt:99-105,348-353`、`ClassroomComponents.kt:183`（Q7，按 fontScale 反向锁 sp）；空闲教室 LazyColumn 连接角 `ClassroomComponents.kt:227`（Q6/C3）、空闲方块 `surfaceContainerLowest` `:496`（Q9）、占用方块 alpha 0.28 `:105`（K4）；M3 DatePicker `FreeClassroomsScreen.kt:620`（Q5/R7）。
  - 我的页既有例外：`MeScreens.kt:145`（Tab 顶 8dp P03）、`:167`（品牌头像圆角 P18）、`CredentialScreens.kt:91-92,399-404`（校准过的 Hero 遮罩 alpha，非正文压暗）、`SettingsScreen.kt:390`（迷你预览圆角 P20）、`PrivacyScreen.kt:141`（双组无标题 P13/D5）、`AboutScreen.kt:371`（品牌卡数值 P04）、`HelpScreen.kt:275`（2dp 间距 P15）、`LicensesScreen.kt:50`（第三方 LibrariesContainer 边距 P12/D8）。
