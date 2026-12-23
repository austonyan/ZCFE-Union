---
title: ZCFE-Union 0.7.4 · P3 APK 体积复核 + P1 Baseline Profile 状态 + E1 指标
date: 2026-12-20
status: 已完成
tags:
  - 审计
version: "0.7.4"
---

# ZCFE-Union 0.7.4 · P3 APK 体积复核 + P1 Baseline Profile 状态 + E1 指标

> **性质**：本文件由**唯一构建子代理**产出，允许构建；**不改生产源码 / 不改 README / 不改 version**，仅新增本文档并单独提交。
> **基线**：`master` HEAD `69bf668`（`perf: 0.7.4 P2 今天/课表/成绩 局部重组热点…`，2026-12-20）。
> **日期**：2026-12-20
> **构建环境**：Linux · JDK 17.0.21.1 · Gradle 9.9.3 · Kotlin 2.4.21 · AGP 9.5.3 · compileSdk 37 · SDK `~/Android/Sdk`。
> **路径**：均相对仓库根目录。

## 1. 结论速览（E1 关键指标）

| 指标 | 数值 | 来源 / 说明 |
| --- | --- | --- |
| Debug APK 体积 | **25,005,772 B = 23.84 MiB**（下载 23,555,084 B = 22.46 MiB） | `:app:assembleDebug` 产物 `app/build/outputs/apk/debug/app-debug.apk`，2026-12-20 11:01 |
| Debug 构成主项 | dex 57.57 MiB(未压)/20.79 MiB(压) · 字体 1.54/1.08 MiB · 其余 res 1.26/0.62 MiB | 19 个 dex，debug 不混淆/不压缩资源，体积不代表 release |
| 真实 release 基线 | **v0.7.3 APK = 5,988,120 B = 5.71 MiB / 5.99 MB** | GitHub Release 资产 `ZCFE-Union-v0.7.3.apk`（`gh release view`）。**plan 的“≈4.3M”口径有误，见 §3** |
| 精确单元测试数 | **706 项 / 98 个测试类，0 失败 / 0 错误 / 0 跳过** | `:app:testDebugUnitTest` 的 `build/test-results` XML 合计，与源码 `@Test` 计数 706 完全一致 |
| androidTest 文件数 | **33 个 `.kt` 文件** | `app/src/androidTest/**` 实测 |
| 页面数（Routes.kt `enum class Screen`） | **44 个**（含 5 个 Tab + 39 个明细/流程页） | `navigation/Routes.kt`。README“42 页”已滞后，见 §6 |
| P1 Baseline Profile | **机制就绪、模块可构建；本机无设备/模拟器无法重采集** | 见 §7：`:baselineprofile:assemble` 成功、已提交 2 个 profile、release APK 内含 `assets/dexopt/baseline.prof` |
| MiSans 可变字体 | **1,614,156 B（1.54 MiB，压缩后 1.08 MiB，占 v0.7.3 release ≈18.9%）** | `res/font/misans_vf.ttf`，4274 字形 / 4234 码位 / 单 `wght` 轴 400–700 |

---

## 2. Debug APK 体积与构成

构建命令：`./gradlew :app:assembleDebug` → `BUILD SUCCESSFUL`（缓存命中，`40 up-to-date`）。
产物：`app/build/outputs/apk/debug/app-debug.apk`（`com.union.campus.debug`，versionCode 95，versionName `0.7.3-debug`）。

- `apkanalyzer apk file-size`：**25,005,772 B（23.84 MiB）**
- `apkanalyzer apk download-size`：**23,555,084 B（22.46 MiB）**
- `du -h`：24M（磁盘/APK 签名块 + zip 目录开销约 0.9 MB）

### 2.1 按类别构成（zip 内未压缩 / 压缩后）

| 类别 | 未压缩 | 占比 | 压缩后 | 条目 |
| --- | --- | --- | --- | --- |
| **`.dex`（19 个）** | 57.57 MiB | 94.4% | 20.79 MiB | 19 |
| `res/font`（MiSans） | 1.54 MiB | 2.5% | 1.08 MiB | 1 |
| `res/*`（非字体：layout/drawable/raw…） | 1.26 MiB | 2.1% | 0.62 MiB | — |
| `resources.arsc` | 0.35 MiB | 0.6% | 0.35 MiB | 1 |
| `assets/*` | 0.13 MiB | 0.2% | 0.05 MiB | — |
| `lib/*.so` | 0.06 MiB | 0.1% | 0.06 MiB | — |
| `kotlin/*` | 0.05 MiB | 0.1% | 0.01 MiB | — |
| 其它（Manifest/META-INF） | <0.02 MiB | — | — | — |
| **合计（未压 60.98 MiB / 压 22.98 MiB）** | | | | 1495 |

