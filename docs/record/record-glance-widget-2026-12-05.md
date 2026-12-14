---
title: Glance 桌面小组件（郑财校园速览）
date: 2026-12-05
status: 已完成
tags:
  - 实施记录
---

# Glance 桌面小组件（郑财校园速览）

- 日期：2026-12-05
- 范围：新增一个 Glance 小组件（`androidx.glance:glance-appwidget` 1.2.0 stable），桌面展示「今天课表 / 电费余额 / 今天待办」三个可点击信息区块；不改业务数据流、不改签名与版本号。
- 关联：[`docs/redesign/redesign-ui-ia-2026-11-28.md`](../redesign/redesign-ui-ia-2026-11-28.md)（今天页信息架构）、[`docs/audit/audit-md3-official-spec-2026-11-25.md`](../audit/audit-md3-official-spec-2026-11-25.md)（MD3 令牌与语义色约定）

## 1. 功能范围

| 区块 | 内容 | 空态 | 点击去向 |
| --- | --- | --- | --- |
| 今天课程 | 「正在上 / 下一节」课名 · 教室 · 时间，footer「今天还有 N 节」 | 无课表缓存 →「还没有数据 / 打开 App 同步」；有缓存但今天无课 →「今天没有课」 | `timetable` → 课表页 |
| 电费余额 | 余额大字（度）· 房间名；低于阈值余额用 error 色 + 底部 `errorContainer` 警示胶囊（「低于 X 度 · HH:mm 更新」） | 无余额缓存 →「还没有数据 / 打开 App 同步」 | `electric` → 电费页 |
| 今天待办 | 条数 + 前 2 条标题/副标题，footer「还有 N 条…」 | 无来源缓存 →「还没有数据 / 打开 App 同步」；有缓存无待办 →「今天没有待办」 | 第一条待办的来源页（homework / exams / electric），无待办时 → 作业页 |

三块全部无缓存时整卡出「打开 郑财校园 · 同步课表与生活数据」空态（点击进 App）。

## 2. 设计决策

### 2.1 只读缓存渲染，小组件绝不联网

`widget/WidgetDataLoader` 只读已有缓存：课表 `jw.timetable.<sem>.w<week>`、考试 `jw.exams.<sem>`、电费 `electric.rooms.<account>` / `electric.balance.<roomVerify>`、学习通快照 `xxt.homework`（key 与各仓库写入完全一致）。为此在仓库层补了三个只读入口（不打网络、无 TTL 检查）：

- `ElectricRepository.cachedFirstRoom()` / `cachedBalance(roomVerify)`
- `JwRepository.cachedExams(semesterDm)`
- `TodoRepository.cachedTodos(now)` —— 与 `localTodos()` 同一套聚合口径与提醒开关，但数据全部来自缓存；**评教没有缓存来源（每次实时拉教务），小组件不展示评教待办**。

电费缓存有意不看 `CacheTtl.ELECTRIC_BALANCE`（10 分钟）：小组件宁可展示带「HH:mm 更新」角标的旧值，也不每 10 分钟翻脸成空态；完全没缓存才出「打开 App 同步」。低电量判断仍用设置的阈值（默认 20 度）。

### 2.2 快照构建是纯函数，单测覆盖

`WidgetSnapshotBuilder.build(todayCells, hasTimetableCache, config, now, balance, lowThreshold, todos, hasTodoCache, …)` 只吃普通值：算「正在上 / 下一节 / 剩余节数」（沿用 `TimetableSchedule` 按楼栋选作息 + `SemesterCalc.timeToMillisToday`）、低电量 flag、待办截断（最多 3 条）。缓存读取与设置读取都挡在 `WidgetDataLoader` 外面。单测 `WidgetSnapshotBuilderTest` 8 例。

### 2.3 点击跳转复用通知的 deep link 机制

区块点击 → `actionStartActivity(Intent(context, MainActivity))`，Intent 与 `UnionNotifications.notify` 同款 flags + `EXTRA_DEEP_LINK` extra；MainActivity（onCreate / onNewIntent）写入 `AppState.deepLink`，UnionApp 落到对应页面。Intent 按组件构造、不硬编码包名，debug 构建（`applicationIdSuffix = ".debug"`）天然兼容。每个动作的 data URI 按 link 区分，避免 PendingIntent 被 `filterEquals` 合并覆盖。

