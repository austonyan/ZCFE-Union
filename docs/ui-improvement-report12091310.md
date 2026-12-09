# Union UI 改进报告

## 总览

Union 的新 UI 主路径大多已接通，当前应优先补齐异步操作的正确性、锁定流程的恢复能力，以及大字号和读屏下的关键操作可达性。最高优先级是更新下载取消后的重试竞争、洗浴结束结果不明时无法核对、自动锁屏丢失导航状态、课表未缓存周失败后永久停在加载，以及请求结果覆盖到错误房间、学期或筛选条件。本次覆盖全部六个区域（今天、学习/教务、生活、我的/设置、引导/登录、共享组件），输入共包含 113 条核查通过的原始发现，严重度为 P1 × 45、P2 × 68，无 P0；其中 PrismSnapSheet 的下拖方向在生活与学习/教务各记录一次，已并入 C01，独立发现为 112 条（P1 × 44、P2 × 68）。今天页还需补齐稳定的学习通通知入口、缓存即时展示和待办更新闭环；学习/教务需要补失败终态、刷新后保留旧数据，以及课程触达与读屏上下文；统一页头、标题语义与减少动效适合在共享层一次修复。报告依据 `2e6cdeb` 基线的已核查源码，未进行构建、设备渲染、TalkBack 或性能采样，文中的布局、字宽与对比度估算均作为待验收的静态风险。

## 新 UI feature 现状

`works` 表示已核实的主路径完整，仍可有列出的局部改进；`partial` 表示已有实现但关键状态或边界未闭环；`rough` 表示目标能力仅间接接通。重复 feature 合并展示；同一 feature 的区域评价不一致时按范围拆开，或采用仍存在关键缺口的状态。

### 今天、学习通与桌面小组件


