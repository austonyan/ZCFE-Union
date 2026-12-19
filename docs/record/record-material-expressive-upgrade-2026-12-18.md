---
title: 三档 UI 质感升级实施记录（Prism 材质 / Haze 玻璃 / 字体配色图标动效）
date: 2026-12-18
status: 已完成
tags:
  - 实施记录
---

# 三档 UI 质感升级实施记录（Prism 材质 / Haze 玻璃 / 字体配色图标动效）

- 日期：2026-12-18
- 范围：在既有 `prism` 设计层上完成三档质感升级——Tier 1 Prism 材质（阴影 / 渐变高光边 / MeshGradient / 有机形状）、Tier 2 Haze 玻璃（Dock / SnapSheet / AlertDialog 与回退）、Tier 3 字体 / 配色 / 图标 / 动效 / 共享元素（MiSans、MaterialKolor、Lucide、Lottie、SharedTransition）。同时升级工具链与依赖。不改业务语义、不 bump 版本号。
- 状态：**已完成**（校验记录见 §4，未做项见 §5）
- 后续（2026-12-19）：依真机反馈修复阴影 / 标题栏 / Mesh 性能，并**除底部 Dock 外**移除 Haze 实时模糊改静态玻璃，详见 §7；Dock 于 2026-12-19 晚恢复 Haze 2.2.0 清透玻璃并新增长按滑动选 Tab，详见 §8。本记录 §3.2 的 Haze / `PrismHaze` 描述与 §3.1 的 `dropShadow` / `innerShadow` 描述已于当日移除或替换（Dock 玻璃与 `PrismHaze.kt` 于 §8 恢复）。

## 1. 方案总览

三档升级按「材质 → 玻璃 → 字体/配色/图标/动效」分层推进，尽量把视觉增强做成可回退的加法：

```text
工具链            Gradle 9.9.3 / AGP 9.5.3 / Kotlin 2.4.21（Compose BOM 2026.09.00 / material3 1.5.0 保持不动）
新增依赖          Haze 2.2.0、MaterialKolor 6.1.0、Lucide 2.2.1、Lottie 6.7.1
移除              material-icons-extended、res/font/roboto_flex.ttf
Tier 1 材质       ui/prism/{PrismShadow,PrismMesh,PrismOrganicShape}.kt + PrismEdge / PrismCard 等接入
Tier 2 玻璃       ui/prism/PrismHaze.kt + PrismNavigationScaffold / PrismDock / PrismSnapSheet / PrismAlertDialog
Tier 3 字体配色   res/font/misans_vf.ttf + Type.kt；theme/ThemePresets.kt（MaterialKolor）
Tier 3 图标动效   Lucide 全量替换 + ui/common/PrismLottie.kt + ui/common/SharedTransition.kt
```

设计规范现状同步到 [`docs/reference/design-flclash-spec.md`](../reference/design-flclash-spec.md) 的 §10「本工程当前落地」。

## 2. 并行编排与关键决策

- **分层并行**：三档按材质、玻璃、字体/配色/图标/动效拆成可独立编译的分支并行推进，最后合流；每档都自带回退路径，互不阻塞。
- **玻璃回退优先**：Haze 默认档 Balanced，`LocalPrismHazeState` 默认 `null`；预览、测试、无采样源场景一律回退原实色，模糊不可用时用不透明 `fallbackColor`，保证低端机与 API<31 不出脏底。
- **配色可回退**：MaterialKolor TonalSpot 生成亮暗 18 套完整 `ColorScheme`，但保持 `ThemePresets.scheme` 签名、稳定 id / 顺序 / 标签不变，调用方零改动；暗色表面按亮度阶梯修正。
- **字体 API 不变**：MiSans VF 只在字形层替换，`PrismType` API 不变，避免上层改字阶调用。
- **共享元素只做窗口内**：仅成绩行↔成绩详情、通知行↔通知详情两条路径；课程详情为 Dialog 独立窗口，不做跨窗口 `sharedBounds`。
- **图标一次换净**：全量替换为 Lucide `ImageVector`，避免 Material Icons 与 Lucide 混用导致的观感割裂。

## 3. 三档改动清单

### 3.1 Tier 1 · Prism 材质

- 新增 `ui/prism/PrismShadow.kt`：`PrismElevation` 阴影令牌 + `Modifier.prismShadow` / `prismInset`。（2026-12-19 修复：删除软件 `dropShadow` / `innerShadow`，改原生 `Modifier.shadow` 硬件阴影，`prismInset` 改 `drawWithContent` hairline，见 §7）
- 新增 `ui/prism/PrismMesh.kt`：`MeshGradientPainter` API——`PrismMeshBackground` / `PrismMeshSurface` / `prismMeshBackground` / `rememberPrismMeshPainter` / `prismMeshColors`。（2026-12-19 修复：`MeshGradientPainter` 改为轻量 `PrismGradientPainter`，公共 API 不变，见 §7）
- 新增 `ui/prism/PrismOrganicShape.kt`：`MaterialShapes` / `Morph` 有机形状。
- `PrismTokens` 增阴影令牌；`PrismEdge` 改为 1px 渐变高光边。
- `PrismCard` / `MetricCard` / `Button` / `Segmented` / `Dock` / `SnapSheet` / `AlertDialog` / `NoticeBanner` 接入阴影；空态图标底 / Dock 指示器 / Hero 徽标改用有机形状。
- Mesh 落点：Today Hero、Welcome 背景、空态 / 错误态、成绩账本卡、电费钱包 / 剩余电量 Hero、设备详情 Hero、洗浴位置主卡、`PrismPageHeader` 标题行（alpha 0.10–0.16，每屏最多一处主渐变）。

