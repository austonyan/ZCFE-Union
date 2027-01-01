# 更新日志 / Changelog

> **Release 正文来源优先级**：`RELEASE_NOTES.md`（若存在）→ 本文件里对应 `## vX.Y.Z` 段落 → GitHub 自动生成。
> 每次发版前，在下面加一段 `## vX.Y.Z`（标题里必须带 tag 名），Release 流水线会按 tag 抓取该段作为正文。
> 段落从 `## vX.Y.Z` 开始，到下一个 `## ` 标题为止。

## v0.8.0

### 新增
- 今天页完整区分加载中、未绑定、就绪、空数据、旧缓存与失败状态；刷新期间保留已有缓存，并提供统一的刷新反馈与减少动效支持。
- 我的页新增退出账号、退出全部账号、解绑电费账号、清除缓存与清除全部数据的二次确认，账户状态短文/长文说明保持一致。
- 成绩页长列表改为按需惰性渲染；课表邻周只在拖动/翻页时组合；共享绘制件复用缓存，减少重组与绘制开销。

### 修复
- 电费：移除绑定待核实阻塞流程，绑定成功后可直接使用；绑定失败保留原配置，业务失败响应正确拦截。
- 教务：未绑定或加载失败时提供有效登录入口，不再用默认周次、课程数或学期冒充真实数据。
- 洗浴：统一预约恢复与双入口计费确认，完善设备详情与列表入口的一致性。
- 作业与学籍：修复窄屏/大字号下长课程名、作业截止时间截断与学籍身份卡排版问题；修复评教页软键盘遮挡输入框。
- 交互与无障碍：修复折叠/展开后残留无效收起按钮、刷新按钮重复进度与语义重复、成绩/电费图表展开状态语义、估算金额缺少估算标签及缺失用量显示异常等问题。

### 体验 / 工程
- Prism 动效、刷新、语义与文案统一：吸附面板运行中关闭动效立即定位、弹簧刚度常量化；刷新反馈与减少动效语义补齐；动作文案、金额/电量/日期时间格式统一。
- 布局适配：完成学籍、评教、洗浴等页面窄屏、大字号与键盘场景验证；补充课程行/成绩分段设备回归。
- 性能与重组专项：今天页分钟 tick 课程行重组 10→0、成绩分段折叠父级重组 2→0；成绩列表 Lazy 化、课表按需组合与快照缓存、共享 drawWithCache/Outline 缓存。
- 测试与质量：JVM 单元测试 829 项全过（122 套件）；相关设备回归 52 项全过；lintDebug 无问题；assembleDebug/AndroidTest 构建通过。

### 校验
- 单元测试 829 项全过；versionCode 99 / versionName 0.8.0

## v0.7.6

### 新增
- 洗浴预约恢复：应用回到前台或冷启动时自动核验服务端预约；从设备详情开始洗澡前重新核对预约设备与有效期。
- 新增高对比度文字语义色（Prism HighContrast 文字角色与渐变专用文字色），提升浅色/深色下关键文字可读性。

### 修复
- 洗浴：修复预约到期后仍可能持续锁定的问题——明确到期优先（服务端剩余时间为 0 或负数不再回退设备时间窗口），仅缺失该字段时才用绝对窗口回退；首页/详情/仓库统一预约状态；处理通知深链与预约恢复的导航竞争；查询失败可退出并重试。
- 学习通：合并相同账号与数据范围的重复同步、取得锁后复查缓存、区分普通加载/主动刷新/后台提醒同步；修复前台同步失败误写缓存导致的待办与提醒异常、换号旧请求回流及重复提醒。
- 空闲教室：只读查询支持协程取消并传递到底层请求；相同账号/日期/楼栋的在途查询去重；优化快速切换日期/楼栋时的加载状态；保留成功楼栋结果、仅重试失败楼栋。

### 体验 / 工程
- 界面与无障碍：首次引导进度轨、作业列表与概览、GPA 极值、洗浴预约与更新下载的大字号适配；主题文字对比度全面达标（各预设最低：页面注记 5.18/8.65、渐变卡文字 7.05/6.41、学籍卡副信息 12.71/12.62，浅/深色）；学籍身份卡视觉一致性完善。
- 历史遗留：更新已知问题登记、新增 0.7.6 验收记录草稿；补充关键回归测试。独立选课确认页因仍有路由与测试依赖暂保留（列为延后项）。

### 校验
- 单元测试 790 项全过（112 套件，0 失败/错误/跳过）；`lintDebug` 无问题；`assembleDebug` 与 `assembleDebugAndroidTest` 构建通过；`versionCode 98 / versionName 0.7.6`。真机（窄屏/大字号/深浅色/动态取色/减少动效）与实网待验收。

## v0.7.5

### 新增
- 接入预测性返回动画，支持手势中途取消；空表单可直接返回，已输入内容仍会触发放弃确认。
- 最近考试卡片增加详情和日历入口；无法解析考试时间时显示提示。
- 洗浴设备详情页增加计费确认，开始前再次核对预约设备。

### 修复
- 修复洗浴结束时重复返回的问题；没有来源页面时返回生活页。
- 学习通体检与同步串行执行，待办按账号和会话隔离，避免换号后旧请求写回数据。同步失败的课程不触发新作业提醒。
- 评教提交结果不明确时保留待核实记录，恢复时只查询结果，避免重复提交。
- 修复更新下载取消后重试时，上一轮任务干扰新下载的问题。

### 体验 / 工程
- 教务通知区分加载失败、空列表和旧缓存，课表支持空学期原地重试。
- 优化大字号下的顶栏、GPA 和学分排版，电费柱状图支持逐项朗读。
- 四张卡片背景图转为 WebP，减少安装包体积。

### 校验
- 单元测试 775 项全过（111 套件，0 失败 / 错误 / 跳过）；`lintDebug` 无问题；真机回归通过；`versionCode 97 / versionName 0.7.5`。

## v0.7.4

### 修复
- 学习通会话账号隔离（P1）：`XxtClient` 登录前清旧 Jar + 失败 / 取消回滚快照（`sessionSnapshot` / `restoreSession`）；`XxtRepository.login` 仅在 `login`+`checkLogin` 布尔都通过后原子提交凭证并递增会话代次；`logout()` 改为挂起并经 `syncLock`+代次串行；`commitSession` / `persistSession` / `_sessionState` 落写前校验代次与账号；`XxtCookieJar` 按请求代次丢弃退登后迟到的旧 Cookie。新增 `XxtSessionIsolationContractTest`（6 项）
- 深链重放：`MainActivity.consumeDeepLink` 对所有已消费深链统一 `removeExtra(EXTRA_DEEP_LINK)`（`onNewIntent` 同）
- 自动锁时钟回拨：`AutoLockClock.awayTooLong` 对负差值按「已离开」处理
- 钱包刷新失败保留旧数据：`WalletScreen` 阶段改 `error != null && wallet == null` 才整页错误，否则保留 Ready 并叠失败横幅
- 取消纪律 / 防重（S2/S3 低风险）：成绩补考标记旁路与自动找学期、电费房间查询 `finally` 键校验与解绑防重（`ElectricRepository` 写互斥）、钱包加载 / 楼栋加载 / 节次时间取消先重抛、绑定学号 loading 键校验等

### 体验 / 工程
- 全 42 页大字号（2.0×）与触达 / 截断打磨：A1（学习 / 今天 / 绑定 S01–S09）、B1（生活 / 我的 S10–S22）、`PrismNoticeBanner` 大字号上下布局、作业截止挤压重排
- 性能优化（P2 局部）：今天页 `heroTick` 下沉 + Hero 进度 `drawBehind`；成绩页折叠箭头独立 `GroupArrow`、GPA 尺指针 offset 放置 lambda；课表分钟 tick 只传当前周、网格几何 / 每块 presentation remember；TD / TT / GR 多项 remember、正则与调色板常量提升
- Dock 选中态改胶囊圆角；新增已知问题登记文档 `docs/audit/audit-0.7.4-known-issues.md`
- 回归契约测试：审计 P1（+23）、学习通会话隔离（+6）

### 校验
- 单元测试 **706 项全过**（98 套件，0 失败 / 错误 / 跳过）；`lintDebug` 无问题；`assembleDebug` / `testDebugUnitTest` / `lintDebug` / `compileDebugAndroidTestKotlin` 通过；`check-contrast.py` PASS；`versionCode 96 / versionName 0.7.4`；未连接真机（大字号 / 动效 / 浮卡 / 班级课表待验收）

## v0.7.3

