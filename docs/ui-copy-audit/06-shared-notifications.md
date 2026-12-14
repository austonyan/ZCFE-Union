---
title: 共享层、系统通知及兜底文案审查
date: 2026-12-01
status: 已完成
tags:
  - 审计
---

# 共享层、系统通知及兜底文案审查

基准 HEAD：`ec7e5524f37417b45252ae4677941680d7f2a89f`。本轮只产出改写稿，不修改应用源码、布局、协议、业务或资源，不运行构建与测试。

范围为 `app/src/main` 中六类 `ui/screens/{today,homework,life,study,me,onboarding}/**` 以外的全部生产源码和资源：77 个 Kotlin、10 个 XML（含 Manifest）、1 个字体，共 **88 个文件**。同名 JSON 的 `files` 逐个列出实际路径、审查状态和无改/非 UI 理由。六类 screens 仅只读追踪调用，不重复出其自有改稿条目。

本稿共有 **56 项建议**，其中 **2 项是未接入生产导航的占位组件储备稿**；**12 项建议需产品确认，归并为 10 个问题**。计数按 JSON `changes` 的实际条目计算，不以最大 ID 推算。每个原文的重复来源在本条内合并；错误类型映射算一项建议，不把同一提示的多个异常分支虚增为多项。

改稿依据源码和实际调用链，参考 `C:/Users/austo/.agents/skills/impeccable/reference/clarify.md` 的“结果、下一步、必要条件”原则。现有 CSV 不覆盖、不作为源码事实。下列层级是放置建议；“需工程”表示必须调整展示映射或拼接，并不声称当前已有新控件。

## 1. 已核对改稿：共享组件与通知

相同原文合并成一条并列全本模块来源；插值保留源码形式。清楚且事实准确的文案不为缩短而改。

| ID | 源码位置 | 原文 | 改写 | 理由/层级 | 需产品确认 |
| --- | --- | --- | --- | --- | --- |
| S01 | `app/src/main/java/com/union/campus/MainActivity.kt:123` | 使用指纹或面容验证身份 | 使用生物识别或设备锁屏方式验证身份 | 系统允许设备凭据，说明应覆盖密码/PIN/图案等系统方式；系统对话框辅助说明 | 否 |
| S02 | `app/src/main/java/com/union/campus/core/AppError.kt:17` | 数据源异常，请稍后重试 | 服务响应异常，稍后重试 | 说明响应异常，与网络/鉴权/配置/未知错误分开；共享错误主文案 | 否 |
| S03 | `app/src/main/java/com/union/campus/ui/common/ScreenScaffold.kt:141` | 请在「我的 → 凭证中心」重新登录 | 登录入口：「我的 → 凭证中心」 | 主错误已有重新登录指令，辅文只补路径；共享错误辅助说明 | 否 |
| S04 | `app/src/main/java/com/union/campus/ui/common/TimetableSchedulePicker.kt:56` | 设置楼号和时间作息怎么对应 | 选择教学楼对应的第 3、4 节上课时间 | 明确动作和对象；控件辅助说明 | 否 |
| S05 | `app/src/main/java/com/union/campus/ui/common/ExternalLinks.kt:18` | 充值将跳转至支付宝官方小程序充值页面完成 | 充值将在支付宝官方小程序中完成 | 删重复，保留外部去向及“官方”原有表述；充值辅助说明 | 否 |
| S06 | `app/src/main/java/com/union/campus/ui/prism/PrismGpaRuler.kt:111` | `加权 ${weightedAverage.ifBlank { "—" }}` | `加权平均分 ${weightedAverage.ifBlank { "—" }}` | 补数值对象，避免与 GPA 混淆；指标标签 | 否 |
| S07 | `app/src/main/java/com/union/campus/ui/prism/PrismGpaRuler.kt:94` | `绩点 ${formatGpa(gpa)} / 4.0，等级：${GpaRulerBands.labelOf(gpa)}` | `绩点 ${formatGpa(gpa)}，满分 4.0，等级：${GpaRulerBands.labelOf(gpa)}；加权平均分 ${weightedAverage.takeIf { it.isNotBlank() && it != "—" } ?: "暂无数据"}` | `clearAndSetSemantics` 隐藏了可见的加权值；空/破折号读作暂无数据而非零。92 行“暂无绩点数据”分支也保留并补实际加权信息；需工程·读屏值映射，不新增可见字段 | 否 |
| S09 | `app/src/main/java/com/union/campus/work/ReminderWorker.kt:46`；`app/src/main/java/com/union/campus/data/repo/TodoRepository.kt:84` | `电费低于 $threshold 度` | `电量低于 $threshold 度` | 度是电量单位；系统通知/待办标题。房间、剩余读数、时间和充值建议保留 | 否 |
| S10 | `app/src/main/java/com/union/campus/work/ClassReminderWorker.kt:75` | 正在上课 | 上课提醒 | 不能确认实际上课；整数分钟为0还可能距开始不足一分钟。课程、地点、`$start 开始`、提前分钟分支不删；系统通知标题 | 否 |
| S11 | `app/src/main/java/com/union/campus/domain/XxtHomework.kt:138`、`:147` | 截止未知 | 截止时间未知 | 明确未知的对象，不暗示没有截止限制；状态短文案 | 否 |
| S12 | `app/src/main/java/com/union/campus/domain/XxtHomework.kt:246` | 尚未公布截止时间 | 未获取到截止时间 | 未解析也可能导致无时间，不能替平台判断；通知正文 | 否 |
| S13 | `app/src/main/java/com/union/campus/domain/XxtHomework.kt:160` | `已过期 $text` | `已截止 $text` | 到截止时刻不等于作业失效或不能逾期提交；共享倒计时 | 否 |
| S14 | `app/src/main/java/com/union/campus/domain/XxtHomework.kt:245` | `if (item.deadlineAt > 0) append(countdownText(item.deadlineAt, now)).append("截止")` | `${countdownText(item.deadlineAt, now)}（${formatDeadline(item.deadlineAt)}）` | 去掉统一尾拼“截止”，避免“已过期…截止”；需工程·通知正文拼接，使用现有格式化函数，保留课程与作业 | 否 |
| S15 | `app/src/main/java/com/union/campus/work/UnionNotifications.kt:41` | 上课、作业截止、低电费与待办提醒 | 上课、学习通作业和通知、低电量提醒 | 对应实际三条 Worker，待办不等于系统推送；系统通知渠道说明 | 否 |
| S17 | `app/src/main/java/com/union/campus/data/repo/TodoRepository.kt:42` | `待评 $pendingCount 门` | `$pendingCount 门课程待评` | 补课程对象；待办标题 | 否 |
| S18 | `app/src/main/java/com/union/campus/data/repo/TodoRepository.kt:43` | 截止以教务为准 · 请逐门确认提交 | 逐门确认并提交，截止时间以教务为准 | 保留逐门确认及截止依据；待办辅助说明 | 否 |