### 3.2 Tier 2 · Haze 玻璃（2026-12-19 除 Dock 外移除，Dock 于晚恢复清透玻璃，见 §7 / §8）

> **2026-12-19 更新**：Haze 跨窗口实时模糊因真机掉帧与粉色斑块**除底部 Dock 外**已移除，SnapSheet / AlertDialog 改静态玻璃；`PrismHaze.kt` 随后于 2026-12-19 晚为 Dock 重新新增（见 §8）。以下为 2026-12-18 当时实现，仅作历史记录。

- 新增 `ui/prism/PrismHaze.kt`：`LocalPrismHazeState` 默认 `null`、`rememberPrismGlassStyle`。
- `PrismNavigationScaffold` 创建 `rememberHazeState` 并用 `hazeSource` 包内容。
- `PrismDock` / `PrismSnapSheet` / `PrismAlertDialog` 使用 `hazeGlass(input = HazeInput.Sources(state), GlassStyle.regular + shape / backgroundColor / tint / fallbackColor / rimHighlight)`。
- 无源 / 预览 / 测试回退原实色；模糊不可用用不透明 `fallbackColor`；默认档 Balanced；对话框跨窗口采样用 `Sources` 而非 `Backdrop`。

### 3.3 Tier 3 · 字体 / 配色 / 图标 / 动效 / 共享元素

- **字体**：MiSans VF 子集 `res/font/misans_vf.ttf`（约 1.6MB，wght 400–700，覆盖工程全部中文 0 tofu + GB2312 一级）；`Type.kt` 统一 MiSans，`PrismType` API 不变；许可与署名见 [`misans-license.txt`](../reference/misans-license.txt)，AboutScreen 开源许可分组与 LicensesScreen 页头补 MiSans 署名。
- **配色**：`theme/ThemePresets.kt` 用 MaterialKolor TonalSpot 从 9 个种子生成亮 / 暗 18 套完整 `ColorScheme`；稳定 id / 顺序 / 标签与 `ThemePresets.scheme` 签名不变，暗色表面按亮度阶梯修正；新增 `ThemePresetContrastTest`。
- **图标**：全量替换为 Lucide `ImageVector`（非 prism 47 文件约 270 处 + prism 7 文件 16 处 + androidTest），仓库已无 `androidx.compose.material.icons` 残留；Routes tab 两态同 Lucide 图标，靠颜色 / 背景 / 缩放区分。
- **Lottie**：新增 `ui/common/PrismLottie.kt`（`RawRes`、`rememberLottieComposition`、失败安全回退、遵守 `rememberPrismMotion().enabled`，关闭动效停首帧不循环）+ `res/raw/lottie_welcome.json`、`lottie_empty.json`（各 <3KB），集成 WelcomeScreen 与 ScreenScaffold 空态。
- **共享元素**：新增 `ui/common/SharedTransition.kt`（`LocalSharedTransitionScope` / `LocalSharedVisibilityScope` + `@Composable Modifier.prismSharedBounds`，减少动效 / 无 scope 回退，`RemeasureToBounds` 避免文字缩放）；`UnionApp` 用 `SharedTransitionLayout` 包 NavHost，`tabRoute` / `pushRoute` 注入 `AnimatedVisibilityScope` 且保留 `LocalScreenTitle`；两条路径为成绩 `GradeRow`↔`GradeDetailScreen` 的 `DetailHeroCard`、通知 `PrismRow`↔`NoticeDetailScreen` 头部（同 key）。

## 4. 校验记录

环境：本机 Linux + JDK 17；无连接设备。以下为机器可复现的构建与自动检查（人工真机走查见 §5）。

| 命令 / 检查 | 结果 |
| --- | --- |
| `./gradlew :app:assembleDebug` | ✅ BUILD SUCCESSFUL，产物 `app/build/outputs/apk/debug/app-debug.apk` |
| `./gradlew :app:testDebugUnitTest` | ✅ **655 项通过**（含 `ThemePresetContrastTest`） |
| `./gradlew :app:lintDebug` | ✅ 0 问题（删除 `roboto_flex.ttf` 后 lint 转绿） |
| `./gradlew :app:compileDebugAndroidTestKotlin` | ✅ 编译通过 |
| `./gradlew :app:assembleNonMinifiedRelease` | ✅ BUILD SUCCESSFUL（未混淆 release 变体，验证 release 资源/打包链路） |
| `./gradlew :app:assembleRelease` | ⚠️ 编译、R8、lintVitalRelease 均通过，仅失败于 `:app:validateSigningRelease`：`Keystore file 'app/union-release.keystore' not found for signing config 'release'`（本机未放签名密钥，既有本机限制，与改动无关；发版流水线用 CI Secret 签名） |
| `python3 tools/check-contrast.py` | ✅ PASS |

