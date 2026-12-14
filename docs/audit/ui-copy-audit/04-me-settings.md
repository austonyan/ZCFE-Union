---
title: 我的与设置文案审查
date: 2026-12-01
status: 已完成
tags:
  - 审计
---

# 我的与设置文案审查

- 基线：`ec7e5524f37417b45252ae4677941680d7f2a89f`。
- 范围：`app/src/main/java/com/union/campus/ui/screens/me/**`，10 个文件全部逐行阅读，包含静态文案、动态分支、错误、反馈及无障碍标签。其他模块仅用于核对事实。
- 交付为改写稿，不修改应用源码、布局、导航或行为；不提交、推送。参考 `C:/Users/austo/.agents/skills/impeccable/reference/clarify.md`。
- 五个 Tab 仍为今天／课表／教务／生活／我的；帮助、关于、隐私仍在设置下；入口仍叫“凭证中心”。本稿不建议全局更名。
- 文中原文按运行时展示文本记录；源码用 `+` 拼接的相邻字符串合并展示。`${...}` 与格式占位符保留。删除项明确标为“删除”；主辅文案均指现有可见文字位置，不假定已有额外展开控件。

## 1. 完整文件与保留清单

以下各文件均为全量审查；除后文列出的建议及明确待核实事项，其余界面原文保留。

| 文件 | 已读范围 | 保留的原文及判断 |
| --- | --- | --- |
| `app/src/main/java/com/union/campus/ui/screens/me/MeScreens.kt` | 1–271，全量 | 保留“我的”“平台账号”“应用”“设置”“提醒中心”、设置图标的“设置”无障碍名、学校名、脱敏学号/手机号、动态已保存数量、四个平台分别已绑定/未绑定时的用途说明、“检查全部账号”“正在检查四个平台”及“已保存的账号正常”。“四个平台正常”与“部分已保存账号正常”不合并。 |
| `app/src/main/java/com/union/campus/ui/screens/me/AccountStatus.kt` | 1–178，全量 | 保留教务／学习通／洗浴／电费四个名称；“已保存”“未绑定”“检查中”“正常”“登录失效”“暂不可用”分别对应不同状态，绝不统一为“未登录”或“异常”。保留 `${platform.label}：${check.displayText}` 的逐平台动态结果。 |
| `app/src/main/java/com/union/campus/ui/screens/me/AccountHealth.kt` | 1–47，全量 | 保留“正常”“未绑定”及服务返回的非空 `detail`。建议只改明确列出的固定文案，不用固定泛化错误覆盖动态原因。 |
| `app/src/main/java/com/union/campus/ui/screens/me/CredentialScreens.kt` | 1–386，全量 | 保留“凭证中心”、各平台脱敏账号、学校编码动态值、未保存教务/学习通/大白U帮账号与未绑定完美校园账号的差别；保留学习通“只读同步课程作业与通知，不代提交”和电费“仅查询本人宿舍余额与用量”。保留登录／重新登录／绑定的原有条件（电费已绑定分支单列修正）、“检查全部账号”“检查”“未检查”“检查中”“正常”“未绑定”及部分账号正常的反馈。图标已有相邻文字者保留装饰性 `null` 描述。 |
| `app/src/main/java/com/union/campus/ui/screens/me/SettingsScreen.kt` | 1–290，全量 | 保留所有分组与导航名、主题模式与跟随系统／浅色／深色、Android 12 及以上条件、动态取色与预设主题色分支、全部九个预设色名及品牌名、教学楼分组和 `${jSlot.startLabel}`／`${sSlot.startLabel}`、版本动态值与提醒/免打扰状态分支。色板使用单选语义，选中勾为装饰，无需再添加重复无障碍名。 |
| `app/src/main/java/com/union/campus/ui/screens/me/PrivacyScreen.kt` | 1–222，全量 | 保留“隐私与安全”“生物识别解锁”“指纹或面容验证”“自动锁定”、需先开启生物识别的条件、离开 `$autoLockMinutes` 分钟后验证、关闭状态、锁定延迟与动态分钟数、防截屏开关、全部时长选项。保留不可撤销风险。日志脱敏的“始终开启”是待核实承诺，见产品问题；不直接改成更强的隐私保证。 |
| `app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt` | 1–444，全量 | 保留提醒中心及各分组、上课提醒、考试加入待办与待评课程加入待办的辅助说明、成绩更新不支持系统通知、课前时长及动态选项、低电费阈值与“度”单位、洗浴仅在洗浴页打开时到号提示、学习通各独立开关、免打扰动态范围、开启/关闭状态、修改／保存时段／取消、起止不能相同、暂停后的撤销、后台可能延迟与打开应用确认重要事项的风险提示。关闭单项与随总开关暂停的条件保留，洗浴例外另列确认。 |
| `app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt` | 1–328，全量 | 保留全部 8 个主题和 20 个问答的知识用途，未建议删问答。保留“帮助与常见问题”“反馈”“提交问题或建议”、GitHub 品牌、失败反馈及“已展开／已收起”无障碍状态。答案确有展开控件；其他页面不据此假定也有。未列改写的问句、上课时间设置知识和必要原因说明保留。 |
| `app/src/main/java/com/union/campus/ui/screens/me/AboutScreen.kt` | 1–268，全量 | 保留“郑财校园”、学校及平台品牌、全部导航名、检查更新、动态当前/新版本号、发布说明原文及截断逻辑、作者“Auston · 设计与开发”、项目地址、`© 2026 Auston. 保留所有权利。`、第三方库与许可证入口、“个人开发的校园工具，非学校官方应用。”及无发布说明时打开发布页的提示。 |
| `app/src/main/java/com/union/campus/ui/screens/me/LicensesScreen.kt` | 1–57，全量 | 全部保留：“开源许可”“第三方库与许可证”“正在读取开源许可”。第三方库名、许可证、版权及法律全文由 `R.raw.aboutlibraries` 与 AboutLibraries 呈现；不改写、删减或补造第三方原文。本稿的全量范围是该 Kotlin 文件，不声称逐份重审生成资源里的法律文本。 |

## 2. 关键事实与证据

