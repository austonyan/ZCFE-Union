---
title: 引导与账号绑定文案审查
date: 2026-12-01
status: 已完成
tags:
  - 审计
---

# 引导与账号绑定文案审查

- 基线：`ec7e5524f37417b45252ae4677941680d7f2a89f`。
- 范围：`app/src/main/java/com/union/campus/ui/screens/onboarding/**`，6 个文件、1487 行均已全量阅读，包含文件末尾组件。`HomeworkLoginScreen` 归 01，不列入本报告改写项。
- 交付：仅文案方案及配套 JSON；不修改 app 源码、控件、布局、路由、接口行为，不覆盖既有 `docs/前端文本审计.csv`，不提交或推送。
- 规范：参照 `C:/Users/austo/.agents/skills/impeccable/reference/clarify.md`，以源码和用户提供的事实约束为准。以下位置均为仓库相对路径及基线真实行号。动态表达式保持原义；删除会明确说明。
- 共 53 项来源建议，其中 3 项需产品确认。建议按真实来源逐项记录，不用抽样项代表整页；相同候选来自不同分支时分别列出来源，不把建议数当作全部字符串数量。

## 1. 全量文件清单与保留情况

1. `app/src/main/java/com/union/campus/ui/screens/onboarding/WelcomeScreen.kt`，1–115 行。审查应用名、步骤、介绍、四项服务及两枚按钮。保留 52 行“郑财校园”、60 行五步标签、72–75 行“教务 / 学习通 / 洗浴 / 电费”、99 行“开始绑定”。88、101、110 行图标已有相邻文字，空无障碍描述是正确的装饰处理。
2. `app/src/main/java/com/union/campus/ui/screens/onboarding/LoginAcademicScreen.kt`，1–328 行。审查所有校验、错误、帮助弹窗、图标名称、介绍、字段、图片验证码及加载/失败/刷新、主次按钮、找回密码、本机保存说明。保留 120 行“请输入学号”、110/151 行面向用户的动态错误原因、174/299 行“登录教务系统”、197 行步骤标签、216 行“学号”、242 行“隐藏密码 / 显示密码”、261 行“图形验证码”、272 行“刷新验证码”、73/306 行 `skipLabel`、316 行“忘记密码？”、321 行“登录状态仅保存在本机”。“请输入”是可执行校验，不机械删为不完整片语。
3. `app/src/main/java/com/union/campus/ui/screens/onboarding/LoginShowerScreen.kt`，1–306 行。审查手机号/密码/短信校验、动态错误、两种登录方式、发送、切换、倒计时、当前手机号限制、跳过及本人账号说明。保留 104/135–137 行空值校验、123/125/155/158 行已面向用户整理的错误、166/256 行“登录大白U帮”、182 行步骤标签、186 行“洗浴服务”、190 行“短信验证 / 账号密码”、194/208/234 行字段、221 行密码可见性描述、284 行真实秒数、68/295 行 `skipLabel`。不把单独的发送/切换文案建议改造成新交互。
4. `app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt`，1–461 行，含 `DropdownField`。审查查询、逐级加载、校验、已绑定复用、新绑定确认/结果、帮助、无障碍名称、学号、房间信息、下拉提示、跳过及写入风险。保留 126/129/140/142 行带原始用户原因的查询错误；154/164/174 行明确指出重新选择上一级的错误；180/201–205 行学号及四级选择校验；192 行“选择房间失败”及其安全动态原因；232 行服务端已有用户错误；254 行“绑定本人房间？”及取消行为；286 行步骤标签；290/294/304 行“宿舍用电 / 完美校园账号 / 学号”；312 行“已绑定房间查询中…”；323 行真实房间数；334 行完整房间名；354/356/371/384/396 行本人房间及园区、楼栋、楼层、房间标签；419 行“绑定房间”；71/424 行 `skipLabel`；431 行“仅绑定本人宿舍”。441–460 行通用下拉组件透传文案，无额外固定字符串。
5. `app/src/main/java/com/union/campus/ui/screens/onboarding/BindDoneScreen.kt`，1–222 行，含 `StatusRow`。审查计数、所有平台名称及保存/未绑定分支、添加去向、提醒、权限和进入应用。保留 123 行步骤标签、137 行“设置完成”、144 行“账号状态”、152 行“学习通”、169/172 行“提醒 / 开启提醒”、197 行“进入应用”、219 行“已保存”徽标。账号和脱敏表达式保持；78/83 行动画 `label` 不属于用户文案。
6. `app/src/main/java/com/union/campus/ui/screens/onboarding/OnboardingIntro.kt`，1–55 行。没有固定业务文案，39/40/53 行透传 `title`、`description`、`message`，具体内容归调用处。保留 36 行装饰图标的空描述和 48 行错误容器的 `Polite liveRegion`。不虚构本组件有单独按钮或帮助。