最大单文件：`classes17.dex` 19.23 MB、`classes.dex` 18.98 MB、`classes16.dex` 12.92 MB（均为未压缩）。debug 之所以膨胀到 24 MB，是因为 **debug 变体不做 R8 混淆/裁剪、不做资源压缩，且被切成 19 个 dex**。**debug 体积不能与 release 直接比较**，发版体积以 release 为准（见 §3）。

> 结论：debug 体积用于回归对比（是否异常增大）而非发版基线；真正的体积优化目标应看 release。

---

## 3. Release 体积基线（**纠正 plan 的“≈4.3M”口径**）

### 3.1 本机能否产出 release APK？

不能。`app/build.gradle.kts` 的 `signingConfigs.release` 读取 `union.storePassword`/`union.keyPassword`（来自 `local.properties` 或环境变量），且 `app/union-release.keystore` **本地不存在**（`*.keystore` 已 gitignore）。因此本机无法产出签名 release APK；正式包由 CI Release 流水线用 Secret 签名构建（`RELEASE_NOTES.md` v0.7.3 亦如此记载）。

### 3.2 本地 `build/outputs` 里的 release 包是**陈旧 v0.6.x**，不是 0.7.x

`app/build/outputs/apk/release/app-release.apk` 存在，但 `apkanalyzer apk summary` 显示 **`com.union.campus / 90 / 0.6.0`**，体积 4,457,927 B（4.25 MiB），字体为 **Roboto Flex 186 KB**——这是旧版本残留产物。**plan 记录的“release≈4.3M”很可能取自这个 4.3M 的陈旧 v0.6.x 包**（v0.6.1 资产亦正好 4,457,927 B）。它**不代表** 0.7.3 / 0.7.4 当前代码，不能作为当前基线。

### 3.3 真实 release 基线（从 GitHub Release 取真实资产）

`gh release view v0.7.3`：资产 `ZCFE-Union-v0.7.3.apk`，`size = 5,988,120 B`。已下载并解包实测：

- v0.7.3 release：**5,988,120 B = 5.71 MiB / 5.99 MB**，1378 条目，未压 10.69 MiB / 压 5.50 MiB，**2 个 dex**。

| v0.7.3 release 构成 | 未压缩 | 压缩后 | 占 APK |
| --- | --- | --- | --- |
| `.dex`（2 个，R8 裁剪后） | 7.42 MiB | 3.43 MiB | ≈57% |
| **`res/font`（MiSans，`res/9A.ttf`）** | 1.54 MiB | 1.08 MiB | **≈18.9%** |
| `res/*` 非字体 | 1.20 MiB | 0.60 MiB | ≈10% |
| `resources.arsc` | 0.26 MiB | 0.26 MiB | ≈4% |
| `assets/*`（含 `dexopt/baseline.prof`） | 0.14 MiB | 0.05 MiB | ≈1% |
| `lib/*.so` | 0.06 MiB | 0.06 MiB | ≈1% |

### 3.4 体积趋势（真实 release 资产）

| 版本 | APK 体积 | 备注 |
| --- | --- | --- |
| v0.6.1 | 4,457,927 B（4.25 MiB） | 无 MiSans、无 Haze/Lottie/MaterialKolor |
| v0.7.1 | 5,789,888 B（5.52 MiB） | 引入新依赖 + MiSans 后跃升 |
| v0.7.2 | 5,789,888 B（5.52 MiB） | 与 0.7.1 持平 |
| **v0.7.3** | **5,988,120 B（5.71 MiB）** | 当前 release 基线（含 MiSans/Haze/MaterialKolor/Lottie/Lucide） |

> **0.7.4 预估**：`69bf668` 相对 `v0.7.3`（`aaf92f5`）只叠加了 P2 重组/`remember` 优化（不引入新依赖、不改字体），release 体积预计与 v0.7.3 基本持平，约 **5.99 MB**。要拿到 0.7.4 精确值，需下载 CI 产出的 v0.7.4 包或本地临时签名构建（本轮按任务约定不做签名构建）。

---

## 4. 字体 / 资源体积分析与子集化建议

### 4.1 MiSans 可变字体内部构成（实测 table 目录）

