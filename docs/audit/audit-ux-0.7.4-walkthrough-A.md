---
title: ZCFE-Union 体验静态走查 · 0.7.4 · A 组
date: 2026-12-20
status: 已完成
tags:
  - 审计
version: "0.7.4"
---

# ZCFE-Union 体验静态走查 · 0.7.4 · A 组

- 走查方式：**仅静态阅读源码**（不跑设备、不改任何源码、不 commit）。以 `navigation/Routes.kt` 的 `enum class Screen` 为权威页面表，逐页定位 composable 与其关键子组件。
- 大字号基准：`ui/theme/Theme.kt:70` 把 `density.fontScale` 夹在 `[PrismFontScale.Min=0.8, Body=2.0]`，因此 2.0× 是本应用字号上限，下文「2.0×」均指该上限。固定网格/图表走 `PrismFontScale.Grid=1.6` 另算（本组页面基本不涉及）。
- 亮/暗基准：全篇页面几乎只用 `MaterialTheme.colorScheme.*` 与 `prismTextMuted/prismTextFaint`。除今日页课程时间用 `primary` 前景（已知 U5）外，未见硬编码色值、`copy(alpha=…)` 压暗正文等问题。

## 1. 范围（本组负责 11 页）

- 绑定流程（7）：`Welcome`、`LoginAcademic`、`LoginHomework`、`LoginShower`、`BindElectric`、`BindElectricAdd`、`BindDone`
  - 实现：`ui/screens/onboarding/WelcomeScreen.kt`、`LoginAcademicScreen.kt`、`LoginShowerScreen.kt`、`BindElectricScreen.kt`（`BindElectric` 与 `BindElectricAdd` 共用同一 composable，仅 `showProgress` 不同）、`BindDoneScreen.kt`；`LoginHomework` 走 `ui/screens/homework/HomeworkLoginScreen.kt`；共用骨架 `LoginFormScaffold.kt`、`OnboardingIntro.kt`、`OnboardingCopy.kt`。
- 核心高频 Tab（4）：`Today`、`Timetable`、`TimetableSettings`、`Academics`
  - 实现：`ui/screens/today/TodayScreen.kt`、`ui/screens/study/TimetableScreen.kt`、`TimetableSettingsScreen.kt`、`AcademicsScreen.kt`。

## 2. 共享组件触达 / 字号核对（a3）

| 组件 | 结论 |
| --- | --- |
| `PrismRow`（`PrismComponents.kt:396`） | `defaultMinSize(minHeight=56.dp)`，整行 `semantics(mergeDescendants)`，达标。 |
| `PrismIconButton`（`PrismComponents.kt:883`） | `size(48.dp)`，达标。 |
| `PrismButton`（`PrismComponents.kt:1028`） | `minWidth=64/minHeight=48 + minimumInteractiveComponentSize()`，达标。 |
| `PrismTextButton`（`PrismComponents.kt:1156`） | `defaultMinSize(48,48)`，达标。 |
| `PrismToggleRow`（`PrismComponents.kt:697`） | `minHeight=56`，整行 toggleable，达标。 |
| `PrismSegmented`（`PrismSegmented.kt`） | 每段 `minHeight=48`；2.0× 放不下时自动改纵向排列，达标。 |
| `PrismChip`（`PrismControls.kt:124`） | `minimumInteractiveComponentSize()`；标签 1 行省略（已在源码登记为已知截断，不改）。 |
| `PrismProgressRail`（`PrismProgressRail.kt`） | 触达非交互，无 48dp 问题；但 5 个文字标签 2.0× 换行不齐，见登记项 ①。 |

结论：本组涉及的共享交互组件触达尺寸全部 ≥48dp；字号适配大多已有针对性处理（`PrismPageHeader` 标题/副标题 ellipsis、`PrismSegmented` 纵向回退、Hero/课程行按 fontScale 折行等）。问题集中在少数页面自绘的横向排布。

## 3. 逐页明细