- **F01 独立账号与本机加密**：四个平台分别探测，单个平台的账号字段独立。凭证文件使用 Android Keystore 密钥加密；“仅在本机加密保存”说的是保存位置，不能扩成“登录时从不向平台发送凭证”。证据：`app/src/main/java/com/union/campus/ui/screens/me/AccountHealth.kt:18`；`app/src/main/java/com/union/campus/data/store/CredentialStore.kt:22`、`:43`、`:73`。
- **F02 状态不能合并**：未检查时“已保存”仅代表本机有凭证，不等于已通过检查。未绑定、失效、网络/服务不可用、正常有独立分支。电费检查可读取已有房间缓存，不能承诺每次均实时验证服务器。证据：`app/src/main/java/com/union/campus/ui/screens/me/AccountStatus.kt:59`；`app/src/main/java/com/union/campus/ui/screens/me/AccountHealth.kt:41`；`app/src/main/java/com/union/campus/data/repo/ElectricRepository.kt:75`、`:100`。
- **F03 单账号退出确会清数据**：教务退出清 `jw.*` 缓存和当前学期；学习通退出清作业/通知快照与提醒日志；洗浴退出清位置选择、本机活动/预约状态和洗浴会话文件；电费移除本机账号、`electric.*` 缓存和所选房间。其他平台账号保留。证据：`app/src/main/java/com/union/campus/data/repo/JwRepository.kt:126`；`app/src/main/java/com/union/campus/data/repo/XxtRepository.kt:115`；`app/src/main/java/com/union/campus/data/repo/ShowerRepository.kt:150`；`app/src/main/java/com/union/campus/data/repo/ElectricRepository.kt:66`。
- **F04 全部退出≠清除全部凭证或本机持久状态**：全部退出逐一执行 F03 并删除业务缓存，返回欢迎页；没有调用 `credentials.clear()` 或 `settings.clearAll()`。洗浴密码字段未由该退出路径清空；提醒去重状态也保存在独立的 SharedPreferences，退出链没有删除它。外观、提醒、隐私设置不会因此全部重置。证据：`app/src/main/java/com/union/campus/ui/screens/me/CredentialScreens.kt:86`、`:95–100`；`app/src/main/java/com/union/campus/app/UnionApp.kt:492`；`app/src/main/java/com/union/campus/data/store/CredentialStore.kt:30`；`app/src/main/java/com/union/campus/data/repo/ShowerRepository.kt:152`；`app/src/main/java/com/union/campus/work/UnionNotifications.kt:151–163`。
- **F05 缓存与全部数据的范围**：清缓存只执行 `EntityStore.removeAll()`，保留凭证和设置，但会删除学习通快照/提醒日志及洗浴会话文件，不只是展示缓存。清全部数据还删除本机凭证文件与应用设置并返回欢迎页；不过 `ReminderDedup` 将课程提醒去重键写在独立的 `union_reminder_state` SharedPreferences，退出、清缓存和清全部数据路径都未删除它，不能声称清除了全部本机持久状态。清缓存点按即执行；清全部数据与单个/全部退出均有一个现有确认弹窗，没有第二个弹窗。不可撤销警示保留。证据：`app/src/main/java/com/union/campus/ui/screens/me/PrivacyScreen.kt:72–87`、`:188–193`；`app/src/main/java/com/union/campus/ui/screens/me/CredentialScreens.kt:95–100`；`app/src/main/java/com/union/campus/data/store/EntityStore.kt:50`；`app/src/main/java/com/union/campus/data/store/SettingsStore.kt:175`；`app/src/main/java/com/union/campus/data/store/CredentialStore.kt:87`；`app/src/main/java/com/union/campus/work/UnionNotifications.kt:151–163`；`app/src/main/java/com/union/campus/app/UnionApp.kt:527`。
- **F06 洗浴操作风险**：上述清理/退出路径未调用结束设备、取消预约或取消排队接口；不得把删除本机状态写成“设备已停止”或“预约已取消”。正在使用/预约/排队时的处理需产品确认，不推测会继续扣费多久。证据：F03–F05；设备结束接口另在 `app/src/main/java/com/union/campus/data/repo/ShowerRepository.kt:362`，预约超时仅尝试取消见 `app/src/main/java/com/union/campus/ui/screens/life/ShowerScreens.kt:623`。

## 3. 改写建议：我的、账号与设置

