---
title: Study 模块 UI 文案审查
date: 2026-12-01
status: 已完成
tags:
  - 审计
---

# Study 模块 UI 文案审查

- 基线：`ec7e5524f37417b45252ae4677941680d7f2a89f`。本报告只提供建议，不修改应用源码；未构建、测试、提交或推送；`docs/前端文本审计.csv` 未覆盖。
- 覆盖 `app/src/main/java/com/union/campus/ui/screens/study/` 下 9 个负责文件，逐行阅读全部 3973 行。包含按钮、标题、辅助、错误、空态、状态、读屏、分享和日历文本。相对路径均从仓库根目录起；行号按基线。
- JSON 保存逐项完整原文、事实依据、确认问题与保留事实。本表列出全部 76 项，短写原因/层级及是否确认；不确定处不假设答案。相同项合并，全部位置列明。表中 `—` 表示暂无确认条件。
- 项目约束：固定五 Tab 为今天/课表/教务/生活/我的；凭证入口沿用“凭证中心”；按钮保持单行。选课只做预览，评教保持原生，不加外跳；课表不增作息横幅、底部 S/J 说明或找空教室入口。服务端课程、通知和问卷正文保留。

## 1. 全量文件清单与保留情况

| 相对路径 | 已读范围 | 保留内容／边界 |
| --- | --- | --- |
| `app/src/main/java/com/union/campus/ui/screens/study/AcademicsScreen.kt` | 1–376 | 保留教务、常用入口、成绩查询、考试安排、学籍档案、教材确认、通知标题/日期/来源。学习通未绑定、无快照、空待办、截止及同步失败分别辨明。 |
| `app/src/main/java/com/union/campus/ui/screens/study/TimetableScreen.kt` | 1–880 | 保留上一周、下一周、本周、返回本周、周次、课程、教师、节次和休息时间；不加限制明确禁止的横幅/底部说明/找空教室按钮。 |
| `app/src/main/java/com/union/campus/ui/screens/study/TimetableSettingsScreen.kt` | 1–253 | 保留学期、跟随教务、教学楼作息、其余节次及实际时刻。共享选择器只核对调用参数，不冒称已全量审查范围外组件。 |
| `app/src/main/java/com/union/campus/ui/screens/study/GradesScreen.kt` | 1–769 | 保留成绩、有效/原始成绩、刷新、学期、缓存/失败/正常空列表的区别，保留教务课程成绩原值。汇总换算、统计范围另核实。 |
| `app/src/main/java/com/union/campus/ui/screens/study/DetailScreens.kt` | 1–478 | 保留课程信息、课程说明、考试原值、座位号、分数条件和服务端正文；核对冲突、提醒、复制、日历动作。 |
| `app/src/main/java/com/union/campus/ui/screens/study/RouteWrappers.kt` | 1–80 | 保留登录、用户错误消息、加载和刷新分支；无建议改动的字面文案。数据状态逻辑不冒充文案改写。 |
| `app/src/main/java/com/union/campus/ui/screens/study/CourseSelectScreen.kt` | 1–207 | 保留可选课程、课程信息、单选语义及返回；当前只可预览，不可提交。 |
| `app/src/main/java/com/union/campus/ui/screens/study/AffairsScreens.kt` | 1–414 | 保留教材、数量/费用原值、学籍字段、脱敏、通知和家庭信息当前状态；核对确认及入口承诺。 |
| `app/src/main/java/com/union/campus/ui/screens/study/EvaluationScreen.kt` | 1–516 | 保留原生评教、课程/问卷状态、四类必答、题目正文、通常无法修改、单次提交、结果不明先核对并防重复。 |

## 2. 全部改写对照

`确认`列的 Q 编号对应 JSON `productQuestions` 中的问题。辅助主/辅均是方案，不假装现有文案已有展开内容；需拆状态的条目不得用一条静态文字覆盖所有分支。