### 体验 / 工程
- 凭证中心图片 Hero：`PrismCard` 新增 `heroImage` / `heroImageScrim` / `heroImageAlignment`（`ContentScale.Crop` 居中裁剪 + 主题色遮罩保对比度，`containerColor` 仍为不透明兜底、阴影只落卡外）；凭证中心教务 / 学习通 / 洗浴 / 电费四张平台卡改用各自平台底片（`drawable-nodpi/hero_{jw,xxt,shower,electric}.jpg`）+ `primaryContainer` 主题色 Hero，`heightIn(min = 196dp)`，遮罩亮 0.72 / 暗 0.92；文字统一 `onPrimaryContainer`，已绑定次级按钮改 inverse tonal，新增 `CredentialHeroContrastTest`（3 项）守 18 套预设合成卡面最差 `onPrimaryContainer` 4.836:1
- 电费页简化：生活页电费卡改「今日 X 度　单价 ¥X/度」；详情页删除「单价样本 · 详细日期」行；费用估算三卡等高对齐（数值自适应）；用量趋势删除「展开数据表」与「点按/拖动柱子查看某天」「有效/缺失/今日未结算」文案；诊断脚注收敛为「数据异常（N 项）」；清理死代码；用量明细区间改双向可调滑块
- 文案精简 19 项：合并同屏重复（洗浴排队、课表过期横幅、主题脚注）、去技术词外泄（「解析失败」→「无法识别」/「余额异常」）、压缩隐私 / 凭证长脚注与破坏性确认框、关于页去复读副标题；保留全部受测试断言的文案
- Dock 选中态：有机形状 → 16dp 连续圆角，并做成「清透玻璃」（复用底栏同一 haze 源做 `hazeGlass`，无源退半透明静态玻璃），与整条 Dock 玻璃语言统一
- 主题配色柔和化：MaterialKolor 生成风格由 `Expressive` 改回 `TonalSpot`（仅降彩度，色相与明暗层级不变），整体更柔和克制；9 套品牌种子与 `PresetPalettes.kt` 未动
- 现代化打磨：Dock 指示器改布局期读 State（拖动不再整条每帧重组）、`rememberPrismOrganicShape` 真正 `remember`、`HomeworkHero` 补 Mesh 统一材质、长按滑动松手误触抑制 350→150ms、对比度测试纳入纯白 + 纯黑最坏情况
- 新增手动触发的 Canary 发布流水线（`canary.yml`）：构建 debug 包并发布 prerelease（`canary-<时间戳>-<短sha>`），附 APK 与构建产物
- README 校正电费（今日/本周/近6个月/明细自选区间）与洗浴（钱包余额与消费记录）功能描述

### 修复
- 深色模式页标题发黑：根因是 `PrismNavigationScaffold` 的 `Scaffold(containerColor = Color.Transparent)` 未传 `contentColor`，`contentColorFor(Transparent)` 回落到外层默认 `LocalContentColor`（`Color.Black`），页头大标题继承黑色在深色下发黑；`PrismPageHeader` 标题显式取 `onSurface`，`PrismDock` 的 `Scaffold` 显式传 `contentColor = MaterialTheme.colorScheme.onSurface` 根治整棵内容树（自带上色组件不受影响）
- 电费模块选择兜底：`selectElectricMod` 不再回退到首条模块（可能是冷水 / 热水），无电费模块时置无余额状态，避免把非电费当电费
- 洗浴底层加固：`ShowerOrder` 增设备类型 / 订单状态 / 退款 / 精确时长字段并解析；`recentOrders` 分页可按 `limit` 取满（原上限 50 条）；时长保存精确秒数
- 凭证 Hero 暗色可见度：去掉 0.16 Mesh，scrim 重校准为亮 0.88 / 暗 0.91（按纯白 + 纯黑最坏情况），18 套预设对比度仍 ≥ 4.5

### 校验
- 单元测试 **677 项全过**（90 套件，0 失败 / 错误 / 跳过）；`lintDebug`：`No issues found.`；`assembleDebug` / `testDebugUnitTest` / `lintDebug` / `compileDebugAndroidTestKotlin` 全部通过（`BUILD SUCCESSFUL in 1m 50s`）；`python3 tools/check-contrast.py`：PASS；未连接真机（底片 Crop 取景、2.0 倍字号观感待复核）

## v0.7.2

### 修复
- 恢复课表左右滑动翻周：根因是 `TimetableGrid` 内层 `horizontalScroll` + 340dp 最小宽（`33388da` 引入）与外层周切换横向 `draggable` 同向竞争，内层先消费手势导致外层收不到拖动量；移除内层横向滚动与最小宽，网格只保留竖向滚动，保留周按钮 / 首末周锁定 / `settleTarget` 吸附 / 弹簧 / 减少动效 / 班级课表共用路径 / 课程点击；新增 `TimetableGridGestureContractTest` 源码契约测试防止再次加回横向滚动
- 全面屏与沉浸式标题栏：`PrismNavigationScaffold` 根背景层从屏幕 `y=0`（含状态栏）绘制全宽垂直渐变（主题主色 → 透明，亮 0.12 / 暗 0.16），替代页头径向光晕；`PrismPageHeader` 只做 `statusBarsPadding()`；详情 `TopAppBar` 自消费状态栏 inset 并叠全宽垂直渐变；`Scaffold` 改透明 + `contentWindowInsets = 0`，页面内容铺满全屏并延伸至 Dock 与系统导航栏后方，各滚动页通过 `LocalPrismBottomInset` 留出 Dock/导航栏空间，Dock Haze 采样真实滚动内容

### 体验 / 工程
- 第五轮现代感专项（配色活力）：MaterialKolor 生成风格由 `TonalSpot` 改为 `Expressive`（先评估 `Vibrant`，因浅色 `surfaceContainerHigh/Lowest` 层级对比 1.161 < 1.2 被 `ThemePresetContrastTest` 否决）；18 套亮暗配色仍全部通过 WCAG 门槛
- 第五轮现代感专项（字阶与呼吸感）：`PrismType.PageTitle` 28→32/38sp w700（−0.3sp）、`SectionTitle` 17→18/24sp w600、新增 `DetailBarTitle` 20/26sp w600 用于详情 `TopAppBar`、`Metric` 34→36/42sp w700；今天 / 课表 / 教务 / 生活 / 我的五个 Tab 页顶 padding 4→8dp
- 第五轮现代感专项（投影纪律）：`PrismCard` 默认 `elevated = corner == PrismShapeRole.Hero`，普通卡片不再投影（改 tonal 底色 + `PrismEdge` 渐变高光边），仅 Hero 主卡、控制件与浮层保留原生硬件落影；Hero Card 阴影由 3dp/亮 0.18/暗 0.48 收敛到 2dp/亮 0.12/暗 0.38
- 第五轮现代感专项（首屏与主卡材质）：欢迎页升级品牌 Hero 舞台（184dp `Cookie4Sided` 有机形状容器 + `primaryContainer` + Mesh + 128dp Lottie + tagline，主按钮加高到 56dp）；教务学期主卡改 `primaryContainer` tonal Hero + Mesh；我的账号主卡与生活两张服务卡补低透明 Mesh 氛围；Dock 选中胶囊叠白色低 alpha 垂直高光（亮 0.18 / 暗 0.08）与顶部 1px 亮边

### 校验
- 统一门禁：`assembleDebug` / `testDebugUnitTest` / `lintDebug` / `compileDebugAndroidTestKotlin` 全部通过（`BUILD SUCCESSFUL`）；单元测试 **671 项全过**（88 套件，0 失败 / 错误 / 跳过，含 `ThemePresetContrastTest` 与 `TimetableGridGestureContractTest`）；`lintDebug`：`No issues found.`；`python3 tools/check-contrast.py`：PASS；debug APK versionCode 94 / versionName 0.7.2-debug
- 已知限制（真机待复核）：Expressive 配色、32sp 页标题 / 20sp 详情顶栏、仅 Hero 投影、欢迎页有机舞台与教务 tonal 主卡的实际观感；全面屏挖孔 / 三键导航、Dock 玻璃采样真实内容、课表手势时序与大字号 / TalkBack；本地缺 release keystore，正式 APK 仍由 CI 签名

## v0.7.1

### 新增
- 自动检查更新（可选周期 + 独立通知渠道）：`SettingsStore` 持久化 `autoUpdateCheckEnabled`（默认 true）、`autoUpdateCheckIntervalHours`（默认 24，允许 6 / 12 / 24 / 72，即每 6 小时 / 每 12 小时 / 每天 / 每 3 天，非法归一 24）、`lastUpdateCheckAt`、`lastNotifiedUpdateVersion`（同版本不重复通知）；新增 `UpdateCheckWorker`（CoroutineWorker，唯一周期名 `union_update_check`），应用启动 `ensureScheduled`（KEEP，关闭取消），设置变更 `reschedule`（UPDATE，关闭取消），重新开启 `requestRun` 立即一次性检查；关闭时不联网，已最新仅记检查时间，发现新版本且版本未通知过才发通知，送达成功后才记已通知版本，未授权静默跳过不崩溃，异常静默、取消重抛；复用现有 `WorkSchedules`
- 新增独立通知渠道「应用更新」（`union_updates`，IMPORTANCE_DEFAULT，可单独静音），`UnionNotifications.notifyUpdate` 检查 Android 13 通知权限 / 通知总开关 / 渠道未被关，固定 id 2010，点击深链 `Screen.About.route`；`UnionApplication` 创建渠道，`UnionApp` 通知深链白名单加 `Screen.About`
- 关于页新增「应用更新」区：自动检查开关（首帧 null 未就绪禁用）、间隔分段「每 6 小时 / 每 12 小时 / 每天 / 每 3 天」（关闭时隐藏）、通知未授权仍静默运行的说明；保留原手动「检查更新」/ 下载安装 / 版本信息 / 链接，开关 / 间隔变更调用 setter + `UpdateCheckWorker.reschedule`，开启时 `requestRun`；新增 `UpdateCheckPolicyTest`（10 项：间隔合法 / 非法 / 默认，通知去重（同版本 / 新版本 / 空版本），`decideUpdateCheck` 三种决策）