| ID / 位置 | 原文 | 改写 | 理由、层级与确认 |
| --- | --- | --- | --- |
| ME-001 · `app/src/main/java/com/union/campus/ui/screens/me/MeScreens.kt:151` | 欢迎 | **删除此标题文案**，保留学校名、脱敏账号和已保存数量 | 礼貌开场不提供任务信息；层级：删除；无需确认。 |
| ME-002 · `app/src/main/java/com/union/campus/ui/screens/me/MeScreens.kt:243` | 正在验证凭证，结果会写回上面四行 | **删除检查中辅助文案** | 检查中的标题和四个平台徽标已表达进度；删掉重复说明及界面内部“写回”描述。层级：删除辅助文案；无需确认；F02。 |
| ME-003 · `app/src/main/java/com/union/campus/ui/screens/me/AccountStatus.kt:74`；同文 `app/src/main/java/com/union/campus/ui/screens/me/MeScreens.kt:111`、`app/src/main/java/com/union/campus/ui/screens/me/CredentialScreens.kt:249` | 四个平台凭证正常 | 四个平台账号均正常 | 用用户熟悉的账号表达检查结论；不合并“已保存的账号正常”分支。层级：反馈；无需确认；F02。 |
| ME-004 · `app/src/main/java/com/union/campus/ui/screens/me/AccountHealth.kt:45`；同文 `app/src/main/java/com/union/campus/ui/screens/me/CredentialScreens.kt:371` | 登录失效，请重新登录 | 登录已失效，重新登录 | 保留失效事实和恢复动作，去礼貌词。层级：状态/错误；无需确认；F02。 |
| ME-005 · `app/src/main/java/com/union/campus/ui/screens/me/AccountHealth.kt:46`（仅兜底字符串） | 网络或服务异常，请稍后重试 | 网络或服务暂不可用，稍后重试 | 不把不可用等同于账号失效；非空 `detail` 原样保留。层级：错误；无需确认；F02。 |
| ME-006 · `app/src/main/java/com/union/campus/ui/screens/me/CredentialScreens.kt:382` | 服务暂不可用 | 网络或服务暂不可用，稍后重试 | 此分支也可能来自网络异常，不能把原因固定为服务端；给出已有检查动作可支持的重试方向。层级：状态/错误；无需确认；F02。 |
| ME-007 · `app/src/main/java/com/union/campus/ui/screens/me/CredentialScreens.kt:88`、`:90`、`:276` | 全部退出 | 退出全部账号 | 明确动作对象，标题、确认按钮与入口统一。层级：标题/按钮；无需确认；F04。 |
| ME-008 · `app/src/main/java/com/union/campus/ui/screens/me/CredentialScreens.kt:89` | 确认退出全部账号？将清除四个平台的凭证与本地缓存，不可撤销。 | 退出四个平台账号并清理业务缓存，随后返回欢迎页；这不等于删除全部凭证，洗浴密码仍可能保存在本机。保留外观、提醒和隐私设置。退出不会停止洗浴设备，也不会取消服务端预约或排队。不可撤销。 | 区分退出、凭证清除与服务端洗浴操作；不虚构退出前的停止/取消动作。层级：确认主文案＋必要辅助；**需产品确认 Q01、Q02、Q11**；F04–F06。 |
| ME-009 · `app/src/main/java/com/union/campus/ui/screens/me/CredentialScreens.kt:108` | `退出${target.label}登录？` | `退出${target.label}账号？` | 标题对象明确，保留平台插值。层级：确认标题；无需确认；F03。 |
| ME-010 · `app/src/main/java/com/union/campus/ui/screens/me/CredentialScreens.kt:109` | `仅退出${target.label}账号，不影响其他账号及本地数据。` | 主：`退出${target.label}账号，并清理该平台会移除的部分本机数据；其他平台账号不受影响。` 洗浴账号辅助：退出不会停止正在使用的设备，也不会取消预约或排队；洗浴密码可能仍保留在本机。 | 原文“不影响本地数据”与退出实现不符。仅在现有确认弹窗中说明已有后果，不建议新增按钮/动作。层级：确认主文案＋必要辅助；**需产品确认 Q02**；清理范围见 F03，洗浴密码与服务端状态见 F04、F06。 |
| ME-011 · `app/src/main/java/com/union/campus/ui/screens/me/CredentialScreens.kt:110` | 退出登录 | `退出${target.label}账号` | 确认动作再次指明平台，沿用现有动态对象。层级：确认按钮；无需确认；F03。 |
| ME-012 · `app/src/main/java/com/union/campus/ui/screens/me/CredentialScreens.kt:126` | `退出失败：${e.userFacingMessage()}` | `退出${target.label}失败：${e.userFacingMessage()}` | 弹窗已关闭，反馈需保留失败平台；动态错误不丢失。层级：错误；无需确认。 |
| ME-013 · `app/src/main/java/com/union/campus/ui/screens/me/CredentialScreens.kt:155` | 四个平台凭证相互独立，只加密保存在本机。 | 四个平台分别登录，凭证仅在本机加密保存。 | 将“凭证独立”转为用户动作，保留存储与加密限制。层级：必要辅助；无需确认；F01。 |
| ME-014 · `app/src/main/java/com/union/campus/ui/screens/me/CredentialScreens.kt:219`（仅已绑定分支） | 重新登录 | 重新绑定 | 点击打开电费绑定向导，不是账号登录页；未绑定分支“绑定”保留。层级：按钮；无需确认。证据：`app/src/main/java/com/union/campus/app/UnionApp.kt:503`。 |
| ME-015 · `app/src/main/java/com/union/campus/ui/screens/me/CredentialScreens.kt:224` | 账号体检 | 账号检查 | 与“检查全部账号”统一，去除不必要比喻；“凭证中心”不更名。层级：分组标题；无需确认。 |
| ME-016 · `app/src/main/java/com/union/campus/ui/screens/me/SettingsScreen.kt:160` | 动态取色（莫奈） | 使用壁纸配色 | 描述用户看到的效果，删实现术语/别名；Android 12 及以上条件与不支持时的回退说明保留。层级：设置项；无需确认。 |

## 4. 改写建议：隐私与数据

| ID / 位置 | 原文 | 改写 | 理由、层级与确认 |
| --- | --- | --- | --- |
| ME-017 · `app/src/main/java/com/union/campus/ui/screens/me/PrivacyScreen.kt:75` | 将删除全部凭证、缓存、设置及登录状态，二次确认后执行，不可撤销。 | 将删除本机凭证文件、业务缓存和应用设置并退出账号；课程提醒的部分本机记录仍可能保留。此操作不会停止洗浴设备或取消预约/排队。不可撤销。 | 现有弹窗确认后即执行，不存在第二次确认；限定实际清理范围，不把本机清理说成终止服务端洗浴业务。层级：确认主文案＋必要辅助；**需产品确认 Q02、Q11**；F05、F06。 |
| ME-018 · `app/src/main/java/com/union/campus/ui/screens/me/PrivacyScreen.kt:76` | 清除全部 | 清除全部数据 | 按钮明确动作对象，与当前弹窗标题一致。层级：确认按钮；无需确认；F05。 |
| ME-019 · `app/src/main/java/com/union/campus/ui/screens/me/PrivacyScreen.kt:122` | 验证未通过，未开启解锁 | 生物识别解锁未开启，可重新验证 | 明确未开启的是哪项设置，避免理解为无法解锁应用；不声称验证失败的具体原因。层级：反馈；无需确认。 |
| ME-020 · `app/src/main/java/com/union/campus/ui/screens/me/PrivacyScreen.kt:188` | 清理课表、成绩、洗浴与电费缓存，保留凭证与设置 | 清除本机业务缓存（含学习通快照、提醒记录和洗浴会话文件），保留凭证、应用设置及独立存储的课程提醒去重状态。 | 原列表漏学习通与洗浴数据；区分 EntityStore 缓存与 SharedPreferences 去重状态，不称清除全部本机状态。层级：必要辅助；**需产品确认 Q02、Q11**，核实洗浴会话风险及提醒状态清理范围；F05、F06。 |
| ME-021 · `app/src/main/java/com/union/campus/ui/screens/me/PrivacyScreen.kt:193` | 已清除全部缓存 | 已清除业务缓存 | 实现只清 EntityStore，不承诺清理图片、网络、系统或通知去重等全部缓存。层级：成功反馈；无需确认；F05。 |
| ME-022 · `app/src/main/java/com/union/campus/ui/screens/me/PrivacyScreen.kt:198`（辅助文案） | 含凭证，不可撤销 | 删除本机凭证、业务缓存和设置；课程提醒的部分本机记录仍可能保留。不可撤销。 | 在入口说明清理范围，避免将清数据等同于清除全部本机持久状态。层级：必要辅助；**需产品确认 Q11**；F05。 |
| ME-023 · `app/src/main/java/com/union/campus/ui/screens/me/PrivacyScreen.kt:211` | 再次进入需验证 | 离开应用达到所选时长后，再次进入需验证 | 补上时长条件，避免误读为每次重入都验证；不扩写为验证失败必定阻断访问。层级：辅助；无需确认。证据：`app/src/main/java/com/union/campus/MainActivity.kt:69`。 |

