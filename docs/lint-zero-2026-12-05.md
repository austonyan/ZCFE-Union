---
title: lint 清零记录（2026-12-05）
date: 2026-12-05
status: 已完成
tags:
  - 实施记录
---

# lint 清零记录（2026-12-05）

基线：0 error / 30 warnings / 3 hints（合计 33 条，报告见 `app/build/reports/lint-results-debug.txt`）。
目标：清零后把门槛收紧为 **0 error / 0 warning / 0 hint**（`warningsAsErrors = true`），并保持 CI 真实拦截。

## 1. 33 条清单与处置

| # | 检查项 | 位置 | 处置 |
| --- | --- | --- | --- |
| 1 | DefaultLocale | ShowerSessionScreens.kt:161 | **修复**：`String.format(Locale.ROOT, "%02d:%02d", …)`。时钟是纯数字展示，ROOT 固定数字/冒号不随设备语言漂移 |
| 2-5 | NewerVersionAvailable ×5 | gradle/libs.versions.toml（kotlin ×2、serializationJson、aboutlibraries ×2） | **忽略**：见 §4，app/lint.xml `severity="ignore"` |
| 6-7 | ModifierFactoryExtensionFunction ×2 | PrismDragSnap.kt:34 / :66 | **修复**：见 §3，改为 `Modifier` 扩展工厂 |
| 8-13 | ModifierParameter ×6 | ElectricScreens.kt:334、ExpiredDetailScreen.kt:25、PrismComponents.kt:745、PrismSwitch.kt:49、ShowerComponents.kt:328、ShowerScreens.kt:103 | **修复**：`modifier: Modifier = Modifier` 挪到第一个可选参数位 |
| 14 | GetInstance（ECB） | ElectricCrypto.kt:13 | **豁免**：见 §2，行级 `@Suppress("GetInstance")`，加密逻辑零改动 |
| 15 | DataExtractionRules | AndroidManifest.xml:13 | **修复**：新增 `res/xml/data_extraction_rules.xml`（cloud-backup 与 device-transfer 全域 exclude），Manifest 挂 `android:dataExtractionRules`；另因 minSdk 26 < 31，lint 要求补 Android 11- 通道——新增 `res/xml/backup_rules.xml`（`full-backup-content` 全域 exclude）并挂 `android:fullBackupContent`；`allowBackup="false"` 保留兜底 |
| 16-18 | AutoboxingStateCreation ×3（hint） | PrivacyScreen.kt:87、ShowerComponents.kt:377、ShowerSessionScreens.kt:78 | **修复**：分别改 `mutableLongStateOf` / `mutableLongStateOf` / `mutableIntStateOf` |
| 19-28 | AutoboxingStateValueProperty ×10 | TimetableScreen.kt（290/295/297/319/357/358/375/449/460/491，均为 `weekOffsetState`） | **修复**：读写统一走 `.floatValue`，见 §5 |
| 29-32 | UseKtx ×4 | ClassReminderWorker.kt:274/277、LockGate.kt:67、UnionNotifications.kt:96 | **修复**：`SharedPreferences.edit()` 链式调用改为 core-ktx `edit { }` 扩展（自动 apply，语义不变） |

处置汇总：修复 26 条（含 3 hints）、豁免 1 条、忽略 5 条。

## 2. ECB 豁免依据（绝不改加密逻辑）

`ElectricCrypto.decryptLoginCheck` 用 `AES/ECB/PKCS5Padding` 解密电费（完美校园 智能水电）loginCheck 结果。**ECB 是教务/完美校园 H5 对端协议决定的**：密文由服务端以 ECB 加密下发，客户端是纯解密方——改用 CBC/GCM 首先没有 IV 来源（密文里不带 IV），其次解不出任何数据。

风险本就有限：密钥由服务端协议下发、代码里是协议常量，只用于解密这一段结果，本地没有「自己用 ECB 加密存储敏感数据」的场景。因此只加行级 `@Suppress("GetInstance")` + 依据注释，函数体一行未动。

## 3. PrismDragSnap 的选择：改成 Modifier 扩展工厂

`rememberFollowDrag` / `rememberFollowDragFloat` 读代码确认：它们**实际构造并返回 Modifier**（内部 `rememberCoroutineScope` + `rememberDraggableState` 后拼出 `Modifier.draggable(...)` 返回），不是返回状态对象的 remember 工厂。按 Compose 规范走正规改法：