### 修复
- 阴影真机方块 / 硬边修复：`PrismShadow.kt` 删除 `Modifier.dropShadow` / `innerShadow`（软件 Alpha8 阴影位图在真机会产生方块、硬边），改用原生 `Modifier.shadow(elevation, shape, clip = false, ambientColor, spotColor)`（Control 1dp / Card 3dp / Floating 10dp，走 RenderNode 硬件阴影）；`prismInset` 改为 `drawWithContent` 1px 内缘 hairline，顶边高光统一交给 `PrismEdge`
- Hero 灰块根因修复：带 Mesh 的卡片旧写法把 `.prismMeshBackground`（含 clip）放在 `prismShadow` 之前且 Surface 用 `Color.Transparent`，导致阴影被裁进卡内并透过透明卡面显示成整块灰色；现 `PrismCard` / `PrismMetricCard` / `LifeServiceCard` 新增 `meshPainter` 参数，Surface 始终用不透明 `containerColor`，Mesh 只在 Surface 内部内容 Column 叠低 alpha 氛围，阴影只落在卡外圈；已改今天 Hero、洗浴位置卡、洗浴设备 Hero、电费钱包卡与电费卡
- 沉浸式标题栏：`PrismPageHeader` 移除 `RectangleShape` Mesh 硬边矩形，改为顶部中心径向光晕（primary 低 alpha，亮 0.10 / 暗 0.16，半径 = 半行宽，四周渐隐到透明）；`UnionScreenScaffold` 的 `TopAppBar` 加全宽垂直渐变（primary 低 alpha，亮 0.08 / 暗 0.14 → 透明），`containerColor` 仍保持透明
- Mesh 性能：`PrismMesh.kt` 移除 `MeshGradientPainter`（Android 端每次 draw 都 CPU 细分 + `drawVertices`），改为轻量 `PrismGradientPainter`（按 size 缓存 LinearGradient + 一层 alpha 减半的 RadialGradient shader，onDraw 只做两次 `drawRect`）；`prismMeshBackground` 从 `.clip(shape)` 改为 `drawWithCache` + 仅对 mesh 绘制 `clipPath`（不裁子树），公共 API 不变

### 体验 / 工程
- SnapSheet / AlertDialog 保持静态表面（不恢复 Haze）：两处独立窗口不跨窗口采样、不做实时模糊，此前 Haze 跨窗口 `Sources` 实时模糊导致的全屏掉帧与底层设备网格透出的粉色斑块不再出现；`PrismSnapSheet` 改不透明 `sheetSurface` + `prismShadow(Floating)` + `clip(topShape)` + `background(sheetSurface)`，保留拖拽 / 双档位 / 进出场 / IME / 语义；`PrismAlertDialog` 改实色 `alertSurface` + `prismShadow(Floating)` + `prismEdge(shape)`。底部 Dock 例外，仅 Dock 恢复 Haze 清透玻璃（见下条）
- Dock 清透玻璃（更正上一轮“完全移除 Haze”）：仅在底部 Dock 恢复 Haze 2.2.0 清透毛玻璃（清透来自 `GlassStyle.clear` + 更低底色 alpha + 白色低 alpha tint + 上下缘高光），并在 `gradle/libs.versions.toml` / `app/build.gradle.kts` 重新加回 `haze` / `haze-glass` / `haze-glass-material3` 2.2.0；新增 `ui/prism/PrismHaze.kt`：`LocalPrismHazeState` 默认 `null`（Preview / 测试 / 无源实色回退），`rememberPrismGlassStyle` 基于 `GlassStyle.clear` + `shape` / `backgroundColor` / `tint` / `fallbackColor` / `rimHighlight`
- Dock 玻璃性能边界：只在 compact（`!useRail`）且 Dock 可见（`current in tabs`）时由 `PrismNavigationScaffold` 用 `rememberHazeState` + `hazeSource` 包内容；详情页（`showNavigation=false`）与宽屏 Rail 不注册模糊源；SnapSheet / AlertDialog 仍保持静态表面，此前的全屏模糊掉帧与粉色斑块不会回来。Dock 用 `hazeGlass(HazeInput.Sources(state), style, HazePerformanceMode.Balanced)`；无 `hazeState` 回退不透明 `dockSurface` + `prismEdge`。玻璃参数：`backgroundColor` alpha 亮 0.49 / 暗 0.44；`tint` 白色亮 0.05 / 暗 0.10；`rimHighlight` 强度亮 0.42 / 暗 0.18、宽 1dp；`shape = ContinuousRoundedCornerShape(50, PrismSmoothing)`；`fallbackColor = surfaceColorOf(Card)`
- Dock 长按滑动选择（scrub-select，不是排序，不改 tabs 顺序、不持久化、不改路由 / 设置存储）：在 Dock Row 上 `detectDragGesturesAfterLongPress`，长按后胶囊指示器跟手在 5 个 Tab 间滑动（`scrubActive` 时 `snap()` 跟手，静止 / 松手走 `motion.fastSpatial` 弹簧），手指下的候选 Tab 高亮（`onSecondaryContainer`、图标填充实心、scale 1.18，静止选中 1.12，关闭动效只禁用缩放动画），松手切到候选 Tab（仅 `target != current` 时 `onSelect`）并带触感（长按 / 换候选 tap / 松手 select）；`onDragCancel` 复位不选中；用 `SystemClock` 350ms 抑制抬起后 `selectable` 的 `onClick` 误触；`selectable` 语义 / `selected` 仍按真实 `current`，`testTag` 不变。文件：`PrismDock.kt`、`PrismHaze.kt`、`build` 文件
- 质感现代化第 1 轮（核心性能）：`PrismEdge` / `prismInset` 改 `drawWithCache` 缓存 Outline / Brush / Stroke；`PrismMesh` painter 构造期预算 palette / ARGB、`prismMeshColors` remember、按 size 缓存 shader；`PressNode` 复用 `android.graphics.Paint`；`rememberPrismMorphShape` 缓存 `Morph`；新增 `PrismMeshColorsTest`（4 项）
- 质感现代化第 2 轮（核心材质一致性）：`PrismSnapSheet` 补 `prismEdge` 顶边高光；核查所有 Prism 组件阴影 / 描边 / 按压 / 禁用态 / heading / reduced-motion 一致性；Dock 玻璃源仍仅 compact & showNavigation；PageHeader / Scaffold 渐变保持低调；确认 Haze 仅 Dock 使用
- 质感现代化第 3 轮（页面交互 / 无障碍 / 状态细节）：TodayCourseRow / TodayLifeCell 补整行 `mergeDescendants` 语义；DeadlineBadge 仅在读屏文案≠可见标签时挂 `stateDescription` 去重复播报；SemesterSelectorRow、ClassroomFilters 日期选择、EvaluationQuestionEditor 单选 / 多选补触感；EvaluationQuestionEditor 课程评教标题、ShowerLockedScaffold / NoticeDetailScreen / DetailHeroCard 主标题补 heading；Shower DeviceCard 去掉与 `PrismCard` 重复的外层 tap 触感；ClassroomFilters `FilterPill` 清除按钮合并读屏节点去重复播报
- 质感现代化第 4 轮（覆盖边角 / 收尾 / 代码卫生）：TimetableSettings `BreakLine` 标签限宽单行省略防挤坍分隔线；NoticeBody 长文本 `AnnotatedString` 改 remember 缓存；HomeworkScreen 同步进度高频重组时 `visible` / `groups` / `unreadNotices` / `renderedNotices` 改 remember；SettingsScreen `ThemePresetTile` 的 `ColorScheme` 改 remember；ElectricScreens 三处 `ElectricStats` 统计按输入 remember 并删未用 import；ShowerDeviceScreens / ShowerScreens 删未用 import；widget 与多数页面审查判定干净未改动

### 校验
- 单元测试 669 项全过（87 套件，0 失败 / 错误 / 跳过）；lint 0 问题（`No issues found.`）；全量门禁 `assembleDebug` / `testDebugUnitTest` / `lintDebug` / `compileDebugAndroidTestKotlin` 通过（`BUILD SUCCESSFUL`，3 分 16 秒），`tools/check-contrast.py` PASS；debug APK versionCode 93 / versionName 0.7.1-debug；正式 APK 由 Release 流水线构建并校验 v2 签名 CN=Zhengcai Union
- 已知限制（真机待复核）：自动检查更新在厂商省电策略下的延后 / 不准时、Android 13 通知权限 / 渠道静音的实际投递、通知点击深链到关于页端到端跳转；Dock 清透玻璃低端机 GPU 模糊性能与快速滚动可读性、长按阈值 / 触感 / 首尾槽边界；原生阴影强度、渐变标题栏、SnapSheet 静态表面、大字号 / 9 套预设 / TalkBack 观感；本地缺 release keystore 无法本机验签

## v0.7.0