## 5. 改写建议：提醒中心

| ID / 位置 | 原文 | 改写 | 理由、层级与确认 |
| --- | --- | --- | --- |
| ME-024 · `app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt:104` | 无法打开系统设置，请手动允许通知 | 无法打开通知设置，到手机设置中允许本应用发送通知 | 明确失败对象和替代动作，不臆造厂商菜单。层级：错误/下一步；无需确认。 |
| ME-025 · `app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt:146` | 允许后，上课与作业提醒会出现在通知栏 | 通知栏提醒需允许系统通知，并开启对应提醒 | 还受应用开关控制，不承诺仅授权就必达。层级：权限辅助；无需确认。证据：`app/src/main/java/com/union/campus/work/UnionNotifications.kt:50`、`app/src/main/java/com/union/campus/work/ClassReminderWorker.kt:31`、`app/src/main/java/com/union/campus/work/XxtHomeworkWorker.kt:27`。 |
| ME-026 · `app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt:153` | 去开启 | 开启系统通知 | 按钮明确对象，兼容请求权限/打开设置两条现有路径。层级：按钮；无需确认。 |
| ME-027 · `app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt:161` | 总开关 | 提醒总开关 | 独立朗读也能理解对象。层级：设置标题；无需确认。 |
| ME-028 · 全部位置 `app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt:162`、`app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt:173`、`app/src/main/java/com/union/campus/ui/screens/me/SettingsScreen.kt:92` | 已暂停全部提醒 | 系统通知与待办提醒已暂停 | 洗浴前台提示未读取总开关；保留“撤销”。层级：关闭状态/反馈；**需产品确认 Q03**。证据：`app/src/main/java/com/union/campus/ui/screens/life/ShowerScreens.kt:394`、`app/src/main/java/com/union/campus/data/repo/TodoRepository.kt:24`。 |
| ME-029 · 全部位置 `app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt:162`、`app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt:169` | 提醒已开启 | 提醒总开关已开启 | 只确认应用设置，系统授权可能仍未允许。层级：开启状态/反馈；无需确认。证据：`app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt:168` 请求后立即提示，未等待授权结果。 |
| ME-030 · `app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt:206` | 评教截止 | 评教待办 | 实际将待评课程加入待办，不是专用截止时点系统通知。层级：设置标题；无需确认。证据：`app/src/main/java/com/union/campus/data/repo/TodoRepository.kt:29`。 |
| ME-031 · `app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt:242`（仅开启分支） | 低于 `$lowThreshold` 度，每天 20:00 | 低于 `$lowThreshold` 度时提醒，计划每天 20:00 检查，可能延迟 | 区分阈值、计划检查与到达时间；暂停/关闭分支保留。层级：条件/时效辅助；无需确认。证据：`app/src/main/java/com/union/campus/work/ReminderWorker.kt:42`、`app/src/main/java/com/union/campus/work/ReminderWorker.kt:58`。 |
| ME-032 · `app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt:250`（仅洗浴行总开关关闭分支） | 随总开关暂停 | 到号提示仍按本项开关运行 | 只改实际未联动的洗浴分支，其他同句保留。层级：特殊状态；**需产品确认 Q03**。控件被禁用而提示未停，不能只靠文案掩盖。证据：`app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt:253`、`app/src/main/java/com/union/campus/ui/screens/life/ShowerScreens.kt:394`。 |
| ME-033 · `app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt:279`（仅开启分支） | 截止前 24 / 6 / 1 小时各提醒一次 | 新作业及截止提醒；截止前 24、6、1 小时内各最多一次，可能延迟或跳过部分时段 | 分时段去重不等于每个时点必达，还存在新作业提醒。层级：条件/时效辅助；无需确认。证据：`app/src/main/java/com/union/campus/domain/XxtHomework.kt:183`、`app/src/main/java/com/union/campus/domain/XxtHomework.kt:232`、`app/src/main/java/com/union/campus/work/XxtHomeworkWorker.kt:75`。 |
| ME-034 · `app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt:287`（仅开启分支） | 未读通知逐条提醒 | 同步后逐条提醒新未读通知；需同时开启学习通作业提醒，首次同步不补发已有通知 | 当前作业开关关闭或作业列表为空均提前返回，独立开关意图需核实。层级：条件辅助；**需产品确认 Q04**，确认前不直接应用。证据：`app/src/main/java/com/union/campus/work/XxtHomeworkWorker.kt:27`、`app/src/main/java/com/union/campus/work/XxtHomeworkWorker.kt:38`、`app/src/main/java/com/union/campus/data/repo/XxtRepository.kt:300`。 |
| ME-035 · `app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt:313` | 时段内不发送系统通知 | 时段内暂停普通系统通知；学习通作业 1 小时内截止的加急提醒除外 | 明确真实例外，不承诺绝无通知。层级：必要例外；无需确认。证据：`app/src/main/java/com/union/campus/work/XxtHomeworkWorker.kt:55`、`app/src/main/java/com/union/campus/domain/XxtHomework.kt:206`。上课虽有 urgent 参数，但免打扰已先拦截，不能列作例外。 |
| ME-036 · `app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt:395` | 时段内停发系统通知，待办仍显示。 | 时段内暂停普通系统通知，待办仍显示。学习通作业 1 小时内截止的加急提醒除外。 | 在现有弹层保留待办仍显示的知识，并补真实例外。层级：必要辅助；无需确认。 |
| ME-037 · `app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt:344` | 恢复默认提醒设置 | 恢复默认并开启提醒 | 会立即开启总开关/各项并恢复时间、阈值及 23:00–07:00 免打扰；没有确认或撤销，不能虚构。层级：按钮；无需确认。证据：`app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt:327`。 |
| ME-038 · `app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt:426`（正常预览分支） | `当前：${formatHour(start)}–${formatHour(end)}` | `待保存：${formatHour(start)}–${formatHour(end)}` | 本地选择尚未写入，保留两个时间插值及起止相同错误。层级：预览状态；无需确认。 |
| ME-039 · `app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt:348` | 后台提醒可能延迟，重要事项请打开应用确认。 | 后台提醒可能延迟，重要事项需打开应用确认。 | 风险和核对动作都保留，只调整语气。层级：必要风险辅助；无需确认。 |

