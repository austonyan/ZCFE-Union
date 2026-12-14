---
title: 今天页与学习通文案全量审查
date: 2026-12-01
status: 已完成
tags:
  - 审计
---

# 今天页与学习通文案全量审查

审查基线：`ec7e5524f37417b45252ae4677941680d7f2a89f`。本轮只交付审查与改写建议，不修改应用源码、交互、布局或导航。

共登记 **45 条核验记录，其中 44 条为适用改写建议，10 条需产品确认，归并为 6 个确认问题**。HW-020 保留为不可达分支的核验记录，标记为不适用、不计入 44 条适用建议；JSON 的 `counts` 明确区分登记数和适用数，两份报告对适用建议使用相同 ID。同一行不同可见条件分别记录；未直接渲染和不可达原文另行说明。标为需确认的条件稿不能作为通用字符串直接替换。

## 1. 实际审查文件与覆盖边界

| 文件 | 审查情况 |
| --- | --- |
| `app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt` | 全文审查，包含页头、上课提醒、课程概览、课程时间轨、生活卡片、待办、动态倒计时和读屏描述。 |
| `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt` | 全文审查，包含未绑定、加载、同步成功/失败、部分结果、空结果、未交/全部筛选、截止分组、徽标、通知预览和同步元数据。 |
| `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkLoginScreen.kt` | 全文审查，包含初始化进度、账号密码表单、校验、登录反馈、记住密码、验证码指引和密码可见性描述。 |

以上是两个目录下的全部文件。审查包括静态字符串、条件分支、字符串插值、拼接及无障碍操作名称。未运行构建或设备测试；手机适配意见是基于现有单行按钮、窄卡片及截断条件的文案判断，不宣称已通过实机排版验证。

范围内没有独立的分享文案或系统通知标题/正文生成模板。`NoticeRow` 是通知预览，今天页横幅是页内提醒。系统通知生成在范围外的领域层/后台任务中，本次只核实其行为，不提出这些文件的改写条目。公共组件自带的“返回”“重试”只核实语境，不归入本模块改写数。

课程名、教师、地点、节次、作业标题与状态、通知标题/正文/发送人、待办内容均按其真实来源处理，不当作本文件可直接编辑的静态文案。现有 `docs/前端文本审计.csv` 保留不动。五个 Tab 仍为“今天 / 课表 / 教务 / 生活 / 我的”；初始化进度的五个标签不是 Tab 名称。

只读核实的关联来源：

- `app/src/main/java/com/union/campus/data/repo/XxtRepository.kt:98`：登录、密码保存条件；`app/src/main/java/com/union/campus/data/repo/XxtRepository.kt:131`：按需检查登录并尝试自动登录；`app/src/main/java/com/union/campus/data/repo/XxtRepository.kt:158`：缓存与同步；`app/src/main/java/com/union/campus/data/repo/XxtRepository.kt:168` 和 `app/src/main/java/com/union/campus/data/repo/XxtRepository.kt:278`：课程与通知的错误收集；`:251-260`：截止详情失败处理及 `userMessage` 检查不匹配的问题（验证码详情不会加入 `errors`）。
- `app/src/main/java/com/union/campus/domain/XxtHomework.kt:61`：快照和未交定义；`app/src/main/java/com/union/campus/domain/XxtHomework.kt:93`、`app/src/main/java/com/union/campus/domain/XxtHomework.kt:146`、`app/src/main/java/com/union/campus/domain/XxtHomework.kt:183`：提醒档位、倒计时和提醒资格。
- `app/src/main/java/com/union/campus/work/XxtHomeworkWorker.kt:25`、`app/src/main/java/com/union/campus/work/XxtHomeworkWorker.kt:50`、`app/src/main/java/com/union/campus/work/XxtHomeworkWorker.kt:75`：提醒开关、免打扰和后台调度不保证准时；`app/src/main/java/com/union/campus/work/XxtNotifications.kt:16`：通知回到现有作业页。
- `app/src/main/java/com/union/campus/data/remote/xxt/XxtClient.kt:169`、`app/src/main/java/com/union/campus/data/remote/xxt/XxtClient.kt:190`：验证码、登录错误和客户端会话；`app/src/main/java/com/union/campus/core/AppError.kt:4`：用户提示与诊断详情的区别。
- `app/src/main/java/com/union/campus/data/store/CredentialStore.kt:34`、`app/src/main/java/com/union/campus/data/store/CredentialStore.kt:73`：本机加密保存；`app/src/main/java/com/union/campus/ui/common/UiState.kt:60`：更新时间返回值已含“更新”。
- `app/src/main/java/com/union/campus/data/repo/TodoRepository.kt:23`：待办来源；`app/src/main/java/com/union/campus/ui/screens/life/LifeScreen.kt:178`：预计可用天数；`app/src/main/java/com/union/campus/ui/prism/PrismControls.kt:249`：现有错误态的“重试”按钮。
- `app/src/main/java/com/union/campus/data/repo/ElectricRepository.kt:55`：电费账号绑定状态；`app/src/main/java/com/union/campus/work/UnionNotifications.kt:102`：通知发送前核实通知许可。

## 2. 改写建议