## 2. 保留的关键事实

- 五个 Tab 是今天、课表、教务、生活、我的；“凭证中心”保持。原生评教不能用外跳替代。
- 网络、会话、配置、未知失败、响应异常分别处理；不把所有错误都写成网络问题，不承诺重新登录必能恢复。
- 上课提醒保留课程名、地点、开始时间和提前分钟数。后台每 15 分钟检查，可能延迟；最多在开始后 3 分钟仍提醒。
- 电量严格低于阈值才提醒，默认 20 度；每天 20:00 附近检查，系统可能延迟，免打扰时直接跳过。现状只读取首个绑定房间，不能宣传全部房间均受监测。
- 学习通每 2 小时后台同步，截止按 24/6/1 小时档去重；免打扰期间只放行 1 小时档加急。课程、作业、截止时间和平台通知内容不可当废话删掉。
- 首次同步不补发新作业/新通知；未知截止时间不能说“未公布”或“没有截止限制”。
- 费用为电量乘接口单价，30 天费用是推算，单价未知不能当零元，也不能改成实际扣费。
- 读屏的返回、已选择、洗浴进行中、加载进度、标题、字段错误是必要信息；不能因视觉上重复而一律删除。

## 3. 普遍问题与用词规则

1. 数据缺失被写成业务事实：未安排、尚未公布、在读等兜底词应与确定状态分开。
2. 技术诊断与用户错误混用：详细原因可能只在 `debugDetail`，最终却显示为密码错误；需要展示映射而非改协议字面量。
3. 动态文本缺少上下文：加权数值对象不明，倒计时尾拼造成病句；定时摘要如启用需保留延迟和免打扰条件，当前独占thresholdText未接入UI。

三项禁用/慎用候选：

- 慎用“数据源异常、H5 加密常量、必要参数”作主提示；技术细节应留给诊断。
- 禁用未经状态证实的“尚未公布、未安排、在读、重新登录后即可恢复”。
- 慎用“电费低于 N 度、已过期…截止、每天 20:00 提醒”等单位混淆、碎片拼句和准点承诺；保留时间、阈值、地点和限制条件。

## 4. 数据层改稿与错误展示映射

这里区分三种情况：`Validation` / `ConfigMissing` 的正文直接上屏；固定错误模型由 `userMessage` 生成主提示；个别页面还直接显示 `debugDetail`。涉及错误分类的条目原样摘录构造表达式，并注明实际提示来源，**不是把所有诊断参数都当成已展示原文**。需工程的条目不能仅替换字符串：应保留原始诊断与协议字段，在展示层或独立友好错误类型中映射。