| ID | 原文 | 相对位置（文件名:行号） | 建议改写 | 理由／层级 | 确认 |
| --- | --- | --- | --- | --- | --- |
| ST-001 | 请在「我的 → 凭证中心」重新登录 | GradesScreen.kt:329；CourseSelectScreen.kt:124；DetailScreens.kt:355 | 到「我的 → 凭证中心」重新登录教务 | 删除套话；认证失效辅助 | — |
| ST-002 | 本周 $courseCount 节课 | AcademicsScreen.kt:130 | 按实际统计口径写“本周 $courseCount 次课”；如统计节次则先重算 | 目前计课程安排格，不等于节数；统计摘要 | Q01 |
| ST-003 | 选课 | AcademicsScreen.kt:202；AffairsScreens.kt:188；CourseSelectScreen.kt:108 | 选课预览 | 入口/标题不应暗示可提交选课 | — |
| ST-004 | 异动、免修、预约与问卷 | AcademicsScreen.kt:254 | 学籍、教材、评价与通知 | 摘要只列核实能力；事务入口另见 ST-054–057 | Q09 |
| ST-005 | 登录学习通后同步课程作业与通知 | AcademicsScreen.kt:293；使用于 :92、:110、:115、:301–302 | 未登录：登录学习通后同步作业与通知；已登录无快照：同步后查看作业与通知；失败：作业与通知读取失败 | 未绑定、未同步、读取失败需拆分状态辅助 | — |
| ST-006 | 作业已全部提交 · 只读同步 | AcademicsScreen.kt:304 | 上次同步无未交作业 · 仅供查看 | 空待办不能证明全部提交；状态辅助 | — |
| ST-007 | 未交 ${pending.size} 条作业 · 最近截止 ${deadlineText(nearest.deadlineAt)} | AcademicsScreen.kt:309 | 未交 ${pending.size} 条作业 · 最早截止 ${deadlineText(nearest.deadlineAt)} | 代码取最小截止且不排除过期；状态辅助 | — |
| ST-008 | 课程表 | TimetableScreen.kt:246 | 课表 | 统一 Tab 术语；页面标题 | — |
| ST-009 | 课程表设置 | TimetableScreen.kt:255；TimetableSettingsScreen.kt:91 | 课表设置 | 标题/读屏术语统一 | — |
| ST-010 | 请在「我的 → 凭证中心」登录教务以同步课表 | TimetableScreen.kt:296 | 到「我的 → 凭证中心」登录教务后同步课表 | 删除套话；未登录辅助 | — |
| ST-011 | ${it.format(fmt)} - ${it.plusDays(4).format(fmt)} | TimetableScreen.kt:222 | 日期范围随最后显示日计算，使用 `dayCount - 1` 天 | 周末有课可显示 6/7 日，当前日期范围固定到周五；日期辅助 | — |
| ST-012 | 课表加载中 | TimetableScreen.kt:419 | 请求中保留加载态；结束无数据后按实际原因显示失败/未登录/未取得，并补重试状态 | 异常被吞；不能永远转圈或把旧周当成功；加载/空态 | Q02 |
| ST-013 | 地点 $it | TimetableScreen.kt:686 | 读屏用完整 `cell.location`，合并星期、非空教师；可见缩写不变 | 清空子语义后当前只读缩写，丢楼名/线上说明；读屏 | — |
| ST-014 | 登录教务后选择学期。当前：$activeSemesterLabel | TimetableSettingsScreen.kt:110 | 仅未登录提示登录；已登录但无列表提示暂未获取学期列表 | 空列表同时覆盖登录与加载失败；空态辅助 | — |
| ST-015 | 第 3、4 节见上方 · 午休 $sEnd4 / $jEnd4 起 | TimetableSettingsScreen.kt:183 | 午休开始：S1–S6、J7 为 $sEnd4；J1–J6 为 $jEnd4 | 补清时间所属楼栋，删除显而易见的“见上方”；必要辅助只留设置页 | — |
| ST-016 | 登录已失效，显示的是上次缓存 | GradesScreen.kt:219 | 登录已失效，显示上次成绩。重新登录后更新。 | 用用户语言讲缓存结果和下一步；刷新反馈 | — |
| ST-017 | 分享 | GradesScreen.kt:297；DetailScreens.kt:246 | 复制成绩 | 真实动作只是写剪贴板；图标操作/读屏 | — |
| ST-018 | 成绩为客户端估算，以教务系统为准 | GradesScreen.kt:499 | 主：统计仅供参考，以教务为准。辅：成绩来自教务，汇总绩点、统计学分和加权平均由本应用计算。 | 区分教务原值与本地汇总；主辅放统计旁 | Q03 |
| ST-019 | ${summary.excludedCount} 门未计入绩点 | GradesScreen.kt:501 | ${summary.excludedCount} 门成绩无法折算，未计入汇总绩点；另说明缺学分课程也不参与加权但不计入此数 | 计数只覆盖无法折算值；统计辅助 | — |
| ST-020 | 学分 | GradesScreen.kt:519 | 统计学分 | 可能含不及格课程，不等于已获学分；统计标签 | — |
| ST-021 | 门 | GradesScreen.kt:520 | 可折算课程 | 非列表全部课程数；统计标签 | — |
| ST-022 | 门优秀 | GradesScreen.kt:521 | 其中优秀 | 明确该数属于可折算子集；统计标签 | — |
| ST-023 | 补考 | GradesScreen.kt:616 | 无可靠来源时移除推断；如展示对照，只写原始未及格 | 原始/有效差异不能证明补考成功；状态标签 | Q04 |
| ST-024 | 补考通过 | GradesScreen.kt:612 | 同步移除成功推断；如保留对照则读原始成绩未及格 | Unknown 不等于通过；读屏语义 | Q04 |
| ST-025 | if (category.contains("任选")) "选修" else "必修" | GradesScreen.kt:719 | 未确认前按教务原类别分组；空值“课程性质未提供” | 非任选不必然都是必修；本地分组规则 | Q05 |
| ST-026 | ${band.label} ${String.format(Locale.ROOT, "%.1f", credits)} | GradesScreen.kt:663 | ${band.label} ${String.format(Locale.ROOT, "%.1f", credits)} 学分 | 条形按学分计，不是门数或百分比；图例/读屏 | — |
| ST-027 | `GPA ${summary?.gpa ?: "—"} · 加权平均 ${summary?.weightedAverage ?: "—"}` | GradesScreen.kt:756 | `汇总绩点 ${summary?.gpa ?: "—"} · 加权平均分 ${summary?.weightedAverage ?: "—"}（本应用计算，以教务为准）` | 复制到应用外仍带计算边界；复制辅助 | — |
| ST-028 | ${it.courseName}: ${it.score} 分 / ${it.credits} 学分 | GradesScreen.kt:757 | ${it.courseName}：成绩 ${it.score} · ${it.credits} 学分 | 兼容等级/缺考文本；复制正文 | — |
| ST-029 | ${grade.courseName}: ${grade.score} 分 / ${grade.credits} 学分（学号已隐藏）— 来自 郑财校园 | DetailScreens.kt:248 | ${grade.courseName}：成绩 ${grade.score} · ${grade.credits} 学分（不含学号）— 来自 郑财校园 | 不强加“分”，准确说明仅不含学号；复制/隐私 | — |
| ST-030 | ${grade.score} 分 · ${grade.gpa.ifBlank { "—" }} 绩点 · ${grade.credits.ifBlank { "?" }} 学分 | DetailScreens.kt:270 | 成绩 ${grade.score.ifBlank { "未提供" }} · 绩点 ${grade.gpa.ifBlank { "未提供" }} · 学分 ${grade.credits.ifBlank { "未提供" }} | 适配文字成绩；缺失不推断为 0；主摘要 | — |
| ST-031 | 本学期 | DetailScreens.kt:145 | 上课周次未提供 | weeks 缺失不等于整学期上课；状态辅助 | — |
| ST-032 | 来自教务课表，课程颜色与课表一致 | DetailScreens.kt:171 | 来自教务课表 | 保留来源，删可见配色说明；不删课程 note | — |
| ST-033 | 查看同班课表 | DetailScreens.kt:188 | 查看课表 | 实际只返回课表 Tab；主按钮 | — |
| ST-034 | 加入日历 | DetailScreens.kt:197、407、473 | 在日历中创建；新增必要辅助：打开日历后填日期、时间并保存。批量操作先确认方案 | 只传标题/描述，没有时间或保存保证；按钮/必要辅助 | Q06 |
| ST-035 | ${cell.weeks} ${cell.sections} ${cell.location} | DetailScreens.kt:192 | 周次：${cell.weeks}\n节次：${cell.sections}\n地点：${cell.location} | 仅描述字段加标签，不代表日历日期已设；日历描述 | — |
| ST-036 | ${it.time} ${it.location} ${it.seatNo} | DetailScreens.kt:401 | 考试时间：${it.time}\n地点：${it.location}\n座位号：${it.seatNo} | 补字段标签，空座位不编造；日历描述 | — |
| ST-037 | ${exam.time} ${exam.location} ${exam.seatNo} | DetailScreens.kt:468 | 考试时间：${exam.time}\n地点：${exam.location}\n座位号：${exam.seatNo} | 与列表同序，不冒称事件时间已设；日历描述 | — |
| ST-038 | 补考或重修申请请查看教务事务 | DetailScreens.kt:284 | 补考或重修安排以教务通知为准；核实入口后再给申请操作 | 当前事务无该办理流程；低分风险辅助 | Q07 |
| ST-039 | 考试安排未发布 | DetailScreens.kt:360 | 暂无考试安排 | 空列表不证明学校未发布；正常空态 | — |
| ST-040 | 考试安排通常在考前 2–4 周发布 | DetailScreens.kt:361 | 删除固定发布时间；仅有学校依据时再说明 | 无发布时间字段；空态辅助/删除 | Q08 |
| ST-041 | 「${a.courseName}」与「${b.courseName}」时间重叠， | DetailScreens.kt:420 | 只在有效且相同的时间提示时间相同并请向教务确认；待定不判冲突 | 目前只做字符串相等，非区间检测；风险提示主辅 | Q10 |
| ST-042 | 已设考前 7 天、1 天、2 小时提醒，可在提醒中心关闭 | DetailScreens.kt:465 | 移除无依据声明；接真实开关、权限和逐场状态后按实际显示 | 待办不等于系统通知已调度；提醒状态 | Q11 |
| ST-043 | 考试性质 | DetailScreens.kt:458 | note 为混合来源时称考试备注；确认字段后才称性质 | bz/ksxz/note 语义不一；字段标签 | Q12 |
| ST-044 | 确认领取 | AffairsScreens.kt:94 | 确认领取教材 | 标题点明对象；确认弹窗 | — |
| ST-045 | 确认领取《${target.bookName}》？结果以教务为准。 | AffairsScreens.kt:95 | 确认领取《${target.bookName}》？将向教务提交领取确认，结果以教务记录为准；已核实费用/撤销后果应确认前写明 | 写操作有业务后果，现无成功校验；风险正文 | Q13 |
| ST-046 | 确认 | AffairsScreens.kt:96 | 确认领取 | 具体危险操作按钮 | — |
| ST-047 | 确认请求已发送，请核对教务记录 | AffairsScreens.kt:104 | 领取确认已发送，核对教务记录中的确认状态。 | 只说发送，不伪称成功；结果辅助 | — |
| ST-048 | 确认失败，请重试 | AffairsScreens.kt:109 | 明确失败时先核对再试；结果不明时先核对，避免重复确认。需按状态拆开 | 失败/未知不可混同；写操作恢复 | Q13 |
| ST-049 | 结果 | AffairsScreens.kt:120 | 教材领取结果 | 对象明确，不预判成功；结果标题 | — |
| ST-050 | 确定 | AffairsScreens.kt:120、250；EvaluationScreen.kt:208 | 关闭 | 这三处只关闭结果弹窗，不是业务提交 | — |
| ST-051 | 已确认 · ${t.count} 本 · ¥ ${t.price.ifBlank { "待结算" }} | AffairsScreens.kt:141 | 《${t.bookName}》 · 已确认 · ${t.count} 本 · 空金额写金额未提供 | 保留书名；未知金额不等于待结算 | — |
| ST-052 | 《${t.bookName}》 · ${t.count} 本 · ¥ ${t.price.ifBlank { "待结算" }} | AffairsScreens.kt:142 | 《${t.bookName}》 · ${t.count} 本 · 空金额写金额未提供 | 金额空值不推断结算状态 | — |
| ST-053 | if (total > 0) "本学期合计 ¥ %.2f".format(total) else "本学期合计待结算" | AffairsScreens.kt:156 | 核实金额范围/总额后再合计；部分缺失说明不完整；真实零与不可用分开 | 未确认单价/总额且错误地把非正值当待结算；金额口径 | Q14 |
| ST-054 | `"学籍异动" to ("申请、取消与进度（以教务为准）" to Icons.Rounded.SwapHoriz)` | AffairsScreens.kt:186 | 当前到通知页则合并/隐藏；有真实流程再列申请/取消/进度 | 入口不承诺未实现流程 | Q09 |
| ST-055 | `"免修申请" to ("流程与材料" to Icons.Rounded.Assignment)` | AffairsScreens.kt:187 | 当前到通用通知页则移除/合并；真实免修材料页接入后再恢复 | 入口不承诺未实现流程 | Q09 |
| ST-056 | `"教室预约" to ("可预约教室与我的预约" to Icons.Rounded.MeetingRoom)` | AffairsScreens.kt:190 | 若实际为空教室查询，改为空教室查询并移除预约承诺 | 查询不等于预约写入 | Q09 |
| ST-057 | `"问卷与评价" to ("待填问卷、班主任评价" to Icons.Rounded.RateReview)` | AffairsScreens.kt:191 | 改教学评价；通用问卷/班主任评价有真实来源再列 | 实际为原生课程评教 | Q09 |
| ST-058 | 已脱敏 · 仅本人可见 | AffairsScreens.kt:278 | 缺失写身份证信息未提供；仅显示经核实遮罩；核实权限后再说仅本人可见，并修正上游缺失状态 | 隐私承诺与遮罩规则必须有据，不能泄露短值 | Q15 |
| ST-059 | 家庭信息来自教务系统，仅供查看。 | AffairsScreens.kt:282 | 暂不提供家庭信息查看；接入真实资料后再说明来源/权限 | 当前点击只赋固定文本，无家庭资料请求 | Q16 |
| ST-060 | 查看家庭信息 | AffairsScreens.kt:287 | 接入数据前移除按钮或显示不可用状态 | 当前不是查看资料操作 | Q16 |
| ST-061 | 完整正文见教务网页 | AffairsScreens.kt:381 | 暂未获取到通知正文 | 未验证网页入口及完整正文；通知正文为空态 | — |
| ST-062 | 暂无数据 | AffairsScreens.kt:411 | 按页面及状态分别显示未登录、空教材记录、空通知；失败/加载独立 | 通用空态混淆对象和状态 | — |
| ST-063 | 请先绑定教务账号 | EvaluationScreen.kt:106 | 主：登录教务后查看教学评价。辅：到「我的 → 凭证中心」登录教务 | 删除套话，提供现有入口；未登录主辅 | — |
| ST-064 | 评价已提交，教务已返回成功结果。 | EvaluationScreen.kt:173 | 评价已提交。 | 删除重复回执解释；仅业务成功时显示 | — |
| ST-065 | 评价已提交；列表刷新失败，请重新打开评教列表核对状态。 | EvaluationScreen.kt:177 | 评价已提交，列表更新失败。重新打开评教列表核对状态。 | 分清提交成功与刷新失败，不提示重复提交 | — |
| ST-066 | 提交状态暂无法确认。请刷新待评列表核对，避免直接重复提交。 | EvaluationScreen.kt:183 | 提交结果未确认。先刷新评教列表核对，避免重复提交。 | 保留未知状态和防重复；术语统一 | — |
| ST-067 | 提交状态暂无法确认（${e.userMessage}）。请刷新待评列表核对，避免直接重复提交。 | EvaluationScreen.kt:190 | 提交结果未确认（${e.userMessage}）。先刷新评教列表核对，避免重复提交。 | 保留错误原因及未知状态 | — |
| ST-068 | 上次提交结果未确认，请先回到列表刷新状态，不要直接重复提交。 | EvaluationScreen.kt:354 | 上次提交结果未确认。先刷新评教列表核对，避免重复提交。 | 保留核对顺序和风险；表单内门禁 | — |
| ST-069 | 刷新待评列表 | EvaluationScreen.kt:364 | 刷新评教列表 | 列表含待评与可查看课程；恢复按钮 | — |
| ST-070 | 当前没有可评或可查看的课程 | EvaluationScreen.kt:244 | 删除，保留主文案“暂无评教课程” | 辅助重复主态 | — |
| ST-071 | 教务未返回评价题目 | EvaluationScreen.kt:327 | 暂未获取到评价题目 | 不推断服务端未发布或未返回 | — |
| ST-072 | 请稍后刷新评教列表 | EvaluationScreen.kt:327 | 返回评教列表后重新打开问卷 | 用现有可执行路径替代不存在的刷新动作 | — |
| ST-073 | 此课程已提交或当前不可修改。 | EvaluationScreen.kt:346 | 当前不可修改评价；仅状态明确时另标已提交 | 不把任意非可编辑状态称为已提交 | Q17 |
| ST-074 | 提交后通常无法修改，请核对全部选项。 | EvaluationScreen.kt:375 | 提交后通常无法修改，提交前核对全部答案。 | 保留风险语气；答案涵盖评分与问答 | — |
| ST-075 | 请输入评价内容 | EvaluationScreen.kt:485 | 评价内容 | 标签说对象，必答标识保持 | — |
| ST-076 | 暂不支持的题型（${question.typeCode.ifBlank { "未知" }}），为避免丢题，已禁用提交。 | EvaluationScreen.kt:493 | 此问卷含暂不支持的题型，无法提交评价。 | 不暴露编码；未知题型仍阻止提交 | — |