“主文案 / 辅助文案”表示同一现有文案区域内的信息先后，不表示当前已有展开控件，也不要求添加控件。所有按钮建议均为单行。事实列说明不能随精简一起删去的条件。

### 2.1 今天页

| ID / 位置 | 可核对的原文 | 建议改写 | 理由 / 信息层级 | 确认与保留事实 |
| --- | --- | --- | --- | --- |
| TH-001 `app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:310` | `${todayCells.size} 节课` | 确认计数口径后改为 `${todayCells.size} 次课`。 | 避免把一次含多个节次的课程安排读成一个教学节次；课程数量标签。 | **需产品确认 Q1**。当前计数是课程安排条数，不是节次数之和；不改变数量或课程内容。 |
| TH-002 `app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:335` | `电费 · 偏低` | `电费 · 余量偏低` | 明确低的是余量，保留现有“电费”功能名称；状态标签。 | 否。仅改低余量分支；普通分支“电费”、阈值和数值单位“度”不变。 |
| TH-003 `app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:336` | `暂无数据` | 需确认状态后分别写：未绑定时“电费账号未绑定”；尚未查询时“尚未查询余额”；查询成功但无结果时“暂无余额数据”；查询失败时“余额加载失败”。确认前保留原文。 | 当前空值不能说明原因，不能直接替换成“未绑定”或“加载失败”；卡片主状态。 | **需产品确认 Q2**。本文件仅检查余额是否为空，异常被捕获；保留现有“查看余额与用量”入口，不新增绑定/重试按钮。 |
| TH-004 `app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:337` | `约 $days 天 · 今日 ${it.todayUse.ifBlank { "—" }} 度` | `预计可用 $days 天 · 今日 ${it.todayUse.ifBlank { "—" }} 度`；`days` 为“—”时写“可用天数未知”，保留今日用量。 | 补出“天数”对应的含义，避免“约 — 天”；卡片辅助信息。 | 否。仍为估算，不承诺实际可用时长；“—”不是 0 天或 0 度。 |
| TH-005 `app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:349` | `暂无数据` | 需确认状态后分别写：未选择区域时“尚未选择洗浴区域”；查询成功但无结果时“暂无洗浴数据”；查询失败时“洗浴数据加载失败”。若实际原因是账号未绑定，单独写明，不并入以上状态。确认前保留原文。 | 未设置区域、无结果和失败不能共用一个原因判断；卡片主状态。 | **需产品确认 Q2**。当前只检查区域结果是否为空，不能由此推断是否未绑定；保留“查看洗浴区域”入口。 |
| TH-006 `app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:350` | `空闲 · 排队 ${it.queueNum} 人` | `空闲 / 总数 · 排队 ${it.queueNum} 人` | 说明上方两个数的对应关系；卡片辅助标签。 | 否。上方仍为 `${it.idleNum} / ${it.totalNum}`；排队人数不变，不解释为等待分钟数。 |
| TH-007 `app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:401` | `全部生活服务` | `查看全部生活服务` | 可点击入口用动词说明去向；导航操作。 | 否。仍打开现有生活页，不添加新的导航层级。 |
| TH-008 `app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:431` | `下一节 · 未开始` | `下一节` | “未开始”与下一节状态重复；课程状态标签。 | 否。不改当前/下一节判断、开课倒计时或上课提醒。 |
| TH-009 `app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:446` | `课表未同步` | 需确认原因后分别写：未绑定时“教务账号未绑定”；首次尚未同步时“课表未同步”；加载失败时“课表加载失败”。确认前保留原文。 | `hasTimetable == false` 只能说明没有课表对象，不能证明从未同步；概览主状态。 | **需产品确认 Q2**。不能把上述状态改成“今日无课”；保留“查看本周课表”，不杜撰绑定入口。 |

### 2.2 学习通作业页