分阶段结论：Phase 0 门禁 `assembleDebug` / `testDebugUnitTest` / `lintDebug` 全绿；Round 1-2 后 `assembleDebug` + 655 单测 + `lintDebug` + `compileDebugAndroidTestKotlin` 通过；Round 3 `compileDebugKotlin` / `compileDebugAndroidTestKotlin` 通过；最终全量门禁 `assembleDebug` / `testDebugUnitTest`（655 项）/ `lintDebug` / `compileDebugAndroidTestKotlin` 通过，`assembleRelease` 仅因本机缺签名 keystore 在 `:app:validateSigningRelease` 失败。以上均为本地构建，未连接设备。

## 5. 未做项

- 未连接设备，无真机截图 / 动画 / 帧率 / 低端机走查：Haze 跨窗口采样与 API<31 / 低端机 fallback 观感、共享元素真机时序与叠影均待真机验收。（Haze 跨窗口实时模糊已于 2026-12-19 除 Dock 外移除；Dock 清透玻璃见 §8；真机阴影 / 标题栏 / 静态玻璃观感另见 §7 未验证边界）
- `assembleRelease` 未在本机全绿：本机缺 `app/union-release.keystore`，构建仅到 `:app:validateSigningRelease` 即失败；正式 APK 由 Release 流水线用 CI Secret 构建与校验，本机不做。
- MiSans 无 `tnum`，等宽数字仍靠 `fontFeatureSettings` 兜底；字体子集约 1.6MB，略超 1.2MB 目标。
- 透明底 `PrismCard` 叠加 `Mesh` 时会裁掉该卡投影的问题（2026-12-19 已由 `meshPainter` + 不透明 `containerColor` 修复，见 §7.1.2）；真机观感仍待复核。
- 课程详情为 Dialog 独立窗口，未做跨窗口 `sharedBounds`（本轮边界内不处理）。
- 设备端测试仅编译未运行，TalkBack 与动效实走待补。

## 6. 文件清单

| 文件 | 变更 |
| --- | --- |
| `gradle/libs.versions.toml`、`app/build.gradle.kts` | 工具链升级 Gradle 9.9.3 / AGP 9.5.3 / Kotlin 2.4.21；新增 Haze 2.2.0、MaterialKolor 6.1.0、Lucide 2.2.1、Lottie 6.7.1；移除 `material-icons-extended` |
| `app/src/main/java/com/union/campus/ui/prism/PrismShadow.kt` | 新增：阴影令牌 + `prismShadow` / `prismInset`（2026-12-19 改原生硬件阴影，见 §7） |
| `app/src/main/java/com/union/campus/ui/prism/PrismMesh.kt` | 新增：MeshGradientPainter API 与落点组件（2026-12-19 改轻量 PrismGradientPainter，见 §7） |
| `app/src/main/java/com/union/campus/ui/prism/PrismOrganicShape.kt` | 新增：MaterialShapes / Morph 有机形状 |
| `app/src/main/java/com/union/campus/ui/prism/PrismEdge.kt`、`PrismTokens.kt` | 1px 渐变高光边；补阴影令牌 |
| `app/src/main/java/com/union/campus/ui/prism/PrismComponents.kt`、`PrismDock.kt`、`PrismSnapSheet.kt` 等 | 阴影 / 玻璃 / 有机形状接入 |
| `app/src/main/java/com/union/campus/ui/prism/PrismHaze.kt` | 新增：`LocalPrismHazeState` + `rememberPrismGlassStyle`（2026-12-19 除 Dock 外移除后于晚为 Dock 重新新增，见 §8） |
| `app/src/main/res/font/misans_vf.ttf`、`docs/reference/misans-license.txt` | MiSans VF 子集与许可署名 |
| `app/src/main/java/com/union/campus/ui/theme/ThemePresets.kt`、`app/src/test/java/com/union/campus/ThemePresetContrastTest.kt` | MaterialKolor 18 套配色 + 对比度测试 |
| `app/src/main/java/com/union/campus/ui/common/PrismLottie.kt`、`app/src/main/res/raw/lottie_welcome.json`、`lottie_empty.json` | Lottie 动效与资源 |
| `app/src/main/java/com/union/campus/ui/common/SharedTransition.kt`、`app/src/main/java/com/union/campus/app/UnionApp.kt` | 共享元素转场接线 |

## 7. 2026-12-19 真机反馈修复

> 本节记录 2026-12-18 三档质感升级在真机走查后暴露的问题与修复。不改业务语义、不 bump 版本号；HEAD 仍为 v0.7.0 发布提交，本次修复尚未发版。

### 7.1 根因与修复

#### 7.1.1 阴影方块 / 硬边