`app/src/main/res/font/misans_vf.ttf`：**1,614,156 B**（≈1.54 MiB，APK 内 deflate 后 1,131,074 B ≈1.08 MiB），与 v0.7.3 release 内 `res/9A.ttf` **md5 完全相同**（`2a6ea2ce7e681b62f610789adb82a2cc`），说明字体自 v0.7.3 起未变。

| 表 | 大小 | 占比 | 说明 |
| --- | --- | --- | --- |
| `glyf` | 911,815 B（890 KiB） | 56.5% | 字形轮廓（4274 字形） |
| **`gvar`** | **625,640 B（611 KiB）** | **38.8%** | **可变轴插值增量（wght 400–700）** |
| `cmap` | 22,276 B（21.8 KiB） | 1.4% | 码位映射 |
| `GPOS` | 18,000 B（17.6 KiB） | 1.1% | 字距/定位 |
| `loca` | 17,100 B（16.7 KiB） | 1.1% | 字形索引 |
| 其余（GSUB/name/head/hhea/hmtx/OS2/STAT/fvar/post） | 合计 <2.5 KiB | <0.2% | — |

字体现状：**已是子集**——仅 `wght` 单轴 400–700、4 个命名实例、`maxp.numGlyphs=4274`、`cmap` 覆盖 **4234 个码位（BMP 全部，CJK 统一表意 3765 个）**，远小于完整 MiSans（约 2.8 万+ 字形）。

### 4.2 在 release 中的权重

v0.7.3 release 里字体压缩后 1.08 MiB，占整个 APK **≈18.9%**——是**除 dex 之外最大的单项资产**，也是 release 体积最有杠杆的优化点（debug 因 dex 巨大显得字体只占 2.5%，容易被忽视）。

### 4.3 子集化可行性建议（按性价比排序）

1. **按真实用字再裁剪 glyph（推荐，收益中等且风险可控）**：当前 3765 个 CJK 字形是为“覆盖课表/成绩/生活等动态内容”留的余量。可扫描 `res/values*/strings.xml` + 已知动态来源（课程名/教师名/用户名取自运行时，无法完全枚举），求“静态字面量字集 ∪ GB2312 一级常用字（3755）”作为保底，删掉确实不用的生僻 CJK。经验上 glyf 可再降约 15–30%（≈0.15–0.25 MiB 未压，≈0.1–0.18 MiB 压缩）。**注意**：切勿只按静态文案裁剪，否则运行期动态中文会掉字（豆腐块）。
2. **收缩字重轴 / 实例数**：应用仅用 400/500/600/650/700 五档。`gvar` 已占 39%，但如果把设计上可合并的档（如 600 与 650 合并）收敛，可略减 `gvar`；**不建议**改静态字体——5 档静态 `glyf` 累加会远大于 1 个 VF（`gvar` 是高效的共享方案）。
3. **CJK 走系统字体、MiSans 只保留拉丁/数字/标题**（激进方案）：可把 1.5 MiB 砍到数百 KB 甚至更低，但正文中文改用系统字体，牺牲品牌字形一致性、且各机型字形不一，**不建议**在追求观感的项目里采用。
4. **去除无用 OpenType 特性/提示**：`GPOS/GSUB` 合计仅约 18 KB，字体无 hinting 指令，收益可忽略，不建议单独做。
5. **压缩格式**：Android 只吃 `.ttf/.otf`（不支持 woff2）；APK 已 deflate。进一步只有 Play 侧优化，端内无空间。

> **结论**：MiSans VF 是 release 的第二大体积项（≈19%），建议做一次“静态字面量 + 常用字保底 ∪ 动态来源抽样”的用字扫描后重做子集，目标压缩后 0.7–0.9 MiB（省约 0.2–0.4 MiB）；不建议改静态字体或砍中文品牌字形。若体积极度敏感，再考虑方案 3。

### 4.4 其余资源

- `res/layout*`（含 v31/v33）未压合计约 0.77 MiB，是 res 里最大宗（多为三方库布局），R8 资源压缩已按使用裁剪，进一步空间有限。
- `res/drawable-nodpi` 4 张 Hero 底片：`hero_jw.jpg` 61 KB、`hero_electric.jpg` 39 KB、`hero_xxt.jpg` 38 KB、`hero_shower.jpg` 26 KB（合计约 164 KB）；已是有损 jpg，可用 WebP/适度降质再省几十 KB。
- `res/raw/aboutlibraries.json` 约 101 KB（开源许可数据，功能所需，可考虑离线压缩/裁剪非展示字段但收益小）。
- `resources.arsc` 0.26 MiB：已通过 `localeFilters = zh,en` 裁掉多余语言，正常。

