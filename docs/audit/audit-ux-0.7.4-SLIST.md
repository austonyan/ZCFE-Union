---
title: ZCFE-Union 0.7.4 · 全 42 页体验走查 · S 级打磨清单（定稿）
date: 2026-12-20
status: 已完成
tags:
  - 审计
version: "0.7.4"
---

# ZCFE-Union 0.7.4 · 全 42 页体验走查 · S 级打磨清单（定稿）

> v0.7.4 已发布。以下批次为当时的安排，实际改动见[更新日志](../../CHANGELOG.md#v074)，待复测项目见[真机验收清单](audit-0.7.4-E3-device-acceptance.md)。

- 来源：三份静态走查（仅读源码、未上机、未改源码）合并去重
  - [`docs/audit/audit-ux-0.7.4-walkthrough-A.md`](audit-ux-0.7.4-walkthrough-A.md)（绑定 7 + 核心 Tab 4）
  - [`docs/audit/audit-ux-0.7.4-walkthrough-B.md`](audit-ux-0.7.4-walkthrough-B.md)（学习模块其余 14）
  - [`docs/audit/audit-ux-0.7.4-walkthrough-C.md`](audit-ux-0.7.4-walkthrough-C.md)（生活 11 + 我的 8）
- 基准：`navigation/Routes.kt` 的 `enum class Screen`；路径相对 `app/src/main/java/com/union/campus/`。
- 大字号基准：`ui/theme/Theme.kt` 将 `fontScale` 夹在 `[0.8, 2.0]`，2.0× 为上限。
- 分级：**S 级＝单点、低风险、纯 UI/文案打磨，局部改动，无需产品决策**；「登记」＝需产品/设计决策或高风险，本轮不改。
- 计数：**S 级 22 条**（大字号/截断 17、触达 1、状态 2、文案/一致性 2）；登记 10 条（含 U5 对比度 4 处）；另有多条源码既有例外不改。

## 1. S 级清单（22 条）

| # | 页面 | 位置（file:line） | 问题 | 类型 | 建议修改 | 批次 |
| --- | --- | --- | --- | --- | --- | --- |
| S01 | BindDone | `ui/screens/onboarding/BindDoneScreen.kt:254-268` | 未绑定账号行仍用 primary 徽标，与已绑定无差别 | 状态一致性 | `StatusRow` 按 `ok` 传中性容器/前景给 `IconBadge`，未绑定弱化 | A1 |
| S02 | Today | `ui/screens/today/TodayScreen.kt:1573-1598` | 生活速览底部说明与两个「去绑定」按钮同行，2.0× 双未绑定下说明被挤没 | 大字号/信息丢失 | 说明独占一行，动作下移（或 `FlowRow`） | A1 |
| S03 | Timetable | `ui/screens/study/TimetableScreen.kt:1910-1926` | 周切换器中央「第 N 周/共 N 周」2.0× 硬裁（无省略号） | 大字号/截断 | 中央两段补 `overflow = Ellipsis`（彻底：移走「返回本周」） | A1 |
| S04 | Academics | `ui/screens/study/AcademicsScreen.kt:267-299,430-444` | 常用功能 2×2 未等高，2.0× 成对卡片高度不齐 | 大字号/对齐 | `Row` 加 `height(IntrinsicSize.Min)`，`AcademicAction` 卡 `fillMaxHeight()` | A1 |
| S05 | Grades | `ui/screens/study/GradesScreen.kt:721-727` | 学分账本三列标签 `maxLines=1` 无 overflow，2.0× 硬裁 | 截断 | 补 `overflow = Ellipsis`（三列窄标签可去 maxLines 允许换行） | A1 |
| S06 | Exams | `ui/screens/study/DetailScreens.kt:250` | 冲突提醒「时间冲突， 请与教务确认」逗号后多空格（`:386` 已带全角逗号） | 文案/标点 | `message = "${conflict}请与教务确认"` | A1 |
| S07 | ExamDetail | `ui/screens/study/DetailScreens.kt:409-411` | 地点/性质/座位三行都用 `Info` 图标 | 图标语义 | 地点 `MapPin`、座位 `Hash`、性质保留 `Info` | A1 |
| S08 | CourseSelect | `ui/screens/study/CourseSelectScreen.kt:241-243` | 手写 `ChevronRight`(24dp/onSurface) 与 `PrismRow` 默认箭头(18dp/onSurfaceVariant) 不一致 | 一致性 | 删除 `trailing` 块，用默认箭头 | A1 |
| S09 | Homework | `ui/screens/homework/HomeworkScreen.kt:460-462` | 概览卡与空态卡同屏复读同一状态文案 | 文案重复 | 空态改中性引导/概览已表状态时省略空态主标题 | A1 |
| S10 | Life/Electric | `ui/screens/life/LifeServiceCard.kt:230-246` | `MetricLine` 两段 `maxLines=1` 无 overflow 硬裁；非数字状态「无法识别/暂无记录」按 36sp 硬裁 | 大字号/截断 | 两段补 `Ellipsis`；`number` 不含数字时降 `headlineStyle()` | B1 |
| S11 | Shower | `ui/screens/life/ShowerScreens.kt:865-893` | 位置卡单行放标签+区域名+空闲数，2.0× 区域名被压成 1-2 字 | 大字号/截断 | 改两行：上行标签+空闲，下行区域名 `maxLines=2+Ellipsis` | B1 |
| S12 | Shower | `ui/screens/life/ShowerScreens.kt:1042-1044,1078-1080`、`ShowerComponents.kt:397-416` | 设备网格固定 4 列，2.0× 挤压设备名与状态 chip | 大字号/截断 | `fontScale>=1.5f` 时 2 列，`chunked(columns)`+占位同步，骨架同步列数 | B1 |
| S13 | Shower | `ui/screens/life/ShowerScreens.kt:988-1002` | 排队卡禁用文案 10 字，2.0× 被截 | 大字号/按钮文案 | 去 `maxLines=1` 允许折行，或缩短为「先取消其他排队」 | B1 |
| S15 | DeviceDetail | `ui/screens/life/ShowerDeviceScreens.kt:350-388` | 主按钮长文案 2.0× 截断关键原因 | 大字号/按钮文案 | 去 `maxLines=1` 允许折两行，或缩短文案 | B1 |
| S16 | DeviceDetail | `ui/screens/life/ShowerDeviceScreens.kt:277-282` | Hero 副标题直拼 `"$areaName · "`，空区域产生前导分隔点 | 文案/一致性 | `listOf(areaName,status).filter(::isNotBlank).joinToString(" · ")` | B1 |
| S17 | Wallet | `ui/screens/life/ElectricScreens.kt:261-273` | 顶栏同放刷新+「余额流水」文字按钮，2.0× 标题「钱包与账单」被截 | 大字号/截断 | 顶栏只留刷新；「余额流水」移正文 `PrismGroupedList{PrismRow(...)}` | B1 |
| S18 | Wallet | `ui/screens/life/ElectricScreens.kt:276-295`（`loadWallet :237-252`） | 已有内容刷新失败整页切错误态，清掉旧余额/消费，与其它页「保留快照+横幅」不一致 | 状态覆盖/一致性 | 阶段改 `error != null && wallet == null -> Error`；有内容时叠 `UiFailureBanner` 保留旧数据 | B1 |
| S19 | UsageDetail | `ui/screens/life/ElectricScreens.kt:1569-1586` | 「数据异常(N项)」直接挂 footnote Text 上 clickable，命中 <48dp，无可发现性 | 触达/可发现性 | 改 `PrismTextButton` 或补 `minimumInteractiveComponentSize`+`Role.Button`+展开/收起提示 | B1 |
| S20 | FreeClassrooms | `ui/screens/life/ClassroomFilters.kt:366-378` | 节次面板底部三按钮同行，2.0× 超宽错位 | 大字号/布局 | 主按钮「应用筛选」整行在上，下放清空/取消（或 FlowRow） | B1 |
| S21 | Credentials | `ui/screens/me/CredentialScreens.kt:416-437`（徽标 `AccountStatus.kt:284-298`） | 平台卡头部单行，2.0× 状态徽标挤压标题/账号 | 大字号/挤压 | 复用 `CheckResultRow` 堆叠判定，`fontScale>=1.5f` 时徽标下移一行 | B1 |
| S22 | Licenses | `ui/screens/me/LicensesScreen.kt:56-59` | 顶栏副标题过长，2.0× 省略 MiSans 署名（法定署名不可读） | 大字号/文案 | 副标题收短，MiSans 署名移页内脚注（或保留 About 署名） | B1 |

## 2. 并入 U3 / U4 的项（非上表）

- **U3 共享组件大字号适配**：`PrismToggleRow`（`ui/prism/PrismComponents.kt:697`）、`NumberWheel`（`ui/prism/PrismWheelPicker.kt`）窄屏/2.0× 布局；并并入 C 组共享组件问题 **`PrismNoticeBanner` 大字号上下布局**（`ui/prism/PrismComponents.kt:652-680`，Shower/DeviceDetail/Electric/UsageDetail/Reminders 共用，动作独占下一行）。
- **U4 触达与挤压**：Timetable 课程块 ≥48dp 触达（`ui/screens/study/TimetableScreen.kt`，注意不破坏网格密度既有例外）；Homework 作业行/概览「截止」挤压标题（B 组登记 R1，`ui/screens/homework/HomeworkScreen.kt:426-440,528-543`）重排行尾信息。

## 3. 登记 / 不改（本轮不动）

- **U5 对比度（浅色 primary ≈4.0:1 < 4.5，只登记不改色值）4 处**：
  1. `ui/screens/today/TodayScreen.kt:1361-1364,1409-1413`（课程时间）
  2. `ui/screens/life/ElectricBarChart.kt:136-139`（柱状图当前柱标签）
  3. `ui/screens/life/ClassroomFilters.kt:131-144`（今天/周几日期）
  4. `ui/screens/me/AboutScreen.kt:720-725`（下载进度）
- **需设计/产品决策，登记**：进度轨 5 标签 2.0× 换行策略（`ui/prism/PrismProgressRail.kt:94-102`）；Academics 最近通知首载失败无错误/空/重试态（`ui/screens/study/AcademicsScreen.kt:128-138,348-368`）；Progress 三列指标 2.0× 折行（`ui/screens/study/AcademicProgressScreen.kt:437-444`）；StudentRecord 身份卡未走 Hero 语汇（`ui/screens/study/AffairsScreens.kt:242-255`）；ConfirmSelection 疑似残留独立页（`ui/screens/study/CourseSelectScreen.kt:309-334`）。
- **源码既有例外（不改）**：`PrismRow` 标题/副标题≤2 行省略、`PrismChip/PrismValueChip` 单行省略、课表网格字号按 `PrismFontScale.Grid` 锁死与单节块触达例外、电费自定义行圆角/原生 DropdownMenu、我的页若干已校准边距/圆角。

## 4. 落地批次（构建串行，单 checkout）

- **批次 A1（学习/今天/绑定 + 共享 + U3 + U4）**：S01–S09 + U3（PrismToggleRow/NumberWheel/PrismNoticeBanner）+ U4（课程块 48dp / 作业截止挤压）。
- **批次 B1（生活/我的）**：S10–S13、S15–S22（S14=PrismNoticeBanner 已并入 U3）。
- 每批交付后跑门禁 4 项；S2/S3 复检与 P/E 阶段随后。