所有五步标签保持“欢迎 / 教务 / 学习通 / 洗浴 / 电费”。品牌映射保持教务、学习通、洗浴（大白U帮）、电费（完美校园）；登录所需品牌不删除。账号管理页仍称“凭证中心”，不提出全局更名。

## 2. 逐项改写：欢迎页

### 2.1 OB-001

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/WelcomeScreen.kt:66`
- 原文：`校园服务统一入口`
- 改写：`校园账号`
- 理由：标题用本页对象命名，删去入口宣传；四项服务由已有标签交代。
- 层级：主标题。需产品确认：否。
- 事实：保留应用名和四项服务，不把四个平台合并成一个账号。

### 2.2 OB-002

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/WelcomeScreen.kt:67`
- 原文：`绑定本人账号，或先逛逛。`
- 改写：`各平台账号可单独绑定，也可跳过。仅限本人账号。`
- 理由：明确独立绑定、可跳过及本人账号三项选择条件。
- 层级：必要辅助说明。需产品确认：否。
- 事实：路由支持逐步跳过及从凭证中心分别进入；不承诺永久跳过或未绑定时全部功能可用。

### 2.3 OB-003

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/WelcomeScreen.kt:112`
- 原文：`暂不绑定`
- 改写：`先进入应用`
- 理由：按钮说明直接去向，介绍已交代可跳过绑定。
- 层级：次操作。需产品确认：否。
- 事实：回调直接进入“今天”；不设置 `boundDone`，不得写成“永久跳过”或“不再提示”。

## 3. 逐项改写：教务登录

### 3.1 OB-004

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginAcademicScreen.kt:112`
- 原文：`验证码加载失败：${e.userFacingMessage()}`
- 改写：`图形验证码加载失败：${e.userFacingMessage()}`
- 理由：与短信验证码区分，同时保留真实动态原因。
- 层级：错误状态。需产品确认：否。
- 事实：该调用获取教务验证码图片；不发送短信。

### 3.2 OB-005

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginAcademicScreen.kt:121`
- 原文：`请输入密码`
- 改写：`请输入教务密码`
- 理由：指出所属平台，与字段及帮助一致。
- 层级：输入校验。需产品确认：否。
- 事实：不新增格式规则，不混用学习通或洗浴密码。

### 3.3 OB-006

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginAcademicScreen.kt:122`
- 原文：`请输入验证码`
- 改写：`请输入图形验证码`
- 理由：与图片及字段命名一致。
- 层级：输入校验。需产品确认：否。
- 事实：仅在 `needCaptcha` 为真时必填，不改成每次登录都需要。

### 3.4 OB-007

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginAcademicScreen.kt:143`
- 原文：`${e.userMessage}（$detail）`
- 改写：`${e.userMessage}`
- 理由：明确删除附加的调试详情，主错误保留用户能理解的原因及恢复指令。
- 层级：错误状态。需产品确认：否。
- 事实：`$detail` 来自 `e.debugDetail`，当前截取到 140 字。这里删除的是技术片段，`${e.userMessage}` 保留；配置缺失等必要用户说明不能一起删。不提出新的日志或详情控件。

### 3.5 OB-008

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginAcademicScreen.kt:164`
- 原文：`提示`
- 改写：`教务登录帮助`
- 理由：标题直接说明帮助对象。
- 层级：帮助标题。需产品确认：否。
- 事实：找回密码入口仍在原操作区，不放入帮助。

### 3.6 OB-009

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginAcademicScreen.kt:165`
- 原文：`使用学号与教务密码登录；如需验证码，请按图输入。`
- 改写：`使用学号和教务密码。出现图形验证码时按图输入；看不清可刷新验证码。`
- 理由：保留所需账号类型和按需条件，补上现有恢复动作。
- 层级：帮助正文。需产品确认：否。
- 事实：271–272 行已有刷新验证码按钮；这里只提出说明，不新增控件，不移动“忘记密码？”。

### 3.7 OB-010

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginAcademicScreen.kt:166`
- 原文：`确定`
- 改写：`关闭帮助`
- 理由：说明按钮的实际动作。
- 层级：弹窗操作。需产品确认：否。
- 事实：只关闭帮助，不执行登录或授权。

