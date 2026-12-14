---
title: Baseline Profile 接入（冷启动 / 首帧性能）
date: 2026-12-05
status: 已完成
tags:
  - 实施记录
---

# Baseline Profile 接入（冷启动 / 首帧性能）

- 日期：2026-12-05
- 范围：为 :app 接入 Now in Android 风格的 Baseline Profile 完整方案——profileinstaller 依赖、:baselineprofile macrobenchmark 模块、androidx.baselineprofile 插件、CI 模拟器生成与回写仓库。不改业务代码、不 bump 版本号、不碰 release.yml 的签名/校验逻辑。
- 状态：**已完成**（实现与验证记录见下，未做项见文末）

## 1. 方案总览

```text
.github/workflows/baseline-profile.yml   # 手动 dispatch：起模拟器 → generateBaselineProfile → 产物 commit 回仓库
baselineprofile/                          # macrobenchmark 生产者模块（com.android.test + androidx.baselineprofile）
└── src/main/kotlin/.../StartupBaselineProfile.kt   # @BaselineProfile 冷启动 MainActivity
app/
├── build.gradle.kts                      # 应用 androidx.baselineprofile 插件 + profileinstaller 依赖
└── src/release/generated/baselineProfiles/   # 生成产物落位（随仓库提交，release 构建自动打包）
```

生成链路：`./gradlew :app:generateBaselineProfile`（有连接设备/模拟器时）→ 插件在 :app 自动生成
`nonMinifiedRelease` 变体、在 :baselineprofile 自动生成对应变体 → 在设备上跑冷启动场景 → 把 human-readable
profile 拉回并写入 `app/src/release/generated/baselineProfiles/` → 提交进仓库。之后任何
`assembleRelease`（含 CI 发版）都会由 `compileReleaseArtProfile` 把它编译进 APK 的
`assets/dexopt/baseline.prof`，无需 release.yml 做任何改动。

## 2. 版本兼容性决策

| 组件 | 选择版本 | 决策依据 |
| --- | --- | --- |
| `androidx.profileinstaller:profileinstaller` | **1.4.1** | Google Maven 最新 stable（2024-10 起，metadata `release=1.4.1`），与 compileSdk 37 无冲突；负责把 APK 内的 profile 安装进设备 ART，并让不期待 ProfileInstaller 的旧设备兜底 |
| `androidx.baselineprofile` 插件 / `androidx.benchmark:benchmark-macro-junit4` | **1.5.0**（同一条 release train，stable 发布于 2026-09-09） | **首个完整支持 AGP 9 的 stable**。官方 release notes（benchmark 1.5.0-alpha01，2025-12-17）明确：「Baseline Profile Gradle 插件在 AGP 9.0 上不再要求 `newDsl=false`」（b/443311090）；1.4.x 在 AGP 9 上需要该 workaround，不选。本项目 AGP 9.3.2 ≥ 9.0，直接用 1.5.0 stable，**不需要降级方案** |
| `com.android.test` 插件 | 与 AGP 同版本 9.3.2 | 生产者模块用 AGP 自带的 instrumented-test 插件；AGP 9 内置 Kotlin，无需再挂 kotlin-android，与 :app 的做法一致 |
| `reactivecircus/android-emulator-runner` | `@v2`（当前最新 v2.38.0，2026-07-05） | CI 模拟器起停标准动作，支持 `api-level/target/arch/script` 输入 |
| CI 模拟器镜像 | API 34 / google_apis / x86_64 | startup profile（dex 布局优化输入）需要 API 33+ 的设备才能采集；API 34 的 google_apis 镜像在 ubuntu runner 上稳定且有缓存。生成的 human-readable profile 与设备 API 无关，编译后对所有 minSdk 26+ 版本生效 |

插件与 AGP 的兼容性不只查了文档，还做了实测：`./gradlew help`（配置阶段，会完整实例化两个
Android 插件 + baselineprofile 插件）一次通过，无任何 AGP 9 兼容告警。

### 2.1 插件行为实测（配置解析）

`./gradlew :app:generateBaselineProfile --dry-run` 解析出的任务链与官方文档一致：

```text
:baselineprofile:connectedNonMinifiedReleaseAndroidTest   ← 需要连接设备/模拟器
:baselineprofile:collectNonMinifiedReleaseBaselineProfile
:app:mergeReleaseBaselineProfile
:app:copyReleaseBaselineProfileIntoSrc                    ← 产物回写 app/src/release/
:app:generateBaselineProfile
```