### 新增
- 教务变化哨兵：新 Worker 每 6 小时在后台检查教务通知（新公告/调课）与当前学期成绩（新增或分数变化），有变化才发系统通知并直达对应页；提醒中心新增「教务通知」「成绩更新」两开关（受总开关约束，删除旧「成绩更新暂不支持系统通知」说明）。首次运行、开关重新开启与切学期只建基线不补发存量；通知按内容指纹比对（仓库通知 id 为列表位置序号，不稳定），双源基线只增不减防上游半份恢复误报；只有已绑定教务且开关开启时才联网，会话失效或取数失败静默跳过、不更新基线、不凭空报警
- 桌面组件新增「今日待办」：独立 Glance 组件（4x2，两档显示 2/3 条），走纯缓存待办口径（考试倒计时、学业落后、低电费、学习通作业，与今天页同一套提醒开关和过期过滤），不联网；每行点击直达来源页，放不下时页眉提示总数，没有待办时如实显示「暂无待办」；沿用 30 分钟周期刷新与今天页同步后的顺手刷新链
- 上课常驻通知三态（仿 NexioSchedule 超级岛骨架的通用版）：新「上课实况」渠道挂课前倒计时常驻（提醒窗口内显示几分钟后上课与教室）→ 开课「已上课」闪现 15 秒 → 课中剩余分钟+进度常驻，下课自动收起；准点靠 AlarmManager 精确边界闹钟（提醒点/上课/下课，无授权时逐级降级非精确不静默丢）+ 链式分钟对账（补发漏触发、切换状态、跨日重排），开机/更新/改时区自动重排；Android 16+ 用实况进度样式与 promoted 提升，低版本普通进度条兜底。上课提醒改按当前学期取课表（修复此前按浏览学期排课的分叉），旧 WorkManager 提醒降为兜底对账与去重共用不双发；提醒中心新增「上课常驻通知」开关与精确闹钟授权入口，关开关/退出教务即取消全部闹钟与常驻
- 学业进展新增跨学期成绩趋势：与已修课程名共用同一次全学期有效成绩取数（不额外发请求），按学期绘制折线，绩点/加权均分可切换、选择跨旋转保留；缺口学期断线并标「未加载」、部分失败如实提示，每点副标签显示门数与学分；缓存先行出图后增量更新，全部失败时保留已有缓存趋势，不拿缺口列表覆盖
- 课程详情改居中悬浮信息卡：今日与课表点课程不再进入详情页，改为居中悬浮卡按课程名、时间、星期节次、周次、教室、教师顺序展示（不展示课程说明、无按钮，返回或点外即关闭）；起止时间随课表设置作息走，节次待定时隐藏时间行；删除旧详情路由、页面与详情落盘残留

### 体验 / 工程
- 操作流程简化（生活）：电费页去掉顶部重复「查看明细」与低电量横幅的重复「充值」入口，明细统一走底部「用量明细」；洗浴「加入排队」去掉同名二次确认，提醒说明改为按钮下常驻小字；空闲教室「全天空闲」直接展开教室列表，不再需要再点「查看教室列表」
- 操作流程简化（教务 / 学习通）：课表页顶栏接通「课表设置」入口（此前参数空转、需绕经「我的→设置→课表设置」）；考试页「最近考试」Hero 与「备考中」首行去重，不再同一场重复出现；评教表单去掉与顶栏重复的「返回教学评价列表」入口
- 操作流程简化（今天 / 我的）：今天页待办前置到课程之前（紧急任务与学习通入口首屏可达），页头补「提醒中心」入口；生活速览未绑定时给「去绑定」（分别进电费/洗浴）而非无效「重试」；我的页去掉与「应用→设置」行重复的页头齿轮；「退出全部账号」弹窗补充与「清除全部数据」的区分说明
- 结构简化（教务）：删除几乎全重复的「全部教务事务」页，唯一独有项「空闲教室」并入教务首页「教务事务」区；选课预览点课程改为就地弹信息卡，不再进入只有返回按钮的「确认」空转页（同步更新对应源码契约单测）；成绩页不再在无成绩时静默跳到最近的旧学期，改为停留当前学期显示「本学期暂无成绩」并给「查看最近有成绩的学期」主动入口
- 结构简化（学习通 / 生活 / 引导）：学习通通知筛选与作业筛选解耦（通知独立「未读 / 全部」，并说明「未读以学习通为准，App 内阅读不清零」）；洗浴设备详情仅在预约的是本设备时才整屏锁定，预约别的设备时展示「已在 X 预约」提示并可正常返回；洗浴短信登录把「发送验证码」移到验证码输入框附近、位于「登录」之上
- 统一筛选草稿与选课预览交互：空闲教室节次/日期筛选改草稿模型，每次打开复制已提交值，取消/关闭不污染已提交筛选、应用才提交（节次面板新增强调文案、按钮改「清空」并补「取消」，日期面板「保存」改「应用筛选」且重开立即重置为已提交日期与月份），筛选胶囊清除改「立即清除」、无匹配时提示清除仅清节次与教学楼；选课列表去掉单选与「查看课程」按钮，点行直达预览；班级课表选班抽屉最近查询仅空搜索出现、同码不再在年级列表重复，补「关闭」与按课程时「先选课程，再选行政班」提示
- 共享抽取、死代码清理与文档规范化：删除第一轮审查可证死代码（整文件归属删除与重叠文件纯删除块，含电费加密死链、已删字段与零引用成员，行为不变），抽取 A/B 两批共享件（AppJson 单例、HttpBase 执行与派生、账号体检骨架、Worker 调度、滚动列/学期抽屉/单选行/结果弹窗、界面骨架与按压链、登录与加载运行器、仓储聚合与 TTL 迁移、加解密收口、Widget 基类与深链统一等，行为不变）；docs 统一文档格式规范并按 audit/record/redesign/reference 四夹分类与命名、同步全仓引用，新增三档 UI 质感升级说明与实施记录
- 加载骨架精细化：新增可组合骨架积木 `PrismSkeletonLayouts.kt`（页面容器 / 列表行 / 卡片 / 指标行 / 筛选胶囊 / 网格 / 图表卡 / 正文行），按各页真实排版定制骨架并替换原通用 `PrismSkeletonList`（今天、教务首页、课表、成绩、考试、选课、评教、校历、学业进展、学籍、通知、电费、钱包、用量明细、洗浴设备、订单详情、空闲教室、学习通、开源许可、绑定电费），不再千篇一律的大方块；考试详情 / 通知详情两份骨架按页结构预留（两页无 Loading 分支，暂未接线）
- 精致化打磨（第 1 轮 · 快赢，纯代码不增包体）：Dock 改白卡材质提升边界对比、明细金额等宽数字、成绩行/折叠头补触感与展开/收起动效、设置「色彩来源」高度平滑、学习通登录键盘 Next/Done、加载文案统一为 `PrismCopy.Loading`、「更新时间」口径统一、Hero 主数字字阶统一、行尾箭头统一、桌面小组件日期改 `yyyy.MM.dd`、绩点两位小数统一、密码提示按平台、我的页双标题收敛、选课纯告知弹窗「关闭」、节次文案空格统一、电费溢出菜单命名等
- 精致化打磨（第 2 轮 · 视觉/一致性，纯代码不增包体）：详情/教务 Hero 由整块高饱和 primaryContainer 收敛为中性卡面 + 左侧 primary 竖条、标题降为 headline（修正卡内标题大于页头的层级倒挂）；教务「常用功能」2×2 快捷格间距 4→12、圆角 24→20、强调色统一 primary；筛选 Chip 勾选图标改为仅选中时展开（未选中不再占位、切换平滑）；设置外观卡间距统一 8/12；空闲教室/洗浴「排队」「账单摘要」等分区标题补 heading 语义
- 精致化打磨（第 3 轮 · 行为/状态，纯代码不增包体）：课表时钟改生命周期感知（`repeatOnLifecycle(RESUMED)`）并按分钟边界对齐，后台不再空转、无变化不再整屏重组；电费首页与用量明细的手动刷新补「已刷新」成功反馈，失败只保留横幅不重复弹错；电费「暂无余额」按未绑定给「去绑定」、已绑定给「重试」，用量空态给「重新加载」；Snackbar 单槽增加 pending，带「撤销」的提示不会再被普通消息抢占
- 精致化打磨（第 4 轮 · 收尾，纯代码）：洗浴位置、账号状态两处通用可见「加载中」并入 `PrismCopy.Loading`；复核后确认其余「加载中」均为带对象名的上下文文案或读屏语义（保留更精确）、`yyyy-MM-dd` 仅剩服务端协议格式（不改）、引导/CTA 的 ArrowForward 属恰当，无遗漏大项
- UI 质感升级（Tier 1 · Prism 材质）：新增 `PrismShadow.kt`（`PrismElevation` 阴影令牌 + `Modifier.prismShadow` / `prismInset`）、`PrismMesh.kt`（`MeshGradientPainter`：`PrismMeshBackground` / `PrismMeshSurface` / `rememberPrismMeshPainter` / `prismMeshColors`）、`PrismOrganicShape.kt`（`MaterialShapes` / `Morph` 有机形状）；`PrismEdge` 改为 1px 渐变高光边；PrismCard / MetricCard / Button / Segmented / Dock / SnapSheet / AlertDialog / NoticeBanner 接入阴影，空态图标底 / Dock 指示器 / Hero 徽标用有机形状；Mesh 落点限 Today Hero、Welcome 背景、空 / 错误态、成绩账本卡、电费钱包与剩余电量 Hero、设备详情 Hero、洗浴位置主卡、页面标题行（alpha 0.10–0.16，每屏最多一处主渐变）
- UI 质感升级（Tier 2 · Haze 玻璃）：新增 `PrismHaze.kt`（`LocalPrismHazeState` 默认 null、`rememberPrismGlassStyle`）；`PrismNavigationScaffold` 创建 `rememberHazeState` 并用 `hazeSource` 包内容；Dock / SnapSheet / AlertDialog 用 `hazeGlass(input = HazeInput.Sources(state), GlassStyle.regular + shape / backgroundColor / tint / fallbackColor / rimHighlight)`；无源 / 预览 / 测试回退原实色，模糊不可用用不透明 `fallbackColor`，对话框跨窗口用 `Sources` 非 `Backdrop`，默认档 Balanced
- UI 质感升级（Tier 3 · 字体 / 配色 / 图标 / 动效 / 共享元素）：字体改为自托管 MiSans VF 子集（`res/font/misans_vf.ttf`，wght 400–700，覆盖全部中文 0 tofu + GB2312 一级，`Type.kt` 统一、`PrismType` API 不变，许可见 `docs/reference/misans-license.txt`，AboutScreen 与 LicensesScreen 补署名）；配色改用 MaterialKolor TonalSpot 从 9 个种子生成亮暗 18 套完整 `ColorScheme`（稳定 id / 顺序 / 标签与 `ThemePresets.scheme` 签名不变，暗色表面按亮度阶梯修正）；图标全量替换为 Lucide `ImageVector`（非 prism 47 文件约 270 处 + prism 7 文件 16 处 + androidTest，仓库无 Material Icons 残留）；新增 `ui/common/PrismLottie.kt`（`RawRes`、失败安全回退、遵守 `rememberPrismMotion().enabled`，配 `res/raw/lottie_welcome.json` / `lottie_empty.json`）并集成 WelcomeScreen 与空态；新增 `ui/common/SharedTransition.kt`（`LocalSharedTransitionScope` / `LocalSharedVisibilityScope` + `Modifier.prismSharedBounds`，减少动效 / 无 scope 回退，`RemeasureToBounds` 避免文字缩放），UnionApp 用 `SharedTransitionLayout` 包 NavHost，接通成绩行↔成绩详情、通知行↔通知详情两条共享元素路径
- 依赖调整：新增 Haze 2.2.0、MaterialKolor 6.1.0、Lucide 2.2.1、Lottie 6.7.1；移除 `material-icons-extended` 与 `roboto_flex.ttf`；工具链 Gradle 9.9.3 / AGP 9.5.3 / Kotlin 2.4.21，保持 Compose BOM 2026.09.00（Compose 1.12.1）/ material3 1.5.0