---

## 5. 单元测试精确数 + androidTest 文件数

### 5.1 单元测试

命令：`./gradlew :app:testDebugUnitTest` → `BUILD SUCCESSFUL`（输入未变，`UP-TO-DATE`，结果有效）。

从 `app/build/test-results/testDebugUnitTest/*.xml` **逐文件累加 `<testcase>`**：

- **测试类（XML）98 个**，**测试用例 706 项**
- **failures = 0，errors = 0，skipped = 0**
- 交叉校验：源码 `app/src/test` 下 `@Test` 注解总数 **= 706**（与 XML 完全一致）；`app/src/test` 共 100 个 `.kt` 文件（其中 2 个为辅助/非测试类）。**706 为当前精确值。**

口径对照（说明 README/发版说明的漂移）：
- `RELEASE_NOTES.md` v0.7.3：**677 项 / 90 套件**（v0.7.3 时点）
- `README.md`：**674 项**（更旧）
- 当前实测：**706 项 / 98 类**（0.7.4 新增后）。

### 5.2 androidTest 文件数

`find app/src/androidTest -name "*.kt"` = **33 个文件**（覆盖布局验收、通知到达、可访问性语义、Prism 组件几何等）。README 写“28 个设备端测试文件”，已滞后（实际 33，+5）。本轮不运行 instrumented 测试（无设备），仅统计文件数。

---

## 6. 页面数口径（Routes.kt `enum class Screen`）

以 `app/src/main/java/com/union/campus/navigation/Routes.kt` 的 `enum class Screen(...)` 逐项统计：

- **实际枚举 = 44 个**：绑定流程 7（Welcome / LoginAcademic / LoginHomework / LoginShower / BindElectric / BindElectricAdd / BindDone）+ 学习 18 + 生活 11 + 我的 8。
- 其中 5 个为底部 Tab：`Today · Timetable · Academics · Life · Profile`（`Screen.Tabs`）；其余 39 个为明细/设置/流程页。

**与 README 口径差异**：`README.md` 第 50/90 行写“共 42 个页面 / 5 Tab / 42 页面”，与实际枚举 44 相差 **+2**。原因是近几轮路由有增删合并（历史：42→46→45→44，`feat(shower): 钱包流水与订单详情` 等新增、`refactor: 落地暂缓的结构简化` 合并），README 架构图未同步更新。**以 `enum class Screen` 为唯一口径，当前 = 44。**

---

## 7. P1 Baseline Profile 状态 + `:baselineprofile` 模块可构建性

### 7.1 模块可构建性（✅）

- `./gradlew :baselineprofile:tasks` → **BUILD SUCCESSFUL**，任务图完整可解析：`collectNonMinifiedReleaseBaselineProfile`、`connectedNonMinifiedReleaseAndroidTest`、`connectedNonMinifiedBenchmarkAndroidTest`、`:app:copyReleaseBaselineProfileIntoSrc → :app:generateBaselineProfile` 等齐全。
- `./gradlew :baselineprofile:assemble` → **BUILD SUCCESSFUL（1m5s，132 tasks）**，4 个变体（`debug/release/nonMinifiedRelease/benchmark`）全部编译打包，产物 `baselineprofile/build/outputs/apk/**`（各 44,636,205 B）。生产者模块在 AGP 9.5.3 + Kotlin 2.4.21 下正常构建。

### 7.2 能否实际重采集（❌ 无设备，不伪造）

- `adb devices` → **无设备**（空列表）。
- 无 `~/Android/Sdk/emulator/emulator` 可执行文件、无 `~/.android/avd` → **本机无模拟器/AVD**。
- 因此 `generateBaselineProfile` 的 connected 执行（需真实 ART）**无法在本机跑**。按任务要求：**如实记录“无法重采集”，不生成/不提交任何伪造 profile**。真实生成本应由 `.github/workflows/baseline-profile.yml` 在 API 34 模拟器上手动 dispatch 完成。

### 7.3 已提交 profile 现状（⚠️ 陈旧 + 两份完全相同）

`app/src/release/generated/baselineProfiles/`：

| 文件 | 大小 | 行数 | md5 | mtime |
| --- | --- | --- | --- | --- |
| `startup-prof.txt` | 1,996,082 B | 19,957 | `32e590eee6163202c21a072a77ca1ae6` | 2026-12-16 12:38 |
| `baseline-prof.txt` | 1,996,082 B | 19,957 | `32e590eee6163202c21a072a77ca1ae6` | 2026-12-16 12:38 |

