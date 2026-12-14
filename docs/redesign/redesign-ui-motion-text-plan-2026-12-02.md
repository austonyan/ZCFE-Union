---
title: 其他页面的文字与动效改进计划
date: 2026-12-02
status: 已完成
tags:
  - 改版方案
---

# 其他页面的文字与动效改进计划

Date: 2026-12-02
基准提交（昨天的标杆）: `553b4c4 feat(timetable): 左右滑动时邻周课程跟手预览` + `b910523 chore(release): v0.3.1`
性质: 只做「文字呈现 + 动效编排」，不改业务请求、数据规则、路由、协议与版本号；不推翻 prism 体系。

---

## 1. 为什么从这个角度切入

课表那次提交的价值不只是「能滑」，而是它给全应用立了一条**动效标准线**：

- 拖动过程**跟手无延迟**，邻周课程实时滑入，而不是松手后才换页（没有"卡一下"）；
- 松手落点用 `settleTarget()` 纯函数 + 弹簧回位，**像素连续、无闪帧**；
- 标题栏周次/日期用 `derivedStateOf(liveWeek)` **跟随拖动实时刷新**。

一句话：**内容要"活"、切换要"连续"、状态要"跟手"。** 其他页面目前普遍做不到这条线——不是缺组件，而是**组件有了却没铺到页面上**。

## 2. 审查结论（带证据）

对 `app/src/main/java/com/union/campus/ui/screens/` 全量扫描：

| 能力 | 现状 | 证据 |
| --- | --- | --- |
| 公共状态渲染器 `StateContent`（自带 Loading/Ready/Empty/Failed 淡入淡出） | **已实现但全项目 0 处调用**，各页手写 `when(state)` 硬切 | `ui/common/ScreenScaffold.kt:108` `StateContent`；`grep StateContent(` screens = 0 |
| 列表项增删/位移动画 `animateItem()` | **0 处** | `grep animateItem src = 0`；4 个 `LazyColumn`（Homework:518、Classroom:164、Shower:120、Today:256）均无 |
| 内容高度变化 `animateContentSize()` | **0 处**（展开/收起/筛选面板瞬变） | `grep animateContentSize = 0` |
| 数字/短文本变化 `PrismAnimatedText` | 仅 1 处（指标卡） | `PrismComponents.kt:413`；其余 GPA、加权、电量余额变化直接跳 |
| 按压缩放 `prismPressScale` | 卡片/按钮/分段已内置；**7 处裸 `.clickable` 行没有** | 内置：`PrismComponents.kt:114/858`、`PrismControls.kt:119`、`PrismSegmented.kt:139`；裸点：`GradesScreen`、`ClassroomFilters`、`HelpScreen` |
| 状态切换过渡（Crossfade/AnimatedContent） | 大页面普遍 0（今天/成绩/教务/电费/洗浴/我的/设置动效计数=0） | 每页 `anim` 计数见 §附录 |
| 文字语义角色 `PrismTextRole` | 已修掉双重 alpha（2026-11-19 P0），仅 4 文件显式用；其余走样式函数，可接受 | `PrismTextRole` 采用：homework/me 4 文件 |

**结论**：地基齐、铺得浅。本轮把**状态淡入淡出、列表/区块动画、数字平滑、按压补齐、空态文案带动作**五件事，从"存在"变成"每页都用"。

## 3. 动效改进计划

> 全部复用现有 `PrismMotion` / `rememberPrismMotion()`（自动跟随系统"减少动效"退化 snap），不新增时长常量。

- **M1 · 状态切换淡入淡出（最高性价比）**
  让列表/状态页统一走 `StateContent`，Loading→Ready→Empty→Failed 之间 `fadeIn/fadeOut(Quick)`，不再硬切。
  目标页：成绩、教务、教务事务、选课、作业、电费、洗浴、教室、我的、提醒中心。
  等价于课表的"松手不闪帧"——**状态变化也不能闪。**