即：生产者模块的 `nonMinifiedRelease` 变体由插件按 target 自动生成（测试 APK 自带
instrumentation），采集完成后由 `copyReleaseBaselineProfileIntoSrc` 把 human-readable
profile 写回 `app/src/release/generated/baselineProfiles/` 入库。

## 3. CI 生成策略

新增独立 workflow `.github/workflows/baseline-profile.yml`（`workflow_dispatch` 手动触发）：

1. 起模拟器（`reactivecircus/android-emulator-runner@v2`，API 34 / google_apis / x86_64）；
2. 在模拟器内执行 `./gradlew :app:generateBaselineProfile :baselineprofile:assemble`；
3. `git status --porcelain` 检查 `app/src/release/generated/baselineProfiles/` 是否有变化，有则用
   `github-actions[bot]` 身份 commit 回触发分支并 push；无变化则跳过（不产生空提交）。

### 3.1 关键决策与理由

- **新 workflow 而不是塞进 ci.yml**：profile 采集必须跑在真实 ART 上（模拟器 job 慢、依赖 KVM），
  不能挂在每次 push 的 CI 上拖慢反馈；且回写产物需要 `contents: write`，与 ci.yml 的最小读权限隔离。
- **commit 直回 master 而不是 PR**：本仓库是单人直推 master 的节奏（见 `.claude/skills/release`），
  产物又全部集中在一个目录，diff 直观可回滚；开 PR 只会多一步「自己审自己」。commit 回 master 后
  ci.yml 会自动跑一轮 assembleDebug/单测/lint 兜底校验产物可用性。
- **不挂 push 触发**：profile 只在启动路径代码明显变化时才值得重采；手动 dispatch 由开发者决定时机，
  避免模拟器 job 被 CI 自动拉起。
- **release.yml 一行未动**：发版流水线的 verify（单测+lint）与签名构建逻辑保持原样。profile 产物
  在 `app/src/release/generated/` 源集里，`assembleRelease` 的 `compileReleaseArtProfile` 任务会自动
  把它编译进 APK 的 `assets/dexopt/baseline.prof`——机制本身不依赖 release.yml 做任何事。

### 3.2 产物如何进入 release APK（无需设备也能验证的链路）

```text
app/src/release/generated/baselineProfiles/*.txt   ← generateBaselineProfile 产出 + 随仓库提交
        ↓ compileReleaseArtProfile（AGP 内置，读源集里的 human-readable profile）
assets/dexopt/baseline.prof                        ← 打进 APK；首次启动由 profileinstaller 安装进 ART
```

## 4. 验证记录

环境：Windows 11 + Gradle 9.7.1（AGP 9.3.2 / Kotlin 2.3.0 内置）/ JDK 25 跑 Gradle；本机无连接设备（MUMU 未运行，`adb connect 127.0.0.1:7555/16384` 均拒绝连接）。

### 4.1 跑过的

| 命令 | 结果 |
| --- | --- |
| `./gradlew help`（配置阶段，实例化全部插件） | ✅ BUILD SUCCESSFUL——AGP 9.3.2 × baselineprofile 1.5.0 兼容性实测确认 |
| `./gradlew :app:generateBaselineProfile :baselineprofile:assemble --dry-run` | ✅ 任务图完整解析：`connectedNonMinifiedReleaseAndroidTest → collect…BaselineProfile → :app:copyReleaseBaselineProfileIntoSrc → generateBaselineProfile`，生产者 nonMinifiedRelease 变体由插件自动生成 |
| `./gradlew :app:assembleDebug` | ✅ BUILD SUCCESSFUL，产物 `app/build/outputs/apk/debug/app-debug.apk` |
| `./gradlew :app:testDebugUnitTest` | ✅ **196 项通过、0 失败、0 错误**（与基线一致，含 8 项 widget 测试） |
| `./gradlew :app:lintDebug` | ✅ **0 errors, 30 warnings, 3 hints**——与基线 33 条 warning/hint 完全一致，无新增 |
| `./gradlew :baselineprofile:assemble` | ✅ BUILD SUCCESSFUL——生产者模块 4 个变体（debug/release/nonMinifiedRelease/benchmark）全部编译打包，Kotlin 测试源码在 AGP 9 内置 Kotlin 下正常编译 |
| `./gradlew :app:assembleRelease --stacktrace` | ⚠️ 失败于**最后一步** `:app:packageRelease`：`SigningConfig "release" is missing required property "storePassword"`——local.properties 的签名口令在本机被注释（见其中「本机未存放 keystore 时不填」说明），环境变量亦无 `UNION_*`。R8/资源压缩/ART profile 链路等此前全部任务均通过，失败点仅签名 |
| **release 打包机制验证**（无需正式签名） | ✅ 临时写入一个最小 HRF profile 到 `app/src/release/generated/baselineProfiles/`，跑 `:app:assembleNonMinifiedRelease`（debug 签名、与 release 同一条 profile 合并链路）→ 解包 APK 确认包含 `assets/dexopt/baseline.prof`（14KB 编译产物）、`baseline.profm`、`META-INF/androidx.profileinstaller_profileinstaller.version`。验证后临时 profile 已删除 |