- `fun rememberFollowDrag(...)` → `fun Modifier.followDrag(...)`；`rememberFollowDragFloat` → `Modifier.followDragFloat`。保持 `@Composable`（内部仍需 remember 手势状态，语义不变）。
- 返回值改为 `this.then(Modifier.draggable(...))`——消费 receiver，满足 `ModifierFactoryIgnoredReceiver`。
- 调用点从「`val weekDrag = rememberFollowDragFloat(...)` + `.then(weekDrag)`」变成链式 `.followDragFloat(...)`，modifier 拼接顺序与原先完全一致（draggable 仍在 clipToBounds 之后）。共 2 个调用点（TimetableScreen 课表周切换、PrismWheelPicker 数值滚轮），均同步更新。
- 不采用 `@Suppress` 误判豁免：这两个函数不是误判对象，规范改法成本可控（2 个调用点）且 API 语义更准确。

## 4. NewerVersionAvailable 忽略理由

依赖「有新版本可用」是**专项工作**的提示，不是每次 lint 都该背的债：升级 Kotlin/serialization/aboutlibraries 需要回归编译、Compose 行为与基准配置组合，当前 `kotlin 2.3.0 + serialization-json 1.12.0 + aboutlibraries 14.2.1` 是 Now in Android 示例工程同款已知良好组合。该检查常驻 CI 只会持续制造无法立即处理的噪音，因此在 `app/lint.xml` 整体 `severity="ignore"`，升级走专项提交时再统一处理。

## 5. weekOffsetState 的读写姿势（10 条 AutoboxingStateValueProperty）

状态**本来就是** `mutableFloatStateOf`（创建侧无装箱），问题只在 10 处读写用了 `.value`（泛型 `State<Float>` 接口访问，每帧读写伴随自动装箱）。任务建议的 `by remember { mutableFloatStateOf(0f) }` 属性委托姿势在这里**不适用**：`weekOffsetState` 要作为状态对象整体传给 `Modifier.followDragFloat(offset = weekOffsetState)`（`MutableFloatState` 实现了 `MutableState<Float>`），`by` 委托会把状态对象藏进委托里、丢失这个命名引用。

因此采用 lint 推荐的访问姿势：**全部 10 处统一改为 `.floatValue`**（原生 float 读写、零装箱），行为完全一致；滑动动画热路径（graphicsLayer 每帧读、draggable 每帧写）比原 `.value` 还少一次装箱拆箱。这与「优先属性委托」的目标一致——委托姿势只是消除显式 `.value` 的一种手段，`.floatValue` 是同一目标下更贴合现状的手段。

## 6. 门槛收紧

- `app/build.gradle.kts` 新增 `lint { warningsAsErrors = true }`（`abortOnError` 默认开启）：warning/hint 全部升级为 error，任何新告警都会让 `lintDebug` 构建失败。
- 拦截链路验证：`.github/workflows/ci.yml` 的 lint job 跑 `./gradlew :app:lintDebug --stacktrace`——lint 失败即 job 失败，与 build job 并行互不遮挡，门槛真实生效；CI 仅同步更新了该步骤的注释文字，逻辑零改动。
- `app/lint.xml` 的 `severity="ignore"` 优先级高于 `warningsAsErrors`，ignore 不会被升级成 error，豁免依然生效。
- 发版侧（release.yml verify）同样跑 `lintDebug`，自动继承该门槛。

## 7. 验证

`./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --stacktrace`

- 单元测试 196 项全绿；
- lint 0 error / 0 warning / 0 hint，报告中不残留本清单任何条目；
- 两个 pending commit（widget `9dc6233`、baseline profile `19c0731`）内容未动。

收尾补修（首次构建暴露、已随本次一并提交）：

- KTX `edit { }` 的 lambda 接收器就是 `SharedPreferences.Editor`，4 处初稿误写成 `it.putXxx(...)` 导致 `Unresolved reference 'it'`（LockGate.kt、ClassReminderWorker.kt ×2、UnionNotifications.kt），统一改为隐式接收器写法。
- `NullStatus` 的 `modifier` 前移后，ShowerScreens.kt 有一处位置传参把 subtitle 字符串落进了 `modifier` 槽（`Argument type mismatch`），改为具名 `subtitle = ...`。