- **M2 · 列表项动画 `Modifier.animateItem()`**
  给 `LazyColumn` 的 item / `itemsIndexed` 加 `animateItem()`（增删 fade + placement 弹簧）。
  目标：作业分组与行、教室列表、洗浴设备列表、今天待办、提醒列表。

- **M3 · 可展开内容 `animateContentSize()`**
  展开/收起不再瞬变：成绩分段展开、教室筛选面板、帮助 FAQ 折叠、凭证卡展开、详情展开。

- **M4 · 数字平滑**
  动态数字走 `PrismAnimatedText`（上滑淡入 + `tnum`）：GPA/加权/学分、电费余额/今日用量、空闲计数。**每秒倒计时不加动画**（延续克制线）。

- **M5 · 按压补齐**
  7 处裸 `.clickable` 行改用 prism 按压或 `prismPressScale(0.985f)`，和卡片/按钮手感一致。

- **M6 · 分页/筛选结果过渡**
  分段控件切换的内容用 `AnimatedContent`/`Crossfade`（成绩选项卡、教室筛选结果），避免"啪"地替换。

## 4. 文字改进计划

> 文案总量已在 [`docs/audit/audit-ui-copy-2026-11-30.md`](../audit/audit-ui-copy-2026-11-30.md) 全量审过；本轮只做**呈现层**收尾，**不碰** 73 条需产品确认的候选。

- **T1 · 空态不再一律"暂无数据"**
  由调用方传具体标题（"本周还没有待办""该教学楼暂无教室数据""还没有同步到作业"），并有明确动作（登录/重试/去绑定）。配套 `StateContent(emptyTitle=…, emptyAction=…)`（本计划已把这两个参数加到 `StateContent`/`NullStatus`）。

- **T2 · 大数字排版统一**
  指标大数字补负字距、单位降一档字号并 baseline 对齐（polish §3.6 #7），GPA/电费/成绩一致。

- **T3 · 残留术语扫尾**
  "暂无数据 / 加载失败" 等零散硬编码统一到既有术语表口径（只做与代码可证实一致的替换）。

- **T4 · 动态文本 tnum**
  计数、金额、GPA 等动态文本加 `tnum` 且走平滑（与 M4 合并），避免宽度抖动。

## 5. 分工（3 路，文件互不重叠）

> 并发上限 3。三组各占**互不相交**的文件；共享文件（`ScreenScaffold.kt`/`PrismComponents.kt`）由主代理统一改好，子代理只消费不改。

- **A 组｜今天 + 作业 + 教务/学习（不含课表）**
  `today/TodayScreen.kt`、`homework/*`、`study/`（Academics/Grades/Affairs/CourseSelect/Detail/Evaluation/TimetableSettings）
  重点：M1 状态淡入淡出、M2 成绩/作业列表、M3 展开、M4 GPA 数字、M5 成绩裸点、T1 空态。

- **B 组｜生活（电费 / 洗浴 / 教室）**
  `life/*`（Life/Electric/ElectricBarChart/Shower*/FreeClassrooms/Classroom*）
  重点：M1 状态淡入淡出、M2 教室/设备列表、M3 筛选面板、M4 电量数字、M6 筛选结果、柱状图生长动画、M5 筛选裸点、T1 空态。

- **C 组｜我的 / 设置 / 引导**
  `me/*`、`onboarding/*`
  重点：M1（提醒中心等列表页）、M3（帮助 FAQ/凭证展开）、M5 帮助裸点、T1 空态、T2 数字排版。

## 6. 验收标准

1. `:app:compileDebugKotlin` + `:app:testDebugUnitTest`（现有 171 项）全绿，无新增失败。
2. 每处新增动效都经 `rememberPrismMotion()`，系统"减少动效"下退化为 snap。
3. 无新增 lint error；不给每秒刷新内容加动画；同屏循环动效 ≤1。
4. `docs/redesign/redesign-ui-motion-text-plan-2026-12-02.md` 的分工文件清单与改动保持一致。

## 7. 克制清单（明确不做）