| feature                             | 一句话现状                                 | 状态      | 需要补的地方与位置                                                                                                                                                                                                                               |
| ----------------------------------- | ------------------------------------- | ------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| F01 今天页课程卡片与统一卡片语言（b384693）         | 上午、下午、晚上分组及课程详情点击、生活和待办卡片已实现。         | partial | 统一滚动页头、提高待办优先级，补课程行的大字号布局和分组语义；`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:347-447`、`:754-821`，见 T12、C14、C16。                                                                                                   |
| F02 课间 Hero：下一节课程与倒计时（9562424）      | 正在上课、下一节、今日结束、无课和未同步分支均已实现。           | partial | 解除固定高度约束，跨周校验课表，并暂停后台计时；`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:285-300`、`:485-669`，见 T07、T09、T13；按包含布局、时效和生命周期的完整范围评价。                                                                                     |
| F03 课程地点复用课表过滤（9562424）             | 今天页已复用课表的 `displayLocation`，跨页地点口径一致。 | works   | 无新增功能缺口；保留复用关系：`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:97`、`:364`、`:550`、`:612`、`:736`，定义在 `app/src/main/java/com/union/campus/ui/screens/study/TimetableScreen.kt:1128`。                                   |
| F04 常驻今日待办聚合                        | 评教、考试、低电量和学习通作业已聚合，空列表仍保留区域。          | partial | 补加载/失败/真空态、来源刷新后重算、截止时间更新和缓存订阅；`app/src/main/java/com/union/campus/data/repo/TodoRepository.kt:25-113`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:225-317`，见 T04—T06。                                          |
| F05 今天页学习通通知入口（596a553）             | 今天页只能借符合条件的作业待办间接进入学习通，未暴露未读通知。       | rough   | 增加常驻入口与 `unreadNotices` 摘要，未绑定或失败时仍保留导航；`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:433-447`、`:966-975`，见 T01。                                                                                                  |
| F06 学习通通知展开与未读空态（596a553）           | 目标页已有未读计数、展开状态、无未读空态和全部通知列表。          | partial | 补快照保留、解除 `take(5)` 截断并稳定刷新后的阅读位置；`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:669-722`，见 A01、A02、A04、A09，与 F05 的首页入口缺口分开评价。                                                                                |
| F07 缓存优先、并发加载与刷新反馈（ffa5bf6、6ba30ba） | 已读课表缓存并并发请求课表、电费和洗浴，能反馈部分失败。          | partial | 缓存命中应立即展示，来源状态独立维护，待办真实更新纳入刷新统计；`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:143-265`、`:319-331`，见 T02—T05。                                                                                                      |
| F08 今天同步后重建桌面小组件（9dc6233 联动）        | 首次加载和手动刷新均已调用小组件刷新 Worker。            | works   | 保留现有联动；`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:195`、`:265`，入口定义在 `app/src/main/java/com/union/campus/widget/UnionWidgetRefreshWorker.kt:54`。                                                                |
| F09 桌面速览小组件与应用入口衔接                  | 课表和生活小组件已拆分，已按新范围移除待办快照。              | partial | 补 `today` 深链映射及 Tab 导航规则；`app/src/main/java/com/union/campus/widget/WidgetCommon.kt:88`、`app/src/main/java/com/union/campus/widget/LifeWidget.kt:87`、`app/src/main/java/com/union/campus/app/UnionApp.kt:139-150`，见 C08；不将已移除的待办快照报为缺失。 |


### 学习 / 教务


| feature                        | 一句话现状                                                        | 状态      | 需要补的地方与位置                                                                                                                                                                              |
| ------------------------------ | ------------------------------------------------------------ | ------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| F38 课表在 2.0 字号下固定网格文字（0c7f473） | 按实际 fontScale 反算字号，行高与留白以 `PrismFontScale.Grid` 封顶，符合固定网格例外。 | works   | 无代码缺口；七列课表、单节课程和周切换栏在 2.0 字号下的实际渲染待设备验收；`app/src/main/java/com/union/campus/ui/screens/study/TimetableScreen.kt:693-702`、`app/src/main/java/com/union/campus/ui/theme/Theme.kt:41-45`。 |
| F39 学习通作业分组、倒计时与展开详情           | 截止压力分桶、已交筛选、详情展开、未知截止说明和可见/读屏文案一致均已实现。                       | partial | 前台分钟级时钟驱动倒计时与分组，过期作业不长期占据 Hero，日期尾栏与徽标适配大字号，列表逐条惰性组合；`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:367-394`、`:482-509`、`:557-667`，见 A05—A09。               |


### 生活


| feature                    | 一句话现状                                  | 状态      | 需要补的地方与位置                                                                                                                                                                                                                                                                                                                                                                          |
| -------------------------- | -------------------------------------- | ------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| F10 生活页统一卡片与滚动页头           | 已使用 Prism 页头、中性服务卡、低电量告警和真实刷新结果。       | partial | 补首屏来源状态、页头说明和卡片字阶；`app/src/main/java/com/union/campus/ui/screens/life/LifeScreen.kt:63-95`、`:139-194`，`app/src/main/java/com/union/campus/ui/screens/life/LifeServiceCard.kt:52-77`，见 L12、L20、C16。                                                                                                                                                                                 |
| F11 电费余额、费用估算与刷新保留         | 余额、低电量、七天/月度趋势和用量/费用切换均已实现。            | partial | 请求与房间/区间绑定，导航明确传房间，刷新保留 Ready；`app/src/main/java/com/union/campus/ui/screens/life/ElectricScreens.kt:376-429`、`:580-659`、`:849-872`，见 L06、L07、L13。                                                                                                                                                                                                                                 |
| F12 电费日期轴抽稀与首尾对称刻度         | 已按可用宽度测量标签并覆盖首尾日期。                     | partial | 分开真实峰值和绘图分母，避免全零区间显示峰值 1；`app/src/main/java/com/union/campus/ui/screens/life/ElectricBarChart.kt:89`、`:128-132`、`:204`，见 L17。                                                                                                                                                                                                                                                      |
| F13 电费图表读屏汇总与数据表           | 已提供汇总、展开状态和完整逐行数据，数据表文字可缩放。            | works   | 无已核实的独立功能缺口；保持真实峰值口径一致并安排读屏验收；`app/src/main/java/com/union/campus/ui/screens/life/ElectricBarChart.kt:113-122`、`:243-280`、`:302`，零值显示修复见 L17。                                                                                                                                                                                                                                      |
| F14 房间与洗浴位置抽屉选择（含 d2fa72c） | 电费房间、绑定四级路径和洗浴位置均已接入模态抽屉与当前值摘要。        | partial | 修正共享下拖方向和退出生命周期，补绑定逐级状态/重试/恢复，并将选择后的请求绑定到目标；`app/src/main/java/com/union/campus/ui/prism/PrismSnapSheet.kt:106-155`、`app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:91-194`、`:260-381`、`app/src/main/java/com/union/campus/ui/screens/life/ElectricScreens.kt:501-521`，见 O01、O05、O06、L06、C01、C17。                                                  |
| F15 空闲教室组合筛选与跨楼栋查询         | 日期、节次交集、多选预设、六并发、局部缓存和本地冲突均已实现。        | partial | 修复取消污染缓存与部分失败隐藏，补逐节操作、选中语义和图形辨识度；`app/src/main/java/com/union/campus/ui/screens/life/FreeClassroomsScreen.kt:216-246`、`:406-502`，`app/src/main/java/com/union/campus/ui/screens/life/ClassroomComponents.kt:305-435`、`app/src/main/java/com/union/campus/ui/screens/life/ClassroomFilters.kt:189-323`，见 L08、L09、L11、L14、L24。                                                       |
| F16 洗浴设备四列布局与状态色           | 四列等宽、末行占位、空闲/预约/洗浴文字配色和故障独立表现均已实现。     | works   | 无已核实的独立功能缺口；长设备名及大字号四列效果尚待设备验收；网格位于 `app/src/main/java/com/union/campus/ui/screens/life/ShowerScreens.kt:1014-1049`，状态卡复用 `app/src/main/java/com/union/campus/ui/screens/life/ShowerComponents.kt`。                                                                                                                                                                                |
| F17 预约成功与洗浴中锁定全屏           | 两种流程已共用骨架，具备服务端剩余时间、到期处理、返回拦截、常亮及结束确认。 | partial | 补应用级预约守卫、写操作防重、预约目标恢复、结束结果核对及计时/宽屏布局；`app/src/main/java/com/union/campus/app/UnionApp.kt:131-172`、`app/src/main/java/com/union/campus/ui/screens/life/ShowerScreens.kt:613-771`、`app/src/main/java/com/union/campus/ui/screens/life/ShowerSessionScreens.kt:93-133`、`app/src/main/java/com/union/campus/ui/screens/life/ShowerLockedScaffold.kt:56-174`，见 L01、L03—L05、L10、L23、C04。 |
| F18 设备详情、钱包及消费明细           | 设备状态、不可预约原因、钱包、充值和分页消费记录均已有入口。         | partial | 刷新设备快照、修正剩余时间标签，把增长记录改为惰性列表；`app/src/main/java/com/union/campus/ui/screens/life/ShowerDeviceScreens.kt:68-107`、`:249-339`，`app/src/main/java/com/union/campus/ui/screens/life/ElectricScreens.kt:247-304`，见 L15、L19、C11。                                                                                                                                                           |


### 我的与设置


| feature                         | 一句话现状                                       | 状态      | 需要补的地方与位置                                                                                                                                                                                                                                                      |
| ------------------------------- | ------------------------------------------- | ------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| F19 帮助页关键词搜索（2e6cdeb）           | 问题、答案和主题匹配、命中展开、无结果和清除均已接通。                 | partial | 搜索前展开快照随搜索状态保存，并补主题标题语义；`app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt:207-250`、`:327-354`，见 M10、C14；搜索期间重建后的恢复仍是本 feature 的缺口。                                                                                                               |
| F20 更新说明完整展示（2e6cdeb）           | Full 面板、独立滚动、小节条目、继续滚动提示及模板注释过滤均已实现。        | works   | 补小节 heading 语义和统一日期格式；`app/src/main/java/com/union/campus/ui/screens/me/AboutScreen.kt:483-515`，模板过滤在 `app/src/main/java/com/union/campus/data/remote/update/UpdateChecker.kt:93-105`，见 M13、C14。                                                               |
| F21 应用内检查更新、下载与安装（8c55882）      | 已有检查中反馈、安装权限引导、确定/不确定进度和取消入口。               | partial | 取消完成前禁止重试、取消底层 Call、隔离临时文件，并把失败留在面板内；`app/src/main/java/com/union/campus/ui/screens/me/AboutScreen.kt:173-234`、`app/src/main/java/com/union/campus/data/remote/update/AppUpdateInstaller.kt:56-85`，见 M01、M06、C17。                                              |
| F22 关于页品牌卡流光边框（72785e6、b23be5a） | 已使用独立 sweep 渐变外圈、纯色内卡及绘制阶段角度读取，减少动效时保留静态边框。 | works   | 无新增代码缺口；浅色、深色和滚动场景尚待截图验收；实现位于 `app/src/main/java/com/union/campus/ui/screens/me/AboutScreen.kt:109-141`、`:256-257`。                                                                                                                                            |
| F23 提醒阈值和自动锁定数值滚轮（79d2623）      | 已有 48dp 入口、范围/当前值、setProgress 和上一项/下一项动作。   | partial | 开关行重排、滚轮实测居中，并为入口补用途名称；`app/src/main/java/com/union/campus/ui/prism/PrismComponents.kt:641-698`、`app/src/main/java/com/union/campus/ui/prism/PrismWheelPicker.kt:75-276`、`app/src/main/java/com/union/campus/ui/prism/PrismControls.kt:165-218`，见 C05、C06、C20。 |
| F24 四平台账号体检与凭证管理                | 独立检查、脱敏账号、状态徽标和逐平台退出均已接通。                   | partial | 凭证变化废弃旧结论、长失败原因换行，凭证读取移至 IO；`app/src/main/java/com/union/campus/ui/screens/me/CredentialScreens.kt:143-155`、`:215-309`、`:398-450`，`app/src/main/java/com/union/campus/ui/screens/me/MeScreens.kt:63-76`，见 M02、M07、C18。                                         |


### 引导与登录


| feature                    | 一句话现状                                              | 状态      | 需要补的地方与位置                                                                                                                                                                                                                                                                                                                                                               |
| -------------------------- | -------------------------------------------------- | ------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| F25 欢迎页跳过引导持久化（c0d5a2c）    | 跳过时先写入 onboardingDone，下次启动读取的链路完整。                 | works   | 功能闭环已核实；欢迎页另需修复标签和次要按钮的大字号布局；`app/src/main/java/com/union/campus/app/UnionApp.kt:119-122`、`:194-200`，`app/src/main/java/com/union/campus/ui/screens/onboarding/WelcomeScreen.kt:70-112`，见 O13。                                                                                                                                                                          |
| F26 教务图形验证码提示与刷新（37e0b66）  | 按需展示、加载失败提示、刷新、账号变更清空和恢复重取均已有实现。                   | partial | 服务端验证码错误应映射到正确类型，失败布局必须保留刷新动作；`app/src/main/java/com/union/campus/data/remote/jw/JwClient.kt:184-188`、`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginAcademicScreen.kt:155-165`、`:275-304`，见 O02、O03。                                                                                                                                                   |
| F27 洗浴密码/短信登录与重发倒计时        | 已实现发送与登录防重、按手机号区分发送状态，以及 elapsedRealtime 的 60 秒限制。 | works   | 主路径完整；补编辑后错误清理及短信字段的真实错误语义；`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginShowerScreen.kt:223`、`:254-275`，见 O10、C21。                                                                                                                                                                                                                                    |
| F28 表单交互与返回确认（f134e98）     | 顶栏和系统返回共用放弃确认，自动带入学号不被算作用户输入。                      | partial | 完善字段错误生命周期、恢复房间路径并补引导进度语义；`app/src/main/java/com/union/campus/ui/common/DiscardInputGuard.kt`、`app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:91-114`、`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginAcademicScreen.kt:243-325`、`app/src/main/java/com/union/campus/ui/prism/PrismProgressRail.kt:34-72`，见 O06、O10、C22。 |
| F29 登录成功返回来源页（1295dd9）     | 引导与补绑模式已分开，成功优先返回仍在栈中的来源页，取消普通返回。                  | works   | 无已核实的功能缺口；保留 `returnRoute` 的记录与消费，位置为 `app/src/main/java/com/union/campus/app/UnionApp.kt:206-250`、`:778-800`。                                                                                                                                                                                                                                                          |
| F30 绑定完成账号汇总与通知申请（c0d5a2c） | 已按实际账号数量汇总并脱敏，拒绝通知权限后仍可进入应用。                       | partial | 分开提醒偏好和实际可投递状态，拒绝后提供恢复动作，并复用凭证快照；`app/src/main/java/com/union/campus/ui/screens/onboarding/BindDoneScreen.kt:97-102`、`:149-194`，见 C18、C19。                                                                                                                                                                                                                              |


### 共享能力


| feature                        | 一句话现状                                                           | 状态      | 需要补的地方与位置                                                                                                                                                                                                                                                      |
| ------------------------------ | --------------------------------------------------------------- | ------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| F31 PrismRecordTable 公共明细与单选列表 | 已有独立金额列、整行朗读、集合位置和单选语义。                                         | partial | 抽出复用行和惰性列表接口，增长记录/大量选项使用稳定 key；`app/src/main/java/com/union/campus/ui/prism/PrismRecordTable.kt:48-89`、`app/src/main/java/com/union/campus/ui/prism/PrismComponents.kt:207-225`，见 C11。                                                                         |
| F32 课表拖拽翻周与邻周跟手预览              | 邻周预取、边界夹取、位移和周次共同提交均已实现。                                        | partial | 补周页失败终态与重试、按服务端周次校正当前周、满足 48dp 的课程入口和日期语义；新拖动取消旧吸附，松手弹簧遵守减少动效；`app/src/main/java/com/union/campus/ui/prism/PrismDragSnap.kt:46-95`、`app/src/main/java/com/union/campus/ui/screens/study/TimetableScreen.kt:299-307`、`:499-569`，见 C09、C10、A11—A14。              |
| F33 统一异步页面状态与刷新入口              | 已有 Loading/Ready/Empty/Failed 和独立 refreshing，学籍与通知已做到缓存先显、失败保留。 | partial | 刷新按钮补忙碌语义并转发 retryText；成绩与学习通刷新失败保留 Ready，考试正常空态补刷新，鉴权错误补登录动作；`app/src/main/java/com/union/campus/ui/prism/PrismRefreshButton.kt:27-48`、`app/src/main/java/com/union/campus/ui/common/ScreenScaffold.kt:119`、`:144`，见 C15、C23、C24、A24；各页采纳问题见 T02—T04、L12、L13。 |
| F34 学期抽屉与共享面板                  | 学期选择已复用公共单选明细，更新面板也复用同一面板基础设施。                                  | partial | 修正嵌套滚动收起方向及调用方退出挂载方式，补学期加载/失败/重试并纠正“跟随教务”说明；`app/src/main/java/com/union/campus/ui/screens/study/TimetableSettingsScreen.kt:65-80`、`:208-215`、`:232-244`、`app/src/main/java/com/union/campus/ui/prism/PrismSnapSheet.kt:106-155`，见 C01、C17、C26。                |
| F35 教务通知 NoticeBody 结构化排版      | 16sp/26sp 阅读字阶、列表悬挂缩进、引用、链接和行内强调已实现。                            | works   | 保持现有阅读角色，正文标题补 heading、列表标记与内容合成一条语义；`app/src/main/java/com/union/campus/ui/screens/study/NoticeBody.kt:45-145`、`app/src/main/java/com/union/campus/ui/theme/Type.kt`、`app/src/main/java/com/union/campus/ui/prism/PrismTokens.kt`，见 C14、C25。                  |
| F36 自动锁屏与身份验证                  | 已处理首读遮罩、超时、进程内锁定态，以及取消后重试或退出。                                   | partial | 保留业务导航/可保存状态，短窗口大字号下操作可滚动到达；`app/src/main/java/com/union/campus/ui/lock/LockGate.kt:239-252`、`:281-301`，见 C02、C03。                                                                                                                                             |
| F37 Prism 排版、控件和减少动效           | 已统一文字角色、按钮字阶、颜色配对及正文最大 2.0 倍缩放。                                 | partial | 完成开关行/滚轮自适应、标题与控件语义、遗漏动画接入和全局设置观察共享；`app/src/main/java/com/union/campus/ui/prism/PrismComponents.kt:153-157`、`:354-359`、`:641-698`，`app/src/main/java/com/union/campus/ui/prism/PrismMotion.kt:169-204`，见 C05、C06、C09、C12、C14、C20—C22。                         |


## 优先改进 Top 12

按结果错误或操作受阻的影响、恢复难度和共享覆盖面排序；表内均为 P1。未进入前十二的 P1 仍需安排，包括空闲教室查询取消、课表当前周校正、考试正常空态刷新、课程块 48dp 触达、作业行截止日期挤压、PrismToggleRow 与 NumberWheel 的大字号布局。工作量沿用核查估计：S 为局部修改，M 为需要协调状态、数据或多个调用点；预约守卫取完整应用级方案的 M。


| 组件                           | 位置（file:line）                                                                                                                                                                                                                          | 问题                                                   | 建议                                                            | 严重度 | 工作量    |
| ---------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------------- | ------------------------------------------------------------- | --- | ------ |
| 1. 更新下载取消（M01）               | `app/src/main/java/com/union/campus/ui/screens/me/AboutScreen.kt:173-214`；`app/src/main/java/com/union/campus/data/remote/update/AppUpdateInstaller.kt:56-85`                                                                          | 取消立即恢复可下载，旧阻塞请求和新任务竞争同一 `.apk.part`。                 | 增加 Cancelling，取消底层 Call，等待旧任务结束并隔离临时文件。                       | P1  | M      |
| 2. ShowerSessionScreen（L01）  | `app/src/main/java/com/union/campus/ui/screens/life/ShowerSessionScreens.kt:93-133`、`:204-215`；`app/src/main/java/com/union/campus/data/repo/ShowerRepository.kt:368-377`；`app/src/main/java/com/union/campus/app/UnionApp.kt:154-160` | 结束结果不明后仍锁在洗浴页，提示查看账单却没有可执行入口。                        | 增加“结束结果待确认”状态和锁定页内只读核对，确认结束后再清理会话。                            | P1  | M      |
| 3. 课表周页加载（A11）               | `app/src/main/java/com/union/campus/ui/screens/study/TimetableScreen.kt:184-202`、`:225-245`、`:549-595`                                                                                                                                 | 未缓存周的请求异常被 `getOrNull()` 吞掉，页面永久显示“课表加载中”，无法重试或重新登录。 | 按学期和周保存 Loading/Ready/Failed；失败显示原因、重试与登录动作，已缓存周页继续保留。        | P1  | M      |
| 4. 成绩学期/口径切换（A18）            | `app/src/main/java/com/union/campus/ui/screens/study/GradesScreen.kt:160-171`、`:187-219`、`:272-280`、`:323-329`                                                                                                                         | 快速切换学期或有效/原始口径不取消旧请求，慢响应覆盖当前选择，标题与列表错配。              | 以 `semesterDm/effective` 为请求键取消旧任务或使用 `flatMapLatest`，提交前校验键。 | P1  | M      |
| 5. LockGate 业务状态（C02）        | `app/src/main/java/com/union/campus/ui/lock/LockGate.kt:239-252`；`app/src/main/java/com/union/campus/app/UnionApp.kt:90`                                                                                                               | 锁定时业务子树离开组合，解锁重建导航树，原路由和表单状态丢失。                      | 在门控外保存业务子树状态或上移导航状态持有者，锁定时停止渲染业务内容。                           | P1  | M      |
| 6. 刷新失败清空已显示内容（A03、A17）      | `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:122-155`、`:196-211`；`app/src/main/java/com/union/campus/ui/screens/study/GradesScreen.kt:160-184`、`:222-247`                                                 | 已有数据时刷新失败会把 Ready 整页替换为 Failed，学过的成绩和读到的通知一起消失。      | 保留最近成功快照与更新时间，在 Ready 上叠加失败提示；只有无快照才整页失败。                     | P1  | S      |
| 7. 学习通无作业丢通知快照（A01）          | `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:126-135`、`:210-216`                                                                                                                                          | 无作业但有通知时进入 Empty 并传入空快照，通知、同步时间和课程数全部丢失。             | 成功即保留完整快照，由作业区和通知区分别判断空态。                                     | P1  | S      |
| 8. 电费异步读取（L06）               | `app/src/main/java/com/union/campus/ui/screens/life/ElectricScreens.kt:376-396`、`:501-521`、`:849-872`                                                                                                                                  | 旧房间或旧区间的慢响应可覆盖当前选择及 loading。                         | 用不可变查询键和页面作用域取消旧请求，仅提交匹配当前查询的完整结果。                            | P1  | M      |
| 9. 预约锁定与深链（C04）              | `app/src/main/java/com/union/campus/app/UnionApp.kt:130-161`、`:167-173`                                                                                                                                                                | 通知深链绕过预约锁定，离开全屏后倒计时及到期处理失去页面承载。                      | 应用级统一预约/会话守卫，锁定时暂存深链，解除后再消费。                                  | P1  | M      |
| 10. 洗浴启动/预约提交锁（L03、L04）      | `app/src/main/java/com/union/campus/ui/screens/life/ShowerScreens.kt:613-642`、`:699-729`、`:762-768`；`app/src/main/java/com/union/campus/ui/screens/life/ShowerDeviceScreens.kt:186-206`、`:302-306`                                     | 真正启动和初次预约提交未持有 busy，可发生重复或交叉写操作。                     | 确认回调同步置 busy，整段请求 finally 释放；仓储写操作加互斥。                        | P1  | S（各入口） |
| 11. 通知列表截断（A02）              | `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:671-718`                                                                                                                                                     | 标题统计全部未读通知，列表固定 `take(5)`，其余通知无法访问。                  | 渲染完整列表，或保留五条预览并提供带剩余数量的“查看全部”入口。                              | P1  | S      |
| 12. PrismSnapSheet 嵌套滚动（C01） | `app/src/main/java/com/union/campus/ui/prism/PrismSnapSheet.kt:132-155`                                                                                                                                                                | 列表到顶后下拖使用加法，面板反向变高，滚动消费与位移也不同步；成绩与课表设置共用该面板。         | 下拖减高度，按实际距离消费；拖动即时更新，松手统一吸附。                                  | P1  | M      |


## 按区域

下文的 T/L/M/O/S/A 编号按输入发现顺序编号，分别对应今天、生活、我的、引导、共享和学习/教务；C 编号是跨区域合并后的整改入口。区域中的共享索引只引用一次完整问题说明，不作为新增发现计数。

### 今天页

结论：今天页的课程、生活和待办展示已成形，但首屏缓存、待办一致性与稳定通知入口尚未形成可靠的日常使用闭环。

#### TodayScreen / TodayTodoSection：学习通与待办

- **T01 · 学习通通知入口不稳定（P1 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:433-447`、`:966-975`；`app/src/main/java/com/union/campus/data/repo/TodoRepository.kt:92-111`；目标通知区 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:669-722`。
  - 问题：只有开启作业提醒且存在未来截止的未交作业时才出现 `homework` 待办，未读通知本身没有首页入口或数量；关闭提醒也会移除入口。
  - 修法：提供单一常驻学习通入口，显示缓存中的未读数量和状态，复用 `onOpenHomework`；未绑定、加载和失败时仍保留入口，可合并作业摘要避免重复导航。
- **T04 · 待办加载、失败与真实空列表混同（P1 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:136`、`:230-232`、`:313-317`、`:958-964`；`app/src/main/java/com/union/campus/data/repo/TodoRepository.kt:31-36`、`:52-111`；`app/src/main/java/com/union/campus/data/repo/JwRepository.kt:354-355`。
  - 问题：初始空列表和 `getOrDefault(emptyList())` 把未加载、失败和确实没有待办都显示为“暂无待办”，失败还可能覆盖旧结果；评教实际发起网络请求，与“不主动打网络”注释不符。
  - 修法：返回待办项、加载状态及各来源错误，仅成功且为空时显示真空态；失败保留旧结果，部分成功明确标示不完整，并修正请求范围注释。