| ID | 源码位置 | 原文/构造表达式 | 改写 | 理由/层级 | 需产品确认 |
| --- | --- | --- | --- | --- | --- |
| S19 | `app/src/main/java/com/union/campus/data/remote/jw/JwClient.kt:231` | 当前构建没有配置教务 H5 加密常量（local.properties 的 jw.h5EncryptKey），课表与成绩无法加载 | 应用缺少教务配置，课表与成绩无法加载。请向应用维护者反馈 | 用户不能修改构建配置；保留原因、功能影响和反馈动作，技术键名保留诊断；需工程·配置错误 | 否 |
| S20 | `app/src/main/java/com/union/campus/data/remote/electric/ElectricClient.kt:117` | 缺少必要参数 | 电费请求信息不完整，请向应用维护者反馈 | `result=-62001`，不要求用户猜内部字段；错误正文 | 否 |
| S21 | `app/src/main/java/com/union/campus/data/remote/shower/ShowerClient.kt:278` | 非洗浴服务时间，请按开放时间使用 | 洗浴服务暂不可用，请查看浴室服务安排 | 匹配条件还含暂停/停止服务，不能全归因于时段；需工程·业务限制映射 | 否 |
| S22 | `app/src/main/java/com/union/campus/data/remote/shower/ShowerClient.kt:131`；同类分支 `:136`、`app/src/main/java/com/union/campus/data/repo/ShowerRepository.kt:100`、`:124` | `AppError.BadCredentials(AppError.Module.SHOWER, "登录未返回数据")`；其余诊断分别为“验证码登录未返回数据”“登录响应缺少 token”“验证码登录响应缺少 token” | 洗浴登录响应异常，稍后重试 | 当前最终主文案是“洗浴账号或密码不正确”，缺响应不能证实账密错误；四个分支需与明确的 `code=102` 账密错误分开；需工程·错误分类 | 否 |
| S23 | `app/src/main/java/com/union/campus/data/remote/jw/JwClient.kt:190` | `AppError.BadCredentials(AppError.Module.JW, "教务会话建立失败")` | 暂未建立教务登录状态，请稍后重试 | 不能从会话核验失败推断密码错误；登录页当前拼出主文案加该诊断；需工程·错误映射 | 否 |
| S24 | `app/src/main/java/com/union/campus/data/remote/jw/JwClient.kt:186` | `AppError.AuthExpired(AppError.Module.JW, "登录参数已过期，请重试")` | 登录验证已过期，请重新提交登录 | 当前表单验证参数过期与已登录会话失效分开；不删原因，不改 `pwdEncryptSalt` 检测；需工程·错误映射 | 否 |
| S25 | `app/src/main/java/com/union/campus/data/remote/jw/JwClient.kt:61` | `登录页响应异常 HTTP ${resp.code}` | 教务登录页响应异常，请稍后重试 | 有响应但非成功或为空不等于本地网络失败；状态码留诊断；需工程·响应分类 | 否 |
| S26 | `app/src/main/java/com/union/campus/data/remote/jw/JwClient.kt:70` | `登录页缺少加密参数：$hint` | 教务登录页未提供必要的登录信息，请稍后重试 | 登录页将该诊断附加上屏，网页标题/加密参数不是用户动作对象；不能与S19构建配置缺失混同；需工程·展示映射 | 否 |
| S27 | `app/src/main/java/com/union/campus/data/remote/jw/JwClient.kt:174` | `登录请求失败 HTTP ${resp.code}${if (snippet.isBlank()) "" else "：$snippet"}` | 教务登录请求未成功，请稍后重试 | 不将HTTP与网页片段当主说明；原始响应保留诊断；需工程·展示映射 | 否 |
| S28 | `app/src/main/java/com/union/campus/data/remote/jw/JwClient.kt:182` | `AppError.BadCredentials(AppError.Module.JW, errMsg)` | `教务未接受此次登录。${errMsg}` | 任意非空非成功提示不都证明密码错误；`${errMsg}` 保留平台可读原文，明确账密错误仍用原分类；需工程·拒绝原因映射 | 否 |
| S29 | `app/src/main/java/com/union/campus/data/remote/xxt/XxtClient.kt:214` | 账号或密码错误，也可能需要先在网页端完成验证码 | 学习通登录未完成，请稍后重试 | 无 `msg2/msg` 时不列举猜测原因；同时要与BadCredentials固定主文案分流，不能只改诊断；需工程·未知原因兜底 | 否 |
| S30 | `app/src/main/java/com/union/campus/data/remote/xxt/XxtClient.kt:207` | `登录响应不是 JSON：`，后接 `XxtParse.stripTags(text).take(80)` | 学习通登录响应异常，请稍后重试 | 登录页会显示诊断；JSON及正文片段留给诊断，不改平台内容；需工程·展示映射 | 否 |
| S31 | `app/src/main/java/com/union/campus/data/remote/xxt/XxtClient.kt:173` | `AppError.Upstream("学习通触发了验证码拦截，请稍后再同步")` | 学习通要求验证码验证，本次内容未同步。请稍后重试 | 固定Upstream主文案掩盖已识别限制；需工程·独立验证码映射。仓库以 `e.userMessage.contains("验证码")` 检测该原因目前无法成立 | 是，Q01 |
| S32 | `app/src/main/java/com/union/campus/data/remote/shower/ShowerClient.kt:83`；同类 `:87`、`:92`、`:120` | `$path 空响应（HTTP 层异常）`；`$path 非信封响应：${respBody.take(80)}`；`$path 解密失败：${e.message}`；`$path: $msg (code=$code)` | 洗浴服务响应异常，请稍后重试 | 无已保存学校/校区兜底时会直接显示诊断；接口路径、信封、解密和错误码保留诊断，服务端 `$msg` 不改；需工程·展示映射 | 否 |
| S33 | `app/src/main/java/com/union/campus/data/repo/XxtRepository.kt:178` | 没有拉取到课程，请确认账号是否已加入课程 | 未获取到课程，请到学习通确认课程列表 | 去“拉取”，不猜未加入课程；此分支当前在空结果失败态因冒号截取而丢失原句，需工程配合保留完整原因，不能只换仓库字符串；展示绑定及文案 | 否 |
| S34 | `app/src/main/java/com/union/campus/data/repo/XxtRepository.kt:192` | `${course.name}：同步失败` | `${course.name}：作业同步未完成，请稍后重试` | 保留课程对象、说明未完成什么及下一步；不把同处 `Log.w` 当文案；部分同步说明 | 否 |
| S35 | `app/src/main/java/com/union/campus/data/repo/XxtRepository.kt:292` | `通知：${e.userMessage}` | `学习通通知未更新：${e.userMessage}` | 保留具体错误类别；如确有缓存才建议附“仍显示上次同步的通知”，不声称已有缓存标记控件；部分同步说明 | 否 |
| S36 | `app/src/main/java/com/union/campus/data/repo/XxtRepository.kt:295` | 通知：同步失败 | 学习通通知未更新，请稍后重试 | 未知异常不猜网络原因，不能把旧通知当新结果；部分同步说明 | 否 |
| S37 | `app/src/main/java/com/union/campus/data/repo/EvaluationContract.kt:147` | 分值超出题目范围 | 分值超出题目范围，请按题目要求修改 | 补下一步，不编造上下限、不放宽服务端限制；原生评教校验提示 | 否 |
| S38 | `app/src/main/java/com/union/campus/data/repo/EvaluationContract.kt:156` | 问卷包含暂不支持的题型，已阻止提交 | 问卷含暂不支持的题型，无法提交 | 说用户结果，保留禁止提交的后果；不以外跳替代；原生评教校验提示 | 否 |
| S39 | `app/src/main/java/com/union/campus/data/repo/EvaluationContract.kt:170` | 课程评教信息不完整或该课程已提交 | 暂时无法提交，请刷新评教列表核对课程状态 | 条件还包括学生号为空，不能一律暗示已提交；校验条件和逐门确认不变；原生评教提交提示 | 否 |
| S40 | `app/src/main/java/com/union/campus/data/repo/EvaluationContract.kt:100` | `评价问题 ${questionIndex + 1}` | `第 ${questionIndex + 1} 题（题目未获取）` | 缺题干不能用普通题号伪装完整内容；真实题干和选项原文保留；兜底标签 | 是，Q02 |
| S41 | `app/src/main/java/com/union/campus/data/repo/JwRepository.kt:176` | `${dm.take(4)}-${dm.drop(4).toIntOrNull() ?: 0}学期` | `${年份} 年${季节}季学期（代码无法识别时：学期未知）` | 当前可生成“2026-0学期”等代码串；年份/季节是建议映射占位，需按5位/9位代码规则计算，非已有字段；需工程·学期回退显示 | 是，Q03 |
| S42 | `app/src/main/java/com/union/campus/data/repo/JwRepository.kt:331` | 时间待定 | 考试时间未知 | 没取到时间不等于学校尚未决定；真实安排不改；考试时间兜底 | 是，Q04 |
| S43 | `app/src/main/java/com/union/campus/data/repo/JwRepository.kt:419` | 教务科 | 来源未知 | 字段空不能直接指定发布部门；服务端来源和公告正文不改；来源兜底 | 是，Q05 |
| S44 | `app/src/main/java/com/union/campus/data/repo/JwRepository.kt:521` | 在读 | 学籍状态未知 | 字段缺失不能自行判断学籍结论；真实学籍状态不改；状态兜底 | 是，Q06 |
| S45 | `app/src/main/java/com/union/campus/data/repo/JwRepository.kt:580`、`:581`、`:583` | 未安排 | 未获取 | 分别为教师、地点、节次；按对象可显示“教师未获取／上课地点未获取／节次未获取”，不把字段缺失当未安排；需工程保留上游状态与本地回退的区别 | 是，Q07 |
| S46 | `app/src/main/java/com/union/campus/data/repo/JwRepository.kt:531` | 已脱敏 | 未获取 | 只针对原始身份证为空的分支；无数据不等于已遮罩，非空遮罩规则和隐私风险不改；缺失状态 | 否 |
| S47 | `app/src/main/java/com/union/campus/ui/prism/PrismGpaRuler.kt:52`、`:127` | 优秀 | 3.0 及以上 | 该绩点尺阈值与单科优秀等级不同；保留>=3.0条件，不额外限定输入上界。只改尺标签，不改GradeScale等级和阈值；视觉/读屏档位 | 是，Q08 |
| S48 | `app/src/main/java/com/union/campus/ui/prism/PrismGpaRuler.kt:53`、`:126` | 中等 | 2.0–<3.0 | 同组统一为区间；读屏须读作“2.0至不足3.0”，不能丢排除上界语义；视觉/读屏档位 | 是，Q08 |
| S49 | `app/src/main/java/com/union/campus/ui/prism/PrismGpaRuler.kt:54`、`:125` | 较差 | 低于 2.0 | 中性描述数值区间；未知GPA不归入此档；视觉/读屏档位 | 是，Q08 |
| S50 | `app/src/main/java/com/union/campus/app/UnionApp.kt:300` | `CourseCell("0", "未选择课程", "", "", 1, "1-2节", 1, 2, "")` | 课程详情未获取，请返回课表重新选择 | 对象缺失时不能用假的周一第1–2节作为安排；需工程做缺失状态，不能只替换课程名；主文案 | 是，Q09 |
| S51 | `app/src/main/java/com/union/campus/data/repo/ShowerRepository.kt:332` | 预约超时已取消，请重新预约 | 预约状态尚未确认，请查看设备详情页当前状态；页面每 15 秒自动回读预约状态 | 这里只清空本地预约状态，没有调用服务端取消；不能声称预约已取消、释放或退款，也不要求手动刷新；预约校验提示 | 否 |
| S52 | `app/src/main/java/com/union/campus/data/repo/ShowerRepository.kt:345` | 启动失败，请检查设备状态后重试 | 启动结果未确认，请查看洗浴页当前设备状态；已绑定并选定区域时，该页每 15 秒自动轮询，确认未启动后再重试 | 上游响应异常不能证明设备未启动；查看后台轮询状态，确认未启动后才重试，不暗示重复启动安全或有手动刷新动作；启动结果提示 | 否 |
| S53 | `app/src/main/java/com/union/campus/data/repo/ShowerRepository.kt:346` | 未收到启动结果，请刷新设备状态后重试 | 未收到启动结果，设备是否启动尚未确认；请查看洗浴页当前设备状态（已绑定并选定区域时后台每 15 秒轮询），确认未启动后再重试 | 保留结果未知；结果弹窗没有手动设备刷新按钮，需查看自动轮询状态，确认未启动后才重试；不暗示重复操作必安全；启动结果提示 | 否 |
| S54 | `app/src/main/java/com/union/campus/data/repo/ShowerRepository.kt:472` | 已有其他预约，请先启动或取消 | 已有其他设备的预约，请先启动该设备或取消预约 | 指明启动的是已预约设备，保留两个选择；预约校验提示 | 否 |
| S57 | `app/src/main/java/com/union/campus/data/remote/xxt/XxtClient.kt:177` | `AppError.Network("学习通返回 HTTP ${resp.code}")` | 学习通服务响应异常，请稍后重试 | 这是非成功HTTP响应，不一律归因于本地网络；需工程·分类映射，状态码仍留诊断 | 否 |
| S58 | `app/src/main/java/com/union/campus/data/remote/jw/JwClient.kt:126`；同类 `:127` 无响应体 | `AppError.Network("验证码获取失败 HTTP ${resp.code}")`；`AppError.Network("验证码获取失败")` | 验证码服务响应异常，请稍后重试 | 当前固定Network主提示会上屏；区分响应异常和真实连接失败，HTTP诊断不误算直接展示；需工程·分类映射 | 否 |