### 校验
- 单元测试 655 项全过（85 套件，0 失败 / 错误 / 跳过）；lint 0 问题（`No issues found.`）；本地执行 `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:compileDebugAndroidTestKotlin` BUILD SUCCESSFUL（3 分 17 秒），`tools/check-contrast.py` PASS；versionCode 92 / versionName 0.7.0

### 本轮未覆盖
- 未连接设备，真机走查待补：上课常驻通知与精确闹钟到达、上课三态切换、教务变化哨兵到达、今日待办桌面组件两档尺寸截断、课程悬浮卡与成绩/通知共享元素转场，以及 MiSans/Haze 玻璃/Lottie 动效的视觉与性能表现；设备端测试仅本次编译、未运行
- `assembleRelease` 因本机缺 `app/union-release.keystore`（signing config `release`）未能在本地验签，属既有本机签名限制、与本次改动无关；正式 APK 由 Release 流水线用 CI Secret 签名构建并校验 v2 签名 CN=Zhengcai Union

## v0.6.1

### 修复
- 培养方案「已修」标签不显示修复：有效成绩按学期隔离聚合，任一学期请求失败只跳过该学期、已成功学期的及格课程名仍可肯定打标并逐学期增量并入；今日待办的落后判定仍用严格完整集合，部分或空集合绝不冒充完整已获集合；空学期字典不落盘，回退旧非空缓存，避免把未知冒充已知空
- 已修标签完整性提示与待办兜底：全部学期成功时抽屉可精确计数「已修 X/Y」，部分成功显示「部分学期成绩暂不可用」并以「+」号提示不完整计数，理论课分母只计非实践环节；已修完整集合取数失败时不再连累学业进展/培养方案本身，也不抑制「必修当前未获」兜底提醒
- 导航状态反馈与无障碍呈现优化：全应用页面跳转统一防止重复入栈（`launchSingleTop`），课表设置补回凭证入口；加载帧、标题、锁定页提示与抽屉面板补齐读屏语义（加载/标题播报、提示实时播报、面板展开/收起自定义动作）

### 体验 / 工程
- 统一界面令牌与页面节奏：补齐卡片间距、Dock/强调/分段字体档与边框、图表带、滚轮选中带等令牌，加载/空/失败与过期视图统一为三视图口径；今日/引导、学习（成绩/课表/选课/事务/评价）、生活（电费指标与洗浴设备）、我的/作业各页改用共用学期选择与搜索字段、共用组件与页面节奏，评价页补登录过期处理，作业失败态统一走操作槽
- 清理死代码与无用引用：删除零引用的 Prism 组件/控件/进度轨、模型与工具函数及无用 import/变量（20 文件，约 -312 行净减），框架触达项保留，行为不变
- 排除重复 META-INF LICENSE 缩减 release APK：库附带的 `META-INF/**/LICENSE.txt` 共 11 份多为同一份 Apache 全文重复（包内约 33.5KB），运行期不读、开源许可页走 `aboutlibraries.json`，排除后 release APK 减少 35,694 B（约 -0.79%），功能与外观不变

### 校验
- 单元测试 537 项全过（68 套件，0 失败 / 错误 / 跳过）；lint 0 问题（`No issues found.`）；本地 heavy 前台执行 `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug` BUILD SUCCESSFUL（4 分 20 秒）；versionCode 91 / versionName 0.6.1

## v0.6.0

### 新增
- 跨日下一课与桌面课表动态跟随：今天页在没课或课程结束后切换显示明天第一节，桌面小组件从当前课往后排、已结束课程不再占行；跨周、跨学期按现行学期定位，明天数据分有课/无课/未同步三态如实呈现
- 学习通通知独立提醒：作业与通知两个开关真正独立，关闭作业或零作业不再挡住新通知；首次同步、重新开启与重新绑定不补发存量未读；通知与作业提醒逐条深链直达并展开对应记录
- 按课程搜索班级课表：选班抽屉同一搜索框切换「按班级 / 按课程」，按课程名或教师名关键词分页搜索教学班（`cxnr` 映射、`getckkb`/`gethbbj`），展开其行政班后选中看课表；不保存搜索词，最近班级机制不变
- 培养方案按学期抽屉展示：共享抽屉单选学期只看一组，默认当前学期；理论课按有效及格课程名精确匹配打「已修」tag（实践环节不打），抽屉行显示该学期已修计数，成绩不可用时不打标也不冒充未修
- 校历页：教务事务新增入口，选学期查看上课起止、假期起止、总周数与备注（`getxl` 每学期返回一组日期对象的实测形状）
- 考试逐场系统提醒：每场考试在开始前 24 小时窗口内只通知一次，改期按新时间重新认定；考试页分「备考中 / 已结束」两组，已结束考试不再占用顶部 Hero，今天页待办同步用备考中口径
- 电费按预计可用天数提醒：低电量由固定度数扩展为「按剩余度数 / 按预计天数」双模式（默认度数不变，天数阈值 1–14 天默认 3 天），严格七日预测不可靠时回落度数兜底，通知与今日待办共用同一判定
- 洗浴排队后台到号提醒：加入排队后启动短间隔后台轮询链，到号只发一次系统通知并直达洗浴页；窗口过期、取消排队、关闭开关或切换账号区域即停链不误报，与页内提示共用同一判定口径
- 洗浴钱包流水与订单详情：钱包新增余额流水分页列表，订单行可点进详情查看单笔记录的已有字段

### 修复
- 生活速览卡片精简：电费卡删除「（未结算）」、洗浴卡删除「共 X 个位置」总数段，只保留用量与排队信息
- 学业进展待办触发纠正：必修已过建议学期未修优先，或必修当前未获学分不为零时提醒（原可比对场景下当前未获信号被压住），两者皆无时不再常驻
- 班级课表选班抽屉改用全仓共享形式：去掉强制全高与专用行包装，改用共享抽屉默认档位与记录行，年级规则、本地搜索、最近查询与空态行为不变
- 提醒中心补齐每项真实触达范围文案（系统通知/今天待办/仅页内）；洗浴页内到号提示开始响应总开关，关闭全部提醒后不再弹出

### 体验 / 工程
- 今天页与桌面组件统一为现行教务学期定位口径，浏览学期不再影响「下一课」判断；组件不写会过期的分钟级倒计时文案；上课提醒 Worker 仍按浏览学期取周课表，为已知残留分叉
- 新增跨日解析、考试分类、双模式电量判定、学习通基线去重与逐条深链、排队轮询链状态机等纯逻辑测试；四路并行功能合流后全量对账无丢失