- **T05 · 刷新后待办与同屏数据不一致（P1 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:225-258`；`app/src/main/java/com/union/campus/data/repo/TodoRepository.kt:52-55`、`:74-111`。
  - 问题：先从缓存派生待办，再强刷电费却不重算；例如余额由 15 升到 35、阈值为 20 时，仍可能显示低电量待办；考试不强刷、学习通只读缓存，待办请求也未纳入刷新统计，仅绑定学习通时还可能提示“请先绑定账号”。
  - 修法：先刷新明确纳入范围的来源，再从同一批最新数据派生待办；考试与学习通分别声明刷新策略，把实际请求纳入 attempted/failed，按真实更新结果反馈。
- **T06 · 待办截止文案与缓存变化不更新（P1 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:285-300`、`:313-317`；`app/src/main/java/com/union/campus/data/repo/TodoRepository.kt:94-108`。
  - 问题：待办保存为已格式化静态列表，课程时钟不会重算它；Effect 未依赖日期、来源缓存或 `remindXxtHomework`，过期任务和旧剩余时间可持续显示。
  - 修法：保留 `deadlineAt` 等原始数据，按分钟或日期重算过滤与文案；仓库通过 Flow 发布缓存变化，补提醒开关订阅和前台恢复重读，不以每秒联网替代。

#### TodayScreen：首屏与来源状态

- **T02 · 有缓存仍被整页骨架阻塞（P1 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:143-192`、`:319-331`。
  - 问题：缓存只写入 timetable，`initialLoading` 仍等三个并发分支全部完成才解除；任何慢请求都让已就绪的课表不可见。
  - 修法：有效缓存立即开放展示，课表主区就绪即可呈现，电费和洗浴独立补齐；失败时保留内容并在对应区块标示更新失败。
- **T03 · 来源状态与数据新鲜度缺失（P1 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:135-140`、`:187-190`、`:379-384`、`:644-650`、`:847-874`。
  - 问题：nullable 数据无法区分未绑定、加载、失败；课表统一“未同步”，生活指标统一破折号，旧数据也没有更新时间或过期提示。
  - 修法：每个来源独立维护 Unbound/Loading/Ready/Failed、数据和 `updatedAt`；就地提供绑定/重试入口，缓存保留时展示最近成功时间和更新失败原因。
- **T07 · 跨周后仍使用上一周课程（P1 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:143-165`、`:285-300`；`app/src/main/java/com/union/campus/domain/Models.kt:44-50`。
  - 问题：课表仅首次和手动刷新加载，时钟跨到新周后仍按星期从旧 `days` 取课，没有校验数据周次是否覆盖当天。
  - 修法：按日期、学期和周次校验覆盖范围，跨周或恢复前台时重读对应缓存并刷新；覆盖无效时不继续计算 current/next，明确标示旧周数据。
- **T08 · 电费选房与数字归属不一致（P1 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:169-172`、`:233-236`、`:847-857`；对照 `app/src/main/java/com/union/campus/ui/screens/life/ElectricScreens.kt:385-387`。
  - 问题：今天页固定取第一间房，电费页优先恢复 `lastElectricRoom`，首页指标又不显示房间名；点击后可能看到另一间房的余额。
  - 修法：共享选房规则，优先有效的 `lastElectricRoom`，失效才回退；首页指标、低电量聚合和详情导航使用同一房间，并在摘要或读屏描述中带房间名。

#### NextClassHero / TodayCourseRow：布局与时间更新

- **T09 · Hero 固定高度不适配字体缩放（P2 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:485-489`、`:514-519`、`:524-579`、`:585-640`；字号上限 `app/src/main/java/com/union/campus/ui/theme/Theme.kt:41-45`。
  - 问题：有课态固定 150dp，课程名、时间和地点单行；2.0 倍字号下静态行高与间距估算已超过容器，关键内容和进度轨空间不足。
  - 修法：用 `heightIn(min = 150.dp)`，允许课程名/地点适度换行，大字号时拆开状态与倒计时；保留等宽数字，不用锁字号规避布局。
- **T10 · 课程行把核心文字挤给固定尾部（P2 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:754-793`。
  - 问题：课程名仅获剩余宽度，完整时段与状态优先占位；节次、地点、老师合成单行，长课程名和教室在窄屏大字号下被过度省略。
  - 修法：按宽度和 fontScale 重排，课程名独立一行，时间/状态下一行，地点至少可用两行；常规宽度保留紧凑呈现，可复用 PrismRow 多行能力。
- **T13 · 计时器无前后台约束且更新范围过大（P2 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:270-301`、`:348-350`、`:405-413`、`:724-739`。
  - 问题：LaunchedEffect 中循环在页面仍组合但应用后台时继续执行；课中每秒更新屏幕级 nowTick，触发页头、所有课程行和作息映射的重复计算，尚无掉帧实测结论。
  - 修法：在 `repeatOnLifecycle(RESUMED)` 运行时钟，设置使用生命周期感知收集；秒级进度限制在 Hero，其余按分钟/边界更新，作息解析按 cell/config 缓存。

#### TodayScreen.refresh：信息优先级与反馈

- **T12 · 待办被全部课程和生活指标推后（P2 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:378-447`、`:969-975`。
  - 问题：Hero 后先显示完整课程和生活速览，最后才显示待办，唯一学习通跳转也在最后区域；多课日期难以在首屏看到紧急任务。
  - 修法：Hero 后先放紧急待办摘要与稳定学习通入口，可限制预览条数并提供完整入口；全天课程和生活速览随后呈现。
- **T15 · 刷新结果触觉重复负责（P2 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:248-258`；`app/src/main/java/com/union/campus/ui/prism/PrismMessenger.kt:101-108`；宿主 `app/src/main/java/com/union/campus/app/UnionApp.kt:176`。
  - 问题：页面先直接触发 success/warning/error 触觉，再发送同 tone 消息，全局 SnackbarHost 又请求相同触觉；实际体感取决于系统合并行为。
  - 修法：消息结果触觉统一由 PrismSnackbarHost 负责，移除页面重复调用；无消息而需触觉的场景采用明确的一次反馈接口。

本区共享整改索引：**T11 → C16**（统一页头、刷新和提醒入口）；**T14 → C14**（分区标题和课程/待办集合语义）。

### 学习 / 教务

结论：学习/教务的共享状态、缓存和结构化排版基础已具备，最急需修复的是刷新失败丢失旧数据、课表未缓存周无法脱离加载、成绩请求乱序，以及课程块和大字号下的可达性。

#### HomeworkScreen：快照、通知与倒计时

- **A01 · 无作业时丢失通知快照（P1 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:126-135`、`:210-216`。
  - 问题：只在 `snapshot.items` 非空时进入 Ready；无作业但有通知时转为 Empty 并传入全新空快照，通知、课程数、同步时间一起丢失。
  - 修法：成功取得快照后始终保留完整 Ready，由作业区与通知区分别判断空态；仅在完全没有可展示结果且请求失败时进入整页 Failed。
- **A02 · 通知列表被截断（P1 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:671-718`（截断在 `:698`，统计在 `:677`）。
  - 问题：标题按全部未读数量统计，列表固定 `take(5)`，切换到“全部”仍受同一截断影响，其余通知无法访问。
  - 修法：逐条渲染全部可见通知，或保留五条预览并提供带剩余数量的“查看全部通知”入口。
- **A04 · 刷新后重建列表并丢失阅读位置（P2 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:126-132`、`:181-185`、`:210-217`、`:562-565`。
  - 问题：Crossfade 以包含完整快照的 phase 为目标，每次同步成功都会重建内容，可能把用户带回顶部并收起正在阅读的通知。
  - 修法：按阶段类型设置稳定 contentKey，把 LazyListState 与展开键提升到 Crossfade 之外。
- **A05 · 倒计时与截止分组不随时间更新（P1 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:270-273`、`:318-324`、`:367-384`、`:400`、`:513-529`、`:630`。
  - 问题：倒计时、紧急颜色和分组都在组合时读取当前时间，页面停留期间跨过截止边界也不刷新；ON\_RESUME 只触发一次 load。
  - 修法：加入仅在前台运行的分钟级时钟，Hero、分组和行共享同一个 `now`；倒计时用普通 Text，避免每分钟重播入场动画。
- **A06 · Hero 持续选择已过期作业（P2 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:270-273`、`:292-325`。
  - 问题：最近截止项包含已截止作业，`remain <= 6` 也接受负值，早年的未交作业会长期占据 Hero 并保持紧急底色。
  - 修法：优先从 `deadlineAt > now` 的未交作业中选择；过期项单独显示数量，无未来项时再展示最近过期信息。
- **A07 · 行尾完整日期挤压作业标题（P1 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:401-438`；布局基础 `app/src/main/java/com/union/campus/ui/prism/PrismComponents.kt:272-291`。
  - 问题：无宽度限制、`maxLines=1` 的完整年份时间与固定 44dp 徽标并排，窄屏和 2.0 字号下标题会被压到接近零宽。
  - 修法：紧凑行用短日期或把时间移到标题下方，展开后显示完整日期；达到宽度阈值改为上下布局并保留标题最低可读宽度。
- **A08 · 截止徽标大字号裁切（P2 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:482-492`、`:530-540`。
  - 问题：固定 `size(44.dp)`、单行的徽标在 2.0 字号下放不下“不足1分”“59分钟”，数字或单位会被裁掉。
  - 修法：改为 `sizeIn(minWidth = 44.dp, minHeight = 44.dp)` 由内容决定宽度，或数值与单位分成两行；这里不属于课表固定网格的例外。
- **A09 · 作业列表组内非惰性组合（P2 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:388-392`、`:630-665`。
  - 问题：每个截止分组只有一个 LazyColumn item，组内 `forEach` 一次组合全部作业；key 还拼入条数，条数变化会改变整组身份。
  - 修法：展平为稳定分组头加逐条 `items`，组 key 用固定 bucket id、行 key 用作业 `item.key`，数量只进展示标题。
- **A10 · 登录表单错误未关联字段（P2 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkLoginScreen.kt:98-104`、`:187-215`、`:225-232`；可用能力 `app/src/main/java/com/union/campus/ui/prism/PrismTextField.kt:29-30`、`:53-55`。
  - 问题：校验错误只追加一段表单文本，不传给对应字段，也没有 live region 或焦点定位，TalkBack 用户提交后仍停在按钮上。
  - 修法：字段级 `isError`/`supportingText` 区分账号、密码与服务端错误，提交失败定位首个错误字段，服务端错误用 polite live region。

#### TimetableScreen：周页状态与课程访问

- **A11 · 未缓存周请求失败后永久加载（P1 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/study/TimetableScreen.kt:184-202`、`:225-245`、`:549-552`、`:575-595`。
  - 问题：异常被 `runCatching(...).getOrNull()` 吞掉，页面只按 `pageData == null` 显示“课表加载中”，网络错误和会话失效都伪装成永不结束的加载。
  - 修法：按学期和周保存 Loading/Ready/Failed，失败显示原因与重试，鉴权错误提供登录动作；已缓存周页继续保留。
- **A12 · 当前周未按教务响应校正（P1 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/study/TimetableScreen.kt:216-244`、`:384-397`、`:469-476`、`:554-559`、`:736-738`。
  - 问题：`currentWeek` 只按本地开学日计算；服务端 `data.week` 与“返回本周”都不更新它，今天高亮可能落在旧估算周。
  - 修法：`week=0` 权威响应同步 `currentWeek`，开学日校正后重新计算，今天高亮再核对列的实际日期。