## 5. 未接入组件的储备稿

仅此两项属于用户指定要覆盖的占位组件，**不声称当前用户会看到**。组件在生产代码中只有声明，无 `ScreenPlaceholder` 调用；保留或删除组件本身不是本轮实施范围。

| ID | 源码位置 | 原文 | 改写 | 理由/层级 | 需产品确认 |
| --- | --- | --- | --- | --- | --- |
| S55 | `app/src/main/java/com/union/campus/ui/screens/placeholder/ScreenPlaceholder.kt:51` | `text = screen.route` | 删除路由键展示 | 英文路由是内部导航标识；保留功能标题；占位组件储备稿 | 是，Q10 |
| S56 | `app/src/main/java/com/union/campus/ui/screens/placeholder/ScreenPlaceholder.kt:57` | 功能开发中。 | 此功能暂不可用 | 说用户当前结果，不承诺开发进度或上线日期；占位组件储备稿 | 否 |

## 6. 完整实际审查清单及逐文件结论

以下目录均为真实相对目录；同一行明确列出的每个文件都已检查，共88个。按相同理由分组仅为压缩清单；JSON `files` 对每个文件单独记录完整路径和结论。

| 真实相对目录 | 实际文件 | 改稿/保留/非UI判断 |
| --- | --- | --- |
| `app/src/main/` | `AndroidManifest.xml` | 系统label引用app_name；品牌名保留。权限/组件名/注释不改。 |
| `app/src/main/java/com/union/campus/` | `MainActivity.kt` | 系统认证标题保留；认证方式说明见S01。 |
| 同上 | `UnionApplication.kt`、`UnionApplicationHolder.kt` | 前者初始化、恢复会话和调度；后者持有上下文；均无自有展示文案。 |
| `app/src/main/java/com/union/campus/app/` | `AppState.kt` | 页面对象及深链状态，无自有文案。 |
| 同上 | `UnionApp.kt` | 取消/稍后绑定与导航动作相符，教室兜底清楚；缺课程对象的假课次见S50。路由键不是用户文案。 |
| `app/src/main/java/com/union/campus/core/` | `AppError.kt` | Network/AuthExpired/BadCredentials/Unknown基础文案清楚；响应说法见S02，具体误分类见数据条目。不能机械把所有错误引向重登录。 |
| 同上 | `AccountCheck.kt` | 四类状态边界保留；detail承接可读原因，注释示例不当独立文案。 |
| `app/src/main/java/com/union/campus/core/crypto/` | `ElectricCrypto.kt`、`JwCrypto.kt`、`ShowerCrypto.kt`、`XxtCrypto.kt` | 四者为算法/协议配置。ShowerCrypto“响应缺少data字段”被客户端包装；不是独立用户提示。配置错误展示入口另在JwClient；密钥/算法/协议常量不改。 |
| `app/src/main/java/com/union/campus/data/remote/electric/` | `ElectricClient.kt` | 重复绑定、房间不存在等说明清楚；参数提示见S20。Upstream/Network诊断与协议message匹配不机械改写。 |
| `app/src/main/java/com/union/campus/data/remote/jw/` | `JwClient.kt` | 验证码输入提示清楚；配置/登录/响应映射见S19、S23–S28、S58。凭证已失效、无效访问请求、成功等协议词不改。 |
| `app/src/main/java/com/union/campus/data/remote/shower/` | `ShowerClient.kt` | 校区/区域不存在说明清楚；S21/S22/S32处理映射。服务端可读msg、服务关闭/预约/已结束识别词原样保留。 |
| `app/src/main/java/com/union/campus/data/remote/xxt/` | `XxtClient.kt` | S29–S31/S57处理登录、验证码及HTTP分类；权限、登录页与反爬识别词不改，其他响应签名/JSON诊断不假称全部已上屏。 |
| `app/src/main/java/com/union/campus/data/remote/update/` | `UpdateChecker.kt` | HTTP/missing tag_name等由关于页捕获，不直接显示；Release版本、正文、链接是远端内容，保留。页面自身提示归me模块。 |
| `app/src/main/java/com/union/campus/data/repo/` | `ElectricRepository.kt` | 学号校验及园区/楼栋/楼层/房间名称兜底含义清楚；保留。参数字段、缓存键不是文案。 |
| 同上 | `EvaluationContract.kt` | S37–S40处理范围、提交状态和缺题干。单选/多选/问答必答、有效数字、问卷不可提交及返回信息不完整等清楚提示保留；服务端题干/选项不改。 |
| 同上 | `JwRepository.kt` | S41–S46核对学期/考试/来源/学籍/课表/身份证缺失状态；未知课程、以教务通知为准、未命名课程、教材/公告编号及明确评教拒绝等清楚文案保留。 |
| 同上 | `ShowerRepository.kt` | S22、S51–S54处理响应、预约及不确定启动结果；先结束当前洗浴、先预约后启动、预约失效后重约等限制保留。设备详情页后台每15秒回读预约；已绑定并选定区域的洗浴页每15秒轮询设备状态。结果弹窗没有手动设备刷新按钮；状态匹配词不改。 |
| 同上 | `TodoRepository.kt` | S09/S17/S18处理电量单位及评教对象/确认；考试提醒、课程/房间/剩余量/时间/作业数量与截止信息保留。 |
| 同上 | `XxtRepository.kt` | S33–S36处理可见errors与缓存说明；Log.w不是UI。onProgress未被生产UI消费，不把其3句加载进度计为实际上屏建议。 |
| 同上 | `XxtParse.kt` | 未命名课程/未命名作业/无标题清楚保留；其余中文多为网页和状态解析词。标题还参与稳定键生成，不能无条件改本地持久值。 |
| 同上 | `Parse.kt` | JSON字段候选及通用解析，无自有UI常量。 |
| `app/src/main/java/com/union/campus/data/store/` | `CredentialStore.kt`、`EntityStore.kt`、`SettingsStore.kt` | 分别为加密凭证、实体缓存和偏好键/默认值；均无自有可见标签。TTL、阈值、免打扰默认值用于事实核对，不当文案条目。 |
| `app/src/main/java/com/union/campus/di/` | `ServiceLocator.kt` | 对象初始化，无用户文案。 |
| `app/src/main/java/com/union/campus/domain/` | `ElectricLowState.kt` | isLow为计算；thresholdText无生产调用，不列入当前改稿。启用时应保留阈值、每天20:00前后、可能延迟及免打扰时不提醒。 |
| 同上 | `ElectricStats.kt` | 仅金额/电量格式化和统计；单价缺失为未知、30天费用为估算，不能变成零元或实扣承诺。 |
| 同上 | `GradeScale.kt` | 单科等级名称清楚保留；缺考/缓考及等级词、考核方式的解析用途不改，学校换算表不改。 |
| 同上 | `Models.kt` | 学期年/季短名清楚，其他多为承载上游内容的字段；注释中的示例不是UI。题目、通知和设备名的服务端原文不可改。 |
| 同上 | `SemesterCalc.kt` | 日期/星期格式清楚；学期估算与代码解析是业务规则，本轮不改。 |
| 同上 | `TimetableSchedule.kt` | 楼号分组、10:20/10:40开始和具体节次时间保留；两组互补及未知地点回退条件不删。 |
| 同上 | `XxtHomework.kt` | S11–S14处理未知时间及倒计时拼接；档位、课程、作业、绝对截止时间保留。DONE_MARKS为协议识别，平台通知正文不改。 |
| `app/src/main/java/com/union/campus/navigation/` | `Routes.kt` | 五Tab和凭证中心原名保留；标题对象清楚。route为导航协议键，不改成文案。教学评价仍为原生页面。 |
| `app/src/main/java/com/union/campus/ui/common/` | `ExternalLinks.kt` | S05精简充值说明；支付宝官方小程序去向保留；URL不当文案改写。 |
| 同上 | `ScreenScaffold.kt` | S03只补登录入口；返回/重试/暂无数据保留。retryText参数未传给PrismErrorState，不将未生效参数当实际按钮。 |
| 同上 | `TimetableSchedulePicker.kt` | S04明确动作对象；楼号、识别失败条件、两个时间槽和第3/4节时刻保留。 |
| 同上 | `UiState.kt` | 透传共享错误，HH:mm更新清楚；空状态提示从调用方传入。 |
| 同上 | `PageWidth.kt` | 仅宽度约束，无文案。 |
| `app/src/main/java/com/union/campus/ui/prism/` | `PrismGpaRuler.kt` | S06/S07及S47–S49；不能删必要读屏信息，分档待确认。 |
| 同上 | `PrismComponents.kt`、`PrismControls.kt`、`PrismDock.kt`、`PrismSnapSheet.kt` | Components的取消保留；Controls的重试/已选择保留；Dock两处洗浴进行中为必要状态；SnapSheet现有调用均提供具体面板标题，默认选择面板保留。注释/动画标签不计。 |
| 同上 | `PrismActionRow.kt`、`PrismAnimatedText.kt`、`PrismDialogActions.kt`、`PrismMessenger.kt`、`PrismPageHeader.kt`、`PrismProgressRail.kt`、`PrismSegmented.kt`、`PrismTextField.kt` | 这8个组件的用户文本由调用方传入，无独立需改常量；动作/标题/加载/字段错误/单选进度等语义保留。Messenger的liveRegion与辅助时长不删。 |
| 同上 | `PrismCourseColors.kt`、`PrismEdge.kt`、`PrismHaptics.kt`、`PrismMotion.kt`、`PrismPress.kt`、`PrismShape.kt`、`PrismSkeleton.kt`、`PrismStatus.kt`、`PrismSurface.kt`、`PrismSwitch.kt`、`PrismTextRole.kt`、`PrismTokens.kt`、`SwitchMetrics.kt` | 这13个文件是色值、形状、动效、触觉、样式或几何/状态语义，无自有自然语言提示。Skeleton加载语义、Switch开关状态仍必需；开发注释/label/testTag不是UI。 |
| `app/src/main/java/com/union/campus/ui/screens/placeholder/` | `ScreenPlaceholder.kt` | 用户指定纳入；当前无生产调用，S55/S56单列储备稿。功能标题保留，路由键不是功能说明。 |
| `app/src/main/java/com/union/campus/ui/theme/` | `Color.kt`、`PresetPalettes.kt`、`Theme.kt`、`Type.kt` | 分别为颜色、预设id/色值、主题模式内部键、字体样式。没有自有用户可见名称需改；设置页的主题色标签归me模块。 |
| `app/src/main/java/com/union/campus/work/` | `ClassReminderWorker.kt` | S10只改不能证实的正在上课；课程、地点、开始时间、提前分钟、加急与免打扰规则保留。 |
| 同上 | `ReminderWorker.kt` | S09修正电量单位，正文房间/读数/建议充值保留；时间/延迟/首个房间限制保留。 |
| 同上 | `UnionNotifications.kt` | 校园提醒渠道名清楚保留；S15使描述对应实际通知种类；通知权限与深链协议键不改。 |
| 同上 | `XxtHomeworkWorker.kt`、`XxtNotifications.kt` | 前者调度并决定免打扰例外，后者转发标题正文；没有新自有文案，模型改稿不重复出条。测试辅助方法不产生生产文案。 |
| `app/src/main/res/drawable/` | `ic_launcher_foreground.xml`、`ic_stat_union.xml` | 矢量图形，无文字节点；注释不算UI。 |
| `app/src/main/res/mipmap-anydpi/` | `ic_launcher.xml`、`ic_launcher_round.xml` | 自适应图标引用，无文字。 |
| `app/src/main/res/values/` | `strings.xml` | 仅1个string：app_name=郑财校园，品牌名保留；不存在arrays/plurals条目。 |
| 同上 | `colors.xml`、`themes.xml` | 仅色值/主题属性，无文案。 |
| `app/src/main/res/values-night/` | `themes.xml` | 主题属性，无文案。 |
| `app/src/main/res/xml/` | `network_security_config.xml` | 域名/证书/网络配置，注释不算UI。 |
| `app/src/main/res/font/` | `roboto_flex.ttf` | 非kt/XML实际文件；字体二进制不是应用文案源，不修改字体元信息。 |