- ❌ 不碰 `docs/ui-copy-audit` 里 73 条需产品确认项（验证码恢复、清理范围、错误分类等）。
- ❌ 不把课表 `TimetableScreen.kt` 现有跟手逻辑重构（它是标杆，保持稳定；仅在确有收益处做无风险小改）。
- ❌ 不为"动画而动画"：每个动作要能回答"它在解释什么"（层级/方向/因果）。
- ❌ 不做 `SharedTransitionLayout` 容器变换（改动面大、需真机调时序，留 P2）。
- ❌ 不重构作业分组的内层 `forEach` 结构（避免风险；以状态淡入淡出 + 区块 `animateContentSize` 顶住）。

---

### 7.1 附：各 screen 动效/按压计数（审查基线，改动前）

见会话扫描：大页面 `anim=0` 的包含 Today/Grades/Academics/Electric/Shower/Me/Settings/Homework/Affairs/Evaluation 等；`animateItem=0`、`animateContentSize=0`；`prismPressScale` 仅存在于 prism 组件内部。

---

## 8. 执行结果（2026-12-02）

三组子代理并行执行，各占互不重叠文件；共享组件（`ScreenScaffold.kt` / `PrismComponents.kt`）由主代理统一改（`StateContent` 增 `emptyTitle`/`emptyAction`，`NullStatus` 增 `action`），子代理只消费不改。共改动 **27 个屏幕/组件文件（+735 / −366）**。

**验证（主代理权威执行）**
- `:app:compileDebugKotlin` → BUILD SUCCESSFUL
- `:app:testDebugUnitTest` → BUILD SUCCESSFUL，**171 tests / 0 failures / 0 errors**（与基线一致，无回归）
- 未触碰 `TimetableScreen.kt` 与业务/数据/路由/协议/版本号

**已落地（按组）**
- A 组：Grades 状态淡入淡出 + 分段 `animateContentSize` + 账本数字 `PrismAnimatedText` + 学期行/课程行 `prismPressScale`；Affairs 三个子页走 `StateContent`；CourseSelect 走 `StateContent`（重试接 reload 计数）；Homework 顶层 `Crossfade`；Today 各 section `animateItem`。
- B 组：电费（`ElectricPhase` + `AnimatedContent`）、洗浴设备区（`ShowerDevicesPhase` + `AnimatedContent`）、空闲教室（`ClassroomQuery` 触发 `AnimatedContent`）状态淡入淡出；教室列表 `animateItem`；筛选/每日明细/结果区 `animateContentSize`；电量/计数 `PrismAnimatedText`；柱状图生长经 `rememberPrismMotion`；筛选裸点补 `prismPressScale`。
- C 组：Licenses/Settings/Credential/AccountStatus 状态淡入淡出；Help FAQ / 凭证断言区 `AnimatedVisibility` 展开 + 箭头旋转 + 裸点补 `prismPressScale`；账号计数/房间数 `PrismAnimatedText`；提醒/隐私/引导的默认 spec 改为经 `rememberPrismMotion`。

**如实记录的偏差 / 未做**
- Grades 是 `Column + verticalScroll`（非 LazyColumn），`animateItem` 无落点，区块变化改用 `animateContentSize` 平滑；GPA/加权数字在共享组件 `PrismGpaRuler`（禁止改），未替换。
- C 组范围内无 `LazyColumn`、无 `UiState`，`StateContent`/`animateItem`/`emptyTitle` 无接点，采用顶层 `Crossfade` 等价路径；因父级 `spacedBy` 会为隐藏子项留常驻空隙，3 处（提醒中心通知卡、登录验证码区块、洗浴密码/验证码框切换）刻意未加出入场。
- B/C 组多处“状态”实为布尔位而非 `UiState<T>`，为不触碰数据语义，用 `AnimatedContent`/`Crossfade` 家族而非强行构造 UiState。
- 未做真机/模拟器视觉走查（本机无 AVD），视觉时序待真机确认。