- 两份文件**内容完全相同**（md5 一致、行数一致），符合插件的 startup/baseline 双写现状，但“完全一致”值得在下次采集时确认是否预期（见 E4-20）。
- mtime 为 **2026-12-16**，早于 0.7.4 的多轮 UI 改动（P2 等在 12-19/12-20）→ **profile 相对当前代码已陈旧**；发版若要最佳启动收益，应重跑 `baseline-profile.yml` 刷新。

### 7.4 Profile 确实进入 release APK（✅ 实证）

- 真实 v0.7.3 release APK 解包确认含：**`assets/dexopt/baseline.prof` = 12,128 B** + `assets/dexopt/baseline.profm` = 619 B。
- 本地 `app-nonMinifiedRelease.apk`（debug 签名、同一 profile 合并链路）同样含 `assets/dexopt/baseline.prof` = 18,886 B + `.profm` = 989 B。
- 说明 `compileReleaseArtProfile` 已把源集里的 human-readable profile 编译进 APK 的 `assets/dexopt/`，profileinstaller 会在首启安装进 ART。**源 `.txt`（各 2 MB 纯文本）不会被打进 APK**，不占发版体积。

### 7.5 结论

| 项 | 状态 |
| --- | --- |
| `:baselineprofile` 模块可构建（4 变体 + 任务图） | ✅ 通过 |
| release APK 内含 `assets/dexopt/baseline.prof` | ✅ 实证（v0.7.3 12,128 B / nonMinifiedRelease 18,886 B） |
| 本机重新采集 profile | ❌ 无设备/模拟器，无法执行；未伪造 |
| 已提交 profile 新鲜度 | ⚠️ 2026-12-16，相对 0.7.4 已陈旧；两份完全相同待确认 |
| 建议 | 发版前视需要在 CI 手动 dispatch `baseline-profile.yml` 重采一次，并确认 startup/baseline 两份是否应相同 |

---

## 8. 复现命令

```bash
# Debug APK 体积/构成
./gradlew :app:assembleDebug
ls -l app/build/outputs/apk/debug/app-debug.apk
~/Android/Sdk/cmdline-tools/latest/bin/apkanalyzer apk file-size     app/build/outputs/apk/debug/app-debug.apk
~/Android/Sdk/cmdline-tools/latest/bin/apkanalyzer apk download-size app/build/outputs/apk/debug/app-debug.apk

# 精确单元测试数（XML 累加）
./gradlew :app:testDebugUnitTest
python3 - <<'PY'
import glob, xml.etree.ElementTree as ET
t=f=e=s=0
for p in glob.glob('app/build/test-results/testDebugUnitTest/*.xml'):
    r=ET.parse(p).getroot()
    t+=int(r.get('tests',0)); f+=int(r.get('failures',0)); e+=int(r.get('errors',0)); s+=int(r.get('skipped',0))
print('tests',t,'failures',f,'errors',e,'skipped',s)
PY
grep -rn "@Test" app/src/test --include=*.kt | wc -l   # 交叉校验 706

# androidTest / 页面数
find app/src/androidTest -name '*.kt' | wc -l
python3 -c "import re;s=open('app/src/main/java/com/union/campus/navigation/Routes.kt').read().split('enum class Screen',1)[1].split(';',1)[0];print('screens',len(re.findall(r'\n    ([A-Z][A-Za-z0-9]*)\s*\(',s)))"

# Baseline 模块可构建性
./gradlew :baselineprofile:tasks
./gradlew :baselineprofile:assemble
adb devices   # 空 → 无法重采集

# 真实 release 基线（需 gh 已登录）
gh release view v0.7.3 --json assets
```

## 9. 风险与建议小结

1. **plan 的“release≈4.3M”需更正为真实 v0.7.3 ≈5.99 MB**——4.3M 是本地陈旧的 v0.6.x 产物，会低估发版体积约 1.5 MB。
2. **字体是 release 第一非代码体积项（≈19%）**：做一次用字扫描再子集化，是当前最划算的体积优化；不要改静态字体或砍掉中文品牌字形。
3. **README 口径漂移**：页面 42→44、单测 674→706、设备测试文件 28→33。建议后续单独校正 README（本轮按要求不改 README/version）。
4. **Baseline Profile 陈旧**：发版前在 CI 重采一次；同时确认 `startup-prof.txt` 与 `baseline-prof.txt` 完全相同是否符合插件预期。