## 7. 只读调用方证据与模块边界

- `app/src/main/java/com/union/campus/ui/screens/onboarding/LoginAcademicScreen.kt:142`、`:143`：附加最多140字的debugDetail，因此教务登录诊断有实际展示路径；`:112`的验证码加载则使用userFacingMessage。
- `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkLoginScreen.kt:106`、`:107`：附加debugDetail；学习通登录响应与无原因兜底不能作为纯日志排除。
- `app/src/main/java/com/union/campus/ui/screens/life/ShowerScreens.kt:160`、`:231`：无已保存学校/校区回退时显示debugDetail；有本地回退时可能不显示错误。不能写成所有分支必然上屏。
- `app/src/main/java/com/union/campus/ui/screens/life/ShowerDeviceScreens.kt:81`–`:91`：设备详情页每15秒后台回读预约状态；启动结果弹窗没有手动设备刷新按钮。`ShowerScreens.kt:360`–`:368`：洗浴页在已绑定并选定区域时每15秒后台轮询设备、预约及排队状态。建议查看页面当前/自动更新状态，不把后台回读说成用户可点击的刷新动作；只有确认未启动后才建议重试。
- `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:119`、`:125`：按中文冒号截取原因，无冒号的空课程提示会丢失；`:134`、`:509`按errors数写失败课程数，但errors还包含通知错误。这里登记协同事实，不重复该页面的改稿。
- `app/src/main/java/com/union/campus/ui/screens/homework/HomeworkScreen.kt:510`：errors前两项组成横幅；`snapshot.errors`是可见结果源，不是日志。
- `app/src/main/java/com/union/campus/ui/screens/study/EvaluationScreen.kt:184`、`:187`、`:190`：服务端拒绝消息、Validation正文和其他错误各有展示路径；不确认成功的提交仍要核对状态，不能鼓励直接重复提交。
- `app/src/main/java/com/union/campus/ui/screens/study/AffairsScreens.kt:277`、`:278`显示学籍及身份证状态；`GradesScreen.kt:370`显示学期name、`:467`传入weightedAverage；`TimetableScreen.kt:217`也使用学期name；`DetailScreens.kt:156`、`:161`、`:166`显示课表节次/地点/教师。通知来源由`AcademicsScreen.kt:272`、`AffairsScreens.kt:333`、`:378`展示，故默认“教务科”确有上屏路径。
- `app/src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt:376`、`:377`直接显示todo标题/副文案，故聚合仓库的文案有真实上屏路径。
- `app/src/main/java/com/union/campus/ui/screens/me/AccountHealth.kt:43`至`:46`把四类账号状态及可读detail展示出来。UNAVAILABLE不能误说为确定失效，UNBOUND不能与EXPIRED混同；界面自有说法由me模块审查。
- `app/src/main/java/com/union/campus/ui/screens/me/AboutScreen.kt:99`、`:100`替换UpdateChecker异常，原始HTTP/missing tag_name不直接显示。解析失败也会进该通用catch；其页面提示是否错误归因于网络交由me模块处理，本稿不重复出条。