### 3.8 OB-011

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginAcademicScreen.kt:179`
- 原文：`帮助`
- 改写：`教务登录帮助`
- 理由：图标的无障碍名称离开视觉上下文仍可理解，与弹窗标题一致。
- 层级：无障碍名称。需产品确认：否。
- 事实：仍只打开已有帮助弹窗。

### 3.9 OB-012

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginAcademicScreen.kt:202`
- 原文：`同步课表`
- 改写：`教务服务`
- 理由：用对象命名，避免把登录理解成所有课表已同步完成。
- 层级：介绍标题。需产品确认：否。
- 事实：`JwRepository.kt:105–123` 保存凭证并尝试校正当前学期，不在这里完成课表、成绩、考试的全量同步。

### 3.10 OB-013

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginAcademicScreen.kt:203`
- 原文：`使用学号与教务密码登录，查看课表、成绩及考试。`
- 改写：`登录后可查看课表、成绩和考试安排。`
- 理由：介绍说明用途，字段和帮助说明登录条件，减少重复。
- 层级：必要辅助说明。需产品确认：否。
- 事实：能力仍限于原文三项，不承诺登录时已同步所有数据。

### 3.11 OB-014

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginAcademicScreen.kt:206`
- 原文：`教务账号`
- 改写：删除该重复小标题（JSON 的 `rewrite` 为空串）。
- 理由：页面、介绍和字段已经说明对象，无须再重复一层标题。
- 层级：重复辅助标题。需产品确认：否。
- 事实：不是删除表单；全部字段和主按钮保留。这是删除文案的方案，本次不删除控件、不改布局。

### 3.12 OB-015

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginAcademicScreen.kt:229`
- 原文：`密码`
- 改写：`教务密码`
- 理由：在持久字段标签中说明所属平台，与校验及帮助统一。
- 层级：字段标签。需产品确认：否。
- 事实：不新增密码规则；保留显示/隐藏密码控件及无障碍名称。

### 3.13 OB-016

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginAcademicScreen.kt:266`
- 原文：`验证码加载中…`
- 改写：`图形验证码加载中…`
- 理由：明确加载对象，与字段名称统一。
- 层级：加载状态。需产品确认：否。
- 事实：保持 `captchaLoading` 原条件，不编造进度和完成时间。

### 3.14 OB-017

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginAcademicScreen.kt:266`
- 原文：`验证码加载失败`
- 改写：`图形验证码加载失败，可刷新`
- 理由：说明失败对象，指出旁边已有的恢复动作。
- 层级：错误状态。需产品确认：否。
- 事实：只使用现有“刷新验证码”，不添加重试控件或成功承诺。

### 3.15 OB-018

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginAcademicScreen.kt:278`
- 原文：`验证码`
- 改写：`图形验证码`
- 理由：字段、图片及空值校验使用同一术语。
- 层级：字段标签。需产品确认：否。
- 事实：保留按需显示和按需必填条件。

### 3.16 OB-019

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginAcademicScreen.kt:311`
- 原文：`无法打开找回密码页面`
- 改写：`找回密码页面未打开，可重试`
- 理由：说明已发生的结果，并提供再次点击原入口的动作。
- 层级：错误状态。需产品确认：否。
- 事实：仅在外部链接打开失败时出现，不是密码修改结果。保留 316 行“忘记密码？”及其位置；后续落地须遵守用户指定的主按钮下方、取消/稍后绑定右侧约束，本稿不调整布局。

## 4. 逐项改写：洗浴登录

### 4.1 OB-020

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginShowerScreen.kt:187`
- 原文：`登录大白U帮，查看空闲设备、排队及账单。`
- 改写：`登录大白U帮后，可查看空闲设备、排队状态和账单。`
- 理由：明确排队状态这一查看对象，保留品牌与登录后的用途。
- 层级：辅助说明。需产品确认：否。
- 事实：不扩写成自动预约、排队或设备启动。

### 4.2 OB-021

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginShowerScreen.kt:190`
- 原文：`短信验证`
- 改写：`短信登录`
- 理由：表单标题说明当前登录方式，与密码登录平行。
- 层级：表单分组标题。需产品确认：否。
- 事实：只是表单名称，不表示已经验证；仍需主按钮提交登录。

### 4.3 OB-022

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginShowerScreen.kt:190`
- 原文：`账号密码`
- 改写：`密码登录`
- 理由：与短信登录使用同类名称，不把输入内容和方式并列。
- 层级：表单分组标题。需产品确认：否。
- 事实：手机号、密码两个既有字段与校验保留。