### 校验
- 单元测试 520 项全过（67 套件，0 失败 / 错误 / 跳过）；lint 0 问题；debug 三门禁与设备端测试编译同轮通过（4 分 48 秒）；versionCode 90 / versionName 0.6.0；正式 APK 由 Release 流水线构建并校验 v2 签名 CN=Zhengcai Union

### 本轮未覆盖
- 无连接设备，未做真机走查：通知实际到达与点击直达、桌面组件两档尺寸截断、抽屉与滚轮交互、TalkBack 朗读均待实机验收；设备端测试仅编译未运行
- 洗浴钱包流水的响应字段名与分页参数为文档形状加合成 fixture，未经实网响应核实，枚举原文透传；实网若不命中别名将为空态不误显
- 洗浴排队真实等待窗口与令牌时效未实测，后台链按加入起 120 分钟上限停链，极端省电下仍可能迟报或错过窗口
- 校历各日期键语义由接口键名展开与探针形状确认，文档未逐字定义响应键，实网取值后需人工核对标签

## v0.5.0

### 新增
- 课表新增“我的课表 / 班级课表”模式切换，班级模式复用切周、网格与课程详情；学期跟随课表设置，切回我的课表保留原周次
- 新增按年级选班抽屉，支持班级名称或代码的本地搜索、列表刷新及加载 / 空态 / 失败反馈；班级代码使用接口 `bjdm`，不从名称前缀推导
- 班级课表最近查询持久化到 `recent_classes`，按班级代码去重、最新置顶、最多保留 10 条，支持跨年级直接选择
- 新增学业进展页，展示教务“入学以来修读情况”：当前应修、已获、未获学分及获得率，保留动态类别、当前未获明细、教务事务入口与刷新失败时的缓存内容
- 培养方案已接入页面，按建议学期或类别分组展示理论课程及实践环节清单；上游没有课码，页面不做已修/未修差集标记
- 今日待办按培养方案派生落后必修：课程类别自身含“必修”、建议学期严格早于当前学期，且课程名称未命中有效成绩及格名称集合时提醒；名称仅去首尾空白后精确匹配，副标题取建议学期最早的一门，当前/未来学期不误报
- 任一必修方案建议学期可解析即只走主判定；当前学期未知或无可解析必修方案时使用“必修当前未获 X 学分”退路，比对缓存不完整时不将未知已获集合当成全部未修；保留独立提醒开关、总开关闸门和待办深链，不发送系统通知
- 学业进展与培养方案读取均采用一天缓存，今日页显式刷新二者；有效成绩课程名仍逐学期缓存优先，只读聚合不联网，不新增后台轮询

### 修复 / 集成
- 班级列表缓存键为 `jw.classes.{学期}.{年级}`，班级周课表缓存键为 `jw.timetable.{学期}.w{周次}.bj.{班级代码}`；与我的课表分键，班级查询不调用周次锚点写入，手动刷新绕过缓存，刷新失败保留已有内容
- 班级课表探针确认 `getAllbj` 的 `bjdm/bjmc` 列表字段及 `mycourseschedule` 的 `bjdm` 查询路线；`jstj` 按官方页面传空，本轮搜索仅过滤已取到的年级列表，非空搜索参数映射未证实，留待二期
- `getPyfa` 补齐大小写敏感的 `userID` 参数，按真实 `resultSet.llkc/sjhj -> xq/kc` 分组解析；不再把漏参请求的双空数组当成有效方案结论，也不把 `fxbj` 解释为已修标记
- 修读字段改用 `currentRequiredCredits` 直接承接 `dqyxxf`；获得率以当前应修为分母，应修为空或为零时不展示对应比例，不再用已获与未获两列相加补数；数字保留上游值，仅钳制比例显示
- 缓存升级为 `jw.progress.v2` / `jw.trainingPlan.v2`，避免继续命中旧字段或漏参空方案；待办统一调用四参数 `AcademicProgressCalc.todoItem()`，已获集合仅来自 type=1 有效及格成绩，含补考后有效通过，不使用原始成绩
- 学期比较统一为每学年秋/春/夏三槽，避免夏季与次年秋季碰撞；相对“第 X 学期”使用入学年归一，页面明细接线补传入学年；帮助文案同步为修读及当前未获口径
- Today 页 `modifier` 保持第一个可选参数，入口、回调及深链接线保留；本轮未新增选课或其他写操作入口

### 校验
- 合并提交 `cea74b9` 后以 600 秒时限同轮执行 `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --console=plain` 并通过（7 分 9 秒）；58 个测试类、395 项测试，0 失败 / 错误 / 跳过；学业进展 v3 单独集成时的 376 项测试及构建结果不作为合并后验收依据
- 本轮 lint 文本报告为 `No issues found.`，XML / SARIF 均为 0 条问题；`assembleDebug` 通过，产物为 `app/build/outputs/apk/debug/app-debug.apk`，SHA-256 为 `aacf14de35a7170489d180e9d270cf323d001e92afc0e3d5c100e4a7a556f6d4`；测试 XML、lint 报告与 APK 均新于合并时刻
- 前轮 lint 分析曾因 120 秒进程时限终止，延长后发现并修复 Today 页 `ModifierParameter` 错误；本轮合并后直接使用 600 秒时限，不沿用旧口径校验结论
- 文案精简审计：新增界面文案 27 处删改、8 处测试断言同步（参照既往精简提交口径），改后同轮三门禁再次全过（3 分 40 秒，395 项、lint 0），最终以审计后一轮为准；versionCode 89 / versionName 0.5.0；真机与设备端测试未做，正式 APK 由 Release 流水线构建并校验 v2 签名 CN=Zhengcai Union

### 本轮未覆盖
- 班级列表的服务端搜索参数映射留待二期；一期仅提供本地名称 / 代码过滤。我的 / 班级模式切换、选班、最近查询恢复、快速切班切周、断网与登录失效等设备交互尚未真机走查
- `cachedTodos()` 已具备学业进展只读分支，但既有桌面组件没有待办渲染入口且未调用该方法；需另行确定待办在哪个组件、以何种布局展示，本轮未新增组件待办行
- 非空 `hxxdkc` 当前未获弹窗明细仍未取到，元素别名仅有合成 fixture 覆盖，需有当前未获学分的账号复核；空明细不代表全部培养方案课程均已修完
- 培养方案无课码，名称精确匹配仍有同名课程误合并及名称差异漏匹配的风险；页面只展示方案清单，不标记已修状态
- 相对学期三槽归一已有纯函数测试，尚未遇到真实相对“第 X 学期”响应；仍需对应账号人工核对，不能把合成样本当实测证据
- 无连接设备，未执行未绑定去登录并返回、首次加载与培养方案分组展示、断网保留缓存、待办出现/消失与深链、提醒开关联动、教务修读数字人工核对等真机走查，也未运行设备端测试

## v0.4.7

### 新增
- 全应用接入 Material 3 MotionScheme（Expressive）：主题经 PrismMotionConfig 单一桥接层下发 fast / default / slow × effects / spatial 六规格，导航转场、共享控件及今天 / 学习 / 生活 / 我的与引导页面统一迁移
- Expressive 组件试点：电费用量详情采用 ButtonGroup 分段选择，空教室节次预设采用 FilledTonalToggleButton，欢迎页完成度轨采用 LinearWavyProgressIndicator，单选菜单项采用 SelectableDropdownMenuItem（组件层试点）

### 修复
- 电费恢复学号自由绑定：优先带入教务学号，否则带入已存电费账号；输入可修改，绑定、存储和查询以所填学号为准，不再要求与教务认证身份一致
- 保留电费统一当前房间的联网 / 缓存双路径、上海时区自然日区间、有限数值解析、低电量三态与七个完整日预测门槛；不可变绑定快照、一次性写入及待核实恢复继续保留
- 无限动画在系统关闭动效时停建，保留静态兜底；刷新按钮只在图层读取旋转进度，步骤条只在绘制阶段读取宽度进度，避免逐帧组合 / 布局更新
- 仪器用例过期文案与布局选择器同步对齐当前界面；未将仅编译通过表述为设备用例全部通过

### 体验 / 工程
- Material 3 从 1.5.0-rc01 升级至 1.5.0 stable
- effects / spatial 分别负责透明度、颜色与位移、缩放、尺寸；保留导航位移比例、先退后入时序、既有开关 / 按钮反馈及手势吸附参数，清理零调用旧动效入口
- 电费主页、用量详情、钱包 / 订单及绑定页移除解释段与冗长注释式文案，保留必要数据标签、动作、简短状态与无障碍功能名
- 根部按需共享 Skeleton 扫光与小加载器时钟：课表每占位 26 → 1、空教室 36 → 1 条共享扫光；凭证页小加载器结构上限 9 → 1 组、Profile 5 → 1 组共享形变 / 旋转状态，原生形状、周期与弹簧参数不变
- 周期规格统一经配置桥缓存；连接分组缓存行内几何与圆角，84 行表在几何不变重绘时新建 Path 由 84 → 0，单行展开只更新该行，不删尺寸动画来降低计数
- 新增 MotionScheme 桥接 / 系统开关纯 JVM 测试 17 项；本批补充自由绑定用例 1 项、性能 / 缓存回归测试 14 项，并替换严格身份断言；完成 42 路由覆盖与原生减少动效例外登记
- v0.4.6 已撤回，本版包含其完整 MotionScheme 改造及本批电费 / 性能调整；真机主观手感与真人无障碍走读仍未验证，不作 1 核 redroid 帧率断言