## 8. 非kt/XML兜底及明确排除

- `app/src/main`在本次HEAD仅发现上述Kotlin、XML和字体；没有自有assets、HTML、JS、JSON或其他实际文案文件漏出本轮范围。资源XML已逐个核对结构，只有strings.xml含1个string，无string-array/plurals或其他带文字的资源项。
- 补充只读核对 `app/build.gradle.kts:56` 的`resValue`：调试包名称为“郑财校园 Dev”，用于与正式包并存区分，清楚保留。它位于独占目录以外，不计入88个文件，也不是遗漏的生产主文案。
- `app/src/main/java/com/union/campus/ui/screens/me/LicensesScreen.kt:37`读取生成的`R.raw.aboutlibraries`；生成来源为Gradle插件。许可证正文、库名、归属及第三方组件内置界面不是本轮可随意改写的应用自有文案。生成JSON不当源文件改，许可证原文保持。
- `UI组件参考项目/**`不是本应用生产源码；`教务/**`、`洗澡/**`、`电费/**`及根目录APK为协议/逆向参考样本，明确排除。样本中的中文按钮、协议返回与解析匹配中文不能当本应用条目重复统计。
- `docs/**`（包括既有`docs/前端文本审计.csv`）、`allAPI.md`、`power.md`、`README.md`、`EVIDENCE.md`等文档，`scripts/**`、`tools/**`、`link.mjs`等脚本，以及根目录主题JSON不属于加载到本应用的自有UI文本源；不改写其内容。
- `build/**`、`app/build/**`、`.gradle/**`、`.kotlin/**`和其他缓存/快照/IDE目录、编译生成R/BuildConfig/AboutLibraries数据，以及`app/src/test/**`、`app/src/androidTest/**`等测试/fixture明确排除，未运行构建或测试。六类screens的生产文案由其他模块负责，未转入本模块计数。
- 服务端返回的课程/教师/地点/考试/教材/教务通知/学习通通知、评教题干/选项、业务拒绝原文、Release说明不可当本地文案直接重写。需要可读映射时只改展示层并保留原文和协议判断；当前报告不修改任何上述内容。

