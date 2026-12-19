<!-- release: v0.7.1 -->
### 新增
- 自动检查更新：`SettingsStore` 持久化 `autoUpdateCheckEnabled`（默认开启）、`autoUpdateCheckIntervalHours`（默认 24，可选每 6 / 12 / 24 小时或每 3 天即 72 小时，非法值归一 24）、`lastUpdateCheckAt` 与 `lastNotifiedUpdateVersion`（同版本不重复通知）；新增 `UpdateCheckWorker`（CoroutineWorker，唯一周期名 `union_update_check`），应用启动 `ensureScheduled`、设置变更 `reschedule`、重新开启 `requestRun` 立即检查一次，关闭不联网，已最新仅记检查时间，发现新版本且版本未通知过才发通知，送达成功后才记已通知版本
- 新增独立通知渠道「应用更新」（`union_updates`，IMPORTANCE_DEFAULT，可单独静音），`notifyUpdate` 校验 Android 13 通知权限 / 通知总开关 / 渠道未被关，固定 id 2010，点击深链直达「关于」页；`UnionApplication` 创建渠道，`UnionApp` 通知深链白名单加入关于页
- 关于页新增「应用更新」区：自动检查开关（首帧未就绪时禁用）、间隔分段「每 6 小时 / 每 12 小时 / 每天 / 每 3 天」（关闭时隐藏）、通知未授权仍静默运行的说明；保留原手动检查 / 下载安装 / 版本信息 / 链接

### 修复
- 真机阴影方块 / 硬边修复：删除软件 `Modifier.dropShadow` / `innerShadow`（Alpha8 阴影位图真机画成方块、硬边），改用原生 `Modifier.shadow(elevation, shape, clip = false, ambientColor, spotColor)` 硬件投影（Control 1dp / Card 3dp / Floating 10dp）；`prismInset` 改 `drawWithContent` 1px 内缘 hairline，顶边高光统一交给 `PrismEdge`
- Hero 整块灰底根因修复：带 Mesh 的卡片旧写法把 `prismMeshBackground`（含 clip）排在阴影之前且 Surface 用透明底，阴影被裁进卡内又透过透明卡面显示成灰块；现 `PrismCard` / `PrismMetricCard` / `LifeServiceCard` 新增 `meshPainter` 参数，Surface 始终用不透明 `containerColor`，Mesh 只在卡内内容 Column 叠低 alpha 氛围，阴影只落卡外圈——已改今天 Hero、洗浴位置卡、洗浴设备 Hero、电费钱包卡与电费卡
- 沉浸式标题栏：`PrismPageHeader` 移除矩形 Mesh 硬边，改为顶部中心径向光晕（primary 低 alpha，亮 0.10 / 暗 0.16，半径 = 半行宽，四周渐隐到透明）；`UnionScreenScaffold` 顶栏叠全宽垂直渐变（primary 低 alpha，亮 0.08 / 暗 0.14 → 透明），`containerColor` 保持透明
- Mesh 性能：`PrismMesh.kt` 由每次 draw 都 CPU 细分 + `drawVertices` 的 `MeshGradientPainter` 改为轻量 `PrismGradientPainter`（按 size 缓存 LinearGradient + 半透明 RadialGradient，onDraw 只两次 `drawRect`），`prismMeshBackground` 改 `drawWithCache` 仅对 mesh `clipPath`（不裁子树），公共 API 不变

### 体验 / 工程
- Dock 清透玻璃（Haze 仅 Dock）：仅在底部 Dock 恢复 Haze 2.2.0 `GlassStyle.clear` 清透毛玻璃（更低底色 alpha + 白色低 alpha tint + 上下缘高光，亮 0.49 / 暗 0.44 底，亮 0.05 / 暗 0.10 tint，rim 亮 0.42 / 暗 0.18），只在 compact 且 Dock 可见时注册同窗口模糊源，详情页与宽屏 Rail 不采样，无源或不支持模糊回退实色；SnapSheet / AlertDialog 保持静态表面
- Dock 长按滑动选 Tab：长按后胶囊指示器跟手在 5 个 Tab 间滑动，候选 Tab 高亮（实心图标、放大），松手切换并带触感；仅选择、不排序、不持久化、不改路由
- 质感现代化第 1 轮（核心性能）：`PrismEdge` / `prismInset` 改 `drawWithCache` 缓存 Outline / Brush / Stroke；`PrismMesh` painter 构造期预算 palette / ARGB、`prismMeshColors` remember、按 size 缓存 shader；`PressNode` 复用 `android.graphics.Paint`；`rememberPrismMorphShape` 缓存 `Morph`；新增 `PrismMeshColorsTest`（4 项）
- 第 2 轮（核心材质一致性）：`PrismSnapSheet` 补 `prismEdge` 顶边高光；核查所有 Prism 组件阴影 / 描边 / 按压 / 禁用态 / heading / reduced-motion 一致性；Dock 玻璃源仍仅 compact & showNavigation；确认 Haze 仅 Dock 使用
- 第 3 轮（页面交互 / 无障碍 / 状态细节）：TodayCourseRow / TodayLifeCell 补整行 `mergeDescendants` 语义；DeadlineBadge 仅在读屏文案≠可见标签时挂 `stateDescription` 去重复播报；SemesterSelectorRow、ClassroomFilters 日期选择、EvaluationQuestionEditor 单选 / 多选补触感；EvaluationQuestionEditor 课程评教标题、ShowerLockedScaffold / NoticeDetailScreen / DetailHeroCard 主标题补 heading；Shower DeviceCard 去掉与 `PrismCard` 重复的外层 tap 触感；ClassroomFilters `FilterPill` 清除按钮合并读屏节点去重复播报
- 第 4 轮（覆盖边角 / 收尾 / 代码卫生）：TimetableSettings `BreakLine` 标签限宽单行省略防挤坍分隔线；NoticeBody 长文本 `AnnotatedString` 改 remember 缓存；HomeworkScreen 同步进度高频重组时 `visible` / `groups` / `unreadNotices` / `renderedNotices` 改 remember；SettingsScreen `ThemePresetTile` 的 `ColorScheme` 改 remember；ElectricScreens 三处统计按输入 remember 并删未用 import；ShowerDeviceScreens / ShowerScreens 删未用 import

### 校验
- 单元测试 669 项全过（87 套件，0 失败 / 错误 / 跳过）；lint 0 问题（`No issues found.`）；本地执行 `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:compileDebugAndroidTestKotlin` BUILD SUCCESSFUL（3 分 16 秒），`tools/check-contrast.py` PASS；debug APK versionCode 93 / versionName 0.7.1-debug；正式 APK 由 Release 流水线构建并校验 v2 签名 CN=Zhengcai Union

### 本轮未覆盖
- 未连接真机：自动检查更新在厂商省电策略下的延后 / 不准时、Android 13 通知权限 / 渠道静音的实际投递、通知点击深链到关于页的端到端跳转；Dock Haze 清透玻璃低端机帧率与快速滚动可读性、长按滑动手感；原生阴影强度、渐变标题栏、SnapSheet 静态表面、大字号 / 9 套预设 / TalkBack 实际观感均待真机复核
- 本地缺 release keystore 无法本机验签，正式 APK 由 Release 流水线用 CI Secret 签名并校验 v2 签名 CN=Zhengcai Union