### 4.2 排障记录（如实）

验证过程中本机出现多次 `:app:mergeExtDexDebug` / `:baselineprofile:mergeExtDexBenchmarkBenchmark`
的 D8 内部 NPE（`Cannot invoke "…kg0.n()" because the return value of "…rf1.get(int)" is null`，
R8 9.3.16）。二分定位排除了全部改动项——**所有 app 侧改动禁用后仍复现，完整改动在暖缓存下反复通过**，
且 `debugRuntimeClasspath` 在两态下逐依赖 diff 完全一致。期间还有一次 Gradle daemon 硬崩
（日志戛然而止的 "daemon has disappeared"）。结论：这是本机「冷/混合 transform 缓存 + 多变体并发
dexing」下的瞬态环境问题（AGP 9.3.2 自带 D8 + JDK 25 跑 daemon），与 Baseline Profile 改动无关；
`./gradlew --stop` + 清空 `caches/9.7.1/transforms` 后全部通过。CI（Linux runner）不受影响。

### 4.3 没跑的（及原因）

- **真实 profile 采集**（`generateBaselineProfile` 的 connected 执行）：本机 MUMU 未运行、无其他设备；
  该步骤由 `.github/workflows/baseline-profile.yml` 手动 dispatch 在 API 34 模拟器上完成（见未做项 1）。
- **`:app:assembleRelease` 全绿**：本机无签名口令（keystore 文件在、口令被注释），如上表——失败点仅在
  最后签名一步，与本次改动无关的既有本机限制；发版流水线（release.yml）在 CI 上用环境级 Secret 签名，
  不受影响。
- **冷启动性能数字**：Baseline Profile 的收益（首帧/冷启动提升）需要真机或模拟器实测对比
  （`CompilationMode.Partial` vs `None` + StartupTimingMetric），留待 CI 首次生成产物后在 MUMU 上做一轮。

## 5. 未做项

1. **首次真实产物未入库**：`app/src/release/generated/baselineProfiles/` 目前为空（未提交假产物）。
   需要到 GitHub → Actions → **Baseline Profile** → Run workflow 手动跑一次，生成后 bot 自动
   commit 回 master；此后每次发版的 release APK 自动带 profile。
2. **MUMU 实测**：等 CI 产物入库后，可在 MUMU（Android 12）上安装 release APK，对比开关
   Baseline Profile 的冷启动体感与 `StartupTimingMetric` 数字。
3. **场景覆盖扩展**：当前只采集冷启动 MainActivity（startup profile 最小集）。若要覆盖课表/电费/
   小组件等页面的预热，另起 `collect` 块以 `includeInStartupProfile = false` 追加，避免启动 profile 膨胀。
4. **versionCode/versionName / release.yml**：均未改动（边界要求）。release.yml 无需任何修改——
   profile 在 release 源集里，`assembleRelease` 自动吸收。

## 6. 文件清单

| 文件 | 变更 |
| --- | --- |
| `gradle/libs.versions.toml` | 新增 `profileinstaller 1.4.1`、`baselineprofile 1.5.0`、两个库、两个插件条目 |
| `settings.gradle.kts` | `include(":baselineprofile")` |
| `build.gradle.kts` | `android-test` / `androidx-baselineprofile` 插件 `apply false` |
| `app/build.gradle.kts` | baselineprofile 插件 + `profileinstaller` 依赖 + `baselineProfile(project(...))` + 显式 `nonMinifiedRelease`（initWith release、关混淆、debug 签名）+ `baselineProfile {}` 扩展 |
| `baselineprofile/build.gradle.kts` | 新模块：com.android.test + androidx.baselineprofile，targetProjectPath=":app"、self-instrumenting、连接设备模式 |
| `baselineprofile/src/main/kotlin/.../StartupBaselineProfile.kt` | 冷启动采集场景（pressHome → startActivityAndWait，includeInStartupProfile=true） |
| `.github/workflows/baseline-profile.yml` | 新 workflow：dispatch → API 34 模拟器 → generateBaselineProfile → 产物 commit 回仓库 |