- 根因：旧 `PrismShadow.kt` 用 `Modifier.dropShadow`（软件绘制落影）+ 内阴影，会为每张卡生成 Alpha8 阴影位图，真机上画成方块、硬边，且首绘成本高、缓存多。
- 修复：删除 `dropShadow` / `innerShadow`，改原生 `Modifier.shadow(elevation, shape, clip = false, ambientColor, spotColor)`，走 RenderNode 硬件阴影；档位 Control 1dp / Card 3dp / Floating 10dp，alpha 由 `scrim` 按亮暗分级（Control 亮 0.14 / 暗 0.40，Card 亮 0.18 / 暗 0.48，Floating 亮 0.24 / 暗 0.60）；`prismInset` 改 `drawWithContent` 1px 内缘 hairline；顶边高光统一交给 `PrismEdge`，避免双重描边。

#### 7.1.2 Hero 整块灰底

- 根因：带 Mesh 的卡片旧写法把 `.prismMeshBackground`（含 `clip(shape)`）放在 `prismShadow` 之前，且 Surface 用 `Color.Transparent`；结果阴影先被 clip 裁进卡内、再透过透明卡面显示成整块灰色。
- 修复：`PrismCard` / `PrismMetricCard` / `LifeServiceCard` 新增 `meshPainter: Painter?` 参数；Surface 始终用不透明 `containerColor`，Mesh 只在 Surface 内部内容 Column 上叠低 alpha 氛围（`fillMaxWidth().prismMeshBackground(...)`），阴影只落在卡外圈。已改：今天 Hero（`TodayScreen`）、洗浴位置卡（`ShowerScreens`）、洗浴设备 Hero（`ShowerDeviceScreens`）、电费钱包卡与电费卡（`ElectricScreens`）。

#### 7.1.3 沉浸式标题栏

- 根因：`PrismPageHeader` 用 `RectangleShape` 的 Mesh 做页头底色，真机上在页头左右 / 底部留下粉色方块硬边。
- 修复：改为顶部中心径向光晕（`Brush.radialGradient`，`primary` 低 alpha，亮 0.10 / 暗 0.16，半径 = 半行宽，四周渐隐到透明）；`UnionScreenScaffold` 的 `TopAppBar` 用 `drawWithCache` 叠全宽垂直渐变（`primary` 低 alpha，亮 0.08 / 暗 0.14 → 透明），`containerColor` 仍透明。

#### 7.1.4 Mesh 性能

- 根因：`MeshGradientPainter` 在 Android 端每次 draw 都 CPU 细分顶点 + `drawVertices`，滚动 / 大卡片开销大。
- 修复：改为轻量 `PrismGradientPainter`——按 size 缓存一个 `LinearGradient` + 一层 alpha 减半的 `RadialGradient` shader，`onDraw` 只做两次 `drawRect`；`prismMeshBackground` 从 `.clip(shape)` 改为 `drawWithCache` + 只对 mesh 绘制 `clipPath`（不裁剪子树），避免裁掉子卡片阴影；公共 API 不变。

#### 7.1.5 移除 Haze 实时模糊（后于晚恢复为仅 Dock）

- 更正（2026-12-19 晚）：本条仅对 SnapSheet / AlertDialog 等独立窗口成立；底部 Dock 已恢复 Haze 清透玻璃，见 §8。
- 根因：Haze 跨窗口 `Sources` 实时模糊使 SnapSheet 满屏模糊掉帧，底层设备网格透出成粉色斑块。
- 修复：删除 `PrismHaze.kt` 及全部 `dev.chrisbanes.haze` 引用；`PrismNavigationScaffold` 删除 `rememberHazeState` / `CompositionLocalProvider` / `hazeSource`；`PrismDock` 改静态 `Surface(dockSurface, pill)` + `prismShadow(Floating)` + `prismEdge(pill)`；`PrismSnapSheet` 改不透明 `sheetSurface` + `prismShadow(Floating)` + `clip(topShape)` + `background(sheetSurface)`，保留拖拽 / 双档位 / 进出场 / IME / 语义；`PrismAlertDialog` 改实色 `alertSurface` + `prismShadow(Floating)` + `prismEdge(shape)`；`gradle/libs.versions.toml` 与 `app/build.gradle.kts` 删除 `haze` / `haze-glass` / `haze-glass-material3` 依赖。移除后滚动 / 拖拽不再触发模糊重绘，绘制降为普通静态填充。

### 7.2 改动文件

- `ui/prism/PrismShadow.kt`、`PrismMesh.kt`、`PrismPageHeader.kt`、`PrismDock.kt`、`PrismSnapSheet.kt`，以及 `PrismCard` / `PrismMetricCard` / `PrismAlertDialog` 所在组件文件（新增 `meshPainter`、改静态对话框）
- `ui/prism/PrismHaze.kt`（删除）
- `ui/common/ScreenScaffold.kt`（`UnionScreenScaffold` 顶栏渐变）
- `ui/screens/today/TodayScreen.kt`、`ui/screens/life/ShowerScreens.kt`、`ShowerDeviceScreens.kt`、`ElectricScreens.kt`、`LifeServiceCard.kt`
- `gradle/libs.versions.toml`、`app/build.gradle.kts`（移除 Haze 依赖）

### 7.3 验证