## 3. 关键事实与产品确认

- 成绩原值来自教务；应用只计算汇总绩点、统计学分和加权平均。`GradeScale.kt:48–105` 优先教务绩点，缺失才折算；无法折算项排除；缺学分不参与加权；加权平均只统计数值成绩。数值换算表是否为学校正式口径见 Q03。
- 考试空列表不等于学校未发布；考前 2–4 周无来源。已核实考试提醒聚合到待办，但详情中“已设 7 天/1 天/2 小时”没有逐场调度、权限或状态读取证据。
- 评教必须原生完成：单选、评分、多选、问答均必答；未知题型阻止提交。提交后通常无法修改，不强化为绝对不可修改。一次提交；结果不明先刷新评教列表核对，避免直接重复。
- 教材确认向教务发起写操作，但代码未检查业务成功回执；保留教材对象与核对记录，不编造费用、撤销或成功事实。身份证继续脱敏；缺失不等于已脱敏，“仅本人可见”需权限依据。
- 选课仅预览；不加提交或外跳按钮。课程、通知和问卷服务端正文原样保留。日历只启动创建页并传标题/描述，不证明预填时间或保存成功；成绩“分享”实际是复制。

产品问题清单：

1. Q01：首页统计安排次数还是节次数？
2. Q02：课表加载/切周失败如何保留旧数据、提示与重试？
3. Q03：绩点换算表及统计口径是否获学校确认？
4. Q04：是否有补考来源与通过字段？
5. Q05：课程性质如何映射为必修、选修？
6. Q06：日历是草稿还是保存事件，批量如何处理，能否预填时间？
7. Q07：补考/重修实际办理入口与条件是什么？
8. Q08：2–4 周考试发布时间是否有现行正式依据？
9. Q09：异动、免修、预约、通用问卷及班主任评价哪些真实可用？
10. Q10：考试冲突的有效时间格式与判定口径是什么？
11. Q11：考试提醒的真实档位、逐场状态和权限证据是什么？
12. Q12：考试行要展示性质还是备注，字段语义是什么？
13. Q13：教材领取的业务含义、费用/撤销与结果不明重试规则是什么？
14. Q14：教材金额是单价还是总额，是否乘数量、按学期计算？
15. Q15：身份证遮罩规则及“仅本人可见”的访问控制依据是什么？
16. Q16：家庭信息是否接入真实资料，现有占位入口如何处置？
17. Q17：评教状态码如何区分已提交、关闭、不可编辑与未知？
18. Q18：学籍状态缺失能否显示“在读”，还是应显示未提供？此为范围外解析层问题，仅联动确认，不计入改写条目。