## 6. 改写建议：帮助

全部问题标题和主题保留；以下回答仍放在现有展开答案内，不将必要知识一概删除。

| ID / 位置 | 原文 | 改写 | 理由、层级与确认 |
| --- | --- | --- | --- |
| ME-040 · `app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt:70` | 教务、学习通、洗浴、电费来自四个不同系统，四套凭证各自独立：登录或退出其中一个不影响另外三个。初始化时可以全部跳过；凭证只在本机加密保存，不会上传。 | 教务、学习通、洗浴和电费的账号相互独立，登录或退出其中一个不影响其他平台账号。首次设置可全部跳过。凭证仅在本机加密保存。 | 保留独立/可跳过/本机加密，不把存储保证扩大为登录时不向平台发送凭证。层级：答案；无需确认；F01。 |
| ME-041 · `app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt:75` | 「我的 → 平台账号」四行分别是教务、学习通、洗浴、电费，点任意一行进入「凭证中心」，登录、重新登录与退出都在那里，它是账号的唯一入口。同组的「检查全部账号」一次验证四个平台，结论直接写回四行的状态徽标（未绑定 / 正常 / 登录失效 / 暂不可用）。 | 在「我的」点任一平台账号进入「凭证中心」，分别登录、绑定或退出。点「检查全部账号」查看各平台状态：未绑定、正常、登录失效或暂不可用。检查前的「已保存」只表示本机已有凭证。 | 去布局/实现说明及唯一入口承诺，保留路径和状态区别，不承诺每次实时联网。层级：答案；无需确认；F02。 |
| ME-042 · `app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt:81` | 登录页底部「忘记密码？」会跳转学校统一认证的找回页面，App 不保存密码明文。 | 在教务登录页点「忘记密码？」，前往学校统一认证页面找回密码。凭证仅在本机加密保存。 | 明确教务登录页，保留找回与隐私知识。层级：答案；无需确认。证据：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginAcademicScreen.kt:310`、`app/src/main/java/com/union/campus/ui/common/ExternalLinks.kt:12`。 |
| ME-043 · `app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt:85` | 会话有有效期。到「我的 → 平台账号 → 凭证中心」重新登录对应账号即可，其他账号不用重登。 | 登录状态有有效期。在「我的」点对应平台账号，进入「凭证中心」重新登录；其他账号无需重登。 | 用用户词，保留有效期原因及账号独立。层级：答案；无需确认；F01。 |
| ME-044 · `app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt:94` | 先确认教务已登录；教务系统维护或网络不通时会显示具体原因，恢复后点重试。课表按周显示，左右滑动切周，点「返回本周」回到当前周。 | 先确认教务账号已登录。如提示网络或服务异常，恢复后重试。课表按周显示，可左右滑动切周，点「返回本周」查看当前周。 | 不保证每次知道具体维护原因；保留周次和实际按钮。层级：答案；无需确认。证据：`app/src/main/java/com/union/campus/ui/screens/study/TimetableScreen.kt:270`、`app/src/main/java/com/union/campus/ui/screens/study/TimetableScreen.kt:400`。 |
| ME-045 · `app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt:104` | 教务还没发布时显示空态，不是加载失败。成绩页可按学期和「全部 / 必修」切换，右上角刷新会重新向教务取一次。 | 先确认教务账号已登录，再看页面提示，区分暂无数据和加载失败。成绩页可切换学期及「有效成绩 / 原始成绩」，点右上角刷新重新查询。 | 纠正过时筛选；不把所有空态都断言为教务未发布。层级：答案；无需确认。证据：`app/src/main/java/com/union/campus/ui/screens/study/GradesScreen.kt:145`、`app/src/main/java/com/union/campus/ui/screens/study/GradesScreen.kt:284`、`app/src/main/java/com/union/campus/ui/screens/study/GradesScreen.kt:440`。 |
| ME-046 · `app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt:109` | 「教务 → 全部教务事务 → 教室预约」，按教学楼和日期查可预约教室。教室数据来自教务系统，所以归在教务里；生活页只放洗浴与电费。 | 从「教务 → 全部教务事务 → 教室预约」进入「空闲教室」，按日期、节次和教学楼查询。 | 保留现有入口名；实际查询空闲，不承诺预约/我的预约，删内部归类解释。层级：答案；无需确认。证据：`app/src/main/java/com/union/campus/ui/screens/study/AffairsScreens.kt:190`、`app/src/main/java/com/union/campus/app/UnionApp.kt:377`、`app/src/main/java/com/union/campus/ui/screens/life/FreeClassroomsScreen.kt:183`、`app/src/main/java/com/union/campus/ui/screens/life/FreeClassroomsScreen.kt:215`。 |
| ME-047 · `app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt:119` | 「教务 → 学习通」那一行就是入口：副标题写未交条数与最近截止时间，作业全交了会直接写明。未绑定、或还没同步过时，这一行只提示先登录学习通，不会自己发起网络请求。 | 在「教务」的「学习通」分组点「学习通作业」。未绑定时先登录；进入作业页查看同步结果。只有同步完整且核对确认没有未交作业时，才能判断已全部提交；出现同步错误或结果不完整时，当前结果不能证明已全部提交。 | 空缓存或失败/不完整快照也可能令入口显示全部提交；入口没有完整性判断，不能把该摘要当作提交事实。层级：答案/状态边界；**需产品确认 Q07**，确认怎样向用户说明同步完整性；证据：`AcademicsScreen.kt:291–305`、`XxtRepository.kt:161–179`、`:215–224`。 |
| ME-048 · `app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt:124` | 不会。只读同步课程与未交作业和未读通知，不代提交作业、不改动学习通里的任何内容。 | 只读同步课程、未交作业和未读通知，不代提交作业，也不修改学习通内容。 | 完整保留只读/不代提交/不修改，去重复回答。层级：答案；无需确认。证据：`app/src/main/java/com/union/campus/ui/screens/me/CredentialScreens.kt:185`、`app/src/main/java/com/union/campus/data/repo/XxtRepository.kt:168`。 |
| ME-049 · `app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt:128` | 学习通会话会过期，也可能触发验证码拦截。重新登录学习通后点右上角刷新；部分课程失败时，其余课程仍会正常显示，并说明哪几门没拉到。 | 会话失效时，可重新登录学习通后再同步。遇到验证码拦截时，当前没有经核实的恢复步骤，不要把重新登录说成可恢复办法。同步出现错误时，作业页可能显示部分同步内容和最多两条错误；错误也可能来自详情或通知，不能当作完整失败课程清单。 | 分开会话失效与验证码拦截；验证码恢复未经验证。错误列表最多两条且混合课程、详情/通知错误。层级：答案/限制；**需产品确认 Q08、Q09**，分别确认验证码处理路径与错误信息呈现边界。证据：`XxtRepository.kt:138–144`、`:166–185`、`:241–253`、`:270–288`；`HomeworkScreen.kt:506–511`；验证码分支：`XxtClient.kt:169–174`。 |
| ME-050 · `app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt:138` | 浴室开放时间由大白U帮服务端控制，不在时段内无法预约或启动设备，按澡堂开放时间使用即可。 | 浴室开放时间由大白U帮决定。未开放时无法预约或启动设备，按浴室开放时间使用。 | 保留平台决定/非服务时间限制，不新增开放时刻或解禁承诺；去服务端/即可。层级：答案；无需确认。 |
| ME-051 · `app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt:142` | 预约有倒计时，超时会自动尝试取消。到号后需要回到洗浴页手动启动设备，启动前会先替你预约，失败会释放预约。 | 到号后按洗浴页提示预约空闲设备，并在倒计时内手动启动。洗浴页保持打开时，应用每 15 秒会尝试更新设备和预约状态；这不是手动刷新，网络或同步异常时结果可能不明。遇到启动失败或结果不明，先核对洗浴页当前状态；确认设备未启动前，不要重复启动或重新预约。启动失败不代表预约已释放；倒计时结束后应用会尝试取消预约，结果仍需核对。 | 只描述现有洗浴页后台轮询，不要求用户找不存在的刷新控件；不保证超时取消成功或启动失败即释放预约，保留结果不明时勿重复操作的边界。层级：答案/操作风险；**需产品确认 Q10**，确认结果未明时的安全处理指引。证据：`ShowerScreens.kt:349–362`、`:609–620`、`:638–695`；`ShowerRepository.kt:343–346`。 |
| ME-052 · `app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt:152` | 完美校园账号（本人学号）、学校编码，再依次选园区、楼栋和房间。学号固定为本人，不能查询其他学号。 | 填写本人学号，选择已绑定房间；新增绑定时依次选择园区、楼栋、楼层和房间，无需输入学校编码。仅绑定本人宿舍；绑定会写入完美校园账号，提交前核对学号和房间。 | 去不存在输入，补楼层及写入后果；字段可编辑，不能宣称已强制本人校验。层级：答案/风险；**需产品确认 Q05**。证据：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:296`、`app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:384`、`app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:432`。 |
| ME-053 · `app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt:157` | 上游没返回电价时，只展示度数，不做金额估算。点右上角刷新可重新取一次余额与用量。 | 未获取到电价时只显示度数，不估算金额。点右上角刷新余额与用量。 | 保留缺电价不估算，删实现视角，不编造金额。层级：答案；无需确认。 |
| ME-054 · `app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt:166` | 「我的 → 提醒中心」和「设置 → 通知」是同一个页面，两处都能进。总开关与按场景分组（课程与考试、生活、学习通、免打扰）都在里面。 | 从「我的 → 提醒中心」进入，或在「我的 → 设置」的「通知」分组点「提醒中心」。可设置各类提醒和免打扰时段。 | 通知是分组，不是可点页面，按真实路径描述。层级：答案；无需确认。证据：`app/src/main/java/com/union/campus/ui/screens/me/SettingsScreen.kt:180`、`app/src/main/java/com/union/campus/app/UnionApp.kt:518`。 |
| ME-055 · `app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt:171` | 先在「我的 → 提醒中心」（或「设置 → 通知」）打开总开关并允许系统通知；系统省电策略可能限制后台同步，把本应用设为「不受限制」会更稳。首次同步不会补发历史提醒。 | 先在「我的 → 提醒中心」开启总开关和所需提醒，再允许系统通知。系统省电可能限制后台提醒，可检查本应用的电池限制。首次同步不补发已有作业的「新作业」提醒及已有通知提醒，临近截止的作业仍可能收到截止提醒。 | 不承诺解除省电后必达；首次只种入new/notice，不代表截止提醒全部不发。层级：答案；无需确认。证据：`app/src/main/java/com/union/campus/data/repo/XxtRepository.kt:300`、`app/src/main/java/com/union/campus/work/XxtHomeworkWorker.kt:44`。 |
| ME-056 · `app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt:176` | 「我的 → 提醒中心」里可单独开关上课、考试、低电费、评教、作业与学习通通知，还能设置免打扰时段；误关总开关时提示条上的「撤销」可以立刻恢复。 | 在「我的 → 提醒中心」调整各类提醒或设置免打扰。免打扰期间，学习通作业 1 小时内截止的加急通知仍可能发送，待办仍显示。误关总开关时，可点提示条上的「撤销」恢复。 | 删重复枚举，保留调整方法、例外、待办与撤销。层级：答案；无需确认。证据同ME-035/ME-036及 `app/src/main/java/com/union/campus/ui/screens/me/RemindersScreen.kt:175`。 |
| ME-057 · `app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt:186` | 只在本机：凭证用系统 Keystore 加密，业务数据存在本地缓存。「我的 → 设置 → 隐私与安全」可以开启防截屏、生物识别解锁，或清除缓存 / 全部数据。 | 凭证仅在本机加密保存，查询结果缓存在本机。到「我的 → 设置 → 隐私与安全」管理生物识别解锁、防截屏和数据清理。清除缓存会删除业务目录中的数据并保留凭证与设置；清除全部数据会删除本机凭证、业务缓存和设置并退出登录，但课程提醒的部分本机记录仍可能保留。两种操作都不会停止洗浴设备或取消预约/排队；均不可撤销。 | 限定两种清理的实际范围，不把它们说成清除全部本机持久状态或终止服务端洗浴业务。层级：答案/风险；**需产品确认 Q02、Q11**；F01、F05、F06。 |
| ME-058 · `app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt:191` | 不是。这是个人开发的校园工具，数据来自学校各系统；上游接口变动时可能短时不可用。 | 这是个人开发的校园工具，非学校官方应用。数据来自各平台，平台服务变动时部分功能可能暂不可用。 | 保留非官方属性和外部服务变动风险；不把商业平台都称为学校系统。层级：答案；无需确认。 |
| ME-059 · `app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt:230` | 先在这里找答案 | **删除引导标题** | 帮助标题和问答已表达用途，不删任何问答。层级：删除；无需确认。 |
| ME-060 · `app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt:236` | 常见问题按主题分组，点问题展开答案。这个页面在「我的 → 设置 → 支持」里。仍然解决不了，可以到 GitHub 反馈。 | **删除顶部辅助文案** | 当前位置/操作/反馈均已由可见结构表达，下方保留反馈入口；不假装新增折叠控件。层级：删除；无需确认。 |
| ME-061 · `app/src/main/java/com/union/campus/ui/screens/me/HelpScreen.kt:282` | 反馈时附上「设置 → 支持」里显示的版本号，更容易定位问题。 | 反馈问题时附上版本号和复现步骤。版本号见「我的 → 设置 → 关于」。 | 给真实可点路径，保留必要诊断信息，去重复解释。层级：反馈辅助；无需确认。证据：`app/src/main/java/com/union/campus/ui/screens/me/SettingsScreen.kt:211`、`app/src/main/java/com/union/campus/ui/screens/me/AboutScreen.kt:212`。 |