- 本地 `:app:compileDebugKotlin` 通过。
- 最终门禁 `assembleDebug` / `testDebugUnitTest` / `lintDebug` / `compileDebugAndroidTestKotlin` 全部通过（`BUILD SUCCESSFUL`；单元测试 655 项全过、0 失败 / 错误 / 跳过；lint `No issues found.`；androidTest 仅编译，产生若干 Compose test API 弃用告警，不影响通过）。
- `tools/check-contrast.py` PASS。
- 未连接真机。

### 7.4 未验证边界

- 原生阴影强度与观感、径向 / 垂直渐变标题栏、SnapSheet / AlertDialog 静态玻璃（Dock 已恢复清透玻璃，见 §8）的真机观感与帧率待复核；设备端测试仅编译、未运行。

## 8. 2026-12-19 晚 / 12-20 · Dock 清透玻璃与长按滑动选 Tab

> 本节记录 2026-12-19 真机反馈修复（§7）之后，针对底部 Dock 恢复清透毛玻璃与新增长按滑动选 Tab 的改动。不改业务语义、不 bump 版本号；仅 Dock 一处使用实时玻璃，其余独立窗口保持静态。

### 8.1 决策：为什么只 Dock 恢复 Haze

- §7 整体移除 Haze 的根因是跨窗口 `Sources` 实时模糊：SnapSheet 满屏模糊掉帧、底层设备网格透出成粉色斑块。真机走查后确认 Dock 是唯一值得保留玻璃的容器——它固定悬浮在内容之上、面积小，且用户明确希望它「清透」。
- 因此改为按容器分级：**仅底部 Dock 使用 Haze 清透玻璃**，SnapSheet / AlertDialog 等独立窗口继续静态。这样既恢复 Dock 的通透观感，又不会把此前的掉帧 / 粉色斑块带回。
- 性能边界进一步收紧：只有 compact（`!useRail`）且 Dock 可见（`current in tabs`）时才注册同窗口模糊源；详情页（`showNavigation=false`）与宽屏 Rail 不注册源，模糊开销只落在可见 Dock 那一小块。

### 8.2 改动清单

- 依赖：`gradle/libs.versions.toml` / `app/build.gradle.kts` 重新加回 `haze` / `haze-glass` / `haze-glass-material3` 2.2.0（仅 Dock 使用；2.2.0 要求 compileSdk 37，工程已是 37）。
- 新增 `ui/prism/PrismHaze.kt`：`LocalPrismHazeState` 默认 `null`（Preview / 测试 / 无源回退实色）；`rememberPrismGlassStyle` 基于 `GlassStyle.clear` + `shape` / `backgroundColor` / `tint` / `fallbackColor` / `rimHighlight`（`GlassStyle` 按身份比较，以入参 `remember`）。
- `PrismDock.kt`：Dock 在 `hazeState != null` 时用 `hazeGlass(input = HazeInput.Sources(state), style, HazePerformanceMode.Balanced)`；玻璃参数——`backgroundColor` alpha 亮 0.49 / 暗 0.44，`tint` 白色亮 0.05 / 暗 0.10，`rimHighlight` 强度亮 0.42 / 暗 0.18、宽 1dp，`shape = ContinuousRoundedCornerShape(50, PrismSmoothing)`，`fallbackColor = surfaceColorOf(Card)`；无源时退回不透明 `dockSurface` + `prismEdge`，Surface 透明底并显式给 `onSurface` `contentColor`。
- `PrismNavigationScaffold`：只在 compact 且 Dock 可见时用 `rememberHazeState` + `hazeSource` 包内容注册模糊源；详情页与宽屏 Rail 不挂源。
- `PrismDock.kt` 新增长按滑动选择（scrub-select）：Dock Row 上 `detectDragGesturesAfterLongPress`，长按后胶囊指示器跟手在 5 个 Tab 间滑动（`scrubActive` 时 `snap()` 跟手，静止 / 松手走 `motion.fastSpatial` 弹簧），手指下的候选 Tab 高亮（`onSecondaryContainer`、图标填充实心、scale 1.18，静止选中 1.12，关闭动效只禁用缩放动画），松手切到候选 Tab（仅 `target != current` 时 `onSelect`）并带触感（长按 / 换候选 tap / 松手 select）；`onDragCancel` 复位不选中；`SystemClock` 350ms 抑制抬起后 `selectable` 的 `onClick` 误触；`selectable` 语义 / `selected` 仍按真实 `current`，`testTag` 不变。**仅选择、不排序：不改 tabs 顺序、不持久化、不改路由 / 设置存储。**

### 8.3 验证

- `:app:compileDebugKotlin` 与 `:app:testDebugUnitTest` 通过。
- 全量门禁 `assembleDebug` / `testDebugUnitTest` / `lintDebug` / `compileDebugAndroidTestKotlin` 通过（`BUILD SUCCESSFUL`，单元测试 655 项全过、lint `No issues found.`）。
- `tools/check-contrast.py` 未变（仍 PASS）。
- 未连接真机。

### 8.4 未验证边界

- Dock 玻璃在真机的 GPU 模糊性能（尤其低端机）与帧率待复核。
- 玻璃在快速滚动内容上的可读性（文字 / 图标在移动背景上的对比）待真机确认。
- 长按阈值与触感、首尾槽（第一个 / 最后一个 Tab）边界滑动、关闭动效路径均待真机复核；设备端测试仅编译、未运行。