- **A15 · 页头与周切换不随内容滚动（P2 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/study/TimetableScreen.kt:438-477`、`:823-826`。
  - 问题：页头和周切换放在不滚动外层，只有网格内部滚动；副标题还显式换行，与“Tab 页头作为首个滚动内容”的约定不符。
  - 修法：页头与周切换纳入同一页面滚动内容，网格给出可测量高度并协调内部滚动，副标题按单行信息优先级组织。
- **A16 · 翻周与组合阶段执行同步磁盘/解密（P2 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/study/TimetableScreen.kt:169-176`、`:277-285`、`:527`。
  - 问题：`readCachedWeek`（文件读取与 JSON 解码）和 `jw.isBound()`（凭证读取与 Keystore 解密）分别从点击处理和组合分支同步调用。
  - 修法：在 IO 调度器预读缓存与绑定状态并存为可观察内存值，组合只读内存，按钮只切换周次并触发异步加载。

#### GradesScreen、考试与评教

- **A18 · 成绩学期/口径切换请求可能乱序覆盖（P1 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/study/GradesScreen.kt:160-171`、`:187-219`、`:272-280`、`:323-329`；作用域 `app/src/main/java/com/union/campus/ui/common/UiState.kt:16-18`。
  - 问题：每次切换都通过 `launchUi` 启动独立请求，作用域是全局 SupervisorJob，旧请求不取消也不校验响应键，慢响应会覆盖当前选择。
  - 修法：捕获 `semesterDm/effective` 请求键，页面持有可取消 Job 或使用 `flatMapLatest`，提交前再比较请求键；自动回退走同一入口。
- **A20 · 批量创建考试日程连续启动编辑器（P2 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/study/DetailScreens.kt:416-425`。
  - 问题：一次点击为每场考试连续调用 `startActivity(ACTION_INSERT)`，没有逐场确认，计数只证明启动过请求。
  - 修法：创建动作移到单场详情，或勾选后生成一个多事件导入文件；若保留逐场编辑，按返回结果排队并记录取消/完成。
- **A21 · 考试冲突只比较时间文本（P2 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/study/DetailScreens.kt:359-365`、`:441-447`。
  - 问题：只判断 `a.time == b.time`，重叠但文本不同的时段漏报，两个“时间待定”反而误报冲突。
  - 修法：解析日期与起止时间后做同日区间相交判断，跳过未知时段并明确说明无法自动核对。
- **A22 · 创建日程未传结构化时间与地点（P2 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/study/DetailScreens.kt:195-203`、`:228-237`、`:499-505`。
  - 问题：`ACTION_INSERT` 只传标题和描述，时间仅写在描述里，日历编辑器会把日程保存到默认日期。
  - 修法：可解析时传 `EXTRA_EVENT_BEGIN_TIME`、`EXTRA_EVENT_END_TIME` 与 `EVENT_LOCATION`；课程按选中周解析具体日期，无法解析时明确提示补填。

#### 学籍、通知正文与学期设置

- **A24 · 学籍与通知鉴权错误态缺登录动作（P2 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/study/AffairsScreens.kt:231-232`、`:274-279`、`:407-408`、`:471-476`；共享分支 `app/src/main/java/com/union/campus/ui/common/ScreenScaffold.kt:140-149`。
  - 问题：两页标记 `isAuth=true` 但只传 `emptyAction`，会话失效时没有一步登录，只剩重试，与成绩、选课页不一致。
  - 修法：两处 `PrismScreenStateContent` 补 `authAction`，复用现有 `onOpenCredentials`；空态与错误态动作分别保留。
- **A25 · 通知正文标题与列表缺读屏语义（P2 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/study/NoticeBody.kt:49-63`、`:75-95`。
  - 问题：结构化标题只改变字号字重，没有 `heading()`；列表标记与正文是分离节点，编号可能和内容分开朗读。
  - 修法：标题加 `heading()`，每个列表项合并为一条语义节点并保留链接操作；沿用 C14 的标题约定，视觉排版不变。

本区共享整改索引：**A03、A17 → C23**（刷新失败保留旧内容）；**A19、A23 → C24**（正常空态刷新入口）；**A13、A14 → C25**（课程触达与读屏上下文）；**A26、A27 → C26**（学期抽屉状态与文案）；**A28 → C01**（与生活章节的 PrismSnapSheet 记录同源）。

### 生活

结论：生活页功能覆盖较完整，最急需修复的是洗浴锁定流程的恢复与提交并发、电费查询对象一致性，以及空闲教室的查询取消和可访问操作。

#### ShowerSessionScreen / ShowerScreen / DeviceDetailScreen：写操作与恢复

- **L01 · 结束结果不明时恢复指引不可执行（P1 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/life/ShowerSessionScreens.kt:93-133`、`:204-215`；`app/src/main/java/com/union/campus/data/repo/ShowerRepository.kt:368-377`；`app/src/main/java/com/union/campus/app/UnionApp.kt:154-160`。
  - 问题：结束失败提示“请查看账单确认，勿重复操作”，弹窗却只有关闭，锁定页只剩再次结束；仓库保留 activeSession，应用又会把其他路由导回洗浴中页。
  - 修法：增加“结束结果待确认”状态，在锁定页提供只读状态核对或账单摘要；核实设备已停后才清会话并返回，避免让用户只能重复提交。
- **L03 · 启动确认提交未持有操作锁（P1 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/life/ShowerScreens.kt:613-642`、`:699-729`、`:762-768`。
  - 问题：reservationBusy 只覆盖启动前刷新，确认框打开后已释放；实际 startShower 请求没有置 busy，可再次启动或取消，仓库响应前的 activeSession 检查也无法防重。
  - 修法：确认提交时同步检查并置 busy，完整启动请求 finally 才释放；启动、取消和到期处理共享一个操作状态，仓库写操作互斥。
- **L04 · 初次预约提交没有防重状态（P1 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/life/ShowerDeviceScreens.kt:186-206`、`:302-306`。
  - 问题：空闲设备预约确认直接启动协程，既不设 reserving，也不改变按钮 loading；请求未返回时可再次确认提交，仓库同一 UUID 的并发预约也未拦截。
  - 修法：提交前同步检查并置 reserving，禁用重复打开确认，按钮显示 loading，finally 释放；与 L03 复用仓库写操作互斥机制，但分别修正两个入口的 UI 状态。
- **L05 · 恢复预约的启动依赖当前浏览区域（P1 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/life/ShowerScreens.kt:618-632`、`:758-771`；可复用实现 `app/src/main/java/com/union/campus/ui/screens/life/ShowerDeviceScreens.kt:150-171`。
  - 问题：拿到权威预约 latest 后仍要求当前 areaId 列表中存在该设备；预约属于其他区域或列表请求失败就报“当前未找到该设备”，锁定页又不能换区域。
  - 修法：用最新预约的 UUID、名称和区域构造启动目标，列表只用于浏览；确认文案也使用预约位置，两条启动入口采用同一规则。

#### ShowerLockedScaffold / LockedMetricCard：关键数字与宽度

- **L10 · 190dp 计时容器无法容纳部分大字号值（P1 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/life/ShowerLockedScaffold.kt:138-174`。
  - 问题：固定圆形容器配 40sp displayStyle，没有文本测量或布局分支；按随包字体和 2.0 倍线性缩放估算，“05:00”约 203dp、“100:00”约 247dp，超过容器宽度，尚未用设备截图验证。
  - 修法：按实际文本宽度决定最小尺寸；窄屏大字号时把环形进度与计时文字上下布局，保持字号缩放，并合并数值与“剩余时间/已用时长”语义。
- **L23 · 锁定页缺少正文限宽（P2 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/life/ShowerLockedScaffold.kt:56-68`、`:96-101`；共享约束 `app/src/main/java/com/union/campus/ui/common/PageWidth.kt`。
  - 问题：满屏滚动 Column 未应用 pageWidth，宽窗口下卡片和按钮扩展到两侧，与普通详情页 840dp 正文宽度不一致。
  - 修法：保留满屏外层，内部居中容器先应用 pageWidth，再使用原有 20dp 内边距。

#### ElectricScreen / UsageDetailScreen：查询对象与刷新

- **L06 · 旧响应覆盖新房间或新区间（P1 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/life/ElectricScreens.kt:376-396`、`:501-521`、`:849-872`。
  - 问题：读取通过全局 launchUi 启动，没有取消旧 Job 或匹配查询键；LaunchedEffect(range) 只启动任务就结束，快速切换后旧响应能覆盖数据与 loading。
  - 修法：改为页面作用域挂起读取，由 `LaunchedEffect(roomVerify, range, reloadTick)` 或 collectLatest 管理；捕获不可变查询键，返回时仅提交仍匹配的完整状态。
- **L07 · 当前房间未明确传给用量明细（P1 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/life/ElectricScreens.kt:384-387`、`:421-429`、`:652-659`、`:849-860`；`app/src/main/java/com/union/campus/data/repo/ElectricRepository.kt:302-306`。
  - 问题：保存房间失效后首页回落第一间却不回写设置，明细只读 lastElectricRoom；解绑清空设置后首页仍可显示剩余房间，明细却用空标识或旧房间查询。
  - 修法：导航显式传入当前 roomVerify，同时在选定默认/剩余房间时更新设置；明细验证标识属于现有绑定，空值提供选择或绑定入口。与 T08 共享选房规则，但此项需单独修复导航参数。
- **L13 · 已有电费内容在刷新时仍被骨架替换（P2 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/life/ElectricScreens.kt:376-378`、`:580-599`、`:614-629`。
  - 问题：phase 优先判断 loading，手动刷新仍卸载 Ready 子树；虽保留失败后的数值，刷新过程仍隐藏图表并丢失选择、展开和滚动范围。
  - 修法：仅在 `loading && balance == null` 时显示首屏骨架；已有内容保持 Ready，单独显示刷新进度，失败保留局部状态并标示 fetchedAt 或未更新。
- **L18 · 图表标题与指标切换器同排争宽（P2 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/life/ElectricScreens.kt:946-958`；首页可复用入口 `:703-708`。
  - 问题：标题与两个 MetricChip 都在无重排分支的 Row 中，大字号窄屏下尾部切换器被压缩或省略。
  - 修法：标题独立一行，下方复用具有空间不足重排能力的 PrismSegmented，或按测量移到下一行；保持完整标签和 48dp 目标。

#### ElectricBarChart：真实峰值

- **L17 · 全零区间显示虚假峰值（P2 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/life/ElectricBarChart.kt:89`、`:128-132`、`:204`；读屏真实值对照 `:302`。
  - 问题：maxValue 同时作为真实峰值和绘图分母，零值兜底 1.0 被用于标题，显示“峰值 1 度/1.00 元”，与数据表和读屏的 0 矛盾。
  - 修法：分别计算 actualMax 与仅用于除法的 scaleMax，标题始终用 actualMax，全零时仅分母回退为 1.0。

#### FreeClassroomsScreen：查询缓存与部分失败

- **L08 · 取消查询污染失败缓存和日期键（P1 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/life/FreeClassroomsScreen.kt:216-246`。
  - 问题：catch(Exception) 吞 CancellationException 并写 failures，执行及回填又读可变 dateIso；正常取消可被写到新日期，失败缓存随后让 pending 跳过未完成楼栋。
  - 修法：Effect 启动时捕获 queryDate，请求和成功/失败缓存都用该快照；通用 catch 前重新抛出 CancellationException，取消不落失败记录。
- **L14 · 部分失败在空态和汇总卡中丢失（P2 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/life/FreeClassroomsScreen.kt:406-412`、`:476-502`。
  - 问题：shownFailures 只传给 ClassroomList，筛选无匹配和全部空闲分支都不展示失败，查询不完整被呈现为确定结论。
  - 修法：将失败数量和失败楼栋重试入口置于结果区公共位置，覆盖列表、FilteredEmptyState 和 AllFreeCard；汇总说明成功查询的范围。

#### ClassroomRow / SectionCells / FilterPill：信息与操作可访问性

- **L09 · 节次条只有坐标手势，无法读屏操作（P1 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/life/ClassroomComponents.kt:305-331`、`:339-394`。
  - 问题：pointerInput 按横坐标分发点击，40dp 手势区低于 48dp；方块无状态文本或 onClick/customActions，读屏和键盘无法获取逐节空闲、占用、未知和个人冲突。
  - 修法：整条提供至少 48dp 的具名操作与状态摘要，打开逐节详情或提供 customActions；详情内每节使用至少 48dp 行目标，让非触屏方式获得相同信息和动作。