帮助建议 ME-040–061 已在前一节逐条列出，此处不重复计数。

## 7. 改写建议：关于及补充核对

| ID / 位置 | 原文 | 改写 | 理由、层级与确认 |
| --- | --- | --- | --- |
| ME-062 · `app/src/main/java/com/union/campus/ui/screens/me/AboutScreen.kt:80` | 未能打开链接，请检查浏览器设置 | 链接未打开，检查浏览器是否可用后重试 | 去礼貌词，保留恢复动作，不确认为网络问题。层级：错误/下一步；无需确认。 |
| ME-063 · `app/src/main/java/com/union/campus/ui/screens/me/AboutScreen.kt:100` | 检查更新失败，请检查网络后重试 | 检查更新失败，可重试或查看「发布与更新日志」 | 一般异常并不只来自网络；备用入口已存在，不新增功能。层级：错误/恢复；无需确认。证据：`app/src/main/java/com/union/campus/ui/screens/me/AboutScreen.kt:189`。 |
| ME-064 · `app/src/main/java/com/union/campus/ui/screens/me/AboutScreen.kt:111` | 去下载 | 打开发布页 | 实际打开 `release.pageUrl`，不直接下载/安装。层级：按钮；无需确认。证据：`app/src/main/java/com/union/campus/ui/screens/me/AboutScreen.kt:114`。 |
| ME-065 · `app/src/main/java/com/union/campus/ui/screens/me/AboutScreen.kt:163` | 郑州财经学院校园生活入口 | 郑州财经学院 | 保留学校信息，去泛化入口话术；产品名和非官方声明原样保留。层级：身份辅助；无需确认。 |
| ME-066 · `app/src/main/java/com/union/campus/ui/screens/me/AboutScreen.kt:213` | `${BuildConfig.VERSION_NAME} · versionCode ${BuildConfig.VERSION_CODE}` | `${BuildConfig.VERSION_NAME} · 构建号 ${BuildConfig.VERSION_CODE}` | 两个排障版本值都保留，改用中文标签。层级：信息标签；无需确认。 |
| ME-067 · `app/src/main/java/com/union/campus/ui/screens/me/AboutScreen.kt:244` | 课表、成绩与考试来自教务；洗浴来自大白U帮；电费来自完美校园。 | 课表、成绩与考试来自教务；作业与通知来自学习通；洗浴来自大白U帮；电费来自完美校园。 | 补已存在的学习通数据来源，不更品牌/法律文字。层级：必要来源说明；无需确认。证据：`app/src/main/java/com/union/campus/data/repo/XxtRepository.kt:168`、`app/src/main/java/com/union/campus/data/repo/XxtRepository.kt:221`。 |
| ME-068 · `app/src/main/java/com/union/campus/ui/screens/me/PrivacyScreen.kt:127` | 解锁设置未保存，请重试 | 生物识别设置未保存，重试 | 明确设置对象，保留未保存和重试；开启/关闭失败均适用。层级：错误/下一步；无需确认。 |
| ME-069 · `app/src/main/java/com/union/campus/ui/screens/me/PrivacyScreen.kt:178`（仅勾号无障碍名） | 始终开启 | **删除装饰图标名称**；保留 `app/src/main/java/com/union/campus/ui/screens/me/PrivacyScreen.kt:173` 可见副标题 | 相同状态不重复朗读；不删可见状态、不加强隐私承诺。层级：无障碍；无需确认；日志覆盖另列Q06。 |
| ME-070 · `app/src/main/java/com/union/campus/ui/screens/me/SettingsScreen.kt:147` | 系统不支持动态取色，已使用预设主题色 | 当前系统不支持壁纸配色，已使用预设主题色 | 与ME-016标题统一；不支持/回退与关闭不同，不合并条件。层级：状态辅助；无需确认。 |

