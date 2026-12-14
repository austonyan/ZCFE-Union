---
title: Union UI 改进报告（学习与教务专题）
date: 2026-12-09
status: 已完成
tags:
  - 审计
---

# Union UI 改进报告（学习与教务专题）

## 1. 总览

本次学习与教务 UI 审计共有 28 条核查通过的发现：26 条原结论有效，另有 2 条按核查结果调整；未发现失效或凭空推测项，也没有新增发现。整体已有可复用的异步状态、缓存展示、结构化通知和课表翻周基础；主要缺口集中在错误恢复与旧数据保留、长列表和倒计时更新、课程触控与读屏，以及考试和设置页的刷新入口。7 个新 UI feature 中 2 个为 works、5 个为 partial，尚无 rough 项。此次结论来自静态代码核查，未运行构建、设备、大字号渲染或 TalkBack 验证，因此相关实际表现仍待设备确认。

## 2. 新 UI feature 现状

- **课表横向拖拽翻周与邻周跟手预览（553b4c4、4a3a217）**：**partial**；三页预览、邻周预取、甩速判定及绘制阶段位移已实现，仍需补周页失败状态与重试、以服务端周次校正当前周、48dp 课程入口及包含星期和日期的读屏描述。
- **课表在 2.0 字号下固定网格文字（0c7f473）**：**works**；字号会按实际 fontScale 反算且网格行高有限制，仍需在设备上验证七列、单节课程和周切换栏的实际渲染。
- **课表设置学期选择抽屉（8c55882）**：**partial**；跟随教务、固定学期、选中语义和设置写入已实现，仍需呈现学期加载/失败及重试、显示正确的教务当前学期，并修正抽屉下拉高度反向变化。
- **教务通知正文结构化排版与清洗（54e6f40）**：**works**；标题、段落、列表、引用、分隔线、行内样式及链接已实现，仍需为标题补无障碍 heading 语义并将列表标记与内容合并为单条项目语义。
- **学习通通知展开、已读筛选与未读空态（596a553）**：**partial**；展开语义、已读筛选和未读空态已实现，仍需无作业时保留完整快照、移除通知列表截断，并在刷新后保持阅读位置和展开状态。
- **统一异步状态、缓存保留与刷新反馈（99a2dfd、6ba30ba、72785e6）**：**partial**；学籍与通知已有缓存先显及失败提示，成绩、学习通刷新失败仍会清空已显示内容；考试正常空态无刷新入口，学籍和通知鉴权错误态缺少登录动作。
- **学习通作业分组、倒计时与展开详情**：**partial**；截止分组、已交筛选、详情展开及可见/读屏文案一致性已实现，仍需前台时钟、正确处理过期作业、适配大字号日期布局，并逐条惰性组合列表。

## 3. 优先改进 Top 10