- **L11 · 节次多选只变颜色，不播报选中状态（P2 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/life/ClassroomFilters.kt:189-237`、`:298-323`。
  - 问题：selected 仅影响配色，所有项仍是 Role.Button，无 selected/toggleableState/stateDescription；节次标签只有数字。
  - 修法：节次使用 Checkbox 角色的 toggleable，名称为“第 N 节”；预设声明选中状态，打开筛选面板的按钮则声明“已筛选/未筛选”。
- **L24 · 节次小图形对比不足（P2 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/life/ClassroomComponents.kt:79-84`、`:403-435`；默认色值 `app/src/main/java/com/union/campus/ui/theme/Color.kt:25-33`、`:62-70`。
  - 问题：10dp 方块依赖细描边/填充；按默认 teal 与行底合成估算，占用块浅/深色约 1.81:1/2.23:1，浅色空闲描边约 2.44:1，低于关键非文本图形 3:1；此为静态计算。
  - 修法：保留现有状态色含义，为占用及未知增加可达 3:1 的轮廓或纹理，并与 L09 的逐节文本说明一起交付。

#### DeviceDetailScreen：状态更新与标签

- **L15 · 设备快照不随轮询更新（P2 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/life/ShowerDeviceScreens.kt:68-70`、`:95-107`、`:249-267`、`:291-339`。
  - 问题：详情和预约按钮一直依赖传入 device，十五秒轮询只更新本人 reservation；设备释放后详情仍可显示旧状态和禁用按钮，也没有手动刷新。
  - 修法：持有 UUID/区域，在 RESUMED 时更新设备状态并提供刷新；失败保留最近成功快照且标示更新时间。
- **L19 · “最近使用”实际显示剩余时间（P2 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/life/ShowerDeviceScreens.kt:298`；字段定义 `app/src/main/java/com/union/campus/domain/Models.kt:265`；赋值 `app/src/main/java/com/union/campus/data/repo/ShowerRepository.kt:674-679`。
  - 问题：remainingText 是预约或使用剩余时间，却标成历史“最近使用”，用户无法判断“03:45”的含义。
  - 修法：按状态改为“预约剩余时间”或“剩余时间”，空闲且无对应数据时隐藏；有真正历史字段后才显示最近使用。

#### LifeScreen / LifeServiceCard：来源状态与排版

- **L12 · 首屏等待、未绑定和请求失败混同（P2 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/life/LifeScreen.kt:63-95`、`:156-175`、`:185-194`。
  - 问题：首次 load(false) 的 RefreshOutcome 被丢弃，没有初次 loading 和各来源 error；已绑定但请求失败也提示“暂无信息/查看绑定状态”。
  - 修法：电费、洗浴独立区分加载、成功、未绑定和已绑定错误；等待用占位、失败用重试、未绑定才给绑定引导，刷新继续保留已有数据。
- **L20 · 服务卡绕过 Prism 字阶，数字单位同层级（P2 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/life/LifeServiceCard.kt:52-77`。
  - 问题：标题、位置、指标、说明和状态直接用 Material typography，数字和单位拼成同一 headlineLarge 字符串，调整 Prism token 不会同步。
  - 修法：分别映射 headlineStyle/subheadlineStyle/footnoteStyle，指标用 metricStyle；拆出较小单位并按基线对齐，继续使用告警背景的配对内容色。

本区共享整改索引：**L02 → C04**（预约导航守卫）；**L16 → C11**（增长消费记录惰性渲染）；**L21 → C16**（生活页副标题）；**L22 → C09**（PrismAnimatedText 减少动效）。

### 我的 / 设置

结论：帮助、更新说明和账号管理主路径已经具备，下一步应先保证下载取消与凭证结论正确，再修复设置的保存反馈、恢复状态和可读布局。

#### AboutScreen / AppUpdateInstaller：下载与面板反馈

- **M01 · 取消后立即重试竞争同一临时文件（P1 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/me/AboutScreen.kt:173-207`、`:209-214`；`app/src/main/java/com/union/campus/data/remote/update/AppUpdateInstaller.kt:56-85`。
  - 问题：Job.cancel 后立即清任务并回 Idle，阻塞 execute/read 未调用 Call.cancel，旧请求尚未结束时新请求会 delete/create 同一 `union-<version>.apk.part`。
  - 修法：增加 Cancelling，保留句柄，关联底层 Call.cancel 并 cancelAndJoin 后才开放重试；每个下载任务隔离临时文件与清理。
- **M06 · 下载失败提示落在模态窗口后方（P2 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/me/AboutScreen.kt:175-181`、`:197-205`、`:216-234`；Dialog `app/src/main/java/com/union/campus/ui/prism/PrismSnapSheet.kt:272`；底层消息宿主 `app/src/main/java/com/union/campus/app/UnionApp.kt:176`。
  - 问题：下载失败仅发全局 messenger.error，而更新 Dialog 继续显示；用户在面板内看不到可达的原因，只见按钮恢复。
  - 修法：把下载错误、安装权限和安装启动失败分别建模为面板内状态，在按钮附近提供原因与重试；必要时使用 Dialog 内消息宿主，保留发布信息。
- **M13 · 发布日期绕过统一时间格式（P2 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/me/AboutScreen.kt:483-486`；统一格式依据 `app/src/main/java/com/union/campus/core/TimeText.kt:14-27`。
  - 问题：直接取 publishedAt 前十位显示 yyyy-MM-dd，与统一 yyyy.MM.dd 口径不一致。
  - 修法：日期部分交给 TimeText.normalize，或解析时间戳后用 TimeText.date；保留缺失日期的兜底。

#### CredentialsCenterScreen / AccountHealthController：凭证与结论

- **M02 · 退出后仍显示旧体检结论（P1 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/me/CredentialScreens.kt:143-155`、`:215-264`、`:308-309`；`app/src/main/java/com/union/campus/ui/screens/me/AccountStatus.kt:64-71`、`:133-145`。
  - 问题：退出只 refreshCred，不重置 health.states；徽标对 Ok/Expired/Unavailable 忽略 bound=false，未完成检查也无凭证版本校验，可在退出后写回旧结论。
  - 修法：结果绑定凭证修订号，凭证变更时取消或废弃对应旧请求并重置状态；未绑定优先显示“未绑定”，结论区同步失效。
- **M07 · 长结论挤掉平台名称（P2 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/me/CredentialScreens.kt:398-450`。
  - 问题：平台名 weight(1f)，结论尾部无比例约束，长“网络或服务暂不可用”等文案优先占宽，大字号时平台名可被挤至极窄。
  - 修法：给平台名保留自然宽度，结论用剩余空间并换行；窄屏大字号改成平台在上、原因在下，并合并整条朗读语义。

#### RemindersCenterScreen / PrivacyScreen：保存反馈

- **M09 · 持久化完成前就提示保存成功（P2 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt:123`、`:295-310`、`:332-350`；`app/src/main/java/com/union/campus/ui/screens/me/PrivacyScreen.kt:254-257`。
  - 问题：set 仅启动异步写入，成功消息却在外层立即发送；写入失败时先成功再报错，恢复默认值也有相同模式。
  - 修法：把成功提示放进持久化成功之后；恢复默认值合并为一次 DataStore edit，保存期间防止重复提交。

#### HelpScreen：搜索状态恢复

- **M10 · 页面重建丢失搜索前展开快照（P2 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt:207-215`、`:241-250`。
  - 问题：query/expanded 可保存，expandedBeforeSearch 仅 remember；搜索期间重建后清除搜索，会把搜索结果展开集当成原浏览状态。
  - 修法：保存搜索前快照和搜索阶段，或用单一可保存 UI 状态统一管理查询、浏览展开集和搜索展开集。

本区共享整改索引：**M03 → C05**（开关行布局）；**M04 → C06**（数值滚轮）；**M05 → C19**（通知渠道投递）；**M08 → C20**（数值入口用途）；**M11 → C18**（凭证同步读取）；**M12 → C14**（主题/更新标题语义）；**M14 → C16**（我的页副标题）。

### 引导与登录

结论：跳过持久化、洗浴双模式和来源页返回已闭环，主要缺口集中在电费逐级选择恢复、验证码错误映射，以及首次通知设置的真实状态反馈。

#### BindElectricScreen：逐级读取、恢复和分区

- **O01 · 重新选择同一上级无法重试失败（P1 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:152-193`、`:260-295`、`:478-514`。
  - 问题：只有父级 ID 改变才递增请求版本，重选同一项只清 error 而不加载；园区首次失败没有重试入口，只有一个父级时也无法借切换恢复。
  - 修法：各级提供独立重试和请求版本，重试当前父级也要发起；园区同样可重试，仅父级确实变化时清下级，未恢复时不要静默清错。
- **O05 · 各级加载、空和前置选择状态混同（P2 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:125-163`、`:165-194`、`:478-514`。
  - 问题：boundLoading 在园区请求前就结束，加载中显示“暂无可选园区”；其他层级没有独立状态，提示看列表是否空而非父级是否选择。
  - 修法：每级独立 Loading/Ready/Empty/Failed，按父级选择表达前置条件；成功空列表才说暂无选项，失败保留相应重试。
- **O06 · 重建后丢失四级房间路径（P2 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:91-114`。
  - 问题：学号可保存，zone/build/floor/room 只 remember，重建后用户必须重选整个路径。
  - 修法：用 Saver 或 SavedStateHandle 保存各级 ID/名称，恢复时按父子顺序重取并校验；不保存完整远端列表或请求中状态。
- **O14 · 表单分区绕过共享标题和间距（P2 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:416`、`:477`；对照 `app/src/main/java/com/union/campus/ui/screens/onboarding/BindDoneScreen.kt:145`、`:170` 和 `app/src/main/java/com/union/campus/ui/theme/Type.kt:58-61`。
  - 问题：两处手写 Material titleMedium，第二处另加 top=8dp，偏离 Prism 分组标题 17/22 w600 和统一的标题间距节奏。
  - 修法：将账号区、房间区分别组织为 PrismSection，移除手工标题 padding，统一采用 SectionHeader/headlineStyle。

#### LoginAcademicScreen / JwClient：验证码恢复

- **O02 · 验证码错误被误报为账号密码错误（P1 / M）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginAcademicScreen.kt:155-165`；`app/src/main/java/com/union/campus/data/remote/jw/JwClient.kt:184-188`；统一错误文案依据 `app/src/main/java/com/union/campus/core/AppError.kt:13-14`。
  - 问题：CAS 服务端错误统一转 BadCredentials，页面却只对 Validation 验证码原因清空/刷新；验证码错时旧图和答案保留，用户被引导修改正确密码。
  - 修法：在服务端错误解析处分开验证码与账号密码错误，给页面明确类型；显示固定可读提示，清旧答案并刷新图片，原始服务端细节只进日志。
- **O03 · 验证码失败文案挤掉刷新按钮（P1 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginAcademicScreen.kt:275-304`。
  - 问题：Crossfade 状态和刷新按钮都是 Row 的非 weight 子项，长状态文字先占宽，大字号失败时恢复动作没有预留空间。
  - 修法：窄屏大字号纵向排列，刷新按钮用完整宽度；横排时状态 weight(1f)，为按钮保留完整文字与至少 48dp 目标。

#### LoginAcademicScreen / LoginShowerScreen：错误生命周期

- **O10 · 编辑字段后旧校验错误不消失（P2 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginAcademicScreen.kt:243-245`、`:305-307`、`:323-325`；`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginShowerScreen.kt:223`、`:256`、`:275`；已有做法对照 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkLoginScreen.kt:189`、`:198`。
  - 问题：密码/验证码 onValueChange 仅赋值，不清理本字段旧错误，输入已修正仍显示“请输入密码”等提示，必须再提交才消失。
  - 修法：区分字段校验与请求错误，编辑时清理对应字段的旧校验原因并重算 isError；不依赖下一次提交才刷新反馈。

#### WelcomeScreen：首次操作的大字号布局

- **O13 · 四列标签与固定按钮高度裁切文字（P2 / S）**
  - 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/WelcomeScreen.kt:70-90`、`:104-112`；缩放依据 `app/src/main/java/com/union/campus/ui/theme/Theme.kt:41-44`。
  - 问题：四平台固定等宽单行，320dp 窗口每格文字区约 50dp；“暂不绑定”固定 48dp 高度不能随大字号增高。
  - 修法：按可用宽度和测量结果选择两列/四列或换行；按钮使用 `heightIn(min = 48.dp)`，保留既定 buttonLabelStyle，让内容决定实际高度。

本区共享整改索引：**O04 → C19**（首次通知偏好与权限）；**O07 → C17**（绑定选择器退出挂载）；**O08 → C11**（选项列表惰性渲染）；**O09 → C18**（组合期凭证读取）；**O11 → C21**（错误语义）；**O12 → C22**（步骤进度语义）；**O15 → C09**（文字状态减少动效）。

## 共享组件与设计系统

结论：共享层应先修复抽屉、锁定状态和数值控件的正确性，再统一语义、动效及长列表实现，以一次改动覆盖多个区域。本节收口共同组件或共同机制的问题，列出全部已核查位置及其原始发现编号；各区域以索引引用，不重复计算。相同组件中的不同问题仍分别保留，例如 SnapSheet 的滚动方向与退出挂载、滚轮的视觉居中与减少动效。

### C01 · PrismSnapSheet：嵌套滚动下拖方向与消费量（S01，P1 / M）