许可页无建议改写项：`app/src/main/java/com/union/campus/ui/screens/me/LicensesScreen.kt:29`、`app/src/main/java/com/union/campus/ui/screens/me/LicensesScreen.kt:30`、`app/src/main/java/com/union/campus/ui/screens/me/LicensesScreen.kt:48` 原文全部保留。第三方许可证与版权原文不擅改。

## 8. 待产品确认

共有 **13 条改写建议** 标为需产品确认，涉及以下 **11 个未决问题**。候选文字不是已确认事实；确认前不要直接应用。

1. **Q01 · 全部退出的凭证范围**（ME-008）：退出链未调用凭证文件全清，洗浴密码字段可能残留。是否应删除全部凭证？证据见 F04。
2. **Q02 · 洗浴活动中的退出/清理**（ME-008、ME-010、ME-017、ME-020、ME-057）：退出与清理可能删除本机洗浴状态，但没有结束设备或取消预约/排队的调用。确定产品提示及状态恢复方式；不推测扣费后果。证据见 F03–F06。
3. **Q03 · 总提醒开关范围**（ME-028、ME-032）：界面禁用洗浴单项，但洗浴页到号提示只看独立开关。是否让总开关联动，或将其定义为例外？
4. **Q04 · 学习通通知开关依赖**（ME-034）：后台 Worker 当前依赖作业开关，且空作业列表时提前返回。通知是否应独立运行？
5. **Q05 · 电费学号是否为强制本人校验**（ME-052）：输入可编辑，绑定逻辑只检查非空。确认这是使用规则还是已实现身份限制。
6. **Q06 · 日志脱敏范围**（无直接改写项）：隐私页只显示“日志脱敏 / 始终开启”；代码搜索没有找到实际日志脱敏实现证据。确认覆盖哪些日志和字段，未核实前不扩大隐私承诺。
7. **Q07 · 作业同步完整性**（ME-047）：入口只根据缓存的未交列表生成摘要，未核对课程/同步错误；空或不完整快照也可能显示全部提交。产品应如何提示完整性，避免把缓存状态当作提交结论？证据：`AcademicsScreen.kt:291–305`、`XxtRepository.kt:161–179`、`:215–224`。
8. **Q08 · 学习通验证码恢复**（ME-049）：客户端会报告验证码拦截，但登录流程没有对应验证码处理入口。经验证的恢复方式是什么？确认前不把重新登录写成恢复办法。证据：`XxtClient.kt:169–174`、`HomeworkLoginScreen.kt`；另见共享报告 S31/Q01。
9. **Q09 · 学习通同步错误展示范围**（ME-049）：页面最多显示两条，错误还可能包含通知等来源（截止详情验证码错误当前不会进入该列表）。确认是否需要分类或增加完整性提示；现有文案不承诺列全失败课程。证据：`HomeworkScreen.kt:506–511`、`XxtRepository.kt:241–288`。
10. **Q10 · 洗浴启动结果不明时的处理**（ME-051）：洗浴页仅在打开期间后台每 15 秒尝试轮询设备与预约；没有相应手动刷新控件，启动失败也不保证释放预约。确认安全的核对/再次操作指引。证据：`ShowerScreens.kt:349–362`、`:638–695`、`ShowerRepository.kt:343–346`。
11. **Q11 · 课程提醒去重状态是否纳入清理**（ME-008、ME-017、ME-020、ME-022、ME-057）：`ReminderDedup` 将状态存入 `union_reminder_state` SharedPreferences；退出、清缓存、清全部数据链都未清它。确认产品是否希望各清理路径删除此状态；在决策前不宣称清除了全部本机持久状态。证据：`UnionNotifications.kt:151–163`、`CredentialScreens.kt:95–100`、`PrivacyScreen.kt:80–87`、`:192`。