### 4.4 OB-023

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginShowerScreen.kt:243`
- 原文：`验证码已发送`
- 改写：`验证码已发送至当前手机号`
- 理由：明确发送归属，不沿用旧号码的成功状态。
- 层级：字段辅助状态。需产品确认：否。
- 事实：只在 `smsSentToCurrent` 为真时显示，不额外暴露号码；不表示已验证或验证码仍有效，60 秒只代表重发冷却。

### 4.5 OB-024

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginShowerScreen.kt:243`
- 原文：`请先获取当前手机号的验证码`
- 改写：`先向当前手机号发送验证码`
- 理由：说清发送动作和对象，与现有按钮对应。
- 层级：字段辅助指引。需产品确认：否。
- 事实：只用于当前号码没有对应发送记录的分支；更改手机号清空验证码的逻辑不变，不新增控件。

### 4.6 OB-025

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginShowerScreen.kt:274`
- 原文：`if (sendingSms) "正在发送验证码…" else if (useSms) "密码登录" else "短信登录（发送验证码）"`
- 改写方案：`if (sendingSms) "正在发送验证码…" else if (useSms) "改用密码登录" else if (smsSentToCurrent && resendSeconds > 0) "改用短信登录" else "短信登录（发送验证码）"`
- 理由：同一入口按真实后果命名，区分切换表单、发送短信和提交登录。
- 层级：分状态次操作方案。需产品确认：否，行为已有源码证据。
- 事实：发送中仍为“正在发送验证码…”；短信表单下只切回密码表单，写“改用密码登录”；密码表单下，同号仍在冷却时只切回短信表单，写“改用短信登录”；其他情况仍是“短信登录（发送验证码）”，同一点击先发送，成功后切换。源码目前没有单列冷却状态文字，以上只是现有控件的文案分支方案。
- 约束：不拆按钮、不取消正常入口的发送副作用、不改 `sendSms()`，文案条件须与原同号 60 秒判断一致。`${resendSeconds} 秒后重新发送` 和当前手机号条件保留；登录仍通过主按钮提交，冷却不等于验证码有效期。

### 4.7 OB-026

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/LoginShowerScreen.kt:299`
- 原文：`登录状态仅存本机；仅限本人账号查询及设备启停。`
- 改写：`登录状态仅保存在本机。仅限使用本人账号查询和启停设备。`
- 理由：用完整短句和用户动词表达限制。
- 层级：必要限制说明。需产品确认：否。
- 事实：保留本机保存、本人账号、查询和启停；不说登录请求不发送平台，不增加设备归本人所有的条件。

## 5. 逐项改写：电费账号与房间绑定

### 5.1 OB-027

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:211`
- 原文：`房间已绑定，请选择「使用」`
- 改写：`房间已绑定，请在上方选择「使用房间」。`
- 理由：指向实际已绑定列表，与 OB-036 按钮同名。
- 层级：校验与恢复指引。需产品确认：否。
- 事实：列表位于四级选择区上方；重复项在写入前返回，不再次调用 `bindRoom`。

### 5.2 OB-028

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:243`
- 原文：`提示`
- 改写：`电费绑定说明`
- 理由：明确帮助对象，区别说明与执行绑定的确认。
- 层级：帮助标题。需产品确认：否。
- 事实：沿用现有只读弹窗，不新增说明页。

### 5.3 OB-029

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:244`
- 原文：`仅支持本人宿舍，将绑定至当前账号。`
- 改写：`仅可绑定本人宿舍。绑定会写入当前完美校园账号，请核对学号和房间。`
- 理由：明确平台、当前账号、写入后果和核对对象。
- 层级：帮助正文与必要风险。需产品确认：否。
- 事实：当前账号是本页输入学号对应的电费账号，不必等于教务账号；不把自动带入说成已核验身份，不将上游写入说成仅在本机保存。

### 5.4 OB-030

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:245`
- 原文：`确定`
- 改写：`关闭说明`
- 理由：按钮只关闭说明，与真正“确认绑定”区分。
- 层级：帮助操作。需产品确认：否。
- 事实：只改变帮助可见状态，不提交绑定。

### 5.5 OB-031

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:268`
- 原文：`帮助`
- 改写：`电费绑定说明`
- 理由：无障碍名称带对象，与弹窗主题一致。
- 层级：无障碍名称。需产品确认：否。
- 事实：只打开现有帮助，不为装饰图标增加重复描述。

### 5.6 OB-032

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:255`
- 原文：`确认将 ${zone?.name.orEmpty()} / ${build?.name.orEmpty()} / ${floor?.name.orEmpty()} / ${room?.name.orEmpty()} 绑定至当前完美校园账号？仅限本人宿舍。`
- 改写候选（现有正文内分行，不代表新增输入控件）：

  ```text
  当前完美校园学号：${account.trim()}
  房间：${zone?.name.orEmpty()} / ${build?.name.orEmpty()} / ${floor?.name.orEmpty()} / ${room?.name.orEmpty()}
  绑定会写入此账号。请核对学号和房间，仅限本人宿舍。
  ```

