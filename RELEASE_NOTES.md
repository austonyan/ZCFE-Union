<!-- release: v0.7.0 -->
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
- 单元测试 655 项全过（85 套件，0 失败 / 错误 / 跳过）；lint 0 问题（`No issues found.`）；本地执行 `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:compileDebugAndroidTestKotlin` BUILD SUCCESSFUL（3 分 17 秒），`tools/check-contrast.py` PASS；versionCode 92 / versionName 0.7.0；正式 APK 由 Release 流水线构建并校验 v2 签名 CN=Zhengcai Union

### 本轮未覆盖
- 未连接设备，真机走查待补：上课常驻通知与精确闹钟到达、上课三态切换、教务变化哨兵到达、今日待办桌面组件两档尺寸截断、课程悬浮卡与成绩/通知共享元素转场，以及 MiSans/Haze 玻璃/Lottie 动效的视觉与性能表现；设备端测试仅本次编译、未运行
- `assembleRelease` 因本机缺 `app/union-release.keystore`（signing config `release`）未能在本地验签，属既有本机签名限制、与本次改动无关；正式 APK 由 Release 流水线用 CI Secret 签名构建并校验 v2 签名 CN=Zhengcai Union