### 校验
- 单元测试 330 项全过（0 失败 / 错误 / 跳过）；lint 0 问题；assembleDebug 与 AndroidTest 编译通过；versionCode 88 / versionName 0.4.7

## v0.4.5

### 新增
- 无新增功能；本次为 v0.4.4 后三批收尾改动发版（下拉刷新统一、死代码清理与开关/按钮动效硬切优化）

### 修复
- 统一下拉刷新为今日页样式：共享容器 PrismRefreshContainer 恢复 M3 默认指示器（去掉 indicator={} 隐藏），今日页切换到同一共享容器，全仓 9 个调用点单一入口；逐页核对指示器覆盖式绘制，无需布局适配
- 优化开关与按钮动效硬切：开关对勾淡入缩放、轨道描边与图标颜色补动画；开关行副标题高度变化缓动；按钮 loading 标签与转圈交叉淡入；图标按钮与数值胶囊启停颜色、筛选芯片对勾补动画。滑块位移与按压弹簧手感参数不变
- 开关行行内数值胶囊横向展开抽为共享 PrismInlineActionReveal（隐私与安全「自动锁定」、提醒中心「上课提醒」「低电量提醒」三处迁移），规格保持 fade Fast + springSmooth 不变

### 体验 / 工程
- 清理未引用死代码与无用变量（32 文件，+6/-168）：删除 34 处无用 import、2 个无用局部变量、12 个零引用函数/常量/属性及整文件 domain/ShowerLedger.kt；框架入口、预览、序列化与资源触达项全部保留

### 校验
- 单元测试 245 项全过（0 失败）；lint 0 error；versionCode 86 / versionName 0.4.5

## v0.4.4

### 新增
- 无新增功能；本次为 UI 文案与动效统一审计的收尾发版，仅收敛既有页面的措辞、格式与交互反馈

### 修复
- 完成审计 P2 低严重度 127 项整改（按 20 批合并）：时间与日期格式、省略号与句号体例收口；重复字面量与死代码删除；间距与状态切换统一；列表与图表入场动画收口；按压反馈按控件尺寸分档（卡片/行、按钮、芯片、分段控件、Dock），并移除按压与 ripple 的叠加
- 页面标题统一改为读取路由枚举 LocalScreenTitle（枚举 42 项对齐、五批页面切换、锁定页骨架同步收口），消除各页手写标题与路由不一致
- 七项待决裁定落地：Q03 短/全分档、作业长版主句、统一「登录学习通」、统一截止未知文案、楼栋空名兜底「未命名楼栋」、欢迎页刻意零入场动效、生活卡时间戳不补
- 存疑项处理：评教「必答」后缀改为 MetaChip 小标签（同步测试断言）；日期筛选方向词「后一天」改为「下一天」；删除成绩页两处 Share 伪分享入口及专用代码并清理剪贴板死基础设施；开源许可页补读取失败与空库状态；帮助路径 9 处核实无误、TopUpTip 保留原案（附记 Q17 学号规则跳过、Q13 绩点尺保持现状）

### 体验 / 工程
- 动效规格收编：新增图表逐柱入场步进（ChartStagger）、确认框与轻提示统一转场；时间段统一走 TimeText.range（en dash 连接，空值不留悬空连接符）
- lint 修复 5 处 CI error：三处 Modifier 调整为第一个可选参数（页面头 / 页面脚手架 / 洗浴锁定脚手架），两处 animateItem 扩展封装加 @Suppress 注解并注明非 Modifier 工厂（动画规格与数值不变）

### 校验
- 单元测试 245 项全过（0 失败）；lint 0 error；versionCode 85 / versionName 0.4.4

## v0.4.3

### 新增
- 主题设置支持模式、色彩预设、动态取色三轴解析；未知偏好安全回退，系统不支持动态取色时自动降级
- Prism 自绘控件补充统一的键盘焦点描边，主题预设与焦点反馈共用稳定配置

### 修复
- 完成审计 P0 15 项整改：补齐评教未绑定登录出口；触觉反馈收口为单一出口并消除重复反馈；刷新失败统一走失败横幅；区分今天页加载、未绑定与六类失败结果；补全破坏性操作名称；收口账号状态映射与引导错误；统一 Prism 动效魔数并合并 SnapSheet 弹簧；修正选择器退场、加载形态与周次显示
- 完成审计 P1 87 项整改：统一术语词表、页面骨架与刷新形态，区分失败横幅和空态，补齐焦点与按压反馈，避免把加载误报为空态、把刷新失败误报成功或清空已有内容

### 体验 / 工程
- 新增 10 个页面 / 模块的 UI 文案与动效统一性审计报告，共记录 229 项问题（高 15 / 中 87 / 低 127），并附统一规范与整改清单
- Prism 动效时序、骨架加载、刷新容器与交互反馈进一步收口到共享规范；引导流程的错误出口和内容保留语义保持一致

### 校验
- 单元测试 245 项全过（0 失败）；lint 0 error；versionCode 84 / versionName 0.4.3

## v0.4.2

### 回退 / 修复
- 回退「今天」页样式到 0.4.0：待办移回页面底部；生活速览电费/洗浴两卡文案恢复 0.4.0；移除右上角通知入口
- 回退「课表」样式到 0.4.0：删除网格/按天切换与按天议程；去掉外层竖向滚动恢复一页固定布局；顶部学期/日期两行排版回归；移除右上角设置入口
- 电费用量柱状图：修复 7 天视图日期标签与柱子错位（轴标签按柱子槽位中心对齐）；柱状图日期统一走 TimeText 清洗（兼容缺年份 MM-dd / M月d日）

### 新增
- 洗浴：设备状态按 UUID/区域刷新、结束结果核对、预约与启动防重入、真实“最近使用”时间
- 应用级锁定守卫 + 深链锁定时暂存、解锁后消费
- 应用内更新取消下载、面板内失败反馈、退场保留发布信息
- 今天页缓存/来源/时效/首屏布局；绑定逐级状态机与验证码分型；凭证快照/体检/设置保存/搜索恢复
- 通知权限与渠道投递闭环；课表周加载与网格可访问；成绩/考试请求键与日程冲突；学籍/通知鉴权与学期加载

### 修复
- 洗浴写操作互斥与结束核对；锁定与深链导航守卫；更新下载取消隔离；PrismSnapSheet 下拖与退出
- 开关/滚轮/数值入口与计时锁定页；电费查询键与零值图表；空闲教室查询快照与节次可访问
- 作业通知快照/截断/刷新保留；学习通倒计时/过期 Hero/日期徽标/惰性列表/登录字段
- 合并 18 条修复分支并解决冲突：BindElectric 补 Box 导入、攒待办集合键改用 shown、课表滚回 verticalScroll

### 体验 / 工程
- lint：POST_NOTIFICATIONS 用权限字符串字面量（避开 InlinedApi）、refreshedAt 改 mutableLongStateOf

### 校验
- 单元测试 241 项全过（0 失败）；versionCode 83 / versionName 0.4.2

## v0.4.0

### 新增
- 统一异步状态与刷新层（PrismScreenState / PrismRefreshContainer）：教务事务、学习通作业、课表、教务首页共用同一套加载 / 刷新 / 保留内容语义
- 课表与教务首页补上刷新入口；学习通作业的未交 / 全部筛选改为滚动吸顶
- 电费图表新增可展开数据表，读屏可逐条查看；柱状图本身改为一句汇总朗读
- 数值滚轮支持读屏调节（双指滑动、上一项 / 下一项），不再只能靠触摸
- 正文系统字号上限由 1.6 放开到 2.0；课表网格与图表按 dp 锁死，仍保持 1.6 上限
- 评教问卷页底常驻提交条，长问卷滚动时提交入口不丢失
- 应用内更新支持取消下载，并在下载中显示确定性进度条

### 修复
- 未绑定账号时，今天 / 生活下拉刷新误报「已刷新」，改为「已刷新 / 部分失败 / 刷新失败 / 请先绑定账号」
- 成绩页切换学期或有效 / 原始口径会重复并发加载；现在只加载一次，挂科判断所需的原始成绩请求保持不变
- 电费刷新失败不再把已有余额整页换成错误态，保留内容并提示原因
- 钱包页错误态补上重试；消费记录进程重建后分页状态与列表保持一致
- 通知深链此前只在「今天」页生效，现在任意页面都能落到目标页
- 复制成绩、在日历中创建课程 / 考试此前无任何反馈，现在给出成功或失败提示
- 登录页键盘「完成」现在会直接提交表单
- 提醒总开关在系统通知未允许时不再误报「已开启」；关闭后可撤销
- Android 12 以下不再允许切换动态取色
- 清除缓存增加危险操作确认
- 洗浴位置选择加载中不再误显「暂无可选项」；未绑定时隐藏位置卡
- 底部导航补上导航栏安全区内边距
- 洗浴与设备页的 15 秒轮询改为前台运行，退后台即停止
- 空闲教室跨午夜后自动更新「今天」与可选日期范围
- 修正 2.0 字号下图表轴标签溢出、课表网格文字挤出单元格的问题