- 理由：候选补充当前学号，供用户核对实际写入哪个账号，不只显示“当前账号”的称谓。
- 层级：写入确认正文。**需产品确认 Q01**：是否展示当前学号、完整还是脱敏？`${account.trim()}` 是已有输入状态，但在确认正文属于新增展示，不能称现状已有。
- 事实：四个原有房间变量、顺序、本人宿舍限制、写入当前完美校园账号的后果都保留；“绑定本人房间？”、“确认绑定”和取消行为保留，不宣称已核验身份，本次不改布局。

### 5.7 OB-033

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:263`
- 原文：`绑定完美校园`
- 改写：`完美校园电费`
- 理由：标题用品牌及业务对象命名，动作由“绑定房间”承接。
- 层级：页面标题。需产品确认：否。
- 事实：品牌保留，不表示整个完美校园平台已绑定或教务已登录。

### 5.8 OB-034

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:291`
- 原文：`确认账号后选择本人宿舍；已绑定房间无需重复绑定。`
- 改写：`核对学号后选择本人宿舍。已绑定房间可直接使用。`
- 理由：指明核对对象和已有房间的下一步。
- 层级：辅助说明。需产品确认：否。
- 事实：用户核对不等于系统已验证身份；使用已有房间不重复写入，本人宿舍限制保留。

### 5.9 OB-035

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:307`
- 原文：`已从教务导入 ${jw.maskedStudentNo()}`
- 改写：`已填入教务学号 ${jw.maskedStudentNo()}，请核对`
- 理由：填入准确表达带入行为，不暗示同步或身份核验完成。
- 层级：字段辅助说明。需产品确认：否。
- 事实：变量、脱敏方式及显示条件保持；没有教务账号仍可独立填写电费学号。

### 5.10 OB-036

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:348`
- 原文：`使用`
- 改写：`使用房间`
- 理由：补足对象，与重复提示 OB-027 同名。
- 层级：列表操作。需产品确认：否。
- 事实：保存当前电费账号和本机选择，不重复调用上游 `bindRoom`；完整房间名和真实数量不删。

### 5.11 OB-037

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:432`
- 原文：`绑定会写入完美校园账号，请核对学号与房间。`
- 改写：`绑定会写入当前完美校园账号。请核对学号和房间。`
- 理由：拆开后果与动作，强调当前账号，保留关键风险。
- 层级：必要风险说明。需产品确认：否。
- 事实：431 行“仅绑定本人宿舍”保留，不缩成“仅用于查询”或“仅本机保存”，学号与房间都需核对。

### 5.12 OB-038

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:339`
- 原文：`bound.roomVerify`（实际 `Text` 动态参数，非字符串字面量）。
- 改写候选：仅在确认该值只用于接口校验后，删除这一无标签辅助行；若用于用户核对，保留原值并补充经确认的业务名称。
- 理由：没有证据就不能将原始标识擅自叫作房号，也不能为精简直接删掉。
- 层级：辅助动态信息、条件删除方案。**需产品确认 Q02**：它是否有用户核对用途，业务名称是什么？确认前保留原值。
- 事实：`bound.fullName` 完整房间名及四级核对信息始终保留；本次未删除控件，不虚构现有编号标签、展开区或详情控件。

### 5.13 OB-039

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindElectricScreen.kt:234`
- 原文：`绑定失败：${e.userFacingMessage()}`
- 改写候选：`未能确认绑定结果：${e.userFacingMessage()}。请先核对完美校园的已绑定房间，勿重复绑定。`
- 理由：异常可能发生在写入后，不能让“失败”暗示一定未绑定，再引导重复写入。
- 层级：写入结果不确定反馈。**需产品确认 Q03**：能否区分未发出、明确拒绝、结果未知，并确定真实核对路径？候选只用于结果未知，不覆盖明确拒绝。
- 事实：219 行先保存账号、220 行写入房间、222–224 行可能补查，随后还保存本机选择；动态原因保持，不承诺写入已撤销。当前列表不保证失败后刷新，本稿不虚构刷新按钮或自动重试；232 行 `AppError` 的用户原因分支也需按结果是否明确联动评估。

## 6. 逐项改写：绑定完成与提醒

### 6.1 OB-040

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindDoneScreen.kt:109`
- 原文：`绑定完成`
- 改写：`账号设置`
- 理由：用页面对象命名，避免用户跳过部分或全部账号时仍被告知绑定已完成。
- 层级：页面标题。需产品确认：否。
- 事实：各步可跳过、`boundCount` 可为 0；137 行“设置完成”和进入应用操作保留，不增加绑定门槛。