- **所有位置**：`app/src/main/java/com/union/campus/ui/prism/PrismSnapSheet.kt:132-155`，尤其 `:145-151`；影响已接入的房间、洗浴位置、学期和更新说明面板。
- **问题**：列表到顶后正向 available.y 被加到面板高度，下拖反而扩大；1000px 窗口、0.75 高度下剩余下拖 60px 会变成 0.81，应为 0.69。每个增量又启动弹簧，消费量与实际即时位移不一致。
- **修法**：下拖减高度，按当前到最小高度的可收缩距离计算实际消费；拖动即时累加，松手/fling 再吸附到档位，上拖同样避免每个增量重启动画。

### C02 · LockGate：锁定导致业务导航状态丢失（S02，P1 / M）

- **所有位置**：`app/src/main/java/com/union/campus/ui/lock/LockGate.kt:239-252`；宿主 `app/src/main/java/com/union/campus/MainActivity.kt:81`；导航创建点 `app/src/main/java/com/union/campus/app/UnionApp.kt:90`。
- **问题**：locked 分支渲染 LockedScreen 后直接 return，整个 UnionApp 离开组合；缺少持有该条件子树状态的 SaveableStateHolder，解锁后导航树和页面可保存输入重建。
- **修法**：在门控分支外持有 SaveableStateHolder，以固定 key 包住业务子树，或将导航状态持有者上移；锁定期间继续停止渲染业务内容，解锁恢复原路由及可保存状态。

### C03 · LockedScreen：短窗口下恢复操作不可滚动到达（S07，P2 / S）

- **所有位置**：`app/src/main/java/com/union/campus/ui/lock/LockGate.kt:281-301`。
- **问题**：居中 Box 内的 NullStatus 包含图标、标题、长验证错误、两个操作和内边距，却没有滚动容器；小高度大字号时末尾验证/退出入口无法完整露出。
- **修法**：使用可滚动容器，短内容仍居中，内容超过可用高度时从顶部排布；保留系统栏避让，验证与退出均可滚动并聚焦到达。

### C04 · UnionApp：预约与会话的统一导航守卫（L02 + S03，P1 / M）

- **所有位置**：`app/src/main/java/com/union/campus/app/UnionApp.kt:130-161`、`:167-173`；页内返回拦截 `app/src/main/java/com/union/campus/ui/screens/life/ShowerReservationScreen.kt:60`。
- **问题**：深链先清 pendingDeepLink 再 navigate，不检查 reservation；应用级回收只覆盖 activeSession，预约仅拦 Tab 和页内返回。通知等入口可以离开预约全屏页，页面卸载后倒计时及到期处理不再由该页面执行。
- **修法**：先判断预约/会话锁定，再消费链接；锁定时保留待处理深链并统一导航到对应锁定页，解除后消费。Effect 依赖纳入 reservation 和 activeSession，覆盖通知、恢复和普通导航入口；此处合并采用完整应用级方案 M，局部条件修补原估计为 S。

### C05 · PrismToggleRow：数值动作与开关挤占标题（M03 + S04，P1 / M）

- **所有位置**：`app/src/main/java/com/union/campus/ui/prism/PrismComponents.kt:641-698`；数值胶囊定义 `app/src/main/java/com/union/campus/ui/prism/PrismControls.kt:165-218`；调用 `app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt:194-218`、`:244-265`，`app/src/main/java/com/union/campus/ui/screens/me/PrivacyScreen.kt:179-203`。
- **问题**：只有标题列 weight，图标、inlineAction、52dp 开关和 12dp 间距优先测量；胶囊随字号增宽，320dp 窗口、2.0 倍字号下标题可能被压到极窄，maxLines=2 也无法补救。
- **修法**：按可用宽度与文本测量切换布局；空间不足时标题说明独立一行，数值动作放下方并保留开关清晰归属。给标题可读空间，各操作至少 48dp，避免仅增加省略行数。

### C06 · PrismNumberWheelSheet / NumberWheel：实测视口与保存值一致（M04 + S05，P1 / M）

- **所有位置**：`app/src/main/java/com/union/campus/ui/prism/PrismWheelPicker.kt:75-133`、`:150-161`、`:185-188`、`:235-276`。
- **问题**：Half 面板外部标题说明不可滚动，滚轮在 weight 剩余空间被压缩，却仍按五行 44dp、220dp 视口和固定 88dp leadingPad 计算。高亮带按实测高度居中，数值中心仍按期望高度 110dp；166dp 视口下差约 27dp，可能出现所见值与保存值不同。
- **修法**：用实测 `viewportHeight` 计算 `(viewportHeight - itemHeight) / 2`，字号放大时提供足够行高；按窗口/字号选择更高初始档位或减少可见行数，极短窗口使外围内容滚动，当前值和保存按钮始终可达。

### C07 · UnionScreenScaffold / UnionApp：系统栏 inset 重复计入（S06，P2 / S）

- **所有位置**：`app/src/main/java/com/union/campus/ui/common/ScreenScaffold.kt:52-59`、`:84-87`；`app/src/main/java/com/union/campus/app/UnionApp.kt:183-189`。
- **问题**：外层 padding 作用到 NavHost 后未 consumeWindowInsets；内层 Scaffold 的零 contentWindowInsets 不改变 TopAppBar 默认 inset，普通详情页又计入一份状态栏空间。
- **修法**：在 NavHost padding 后消费该 inset，或明确让内层 TopAppBar 使用零 inset；统一责任层，核对 Tab 与详情页顶部对齐。

### C08 · UnionApp / LifeWidget：today 深链未映射（S08，P2 / S）

- **所有位置**：`app/src/main/java/com/union/campus/app/UnionApp.kt:139-150`；定义 `app/src/main/java/com/union/campus/widget/WidgetCommon.kt:88`；发送点 `app/src/main/java/com/union/campus/widget/LifeWidget.kt:87`。
- **问题**：映射只有 electric/homework/timetable/exams/evaluation，生活小组件洗浴卡发出的 today 被清空后忽略，应用可能仍停留在原页面。
- **修法**：增加 today → Screen.Today，Tab 目标走 navigateToTab 以去重和恢复状态；遵循 C04 的锁定延迟消费规则。

### C09 · PrismAnimatedText、进度轨与吸附：统一减少动效（L22 + O15 + S09，P2 / M）