## 9. 需产品确认的问题

| 问题 | 对应建议 | 待确认事实或方向 |
| --- | --- | --- |
| Q01 | S31 | 验证码拦截有没有经验证有效的处理入口和会话恢复方式？未验证前只说明限制，不承诺重登录或外部验证必能恢复。 |
| Q02 | S40 | 原生评教缺少题干但选项/编号仍可用时，是否停止提交并要求重开问卷？本轮不改变提交条件。 |
| Q03 | S41 | 缺学期名的显示格式及未知代码如何区分；年份/季节必须按现有规则映射，不猜学期。 |
| Q04 | S42 | 空考试时间是否真的代表待定？无协议依据则用未知。 |
| Q05 | S43 | 缺来源时是否确有教务科归属依据；没有时显示来源未知还是隐藏来源行。 |
| Q06 | S44 | 空学籍状态是否有明确的在读含义；未经确认不能默认在读。 |
| Q07 | S45 | 课表空教师/地点/节次是否等于未安排；需保留上游状态与本地兜底的区别。 |
| Q08 | S47–S49 | 绩点尺是否用客观区间替代三档主观名称；阈值、单科等级和读屏边界不变。获批后S07的“等级”同步改为“绩点区间”。 |
| Q09 | S50 | 课程详情对象缺失时显示错误态/返回入口，还是直接回课表；不展示假课次。 |
| Q10 | S55 | 未接入生产导航的占位组件是否仍计划复用；如复用，先移除路由键并明确未开放说明。 |

## 10. 校验与实际限制

最终校验针对JSON语法、88个实际文件集合、改稿主引用的行号与原文、重复来源及MD/JSON建议ID一致性；不运行应用构建、测试或外部写入。具体校验结果在收尾写入，不能把静态源码审查说成所有动态值和系统通知已在设备上验证。

潜在缺口集中在跨模块展示绑定：debugDetail绕过、errors截取/计数、缓存是否明示、配置错误的操作入口和缺数据页面行为；均已标明调用方证据或产品问题。运行时服务端内容、设备系统译文、真实付款/预约结果及长文本读屏表现仍需在后续实施中核验，不能由本轮静态改稿推断。