### 体验 / 工程
- 移除今天页重复的「查看全部生活服务」入口，以及「我的」页头重复的设置按钮
- 底部抽屉在平板 / 横屏限宽 640dp 并居中，顶部加 8dp 渐隐
- 明细表补「第 N 项，共 M 项」分组语义；行项补按压缩放反馈
- 新增 PrismScreenState 与 PrismFontScale，图表 / 网格字号策略收口到 token
- 图表读屏测试改为断言汇总描述与数据表内容

### 校验
- 单元测试 221 项全过；lint 0 error；versionCode 81 / versionName 0.4.0

## v0.3.13

### 新增
- 关于页支持应用内更新：发现新版本后可下载 Release APK 并直接调起系统安装器，带下载进度；未授权「安装未知应用」时引导前往设置
- 更新说明按小节转成可滚动的记录表，长正文不再撑爆弹窗
- 课表设置页学期选择改为抽屉记录表，「跟随教务」与固定学期一目了然
- 电费房间选择（绑定页与电费页）改用抽屉记录表，当前房间打勾
- 洗浴位置选择折叠已选层级，只展开下一级，点摘要即可回改

### 修复
- 洗浴设备三态配色统一到主题色，图标改用淋浴头
- 洗浴中页移除计费说明卡片，全屏流程更干净
- 成绩页学期选择统一为记录表抽屉，与课表设置保持一致
- PrismAlertDialog 正文限高 320dp 并支持滚动，长说明在大字号下不再顶穿屏幕

### 体验 / 工程
- 洗浴预约与洗浴中全屏页文案精简
- 移除未使用的 PrismOptionSheet，下拉语义测试改名为 PrismDropdownFieldSemanticsTest
- 新增 FileProvider 与 REQUEST_INSTALL_PACKAGES 权限，仅用于应用内更新安装

### 校验
- 单元测试 195 项全过；lint 0 issue；versionCode 80 / versionName 0.3.13

## v0.3.12

### 新增
- 今天页 Hero：没有正在上的课时改为展示下一节课程与「距上课 X 分钟」，不再显示「当前没有课程」
- 学习通通知支持展开，已读通知只在「全部」展示，未交无未读时显示「暂无未读通知」
- 洗浴预约成功后进入全屏锁定预约页（仅启动/取消），洗浴中进入全屏锁定页（仅结束），期间阻断跨页导航
- 设备详情页预约成功即刻全屏，并以预约数据启动被预约设备
- 桌面小组件拆分为「今天课表」与「电费 + 洗浴」：课表按参考图重做，生活组件两栏展示电费与洗浴状态

### 修复
- 洗浴设备页重排：去掉与位置卡重复的区域标题行，统计胶囊收进位置卡内并居中
- 设备卡改为三态显示（空闲 / 预约 / 洗浴），图标、号码与状态标签水平居中，窄列不再挤成省略号
- 设备状态语义色统一：空闲绿、预约蓝、洗浴红，列表与详情页共用同一套配色
- 关于页品牌卡滚动边框不可见、只有单色，改为多彩扫光铺满四角
- 电费图表日期刻度改为首尾覆盖、均匀对称，窄屏自适应抽稀
- 洗浴页精简：移除洗澡账本/再来一次/预约空闲设备，设备四列，位置卡压缩到约 1.5 行
- 今天页课程地点统一套用课表页过滤规则

### 体验 / 工程
- 预约页与洗浴中页共用统一全屏骨架
- 清理旧单组件与洗浴预约死代码，小组件快照瘦身

### 校验
- 单元测试 195 项全过；lint 0 error；versionCode 79 / versionName 0.3.12

## v0.3.10

### 新增
- 桌面速览小组件：今天课表 / 电费余额 / 今天待办，只读缓存渲染 + 深链跳转 + 周期刷新兜底

### 体验 / 工程
- 接入 Baseline Profile（profileinstaller 运行时 + :baselineprofile 宏基准模块），启动更快
- lint 门槛收紧：warning 视作 error，历史 33 条告警清零
- CI：构建环境抽取为 composite action；发版提交与 baseline 生成物提交不再重复触发 CI

### 校验
- 单元测试全过；lint 0 error；versionCode 77 / versionName 0.3.10

## v0.3.9

### 修复
- 更新弹窗不再把发布说明里的 HTML 注释模板原样显示，只展示干净的更新要点
- GitHub Release 正文发布时自动去掉模板注释，网页端也不再露出

### 校验
- 单元测试全过；lint 0 error；versionCode 76 / versionName 0.3.9

## v0.3.8

### 修复
- 「暂不绑定」不持久化、冷启动反复回欢迎页
- 教务通知 / 学籍改为 TTL + 手动刷新，失败保留旧数据
- 自动锁定真正生效：冷启动与取消验证都保持锁定；生物识别不可用有提示
- 上课提醒按课次精确调度，不再被 15 分钟周期拖到临上课才发
- 凭证解密失败给可读提示，不再静默当作未绑定
- 未完成引导时通知深链不再被丢弃
- 页面级异常统一走全局错误提示

### 体验
- 今日 / 生活首屏并发加载；刷新失败如实反馈
- 通知 / 学籍进入先显示缓存；成绩 / 通知 / 选课支持搜索与筛选
- 未绑定 / 登录失效空态统一「去登录」，登录成功回到来源页
- 进程被杀后详情页按快照恢复，恢复不到显示「内容已过期」
- 登录表单支持系统自动填充 / 密码管理器
- 学籍 / 通知 / 课表显示上次更新时间
- 通知详情正文做 HTML 清洗
- 字号跟随系统放大上限提升到 1.6；搜索框键盘「搜索」动作

### 优化 / 体积
- 内置可变字体仅保留字重轴：1.79MB → 186KB，安装包明显减小
- 缓存读取移出主线程；清理 8 个未使用的设置项

### 校验
- 单元测试全过；lint 0 error；versionCode 75 / versionName 0.3.8

## v0.3.7

### 优化
- 关闭 R8 混淆（-dontobfuscate）：开源项目混淆无收益、堆栈还难读；代码裁剪 / 优化与资源压缩照常保留
- 语言资源仅保留中文与英文，裁掉第三方库附带的 80+ 语言翻译，进一步减小 APK

### 校验
- 单元测试全过；lint 0 error；versionCode 74 / versionName 0.3.7

## v0.3.6

### 优化
- release 构建开启 R8 代码压缩/混淆与资源压缩（isMinifyEnabled / isShrinkResources），补全 kotlinx.serialization 与 aboutLibraries 保留规则：APK 更小、冷启更快、反编译更难
- 五个网络客户端（教务 / 学习通 / 电费 / 洗浴 / 更新检查）改为共用同一个 OkHttp 连接池与线程池，各自保留超时与独立 CookieJar

### 体验
- 今日页空闲时改为 30 秒刷新，仅在上课进行中保持 1 秒，减少每秒整屏重组与耗电

### 精简
- 移除不可达的「教室详情」页面及路由（数据源错误、从未被导航）
- 移除学籍页无效的「查看家庭信息」按钮（只显示固定文案、无真实数据）
- 删除未使用的占位页 ScreenPlaceholder 与 AppState.clear()

### 隐私
- 关闭 android:allowBackup：课表 / 成绩 / 学籍 / 通知等明文缓存不再进入系统或云端备份

### 校验
- 单元测试全过（新增账号体检汇总与 HttpBase 共享连接池用例）；lint 0 error；versionCode 73 / versionName 0.3.6

## v0.3.5

### 新增
- 洗浴账本：洗浴页显示本月洗澡次数、总时长与花费（按消费明细聚合）

### 体验
- 今日页电费副标题改为「今日 X 度」，去掉「预计可用天数」
- 刷新按钮统一为按钮内图标转圈，去掉点击后额外加载动画
- 学习通作业支持行内展开详情（不新增页面）
- 关于页品牌卡流光描边动效（随主题取色，卡内固定品牌色）

### 精简
- 移除教材确认 / 免修申请 / 学籍异动三个低频入口与教材页

### 校验
- 单元测试 171 项全过；lint 0 error；versionCode 72 / versionName 0.3.5

## v0.3.4

### 新增
- 品牌启动页：冷启动不再闪白（core-splashscreen + Compose 首帧兜底）
- 洗浴「再来一次上次设备」快捷预约：记住上次设备与位置，一键复用
- 空闲教室 / 洗浴页内手动刷新入口

### 体验
- 登录/绑定页返回「放弃填写？」确认，避免误丢输入
- 可访问性：补全非装饰性图标 contentDescription
- 动效收尾：剩余列表项 animateItem、可展开区块 animateContentSize

### 工程
- 新增 GitHub Actions CI（assemble + 单测 + lint）与 Release 发布流水线
- 修复设备端 5 项既有测试失败；新增 ShowerReadyLayoutTest（洗浴页布局验收）
- lint 清理（StaticFieldLeak 等），保持 0 error

### 校验
- 单元测试 171 项全过；assembleRelease 通过；versionCode 71 / versionName 0.3.4；v2 签名 CN=Zhengcai Union

<!--
模板（复制到上面，改版本号和内容）：

## vX.Y.Z

### 新增
- ...

### 修复
- ...

### 体验 / 工程
- ...

### 校验
- 单元测试 N 项全过；versionCode NN / versionName X.Y.Z
-->