- **所有位置**：`app/src/main/java/com/union/campus/ui/prism/PrismAnimatedText.kt:29-34`；`app/src/main/java/com/union/campus/ui/prism/PrismProgressRail.kt:43-46`、`:82-85`；`app/src/main/java/com/union/campus/ui/prism/PrismWheelPicker.kt:225-230`；`app/src/main/java/com/union/campus/ui/screens/study/TimetableScreen.kt:299-307`。引导调用点：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginShowerScreen.kt:202`、`app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:445`、`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginAcademicScreen.kt:294`；生活中指标、费用和教室计数复用同一 AnimatedText。策略依据：`app/src/main/java/com/union/campus/ui/prism/PrismMotion.kt:72-84`。
- **问题**：这些路径直接使用动画规格而未读取 rememberPrismMotion；仅将 transition\_animation\_scale 设为 0 时，共享契约已经禁用动效，但文字滑入、进度轨或松手吸附仍按常规规格运行。
- **修法**：统一读取 motion.enabled 和 motion.spec/tween/springSmooth；无动效时文字直接渲染或使用 None 且取消尺寸转场，运行中的 Animatable 停止并 snapTo 目标。原两处 AnimatedText 局部估计为 S；加入其余已核查动画路径后合并为 M。

### C10 · followDrag / followDragFloat：新手势中断旧吸附（S10，P2 / M）

- **所有位置**：`app/src/main/java/com/union/campus/ui/prism/PrismDragSnap.kt:46-55`、`:81-95`；具体写位移点 `app/src/main/java/com/union/campus/ui/screens/study/TimetableScreen.kt:299-307`。
- **问题**：松手任务通过独立 scope.launch 执行且不保留 Job，新拖动不取消旧动画；旧任务可覆盖手指位移，甚至继续提交换周。
- **修法**：保留吸附 Job，新拖动开始取消并等待旧任务结束，Animatable 同时停止；区分 dragging/settling，已取消任务不得再提交或执行收尾写入。

### C11 · PrismRecordTable：长记录和选项列表惰性渲染（L16 + O08 + S11，P2 / M）

- **所有位置**：公共 `app/src/main/java/com/union/campus/ui/prism/PrismRecordTable.kt:48-89`、`app/src/main/java/com/union/campus/ui/prism/PrismComponents.kt:207-225`；分页消费记录 `app/src/main/java/com/union/campus/ui/screens/life/ElectricScreens.kt:247-251`、`:272-304`；绑定选项 `app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:358-378`。
- **问题**：forEachIndexed 和自定义 Layout 组合/测量全部行，entry.key 未作为 Compose 列表 key；消费记录不断追加仍放在 verticalScroll 中并对整表 animateContentSize，选项也先全量 map。确定的是开销随全部数据增长，未实测卡顿。
- **修法**：抽 PrismRecordRow 和 LazyListScope 接口，增长记录用单个 LazyColumn 承载统计、行和尾项，以订单号等稳定 key 标识，移除整表高度动画；绑定选择用 `items(options, key = { it.id })`，保留集合、单选和首尾圆角，不外套 verticalScroll。短小静态列表可保留原实现。

### C12 · rememberPrismMotion：系统设置观察在根部共享（S12，P2 / M）

- **所有位置**：`app/src/main/java/com/union/campus/ui/prism/PrismMotion.kt:169-204`；重复调用示例 `app/src/main/java/com/union/campus/ui/prism/PrismComponents.kt:102`（PrismCard）、`:857`（按钮），`app/src/main/java/com/union/campus/ui/prism/PrismPress.kt:159`，`app/src/main/java/com/union/campus/ui/prism/PrismSkeleton.kt:40`。
- **问题**：每个调用单独读取两个系统设置并注册两个 URI 观察，一个可点击卡片的卡体和按压还会各订阅一次；额外读取/注册随同屏组件数增长，未测帧率。
- **修法**：在 UnionTheme 或应用根部只观察一次，通过 CompositionLocal 下发 PrismMotionConfig；控件和 indication 读同一配置，继续即时响应设置变化。

### C13 · PrismSkeleton：动画进度改为绘制阶段读取（S13，P2 / M）

- **所有位置**：`app/src/main/java/com/union/campus/ui/prism/PrismSkeleton.kt:40-63`、`:93-115`。
- **问题**：每个块各建 InfiniteTransition，在组合期读 shimmerState.value 并每帧新建 Brush；默认骨架列表七块都进入逐帧重组和分配路径。
- **修法**：列表共享 shimmer 进度，drawWithCache 缓存静态绘制资源，绘制期读取进度；独立骨架同样延迟读取，并保留关闭动效后的静态退化。验收关注重组范围，不直接声称修复掉帧。

### C14 · CardHeader / SectionHeader / 自定义分区：标题与集合语义（T14 + M12 + S14，P2 / S）

- **所有位置**：共享标题 `app/src/main/java/com/union/campus/ui/prism/PrismComponents.kt:153-157`、`:354-359`；今天分组 `app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:685-711`、`:806-821`、`:951-985`；帮助主题 `app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt:327-354`；更新小节 `app/src/main/java/com/union/campus/ui/screens/me/AboutScreen.kt:511-515`；教务通知正文 `app/src/main/java/com/union/campus/ui/screens/study/NoticeBody.kt:49-63`、`:75-95`。已正确实现的参照为 `app/src/main/java/com/union/campus/ui/prism/PrismPageHeader.kt:39`。
- **问题**：视觉标题未标 heading，无法按标题跳分区；今天课程和待办内部 Column/forEach 还缺 collectionInfo/collectionItemInfo。共享 heading 修复能覆盖 PrismSection 调用方，今天自定义标题及更新小节仍需直接接入。
- **修法**：标题 Text 标记 heading，不把右侧动作合进标题节点；今天逻辑列表另外补集合数量和行位置，继续保留整行点击合并语义，不把整个分组强行合成一个长节点。教务通知正文的标题与列表同属此约定（A25）：标题补 `heading()`，每个列表项标记合并为一条语义节点并保留链接操作。

### C15 · PrismRefreshButton / StateContent：刷新状态与重试标签（S15，P2 / S）

- **所有位置**：`app/src/main/java/com/union/campus/ui/prism/PrismRefreshButton.kt:27-48`；已核查 feature 的参数转发缺口为 `app/src/main/java/com/union/campus/ui/common/ScreenScaffold.kt:119`、`:144`。
- **问题**：refreshing 只改变旋转和 enabled，读屏只知按钮禁用，不知正在刷新；关闭动画时也只见静态灰图标。feature 核查还指出 StateContent 接受 retryText 却未传给 PrismErrorState，此处作为同一共享状态接口补齐项保留，不另增原始发现数。
- **修法**：组件内统一添加“正在刷新” stateDescription 和不确定进度语义，完成后恢复；转发 retryText，使调用方指定的重试动作标签真正显示。

### C16 · Tab 页头：统一标题、副标题和可操作刷新（T11 + L21 + M14 + S16，P2 / S）

- **所有位置**：今天 `app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:121`、`:347-356`、`:454-480`；生活 `app/src/main/java/com/union/campus/ui/screens/life/LifeScreen.kt:139-148`；我的 `app/src/main/java/com/union/campus/ui/screens/me/MeScreens.kt:119-128`；契约 `app/src/main/java/com/union/campus/ui/prism/PrismPageHeader.kt:22-54`。
- **问题**：今天自定义居中 Material titleLarge，缺右侧刷新和提醒入口，传入的 onOpenReminders 未使用，只能下拉刷新；生活和我的虽用共享页头却没传 subtitle，均偏离“大标题 + 一行说明 + 右侧图标动作”的既定结构。
- **修法**：今天首个 LazyColumn item 改 PrismPageHeader，标题“今天”，副标题日期星期，actions 接 48dp PrismRefreshButton 和提醒图标及明确描述；生活补“电费余额与洗浴状态”、我的补“管理平台账号与应用设置”等稳定短说明。继续滚动页头，不增加折叠顶栏。

### C17 · PrismSnapSheet 调用方：退出前保持组合（O07 + S17，P2 / M）

- **所有位置**：共享退场 `app/src/main/java/com/union/campus/ui/prism/PrismSnapSheet.kt:106-124`；更新面板 `app/src/main/java/com/union/campus/ui/screens/me/AboutScreen.kt:216-235`；绑定选择器 `app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:326-350`、`:374-381`。
- **问题**：两个调用方在 nullable 条件内传 visible=true，关闭就清数据并卸载组件；visible=false 的共享退出路径无法执行，选择后直接消失。
- **修法**：稳定保留组件调用位置，以独立 visible 控制显示；退出期间保留最后内容，选中先捕获对象，onHidden 后再清数据。绑定单点原估计 S，公共回调和两处接入按 M 安排。

### C18 · 凭证快照：移除组合主线程同步 IO（M11 + O09，P2 / M）

- **所有位置**：`app/src/main/java/com/union/campus/ui/screens/me/MeScreens.kt:63-76`；`app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:418-430`；`app/src/main/java/com/union/campus/ui/screens/onboarding/BindDoneScreen.kt:102`、`:149-159`；实际读取 `app/src/main/java/com/union/campus/data/store/CredentialStore.kt:63-81`；已有 IO 处理可参考 `app/src/main/java/com/union/campus/ui/screens/me/AccountHealth.kt`。
- **问题**：remember(revision) 和组合内 isBound/studentNo/maskedStudentNo 等触发文件读取、Keystore、AES-GCM 解密、JSON 解析；恢复页面或修改学号会把重复磁盘和解密工作带入 UI 响应路径。
- **修法**：在 IO 调度器读取一次，由 ViewModel/仓库 StateFlow 或 produceState 提供内存快照，恢复时保留旧快照避免短暂误报未绑定；脱敏用当前快照字段的纯函数，避免为展示再加载凭证。

### C19 · UnionNotifications：区分提醒偏好与实际投递（M05 + O04，P1 / M）

- **所有位置**：提醒页 `app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt:82-107`、`:138-162`；首次完成页 `app/src/main/java/com/union/campus/ui/screens/onboarding/BindDoneScreen.kt:97-100`、`:170-194`；权限判断 `app/src/main/java/com/union/campus/work/UnionNotifications.kt:49-58`；一次性申请 `:104-123`。
- **问题**：两处是同一通知能力的不同缺口：canPost 只查应用总权限和 POST\_NOTIFICATIONS，漏掉 union\_reminders 的 IMPORTANCE\_NONE；完成页开关只表示 remindOn，拒绝后仍可显示开启，再次主动操作却被一次性申请直接拒绝，Android 13 以下系统关闭也无恢复提示。
- **修法**：共享投递状态纳入渠道 importance，区分应用权限关闭、运行时未授权和渠道关闭；ON\_RESUME 重读。完成页同时呈现偏好与权限，自动申请继续一次性，主动恢复提供明确申请/系统设置；渠道关闭用 ACTION\_CHANNEL\_NOTIFICATION\_SETTINGS，仍允许直接进入应用。

### C20 · PrismValueChip：独立数值按钮缺用途（M08，P2 / S）

- **所有位置**：`app/src/main/java/com/union/campus/ui/prism/PrismControls.kt:165-190`、`:206-218`；调用 `app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt:194-218`、`:244-265`，`app/src/main/java/com/union/campus/ui/screens/me/PrivacyScreen.kt:179-203`。
- **问题**：独立聚焦时只有“10 分钟，修改”等数值和泛化动作名，不能判断是在修改课前提醒、低电量阈值还是自动锁定。
- **修法**：组件增加用途参数或调用方提供语义，分别声明用途 contentDescription、当前值 stateDescription 和具体 onClickLabel，例如“修改课前提醒时间”。

### C21 · PrismTextField：分离辅助说明与真实错误（O11，P2 / S）

- **所有位置**：`app/src/main/java/com/union/campus/ui/prism/PrismTextField.kt:52-67`；短信字段 `app/src/main/java/com/union/campus/ui/screens/onboarding/LoginShowerScreen.kt:254-272`。
- **问题**：isError 时把 supportingText 原样设置为 semantics.error，短信字段的 supportingText 却始终描述发送状态；空码错误被播报成“验证码已发送至当前手机号”。
- **修法**：分离 errorText 与 supportingText，校验失败展示并播报真实修正原因，正常状态才显示发送说明；与 O10 的错误清理同时保持一致。

### C22 · PrismProgressRail：步骤进度仅由颜色表达（O12，P2 / S）

- **所有位置**：`app/src/main/java/com/union/campus/ui/prism/PrismProgressRail.kt:34-72`。
- **问题**：控件只画彩段和所有步骤标签，缺 progressBarRangeInfo、当前步 stateDescription，读屏无法判断进行到第几步。
- **修法**：合并为一个进度语义节点，提供范围与“第 N 步，共 M 步，当前为……”；内部装饰和重复标签排除朗读，动画策略另外遵循 C09。

### C23 · 刷新失败必须保留已显示内容（A03 + A17，P1 / S）

- **所有位置**：`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:122-155`、`:196-211`；`app/src/main/java/com/union/campus/ui/screens/study/GradesScreen.kt:160-184`、`:222-247`。
- **问题**：两者在已有 Ready 数据时，只要刷新或恢复前台的请求抛错就把整页替换为 Failed；学籍、通知和电费已经做到失败保留旧内容，这两页仍会因一次断网清空已读作业、通知和成绩。
- **修法**：保存最近一次成功快照与更新时间，失败时在 Ready 上叠加提示横幅和必要的重新登录动作，只有无快照的首次加载才进入整页 Failed；把这条状态契约放进共享异步状态层，避免每页各写一份。

### C24 · 正常空态也要有刷新入口（A19 + A23，P1 / S）

- **所有位置**：`app/src/main/java/com/union/campus/ui/screens/study/DetailScreens.kt:340-348`、`:368-379`；`app/src/main/java/com/union/campus/ui/screens/study/EvaluationScreen.kt:103-127`、`:243-265`、`:272-309`。
- **问题**：考试刷新按钮只在 `exams.isNotEmpty()` 时出现，评教只有错误分支能重新加载；缓存里的空列表在页内无法更新。
- **修法**：顶栏常驻 `PrismRefreshButton`，空态也暴露现有 `onRetry`/`refreshCourses`；加载期间禁用重复触发，刷新失败保留已有列表，忙碌语义沿用 C15。

### C25 · 课程网格的触控目标与读屏上下文（A13 + A14，P1 / M）

- **所有位置**：`app/src/main/java/com/union/campus/ui/screens/study/TimetableScreen.kt:697-698`、`:767-794`、`:909-915`、`:943-973`。
- **问题**：360dp 窗口下七列每列约 41dp、最小节高 42dp，无法提供独立的 48×48dp 课程入口；自定义语义只有课名、节次、地点和时段，缺星期、日期与教师，跨日同名课程无法区分。
- **修法**：提供逐日或议程入口，或让网格横向滚动并设列最小宽度（不要只叠加热区）；描述补 `dayName(day)`、该周具体日期、非空教师与按钮角色，保留“查看课程”动作。与 C14 的标题/集合语义同属一次无障碍收口。

### C26 · 学期抽屉的加载状态与“跟随教务”说明（A26 + A27，P2 / S）

- **所有位置**：`app/src/main/java/com/union/campus/ui/screens/study/TimetableSettingsScreen.kt:65-80`、`:69-71`、`:109-121`、`:208-215`；抽屉 `app/src/main/java/com/union/campus/ui/prism/PrismSnapSheet.kt:145-151`。
- **问题**：学期加载异常被转换成空列表，没有加载/失败/重试，加载期间还可能暂时显示登录引导；“跟随教务”复用 `activeSemesterLabel`，固定历史学期时显示的是已固定学期而不是教务当前学期。
- **修法**：单独维护学期列表加载状态，失败可重试并保留旧列表，绑定状态与列表结果一起提交；另算 `currentSemesterLabel` 只用于“跟随教务”选项；C01 下拖方向修复后同时回归成绩与课表设置两处调用。

### 原始发现覆盖与合并索引

以下仅用于核对覆盖，不再新增整改项：T01—T15 共 15 条，A01—A28 共 28 条，L01—L24 共 24 条，M01—M14 共 14 条，O01—O15 共 15 条，S01—S17 共 17 条，合计 113 条。区域中独立列出的 67 个条目与本节 26 个共享整改条目，共构成 93 个整改条目；这是编辑合并后的条目数，不用于替代原始严重度统计，也不意味着每个合并组都是一个独立根因。


| 来源         | 在区域章节完整列出                                   | 在共享章节合并收口                                                                                                                                                                 |
| ---------- | ------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 今天 15 条    | T01—T10、T12、T13、T15                         | T11 → C16；T14 → C14                                                                                                                                                       |
| 学习/教务 28 条 | A01、A02、A04—A12、A15、A16、A18、A20—A22、A24、A25 | A03 + A17 → C23；A13 + A14 → C25；A19 + A23 → C24；A26 + A27 → C26；A28 → C01                                                                                                 |
| 生活 24 条    | L01、L03—L15、L17—L20、L23、L24                 | L02 → C04；L16 → C11；L21 → C16；L22 → C09                                                                                                                                   |
| 我的/设置 14 条 | M01、M02、M06、M07、M09、M10、M13                 | M03 → C05；M04 → C06；M05 → C19；M08 → C20；M11 → C18；M12 → C14；M14 → C16                                                                                                     |
| 引导/登录 15 条 | O01—O03、O05、O06、O10、O13、O14                 | O04 → C19；O07 → C17；O08 → C11；O09 → C18；O11 → C21；O12 → C22；O15 → C09                                                                                                     |
| 共享 17 条    | 全部在本节                                       | S01 → C01；S02 → C02；S03 → C04；S04 → C05；S05 → C06；S06 → C07；S07 → C03；S08 → C08；S09 → C09；S10 → C10；S11 → C11；S12 → C12；S13 → C13；S14 → C14；S15 → C15；S16 → C16；S17 → C17 |


## 做得好的地方

- **今天页已有可靠的复用和局部降级基础**：课表、电费和洗浴并发且各自捕错；地点复用课表过滤；待办区域常驻；课程配色统一、提醒整卡点击避免嵌套目标；首次与手动同步均触发小组件重建。位置：`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:97`、`:161-195`、`:245-265`、`:368-375`、`:433-447`、`:503-504`、`:644-650`，`app/src/main/java/com/union/campus/widget/UnionWidgetRefreshWorker.kt:54`。刷新四态的基础值得保留，但需按 T05 补待办范围。
- **生活服务有完整的信息替代视图和操作保护基础**：电费图表有汇总朗读与逐行数据；设备四列和多态文字配色一致；洗浴已有常亮、结束确认和页内返回拦截；空闲教室已有六并发、单栋失败隔离和本地冲突判断。位置：`app/src/main/java/com/union/campus/ui/screens/life/ElectricBarChart.kt`（汇总真实峰值见 `:302`）、`app/src/main/java/com/union/campus/ui/screens/life/ShowerComponents.kt`、`app/src/main/java/com/union/campus/ui/screens/life/ShowerScreens.kt`、`app/src/main/java/com/union/campus/ui/screens/life/ShowerSessionScreens.kt:93-133`、`app/src/main/java/com/union/campus/ui/screens/life/FreeClassroomsScreen.kt:216-246`。FilterPill 已为 48dp，不能据此忽略 L09 节次手势区仍为 40dp。
- **帮助和更新说明的内容路径已完整**：搜索覆盖主题、问题和答案，命中自动展开并有无结果恢复动作；Full 更新面板允许独立滚动，说明按小节和条目呈现并过滤模板注释。位置：`app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt:207-250`、`:327-354`，`app/src/main/java/com/union/campus/ui/screens/me/AboutScreen.kt:483-515`、`app/src/main/java/com/union/campus/data/remote/update/UpdateChecker.kt`。
- **品牌卡和危险动作有清晰的实现方式**：品牌卡外圈独立绘制，减少动效时保留静态边框；退出、清理等操作复用 destructive 确认；数值入口与滚轮已有范围、当前值和可访问调整动作。位置：`app/src/main/java/com/union/campus/ui/screens/me/AboutScreen.kt:123`、`:256-257`，`app/src/main/java/com/union/campus/ui/screens/me/CredentialScreens.kt:215-264`，`app/src/main/java/com/union/campus/ui/prism/PrismComponents.kt:1006-1079`，`app/src/main/java/com/union/campus/ui/prism/PrismWheelPicker.kt:150-276`。
- **引导的重要返回与持久化链路已闭环**：跳过引导先持久化，洗浴登录有发送防重和基于 elapsedRealtime 的重发限制；自动填入学号不误触发放弃确认；登录返回来源页，拒绝通知权限仍可继续。位置：`app/src/main/java/com/union/campus/app/UnionApp.kt:119-122`、`:194-250`、`:778-800`，`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginShowerScreen.kt`、`app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:91-114`、`app/src/main/java/com/union/campus/ui/screens/onboarding/BindDoneScreen.kt:170-194`。
- **Prism 已具备可推广的语义与状态基础**：按钮有 48dp 目标与加载进度语义，PrismRow 合并整行，RecordTable 有集合/单选语义，PageHeader 已标 heading，异步状态已有独立 refreshing，减少动效也有统一配置。位置：`app/src/main/java/com/union/campus/ui/prism/PrismComponents.kt:887-889`、`:1006-1079`，`app/src/main/java/com/union/campus/ui/prism/PrismRecordTable.kt:48-89`、`app/src/main/java/com/union/campus/ui/prism/PrismPageHeader.kt:39`、`app/src/main/java/com/union/campus/ui/prism/PrismScreenState.kt`、`app/src/main/java/com/union/campus/ui/prism/PrismMotion.kt:72-84`。这些基础适合用于修复已列出的遗漏调用点。
- **学习通与教务已把异步状态收敛到共享层**：Loading/Ready/Empty/Failed 与独立 refreshing 统一管理，`StateContent` 以阶段类型稳定内容树；学籍和通知在 IO 线程检查凭证与读缓存，做到缓存先显、失败保留。位置：`app/src/main/java/com/union/campus/ui/prism/PrismScreenState.kt:21-39`、`app/src/main/java/com/union/campus/ui/common/ScreenScaffold.kt:124-163`、`app/src/main/java/com/union/campus/ui/screens/study/AffairsScreens.kt:195-251`、`:345-417`。
- **课表的手势、预取和大字号例外处理得清楚**：三页位移在绘制阶段读取，邻周预取与同周请求去重，按钮和手势共用弹簧路径；2.0 字号下按实际 fontScale 反算网格字号并限制行高，没有把固定网格策略扩散为全局缩字。位置：`app/src/main/java/com/union/campus/ui/screens/study/TimetableScreen.kt:299-334`、`:499-569`、`:693-702`、`:764-773`，`app/src/main/java/com/union/campus/ui/theme/Theme.kt:41-45`。
- **教务通知正文的结构化阅读已完整**：标题、段落、列表、引用、分隔线和行内样式按阅读字阶呈现，链接用 `LinkAnnotation.Url` 打开，可见文案与读屏文案共用同一分支。位置：`app/src/main/java/com/union/campus/ui/screens/study/NoticeBody.kt:49-145`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:482-509`。