## 9. 2026-12-19/20 · v0.7.1：四轮打磨与自动检查更新

> 本节记录在 §7 真机反馈修复、§8 Dock 改动之后，面向 v0.7.1 的两块收尾工作：四轮质感打磨与性能优化、自动检查更新；并同步本记录中与现状不符处。本次发版 **bump 到 v0.7.1（versionCode 93 / versionName 0.7.1）**。§3.2 / §5 关于「Haze 除 Dock 外移除」「透明底 Mesh 裁投影」等描述以 §7 / §8 / 本节为准。

### 9.1 四轮质感打磨与性能优化

均为纯内部质量改动，不改业务语义与视觉规格。逐轮清单：

- **第 1 轮 · 核心性能缓存**：`PrismEdge` / `prismInset` 改 `drawWithCache`，缓存 `Outline` / `Brush` / `Stroke`，避免逐帧创建；`PrismMesh` painter 在构造期预算 palette / ARGB，`prismMeshColors` 用 `remember`，shader 按 `size` 缓存；`PressNode` 复用 `android.graphics.Paint`；`rememberPrismMorphShape` 缓存 `Morph` 有机形状；新增 `PrismMeshColorsTest`（4 项）守配色展开。
- **第 2 轮 · 核心材质一致性**：`PrismSnapSheet` 补 `prismEdge` 顶边高光；逐一核查 Prism 组件的阴影 / 描边 / 按压 / 禁用态 / heading / reduced-motion 一致性；Dock 玻璃源仍仅 compact（`!useRail`）且 `showNavigation`；PageHeader / Scaffold 渐变保持低调；确认 Haze 仅 Dock 使用。
- **第 3 轮 · 页面交互 / 无障碍 / 状态细节**：TodayCourseRow / TodayLifeCell 补整行 `mergeDescendants` 语义；DeadlineBadge 仅在读屏文案≠可见标签时挂 `stateDescription` 去重复播报；SemesterSelectorRow、ClassroomFilters 日期选择、EvaluationQuestionEditor 单选 / 多选补触感；EvaluationQuestionEditor 课程评教标题、ShowerLockedScaffold / NoticeDetailScreen / DetailHeroCard 主标题补 heading；Shower DeviceCard 去掉与 `PrismCard` 重复的外层 tap 触感；ClassroomFilters `FilterPill` 清除按钮合并读屏节点去重复播报。
- **第 4 轮 · 覆盖边角 / 收尾 / 代码卫生**：TimetableSettings `BreakLine` 标签限宽单行省略防挤坍分隔线；NoticeBody 长文本 `AnnotatedString` 改 `remember` 缓存；HomeworkScreen 同步进度高频重组时 `visible` / `groups` / `unreadNotices` / `renderedNotices` 改 `remember`；SettingsScreen `ThemePresetTile` 的 `ColorScheme` 改 `remember`；ElectricScreens 三处 `ElectricStats` 统计按输入 `remember` 并删未用 import；ShowerDeviceScreens / ShowerScreens 删未用 import；widget 与多数页面审查判定干净未改动。

### 9.2 自动检查更新设计

- **策略层**：`SettingsStore` 持久化 `autoUpdateCheckEnabled`（默认 true）、`autoUpdateCheckIntervalHours`（默认 24，允许 6 / 12 / 24 / 72，即每 6 小时 / 每 12 小时 / 每天 / 每 3 天，非法归一 24）、`lastUpdateCheckAt`、`lastNotifiedUpdateVersion`（同版本不重复通知）；新增 `UpdateCheckPolicyTest`（10 项：间隔合法 / 非法 / 默认，通知去重（同版本 / 新版本 / 空版本），`decideUpdateCheck` 三种决策）。
- **调度层**：新增 `UpdateCheckWorker`（CoroutineWorker，唯一周期名 `union_update_check`），`UnionApplication` 启动时 `ensureScheduled`（KEEP，关闭取消），设置变更 `reschedule`（UPDATE，关闭取消），重新开启 `requestRun` 立即一次性检查；关闭时不联网，已最新仅记检查时间，发现新版本且版本未通知过才发通知，送达成功后才记已通知版本，未授权静默跳过不崩溃，异常静默、取消重抛；复用现有 `WorkSchedules`。
- **通知层**：`UnionNotifications` 新增独立渠道「应用更新」（`union_updates`，IMPORTANCE_DEFAULT，可单独静音），`notifyUpdate` 检查 Android 13 通知权限 / 通知总开关 / 渠道未被关，固定 id 2010，点击深链 `Screen.About.route`；`UnionApplication` 创建渠道，`UnionApp` 通知深链白名单加 `Screen.About`。
- **界面层**：`AboutScreen` 新增「应用更新」区——自动检查开关（首帧 null 未就绪禁用）、间隔分段「每 6 小时 / 每 12 小时 / 每天 / 每 3 天」（关闭时隐藏）、通知未授权仍静默运行的说明；保留原手动「检查更新」/ 下载安装 / 版本信息 / 链接，开关 / 间隔变更调用 setter + `UpdateCheckWorker.reschedule`，开启时 `requestRun`。