## 4. 三项普遍问题

1. **用空值或默认值推断强状态**：未发布、已提醒、全部提交、补考通过都需可靠状态或回执；未登录、未同步、失败、正常空列表、未知、成功不得合并。
2. **入口和按钮超出实际动作**：分享实际是复制；“同班课表”实际返回课表；异动/免修实际到通用通知；家庭信息实际是占位。按真实动作命名，未实现则合并/隐藏/标不可用，不以外跳替代。
3. **统计和辅助层级失准**：统计范围/单位不清，同时存在重复解释和实现术语。主文案说发生什么和能做什么；辅助只保留必要来源、条件、口径和风险。

## 5. 禁用／慎用候选

1. **禁用（无学校依据时）**：“考试安排通常在考前 2–4 周发布”“已设考前 7 天、1 天、2 小时提醒”。分别没有发布规则来源和逐场调度状态证据。
2. **慎用**：“补考通过”。仅以原始失败、有效成绩非 Fail 推断，Unknown 也满足，不能证明补考通过；须有可靠教务字段。
3. **慎用**：“全部已提交／已成功／未发布／仅本人可见”。必须有相应回执、发布字段、隐私访问控制与准确状态；空列表或默认值不充分。

详细原始字符串、改写理由、JSON 字段依据与全部保留事实同步见 `docs/audit/ui-copy-audit/03-study.json`。