| 组件 | 位置（file:line） | 问题 | 建议 | 严重度 | 工作量 |
| --- | --- | --- | --- | --- | --- |
| `HomeworkScreen.load` / `HomeworkReadyContent` | `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:126-135,210-216` | 无作业但有通知时丢弃成功快照，通知被显示成空态。 | 成功后保留完整 snapshot，由作业区和通知区分别处理空态。 | P1 | S |
| 课表周页加载与占位 | `app/src/main/java/com/union/campus/ui/screens/study/TimetableScreen.kt:184-202,549-595` | 请求错误被吞掉，未缓存周页会一直显示加载中且不能重试。 | 按学期和周记录 Loading/Ready/Failed，失败显示原因、重试及必要的登录动作。 | P1 | M |
| `GradesScreen` 学期/口径加载 | `app/src/main/java/com/union/campus/ui/screens/study/GradesScreen.kt:160-219,272-329` | 快速切换时旧请求可能覆盖当前选择，造成标题与成绩错配。 | 以 semesterDm/effective 为请求键，取消旧任务并在提交前校验请求键。 | P1 | M |
| 成绩与学习通刷新失败 | `app/src/main/java/com/union/campus/ui/screens/study/GradesScreen.kt:181-184`；`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:149-155` | 已显示内容会被一次刷新错误替换成整页 Failed。 | 保留最近成功内容，让错误提示与 Ready 数据并存；首次加载无数据时才显示整页错误。 | P1 | S |
| 通知列表 | `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:671-718` | 标题统计全部未读通知，实际只渲染前 5 条。 | 展示完整列表，或提供含剩余数量的“查看全部”入口。 | P1 | S |
| 课表服务端当前周校正 | `app/src/main/java/com/union/campus/ui/screens/study/TimetableScreen.kt:216-244,384-397,554-559` | 服务端返回的当前周及“返回本周”操作都不更新 `currentWeek`。 | 对 week=0 权威响应同步校正当前周，并核对今天高亮对应的日期。 | P1 | S |
| 课程块触控入口 | `app/src/main/java/com/union/campus/ui/screens/study/TimetableScreen.kt:697-698,767-794,909-915,957-973` | 七列窄网格每列约 41dp、最小节高 42dp，无法保证独立的 48dp 点击区域。 | 增加逐日/议程入口，或让网格横向滚动并设定列最小宽度。 | P1 | M |
| 课程块读屏描述 | `app/src/main/java/com/union/campus/ui/screens/study/TimetableScreen.kt:943-973` | 自定义语义缺少星期、日期和教师，读屏无法区分不同日期的同名课程。 | 在描述中加入星期、具体日期、教师及按钮角色，保留“查看课程”动作。 | P1 | S |
| 作业行截止日期 | `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:401-438` | 无宽度限制的完整日期与固定徽标挤压标题，小屏和 2.0 字号下尤其难读。 | 紧凑行用短日期或将日期移到标题下方，并保证标题最低可读宽度。 | P1 | M |
| 考试空态刷新 | `app/src/main/java/com/union/campus/ui/screens/study/DetailScreens.kt:340-348,368-379` | 正常空态没有刷新动作，缓存空列表可能无法在页面内更新。 | 在顶栏或空态提供刷新入口，复用 `onRetry` 并避免加载期间重复触发。 | P1 | S |

## 4. 按区域

本次审计的区域为**学习 / 教务（study、homework）**：既有组件和交互基础较完整，但需要补齐稳定的失败与刷新状态，并加强课程和通知的可访问性及长内容适配。以下按功能组件分组列出全部 28 条有效发现；两条刷新失败丢弃旧数据的同类问题合并为一项，并保留两个原始位置。

### 4.1 作业与学习通

- **无作业时丢失通知快照**（`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:126-135,210-216`）：只在 `snapshot.items` 非空时进入 Ready，因此无作业但有通知会丢弃通知、课程数、同步时间等快照内容。**建议**：只要成功取得 snapshot 就保留完整 Ready，由作业区和通知区分别判断空态。
- **通知列表被截断**（`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:671-718`）：标题按全部未读数量统计，列表却固定 `take(5)`，其余通知不可访问。**建议**：渲染完整可见列表，或提供剩余数量明确的完整列表入口。
- **刷新失败丢弃已显示数据**（成绩与学习通共 2 条发现）：`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:122-155,196-211`；`app/src/main/java/com/union/campus/ui/screens/study/GradesScreen.kt:160-184,222-247`。学习通恢复前台或刷新、成绩普通请求失败时都会把已有 Ready 变成 Failed。**建议**：保留最近成功内容与更新时间，在 Ready 上附加失败提示及所需登录动作；只有无可用数据的首次加载才显示整页错误。
- **刷新后可能重置阅读状态**（`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:126-132,181-185,210-217,562-565`）：Crossfade 以完整 phase 为目标状态，Ready 快照更新时可能重建内容，收起通知或回到列表顶部。**建议**：按阶段类型使用稳定 content key，并将 LazyListState 与展开键提升到稳定页面层。
- **倒计时与分组不随时间更新**（`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:270-273,318-324,367-384,400,513-529,630`）：倒计时、颜色和分组在组合时读取当前时间，页面停留期间不会及时跨越截止边界。**建议**：仅在前台运行分钟级时钟，让 Hero、分组和行共享同一个 `now`，并避免倒计时更新时重播入场动画。
- **Hero 持续选择过期作业**（`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:270-273,292-325`）：最近截止项包含已过期作业，负剩余时间也一直满足紧急条件。**建议**：优先选择未来截止的未交作业；过期项单独显示数量或状态，无未来项时再展示最近过期项。
- **行尾完整日期挤压标题**（`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:401-438`）：完整年份时间无宽度限制且单行显示，和 44dp 徽标并列时会挤压标题与课程名。**建议**：紧凑行显示短日期、详情显示完整时间，或改为上下布局并为标题留出最小宽度。
- **截止徽标大字号裁切**（`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:482-492,530-540`）：固定 44dp 方形容器内放大后的“不足1分”“59分钟”等文案可能裁掉数字或单位。**建议**：保持至少 44dp 触控尺寸并允许宽度扩展，或将数值与单位分行。
- **作业列表组内非惰性组合**（`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:388-392,630-665`）：每个分组作为单个 LazyColumn item，组内 `forEach` 组合全部作业，且 key 混入会变化的条数。**建议**：分组头与作业行分别惰性渲染，以固定 bucket id 和作业 `item.key` 标识。
- **登录表单错误缺少字段关联与及时播报**（`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkLoginScreen.kt:98-104,187-215,225-232`）：校验错误只追加表单文本，没有关联到账号/密码字段，也未设置 live region 或聚焦错误字段。**建议**：为字段设置 `isError`/`supportingText`，提交失败后定位首个错误字段，并为服务端错误提供 polite live region。

