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

- 新增 `ui/prism/PrismShadow.kt`：`PrismElevation` 阴影令牌 + `Modifier.prismShadow` / `prismInset`。
- 新增 `ui/prism/PrismMesh.kt`：`MeshGradientPainter` API——`PrismMeshBackground` / `PrismMeshSurface` / `prismMeshBackground` / `rememberPrismMeshPainter` / `prismMeshColors`。
- 新增 `ui/prism/PrismOrganicShape.kt`：`MaterialShapes` / `Morph` 有机形状。
- `PrismTokens` 增阴影令牌；`PrismEdge` 改为 1px 渐变高光边。
- `PrismCard` / `MetricCard` / `Button` / `Segmented` / `Dock` / `SnapSheet` / `AlertDialog` / `NoticeBanner` 接入阴影；空态图标底 / Dock 指示器 / Hero 徽标改用有机形状。
- Mesh 落点：Today Hero、Welcome 背景、空态 / 错误态、成绩账本卡、电费钱包 / 剩余电量 Hero、设备详情 Hero、洗浴位置主卡、`PrismPageHeader` 标题行（alpha 0.10–0.16，每屏最多一处主渐变）。

### 3.2 Tier 2 · Haze 玻璃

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

- 未连接设备，无真机截图 / 动画 / 帧率 / 低端机走查：Haze 跨窗口采样与 API<31 / 低端机 fallback 观感、共享元素真机时序与叠影均待真机验收。
- `assembleRelease` 未在本机全绿：本机缺 `app/union-release.keystore`，构建仅到 `:app:validateSigningRelease` 即失败；正式 APK 由 Release 流水线用 CI Secret 构建与校验，本机不做。
- MiSans 无 `tnum`，等宽数字仍靠 `fontFeatureSettings` 兜底；字体子集约 1.6MB，略超 1.2MB 目标。
- 透明底 `PrismCard` 叠加 `Mesh` 时会裁掉该卡投影，需真机复核观感。
- 课程详情为 Dialog 独立窗口，未做跨窗口 `sharedBounds`（本轮边界内不处理）。
- 设备端测试仅编译未运行，TalkBack 与动效实走待补。

## 6. 文件清单

| 文件 | 变更 |
| --- | --- |
| `gradle/libs.versions.toml`、`app/build.gradle.kts` | 工具链升级 Gradle 9.9.3 / AGP 9.5.3 / Kotlin 2.4.21；新增 Haze 2.2.0、MaterialKolor 6.1.0、Lucide 2.2.1、Lottie 6.7.1；移除 `material-icons-extended` |
| `app/src/main/java/com/union/campus/ui/prism/PrismShadow.kt` | 新增：阴影令牌 + `prismShadow` / `prismInset` |
| `app/src/main/java/com/union/campus/ui/prism/PrismMesh.kt` | 新增：MeshGradientPainter API 与落点组件 |
| `app/src/main/java/com/union/campus/ui/prism/PrismOrganicShape.kt` | 新增：MaterialShapes / Morph 有机形状 |
| `app/src/main/java/com/union/campus/ui/prism/PrismEdge.kt`、`PrismTokens.kt` | 1px 渐变高光边；补阴影令牌 |
| `app/src/main/java/com/union/campus/ui/prism/PrismComponents.kt`、`PrismDock.kt`、`PrismSnapSheet.kt` 等 | 阴影 / 玻璃 / 有机形状接入 |
| `app/src/main/java/com/union/campus/ui/prism/PrismHaze.kt` | 新增：`LocalPrismHazeState` + `rememberPrismGlassStyle` |
| `app/src/main/res/font/misans_vf.ttf`、`docs/reference/misans-license.txt` | MiSans VF 子集与许可署名 |
| `app/src/main/java/com/union/campus/ui/theme/ThemePresets.kt`、`app/src/test/java/com/union/campus/ThemePresetContrastTest.kt` | MaterialKolor 18 套配色 + 对比度测试 |
| `app/src/main/java/com/union/campus/ui/common/PrismLottie.kt`、`app/src/main/res/raw/lottie_welcome.json`、`lottie_empty.json` | Lottie 动效与资源 |
| `app/src/main/java/com/union/campus/ui/common/SharedTransition.kt`、`app/src/main/java/com/union/campus/app/UnionApp.kt` | 共享元素转场接线 |