### 6.2 OB-041

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindDoneScreen.kt:139`
- 原文：`四个账号已就绪。`
- 改写：`四个平台的账号信息已保存。`
- 理由：本页只检查本机信息非空，无法证明所有账号当前可用。
- 层级：保存结果概述。需产品确认：否。
- 事实：只改 `boundCount == 4` 分支；另一分支 `已保存 $boundCount 个账号，其余的可以稍后补上。` 保留变量、计数与可稍后添加事实。不改成已验证、全部功能可用或已同步全部数据。

### 6.3 OB-042

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindDoneScreen.kt:147`
- 原文：`教务系统`
- 改写：`教务`
- 理由：状态列表与我的、凭证中心和引导步骤统一平台名称。
- 层级：平台行标题。需产品确认：否。
- 事实：与 `AccountStatus.kt:36–40` 对应；登录页“登录教务系统”及其凭证要求保留。

### 6.4 OB-043

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindDoneScreen.kt:157`
- 原文：`大白U帮`
- 改写：`洗浴（大白U帮）`
- 理由：同时说明统一服务名称与必要品牌，便于对应生活页。
- 层级：平台行标题。需产品确认：否。
- 事实：品牌不删、不改写，不把洗浴凭证并入其他账号。

### 6.5 OB-044

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindDoneScreen.kt:162`
- 原文：`完美校园`
- 改写：`电费（完美校园）`
- 理由：明确电费和平台品牌的关系，与全局服务名称对应。
- 层级：平台行标题。需产品确认：否。
- 事实：不宣称整个完美校园平台已登录或所有功能可用。

### 6.6 OB-045

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindDoneScreen.kt:148`
- 原文：`凭证已保存 · 学号 ${ServiceLocator.jwRepository.maskedStudentNo()}`
- 改写：`学号 ${ServiceLocator.jwRepository.maskedStudentNo()}`
- 理由：行尾已有“已保存”，辅助行只承担账号信息，避免重复。
- 层级：账号辅助信息。需产品确认：否。
- 事实：动态表达式与脱敏方式完整保留；保存事实由现有徽标承接，不说验证或同步已完成。

### 6.7 OB-046

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindDoneScreen.kt:148`
- 原文：`未绑定，可在凭证中心添加`
- 改写：`在「我的 → 平台账号」打开凭证中心添加`
- 理由：辅助行说明可找到的后续路径，未绑定由行尾徽标承担。
- 层级：未绑定时的下一步。需产品确认：否。
- 事实：与 OB-052 配套；“我的”的“平台账号”各行进入凭证中心，不假称新增了同名按钮，不改凭证中心名称。

### 6.8 OB-047

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindDoneScreen.kt:158`
- 原文：`凭证已保存 · 手机 ${ServiceLocator.showerRepository.maskedMobile()}`
- 改写：`手机号 ${ServiceLocator.showerRepository.maskedMobile()}`
- 理由：保存状态由行尾承担，手机号与登录字段用词一致。
- 层级：账号辅助信息。需产品确认：否。
- 事实：保留完整动态表达式和脱敏，不新增号码明文；“已保存”不改成会话已验证。

### 6.9 OB-048

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindDoneScreen.kt:158`
- 原文：`未绑定，可稍后添加`
- 改写：`在「我的 → 平台账号」打开凭证中心添加`
- 理由：给出真实添加去向，避免笼统的稍后。
- 层级：未绑定时的下一步。需产品确认：否。
- 事实：凭证中心可单独登录洗浴账号，与 OB-052 状态徽标配套，不要求同时绑定其他平台。

### 6.10 OB-049

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindDoneScreen.kt:163`
- 原文：`已绑定 · 学号 ${cred.electricAccount.take(4)}****`
- 改写：`学号 ${cred.electricAccount.take(4)}****`
- 理由：本页只检查已存学号，不能据此证明房间绑定成功；“已保存”徽标承担真实状态。
- 层级：账号辅助信息。需产品确认：否。
- 事实：原脱敏表达式保留。`bindAccount` 先于 `bindRoom` 保存学号，因此即使房间写入失败，`electricAccount` 仍可能非空，不可升级成绑定或验证成功。

### 6.11 OB-050

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindDoneScreen.kt:163`
- 原文：`未绑定，可稍后添加`
- 改写：`在「我的 → 平台账号」打开凭证中心添加`
- 理由：提供真实电费绑定入口，未绑定由徽标说明，减少重复。
- 层级：未绑定时的下一步。需产品确认：否。
- 事实：仍可不绑定而进入应用，与 OB-052 配套。与 OB-048 候选相同但来源不同，分别记录，不省略电费分支。