### 4.2 课表与课程访问

- **未缓存周请求失败时无限显示加载**（`app/src/main/java/com/union/campus/ui/screens/study/TimetableScreen.kt:184-202,225-245,549-595`）：异常被 `getOrNull()` 吞掉，页面只按 `pageData == null` 显示加载占位，无法区分失败。**建议**：按学期和周保存 Loading/Ready/Failed 状态，失败时提供原因、重试及鉴权登录动作，保留已缓存周页。
- **当前周未按教务响应校正**（`app/src/main/java/com/union/campus/ui/screens/study/TimetableScreen.kt:216-244,384-397,469-476,554-559,736-738`）：`currentWeek` 只按本地开学日计算；权威 week=0 响应及“返回本周”均未更新它。**建议**：在服务端校正开学日期后重新计算并同步当前周；今天高亮须匹配该周实际日期。
- **课程块缺少独立 48dp 入口**（`app/src/main/java/com/union/campus/ui/screens/study/TimetableScreen.kt:697-698,767-794,909-915,957-973`）：七列按剩余宽度平分，360dp 窗口下列宽约 41dp，单节最小高度 42dp。**建议**：提供逐日或议程列表，或令网格横向滚动并限制列最小宽度；不要仅叠加重叠的最小触控热区。
- **课程读屏缺少日期上下文**（`app/src/main/java/com/union/campus/ui/screens/study/TimetableScreen.kt:943-973`）：`clearAndSetSemantics` 的描述缺少星期、日期与教师。**建议**：补充 `dayName(day)`、该周具体日期、非空教师和按钮角色，保留“查看课程”动作。
- **页头与周切换不能随内容滚动**（`app/src/main/java/com/union/campus/ui/screens/study/TimetableScreen.kt:438-477,823-826`）：外层固定 Column 仅让网格内部滚动，副标题还显式换行，小高度和大字号时压缩网格空间。**建议**：把页头与周切换纳入同一页面滚动内容，为网格提供明确可测量高度，并按单行信息优先级组织副标题。
- **翻周与组合阶段执行同步磁盘/解密工作**（`app/src/main/java/com/union/campus/ui/screens/study/TimetableScreen.kt:169-176,277-285,527`）：`readCachedWeek` 涉及文件读取和 JSON 解码，`jw.isBound()` 会读取凭证并解密，却从点击或组合调用。**建议**：在 IO 调度器预读缓存和绑定状态并保存为可观察状态；组合只读内存值，按钮仅切换周次并触发异步加载。

### 4.3 成绩、考试与评教