### 9.3 验证结果（v0.7.1 最终门禁）

| 命令 / 检查 | 结果 |
| --- | --- |
| `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:compileDebugAndroidTestKotlin --console=plain` | ✅ BUILD SUCCESSFUL（3 分 16 秒） |
| 单元测试 | ✅ **669 项全过**（87 套件，0 失败 / 错误 / 跳过；含 `UpdateCheckPolicyTest` 10 项、`PrismMeshColorsTest` 4 项） |
| `lintDebug` | ✅ `No issues found.` |
| `python3 tools/check-contrast.py` | ✅ PASS |
| debug APK | ✅ versionCode 93 / versionName 0.7.1-debug |
| 正式 APK | 由 Release 流水线用 CI Secret 构建并校验 v2 签名 CN=Zhengcai Union（本地缺 release keystore 无法验签） |

### 9.4 未验证边界

- 未连接真机：自动检查更新在厂商省电策略下的延后 / 不准时、Android 13 通知权限 / 渠道静音的实际投递、通知点击深链到关于页的端到端跳转。
- Dock Haze 清透玻璃低端机帧率与快速滚动可读性、长按滑动手感；原生阴影强度、渐变标题栏、SnapSheet / AlertDialog 静态表面、大字号 / 9 套预设 / TalkBack 实际观感均待真机复核。
- 设备端测试仅编译、未运行；本地缺 release keystore，正式 APK 由 CI 完成签名与验签。

## 10. 2026-12-19 · 全面屏、课表滑动与第五轮现代感专项

> v0.7.1 发布后的真机反馈与二次视觉审查收尾：先修全面屏渐变与课表手势，再做一轮面向「更现代 / 更精致」的配色、字阶、投影、首屏与主卡材质升级。均未改业务语义、未新增依赖、未 bump 版本。

### 10.1 全面屏垂直渐变与沉浸式 Dock（`c2a7365`）

- 顶部遮罩改为 `PrismNavigationScaffold` 根背景层从屏幕 `y=0`（含状态栏）向下的全宽垂直渐变（`primary` → 透明，亮 0.12 / 暗 0.16，`endY = statusBar + 132dp`），位于内容下层、不拦截触摸；删除 `PrismPageHeader` 径向光晕与自绘背景，只保留 `statusBarsPadding()`。
- 详情 `UnionScreenScaffold` 的 `TopAppBar` 消费 `WindowInsets.statusBars`，背景为全宽垂直渐变（亮 0.08 / 暗 0.14 → 透明）。
- `Scaffold` 改透明容器 + `contentWindowInsets = 0`，`content` padding 置 0；页面内容铺满全屏并延伸至 Dock 与系统导航栏后方，Dock Haze 采样真实滚动内容；新增 `LocalPrismBottomInset`（有 Dock：96dp + `navigationBars`；无 Dock：`navigationBars`），13 个滚动容器补齐底部留白。
- 为满足「不应用 Scaffold innerPadding」的刻意设计，对 `PrismNavigationScaffold` 标注 `@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")`。

### 10.2 课表左右滑动翻周恢复（`5e824ff`）

- 根因：`33388da` 给 `TimetableGrid` 增加内层 `horizontalScroll` 与 340dp 最小宽（普通手机实际可用宽约 320dp，必然溢出约 20dp），与外层周切换横向 `draggable` 同向竞争，内层先消费手势，外层收不到拖动量，`onCommit` 永远不触发。
- 修复：改为 `Column(fillMaxSize().verticalScroll(...))`，移除内层横向滚动与 340dp 最小宽；周按钮、首末周锁定、`settleTarget` 吸附、弹簧、减少动效、班级课表共用路径、竖向滚动与课程点击全部保留；牺牲超窄屏网格横向查看（列宽自然挤压，紧凑档小字号兜底）。
- 新增 `TimetableGridGestureContractTest` 源码契约测试（2 项）防回归：断言网格区间不包含 `horizontalScroll` / `gridWidth`。

### 10.3 第五轮现代感专项（2026-12-19）

