---
title: 可访问性 contentDescription 补全 + TalkBack 走查（2026-12-02）
date: 2026-12-02
status: 已完成
tags:
  - 审计
---

# 可访问性 contentDescription 补全 + TalkBack 走查（2026-12-02）

卡片：0.3 版本工作 / 补全可访问性 contentDescription + TalkBack 走查

## 1. 审计口径

原始卡片里的「95 处 Icon / 77 处 contentDescription」是 `grep` 计数，把
`CourseDetailIcon`、`CheckResultIcon`、`setSmallIcon`、`TrailingIcon` 等非 Icon
调用也算进去了。按真实 `Icon(` 调用重新扫描（`app/src/main/java`）：

- `Icon(` 调用点 86 处（截至本卡片工作树，含未提交的启动页改动）；
- 其中 79 处 `contentDescription = null`，全部是装饰性图标：
  - 主要文字就在旁边的图标：卡片标题、行尾箭头、指标卡、警示图标、学习通/洗浴入口等；
  - 选项卡中的图标：底部导航/侧边导航用 `Text(tab.title)` 承担名称，图标置 null，
    由 `selectable(role = Role.Tab)` + `selectableGroup()` 合并朗读（见 [`docs/audit/audit-m3-report-2026-11-19.md`](audit-m3-report-2026-11-19.md)）；
  - 开关滑块内的勾、下拉展开箭头、输入框前置图标等，语义由控件本身承担；
  - `PrismSwitch` 的 `interactive = false` 形态使用 `clearAndSetSemantics {}`，不会被重复朗读。
- 7 处 `Icon(` 直接带标签（如 `返回`、`刷新`、`隐藏密码/显示密码`、`切换房间`）；
- 其余功能性图标按钮统一走 `PrismIconButton(icon, contentDescription = ...)`（参数必填），
  由按钮节点合并朗读；另有周切换「上一周/下一周」、成绩「刷新/复制」、洗浴「刷新/钱包」、
  教室筛选「日期箭头/清除 `$label`」等独立标签。

本次在审计过程中核对了每个 `Icon(` 的上下文，没有发现「图标可点击但没有任何名称」的漏网项；
真正需要修的是若干**名称与实际动作/目标不符**或**与可见文字重复**的标签，来自仓库已有的
`docs/audit/ui-copy-audit/*.json`。

## 2. 本次修改

| 审计 ID | 文件:行 | 修改 | 原因 |
| --- | --- | --- | --- |
| SHW-16 | `ui/screens/life/ShowerScreens.kt:860` | `"钱包"` → `"查看钱包与账单"` | 写出动作和实际目标，与钱包页标题一致 |
| FLT-01 | `ui/screens/life/ClassroomFilters.kt:248` | `onClickLabel = "清除$label"` | 多个筛选都有清除，动态值说明清除对象 |
| FLT-02 | `ui/screens/life/ClassroomFilters.kt:258` | 图标 `contentDescription = "清除$label"` | 与同一按钮的 onClickLabel 对齐 |
| ST-017 | `ui/screens/study/GradesScreen.kt:303` | `"分享"` → `"复制成绩"` | 实际只写剪贴板，没有系统分享面板 |
| ST-017 | `ui/screens/study/DetailScreens.kt:251` | `"分享"` → `"复制成绩"` | 同上 |
| ME-069 | `ui/screens/me/PrivacyScreen.kt:180` | `"始终开启"` → `null` | 同一行可见文字「始终开启」已表达状态，勾号不再重复朗读 |
| OB-031 | `ui/screens/onboarding/BindElectricScreen.kt:281` | `"帮助"` → `"电费绑定说明"` | 名称带上作用对象，与帮助弹窗标题一致 |
| ST-009 | `ui/screens/study/TimetableScreen.kt:390` | `"课程表设置"` → `"课表设置"` | 与目标页标题/路由命名一致 |
| ST-009 | `ui/screens/study/TimetableSettingsScreen.kt:91` | 页标题 `"课程表设置"` → `"课表设置"` | 同上，图标名与落地页标题对齐 |

之前的 `OB-011`（教务登录帮助）已在本工作树生效，未再改动。
底部导航/侧边导航、各 Tab 根页、表单、对话框按钮逐一走查后无需新增标签：
导航项、表单字段、弹窗标题/正文/按钮的语义即朗读内容。

