<!-- release: v0.7.2 -->
### 新增
- 自动检查更新（延续自 v0.7.1）：默认每 24 小时检查一次，关于页可调每 6 / 12 / 24 小时或每 3 天（72 小时）或关闭；独立「应用更新」通知渠道，同版本不重复通知，点击通知直达关于页

### 修复
- 恢复课表左右滑动翻周：移除课表网格内层横向滚动与 340dp 最小宽（与外层周切换横向拖拽同向竞争、吞掉手势），网格只保留竖向滚动；保留周按钮、首末周锁定、过半页 / 甩速吸附、弹簧与减少动效、班级课表共用路径、竖向滚动与课程点击；新增 `TimetableGridGestureContractTest` 防回归
- 全面屏与沉浸式标题栏：顶部改为从屏幕最顶（含状态栏）向下的全宽垂直渐变（主题主色 → 透明），Tab 页头只做 `statusBarsPadding()`；详情 `TopAppBar` 自消费状态栏 inset 并叠全宽垂直渐变；`Scaffold` 透明且不向页面下发 inset，页面内容铺满全屏并延伸至 Dock 与系统导航栏后方，各滚动页通过 `LocalPrismBottomInset` 留出底部空间，Dock 玻璃采样真实滚动内容

### 体验 / 工程
- 第五轮现代感 · 配色：MaterialKolor 生成风格由 `TonalSpot` 改为 `Expressive`（先评估 `Vibrant`，因浅色表面层级对比 1.161 < 1.2 被对比度门禁否决），18 套亮暗配色仍全部达标
- 第五轮现代感 · 字阶与呼吸感：页标题 28→32sp、分组 / 卡片头 17→18sp、新增详情顶栏 20/26sp、指标数字 34→36sp；今天 / 课表 / 教务 / 生活 / 我的五个 Tab 页顶留白 4→8dp
- 第五轮现代感 · 投影纪律：`PrismCard` 默认仅 Hero 主卡（`corner == PrismShapeRole.Hero`）保留落影，普通卡片改 tonal 底色 + 1px 渐变高光边；Hero 阴影收敛到 2dp / 亮 0.12 / 暗 0.38，控制件与浮层（Dock / SnapSheet / AlertDialog）仍保留原生硬件落影
- 第五轮现代感 · 首屏与主卡材质：欢迎页升级品牌 Hero 舞台（184dp `Cookie4Sided` 有机形状 + `primaryContainer` + Mesh + 128dp Lottie + tagline，主按钮加高至约 56dp）；教务学期主卡改 `primaryContainer` tonal Hero + Mesh；我的账号卡与生活两张服务卡补 Mesh 氛围；Dock 选中胶囊叠白色低 alpha 垂直高光（亮 0.18 / 暗 0.08）与顶部 1px 亮边

### 校验
- 单元测试 671 项全过（88 套件，0 失败 / 错误 / 跳过）；lint 0 问题（`No issues found.`）；本地执行 `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:compileDebugAndroidTestKotlin` 通过，`tools/check-contrast.py` PASS；`versionCode 94 / versionName 0.7.2`；正式 APK 由 Release 流水线构建并校验 v2 签名 CN=Zhengcai Union（v0.7.1 已撤回，由本版替代）

### 本轮未覆盖
- 未连接真机：Expressive 配色、32sp 页标题 / 20sp 详情顶栏、仅 Hero 投影、欢迎页有机舞台与教务 tonal 主卡实际观感；全面屏挖孔 / 三键导航、Dock 玻璃采样真实内容、课表手势时序、自动检查更新在厂商省电策略下的投递与大字号 / TalkBack 均待真机复核
- 本地缺 release keystore 无法本机验签，正式 APK 由 Release 流水线用 CI Secret 签名并校验 v2 签名 CN=Zhengcai Union