## 建议的下一步

下列各批按共同改动范围组织，每批包含实现与验收，可独立提交；同一批内若分开提交也应一起完成闭环。批号用于执行组织，具体排期优先参考 Top 12 与其余 P1，避免把所有 P2 等到最后才修。

### 批次 A：洗浴写操作与结束结果恢复

- [ ] 修复 L01、L03、L04、L05：统一仓库写操作互斥，UI 提交同步置 busy，恢复预约直接使用权威 UUID，结束结果不明时可在锁定页只读核对。
- [ ] 修复 L15、L19：详情按 UUID 刷新设备，失败保留最近快照，剩余时间使用正确标签。
- [ ] 验收：慢网连续确认只发起一次写操作；跨区域恢复预约可启动；模拟结束已生效但响应丢失时可核对并退出；设备释放后详情状态和按钮同步恢复。

### 批次 B：应用级锁定和入口导航

- [ ] 修复 C02、C03：锁定前保存业务导航和可保存输入，锁屏小高度长错误可滚动到验证/退出。
- [ ] 修复 C04、C08：在统一守卫中暂存锁定期间的深链，增加 today 映射，Tab 导航按现有去重/恢复规则执行。
- [ ] 验收：从详情、筛选、表单超时解锁后回到原位置；预约中点通知保持锁定，解除后消费原链接；从其他页面点击生活小组件能进入今天页。

### 批次 C：更新下载与面板内反馈

- [ ] 修复 M01、M06：Cancelling 状态等待旧任务终止，底层 Call 可取消，临时文件按任务隔离；下载、权限和安装失败在面板内说明。
- [ ] 验收：分别在等待响应和读取流时取消并立即操作重试，不出现重叠文件写入；模态面板保持打开时可见且可读到失败原因并重试。

### 批次 D：共享抽屉交互和退出生命周期

- [ ] 修复 C01、C17：拖动阶段即时调整与真实消费，松手统一吸附；调用方稳定挂载，退出后再清更新信息或选择器层级。
- [ ] 验收：房间、洗浴位置、学期、更新说明列表到顶下拖均收缩；轻拖边界和 fling 不反向；两处条件挂载面板可播放退出，减少动效时立即关闭且内容不会提前清空。

### 批次 E：关键字号布局与数值控件

- [ ] 修复 C05、C06、C20：开关行按宽度重排，滚轮以实际视口居中，数值入口含设置用途。
- [ ] 修复 L10、L23：计时数值适应长时长与大字号，锁定内容使用 PageWidth。
- [ ] 验收：320dp、常规宽度及短窗口，在 1.0/2.0 字号下标题、数值、开关、计时和保存均完整可达；滚轮视觉中心、语义当前值和最终保存值一致；宽窗锁定页保持正文限宽。

### 批次 F：电费查询归属和零值图表

- [ ] 修复 L06、L07、T08：房间选择规则共享，导航传当前房间，查询捕获键并取消/废弃旧响应。
- [ ] 修复 L13、L17、L18：刷新保留 Ready，真实峰值与分母分开，明细切换器按空间重排。
- [ ] 验收：人为延迟 A/七天请求后切到 B/84 天，旧结果不得覆盖；解绑当前房后首页和明细同房；零用量标题、数据表、读屏均为 0；刷新不丢图表展开和选择状态。

### 批次 G：空闲教室查询与节次可访问性

- [ ] 修复 L08、L14：查询用日期快照，取消不落失败缓存，列表/空态/汇总均展示失败范围及重试。
- [ ] 修复 L09、L11、L24：逐节信息有文字和可访问操作，筛选多选播报状态，图形轮廓/纹理达到所需辨识度。
- [ ] 验收：快速切日期和楼栋不污染新缓存；筛选无结果和全部空闲仍提示未成功楼栋；TalkBack/键盘可查询每节状态并修改选择，浅/深色重新计算关键图形对比。

### 批次 H：今天页状态、时效与首屏内容

- [ ] 修复 T01—T07：稳定学习通入口，缓存先展示，来源和待办分别建状态；先更新来源再派生待办，缓存订阅及截止重算，跨周校验。
- [ ] 修复 T09、T10、T12、T13、T15：Hero/课程行自适应，紧急待办前置，时钟受生命周期约束并缩小更新范围，结果触觉只发一次。
- [ ] 验收：弱网命中缓存立即可看课；单源失败不变成“暂无待办”；电量跨阈值后摘要与数字一致；仅绑定学习通不误报未绑定；任务截止、后台缓存变化及周日跨周一均更新正确；后台不再推进页面时钟工作。

### 批次 I：电费绑定和登录表单恢复

- [ ] 修复 O01、O05、O06：各级独立状态、同父级直接重试和可保存路径，恢复后按顺序校验。
- [ ] 修复 O02、O03、O10、C21：验证码错误分型，失败时刷新动作完整可达，编辑清字段旧错，错误语义与可见原因一致。
- [ ] 修复 O13、O14、C22：欢迎标签/按钮可重排，表单采用 PrismSection，引导步骤有进度语义。
- [ ] 验收：只有一个园区/楼栋时失败也可重试；重建后路径恢复；验证码错误不再显示密码错误；大字号加载失败仍可点刷新；读屏知道当前步骤和具体字段错误。

### 批次 J：账号快照、体检失效和设置保存

- [ ] 修复 M02、M07、C18：凭证以 IO 快照提供，变更废弃体检旧请求，长结论不挤掉平台名。
- [ ] 修复 M09、M10：持久化完成后再报成功，搜索前展开集可保存恢复。
- [ ] 验收：退出或重新绑定时旧体检不再覆盖当前账号；页面恢复/学号输入不在组合中同步读取凭证；模拟保存失败只报告真实结果；搜索期间重建后清除仍恢复原展开集。

### 批次 K：通知权限和渠道投递闭环

- [ ] 修复 C19：统一判断总权限、运行时权限及校园提醒渠道，首次完成页与提醒页展示同一真实状态，恢复动作区分申请与系统设置。
- [ ] 验收：总权限关、仅渠道关、Android 13 首次拒绝/再次主动恢复，以及较低版本系统禁用通知均有准确提示；返回应用重读，拒绝不阻断进入主应用。

### 批次 L：共享信息结构、刷新语义与页头

- [ ] 修复 C07、C14、C15、C16、L12、L20、M13：统一 inset 责任、标题和集合语义、刷新忙碌及 retryText；今天/生活/我的页头一致，生活来源状态与服务卡字阶完整，发布日期使用 TimeText。
- [ ] 验收：普通详情无重复状态栏留白；TalkBack 按标题跳到帮助主题、待办和更新小节并获得行位置；刷新中可读到忙碌；各 Tab 保持滚动页头，日期和指标单位按共享角色显示。

### 批次 M：列表和动效的共享实现

- [ ] 修复 C09—C13：补全部已列出的减少动效路径，新手势取消旧吸附，RecordTable 提供惰性行接口，系统设置只观察一次，骨架进度在绘制期读取。
- [ ] 验收：只关闭 transition 动画时各路径同步静态退化；连续拖周不受旧动画覆盖；多页历史只组合可见列表项；切换系统设置仍即时生效。用重组/注册数量或性能采样确认开销变化，再判断实际帧率效果。

### 批次 N：作业与通知的数据完整性

- [ ] 修复 A01、A02、C23：无作业时保留完整快照并解除通知截断；成绩与学习通刷新失败时保留 Ready 与更新时间，失败提示叠加在内容上。
- [ ] 修复 A04：Ready 到 Ready 更新复用同一内容树，列表位置与展开状态在刷新后保持。
- [ ] 验收：只有通知、没有作业时通知仍可见可展开；7 条未读时全部可达；断网刷新后已读内容不消失且提示可重试；刷新成功后停在同一位置。

### 批次 O：学习通列表时效与大字号布局

- [ ] 修复 A05、A06：前台分钟级时钟驱动倒计时、分组与颜色；Hero 优先未来截止，过期作业单独计数。
- [ ] 修复 A07、A08、A09、A10：日期尾栏改为短日期或上下布局，徽标允许宽度扩展，列表逐条惰性化，登录表单补字段级错误语义。
- [ ] 验收：页面停留跨过 6 小时与截止时刻时分组和颜色自动更新；过期作业不再占住 Hero；320dp 与 2.0 字号下标题、日期、徽标完整可读；TalkBack 能定位错误字段。

### 批次 P：课表周状态、周次校正与可访问性

- [ ] 修复 A11、A12、A16：按学期和周保存 Loading/Ready/Failed 并重试，服务端周次校正当前周，缓存与绑定状态移到 IO 预读。
- [ ] 修复 A15、C25：页头与周切换纳入页面滚动，课程提供 48dp 独立入口，读屏补星期、日期、教师与按钮角色。
- [ ] 验收：未缓存周断网后显示失败与重试而不是永久加载；本地与服务端周次不一致时“返回本周”和今天高亮一致；键盘和 TalkBack 可逐日查看课程；翻周不在主线程读盘。

### 批次 Q：成绩、考试与评教操作

- [ ] 修复 A18、C23：成绩请求以学期与口径为键取消旧任务，刷新失败保留旧成绩。
- [ ] 修复 A19、A23、C24：考试正常空态与评教列表、空态都提供刷新入口，加载防重入。
- [ ] 修复 A20、A21、A22：日程创建传结构化时间地点，批量创建改为单场或导入文件，冲突按时间区间判断。
- [ ] 验收：快速切换学期和口径不出现标题与列表错配；空结果可在页内强制刷新；日历编辑器预填正确日期；重叠但文本不同的考试被正确标记，未知时段不再误报。

### 批次 R：学籍、通知正文与学期设置

- [ ] 修复 A24、A25：学籍与通知鉴权错误态补登录动作，通知正文标题补 heading、列表项合并语义。
- [ ] 修复 A26、A27、C26、C01：学期列表有加载/失败/重试，“跟随教务”显示教务当前学期；修复抽屉下拖方向并回归成绩与课表设置两处调用。
- [ ] 验收：会话失效时两页都能一步登录；TalkBack 可按正文标题跳转并整条朗读列表项；学期加载失败可重试；列表到顶下拖时面板收缩而不是变高。