### 6.12 OB-051

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindDoneScreen.kt:173`
- 原文：`上课、考试、低电费`
- 改写：`上课、考试和宿舍电量不足提醒。系统可能请求通知权限，不允许也可进入应用。`
- 理由：说明监测对象为宿舍剩余电量，并在系统授权前交代拒绝不会阻止进入。
- 层级：提醒辅助条件。需产品确认：否。
- 事实：`ReminderWorker.kt:35–47` 按 kWh 阈值判断，不是金额或手机电池。开关和进入按钮可能触发通知授权，拒绝仍执行进入；不说开关已开等于系统已授权，不承诺所有提醒已启用或准时送达。仅利用既有辅助文字，不新增权限控件。

### 6.13 OB-052

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindDoneScreen.kt:219`
- 原文：`待添加`
- 改写：`未绑定`
- 理由：徽标统一报告状态，与我的及凭证中心一致；是否添加由用户选择。
- 层级：状态徽标。需产品确认：否。
- 事实：只改 `ok=false` 分支，`ok=true` 的“已保存”保持。与 OB-046、OB-048、OB-050、OB-053 配套。学习通原有作业页添加入口保持。

### 6.14 OB-053

- 位置：`app/src/main/java/com/union/campus/ui/screens/onboarding/BindDoneScreen.kt:153`
- 原文：`未绑定，可在学习通作业页添加`
- 改写：`可在学习通作业页添加`
- 理由：徽标承担未绑定状态，辅助句只说明原有添加入口，与其他平台行保持分工。
- 层级：未绑定时的下一步。需产品确认：否。
- 事实：仅删除重复状态前缀，仍是原有学习通作业页，不更改 `HomeworkLoginScreen` 或已保存时的动态账号。

## 7. 关键事实与行为边界

以下只读旁证路径均相对 `app/src/main/java/com/union/campus/`；完整来源及 17 条事实同时保存在 JSON 的 `retainedFacts`。

1. **账号独立、绑定可跳过。** `app/UnionApp.kt:130–212` 支持各步跳过、从凭证中心独立进入及返回调用页。欢迎页跳过只导航到今天页（134–137），没有设置 `boundDone`；冷启动仍按该标志选择入口（88–90）。不能把文案改成永久跳过或所有服务都可用。
2. **五步引导不是五个 Tab。** `navigation/Routes.kt:85` 的 Tab 为今天、课表、教务、生活、我的。保留教务 / 学习通 / 洗浴（大白U帮）/ 电费（完美校园）映射，以及 `Routes.kt:75` 的“凭证中心”名称。
3. **教务登录不等于全部同步完成。** `data/repo/JwRepository.kt:105–123` 保存凭证、清理旧缓存并尝试校正当前学期；课表、成绩和考试需后续获取。图形验证码按需出现，不增加每次必填条件。
4. **短信入口的真实副作用。** `LoginShowerScreen.kt:101–129、259–275` 在正常密码模式下发短信，发送成功后切换；同号 60 秒内只切换不重发。验证码须对应当前号码，变号清空已填验证码，冷却秒数来自真实 `resendSeconds`。重发冷却不能写成验证码有效期，切换模式也不是提交登录。
5. **本机保存与平台请求有区别。** `data/store/CredentialStore.kt:15–17、73–84` 将凭证加密存于本机；这不能扩写成登录时不向对应平台发送信息。教务和洗浴本机保存说明保留。
6. **电费学号带入不等于核验。** `BindElectricScreen.kt:100–120` 优先带入教务学号，否则用已存电费账号；账号仍可编辑，教务登录不是前置条件。输入至少 6 字符触发请求只是代码门槛，不是已确认的合法学号格式。367 行“输入学号后自动加载”作为初始园区提示保留，不据此承诺加载必定成功；失败由既有错误区说明，不虚构重试按钮。
7. **已有房间可复用，新房间会写入。** `data/repo/ElectricRepository.kt:114–124` 的查询不改变已保存账号；`BindElectricScreen.kt:178–188` 的“使用房间”保存当前账号和本机选中房间，不重复调用 `bindRoom`。新绑定先保存当前账号，再写入上游（219–227）；仅限本人学号和宿舍，完整账号/房间核对要求不能删。
8. **写入后仍可能失败。** `BindElectricScreen.kt:219–234` 在 `bindRoom` 后还有查询与选择保存；`data/repo/ElectricRepository.kt:264–275` 不自动重试写入。不能说出现异常就一定没绑定，也不能让错误暗示直接重复提交安全。Q03 的候选须经状态与恢复路径确认。
9. **已保存不等于已验证。** `BindDoneScreen.kt:101–106` 只检查四个本机字段是否非空；没有实时体检，也不检查房间是否绑定。尤其电费学号可在写入前保存。保存数与徽标不升级为账号有效、全部功能可用或房间绑定成功。
10. **通知拒绝仍可进入。** `BindDoneScreen.kt:97–99、175–193` 可能请求系统通知权限，不以授权结果阻拦进入。`work/ReminderWorker.kt:15–16、35–47` 按宿舍剩余度数提醒且不保证准时；不能写成开启即授权或准时送达。
11. **找回密码位置保持。** `LoginAcademicScreen.kt:302–317` 的入口不移入帮助、不提出布局更改；后续落地须保持用户指定的主按钮下方、取消/稍后绑定右侧。源码静态结构为 `Column` 中两个全宽按钮，本次未做实机定位，不能声称验证了右侧坐标。
12. **无障碍信息按功能保留。** `OnboardingIntro.kt:36、48` 的装饰图标空描述与错误 `Polite liveRegion` 保留；原有显示/隐藏密码、图形验证码描述清楚，不为精简删除，也不为装饰图标添加重复朗读。