## 9. 三个普遍问题

1. **帮助内容与现状不同步**：成绩筛选、教室能力、电费绑定输入及提醒导航沿用过时路径或能力（ME-045、ME-046、ME-052、ME-054）。
2. **把实现细节或推测写成用户事实**：例如“写回四行”“不会上传”“唯一入口”及仅凭异常猜网络原因（ME-002、ME-040、ME-041、ME-063）。
3. **绝对措辞遮蔽范围和状态差异**：已保存不等于正常；退出/清理不等于清除全部凭证或本机状态，也不等于洗浴设备/预约已停止；系统通知权限与应用开关不同，免打扰有加急例外（ME-005、ME-008、ME-017、ME-028、ME-035、ME-047、ME-051、ME-057）。

## 10. 三个禁用/慎用表达候选

1. **禁用过时的“全部 / 必修”成绩筛选**：实际为“有效成绩 / 原始成绩”（ME-045）。
2. **慎用“教室预约 / 可预约教室”能力承诺**：本入口实际查询空闲教室，没有在该页面提交预约的动作（ME-046）。
3. **慎用“全部数据/本机状态已清除”“全部提交”“失败课程完整列表”“预约已取消/启动失败会释放”“手动刷新”**：必须按同步完整性、实际错误数量、已有页面状态与真实清理范围表述；洗浴页后台轮询不等于存在刷新控件，结果不明时不要建议重复启动或预约（ME-008、ME-017、ME-047、ME-049、ME-051、ME-057）。

## 11. 统计与校验口径

- JSON `changes` 共 **70 条唯一建议**（ME-001–ME-070）；其中 **13 条** `needsProductConfirmation: true`，含同一建议映射多个问题的情况。
- `productQuestions` 共 **11 个待决问题**（Q01–Q11）；Q06 是事实核验项，不对应强行改写；Q07–Q11 分别覆盖同步完整性、验证码恢复、错误列表边界、洗浴状态核对及提醒去重存储。
- 10 个目标文件均全量阅读；帮助共 20 个问答，保留知识型解释。
- Markdown 中每个 ME 编号只出现一次。JSON 为有效 UTF-8；字段结构符合指定格式。原文位置与行号对照目标/交叉核实文件，未修改应用源码。