## 3. TalkBack 走查

设备与环境：

- MuMu Player 12.3.0.4604，Android 12（API 31），物理 1092×1920 @273dpi；
- TalkBack：Android Accessibility Suite 17.1.0.1003738110（versionCode 60236136，
  `com.google.android.marvin.talkback`），Aptoide 镜像安装；
- 语音：MuMu 镜像没有 TTS 引擎，安装经典 eSpeak 1.48.15（`com.reecedunn.espeak`），
  用 root 把 APK 自带的 `espeak-data`（含 `voices/asia/zh`）放到
  `/data/user/0/com.reecedunn.espeak/app_voices/espeak-data`，并设为默认合成器；
  TalkBack 日志出现 `nativeSynthesize` / `nativeSetVoiceByProperties(language=zh)`，中文正常出声。
- 走查时用 `input tap` 验证真实触摸目标，并用 DPAD/Enter 做可复现的焦点遍历；
  TalkBack 焦点框（绿框）、朗读调用、页面切换三者对照。走查结束后已关闭 TalkBack、
  恢复 `wm size/density`，模拟器留给其他调试使用。

走查路径与结果：

1. **欢迎页**：焦点落在标题「郑财校园」；依次经过「开始绑定」「暂不绑定」；
   激活「暂不绑定」进入「今天」。见 `../img/accessibility-talkback/welcome-focus.png`。
2. **底部导航（手机宽度 1080×2340 @420，PrismDock）**：依次点按
   课表→教务→生活→我的→今天，页面均正确切换；焦点框落在选中 Tab 上，
   Tab 由图标 + 文字合并成一个焦点（图标本身 null，不重复朗读）。
   五个 Tab 切换期间共触发 12 次 TTS 合成。
   见 `dock-timetable.png`、`dock-life.png`、`dock-me.png`。
3. **侧边导航（平板宽度，PrismNavigationRail）**：同一组件在 1092×1920 下走
   今天/课表/教务/生活/我的，页面切换正常，朗读正常。
4. **表单**：我的 → 教务（未绑定）→「登录」进入教务登录；
   用键盘焦点进入「学号」字段，`input text` 写入 `20230001`，字段焦点框和朗读正常；
   焦点移动到「教务登录帮助」按钮，激活后打开 `PrismAlertDialog`：
   弹窗打开时焦点先落在正文，下一焦点为「关闭帮助」按钮，Enter 关闭后焦点回到返回按钮。
   见 `login-form-id.png`、`dialog-login-help.png`。
5. **对话框按钮**：在已填写学号的登录页按返回，`DiscardInputGuard` 弹出「放弃填写？」；
   焦点依次经过正文、「继续填写」「放弃填写」；激活「继续填写」后弹窗关闭、
   已填内容保留。见 `dialog-discard.png`。
6. **表单字段/开关朗读**：密码字段的可视性切换按钮带 `显示密码/隐藏密码` 动态标签；
   学习通登录页的「记住密码」为 `PrismSwitch`，勾选状态会随焦点朗读。

说明：MuMu 的手势注入（`adb input swipe`）在 TalkBack 开启时会被应用层横向分页
或滑块拖动先消费，因此走查中以点按 + 键盘焦点遍历作为可复现路径；真实手指的
单指滑动/双击手势在真机上不受此限制。

## 4. 验证

- `./gradlew assembleDebug` 通过（exit 0），APK 25.4 MB。
- 现有语义回归测试仍覆盖：`AppTabNavigationTest`（5 个 `Role.Tab and hasText`）、
  `PrismIconButtonSemanticsTest`、`PrismModalAccessibilityTest`、`PrismChipSemanticsTest`、
  `PrismFieldAndOptionSemanticsTest`。

## 5. 结论

- 非装饰性图标均有可读标签；装饰性图标均为 `null` 且不会单独成为朗读焦点。
- TalkBack 在 MuMu 上可完成主路径：欢迎页进入、五个 Tab 切换、表单输入、
  弹窗打开/关闭与二次确认。
- 遗留限制：MuMu 无中文 TTS，走查依赖手动安装的 eSpeak；正式验收建议在带
  Google TTS 的真机/Google APIs 镜像上再听一遍音色与标点停顿。