| 序号 | 页面 | 位置（file:line） | 现象 | 类型 | 亮/暗 | 建议修改 | 级别 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | Welcome / LoginAcademic / LoginHomework / LoginShower / BindElectric（共用） | `ui/prism/PrismProgressRail.kt:94-102` | 进度轨 5 个标签各 `weight(1f)`、无 `maxLines`；2.0× 窄屏下每格约 60dp，而「学习通」实测约 78dp，会折成两行，与其余单行标签高度不齐 | 大字号 / 一致性 | 亮暗均 | 5 个短标签统一呈现策略（统一两行居中，或仅显示圆点+当前步文字）；需设计定，登记 | 登记 |
| 2 | BindDone | `ui/screens/onboarding/BindDoneScreen.kt:254-268`（徽标在 `:263` `IconBadge(icon)`） | 未绑定账号行仍用 `primary` 强调色图标徽标，与已绑定行完全相同；状态只靠尾部 12sp「未绑定/已保存」区分，四行视觉无差别 | 状态一致性 | 亮暗均 | 未绑定行改中性（`onSurfaceVariant` 容器+前景）弱化，已绑定行保留 `primary` | **S** |
| 3 | Today | `ui/screens/today/TodayScreen.kt:1573-1598` | 生活速览底部：说明文字用 `Modifier.weight(1f)` 与「电费去绑定」「洗浴去绑定」两个固定宽 `PrismTextButton` 同处一行（`:1584 bothUnbound` 时标签更长）。2.0× 下两个按钮固有宽合计超行宽，说明被挤到 0 宽（未绑定原因消失），第二个按钮文字被迫换行 | 大字号 / 信息丢失 | 亮暗均 | 说明文字独占一行，未绑定/重试动作下移为另一行（或 `FlowRow` 自动换行） | **S** |
| 4 | Today | `ui/screens/today/TodayScreen.kt:1361-1364`、`1409-1413` | 课程行时间用 `MaterialTheme.colorScheme.primary`（13sp footnote）作前景；浅色下约 4.0:1 < 4.5（即 #007AFF 已知 U5 问题） | 对比度 | 亮（暗可） | 属 U5 已知，**只登记、不改色值** | 登记 |
| 5 | Timetable | `ui/screens/study/TimetableScreen.kt:1910-1926`（`returnWidth` 见 `:1888-1889`） | WeekSwitcher 中央「第 N 周」「共 N 周」被两侧各 48dp 图标按钮 + 右侧「返回本周」按钮挤压；2.0× 时中心列可用宽约 78dp，而「第 25 周」实测约 108dp，`maxLines=1` 且无 `overflow` 会**硬裁**（无省略号） | 大字号 / 截断 | 亮暗均 | 中央两段文字补 `overflow = TextOverflow.Ellipsis`（至少不硬裁）；2.0× 更彻底：把「返回本周」移到第二行或改图标 | **S** |
| 6 | Academics | `ui/screens/study/AcademicsScreen.kt:267-299`（`Row`）、`430-444`（`AcademicAction` 的 `PrismCard`） | 「常用功能」2×2 的每个 `Row` 未用 `IntrinsicSize.Min`，卡片也不 `fillMaxHeight`。2.0× 下同排「考试安排」标题折 2 行、「成绩」1 行，两卡高度差约一行（~48dp），顶对齐导致成对卡片高度不齐（今日页生活速览、明细页、通知正文均已用 `IntrinsicSize` 等高） | 大字号 / 对齐 | 亮暗均 | 每个 `Row` 加 `Modifier.height(IntrinsicSize.Min)`，`AcademicAction` 卡片 `Modifier.fillMaxHeight()` | **S** |
| 7 | Academics | `ui/screens/study/AcademicsScreen.kt:128-138`、`348-368` | 「最近通知」首次加载失败时，`noticesError` 仅用于手动下拉刷新时的 toast；页面 348 段只有 `notices` 非空才渲染，无错误/空/重试态，冷启动失败静默无任何反馈 | 状态覆盖 | 亮暗均 | 在最近通知区补错误态（含重试）或一致的空态提示；是否展示需产品确认，登记 | 登记 |

未发现独立问题的页面（0 条）：**LoginAcademic、LoginHomework、LoginShower、BindElectric、BindElectricAdd、TimetableSettings**。这些页表单字段/错误/加载态齐全，触达与 2.0× 折行处理到位；`BindElectricAdd` 与 `BindElectric` 同源（仅 `showProgress=false`）。

## 4. S 级汇总

- **S1（明细 #2）· BindDone 未绑定行徽标弱化**：`StatusRow` 按 `ok` 传中性容器/前景给 `IconBadge`，让「未绑定」行不再与「已保存」行同样醒目。涉及 `ui/screens/onboarding/BindDoneScreen.kt`（`StatusRow`，约 254-268 行）。
- **S2（明细 #3）· Today 生活速览底部动作行改纵向**：说明文字单独一行，两个「去绑定」/「重试」按钮另起一行（或 `FlowRow`），避免 2.0× 双未绑定下说明被挤没。涉及 `ui/screens/today/TodayScreen.kt:1573-1598`。
- **S3（明细 #5）· Timetable 周切换器中央标签补省略号**：给「第 N 周」「共 N 周」加 `overflow = TextOverflow.Ellipsis` 防 2.0× 硬裁（更彻底可把「返回本周」移出同行）。涉及 `ui/screens/study/TimetableScreen.kt:1914-1926`。
- **S4（明细 #6）· Academics 常用功能 2×2 等高**：两个 `Row` 包 `height(IntrinsicSize.Min)`，`AcademicAction` 卡 `fillMaxHeight()`，消除 2.0× 下成对卡片高度差。涉及 `ui/screens/study/AcademicsScreen.kt:267-299`、`430-444`。

## 5. 登记 / 不改

- **①（明细 #1）进度轨 5 标签 2.0× 换行不齐**（`PrismProgressRail.kt:94-102`）：如何呈现（统一两行 / 圆点+当前步 / 缩小）属视觉取舍，需设计决定，本轮不改。
- **②（明细 #4）今日课程时间 primary 前景 4.0:1**（`TodayScreen.kt:1362,1410`）：#007AFF 浅色 primary 的 U5 已知对比度问题，**只登记、不提议改色值**。
- **③（明细 #7）教务首页「最近通知」首次失败无错误/空/重试态**（`AcademicsScreen.kt:128-138,348-368`）：是否在通知区展示失败态需产品确认，登记。
- **不改（既有登记例外）**：Timetable 课表网格字号按 `PrismFontScale.Grid` 锁死、单节块触摸面积可 <48dp，属网格密度例外（源码 `TimetableScreen.kt:166-171` 登记的 D2/S37），不在本轮范围。TimetableSettings「其余节次」节次圆徽标按固定网格锁字号同属该类例外。