- **成绩学期/口径请求可能乱序覆盖**（`app/src/main/java/com/union/campus/ui/screens/study/GradesScreen.kt:160-171,187-219,272-280,323-329`）：请求运行在全局主线程作用域，切换学期或有效/原始口径时不取消旧请求，也不校验响应键。**建议**：用页面持有的可取消任务或 `flatMapLatest`，在响应提交前核对 `semesterDm/effective`；自动回退也走同一受控入口。
- **考试正常空态没有刷新入口**（`app/src/main/java/com/union/campus/ui/screens/study/DetailScreens.kt:340-348,368-379`）：空列表可来自缓存，但空态无刷新动作。**建议**：在顶栏或空态提供现有 `onRetry`，加载期间禁用重复触发。
- **批量创建考试日程连续启动编辑器**（`app/src/main/java/com/union/campus/ui/screens/study/DetailScreens.kt:416-425`）：一次点击为每场考试连续调用 `startActivity(ACTION_INSERT)`，流程缺少逐场确认和完成反馈。**建议**：提供单场详情创建，或生成多事件导入文件；若逐场编辑，则按返回结果排队启动并记录取消/完成。严重度已由 P1 调整为 P2。
- **考试冲突只比较时间文本是否相等**（`app/src/main/java/com/union/campus/ui/screens/study/DetailScreens.kt:359-365,441-447`）：重叠但文本不同的时间段漏报，“时间待定”则会误报。**建议**：标准化日期并解析同日开始/结束时间后比较区间；未知时段跳过自动判断并明确提示。
- **创建日程没有传入结构化时间和地点**（`app/src/main/java/com/union/campus/ui/screens/study/DetailScreens.kt:195-203,228-237,499-505`）：`ACTION_INSERT` 只传标题与描述，课程/考试时间仅写在描述中。**建议**：可解析时传入事件开始、结束时间及地点；课程按选中周解析具体日期，无法解析时提示用户补填。
- **评教正常列表与空态缺少刷新入口**（`app/src/main/java/com/union/campus/ui/screens/study/EvaluationScreen.kt:103-127,243-265,272-309`）：正常页面没有刷新，只有错误状态可重新加载。**建议**：在顶栏提供统一刷新按钮，正常空态也可触发，防止重复请求并在失败时保留列表。

### 4.4 学籍、通知正文与设置

- **学籍和教务通知鉴权错误态缺少登录动作**（`app/src/main/java/com/union/campus/ui/screens/study/AffairsScreens.kt:231-232,274-279,407-408,471-476`）：两页虽标记 `isAuth=true`，但只传 `emptyAction`，会话失效时错误态没有一步登录动作。**建议**：两处 `PrismScreenStateContent` 都传入复用现有 `onOpenCredentials` 的 `authAction`。
- **通知正文标题和列表缺少对应读屏语义**（`app/src/main/java/com/union/campus/ui/screens/study/NoticeBody.kt:49-63,75-95`）：标题仅用视觉字号/字重，列表标记与正文是分离节点。**建议**：标题添加 `heading()` 语义；把列表标记和内容合成一条语义节点，并在需要时提供列表位置信息，保留链接操作语义。
- **学期列表加载/失败均表现为空列表**（`app/src/main/java/com/union/campus/ui/screens/study/TimetableSettingsScreen.kt:65-80,109-121`）：异常转换为空集合，没有加载、失败或重试状态，初始化阶段还可能暂时显示登录引导。**建议**：单独维护学期加载状态；失败可重试，有旧列表时保留旧数据，并把绑定状态与列表结果一起提交。
- **“跟随教务”显示了固定学期**（`app/src/main/java/com/union/campus/ui/screens/study/TimetableSettingsScreen.kt:69-71,208-215`）：选项说明复用 `activeSemesterLabel`，固定历史学期时不是教务当前学期。**建议**：按 `currentSemesterDm` 单独计算 `currentSemesterLabel`，仅将它用于跟随教务选项。
- **`PrismSnapSheet` 内容下拉时面板高度反向增长**（`app/src/main/java/com/union/campus/ui/prism/PrismSnapSheet.kt:145-151`）：面板高于半高且列表到顶后下拉，`height + give` 会增大面板高度；成绩页和课表设置共用此组件。**建议**：按 `height - minPx` 计算可收回量，拖动中直接更新高度，松手后再吸附到 detent。修复量已由 S 调整为 M。

## 5. 共享组件与设计系统

- **刷新失败保留内容是跨区域重复问题**：学习通 `HomeworkScreen.kt:149-155` 与成绩 `GradesScreen.kt:181-184` 都会在已有内容时进入整页 Failed。已合并为上方单项，建议共用“内容与刷新错误并存、首次无数据才整页失败”的状态契约。
- **正常空态缺少刷新入口重复出现在考试与评教**：`DetailScreens.kt:340-348,368-379`、`EvaluationScreen.kt:103-127,243-265`。分别在考试空态和评教顶栏/空态接入现有刷新逻辑，并统一防重入与失败保留策略。
- **`PrismSnapSheet` 是成绩和课表设置共用的修复点**：`ui/prism/PrismSnapSheet.kt:145-151`；修复嵌套滚动行为后，这两个学期选择场景应一起回归验证。
- **无障碍语义问题须在组件内容侧补齐，而非依赖视觉格式**：通知标题/列表位于 `ui/screens/study/NoticeBody.kt:49-95`；课程日期和教师上下文位于 `ui/screens/study/TimetableScreen.kt:943-973`。分别补 heading/列表项语义和完整课程描述，保留链接与课程查看动作。
- **大字号策略应区分固定网格与可扩展内容**：课表网格已有固定字号例外（`TimetableScreen.kt:693-702`、`ui/theme/Theme.kt:41-45`）；作业日期和截止徽标则应通过换行、短格式或扩展宽度适配，不能照搬网格缩字策略（`HomeworkScreen.kt:401-438,482-492,530-540`）。