| ID / 位置 | 可核对的原文 | 建议改写 | 理由 / 信息层级 | 确认与保留事实 |
| --- | --- | --- | --- | --- |
| HW-001 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:125` | `作业同步失败，请稍后重试` | `作业同步失败` | 下一步已有“重试”按钮，主文案只说失败对象；错误主文案。 | 否。只改无可读原因时的兜底，不覆盖已知原因；没有代码支持的冷却时长可承诺。 |
| HW-002 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:134` | `同步完成，${failed} 门课程未拉到` | 确认真实结果分类后：作业同步全部失败时写“作业同步失败”；只有部分课程作业、截止时间或通知失败时写“部分内容未同步，结果可能不完整”。辅助层保留适用的用户可读原因。 | “未拉到”是实现用语，“完成”淡化了结果缺口；错误条数不是失败课程数；同步反馈。 | **需产品确认 Q4**。不能把全失败与部分失败合并；括号中的原因需保留有效信息，不承诺完整同步。 |
| HW-003 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:147` | `同步失败，请稍后重试` | `作业同步失败` | 补出失败对象，删除与现有按钮重复的提示；错误主文案。 | 否。未知异常仍走失败态，不改成“没有作业”，不承诺重试必定成功。 |
| HW-004 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:167` | `未交 ${pending.size} 项` | 删除（概览卡与“未交”筛选已显示数量）。 | 页头第三次重复同一数量，挤占单行副标题；页头辅助信息。 | 否。保留概览卡与筛选中的实际数量，未交定义不变。 |
| HW-005 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:168` | ` · 最近 ${XxtHomeworkRules.countdownText(it.deadlineAt)}` | 删除（概览卡已有对应作业、倒计时和截止时间）。 | 去掉“最近还有……”拼接及重复信息；页头辅助信息。 | 否。保留概览卡的未来或已过期倒计时，不把已过期说成即将截止。 |
| HW-006 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:169` | `暂无未交作业` | 删除（由概览卡/空状态统一说明，避免页头重复结论）。 | 同一状态说一次；页头辅助信息。 | 否。此项仅移除重复展示；概览与空状态须按 HW-011、HW-014、HW-015 分清原因。 |
| HW-007 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:209` | `登录状态可能已失效，重新登录后即可继续同步。` | `重新登录后再同步。` | 失败类型已是登录失效，不再重复猜测，也不承诺登录后“即可”成功；错误辅助文案。 | 否。保留现有“重新登录学习通”按钮；网络或服务仍可能导致后续失败。 |
| HW-008 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:209` | `网络或学习通服务异常时会这样。` | 删除（没有确认具体原因，主文案与“重试”按钮已说明失败和下一步）。 | 删除无信息增量的原因猜测；错误辅助文案。 | 否。不删除真正的错误原因，也不把所有 AppError 都解释为网络异常。 |
| HW-009 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:246` | `未交作业，一眼看完` | `查看未交作业` | 删除营销式“一眼看完”，说明实际用途；未绑定卡片主文案。 | 否。未交列表是否完整仍取决于同步结果，不承诺一屏或全部可见。 |
| HW-010 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:252` | `登录后按截止时间排列未交作业，截止前 24 / 6 / 1 小时提醒。只读，不改动学习通数据。` | 主文案：“未交作业按截止时间排列。”辅助文案：“开启总提醒和作业提醒并允许通知后，按截止前 24 / 6 / 1 小时分档提醒，可能延迟；免打扰期间仅发送 1 小时档的加急提醒。仅同步，不代提交，不改动学习通数据。” | 将用途、操作边界和提醒条件分层；不把后台任务说成准点闹钟；用途主文案 + 必要辅助说明。 | 否。总提醒与作业提醒都必须开启，且通知可用。保留 24 / 6 / 1 小时档位及免打扰条件；后台可能延迟，不保证每档准时送达。不新增设置入口或展开控件。 |
| HW-011 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:291` | `作业都交了` | 需确认并保留真实状态后：完整同步且存在作业、未交数为零时“暂无未交作业”；完整同步但没有作业记录时“暂无作业”；尚未成功同步时“尚未同步作业”；部分失败时不得宣称都交完，须显示结果可能不完整。 | 未交列表为空不等于所有作业均已提交；概览主状态。 | **需产品确认 Q3**。当前空结果进入 `UiState.Empty` 后丢失快照，内容会得到默认空快照；只替换一句话无法恢复真实状态。 |
| HW-012 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:305` | `截止时间还没公布` | `截止未知` | 未取得时间可能是没有读到详情，并非教师尚未公布；概览辅助状态。 | 否。仍保留无截止时间的未交作业；不推断已过期，也不承诺稍后一定公布。 |
| HW-013 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:311` | `没有待办作业 · ${formatUpdatedAt(snapshot.syncedAt)}` | 删除（未交状态已由主文案说明，同步时间统一保留在页尾）。 | 避免同屏重复状态、混用“待办/未交”及重复时间；概览辅助信息。 | 否。页尾保留有效同步时间；此删除不代表可以省略部分失败警告。 |
| HW-014 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:345` | `课程里还没有作业` | 确认并保留真实状态后：完整同步且确实没有记录时“暂无作业”；尚未成功同步时“尚未同步作业”；部分失败且无可显示记录时“暂无可显示的作业”，并保留“部分内容未同步，结果可能不完整”。 | 不由空列表推断所有课程均无作业；空状态主文案。 | **需产品确认 Q3**。未绑定、全失败、无记录与部分结果必须分开；不编造“教师还没布置”等原因。 |
| HW-015 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:346` | `全部作业都交了` | 完整同步且已有作业记录时“暂无未交作业”；若部分内容失败，则写“暂未发现未交作业”，同时显示结果可能不完整。 | 不把当前结果的未交数为零扩大成对全部课程的提交保证；“未交”筛选空状态。 | **需产品确认 Q3**。此分支已有记录且筛选后为空，不能与完全没有记录的空状态共用同一结论；保留“全部”筛选。 |
| HW-016 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:355` | `同步一次看看，或者确认学习通里是否已加入课程。` | `同步作业，或到学习通确认是否已加入课程。` | 删除“看看”，保留两个实际可执行的检查方向；空状态辅助文案。 | 否。不把加入课程当作已确认原因，不添加跳转按钮。 |
| HW-017 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:406` | `截止时间未公布` | `课程名称未知` | 当前条件是课程名为空，和截止时间无关；作业行辅助状态。 | 否。不得因此隐藏已知截止时间；作业标题与真实课程名不改。 |
| HW-018 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:414` | `待公布` | `截止未知` | 与分组及概览统一，也不把未知原因解释成尚未公布；行尾状态。 | 否。条件仍为未交且截止时间无效；已交优先分支不变。 |
| HW-019 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:450` | `?` | 徽标：“未知”；读屏含义：“截止时间未知”。 | 问号不能独立说明哪个信息缺失；紧凑状态 + 无障碍文案。 | 否。对应截止时间无效，不解释成同步失败；不是一个新的操作。 |
| HW-021 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:452` | `过期` | `已过期` | 与分组和已有倒计时统一；徽标状态。 | 否。只说明已过截止时间，不增加“不能补交”等规则。 |
| HW-022 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:453` | `${(remain * 60).toInt()}分` | 剩余不足 1 分钟时“不足1分”；其余保留 `${(remain * 60).toInt()}分`。 | 避免正数剩余时间因取整显示“0分”；倒计时徽标。 | 否。只细分显示文本，不改变截止时刻、提醒档位或取整后的其他数值。 |
| HW-023 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:454` | `${remain.toInt()}h` | `${remain.toInt()}小时` | 中文界面不让用户自行识别 h；倒计时徽标。 | 否。仍按原小时整数展示；不提高精度，不新增时间承诺。 |
| HW-024 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:509` | `有 ${snapshot.errors.size} 门课程没同步成功` | `部分内容未同步，结果可能不完整` | 错误列表混有课程与通知错误，不能按课程计数；警告主文案。 | 否。保留现有最多两条用户可读原因；非空结果的部分失败警告不可被成功提示覆盖；全失败仍须独立处理，见 Q4。截止详情验证码目前被忽略，不属于此错误列表，见 Q4。 |
| HW-025 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:532` | `学习通通知 · ${snapshot.unreadNotices.size} 条未读` | `学习通通知预览 · ${snapshot.unreadNotices.size} 条未读` | 明确此处只是截断后的预览，避免误当完整通知列表/全文；分区标题。 | 否。最多显示前 5 条，正文先取 48 个字符再按两行显示；不承诺“最近 5 条”，不添加查看全文或标记已读操作。 |
| HW-026 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:543` | `上次同步 ${formatUpdatedAt(snapshot.syncedAt)} · 课程 ${snapshot.courseCount} 门` | `${formatUpdatedAt(snapshot.syncedAt)} · ${snapshot.courseCount} 门课程`；时间为空时省略它和前导分隔符。 | 格式化结果已有“更新”，避免“上次同步 HH:mm 更新”叠用；页尾辅助信息。 | 否。课程数是取得的课程列表数量，不是同步成功数；空快照导致元数据丢失另见 Q3，不能用假时间或假课程数补齐。 |

### 2.3 学习通登录页

| ID / 位置 | 可核对的原文 | 建议改写 | 理由 / 信息层级 | 确认与保留事实 |
| --- | --- | --- | --- | --- |
| LG-001 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkLoginScreen.kt:92` | `请填写学习通手机号或学号` | `输入学习通手机号或学号` | 去掉礼貌套话，直接说明要补什么；表单校验。 | 否。手机号/学号两种输入都保留，不改成只支持学号。 |
| LG-002 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkLoginScreen.kt:93` | `请填写学习通密码` | `输入学习通密码` | 简短、可执行；表单校验。 | 否。仍校验密码为空，不杜撰密码长度或格式要求。 |
| LG-003 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkLoginScreen.kt:100` | `学习通已连接` | `已登录学习通` | 准确确认完成的是登录，不是作业已同步；成功反馈。 | 否。不改变登录后回调，不增加同步已完成或提醒已开启承诺。 |
| LG-004 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkLoginScreen.kt:107` | `${e.userMessage}（$it）` | 主文案：对应的 `e.userMessage`。辅助文案：仅保留已确认的验证码等操作指引。删除（未经筛选的诊断详情、原始响应及技术错误拼接）。 | `debugDetail` 同时可能含技术响应和可执行原因，不能把整段当作用户文案，也不能盲删有用指引；错误主/辅助文案。 | **需产品确认 Q5**。验证码、账号限制等有效处理要求须保留；不新增诊断展开入口。 |
| LG-005 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkLoginScreen.kt:144` | `把作业截止时间搬到手机里` | `查看未交作业与截止时间` | 删除比喻，直接说明对象与用途；登录说明主文案。 | 否。不表示数据已同步，也不暗示在本应用完成或提交作业。 |
| LG-006 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkLoginScreen.kt:150` | `登录后自动整理未交作业，按截止时间排序并分档提醒。` | 主文案：“未交作业按截止时间排列。”辅助文案：“开启总提醒和作业提醒并允许通知后，按截止前 24 / 6 / 1 小时分档提醒，可能延迟；免打扰期间仅发送 1 小时档的加急提醒。” | 去掉“自动整理”的泛称，说清排序和提醒条件；用途主文案 + 必要辅助说明。 | 否。与 HW-010 统一；总提醒与作业提醒都必须开启，且通知可用。保留后台延迟可能、24 / 6 / 1 小时档位与免打扰条件，不保证每档必达，不增加设置/展开控件。 |
| LG-007 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkLoginScreen.kt:164` | `只读 · 账号密码仅在本机加密保存` | 主文案：“仅同步，不代提交，不改动学习通数据。”辅助文案：“账号仅在本机加密保存；开启‘记住密码’后，密码也仅在本机加密保存。” | 将“只读”翻译成实际边界，并说清密码保存取决于开关；操作边界 + 隐私辅助说明。 | 否。本机加密是影响输入密码决定的必要事实，不能当作无用技术细节删去；登录仍需向学习通验证，不改写成账号密码绝不传输。 |
| LG-008 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkLoginScreen.kt:201` | `会话过期后可自动续期` | `需要同步时，登录失效会尝试自动登录。` | 用用户能理解的“登录”替代“会话/续期”，且保留“尝试”的失败可能；开启记住密码的辅助说明。 | 否。仅在保存密码后可尝试；不是一到过期时刻就续期，也不保证验证码场景成功。 |
| LG-009 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkLoginScreen.kt:201` | `只保留账号，过期后需手动登录` | `不保存密码，登录失效后需手动登录。` | “只保留账号”遗漏仍保存登录状态的事实，用户真正需要知道的是不保存密码；关闭记住密码的辅助说明。 | 否。不暗示关闭后立即退出或清除当前登录状态；账号和会话信息仍可在本机保存。 |
| LG-010 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkLoginScreen.kt:235` | `需要图形验证码时，请先在浏览器登录一次学习通再重试。` | 若确认浏览器验证能解除该限制，改为“遇到图形验证码时，先在浏览器完成学习通验证，再重试登录。”未核实前保留原文待确认，不承诺验证后一定成功。 | 删去“请”和“一次”，把指引落到验证操作；异常情况辅助说明。 | **需产品确认 Q6**。当前没有浏览器会话导入或共享流程；不能擅自增加验证码输入框、浏览器按钮或保证自动接续登录。 |

## 3. 已清楚的文案与动态内容：逐文件保留说明

以下列出未进入改写清单的全部用户文案类别与关键分支；代码注释、日志、缓存键、深链值、包名、字体参数及纯分隔符不是可编辑的界面文案。动态来源的显示结构也已经审查，并非漏审。

### 3.1 TodayScreen.kt

| 位置 | 原文 / 来源 | 保留判断 |
| --- | --- | --- |
| `app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:265`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:268`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:273` | “今天”、`第 ${it.week} 周`、“提醒中心”；日期来自 `SemesterCalc.dateText`。 | 对象清楚；“提醒中心”是图标入口的可访问名称，不是缺失动作说明。保留日期/周次，不把未取得周次写成第 0 周。 |
| `app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:282`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:283` | “即将上课” / `距上课 $minutes 分钟`；课程名与可用地点用“ · ”连接。 | 紧迫性和对象清楚。只在总提醒、上课提醒均开启，且下一节进入设定提前区间时显示；不是所有时候都有提醒。 |
| `app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:307`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:327`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:348`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:365` | “今日课程”“生活”“洗浴”、`待办 · ${todos.size}`。 | 分区对象和数量清楚。待办仅有内容时出现；空列表不等于用户没有任何待办。 |
| `app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:332`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:335`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:336`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:338` | “—”、普通分支“电费”、`${it.kwh} 度`、“查看余额与用量”。 | 数值单位与现有去向清楚；占位不是零。低余量标签及空值问题另见 TH-002、TH-003。 |
| `app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:349`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:350` | `${it.idleNum} / ${it.totalNum}`、“查看洗浴区域”。 | 数值不改；TH-006 补充比例含义。没有证据说明区域为何为空，不能默认未绑定。 |
| `app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:376`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:377` | `todo.title`、`todo.subtitle`。 | 来源是 `TodoRepository` 聚合，不是本文件的静态文案；其内部模板不在本代理改写范围。评教确认提交、考试信息、低余量与作业倒计时中的事实不得在渲染处抹掉。 |
| `app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:430`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:432`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:433`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:447`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:448` | “正在上课”“今日课程已结束”“今日无课”。 | 各自指向不同状态，不能合并为一个“暂无课程”。`:432` / `:433` 虽参与状态计算，但空课程时不显示 HeroChip；主标题相应分支仍保留。若课程作息无法解析，不应把计算不出当前/下一节当成课程已结束，详见 Q2。 |
| `app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:445`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:485`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:489`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:499` | 课程名、地点、教师/节次与 `${it.start}–${it.end}`。 | 来源字段按实际值显示，不为静态措辞删改课程名；空字段不补编内容。 |
| `app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:505`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:506`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:526` | 兜底“正在上课”、`$it 后开始`、兜底“即将开始”、“查看本周课表”。 | 当前状态、时间方向和操作去向明确；不把读不到具体倒计时说成准确秒数。 |
| `app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:574`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:580` | 起止时间；无法取得开始时间时“—”，结束时间为空串。 | 不编造时间；时间轨已清除重复语义，课程卡读屏聚合完整时间信息。 |
| `app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:613`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:616`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:617`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:620`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:625`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:636` | 读屏聚合课程名、“正在上课”/“下一节”、`${it.start} 至 ${it.end}`、节次/地点/教师；动作“查看课程”；可见状态同词。 | 信息与可见内容一致；课程卡只有一个打开目标，不增加重复图标描述。装饰图标的 `contentDescription = null` 保留。 |
| `app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:643`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:653` | 课程名；节次与地点的“ · ”拼接。 | 不把动态课程内容改成静态短语；保留空字段过滤。 |
| `app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:706`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:707`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:708`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:721` | `%d 小时 %02d 分`、`%d 分钟`、“不足 1 分钟”、`距下课 %d 分钟` / “距下课不足 1 分钟”。 | 时间含义、临界值和方向清楚，保留原精度，不为统一字数而丢掉“不足”。 |

### 3.2 HomeworkScreen.kt

| 位置 | 原文 / 来源 | 保留判断 |
| --- | --- | --- |
| `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:110`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:126` | “还没有绑定学习通”“课程里还没有作业”。 | 这两个 `UiState.Empty.hint` 没有由本页直接渲染：未绑定走绑定卡，其他空状态走默认快照。列明已审，不当作另一个可见提示重复计数；真正可见空文案见 HW-014。 |
| `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:115`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:131` | “正在同步作业…”“作业已同步”。 | 操作与完成结果清楚。“作业已同步”仅在错误列表为空时使用，不能沿用到部分失败。 |
| `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:119`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:135`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:143`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:145`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:208` | 首条错误中的原因、`（$it）`、`e.userMessage` / `failed.message`。 | 动态错误来源不当作可直接改写的静态原文。保留对用户有用的原因；错误种类及结果分类问题见 Q4，不以截取后的首条原因概括全部失败。 |
| `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:163`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:166`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:177`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:213`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:263` | “学习通作业”“未绑定账号”“同步作业”“重新登录学习通”“绑定学习通账号”。 | 对象、状态与下一步明确；品牌保留。“绑定”指建立账号连接，“登录”是对应操作，不擅自全改成其他产品名称。 |
| `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:291`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:297`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:321`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:326` | 非空分支 `未交 ${pending.size} 项`；`${nearest.courseName} · ${nearest.title}`；规则返回的倒计时；`截止 ${XxtHomeworkRules.formatDeadline(nearest.deadlineAt)}`。 | 保留未交数、真实课程/作业、绝对时间和相对时间；原“最近”选取含过期未交作业，不推断其一定是未来截止。 |
| `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:333`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:335` | `progress`。 | 本页传入的可见同步文案来自 `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:115`，未接入仓库 `onProgress`；不能宣称已有逐课程实时进度。 |
| `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:347`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:357` | “这里还没有作业”“换个筛选条件试试。” | 目前不可达：`showAll` 时 `visible == items`，空列表已被第一分支捕获；未交筛选为空走第二分支。没有其他筛选条件，不建议把此占位文案套用于新增空状态，也不新增筛选。 |
| `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:451` | 第二个 `?`（`remain == null` 分支） | 当前保护分支不可达，不列为适用改写建议；仅在此说明中保留核查结果。 | 前一条件已处理未知截止；此保护分支不是当前可见情形。 | 不适用。`deadlineAt <= 0L` 已在前项返回；其余正截止时间的 `remainHours` 均有数值。 |
| `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:356` | `切到“全部”可以回看已交作业。` | 这是筛选空状态有用的下一步，不因一句话解释功能就删掉。 |
| `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:370`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:371`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:372`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:373`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:374`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:375` | “24 小时内”“3 天内”“更晚”“截止未知”“已过期”“已交”。 | 作业截止分组语境清楚；保留六种不同状态。未交先分截止未知/已过期/24 小时内/大于 24 至 72 小时/更晚；已交优先归入已交。 |
| `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:380`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:381`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:382`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:383`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:384`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:385`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:391` | 对应的分组键及 `$title · ${list.size}`。 | 与桶名是同一组词，非另一个可见控件；数量和分组规则不改。 |
| `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:403`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:405`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:407`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:413`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:415`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:449`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:455` | 作业标题、`${item.courseName} · ${item.status}`、课程名、“已交”、格式化截止时间、徽标“已交”、`${(remain / 24).toInt()}天`。 | 保留服务端原始状态作为辅助信息，不把“待批阅”改成“已批阅”；已交状态优先于截止未知或过期。 |
| `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:495`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:500` | `未交 ${snapshot.pendingCount}`、`全部 ${snapshot.items.size}`。 | 这是筛选选项，不是提交按钮，不为满足“按钮动词”改成生硬长句；计数仅对应当前快照。 |
| `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:510` | `snapshot.errors.take(2).joinToString("；")`。 | 保留真实课程名和用户可读错误；当前最多显示两条，不代表只发生两次失败，错误总数也不等于失败课程数。 |
| `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:555`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:556`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:565`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:578` | 通知标题、发送人/发布时间/正文预览、“未读”、日期格式 `MM-dd HH:mm`。 | 不删改通知正文或模拟已读；格式无效的时间不猜测。未读来自服务端，当前行没有打开全文或标为已读的动作；“预览”不增加这些能力。 |

不可达登记项（保留追溯，不计入适用建议数）：

| ID / 位置 | 原文 | 核验结果 |
| --- | --- | --- |
| HW-020 · `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:451` | `?` | 不适用：`remain == null` 保护分支当前不可达。前一条件已对 `deadlineAt <= 0L` 返回，其他正截止时间的 `remainHours` 返回数值。保留登记用于验收追溯，不提出界面改写建议。 |

### 3.3 HomeworkLoginScreen.kt

| 位置 | 原文 / 来源 | 保留判断 |
| --- | --- | --- |
| `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkLoginScreen.kt:110`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkLoginScreen.kt:118` | `登录失败：${e.userFacingMessage()}`、“登录学习通”。 | 失败前缀提供操作对象，动态函数提供用户可读原因；不为缩短而让未知错误只剩“操作失败”。页面标题直接清楚。 |
| `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkLoginScreen.kt:135` | “欢迎”“教务”“学习通”“洗浴”“电费”。 | 现有初始化五步骤标签；不是五个 Tab，不替换成“今天/课表/教务/生活/我的”。品牌/功能映射不擅自更名。 |
| `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkLoginScreen.kt:174`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkLoginScreen.kt:182` | “手机号或学号”“学习通密码”。 | 持续标签能说明要填什么，不添加未经证实的示例账号或密码规则。 |
| `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkLoginScreen.kt:191` | “隐藏密码” / “显示密码”。 | 描述点击后的动作，与当前可见状态切换相符；装饰性账号/锁图标不重复播报。 |
| `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkLoginScreen.kt:200` | “记住密码”。 | 开关对象明确；后果由 LG-008、LG-009 说明，不擅自改成范围更大的“自动登录”开关。 |
| `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkLoginScreen.kt:207` | `error`。 | 展示经过校验/错误处理得到的实际消息；没有凭空新增错误类型。诊断拼接问题单列 LG-004。 |
| `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkLoginScreen.kt:223`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkLoginScreen.kt:230` | “正在登录…” / “登录学习通”、“稍后绑定”。 | 按钮动词、进行态和跳过后果清楚；“稍后绑定”只在现有 `onSkip` 提供时显示，不添加跳过路径。 |