### 2.4 刷新时机（三条链路，全部只读缓存）

1. **跟 App 的同步节奏走**：今天页首次加载完成与手动刷新的 `finally`、`XxtHomeworkWorker` 同步成功后、`ReminderWorker` 读完电费后，调 `UnionWidgetRefreshWorker.requestRefresh()` —— 唯一工作名 + `REPLACE` 去重，多来源挤在一起只跑一轮。
2. **小组件自己的兜底**：`UnionWidgetRefreshWorker` 周期 30 分钟（对齐 `ClassReminderWorker` 的 UPDATE 排期法），主要价值是让「时间」保鲜（跨天、上下课切换、进程被清后恢复）；Application 启动时排期 + 立即 kick 一次。无已放置实例时 `updateAll` 是 no-op。
3. **系统刷新**：Manifest receiver 处理 `APPWIDGET_UPDATE`（桌面手动刷新、`updatePeriodMillis=1800000` 触发），Glance 重跑 `provideGlance` 重新读缓存。

### 2.5 布局与配色（MD3 / Prism 近似还原）

- `SizeMode.Responsive` 两档：2x2（136dp 见方，紧凑三行）与 4x2（284x148dp，三栏）；`appwidget-provider` 默认 `targetCellWidth=4 / targetCellHeight=2`、最小 110dp（2x2）、横竖可 resize。中间尺寸由系统取最近档，组合时按 `LocalSize.current.width` 分支。
- 配色：`glance-material3` 的 `ColorProviders(LightColors, DarkColors)` 直接复用工程的 teal M3 语义色，文字/图标走 `GlanceTheme.colors`（浅/深跟随系统）；**有意不跟壁纸动态取色**——小组件要与启动图标保持同一品牌印象。
- 卡面圆角用带日夜色资源的 shape drawable（`widget_root_bg` / `widget_card_bg` / `widget_low_chip_bg`，取值与 `ui/theme/Color.kt` teal 预设一一对应，深色在 values-night）：Glance 的 `cornerRadius` 修饰符只在 Android 12+ 生效，drawable 方案全版本生效。
- 图标是三个几何矢量（表盘 / 闪电 / 清单对勾），渲染时 `ColorFilter.tint` 着语义色。

### 2.6 Receiver 注册

`exported=false` + `APPWIDGET_UPDATE` intent-filter + provider meta-data（`remoteViews` 不启用，走标准 Glance 组合）。`APPWIDGET_UPDATE` 是系统定向广播，非导出 receiver 照常收到；挑选器展示走 provider 元数据，不依赖隐式广播。

## 3. 验证

- `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --stacktrace` **BUILD SUCCESSFUL**。
- `:app:assembleDebug` 通过，产物 `app/build/outputs/apk/debug/app-debug.apk`。
- `:app:testDebugUnitTest` **196 项通过、0 失败、0 错误**（既有 188 项全绿 + 新增 `WidgetSnapshotBuilderTest` 8 项）。
- `:app:lintDebug` **0 error**，33 条 warning/hint——全部位于本次未改动或改动前的既有代码上（`DataExtractionRules` 指向 Manifest 既有的 `allowBackup` 行；`ClassReminderWorker` 的 `UseKtx` 是既有文件既有告警）；小组件新增/修改的文件 0 条告警（过程中的 6 条 ComposableNaming、2 条 UseKtx、1 条 VectorRaster 均已修复归零）。
- 未连接设备：放置 / resize / 深链跳转 / 深浅色实机走查待真机验证（见未做项 7）。

## 4. 未做项

1. **锁屏 / keyguard widget**：`android:widgetCategory` 只声明 `home_screen`。
2. **逐尺寸 previewLayout 预览**：目前 `previewImage` 用一张手绘 4x2 结构矢量占位；Glance 的 `providePreview` / `setWidgetPreviews` 生成式预览需要专门的工具链验证，未做。
3. **壁纸动态取色跟随**：小组件固定 teal 品牌，理由见决策 5。
4. **区块内更多待办明细 / 课表整天视图**：小组件保持「速览」定位，明细进 App。
5. **评教待办**：无缓存来源（见决策 1），不进小组件。
6. **Android 12 以下系统圆角适配**（`system_app_widget_background_radius`）：用固定 20dp/14dp 圆角近似。
7. **桌面端实机验证**：本次未连接设备，放置 / resize / 点击跳转待真机走查。