## 6. 做得好的地方

- 共享状态层把 Loading/Ready/Empty/Failed、刷新和更新时间统一管理，`StateContent` 以阶段类型稳定内容树（`ui/prism/PrismScreenState.kt:21-39`、`ui/common/ScreenScaffold.kt:124-163`）。
- 学籍和教务通知在 IO 线程检查凭证与读取缓存，做到缓存先显、失败保留，并区分“已显示上次内容”与“本次没取到”（`ui/screens/study/AffairsScreens.kt:195-251,337-343,345-417`）。
- 通知正文按标题、段落、列表、引用和分隔线结构化呈现，保留行内样式并以 `LinkAnnotation.Url` 打开链接（`ui/screens/study/NoticeBody.kt:49-70,122-145`）。
- 学习通截止徽标让可见文案与读屏文案共用同一分支，避免数字和单位不一致（`ui/screens/homework/HomeworkScreen.kt:482-509`）。
- 课表三页翻周位移在 `graphicsLayer` 绘制阶段读取，支持邻周预取、同周请求去重，并让按钮和手势共用弹簧路径（`ui/screens/study/TimetableScreen.kt:299-334,499-569`）。
- 课表大字号固定网格按实际 fontScale 反算字号，并限制行高和留白，没有把固定网格策略扩散为全局缩字（`ui/screens/study/TimetableScreen.kt:693-702,764-773`、`ui/theme/Theme.kt:41-45`）。
- 课表强制刷新失败时保留已有周页并提示具体原因，更新时间来自实际写入的缓存条目（`ui/screens/study/TimetableScreen.kt:184-203,401-431`）。
- 作业分组清楚表达截止压力和未知时间，行内只展开一项，并记住展开状态（`ui/screens/homework/HomeworkScreen.kt:367-394,557-667`）。
- `PrismSnapSheet` 退场动画期间用 mounted 保持组合，避免选择后动画被立即卸载；成绩和课表设置共享此实现（`ui/prism/PrismSnapSheet.kt:104-124`）。

## 7. 建议的下一步

- **批次 1：作业与通知数据完整性**：完成无作业快照保留、通知完整访问、成绩/学习通刷新失败保留、刷新后阅读位置与展开状态稳定（对应 4 项问题，含合并的 2 处刷新发现）。可单独提交并以“无作业但有通知”和“已有数据时刷新失败”作为验收场景。
- **批次 2：学习通列表时效、布局与输入反馈**：加入前台分钟时钟、分离过期作业与 Hero、适配日期/徽标的大字号布局、逐条惰性组合，并补登录表单字段错误语义。可独立用长列表、截止时间边界和 2.0 字号验收。
- **批次 3：课表周状态与交互可访问性**：实现周页 Loading/Ready/Failed 与重试、服务端当前周校正、议程/最小列宽入口、完整课程读屏描述、统一可滚动页头。可先在静态及 Compose 测试覆盖失败重试、周次校正和课程语义，再做设备验证。
- **批次 4：成绩、考试与评教操作**：为成绩加载加可取消请求键和旧数据保留；为考试、评教补正常状态刷新；结构化创建日程字段、调整批量创建流程并按时间区间判断冲突。每个页面可分别验收，不依赖课表设置改造。
- **批次 5：学籍、通知正文与学期设置**：补学籍/通知鉴权登录动作、通知 heading 与列表项目语义、学期加载失败与重试、跟随教务的正确学期说明；修复共享 `PrismSnapSheet` 拖动计算并回归成绩和课表设置两处调用。
- **批次 6：主线程工作与设备验证**：将课表缓存/绑定状态预读迁到 IO 并观测内存状态；在设备上核对 2.0 字号课表、七列布局、触控尺寸、课程日期读屏与学期抽屉手势。此批次独立于前五批的业务逻辑修复，结论目前仅经静态核查。
