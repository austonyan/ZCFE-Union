---
title: MotionScheme / Expressive 动效设计与分步计划
date: 2026-12-11
status: 已归档
tags:
  - 改版方案
---

# MotionScheme / Expressive 动效设计与分步计划

> **历史方案**：MotionScheme 已接入主题。桥接实现见 [PrismMotion.kt](../../app/src/main/java/com/union/campus/ui/prism/PrismMotion.kt)，上线范围见[更新日志](../../CHANGELOG.md#v047)。

| 项 | 内容 |
| --- | --- |
| 基准 | `master` @ `b5619d0`（`fix(electric): 本人学号校验与绑定恢复，统一房间与统计口径`），工作树干净 |
| 日期 | 2026-12-11（官方页面抓取日同日） |
| 上游约束 | 继承 `1c562be fix(ui): 优化开关与按钮动效硬切并收口行内展开动画` 的成果，不回退（见 §2.6） |
| 规划时的结论 | 项目**已经**在 material3 1.5.0-rc01、且主题已接入 `MotionScheme.expressive()`；真正缺口是自研 `PrismMotion` 是一套**不读 MotionScheme** 的平行 token 体系（§2）。本轮主线是“接桥 + 规格迁移 + 少量 Expressive 组件试点”，不是推倒重做 |

---

## 1. 结论先行（给执行者的三句话）

1. **先升版再接桥**：`material3 1.5.0-rc01 → 1.5.0 stable` 只改版本目录一行（§3.3），风险低；1.6.0-alpha 的新导航转场不在本轮范围。
2. **唯一规格来源**：所有新写/迁移的动画规格从 `MaterialTheme.motionScheme`（`standard`/`expressive` 的 fast/default/slow × effects/spatial）取，经 `PrismMotionConfig` 一个桥接层下发；禁止在屏幕里散写 `tween(毫秒)`/`spring(刚度)` 数字（现状已基本干净，守住即可，§4.3）。
3. **Expressive 组件只试点、不铺开**：`ButtonGroup`/`ToggleButton`/Wavy 进度/`SelectableDropdownMenuItem` 各做一个可回退试点，判据不达标就撤试点、保留 Prism 组件只迁规格；`FloatingToolbar`、`MaterialShapes`、material3 1.6 导航转场本轮明确不采用（§3.4 给逐项理由）。

---

## 2. 项目现状盘点（计数来源见附录 A）

### 2.1 版本与主题入口

| 项 | 现状（证据） |
| --- | --- |
| material3 | `1.5.0-rc01`，在 `gradle/libs.versions.toml:12` 显式钉版（注释已写明选它的原因：Expressive API 在 1.4.0 为 internal、1.5.0 起公开） |
| Compose BOM | `2026.09.00`（`libs.versions.toml:10`）；material3 由版本目录显式版本覆盖 BOM 的传递版本 |
| Kotlin / AGP | Kotlin `2.3.0`、AGP `9.3.2`（`libs.versions.toml:3-4`） |
| 主题入口 | 全仓只有一个 `MaterialTheme(` 调用点：`ui/theme/Theme.kt:104-110 UnionTheme`，已写 `motionScheme = MotionScheme.expressive()`，函数头 `@OptIn(ExperimentalMaterial3ExpressiveApi::class)`（`Theme.kt:52`） |
| `MaterialTheme.motionScheme` 读取 | **0 处**。即主题提供了 scheme，但应用代码从未消费它；原生 M3 组件是唯一受益者 |

### 2.2 已有动效体系（盘点核心）

- **`PrismMotion.kt`（350 行）是事实上的动效总线**：时长 token（`Instant=90` … `Slow=500`、`Shimmer=1500`、以及保留手感的 `TextSwap/RefreshRotation/ChartStagger` 等具名值，`PrismMotion.kt:44-65`）、三条手写 `CubicBezierEasing`（全仓 easing 定义**只此一处**，4 处命中全在该文件）、`springSmooth/springSnappy` 工厂（`:84-88`）、系统动画开关读取 `animationsEnabled()`（读 `ANIMATOR_DURATION_SCALE`+`TRANSITION_ANIMATION_SCALE`，任一为 0 即关，`:95-108`）。
- **语义规格层 `PrismSpec`**（`:115-228`）：dialog/snackbar/tab/push/pop/fadeThrough/press/entrance 等。其中 dialog/snackbar/fadeThrough 是吃 `PrismMotionConfig` 的函数（reduced-motion 时可退化 `snap`），而 **`tabEnter/pushEnter/popEnter` 等是直接捕获 `PrismMotion.tween(...)` 的 `val`**，自身不感知开关，靠 `UnionApp.kt:785-808` 调用点 `if (animationsEnabled) … else EnterTransition.None` 兜底——两种风格并存，是 S2 要收口的地方。
- **开关下发**：`PrismMotionProvider`（`:293-298`）在应用根观察一次系统设置，经 `LocalPrismMotionConfig` 下发；`rememberPrismMotion()` 组件内取配置（`:302-308`），根部没挂时回退自身观察（预览/测试兼容）。`PrismMotionConfig`（`:252-281`）关闭时把 tween/spring 一律退化为 `snap()`，无限动画另有契约：调用方须按 `enabled` 停建驱动，不能拿零时长 snap 无限重复。
- **覆盖度**：`rememberPrismMotion(` 81 处 / 49 文件，`PrismMotion.` 211 处 / 45 文件——体系已铺满屏幕层（2026-12-02 的 [`docs/redesign/redesign-ui-motion-text-plan-2026-12-02.md`](redesign-ui-motion-text-plan-2026-12-02.md) 已执行过一轮全页铺设，27 文件）。
- **散落魔法数字现状：干净**。全仓直调核心 `tween(`/`spring(` 且带数字字面量、位于 `PrismMotion.kt` 之外的命中为 **0**（附录 A 第 4 条收紧口径复跑为 0；宽口径下仅剩的 2 行都是带前缀的合规调用——`PrismPress.kt:72` 的 `currentPrismMotion().tween(duration)` 与 `PrismSnapSheet.kt:142` 的 `PrismMotion.tween(...)`，非核心直调）；`import androidx.compose.animation.core.tween` 仅 3 处（`PrismMotion.kt:29`、`ShowerComponents.kt:7` 后者实际只用 `motion.tween`，属冗余 import，S3 顺带清）。直调核心 `spring(` 只在 `PrismMotion.kt` 内 6 处。所以“禁止魔法数字”在本项目主要是**守成门禁**（每步 grep 核对），不是大扫除。
- **原生组件例外清单已有人写好**：`PrismMotion.kt:241-249` 明确列了尚未接入本配置的原生动效——`MotionScheme.expressive()` 本身、`PrismDock` 的 `NavigationRailItem` 指示器、原生 `Slider`、`PrismDropdownField` 菜单/尾部图标、`PrismRefreshContainer` 的默认下拉指示器，并标注“尚未验证”。§5 的 S6 就是逐项销这张表，执行时以这张表为准、不要另编清单。

### 2.3 动画调用点计数（摘要，逐文件明细与复跑命令见附录 A）

主源码共 **150 个 `.kt`**。关键计数（`grep -rn -E`，口径见附录 A）：

| 类别 | 命中 | 文件数 | 说明 |
| --- | --- | --- | --- |
| `animate*AsState` | 77 | 19 | 大本营在 prism 组件（Controls/Switch/Components/Dock/Segmented 合计 38） |
| `AnimatedVisibility(` | 7 | 6 | 已被 `PrismInlineActionReveal` 等组件收口，页面直写很少 |
| `AnimatedContent(` | 21 | 15 | 状态切换/数字/图表的主力 |
| `Crossfade(` | 9 | 7 | 多在 me/ 设置域 |
| `tween(`（含 `motion.tween(`） | 183 | 44 | **注意**：不是核心 tween 直调；核心直调（排除 `motion.` 前缀与定义处）为 0 |
| `spring(` 直调 | 6 | 1 | 仅 `PrismMotion.kt` |
| `animateContentSize` | 49 | 18 | 展开类动画已铺开 |
| `animateItem(` | 15 | 4 | TodayScreen 占 10 处 |
| `Animatable`/`animateTo(` | 29 | 6 | Press/DragSnap/SnapSheet/WheelPicker/Timetable/ElectricBarChart |
| `infiniteRepeatable` 链 | 13 | 4 | 仅 3 个真站点：`PrismSkeleton` 扫光、`PrismRefreshButton` 旋转、`AboutScreen` 品牌扫光 |
| NavHost 转场参数 | 8 | 1 | 全部在 `UnionApp.kt:785-808`，tab 与 push/pop 两组 |
| `rememberPrismMotion(` | 81 | 49 | 见 §2.2 |
| `PrismSpec.` | 20 | 10 | UnionApp 占 8 |
| `MaterialTheme.motionScheme` | **0** | 0 | 本设计要补的正是这个读数 |
| 官方 Expressive 组件直用 | 2 | 1 | 仅 `LoadingIndicator`：import + 调用各 1，在 `PrismControls.kt:35,339`（`PrismLoadingIndicator` 内） |

屏幕结构：导航枚举 `navigation/Routes.kt` 共 **42 屏**（枚举注释与实际一致；简单按行首正则数会数到 41，因为 `Timetable` 的 route 写在下一行，别被误导），5 个 tab（Today/Timetable/Academics/Life/Profile）+ 详情/二级路由，屏幕文件分布在 `ui/screens/{today,study,life,me,onboarding,homework}`（43 文件），共享组件层在 `ui/prism/`（33 文件）+ `ui/common/`。无动画 token 的 UI 文件（继承导航转场或共享组件动画、自身零规格）包括：`WelcomeScreen`、`HomeworkLoginScreen`、`CourseSelectScreen`、`AffairsScreens`、`RouteWrappers`、`ShowerReservationScreen`、`ShowerSessionScreens`、`ShowerLockedScaffold`、`PrismTextField`、`PrismScreenState` 等——覆盖矩阵（§6）逐个标注“继承/需补”。

### 2.4 S9 增补对账（2026-12-11；旧表及附录 A 原数字保留为历史基线）

本节是 `2224c55`（S8d）之后 S9 工作树的**重新执行结果**，不是覆写 `b5619d0` 的旧盘点。附录 A 的 1–12 条全部复跑，包含命令中隐含的 AnimatedContent/Crossfade、animateItem、MotionScheme 两组替换及宽/严 tween 两口径；完整原命令、退出码和输出归档于 `/tmp/opencode/motion-s9/appendix-a.json`，逐行/文件明细为同目录 `inventory-details.json`。计数只限 `app/src/main/java/**/*.kt`，默认是 grep **命中行数**（含 import、定义、注释），不能直接当运行实例数。

| 附录项 / 类别 | 设计基线 raw | S9 raw / 文件数 | 对账与边界 |
| --- | --- | --- | --- |
| A1 `animate*AsState` | 77 | 86 / 20 | +9：S3 对勾分离 alpha +2；S7a 新辅助的四处动画及两条 import +6；S8c 服务卡 alpha/位移分离 +1。去 import/注释后实际调用 55 处，不是 86 个驱动 |
| A2 AnimatedVisibility | 7 | 7 / 6 | 点位保留 |
| A2 AnimatedContent | 21 | 21 / 15 | target/key 与状态结构保留，仅换格及显式接入尺寸规格 |
| A2 Crossfade | 9 | 9 / 7 | S8d 九处均保留，单一 effects spec 供进出两侧共用 |
| A3 核心 `spring` raw | 6 | 5 / 1 | S9 删除零调用的底层 springSnappy 后 -1；5 行含一条解释 `spring()` 的注释，真实核心构造 4 处，仍仅 PrismMotion.kt |
| `tween` raw（含带前缀与定义） | 183 | 16 / 7 | 六格迁移后明显下降；其中定义 4 行、调用 12 行（含桥内转发），不是 16 处核心直调 |
| A4 核心 tween 严口径 / 桥外数字 tween-spring | 0 / 0 | 0 / 0 | 仍无散落核心直调/魔数；额外核查桥外 spring 与 CubicBezier 也均 0 |
| A4 宽口径 tween 余项 | 2 | 1 / 1 | 只剩 PrismPress.kt 的 `currentPrismMotion().tween(duration)`；SnapSheet 退场已改为 config.tween，不能再照抄旧两项清单 |
| A5 infinite 链 raw | 13 | 13 / 4 | 自研真正 transition/repeat 建点各 3（Skeleton/Refresh/About）；原生 LoadingIndicator/Wavy 内部循环不在此 grep 内，不能据此声称全应用只有 3 个循环 |
| A6 animateContentSize | 49 | 49 / 18 | 点位保留，不新增整屏包装 |
| A6 animateItem | 15 | 15 / 4 | 原列表点位保留，fade/placement 成对入格 |
| A7 rememberPrismMotion raw | 81 | 82 / 51 | raw 含函数定义及调用样式注释；去注释/定义后实际调用 81 处，不能与 raw 混比 |
| A7 PrismSpec raw | 20 | 18 / 8 | 调用来源收口后 -2；不是删除了导航或状态动画 |
| A8 MaterialTheme.motionScheme | 0 | 1 / 1 | 仅 PrismMotionProvider 桥内读取；屏幕不散调 |
| A8 MotionScheme. | 2 | 2 / 2 | 主题与预览/测试兜底各一次；正式链路 scheme remember、Provider 在 MaterialTheme 内 |
| A9 原正则 Expressive 组件 | 2 | 11 / 6 | 真调用为 ButtonGroup、FilledTonalToggleButton、LinearWavyProgressIndicator、LoadingIndicator 各 1；其余为 import/注释。该旧正则漏列 SelectableDropdownMenuItem，另查为 import+调用 2 行；试点 d 仅组件层，无生产页调用 |
| A10 Kotlin 主源码 / Screen 枚举 | 150 / 42 | 151 / 42 | +1 为 S7a ElectricUsageMetricSelector.kt；路由仍 42，未改导航结构 |
| A11 MaterialTheme 入口 | 1 真调用 | 1 真调用 | Theme.kt 唯一调用；PrismTokens.kt 另有一条注释命中，不计入口 |
| A12 `1c562be` | 5 文件，131+/61- | 原提交输出不变 | Privacy/Reminders 三处行内揭示的完整块在 S8d 逐字保留，visible 条件另与 1c562be 比对 |

ShowerComponents 冗余 core tween import 复跑 **0**。历史 §4.1 对 expressive()“每次新实例”的推测已由 S1 的 1.5.0 sources 校正为上游单例；现有 remember 仍保留，不据旧推测复制 scheme 参数。Life 目录现在 14 文件（原 13 + S7a 专用辅助），不是漏迁一文件。

**S9 单测与旧入口处置**：新增 `PrismMotionConfigTest` 10 条（disabled 六格 SnapSpec/立即终值/不读 scheme，enabled 六格映射与缓存，expressive/standard 的 effects/spatial 三档非 snap 且可区分，多类型 vectorize、保留 tween 与 spec 闸）和 `PrismAnimationScalesTest` 7 条（双开关四格真值表、0.5×/1×/2×、负值/负零、NaN/无穷的原比较语义），定向 **17/17 纯 JVM 通过**；只抽 `>0 && >0` 判定层，不动 Settings 的两次读取、1f 默认值、观察者或读取时机。最终强制全量 **315 = 历史298 + 新增17** 全过（51 suites，失败/错误/跳过均0），命令与证据见 §6；不把定向 17 个误作全量。

- S9 删除 `PrismMotionConfig.springSmooth/springSnappy`（配置包装均零调用）、底层 `PrismMotion.springSnappy`（唯一引用是已删除的零调用包装）及 `DialogExitExtra`（仅定义，无引用）；删除后主/测试 Kotlin grep 均无这些死入口。删除前证据在 `/tmp/opencode/motion-s9/legacy-before.json`。
- 保留两种 tween 重载，注释列实存调用文件：PrismControls.kt 的 PrismReveal 错峰/退场、PrismPress.kt 的交互时序；PrismSkeleton.kt、PrismRefreshButton.kt、AboutScreen.kt 的周期；PrismSnapSheet.kt 的共享进度退场。PrismReveal 既有 fade/slide 共用时长尚保留，不在补测批改规格/编排，也不宣称“所有 tween 都清零”。
- 保留底层 springSmooth：TimetableScreen 手势、PrismSpec.sheetIn（SnapSheet）/wheelSettle（WheelPicker）仍调用并经 spec snap 闸；DragSnap 本层不建规格。Dock/GPA 已入格，不再把旧 DockIndicatorStiffness/pointerLand 当现用手感例外；这两个及 entranceBouncy 的历史定义仅补无调用注释，本批不扩大历史 token 清扫范围。

**S5 多实例循环基线债务（S9 按当前源码重数，未在本批修复）**：

| 场景 | 当前结构计数 | 口径与待办 |
| --- | --- | --- |
| TimetablePagePlaceholder | 每占位 26 个独立 Skeleton：1+5+5+5×3 | 无共享列表 Provider；邻周离屏占位也可能组合，不等于同屏只渲染 26。待专项共享驱动去重 |
| ClassroomSkeleton | 每占位 36 个独立 Skeleton：3×(2+10) | ClassroomColumns=10；待专项共享驱动去重 |
| 凭证中心全绑定且全部 Checking | 小 LoadingIndicator 结构上限 ≤9：4 平台徽标+4 结论+1 总指示 | 不含转场双层重叠；实际视口可见数/性能未实测，不因短暂显示而声称已可接受 |
| Profile 账号体检 | 小 LoadingIndicator 结构上限 ≤5：4 徽标+1 总指示 | 同上，属于原有逐项反馈，不是本轮新增 |
| LifeServiceCard 加载态 | 每卡 2 个独立 Skeleton | 总览两卡同时加载可到 4；学期卡也有两个独立占位。待专项合并 |
| 其他已有叠加 | About 扫光+临时检查/下载 loading；刷新按钮+原生下拉指示 | 自研 enabled 闸不等于原生都 snap；S7c 新增原生 Wavy 需单独记账 |

**“同屏循环 ≤1”是目标，当前基线未达，登记待专项去重批次**。PrismSkeletonList 的子项共享一条驱动只证明该容器内有效，不能外推以上独立 Skeleton 或原生加载器。S5 无独立提交，停建审计及债务已随 S4 `3eda085` 正文登记；本节补入可追溯文档，不伪造 S5 修复提交。

**S8 app 级仪器基线失败登记**：采用批次5验收者逐条核对口径，而非 S9 新复现或“全仪器绿”：WelcomeFlow 仍找旧文案“暂不绑定”（Welcome 在 S8 未改），HomeworkContent 的两条 assertExists 为夹具/节点预期漂移，ShowerReady 自有 stub 等设备节点超时、Reminders scrollTo 脆弱断言，以及 AppLaunch/AppTab 在离线/未认证/无数据/限1核的 600s 超时；结合相关 S8 整文件/纯规格 diff 无文案、节点或业务变化及组件级动效/可达 Today smoke 通过，验收归为陈旧用例/环境基线问题，**不是证明这些 app 级用例已修复或真实全屏路径已通过**。依据为 `/tmp/opencode/acceptance-s8-notes.md` 与 `s8-diag-*.log`；本批不逐条修测试，不启动 redroid。

### 2.5 发布后性能专项（2026-12-12；只优化执行方式，不改变动效规格语义）

§2.4 的 S9 数字和债务保留为历史基线。本次按 `d5b97c3` 的源码核实后处理：

- `PrismMotionProvider` 内按需安装共享扫光与加载时钟。Skeleton 只在绘制期读同一 State；
  `DisposableEffect` 计数覆盖独立块、列表、课表邻周及转场退场层，最后一个消费者离开才停建。
  正式主题链中每个课表占位由 **26 → 1** 条共享扫光、空教室 **36 → 1**，生活双卡 **4 → 1**、
  学期卡 **2 → 1**；邻周占位同时组合仍共用这条驱动，而非每页各建一条。无根 Provider 的独立预览保留兼容自建路径。
- 小加载器参照 **material3-android 1.5.0 sources 的 LoadingIndicator.kt** 共享原生形变/旋转状态与 Morph 几何。
  凭证页结构上限 **9 → 1 组时钟**，Profile **5 → 1**；每组仍含形变与旋转两路状态，
  不把两路伪称为一个标量动画。保留原生七个多边形、650ms 步进、4666ms 线性旋转、
  0.6/200/0.1 原生弹簧、90° 转角、归一化与旋转安全缩放；允许原生弹簧超调，不把进度截断。
  这些已存在的原生参数只具名移至配置桥并缓存，不是另改 MotionScheme 六格。
  静态环/不确定进度语义保留；关闭动效不启动循环，无消费者不保留后台动画。
- 六格规格在 S9 已缓存，复核后不重复改写。扫光、刷新、品牌与原生 loading 旋转的周期规格
  统一在 `PrismMotionConfig` 缓存，屏幕不散建 `infiniteRepeatable`。刷新按钮原先在 `if` 内将 State
  解包为 Float，现保留 State 至 `graphicsLayer` 才读取，避免旋转每帧重组按钮。
- `PrismStepBar` 的 `fillMaxWidth(progress)` 会逐帧重组并改变布局约束；现同一 spatial 进度
  在绘制期生成同一 PrismShape 的整数像素宽度，不再用子 Box 布局表达读数。目标值和规格不变。
- 重容器审计：用量明细最多 84 行，帮助/作业有组级与行级尺寸动画。不能仅靠调用数断言这些
  子树逐帧都重测（Compose 本身有测量缓存），也不为减计数删掉尺寸轨迹。
  确实存在的是 `PrismGroupedList.drawWithContent` 每次绘制为每行新建 Path、placement 重建圆角 Shape；
  现按行高/宽度/圆角缓存行内 Path，后续行通过平移绘制，四种连接圆角实例 remember；
  一行展开不因后续行位置改变而失效它们的路径，缓存只保留本次仍使用的几何，不随高度积攒。
  84 行表在几何不变的重绘中由 **84 个新 Path/次 → 0**；仅一行高度变化时最多新建该行一条路径
  （首次或宽度/全组圆角改变仍按实际使用的几何构建）。

实际调用口径（仅主源码 `.kt`，排除 import/注释，不与 §2.4 raw 命中行混用）：

| 项 | 改前 调用/文件 | 改后 调用/文件 | 边界 |
| --- | --- | --- | --- |
| `rememberInfiniteTransition(` | 3 / 3 | 3 / 3 | 静态建点没删，Skeleton 运行实例由根部去重 |
| `infiniteRepeatable(` | 3 / 3 | 1 / 1 | 归入配置桥，包含四种原周期的惰性实例缓存 |
| `.animateContentSize(` | 29 / 18 | 29 / 18 | 视觉轨迹与规格保留，不用删动画冒充优化 |
| `animate*AsState(` | 55 / 20 | 55 / 20 | 步骤条仍是同一动画，只把读值移到绘制期 |
| 桥外数字核心 tween/spring/easing | 0 | 0 | 沿用原门禁 |

计数明细在 `/tmp/opencode/motion-perf-before.json`、`motion-perf-after.json`，原生参考源码为
`/tmp/opencode/LoadingIndicator-1.5.0.kt`。这是源码结构/缓存证据，不是帧率或帧耗实测。
其他既有叠加（About 品牌扫光与临时 loading、刷新按钮与原生下拉指示器）仍保留，
不据此宣称全应用所有类型循环总数均 ≤1；1 核 redroid 不作帧率断言，真机主观手感仍未验证。

初轮全量 326 项通过，lint 0 问题、assembleDebug 与 AndroidTest 编译通过；最终几何核对时
又补 4 项 Path 工厂计数/失效/有界缓存测试，连同周期/原生参数/关闭闸 4 项、消费者与测量缓存
6 项，本批共新增 **14 项**。最终同样门禁实跑 **330 = 316 + 14** 全过（52 suites，失败/错误/跳过均 0），
lint 0 问题、assembleDebug 与 compileDebugAndroidTestKotlin 成功；日志为
`/tmp/opencode/motion-perf-commit-gate.log`（含 RTL 起点最终复核）。设备仪器与真机手感不在本次已验证范围。

### 2.6 `1c562be` 意图（必须继承，不得回退）

该提交（`PrismComponents.kt`/`PrismControls.kt`/`PrismSwitch.kt` + `PrivacyScreen`/`RemindersScreen` 两页调用方）确立了三条规矩，本设计全程遵守：

1. **硬切补动画**：开关对勾淡入缩放、轨道描边与图标色动画、副标题高度缓动（`animateContentSize(motion.tween(Quick))`）、按钮 loading 标签/转圈交叉淡入（`contentAlpha` + `1f-contentAlpha`）、图标按钮与数值胶囊启停色、筛选芯片对勾淡入缩放——迁移的只是规格来源（tween/spring → MotionScheme spec），**这些动画点位与参数语义不许删、不许改回 if 硬切**；
2. **行内展开收口**：横向展开手写收敛为 `PrismInlineActionReveal`（fade Fast + expand/shrinkHorizontally springSmooth），隐私页/提醒中心三处已收口；后续同类展开一律走该组件或其后继，不许页面再手写 expand 规格；
3. **手感参数不动**：滑块位移、按压弹簧的参数在该提交中明确“不变”——本设计把 precedence 同样适用于 gesture 类弹簧（press/drag/wheel，见 §4.4 例外表）。

### 2.7 已有动效文档的地位

[`docs/redesign/redesign-ui-motion-text-plan-2026-12-02.md`](redesign-ui-motion-text-plan-2026-12-02.md)（铺设轮次，已执行）、[`docs/audit/audit-md3-expressive-2026-11-20.md`](../audit/audit-md3-expressive-2026-11-20.md)（记录了“Motion 9/10：`MotionScheme.expressive()`、sheet/加载器/按压支持减少动效”）是历史证据，本文不与它们冲突：前者解决“有没有动画”，本文解决“动画规格从哪来、Expressive 组件用不用”。课表跟手拖动（`TimetableScreen` 的 Animatable 跟手+松手 settle）是既有标杆，本轮只许换规格来源、不许改跟手逻辑。

---

## 3. 官方调研结论（2026-12-11 实抓）

来源以 developer.android.google.cn/.com 官方参考页与官方 release notes 为准（逐条 URL 见附录 B）。凡标“参考页函数签名无实验注解”的，以 1.5.0 release notes 的 stable/experimental 总表交叉核对（见 §3.2），两边一致才下结论。

### 3.1 MotionScheme 本体（核心）

| API | 包 | 加于 | 实验性 | 说明（官方原文大意） |
| --- | --- | --- | --- | --- |
| `interface MotionScheme` | `androidx.compose.material3` | 1.5.0 | stable（不在 1.5.0 剩余实验清单内） | “A motion scheme provides all the FiniteAnimationSpec<s> for a MaterialTheme. There are two built-in schemes, a `standard` and an `expressive`”——可直接用，也可自定义 |
| `MotionScheme.expressive()` | 同上 | 1.5.0 | 同上 | “Material's recommended motion scheme for prominent UI elements and hero interactions. It provides a visually engaging motion feel.” |
| `MotionScheme.standard()` | 同上 | 1.5.0 | 同上 | “basic motion scheme for utilitarian UI elements and recurring interactions … linear motion feel.” |
| `fastEffectsSpec<T>()` / `defaultEffectsSpec<T>()` / `slowEffectsSpec<T>()` | 同上 | 1.5.0 | 同上 | effects = 不改变形状/边界的动画，例：颜色、alpha |
| `fastSpatialSpec<T>()` / `defaultSpatialSpec<T>()` / `slowSpatialSpec<T>()` | 同上 | 1.5.0 | 同上 | spatial = 可能改变形状/边界的动画；颜色/alpha 应使用 effects 对应规格 |
| `MaterialTheme.motionScheme`（取值属性） | 同上 | 1.5.0 期（release notes：`Deprecated LocalMotionScheme in favor of MaterialTheme.motionScheme`） | 同上 | 在组合内取当前主题的 scheme；取不到主题时不要自己 `expressive()` 兜底（见 §4.1） |
| `MaterialTheme(colorScheme, motionScheme = …, …)` 传参 | 同上 | 同上 | 同上 | 本项目现行入口 `Theme.kt:108` 即此形 |
| `MaterialExpressiveTheme(colorScheme?, motionScheme?, shapes?, typography?, content)` | 同上 | 1.5.0 | 函数签名**无**实验注解 | 官方的“Expressive 主题装配函数”；本项目已有自有 `PrismMaterialShapes` 与预设色板，**不采用**（理由见 §3.4） |

关键点（影响设计）：

- 官方给的分类只有两维：**快慢（fast/default/slow）× 类别（effects/spatial）**，共 6 个规格方法。`FiniteAnimationSpec<T>` 在 `androidx.compose.animation.core`，需要类型时动画 API 自行提供 `TwoWayConverter`（`animateFloatAsState`/`animateColorAsState` 等都自带）。设计里凡“从 MotionScheme 取规格”一律映射到这 6 格，不自创第三维。
- 官方参考页**没有公布**六格背后的弹簧参数（阻尼/刚度）或时长数值——这是有意的封装。执行者不要试图反推/抄数值到项目里；验收时核对“调用的是哪个格子”，不是核对数值相等。
- `expressive()` vs `standard()` 的官方分工是“hero/突出元素” vs “工具型/高频复用元素”。本项目 42 屏、以工具型校园事务为主，但主题已全局 `expressive()` 且既有手感（2026-12-02 铺设轮）就是按 expressive 节奏调的——**维持全局 expressive，不按屏切 scheme**（切 scheme 需要嵌套 `MaterialTheme` 或换参数，收益未证、风险是同屏双节奏）。

### 3.2 Expressive 组件核查（本项目能不能用的结论）

1.5.0 release notes 的总表口径：**“All components and APIs listed under New Material Design 3 Components are stable in 1.5.0, except those listed under Remaining experimental APIs”**，剩余实验清单为：Loading indicators（`LoadingIndicator`/`ContainedLoadingIndicator`/`LoadingIndicatorDefaults`/`PullToRefreshDefaults.LoadingIndicator`）、Material shapes（`MaterialShapes` 及 `toShape/toPath` 扩展）、`AppBarWithSearch`、`Modifier.carouselParallaxScrollEffect`、standalone static `BottomSheet`。逐项核对结果：

| 组件/API（包均 `androidx.compose.material3`） | 加于 | 实验性（官方证据） | 本项目现状 | 本轮结论（§5 步号） |
| --- | --- | --- | --- | --- |
| `ButtonGroup(overflowIndicator, modifier, expandedRatio, …, content: ButtonGroupScope.()->Unit)` + `ButtonGroupScope` 的 `Modifier.animateWidth(...)` | 1.5.0 | **stable**（release notes 列入新稳定组件；参考页签名无实验注解） | 未用；有自研 `PrismSegmented`（单选分段、竖排回退、`Role.RadioButton`+`selectableGroup`） | **试点**（S7a）：只替一个分段控件场景，判据见 §3.5 |
| `ToggleButton` / `Elevated` / `FilledTonal` / `OutlinedToggleButton`（含 `ToggleButtonSize` 形变） | 1.5.0 | **stable**（同上） | 未用；有 `PrismSwitch`（开关，语义不同）+ `PrismChip`（选中筛选） | **试点**（S7b）：仅二进制筛选切换，不碰开关 |
| `LoadingIndicator` / `ContainedLoadingIndicator` | 1.5.0 | **实验性**：参考页签名带 `@ExperimentalMaterial3ExpressiveApi`，release notes 明列剩余实验 | 已用：`PrismLoadingIndicator` 包一层（`PrismControls.kt:318-343`），reduced-motion 时自绘静态环 | **保留现状**，只守住“单点 OptIn”隔离；`ContainedLoadingIndicator` 可在试点中评估替 `PrismLoadingBlock` 的内层，不扩散 |
| `CircularWavyProgressIndicator` / `LinearWavyProgressIndicator` | 1.5.0 | **stable**（参考页签名无实验注解，release notes 稳定） | 未用；有 `PrismProgressRail` + 自研进度条/ElectricBarChart | **试点**（S7c）：仅一条确定性进度轨 |
| `HorizontalFloatingToolbar` / `VerticalFloatingToolbar` / `FloatingToolbarState` | 1.5.0 | **stable** | 未用；底部导航是自研 `PrismDock`（+ 中等宽度 `NavigationRail`） | **不采用**（§3.4） |
| `SelectableDropdownMenuItem` / `CheckableDropdownMenuItem`、`DropdownMenuPopupPositionProvider` | 1.5.0 | **stable** | `PrismDropdownField` 走原生 `ExposedDropdownMenuBox` + `DropdownMenuItem`（`PrismControls.kt:471-494`） | **试点**（S7d）：单选菜单项 |
| `MaterialShapes`（sealed class，35 个 `RoundedPolygon`）+ `Morph.toShape/toPath` | 1.5.0 | **实验性**（类头 `@ExperimentalMaterial3ExpressiveApi`，release notes 明列） | 未用；依赖里有 `graphics-shapes 1.1.0`，形状走 `PrismMaterialShapes`/`PrismShape` | **不采用**（实验性 + 与自有形状体系重叠） |
| `FilterChip`/`ElevatedFilterChip`/`InputChip`（Expressive 形变版） | 1.5.0 | **stable** | 自研 `PrismChip` 已具选中对勾动画（1c562be）与 pressed look | **不替换**，只迁规格（§3.4） |
| `Sheet`（standalone 静态，实验）/ `Scrim` | 1.5.0 | Sheet 实验性；Scrim 不在剩余清单 | 自研 `PrismSnapSheet` 拖拽吸附 | **不采用**新 Sheet；`PrismSnapSheet` 只迁 settle 规格 |
| `HorizontalSharedAxisNavigationTransitions` / `FadeThroughNavigationTransitions` | **1.6.0-alpha02** 才加 | alpha（release notes 1.6 节） | 无；用自研 `PrismSpec.push/pop/tab` | **本轮不可用**（1.5.0 stable/rc01 均无）。处置：保持自研转场，只迁规格来源；1.6 stable 后另立项评估（§3.4） |
| `AppBarWithSearch` / `ExpandedDockedSearchBarWithGap` 等搜索变体 | 1.5.0 | `AppBarWithSearch` 实验性 | 无全局搜索框场景 | 不采用 |
| 行为变化：BottomSheet“respect `MaterialTheme.motionScheme` during nested scrolling and dragging”、Checkbox 尺寸重校、Slider 改 stateful（`SliderState`/`onValueChange` 必填且换位）、`SecureTextField` 默认混淆模式 | 1.5.0 | — | 项目当前在 **rc01**，上述行为在 rc01 已基本落地（alpha29 起 Slider 破坏性变更），且项目能编译过全量单测 | S0 升 stable 时重点回归 Slider/Sheet 两处，不预设还要改调用方 |

### 3.3 版本判断：本轮唯一要做的升级是 rc01 → 1.5.0 stable

- 官方 release 表（2026-12-02）：`1.5.0` 已于 2026-11-18 发布 stable，`1.6.0-alpha02` 为最新 alpha，rc01 为 2026-11-04。本项目钉在 rc01 的唯一理由（版本目录注释）是“Expressive API 在 1.4 为 internal、1.5 起公开”——该理由在 stable 上同样成立，且 stable 按官方总表把 MotionScheme/ButtonGroup 等从实验转正（rc01 上仍需 `@OptIn` 的，项目证据是 `Theme.kt:52`、`PrismControls.kt:318` 的 OptIn；升 stable 后是否还需要，以编译器报错为准，见 S0）。
- **升到哪个**：`material3 = "1.5.0"`（同一条 1.5 线的稳定版，一行改动）。**不升 1.6 alpha**：alpha 含 `TopAppBarDefaults` 签名、`Slider` 再变更、`Shapes.full/none`、新导航转场等未稳定项，与“动效收口”无关，混进来会让回滚边界变脏。
- **BOM 不动**：`compose-bom 2026.09.00` 与本轮无关，material3 是显式版本覆盖；S0 验证命令里用 `:app:dependencies` 核对实际解析到的就是 1.5.0（防止 BOM 传递版本悄悄改向，实际以解析结果为准、不预设 BOM 内置版本）。
- **升级风险**（S0 验收点）：① rc01→stable 之间若某个 API 仍是实验性，OptIn 不能删，编译能过但注解保留——属预期内，不算失败；② Slider stateful 化在本项目已过（rc01 已含 alpha29 破坏性变更且基线全绿），stable 若再动签名，S0 编译会 immediately 暴露，按官方迁移示例（`SliderState`）修 `PrismControls.PrismSlider` 单点；③ BottomSheet respect motionScheme 是行为利好，`PrismSnapSheet` 自研拖拽不受影响。回滚 = 版本行改回 `1.5.0-rc01` 独立一提交。

### 3.4 明确不采用清单（写进验收，防止执行者“为了 Expressive 而 Expressive”）

| 对象 | 不采用理由 | 替代做法（本轮） |
| --- | --- | --- |
| `FloatingToolbar` | 项目的浮动面需求已被 `PrismDock`（底部导航，含几何不变量与 TalkBack 模式讨论在案）与 `NavigationRail` 覆盖；再加浮动工具栏会与 Dock 争抢屏幕底区。官方文档亦注明：开启触控探索时它会保持展开——这是另一套手势模型，引入成本大于收益 | `PrismDock` 选中胶囊弹簧改走 MotionScheme spatially 规格（S4），组件本体不动 |
| `MaterialExpressiveTheme` | 它是整套主题装配（colorScheme/shapes/typography 默认值），会冲掉 `PrismMaterialShapes` 与预设色板；本项目只需要它提供的 `motionScheme` 一项，而 `MaterialTheme(motionScheme=…)` 已能给 | 维持现行 `MaterialTheme(..., motionScheme = expressive())` 单点 |
| 官方 Expressive `FilterChip` 家族替换 `PrismChip` | `PrismChip` 已有 pressed look、触感、选中对勾淡入缩放（1c562be），与全局视觉语言一致；替换收益只是形变动画，代价是整套 chip 视觉/语义回归 | `PrismChip`/`PrismValueChip` 只把 `springSnappy`/`tween(Fast)` 迁到 MotionScheme 格子（S3） |
| `MaterialShapes` / `Morph` | 实验性 API（官方明列可能变）；校园工具型 UI 没有“异形 hero”场景 | 保持 `PrismShape`/`PrismMaterialShapes` |
| standalone `Sheet`（实验）替换 `PrismSnapSheet` | 实验性 + 自研 sheet 已有拖拽吸附/手势标杆（课表同源逻辑） | 只迁吸附 settle 规格（S4） |
| 1.6 的 `HorizontalSharedAxis*`/`FadeThrough*` 导航转场 | 1.5.0 不存在该 API（1.6.0-alpha02 才加），本轮版本线内**不可用**，不是“待评估” | 保持 `PrismSpec.push/pop/tab`，S2 改为从 MotionScheme 取 effects/spatial 规格并保留位移比例（`/12`、`/24`）与先退场后入场时序 |
| `AppBarWithSearch`/搜索变体、Carousel 变体 | 无对应产品场景；`carouselParallaxScrollEffect` 仍实验 | 不引入 |
| 官方 Wavy 全面替换进度条 | 数据密集页（电费柱状/GPA）里波形会干扰读数；wavy 的语义是“等待感”而非“数据值” | 仅 S7c 一条试点轨，其余 `PrismProgressRail` 保留只迁规格 |

### 3.5 试点判据（S7 四个试点共用，任一不过即撤该试点）

试点保留的充要条件（执行者在对应提交说明里逐条自证，验收者复核）：

1. **语义不降级**：TalkBack 下可达、可读、状态可报（选中态、展开态）；试点前后各走一遍读屏路径，留记录。
2. **触控不降级**：命中区 ≥48dp 不被压缩并吞掉（ButtonGroup 尤其要测窄屏不溢出进菜单后仍可达）。
3. **减少动效不降级**：系统两项动画缩放为 0 时，试点组件无无限形变/位移残留（ButtonGroup 的 `animateWidth`、Wavy 的 waveSpeed 均需此项实测）。
4. **视觉语言一致**：试点组件的形状/颜色与 Prism 体系冲突（例如圆角节奏、选中色）时判废，不许为了迁就组件去改全局 token。
5. **可独立回退**：试点只动 Prism 层或单页文件，回退 = 单提交 revert，不牵连规格迁移（S1–S6）成果。

---

## 4. 设计原则（执行时逐条对照）

### 4.1 规格唯一来源：`MaterialTheme.motionScheme`

- 动画规格的**新增通道只有一条**：组合内 `MaterialTheme.motionScheme` → 经 `PrismMotionConfig` 的桥接后以 `motion.fastEffects()` 等具名方法分发（命名见 S1）。屏幕与组件**不许**直接 `MaterialTheme.motionScheme.xxxSpec()` 散调（那会绕过 reduced-motion 的 snap 闸），也不许在没有主题的环境自己 `MotionScheme.expressive()` 造一份兜底——脱离主题（预览/测试）时走 `PrismMotionConfig` 既有的“回退自身观察系统开关 + 默认 scheme”路径（S1 设计）。
- 主题层保持 `Theme.kt` 单点 `motionScheme = MotionScheme.expressive()`，并在 S1 把 `MotionScheme.expressive()` 做 `remember`（理由：该工厂每次调用返回新实例，主题函数每次重组都新建 scheme 会让规格实例身份抖动、下游 `remember(scheme)` 类缓存失效；本项目 `UnionTheme` 有横切重组面，此条是性能项不是洁癖项）。

### 4.2 选格规则（fast/default/slow × effects/spatial）

按官方定义选格，不按“感觉快慢”选格：

| 动画类型 | 选格 | 本项目例 |
| --- | --- | --- |
| 颜色/alpha 状态过渡（不改边界） | `*EffectsSpec` | `animateColorAsState`（开关轨道、chip 启停色、dock 内容色）、fadeIn/fadeOut、loading 交叉淡（alpha）→ 默认用 `defaultEffects`，微状态（按下/选中对勾）用 `fastEffects` |
| 位置/尺寸/形状/缩放（改边界） | `*SpatialSpec` | `animateFloatAsState` 的位移与缩放、`animateDpAsState`（dock 胶囊）、shape 圆角 morph（Segmented）、`animateContentSize`、expand/shrink、slideIn/Out → 默认 `defaultSpatial`，按压回弹/选中指示用 `fastSpatial`，hero 入场（dialog 弹出、欢迎页品牌元素）可用 `slowSpatial`（仅此一类） |
| 转场编排（tab/push/pop 的 fade+slide 组合） | fade 部分 events 格、slide 部分 spatial 格，**成对取**，不许一侧 spring 一侧 tween 自由搭配 | S2 |
| 时长型语义（停留时长、延迟、步进） | **不是动画规格**，保持具名常量（`MessageDwell`/`ActionDwell`/`StaggerStep`/`ChartStagger` 等） | 这类数值管“等多久再动”，与 MotionScheme 的“怎么动”正交，不迁 |

迁移纪律：**先对表、后换源**——每处动画先判定属于哪一格、属于哪一类（规格类/时长类/手势类），再把来源换到桥；判定不清的动画在提交说明里写明归类的争议点，不许默认塞进 default。官方未公布六格数值，验收核对“格子选对”不核对时长相等；但同一动画迁移前后肉眼手感应无“明显变慢/变弹”——若肉眼可辨差异，优先怀疑选错了格（fast↔default），不是去微调项目内数字。

### 4.3 禁止散落魔法数字（守成门禁）

- 任何 `tween(数字)`、`spring(dampingRatio = 数字, stiffness = 数字)`、`CubicBezierEasing(...)` 只许出现在 `PrismMotion.kt`（时长 token 与命名常量层）。屏幕层连“`tween(180)` 这种明显抄来的时长”都不许——用现有 token 名（`PrismMotion.Quick` 等）或桥的新方法。
- 每一步提交前执行者自跑附录 A 的两条门禁 grep（核心 tween/spring 数字直调应为 0、`ShowerComponents` 的冗余 tween import 为 0），把输出（或“0 命中”）贴进提交说明；验收者复跑，两边一致才算过。
- 注意误报口径：`motion.tween(PrismMotion.X)` 是合规写法、不是直调核心 `tween`；偏移比例 `it / 3`、`it / 12` 是几何比例不是时长，不在门禁内（但 S2 后 push/pop 的比例仍保留具名注释）。

### 4.4 手势/跟手类弹簧的例外（有边界）

以下弹簧直接决定手指跟随手感，参数与拖拽时序强耦合，MotionScheme 的离散格子表达不了（官方 scheme 面向“放手后的过渡”，不是全程跟手曲线）：

- 按压：`PrismSpec.pressDown/pressUp`（0.7/900、0.9/500）及 `PrismPress` 的 Animatable 三路（hover/focus/press，`PrismPress.kt:63-72`）；
- 拖拽吸附：`PrismSnapSheet`、`PrismDragSnap`、`PrismWheelPicker` 的 settle（`wheelSettle`，`StiffnessMediumLow`）；
- 课表跟手：`TimetableScreen` 的 Animatable 跟手（标杆逻辑，§2.7）；
- GPA 指针落位 `pointerLand`、Dock 指示器刚度这类“已调到位的具名参数”——Dock 指示器是离散切换可入格，指针落位也可入格复核，但迁移时若手感判异，保留具名参数 + 注释「为何不入格」，不许无声改值。

例外不是豁免：例外项仍须走 `PrismMotionConfig.spec(...)` 过 snap 闸（现行 press/wheel 已这么做），且每项保留具名常量 + 一行注释说明不入格的原因。验收时例外清单与本表逐项对账，对不上表的新增例外判不通过。

### 4.5 尊重系统值（reduce motion / 动画时长倍率）

- **开关语义不变**：系统动画缩放为 0（开发者选项“动画时长缩放/过渡动画缩放”任一为 0，或无障碍“移除动画”）时，经 `PrismMotionConfig` 的规格一律 snap；无限动画（Skeleton 扫光、Refresh 转圈、About 品牌扫光、LoadingIndicator 形变）一律停建（现行三处 infinite 站点已有 `if enabled` 分支，S5 逐一确认；`PrismLoadingIndicator` 的静态环兜底是正确范式，新组件照抄）。
- **倍率语义明确不做**：现行 `animationsEnabled()` 只判 `> 0f`、不读倍率大小；本轮**维持**该语义并在 `PrismMotion.kt` 注释里写清“倍率（0.5×/2×）不缩放时长/弹簧，只认开闭”，原因是 MotionScheme 的弹簧规格没有倍率入口，硬乘时长会让 tween 与 spring 两套节奏脱钩。此为有意决策、非遗漏；若产品后续要跟倍率，另立项（届时需在桥层对 tween 类做时长换算、spring 类保持不变，并真机验证）。
- **原生例外要销账**：§2.2 列出的原生动效（Rail 指示器、Slider、Dropdown、PullToRefresh、以及主题 scheme 本身喂的原生组件动画）在 reduce-motion 下的实际行为不能靠推断，必须在 S6 于真机把两项缩放置 0（含运行期切换）逐项实测并回填 `PrismMotion.kt` 的例外注释（测过销一项、测不过保留并写明处置）。特别地：**不得以“Prism 已 snap”推断原生组件也已停**（现行注释已有此警示，继续有效）。

### 4.6 性能注意（写进各步验收，不许“功能对了但掉帧”）

- **布局相动画优先走 layout/draw 相**：现状优良传统（如 Dock 胶囊用 `offset {}` lambda 只触发布局、`PrismPress` 用 Animatable 读数在 draw 相）必须保持；迁移规格时不许把 `graphicsLayer`/`offset` 回退成“状态每帧重组”的写法。新增 `animate*AsState` 时优先用 lambda 形式（`progress = { … }`）避免整树重组。
- **列表项动画克制**：`animateItem` 只给会增删/重排的列表（Today 待办、Homework 分组、Classroom、Shower 设备），静态长列表不加；`animateContentSize` 不许套在整屏 `Column` 或 Lazy 整列上（现状 49 处多为行内/卡内，维持该粒度）。
- **无限动画全屏唯一**：同屏循环动效 ≤1（沿用 2026-12-02 计划的克制线）；LoadingIndicator 形变在小尺寸多实例（列表行内多个小 loading）时要数个数，超过 3 个同屏可见须在提交说明里报数。官方 1.6 release notes 提到 LoadingIndicator 的形变共享优化（组合更快）不在 1.5 线内——1.5 下多实例成本须靠“少放”控制，不要假设有共享优化。
- **scheme 实例稳定**：`remember { MotionScheme.expressive() }`（§4.1）+ 桥的规格方法以 `remember(scheme, enabled)` 缓存返回的 spec 实例，避免动画 API 每帧拿到新 spec 对象导致动画重启。

### 4.7 不做清单（本轮禁止顺手做）

- ❌ 不按屏切换 `standard()`/`expressive()`、不嵌套主题造“局部 scheme”；
- ❌ 不改导航结构、路由、页面信息架构（转场只换规格来源）；
- ❌ 不动业务请求/数据/协议；不给每秒刷新内容（倒计时类）加动画（沿克制线）；
- ❌ 不引入 `SharedTransitionLayout` 容器变换（2026-12-02 计划已定为 P2，本轮不翻案）；
- ❌ 不为了用 Expressive 组件而改页面布局（如把 wrap 的 chip 行改成 ButtonGroup 的单行溢出菜单）——布局让步即判废（§3.5 之 4）。

---

## 5. 分步提交计划（每步独立提交、独立验证）

步序原则：**地基（升版→接桥）→ 规格层收口 → 通用组件两组 → 原生例外销账 → Expressive 试点（各自独立可撤）→ 按屏幕组迁移 → 补测收尾**。每步验收命令：编译类改动以 `:app:testDebugUnitTest`（含编译）为主 proof，高风险步加 `:app:lintDebug`；纯文档/注释步单测即可。手工项（真机 reduce-motion）写在步内、不能用命令替代、不能跳过只写“已测”——要写清设备结论（已测/未测，判废处理见 §7）。

### 5.1 S0 — 版本升级：material3 rc01 → 1.5.0 stable

- **范围**：`gradle/libs.versions.toml`（仅 `material3` 一行 `1.5.0-rc01 → 1.5.0`，并更新行上方的选版注释为稳定版理由）。
- **具体改动**：只改版本行与注释。若编译因实验注解变化报错：**保留** `@OptIn`（预期内，stable 总表与 rc01 可能仍有实验残余，以编译器为准）；若 Slider 签名在 stable 再变，按官方 stateful 示例只修 `PrismControls.kt` 的 `PrismSlider` 一处并在提交说明标注。**不删** `Theme.kt`/`PrismControls.kt` 现有 OptIn，除非编译器确认多余且 lint 无“unused opt-in”告警（以实际 lint 输出为准）。
- **验收**：`./gradlew :app:dependencies --configuration debugRuntimeClasspath | grep material3` 确认解析版本 `1.5.0`；`./gradlew :app:testDebugUnitTest :app:assembleDebug` 全绿；`./gradlew :app:lintDebug` 无新增 error（基线：0 error，本步允许因版本变化新增的 deprecation 以 error 出现——出现即修，不许加豁免进 `app/lint.xml` 蒙混）。
- **建议提交**：`chore(deps): material3 1.5.0-rc01 升至 1.5.0 stable`

### 5.2 S1 — 接桥：PrismMotionConfig 消费 MotionScheme（不换任何调用点）

- **范围**：`ui/prism/PrismMotion.kt`；`ui/theme/Theme.kt`（provider 位置与 scheme remember）。
- **具体改动**：
  1. `Theme.kt`：把 `PrismMotionProvider` 从 `MaterialTheme` **外层**移到 `MaterialTheme` 内容内（现行外层拿不到 `MaterialTheme.motionScheme`——这是接桥的前提，见 §2.2 证据 `Theme.kt:103-111`）；`motionScheme = remember { MotionScheme.expressive() }`。
  2. `PrismMotion.kt`：`PrismMotionConfig` 增加 scheme 字段与六个具名工厂（`fastEffects()`/`defaultEffects()`/`slowEffects()`/`fastSpatial()`/`defaultSpatial()`/`slowSpatial()`），实现 = `if (enabled) scheme.xxxSpec() else snap()`。构造签名带默认兜底（预览/测试无主题时默认 `MotionScheme.expressive()` 实例，与既有“无根部提供者时回退观察”的兼容路径一致，但要在注释写清这条兜底只给预览/测试、正式链路必经主题）。
  3. 旧 `tween()/springSmooth()/springSnappy()` 工厂**原样保留**（本步零调用点变更），只在注释标注“待迁移期后收敛”。
- **验收**：`./gradlew :app:testDebugUnitTest :app:assembleDebug`；人工核对：主题里 scheme 为 remember 实例（读代码）。本步不改手感，任何肉眼可见变化即判失败回滚。
- **建议提交**：`feat(motion): PrismMotionConfig 接入 MotionScheme 六规格（调用点未迁移）`

### 5.3 S2 — 规格层收口：PrismSpec 的 val 转函数、转场改吃 scheme

- **范围**：`ui/prism/PrismMotion.kt`（`PrismSpec` 的 tab/push/pop/dialog/snackbar/fadeThrough）、`app/UnionApp.kt:783-808`（tabRoute/pushRoute 两组 NavHost 参数）。
- **具体改动**：`tabEnter/tabExit/pushEnter/pushExit/popEnter/popExit` 由 `val` 改为吃 `PrismMotionConfig` 的函数，fade 段取 effects 格、slide/scale 段取 spatial 格；**保留**位移比例（入场 `it/12`、退场 `it/24`）、tab 的 0.98→1 微缩放、“先退场再延迟淡入”的 fadeThrough 时序（延迟是时长语义、保留具名常量）。调用点去掉 `if (animationsEnabled)` 外层判断改为传 config 求值（config 关闭时规格即 snap，`EnterTransition.None` 的硬兜底是否保留由 NavHost 语义定：若 snap 转场在 NavHost 下有闪帧实测，保留硬兜底并注释，二选一写清、不许两样都留着说不清）。`dialogEnter/snackbarEnter` 等已有 config 函数的结算段同批改吃 spatial 格。
- **验收**：`./gradlew :app:testDebugUnitTest :app:assembleDebug`，加 `:app:lintDebug`（动了 UnionApp 导航面）；手工：tab 切换/push-pop 各走一遍、置系统缩放 0 后方向感不丢（无动画直切可接受、方向性残留动画不可接受）。
- **建议提交**：`refactor(motion): PrismSpec 转场规格改吃 MotionScheme（保留位移比例与时序）`

### 5.4 S3 — 通用组件组 A（状态类控件）：只换规格来源

- **范围**：`ui/prism/PrismSwitch.kt`、`PrismControls.kt`（Chip/ValueChip/IconButton 的颜色与对勾、`PrismButton` loading 交叉淡）、`PrismComponents.kt`（ToggleRow 副标题 `animateContentSize`、`PrismInlineActionReveal`、IconButton tint、Button 的 `contentAlpha`）。
- **具体改动**：颜色/alpha → `defaultEffects`/`fastEffects`（对勾淡入缩放：alpha 走 effects、scale 走 spatial，成对）；`inlineAction` 展开的 expandHorizontal 走 spatial、fade 走 effects。**完整保留 1c562be 的全部动画点位**（§2.6 之 1）与参数语义，只换来源。顺手删除 `ShowerComponents.kt:7` 冗余的 core tween import（属组 B 五文件之外的单点清理，写进本提交说明、逻辑零变化）。`PrismSlider` 若 S0 已动签名，本步只对其颜色类动画换格，不碰拖拽手感。
- **验收**：`./gradlew :app:testDebugUnitTest :app:assembleDebug`；手工：四类控件各走“开→关→loading”全程无硬切回归（对照 §2.6 清单逐项打勾）；门禁 grep（附录 A）输出 0 直调。
- **建议提交**：`refactor(motion): 开关/芯片/按钮动效改吃 MotionScheme（保留 1c562be 动画点位）`

### 5.5 S4 — 通用组件组 B（容器/拖拽/列表基建）：规格迁移，手势弹簧按例外表

- **范围**：`PrismDock.kt`（胶囊 `animateDpAsState` + 内容色）、`PrismSegmented.kt`（shape morph + 双色）、`PrismSnapSheet.kt`、`PrismDragSnap.kt`、`PrismWheelPicker.kt`、`PrismGpaRuler.kt`（指针落位）、`PrismAnimatedText.kt`、`PrismMessenger.kt`、`PrismRecordTable.kt`、`ui/common/ScreenScaffold.kt`（`StateContent` 的 AnimatedContent：`ScreenScaffold.kt:191-197`）、`PrismProgressRail.kt`。
- **具体改动**：离散状态动画（Dock 胶囊、Segmented 形变/颜色、AnimatedText、StateContent 淡入淡出、ProgressRail）改吃对应格；手势类（SnapSheet 吸附、DragSnap、WheelPicker settle、课表同源逻辑）按 §4.4 例外保留具名参数、补一行不入格注释，并确认仍过 `spec()` snap 闸。`PrismDock` 的 `offset {}` lambda 布局相写法不许改回重组写法（§4.6）。`PrismSegmented` 的竖排回退与 `Role.RadioButton` 语义不动（这是 S7a 试点的对照基线）。
- **验收**：`./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug`；手工：Dock 五 tab 来回切、Segmented 横竖两种布局、SnapSheet 拖拽吸附、StateContent 四态切换，均无手感异变（可辨差异按 §4.2 先查选格）。
- **建议提交**：`refactor(motion): Dock/分段/状态容器动效改吃 MotionScheme（手势弹簧保留具名例外）`

### 5.6 S5 — 无限动画与装饰动画审计（只审计+必要时补闸，不换组件）

- **范围**：`PrismSkeleton.kt`（shimmer）、`PrismRefreshButton.kt`（旋转）、`AboutScreen.kt`（品牌扫光）、`PrismControls.kt` 的 `PrismLoadingIndicator`/`PrismLoadingBlock`。
- **具体改动**：逐站点确认“动画关 → 不构建 infiniteRepeatable”（Skeleton/Refresh/About 现行都有 `if (enabled)` 分支，复核并把结论写进对应文件注释一行）；确认同屏无限动画 ≤1 的既有页面不被新增无限项打破（§4.6）。LoadingIndicator 维持现有单点 OptIn 与静态环兜底，不扩散到新文件；若同屏小 loading 实例 >3，提交说明报数并说明为何可接受（或合并为一处）。
- **验收**：`./gradlew :app:testDebugUnitTest :app:assembleDebug`；手工：两项缩放置 0 运行期切换，三个无限站点全停（轮询列表页抽查 Skeleton/下拉刷新一页）。
- **建议提交**：`fix(motion): 无限动画站点审计确认关动画停建（补注释结论）`（无代码改动则改为仅注释提交；确实无改动可与 S4 合批但须在 S4 提交说明列结论）

### 5.7 S6 — 原生例外销账（对应 §2.2 既有清单，逐项实测）

- **范围**：`PrismDock` 的 `NavigationRailItem`（中等宽度布局）、`PrismControls.PrismSlider` 与 `PrismDropdownField`（菜单与尾部图标）、`PrismScreenState.PrismRefreshContainer` 的下拉指示器、主题 scheme 喂的其余原生组件动画。
- **具体改动**：以真机实测表回填 `PrismMotion.kt:241-249` 的例外注释——已测项写设备与结论、未测项保留原文。处置分三档：①已随系统停 → 销账；②不停但可通过参数传入 snap/None 规格 → 在 Prism 包装层补闸（唯一动点，写明）；③不停且无参数入口 → 保留为登记例外（写明 API 层原因），不许假装已接入。若发现 `PullToRefreshDefaults.LoadingIndicator`（实验性）在 1.5 下可经 `PrismRefreshContainer` 显式传入且实测关动画可控，可在此步作**登记项**写明结论，但不在本步启用（启用与否列入 S7 试点池，单独裁）。
- **验收**：`./gradlew :app:testDebugUnitTest :app:assembleDebug`（注释步）或含补闸时加 `:app:lintDebug`；手工实测记录表（设备、系统版本、两项缩放值、运行期切换结果）贴提交说明或 PR 描述，缺记录判未完成。
- **建议提交**：`docs(motion): 原生动效例外真机销账（reduce-motion 实测结论）`（含补闸时前缀改 `fix(motion):`）

### 5.8 S7a — 试点：ButtonGroup 替一个分段控件场景

- **范围**：先报候选（`PrismSegmented` 的使用页里挑**选项固定、横排不溢出**的一处，如设置类二三项选择；候选页写入提交说明），只动该页该处 + 必要的 Prism 层薄包装（不改 `PrismSegmented` 本体语义）。
- **具体改动**：用 `ButtonGroup` + 子项 `Modifier.animateWidth`（按官方签名，含 `ButtonGroupScope`），选中语义保持单选（对照基线的 `selectableGroup`+`RadioButton`）；溢出进菜单的行为在候选页若会发生（窄屏/大字号下子项超宽），直接判废回退，不许靠横滑/缩字硬撑。
- **验收**：`./gradlew :app:assembleDebug :app:lintDebug` + §3.5 五判据逐条记录（读屏、48dp、大字号 2.0 倍下不溢出、关动画无形变残留）；判废则本步无代码提交、只在进度记录写“判废+原因”（见 §7）。
- **建议提交**：`feat(motion): ButtonGroup 试点替换〈页名〉分段选择（判据见设计 §3.5）`

### 5.9 S7b — 试点：ToggleButton 替一处二进制筛选

- **范围**：`ClassroomFilters.kt`（或另一处“按钮模拟切换”的筛选位，提交说明报候选与现状证据）、必要的 Prism 薄包装。
- **具体改动**：用 `ToggleButton` 家族中与视觉语言最接近的一档（提交说明写所选档位与理由——filled/tonal/outlined 只选一），形变三态用默认 `ToggleButtonDefaults`，不许逐页改形状参数；**不碰** `PrismSwitch`（开关语义不同：Switch 是即时显隐设置项，ToggleButton 是带文案的切换按钮）。
- **验收**：同 §3.5 五判据 + `:app:assembleDebug :app:lintDebug`；判废路径同 S7a。
- **建议提交**：`feat(motion): ToggleButton 试点替换〈位置〉筛选切换`

### 5.10 S7c — 试点：LinearWavyProgressIndicator 替一条确定性进度轨

- **范围**：`PrismProgressRail.kt` 的调用方里挑一条**纯等待/完成度**语义的进度（如电费余额距阈值类展示轨，提交说明报候选）；不动 ElectricBarChart 的柱状数据可视化本体。
- **具体改动**：`LinearWavyProgressIndicator(progress = { … })` 确定性重载，`amplitude` 降到不干扰读数的水平（提交说明写取值与理由），颜色取主题色；关动画/无障碍下轨仍读得出进度（读屏进度语义验证）。indeterminate 波形不用于列表 loading（Skeleton 已覆盖）。
- **验收**：同 §3.5 + `:app:assembleDebug`；判废同上。
- **建议提交**：`feat(motion): LinearWavyProgress 试点替换〈轨位置〉进度条`

### 5.11 S7d — 试点：SelectableDropdownMenuItem 替一处单选菜单项

- **范围**：`PrismControls.PrismDropdownField` 的菜单项层，或其单个调用页（`TimetableSchedulePicker` 一类单选场景，提交说明报候选）。
- **具体改动**：菜单项换 `SelectableDropdownMenuItem`（stable），选中语义用其单选支持语义替代手写对勾；菜单弹出动画走原生（S6 已销账的前提下才试点）。
- **验收**：同 §3.5 + `:app:assembleDebug :app:lintDebug`。
- **建议提交**：`feat(motion): SelectableDropdownMenuItem 试点替换〈位置〉单选菜单`

### 5.12 S8a — 屏幕组 Today + Homework（规格迁移 + 残留硬切补齐）

- **范围**：`ui/screens/today/TodayScreen.kt`（1886 行，大文件：`animateItem` 10 处、AnimatedContent 2 处、tween 热点）、`ui/screens/homework/`（HomeworkScreen 为主、HomeworkLoginScreen 补核）。
- **具体改动**：既有动画换格（`animateItem` 的 placement/fade 走 spatial/effects 成对）；残留 `when(state)` 硬切改走 `StateContent`（S4 已迁格）；HomeworkLoginScreen 若零动画属继承转场则在矩阵标“继承（NavHost push）”，不强加页内动画。
- **验收**：`./gradlew :app:testDebugUnitTest :app:assembleDebug`；手工：Today 待办增删/排序、两处 AnimatedContent 内容切换、下拉刷新全程。
- **建议提交**：`refactor(motion): 今天/作业组动效改吃 MotionScheme`

### 5.13 S8b — 屏幕组 Study（课表只换源不换逻辑）

- **范围**：`ui/screens/study/`（含 TimetableScreen 的 Animatable 跟手与邻周预览——**逻辑禁区**，仅 settle 段规格换源；Grades/Academics/Evaluation/CourseSelect/Affairs/Detail/TimetableSettings）。
- **具体改动**：各页 `AnimatedContent`/`Crossfade`/`animateContentSize` 换格；Evaluation 双 AnimatedContent 的时序保留；AffairsScreens/CourseSelect/RouteWrappers 零动画文件逐个判：继承转场够用则标继承、属状态硬切则补 `StateContent`（该补的在提交说明列页名与证据）。
- **验收**：`./gradlew :app:testDebugUnitTest :app:assembleDebug`；手工：课表左右滑跟手+松手落点（对照 §2.7 标杆，差异即回滚本页改动）、成绩筛选结果切换。
- **建议提交**：`refactor(motion): 学习组动效改吃 MotionScheme（课表跟手逻辑不变）`

### 5.14 S8c — 屏幕组 Life

- **范围**：`ui/screens/life/` 13 文件（Electric 4 AnimatedContent、Shower 三件套、Classroom 筛选/列表、LifeScreen 双 AnimatedContent、ElectricBarChart 的 Animatable 生长、LifeServiceCard 的数值切换）。
- **具体改动**：换格为主；ShowerReservation/Session/锁定脚手架零动画页逐个判定继承或补状态切换；ElectricBarChart 入场步进（`ChartStagger` 时长语义保留）与柱高动画分开记账（步进不入格、柱高 spatial 可入格）。
- **验收**：`./gradlew :app:testDebugUnitTest :app:assembleDebug`；手工：电费页切换与图表入场、洗浴设备列表、空闲教室筛选结果过渡。
- **建议提交**：`refactor(motion): 生活组动效改吃 MotionScheme`

### 5.15 S8d — 屏幕组 Me + Onboarding

- **范围**：`ui/screens/me/`（Settings/Credentials/Reminders/Privacy/Help/About/Licenses/AccountStatus/MeScreens）、`ui/screens/onboarding/`（Welcome/Intro 动画链/三登录页/BindElectric/BindDone）。
- **具体改动**：Crossfade 站点（Credentials 2、Settings 2 等）换 effects/fadeThrough 成对规格；Privacy/Reminders 的 `PrismInlineActionReveal` 调用只核对不改结构（§2.6）；OnboardingIntro 的多步动画链保留序列语义、只换格；WelcomeScreen 品牌入场若属 hero 可用 `slowSpatial`（全仓唯一允许 slow 的两类场景之一，另一类是 dialog，提交说明标明）。
- **验收**：`./gradlew :app:testDebugUnitTest :app:assembleDebug`；手工：引导链步骤切换、设置页开关全程（对照 1c562be 清单）、关于页品牌扫光关动画停建（S5 结论复核）。
- **建议提交**：`refactor(motion): 我的/引导组动效改吃 MotionScheme`

### 5.16 S9 — 补测与收口

- **范围**：`app/src/test/` 新增动效桥单测、`PrismMotion.kt` 注释收尾、本文档状态回填（§6 勾销）。
- **具体改动**：单测覆盖——①`PrismMotionConfig(enabled=false)` 的六工厂均返回 `snap` 型规格（以类型/行为断言，不依赖内部弹簧参数）；②enabled 时六工厂返回非 snap 且 fast/default/slow 三档互不相等（以实例或参数可辨性为准，实现方式由执行者选可测的那种，测不到的点写进测试注释说明为何）；③`animationsEnabled` 的判定逻辑纯函数化后补双开关真值表（若需为此抽纯函数，只许抽判定层、不许改读取时机）。旧 tween/spring 工厂若 S3/S4 后已无调用点，在本步删除并跑门禁 grep 确认；仍有调用点则保留并在注释更新剩余清单，不许强删。
- **验收**：`./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug` 三绿（全量基线对照：298 单测 + 新增用例全过、lint 0 error）；附录 A 全部命令复跑输出与本文计数表对账，差异（迁移后直调数变化等）写进本文档 §2.3 的增补注记，不许直接改旧数字冒充复跑。
- **建议提交**：`test(motion): MotionScheme 桥单测与文档收口`

---

## 6. 全应用覆盖矩阵（验收者逐项勾销）

S9 回填口径：`☑` 仅表示已验收的代码/审计或继承/出范围判定，**不表示实体设备 M 完成**。`T`=`:app:testDebugUnitTest`，`A`=`:app:assembleDebug`，`L`=`:app:lintDebug`，`AT`=`:app:assembleDebugAndroidTest`（只编译）。各行 `☑T/A/L` 引用相应步骤及当前全量构建门禁，不表示每页都有独立 JVM 行为测试。`P` 是已归档的容器仪器/像素或语义证据，**不等于真机、TalkBack 真人走读或主观手感**；所有这些未在实体设备完成的项保留 **M 待真机**。

| # | 屏幕/组件 | 设计基线（历史证据） | 落地结果 / 边界 | MotionScheme 规格 | 状态 / 步骤 / 提交 | 验证（分层） |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | 主题 UnionTheme | expressive 已接入但无人读 | remember scheme；Provider 在主题内；S0 解析版本 1.5.0 | 全局 expressive | ☑ S0 `abafcd6`；S1 `eac76f8` | ☑T/A/L；主题静态核验 |
| 2 | 桥 PrismMotionConfig | 手写 tween/spring 平行体系 | 六格缓存/snap 闸；S9 新增 17 纯 JVM 用例、只抽双缩放判定层 | 六格齐 | ☑ S1 `eac76f8`；S9 本提交（测试待独立验收） | ☑T/A/L/AT；S9 定向17/17+全量315/315，无设备 |
| 3 | UnionApp tab/push/pop | val 直捕 tween、硬兜底 | 函数化；保留 /12、/24、tab 微缩及 fadeThrough 先退后入；NavHost None 兜底保留 | effects+spatial | ☑ S2 `81b036a` | ☑T/A/L；M 待真机：tab/push/pop、快速切换及运行期缩放 |
| 4 | PrismDock（含 Rail） | 胶囊 560、内容色；Rail 原生 | 离散胶囊/内容色入格，offset{} 不动；Rail S6 为③保留，非销账 | spatial+effects；Rail 原生例外 | ☑ S4 `3eda085`；S6 `c4a1864` | ☑T/A/L；P Rail 五缩放组；M 待真机：中等宽 Rail/五 tab 手感 |
| 5 | PrismPress / pressScale | hover/focus/press 三路 | 原具名时序/按压参数保留，仍过 spec/tween 闸 | §4.4 手势例外 | ☑ S4 `3eda085` | ☑T/A/L；M 待真机：按压/hover/focus 主观与停动 |
| 6 | PrismSwitch / ToggleRow | 1c562be 的 thumb/对勾/色与副标题 | 点位不删；alpha 与缩放分属两格 | effects+spatial | ☑ S3 `a6ba827` | ☑T/A/L；P 组件回归；M 待真机：完整开关过程/TalkBack |
| 7 | PrismInlineActionReveal | 三处横向展开已收口 | 共享组件换格；Privacy/Reminders 三完整调用块不改 | effects+spatial | ☑ S3 `a6ba827`；S8d `2224c55` | ☑T/A/L；M 待真机：三处展开观感/走读 |
| 8 | Button/IconButton/Chip/ValueChip | loading 交叉淡、对勾/启停色齐 | 只换源，不改回 if 硬切；加载器多实例债务另记 | effects+spatial | ☑ S3 `a6ba827` | ☑T/A/L；P 组件回归；M 待真机：loading/对勾全程与触控 |
| 9 | PrismSegmented | morph、双色、竖排回退/RadioButton | 本体规格入格、语义/竖排不动；专用试点见30 | spatial+effects | ☑ S4 `3eda085` | ☑T/A/L；M 待真机：横竖布局/大字号/主观形变 |
| 10 | dialog/snackbar / Messenger | 已是 config 函数 | 成对取格；dialog 实际退场结束再卸载，不再靠固定延时 | effects+spatial；dialog hero slowSpatial | ☑ S2 `81b036a`；S4 `3eda085` | ☑T/A/L；M 待真机：时序/方向/卸载观感 |
| 11 | SnapSheet / DragSnap | 自研拖拽吸附 | sheetIn 原弹簧/共享进度退场保留；DragSnap 不建规格 | 手势例外+具名时长 | ☑ S4 `3eda085` | ☑T/A/L；M 待真机：跟手/取消/吸附/退出 |
| 12 | WheelPicker | 中低刚度 settle | 原 wheelSettle，经 spec 闸、关闭直接落位 | 手势例外 | ☑ S4 `3eda085` | ☑T/A/L；M 待真机：滚动/取消/松手 |
| 13 | StateContent | 四态淡入淡出 | effects 成对+显式 spatial 尺寸，关闭 None/null | effects+spatial | ☑ S4 `3eda085` | ☑T/A/L；M 待真机：各宿主四态整屏回归 |
| 14 | Skeleton/ProgressRail/Refresh/Loading | 自研循环三站点、原生加载器 | 停建闸审计成立；ProgressRail/StepBar 入格；多实例≤1未达，不声称全局满足 | effects/spatial；周期时长保留 | ☑ S4 `3eda085`；S5 无独立提交、审计随S4；S7c见32 | ☑T/A/L；P 减少动效组件回归；M 待真机：循环停动/性能；去重债务见2.3a |
| 15 | AnimatedText / DropdownField | 文本滑入淡、菜单原生 | 文本位移/alpha/尺寸入格；S6 尾图标①、菜单③；S7d 仅组件层 | effects+spatial；原生例外 | ☑ S4 `3eda085`；S6 `c4a1864`；S7d `812b804` | ☑T/A/L；P 菜单3/3；M 待真机：文本/菜单/TalkBack，非生产页覆盖 |
| 16 | Today | animateItem×10、AnimatedContent×2 | 成对换格、保留稳定键和独立数据源，不添加整页状态重排 | spatial+effects | ☑ S8a `0fe6bfd` | ☑T/A/L/AT；P 关缩放可达Today smoke；M 待真机：待办增删/排序/刷新整屏 |
| 17 | Homework | 已有 phase/列表动画 | 规格迁移、状态/键不变；app夹具失败另登记 | effects+spatial | ☑ S8a `0fe6bfd` | ☑T/A/L/AT；M 待真机：作业全屏/列表回归 |
| 18 | HomeworkLogin | 零自有规格 | 两条登录路由继承 NavHost push+共享表单控件，不强加入场 | 继承S2 | ☑ S8a `0fe6bfd`（S8d复核） | ☑T/A/L/AT；M 待真机：登录与返回 |
| 19 | TimetableScreen | 跟手+settle 标杆 | S8b 整文件仅两处fade替换；S4具名settle例外/snap闸保留，跟手/取消/邻周/换周逐字不变 | effects+手势例外（settle不入格） | ☑ S4 `3eda085`；S8b `2716ea3` | ☑T/A/L/AT；M 待真机：左右跟手/落点/取消/跳周，不以整文件断言冒充手感 |
| 20 | Academics/Grades/Evaluation/CourseSelect | 状态/展开部分站点 | 尺寸/箭头入格；Evaluation双层target/key/并行时序不动；选课已有StateContent继承 | effects+spatial | ☑ S8b `2716ea3` | ☑T/A/L/AT；P Evaluation编辑器4/4；M 待真机：成绩筛选/评教全程 |
| 21 | Study其他四零规格文件及详情 | Affairs/CourseSelect/RouteWrappers/NoticeBody无自有规格 | 事务/通知详情/选课确认静态继承导航；学籍/通知已有PrismScreenStateContent，考试包装委托已有StateContent的ExamsScreen；正文不逐段入场；Detail/Settings仅换格 | 继承+effects/spatial | ☑ S8b `2716ea3` | ☑T/A/L/AT；M 待真机：各详情/事务/通知/课程整屏回归 |
| 22 | Life + LifeServiceCard | 两服务状态AnimatedContent及数值切换 | effects淡变、spatial尺寸/位移；原入场进度拆alpha/位移，保留graphicsLayer读取 | effects+spatial | ☑ S8c `ff2be19` | ☑T/A/L/AT；M 待真机：两卡四态/数值；每卡2 Skeleton债务 |
| 23 | Electric+BarChart | 页内AnimatedContent×4、柱生长 | 柱高defaultSpatial；ChartStagger=30及180上限原样属于等待时长；配置变化取消旧驱动 | effects+spatial，步进不入格 | ☑ S8c `ff2be19` | ☑T/A/L/AT；P Chart标签2/2、Electric布局1/1；M 待真机：图表入场/数据切换/整屏 |
| 24 | Shower列表/设备/锁定/预约/会话 | 列表有动画，锁定三文件零自有规格 | 三件套换格；Reservation/Session/LockedScaffold继承共享控件；Q19锁定接管/结束待确认安全硬切与秒级直达保留，不硬塞StateContent | effects+spatial/安全直切 | ☑ S8c `ff2be19` | ☑T/A/L/AT；M 待真机：设备/预约/会话全路径；ShowerReady stub超时另记 |
| 25 | FreeClassrooms / Filters / Components | 筛选/面板/列表动画 | fadeThrough编排保留、列表成对换格，数字网格/草稿逻辑不动 | effects+spatial | ☑ S8c `ff2be19`；S7b见31 | ☑T/A/L/AT；M 待真机：真实筛选/重排/教务登录后整屏 |
| 26 | Profile/AccountStatus/Credentials | 既有Crossfade/状态动画 | 九处总账内Profile1/徽标1/凭证2；effects双向共用，尺寸spatial | effects+spatial | ☑ S8d `2224c55` | ☑T/A/L/AT；M 待真机：账号体检/凭证整屏，≤5/≤9多实例债务 |
| 27 | Settings/Reminders/Privacy | Settings两Crossfade；三处揭示已收口 | 只换格；Privacy整文件不改，三处揭示条件与1c562be一致 | effects+spatial/共享继承 | ☑ S8d `2224c55` | ☑T/A/L/AT；M 待真机：主题/开关/三处揭示/TalkBack；scrollTo基线另记 |
| 28 | About/Licenses/Help | 品牌扫光、FAQ、读取Crossfade | About扫光周期/停建分支原样，下载进度与FAQ尺寸spatial；许可/结果effects | effects+spatial；周期保留 | ☑ S5 审计随S4 `3eda085`；S8d `2224c55` | ☑T/A/L/AT；M 待真机：扫光运行期停动/FAQ/许可整屏 |
| 29 | Welcome/Intro/登录×3/BindElectric两路由/BindDone | Intro组合链，表单部分动画 | 保留expand+fade+slide并行与/12、异步读取顺序；Welcome零品牌入场继承导航，不用slowSpatial；Wavy另见32 | effects+spatial/继承 | ☑ S8d `2224c55`；第三登录继承S8a `0fe6bfd` | ☑T/A/L/AT；M 待真机：引导各步/登录/绑定端到端；旧WelcomeFlow另记 |
| 30 | ButtonGroup试点 | 原电费用量详情二选一 | 专用ElectricUsageMetricSelector；保留两短标签/48dp/单选；仅enabled挂animateWidth，原Segmented不动 | 原生FastSpatial+桥effects/spatial | ☑ S7a `356dce6`；测试修正 `37f78c9` | ☑T/A/L/AT；P 修正后6/6；M 待真机：真人TalkBack/视觉/按住中缩放及认证后整屏 |
| 31 | ToggleButton试点 | 空教室节次快捷预设 | 仅FilledTonal档，草稿/应用/布局不动；原生有限形变不假装接桥 | 原生FastSpatial/DefaultEffects | ☑ S7b `55612a1`；测试修正 `e0ef38c` | ☑T/A/L/AT；P 修正后6/6；M 待真机：五判据未实测部分、运行期缩放/整屏 |
| 32 | LinearWavyProgress试点 | 欢迎页1/5完成度轨 | 确定性、幅度0.15；关闭零速/零幅并重建节点；不扩到数据图或列表 | 原生波形，显式停动（非六格曲线） | ☑ S7c `d0f49b5` | ☑T/A/L/AT；P 12/12及111/000/101/110/011帧证据；M 待真机：真人走读/观感/整屏 |
| 33 | SelectableDropdownMenuItem试点 | PrismDropdownField菜单项 | 组件层单选语义/48dp/回调/关闭；**无生产调用页，无生产屏幕覆盖**，不是课表已采用 | 原生shape/color；菜单例外保留 | ☑ S7d `812b804`；测试修正 `3cf13cf` | ☑T/A/L/AT；P 修正后3/3；M 待真机：组件真人TalkBack/停动，未来生产采用另验 |
| 34 | Glance课表/生活小组件 | 系统远端视图 | ☑出范围：不适用Compose MotionScheme，仅保留刷新；未将编译称为桌面功能回归 | 不适用 | ☑ S9范围复核；S0 `abafcd6`至S8d `2224c55`构建覆盖 | ☑A；M 待真机：桌面刷新/点击，不属于本次动效迁移 |
| 35 | LockGate | 零页内规格 | ☑继承共享按钮/提示；安全门控刻意硬切（源码Q19），锁定时业务子树不组合，不强加导航fade或尺寸动画 | 共享继承/安全直切 | ☑ S8d `2224c55`范围判定；S9源码复核 | ☑A；M 待真机：锁定/验证/恢复整屏，不宣称已有转场 |

**步骤/门禁收口记录**：S0 `abafcd6`、S1 `eac76f8`、S2 `81b036a`、S3 `a6ba827`、S4 `3eda085`、S5 无独立提交审计、S6 `c4a1864`、S7a `356dce6`、S7b `55612a1`、S7c `d0f49b5`、S7d `812b804`、S8a `0fe6bfd`、S8b `2716ea3`、S8c `ff2be19`、S8d `2224c55` 均有提交/验收依据；S7测试侧补正 `37f78c9/3cf13cf/e0ef38c` 不改试点生产实现。S9 为本提交（标题 `test(motion): MotionScheme 桥单测与文档收口`，hash 以 git log 追溯，避免在提交内自引用）。S9 定向17/17后，执行 `./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug :app:assembleDebugAndroidTest --rerun-tasks --no-build-cache --console=plain`：**BUILD SUCCESSFUL in 8m45s，88 actionable tasks 全88 executed，51 suites / 315 tests，0 failures / 0 errors / 0 skipped，lint文本 No issues found / XML 0 issue，Debug与AndroidTest APK重建成功**。非actionable的preBuild/空assets任务仍显示UP-TO-DATE，不将其当可执行任务未跑；主/测试编译、单测、三组lint分析与四门禁均实际执行，无FROM-CACHE。日志 `/tmp/opencode/motion-s9/full-gates.log`，XML聚合与产物大小见同目录 `full-gates-summary.json`。本次 **未启动redroid、未运行设备仪器**；编译仍有35条既有空安全/copy可见性/Compose测试v1弃用等提示及两so未strip、配置期classpath提示，不把lint0误写成“编译零告警”。

**S6 原生例外持久登记（与 PrismMotion.kt 的 `c4a1864` 注释一致）**：原证据是 Android14/API34 redroid 容器、限1核，W/T/A=111/000/101/110/011均读回确认；不是实体真机。①Slider默认Thumb/Track与Dropdown尾图标是“当前实现无自主时间动画”的销账，不是“原生都注入Prism”。②本批没有可仅通过公开spec参数补snap的项目。③NavigationRailItem指示器、ExposedDropdownMenu、默认PullToRefresh指示/回位、Checkbox/RadioButton、OutlinedTextField、DatePicker、普通DropdownMenu仍登记：101（T=0,A=1）有原生过渡且公开API无spec入口；TextField的光标变化不用于精确停动销账。主题共用scheme不等于全部原生接入snap。PullToRefreshDefaults.LoadingIndicator仅登记、**未启用且reduced-motion未实测**。S7b/d新增的原生有限形变也不外推S6旧组件证据，运行期真机项继续待办。原JSON/三组仪器日志在 `/tmp/opencode/motion-s6/`，处置要点已同时入本节和桥KDoc，不依赖临时路径才能辨识结论。

**P 的可追溯边界**：S7修正后最终组件回归37/37（6+6+3+12+5+5），记录 `/tmp/opencode/b4-repair-summary.md`；S7c真实缩放帧记录 `/tmp/opencode/acceptance-b4-notes.md`；S8组件组17/17及Today关缩放smoke、app级失败归因在 `/tmp/opencode/acceptance-s8-notes.md`。早期S7失败记录不删除：节点计数、重建Text段落测量与不存在的StateDescription均已在测试侧据源修正后重跑，不把旧失败悄悄冒充通过。以上全部不是M真人TalkBack或所有认证页面端到端覆盖。

42 屏路由与本表映射：行 16-29 覆盖全部 `Screen` 枚举（Welcome/Login*/Bind*→29；Today→16；Timetable→19；Academics/CourseSelect 等→20-21；Life/Shower*/Electric*/FreeClassrooms→22-25；Profile/Credentials/Reminders/Settings/Privacy/About/Licenses/Help→26-28）；详情页走 push 转场（行 3）+ 页内状态动画（所在行）。验收时按 `Routes.kt` 枚举逐个 route 在本表找到行号，找不到行即矩阵缺行、判不通过。

## 7. 风险与回退

| # | 风险 | 触发信号 | 处置（按步） | 回退 |
| --- | --- | --- | --- | --- |
| R1 | 版本升级 rc01→stable 断编译（Slider 再变更、注解增减） | S0 编译/lint 报错 | 只在 Prism 包装层修签名（官方 stateful 示例）；OptIn 以编译器为准，不预删 | 版本行改回 `1.5.0-rc01`，单提交 revert |
| R2 | 误升 1.6 alpha 或用上 1.6 才有的导航转场 API | 编译找不到符号 / 版本目录出现 alpha | 本轮版本线锁 1.5.0；1.6 转场记为后续立项，不在本轮以 alpha 顶替 | 删除该调用，恢复 S2 自研转场 |
| R3 | 实验性 API 后续变化（LoadingIndicator/MaterialShapes 等） | 升版编译错或行为变化 | LoadingIndicator 只许在 `PrismControls.PrismLoadingIndicator` 一处 OptIn（现状），其余文件不扩散；MaterialShapes 本轮不引入 | 包装层换回静态环/CircularProgress（兜底已存在于低动效分支） |
| R4 | 换格后手感明显变慢/变弹（如 tween 210ms 被 spring 拉长） | S2-S4 手工对照发现可辨差异 | 先查选格（fast↔default、effects↔spatial 是否选反）；仍不行则该动画保留具名 tween+注释“保留时长型规格”并登记为例外 | 单步 revert（每步范围已隔离），不连坐前面步 |
| R5 | 性能：布局相动画变重组、长列表套 animateContentSize、LoadingIndicator 多实例形变 | 滑动掉帧、列表滚动卡顿、帧率工具红旗 | §4.6 三条逐项查；小 loading 同屏>3 报数；dock 保持 offset lambda | 撤该处动画改状态直达（仍过 snap 闸），优先保帧率 |
| R6 | 无障碍误触发：reduce-motion 未停原生/无限动画、ButtonGroup 窄屏溢出、Wavy 干扰读数、FloatingToolbar 类保持展开 | S6 实测不过 / S7 判据 2、3 不过 | S6 三档处置（销账/补闸/登记）；试点判废即撤 | 试点单提交 revert；原生项无入口则登记例外并回填注释 |
| R7 | 高频跳转下 scheme/spec 实例抖动导致动画重启或状态丢失 | 快速来回切 tab 时转场复播 | §4.1 remember + §4.6 规格实例缓存；S1/S2 手工快速切换复测 | 回滚 remember 改动前的单点，保留接桥其余部分 |
| R8 | 课表跟手逻辑被误改（标杆回归） | S8b 手工左右滑 iOS 式跟手变“松手才动” | 立即 revert S8b 对 TimetableScreen 的改动；仅允许 settle 段一处换源 | `git revert` S8b 中该文件 hunk |
| R9 | 大字号/窄屏下试点组件溢出或截断（分段竖排基线被破坏） | S7a 在 2.0 倍字号下子项进菜单/截断 | 判废 ButtonGroup 试点，PrismSegmented 竖排回退保留 | revert 试点提交 |
| R10 | 动画铺过头：每秒刷新内容被加动画、同屏多个无限动效 | 倒计时抖动、多处同屏扫光 | §4.7 克制线复核；S5 已审计 | 撤该点动画，状态直达 |

### 7.1 回退总则

- 每步一提交即回滚单元；`git revert <步提交>` 为默认回退方式，禁止用 `git reset --soft` 混批、禁止跨步夹带格式化改动（格式化 diff 会让 revert 变脏）。
- S0 与 S1 是地基：S0 可独立回退；S1 回退后 S2-S9 不得继续，须从 S1 重走。
- S7 试点与 S3-S6/S8 规格迁移**互不依赖**（试点基线是迁移后的 Prism 组件）：试点判废只 revert 试点提交，不回退迁移成果。
- 全部回退后基线对照命令：`./gradlew :app:testDebugUnitTest :app:assembleDebug` 应回到 298 单测全绿（见附录 C）。

### 7.2 完成判据（设计层面）

本设计“完成”≠代码全改完，而是：§5 每步有提交或判废记录、§6 矩阵 35 行全勾销（继承/出范围行也要写判定依据）、附录 A 复跑计数已对账、S6 实测表归档、S9 三绿。任一缺失，验收结论只能给“未完成”，不能以“动画看起来更顺了”代偿。

S9 回填补充：本轮 `☑` 只结算代码迁移/审计和自动门禁，P 只引用已归档的容器证据。矩阵全部技术行有结论不等于 M 全通过；**实体真机主观手感、真人 TalkBack、各屏端到端与循环去重目标仍未完成**，不得用本次补测收口宣称“全部体验验收完成”。

## 8. 附录 A：盘点命令（DeepSeek 可原样复跑，计数已于 2026-12-11 在 `b5619d0` 实测）

在仓库根执行，`--include='*.kt'` 限定主源码 Kotlin。期望计数与 §2.3 表一致：animateAsState 77 / AnimatedVisibility 7 / AnimatedContent 21 / Crossfade 9 / spring() 6 / tween()总183 / infinite 13 / animateContentSize 49 / animateItem 15 / rememberPrismMotion 81 / PrismSpec 20 / MaterialTheme.motionScheme 0 / MotionScheme. 2。

1. `grep -rn -E --include='*.kt' 'animate[A-Za-z]*AsState' app/src/main/java | wc -l` → 77
2. `grep -rn -E --include='*.kt' '\bAnimatedVisibility\s*\(' app/src/main/java | wc -l` → 7；把 `\b` 换成 `AnimatedContent`/`Crossfade` 同理 → 21 / 9
3. `grep -rn -E --include='*.kt' '\bspring\s*(<|\()' app/src/main/java | wc -l` → 6（全在 PrismMotion.kt）
4. 核心 tween 直调门禁（收紧口径，期望 **0**）：`grep -rn -E --include='*.kt' '\btween\s*\(' app/src/main/java | grep -v 'PrismMotion\.kt' | grep -vE '\.tween\s*\(' | grep -v 'fun <T> tween' | wc -l` → 0。宽口径（只排除 `motion\.tween` 与定义行）剩 2 行：`PrismPress.kt:72 currentPrismMotion().tween(duration)`、`PrismSnapSheet.kt:142 PrismMotion.tween(...)`，均为带前缀合规调用，不要误报为违规。数字字面量直调：`grep -rn -E --include='*.kt' '\b(tween|spring)\s*\([^)]*[0-9]' app/src/main/java | grep -v 'PrismMotion\.kt' | wc -l` → 0
5. `grep -rn -E --include='*.kt' 'infiniteRepeatable|rememberInfiniteTransition' app/src/main/java | wc -l` → 13（真站点 3：PrismSkeleton/PrismRefreshButton/AboutScreen，其余为 import 与注释）
6. `grep -rn -E --include='*.kt' 'animateContentSize' app/src/main/java | wc -l` → 49；`'\banimateItem\s*\('` → 15
7. `grep -rn -E --include='*.kt' 'rememberPrismMotion\s*\(' app/src/main/java | wc -l` → 81；`'PrismSpec\.'` → 20
8. `grep -rn -E --include='*.kt' 'MaterialTheme\.motionScheme' app/src/main/java | wc -l` → 0；`'MotionScheme\.'` → 2（Theme.kt 接入 1 + PrismMotion.kt 注释 1）
9. 官方 Expressive 组件现状：`grep -rn -E --include='*.kt' '\b(ButtonGroup|ToggleButton|ElevatedToggleButton|FilledTonalToggleButton|OutlinedToggleButton|CircularWavyProgressIndicator|LinearWavyProgressIndicator|LoadingIndicator|ContainedLoadingIndicator|HorizontalFloatingToolbar|VerticalFloatingToolbar|MaterialShapes)\b' app/src/main/java` → 2 行（`PrismControls.kt:35` import、`:339` 调用，同为 `LoadingIndicator`）
10. 文件数与枚举数：`find app/src/main/java -name '*.kt' | wc -l` → 150；`grep -cE '^\s+[A-Z][A-Za-z]*\(' app/src/main/java/com/union/campus/navigation/Routes.kt` → 42
11. 主题唯一入口核对：`grep -rn 'MaterialTheme(' app/src/main/java --include='*.kt'` → 仅 `Theme.kt:104` 一处真调用（PrismTokens.kt:197 为注释）
12. `1c562be` 核对：`git show --stat 1c562be` → 5 文件（PrismComponents/PrismControls/PrismSwitch + PrivacyScreen + RemindersScreen），131+/61-

## 9. 附录 B：官方来源（2026-12-11 实抓，均成功取回正文）

| 主题 | URL |
| --- | --- |
| MotionScheme 接口、expressive()/standard()、六个 *Spec() | https://developer.android.google.cn/reference/kotlin/androidx/compose/material3/MotionScheme |
| MaterialTheme（含 motionScheme 属性、LocalMaterialTheme） | https://developer.android.google.cn/reference/kotlin/androidx/compose/material3/MaterialTheme |
| ExperimentalMaterial3ExpressiveApi 注解本体 | https://developer.android.google.cn/reference/kotlin/androidx/compose/material3/ExperimentalMaterial3ExpressiveApi |
| ButtonGroup 函数签名与 animateWidth 说明 | https://developer.android.com/reference/kotlin/androidx/compose/material3/ButtonGroup.composable.md.txt |
| ToggleButton 家族签名 | https://developer.android.com/reference/kotlin/androidx/compose/material3/ToggleButton.composable.md.txt |
| LoadingIndicator（含实验注解与签名） | https://developer.android.com/reference/kotlin/androidx/compose/material3/LoadingIndicator.composable.md.txt |
| ContainedLoadingIndicator | https://developer.android.com/reference/kotlin/androidx/compose/material3/ContainedLoadingIndicator.composable.md.txt |
| Circular/LinearWavyProgressIndicator | https://developer.android.com/reference/kotlin/androidx/compose/material3/CircularWavyProgressIndicator.composable.md.txt ／ LinearWavyProgressIndicator.composable.md.txt |
| HorizontalFloatingToolbar（签名与 TalkBack 保持展开注记） | https://developer.android.com/reference/kotlin/androidx/compose/material3/HorizontalFloatingToolbar.composable.md.txt |
| MaterialShapes（实验类头、35 形状清单） | https://developer.android.com/reference/kotlin/androidx/compose/material3/MaterialShapes.md.txt |
| MaterialExpressiveTheme | https://developer.android.com/reference/kotlin/androidx/compose/material3/MaterialExpressiveTheme.composable.md.txt |
| 1.5.0 stable 与 1.6.0-alpha 的总表（stable/experimental 划分、BottomSheet respect motionScheme、Slider stateful 化） | https://developer.android.com/jetpack/androidx/releases/compose-material3.md.txt （Version 1.5.0 节，2026-11-18；1.6.0-alpha02 节含新导航转场与 LoadingIndicator 优化注记） |
| M3 设计系统总览（MaterialTheme 三子系统与组件分工） | https://developer.android.google.cn/develop/ui/compose/designsystems/material3 |

抓取失败并已剔除的路径（避免后人重踩无效 URL）：`.../material3/ButtonGroup`、`.../material3/LoadingIndicator`（不带 `.composable` 后缀的页面在 .cn/.com 均为 404，正确形式见上表）、`.../material3/MaterialShapes.composable.md.txt`（404，类页用 `.md.txt`）、m3.material.io 的 motion 总览页当日取回为空正文，故动效结论不依赖该页、只依赖上表可取回的参考页与 release notes。

## 10. 附录 C：基线构建记录（设计时点，`b5619d0`，2026-12-11）

执行者开工前应先复跑本节命令对账（用同一组合命令，与 CI 主线一致），结果应与下表一致；不一致先查环境（JDK/Gradle 缓存/机时），不要直接开工。

| 命令 | 结果 | 证据 |
| --- | --- | --- |
| `./gradlew :app:clean :app:testDebugUnitTest :app:assembleDebug --no-build-cache --console=plain` | **BUILD SUCCESSFUL**，`Total time 2m47s`（墙钟 168s），47 actionable tasks 全 executed | 2026-12-11 实跑，clean 全量编译非缓存结果 |
| 单测汇总（`app/build/test-results/testDebugUnitTest/*.xml` 聚合） | tests=298 failures=0 errors=0 skipped=0 | 同上一次运行回读 XML 聚合计数 |
| APK 产物 | `app/build/outputs/apk/debug/app-debug.apk` 约 26M 已生成 | 同上 |
| 同命令增量复跑（不带 clean） | BUILD SUCCESSFUL in 13s（45 up-to-date） | 仅作缓存友好性参考，不作为基线 proof |

已知非阻断项（基线即存在，执行者不要顺手修、不要计入回归）：Kotlin 编译警告若干（`BindDoneScreen`/`TodayScreen` 的 unnecessary safe call 等）、Gradle 配置期 classpath 解析提示。基线工作树在构建后仍干净（构建产物按 `.gitignore` 不入仓）。