- **配色活力**：`ThemePresets` 生成风格 `TonalSpot` → `Expressive`。先试 `PaletteStyle.Vibrant`，green-light 的 `surfaceContainerHigh/Lowest` 层级对比掉到 1.161（低于 1.2 阈值），被 `ThemePresetContrastTest` 否决；退回 `Expressive`，9 套预设 × 亮暗共 18 套全部通过 WCAG 门槛。
- **字阶**：`PrismType.PageTitle` 28/34 → 32/38 w700（−0.3sp）；`SectionTitle` 17/22 → 18/24 w600；新增 `DetailBarTitle` 20/26 w600 + `detailBarTitleStyle()`，`UnionScreenScaffold` 顶栏改用；`Metric` 34/40 → 36/42 w700。
- **投影纪律**：`PrismCard` 默认 `elevated = corner == PrismShapeRole.Hero`——仅 Hero 主卡带阴影，普通卡片走 tonal 底色 + `PrismEdge` 1px 渐变高光边；Hero Card 阴影收敛为 2dp / 亮 0.12 / 暗 0.38（`PrismShadow.kt`）。`PrismMetricCard` 非 compact 仍为 Hero。
- **页头呼吸感**：今天 / 课表 / 教务 / 生活 / 我的五个 Tab 页顶部 padding 4 → 8dp（同步注释）。
- **首屏与主卡材质**：
  - 欢迎页：品牌标题 + tagline「一个 App 装下校园生活」；184dp `MaterialShapes.Cookie4Sided` 有机形状舞台（`primaryContainer` + 低透明 Mesh），内嵌 128dp Lottie；主按钮内边距加高至约 56dp；保留进度轨、引导卡、平台徽标自适应与跳过入口。
  - 教务学期卡：`primaryContainer` tonal Hero + Mesh，文字/箭头用完整 `onPrimaryContainer`（不叠 alpha）。
  - 我的账号卡：profile Hero 补 Mesh 氛围；生活页两张服务卡（电费 / 洗浴）共用同一低透明 Mesh（`LifeServiceCard` / `LifeServiceStateCard` 四态透传 `meshPainter`）。
  - Dock 选中胶囊：在 `secondaryContainer` 上叠自上而下白色低 alpha 渐变（亮 0.18 / 暗 0.08）+ 顶部 1px 亮边，几何 / `testTag` / 玻璃参数不变。

### 10.4 验证与边界

- 统一门禁（lead 清理 worker 进程与 Gradle / Kotlin 守护进程后单路执行；首次 `--rerun-tasks` 并行构建因守护进程异常退出，改为 `--no-parallel --max-workers=2` + Kotlin in-process 重跑并删除旧 APK / 测试结果 / lint 报告确保重算）：结果见 §10.5。
- 未连接真机：新配色（Expressive）、32sp 标题 / 20sp 顶栏、仅 Hero 投影的实际观感、欢迎页有机舞台、教务 tonal 主卡的对比度观感、Dock 胶囊高光、全面屏挖孔 / 三键导航表现、课表手势时序、大字号与 TalkBack 仍待真机复核。

### 10.5 本轮统一门禁结果

- 统一门禁：清理归档 worker 残留的 `--no-daemon` 测试进程、旧 Gradle / Kotlin 守护进程后单路执行；采用 `--no-parallel --max-workers=2` + Kotlin in-process，并删除旧 APK / 测试结果 / lint 报告强制重算。
- 结果：`assembleDebug` / `testDebugUnitTest` / `lintDebug` / `compileDebugAndroidTestKotlin` 全部通过（`BUILD SUCCESSFUL in 12m 47s`，66 tasks）；单元测试 **671 项全过**（88 套件，0 失败 / 错误 / 跳过，含 `ThemePresetContrastTest` 18 套预设检查、`TimetableGridGestureContractTest` 2 项）；`lintDebug` `No issues found.`；`python3 tools/check-contrast.py` PASS；debug APK `versionCode 93` / `versionName 0.7.1-debug`。
- 排障记录：首次 `--rerun-tasks` 并行构建时，archived worker 仍有残留 `--no-daemon :app:testDebugUnitTest ...` 进程运行，与本次构建争抢 CPU / 内存并导致 Gradle 守护进程异常退出；清理该残留进程后单路重跑成功，非代码 / 测试失败。

## 11. 2026-12-19 · 凭证中心图片 Hero

- **PrismCard 图片 Hero API**：新增 `heroImage: Painter?`、`heroImageScrim: Color`、`heroImageAlignment: Alignment`；绘制顺序为 Surface `containerColor`（不透明兜底）→ `Image(ContentScale.Crop, matchParentSize)` → `heroImageScrim` → `Mesh` → 内容；无底图时保持旧绘制路径。图片依赖 `Surface` 的 shape 裁剪，阴影仍只落在卡外。
- **凭证中心四张平台卡**：教务 / 学习通 / 洗浴 / 电费分别使用 `hero_jw.jpg` / `hero_xxt.jpg` / `hero_shower.jpg` / `hero_electric.jpg`（源图裁掉外围白边与圆角边框后约 640px 宽、宽高比 1.59–1.62）；`PlatformCard` 改为 Hero 圆角 + `primaryContainer` 上色 + Mesh，`heightIn(min = 196dp)` 避免手机宽度下 Crop 切到 logo；文字改 `onPrimaryContainer`，图标块改 `primary/onPrimary`，已绑定次级按钮改 inverse tonal，退出/解绑文字用 `onPrimaryContainer` 以保对比度。
- **遮罩参数**：`CredentialHeroScrimAlphaLight = 0.72f`、`CredentialHeroScrimAlphaDark = 0.92f`（按纯白底片最坏情况 sRGB 合成，18 套预设 `onPrimaryContainer` 最小 4.836，均 ≥4.6）。
- **验证**：`CredentialHeroContrastTest`（3 项）+ `ThemePresetContrastTest` 通过；全量门禁 `assembleDebug` / `testDebugUnitTest` / `lintDebug` / `compileDebugAndroidTestKotlin` `BUILD SUCCESSFUL`，674 项单测全过，lint `No issues found.`，`check-contrast.py` PASS；未连真机（Crop 取景与 2.0 字号观感待复核）。