## 4. 必须保留的关键事实

1. 学习通仅同步课程作业与通知，不答题、不代提交、不改动学习通数据。“仅同步”不能改成“自动完成作业”。依据：`app/src/main/java/com/union/campus/domain/XxtHomework.kt:14` 及现有登录/绑定说明。
2. 默认提醒档位是截止前 **24 / 6 / 1 小时**；仅对未交、有有效截止时间、未过期且进入对应档位的作业生成截止提醒，同一档去重。依据：`app/src/main/java/com/union/campus/domain/XxtHomework.kt:93`、`app/src/main/java/com/union/campus/domain/XxtHomework.kt:183`。
3. 总提醒与作业提醒必须开启，还需要通知可用；后台调度可能延迟，不能承诺准点或每档必达。免打扰期间仅发送 1 小时档加急提醒。依据：`app/src/main/java/com/union/campus/work/XxtHomeworkWorker.kt:25`、`app/src/main/java/com/union/campus/work/XxtHomeworkWorker.kt:50`、`app/src/main/java/com/union/campus/work/XxtHomeworkWorker.kt:75`、`app/src/main/java/com/union/campus/work/UnionNotifications.kt:102`。报告不把“每 2 小时调度”这种实现细节放入主文案。
4. 未绑定、尚未同步、同步完整但无作业、没有未交作业、筛选为空、部分失败、全失败是不同状态；不能用一句“都交了”或“暂无数据”代替。当前数据流不足处只能先确认，不能从文案臆造原因。
5. `errors` 可能包含课程列表为空的提示、逐门课程作业列表错误及通知错误；错误条数不能用作失败课程数，`allFailed` 判定也需核实。截止详情错误通常在 `fillDetails` 中被忽略：仓库检查 `e.userMessage` 是否含验证码，但客户端把验证码说明放在 `debugDetail`，通用 `userMessage` 不含该词，条件不成立，所以该错误不会加入 `errors`。依据：`app/src/main/java/com/union/campus/data/repo/XxtRepository.kt:175`、`app/src/main/java/com/union/campus/data/repo/XxtRepository.kt:186`、`app/src/main/java/com/union/campus/data/repo/XxtRepository.kt:251`、`app/src/main/java/com/union/campus/data/repo/XxtRepository.kt:254`、`app/src/main/java/com/union/campus/data/repo/XxtRepository.kt:259`、`app/src/main/java/com/union/campus/data/repo/XxtRepository.kt:291`、`app/src/main/java/com/union/campus/data/remote/xxt/XxtClient.kt:169`、`app/src/main/java/com/union/campus/data/remote/xxt/XxtClient.kt:173`。
6. 截止时间无效或未读到不等于尚未公布；课程名为空与截止时间无关。未知、已过期和已交必须区分；过期不等于不能补交。依据：`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:368`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:404`。
7. 未交定义来自快照中 `!done`；已交判定覆盖“已提交/待批阅”等多个原始状态，不能把已交都改成已批阅。依据：`app/src/main/java/com/union/campus/domain/XxtHomework.kt:68`、`app/src/main/java/com/union/campus/domain/XxtHomework.kt:89`。
8. 不记住密码时仍保存账号及登录会话，密码不保存；记住密码时密码也在本机加密保存，仅在需要访问且登录失效时尝试自动登录。不能写成不保存任何信息或永久登录。依据：`app/src/main/java/com/union/campus/data/repo/XxtRepository.kt:98`、`app/src/main/java/com/union/campus/data/repo/XxtRepository.kt:131`、`app/src/main/java/com/union/campus/data/store/CredentialStore.kt:73`。
9. 通知行是预览：最多前 5 条，正文先取 48 个字符、最终最多两行，未读数来自当前快照；不新增全文跳转、已读写回或分享。依据：`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:530`、`app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:553`。
10. 课程数是获取到的课程数，不是成功同步数；`formatUpdatedAt` 已带“更新”，时间为 0 返回空串。不得制造同步时间或把空快照的 0 当作真实同步结论。依据：`app/src/main/java/com/union/campus/data/repo/XxtRepository.kt:223`、`app/src/main/java/com/union/campus/ui/common/UiState.kt:60`。
11. 电费卡仍以“度”展示余量，低余量取用户阈值；可用天数根据用量估算，缺值“—”不等于零。洗浴是空闲数/总数及排队人数，不能改成排队分钟数。依据：`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:332`、`app/src/main/java/com/union/campus/ui/screens/life/LifeScreen.kt:178`。
12. 今天页的上课提醒受总开关、上课提醒开关和提前分钟设置约束；课程卡保留起止时间、教师、地点、节次及“查看课程”读屏动作。依据：`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:220`、`app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:613`。
13. 本轮不更名“学习通”“电费”“洗浴”或“凭证中心”。如后续账号提示需要路径，使用现有“我的 → 凭证中心”，不添加虚构导航。“凭证中心”若要更名，应另行产品确认，不作为本轮直接改写。

## 5. 需产品确认的问题

| 问题 | 对应建议 | 需要确认的具体内容 |
| --- | --- | --- |
| Q1 课程数量口径 | TH-001 | 今天的数量是一次课程安排还是教学节次数？若按 `todayCells.size` 计数，是否统一用“次课”？不改现有计数算法。 |
| Q2 今天页缺失状态 | TH-003、TH-005、TH-009 | 是否能取得真实的绑定、首次未查询/未同步、正常无结果和加载失败状态？余额/区域/课表的空值目前无法区分这些原因。另需确认作息无法解析时，是否会错误显示“今日课程已结束”。没有证据前不写特定原因。 |
| Q3 作业空结果与完整性 | HW-011、HW-014、HW-015 | 空结果为何不保留课程数、错误及同步时间的快照？完整无作业、尚未同步、部分失败、已有记录但没有未交，应分别采用什么真实状态？不能只替换“都交了”而继续丢失完整性信息。 |
| Q4 同步结果分类 | HW-002 | `errors` 中课程列表为空提示、逐门课程作业列表错误和通知错误能否区分？截止详情验证码目前因 `debugDetail` 与 `userMessage` 不匹配而被忽略，不是 `errors` 来源。课程失败数按什么真实口径计算？现有 `errors.size >= courseCount` 不能可靠判断全课程失败。全部失败应留在失败态；部分失败须显示结果可能不完整。HW-024 可先删除不实课程计数，但不能解决分类问题。 |
| Q5 登录错误详情 | LG-004 | 哪些服务端提示（验证码、账号限制等）确实是用户必须知道的操作要求？建立确认过的用户文案后，才可移除原始响应/JSON/HTTP 等诊断拼接，避免连同有效原因一起删掉。 |
| Q6 浏览器验证码指引 | LG-010 | 以浏览器完成学习通验证，是否能解除此客户端的账号/设备限制？客户端不共享浏览器会话，现有代码不足以证明该办法必定有效；需在真实验证码场景验证。 |

## 6. 最普遍的 3 个问题

1. **用空结果推断事实。** “作业都交了”“截止时间还没公布”“课表未同步”分别把结果缺失解释成提交完成、教师未公布或从未同步；真正原因可能是未获取、部分失败或状态信息已丢失。
2. **重复展示压缩有效信息。** 页头、概览、筛选反复显示未交数，概览和页尾重复同步时间；错误正文再说“请重试”，而现有按钮已提供下一步。保留筛选与关键状态，删除重复解释。
3. **用泛称、营销或实现词代替用户含义。** “一眼看完”“搬到手机里”“未拉到”“会话续期”“?”“h”需要用户自行翻译；“同步完成”与错误课程计数又容易淡化不完整结果。改成实际对象、动作与已知条件。

## 7. 3 条禁用 / 慎用表达候选

1. **慎用“全部 / 都 / 已完成同步”。** 只有结果范围与完整性已被验证时才能作全称判断；部分失败使用“部分内容未同步，结果可能不完整”，全失败明确写失败。
2. **慎用“还没公布 / 未同步 / 自动续期 / 即可 / 准时”。** 不从未知结果猜原因，不保证自动恢复或准点提醒。使用“截止未知”“尝试自动登录”，并保留 24 / 6 / 1 小时档位及后台、权限、免打扰条件。
3. **禁用营销套话和未经筛选的实现表达。** 不使用“一眼看完”“搬到手机里”“未拉到”、原始诊断括号或无意义问号；常规提示省略“请”“看看”，改用“输入”“同步”“查看”等具体动作。影响隐私与决策的“本机加密保存”不在删减之列。