## 8. 需产品确认的 3 项

- **Q01 · OB-032：** 绑定确认正文是否新增当前学号展示，完整还是脱敏？原有账号/房间核对要求保持，候选不代表现状已有账号值。
- **Q02 · OB-038：** `roomVerify` 的用户业务用途是什么？无用途才删除辅助行；有用途则保留并确认名称，不能擅自叫房号。
- **Q03 · OB-039：** 如何区分写入未发出、明确拒绝、结果未知，用户如何实际核对绑定结果？候选不承诺已有自动刷新或撤销，也不鼓励直接重复提交。

这些问题供主代理和产品后续统一决策；不在本次报告阶段等待确认，也不修改任何行为。

## 9. 3 个普遍问题

1. **同一对象重复解释。** 页面标题、介绍、小标题、状态副文案多层重复。标题说对象，辅助只补用途、条件或下一步；保存状态由现有徽标承接。对应 OB-001、OB-013、OB-014、OB-045、OB-047。
2. **把存储事实提升为结果承诺。** “四个账号已就绪”“已绑定”和“同步课表”可能超出本页证据。区分已保存、实时验证、房间写入、数据获取和通知权限。对应 OB-012、OB-040、OB-041、OB-049。
3. **泛化动作与实现信息混入。** “提示 / 确定 / 使用”缺少对象，调试详情和无标签标识增加理解成本。按钮说明真实动作，图标名称带对象；错误保留用户原因，业务不明的标识先确认。对应 OB-007、OB-008、OB-010、OB-011、OB-036、OB-038。

## 10. 3 个慎用或禁用候选

1. **慎用无对象的“提示 / 确定 / 使用”。** 候选用“教务登录帮助 / 关闭帮助 / 电费绑定说明 / 使用房间”。已在明确上下文中的“确认绑定”“取消”“稍后绑定”保留，不机械换词。
2. **本机字段判断时禁用“已就绪 / 已验证 / 全部功能可用”。** 改为“已保存”或“账号信息已保存”；“已绑定”也不能替代真实房间写入结果核对。
3. **缺少依据时禁用“直接登录 / 重新绑定即可 / 开启即可准时收到提醒”。** 不用短句压掉发送副作用、当前手机号、真实秒数、本人账号/宿舍、写入后果或通知权限条件。

## 11. 验证记录

- 全部 6 个文件、1487 行全量覆盖；文件清单与实际目录一致。`HomeworkLoginScreen` 无改写条目。
- 共 53 项建议：欢迎 3、教务登录 16、洗浴登录 7、电费绑定 13、完成与提醒 14、通用引导组件 0。清楚的原文与无固定文案组件明确保留，没有为数量新增建议。
- 3 项建议标记需产品确认，对应 Q01 / OB-032、Q02 / OB-038、Q03 / OB-039；其余 50 项无需事实决策。待确认方案未被视作已实施。
- JSON 可解析，必需字段齐全；两份文件严格 UTF-8 解码通过。53 项原文全部在对应源码真实行号匹配；动态变量保持，OB-007 的 `$detail` 属于明确删除的调试片段，OB-038 属于需确认的条件删除方案。
- Markdown 恰有 53 个唯一条目，与 JSON 的位置、原文、改写逐项一致；分批写入产生的重复段落已删除。多行确认正文及明确删除项也已核对。
- 基线 HEAD 保持 `ec7e5524f37417b45252ae4677941680d7f2a89f`；`app` 与 HEAD 无差异且没有新增未跟踪文件。本次仅写入 `docs/audit/ui-copy-audit/05-onboarding.md` 与 `.json`，没有提交、推送或外部写入。
- 未运行应用构建或应用测试：交付是静态文案方案，未改源码、布局、行为。未声称经过实机显示、宽度或坐标验证；后续落地仍须按实际组件检查文字展示。
