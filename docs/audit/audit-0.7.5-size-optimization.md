# 0.7.5 包体可优化项量化分析

> 审计对象：ZCFE-Union v0.7.4 正式 release APK（已上线，本次**不改动**）。
> 目的：为下一版（0.7.5）探索包体可优化项，**精确量化**每项收益/风险并给出推荐组合。
> 边界：**本报告不改任何生产源码 / 字体 / 图片 / build.gradle / version**。所有实验均在 `/tmp/opencode/size-exp/` 的**副本**上完成；仓库除本文件外保持 clean。待拍板后再实施。
> 日期：2026-12-21　分析基线 APK：`/tmp/opencode/ZCFE-Union-v0.7.4.apk`（5,988,120 B）

---

## 0. 结论先行（TL;DR）

1. **真正「零视觉变化 + 低风险」可落地的只有一项：4 张 Hero 底图转 WebP**，约省 **104 KiB**（q80），投影 APK ≈ **5,881,426 B（5.61 MiB）**。
2. **最大单项杠杆是字体**：字体项压缩后 1104.6 KiB，占 APK 18.9%。但它是**产品/视觉决策**——
   - 弃用 MiSans 改系统字体（F1）：省 **1104.6 KiB（1.079 MiB）**，全站字形改变；
   - VF→单静态字重（F2）：省 **444.9 KiB（0.434 MiB）**，但 500/600/650/700 真实字重全丢，粗体变合成伪粗。
   - 「收窄轴」「合并命名实例」「字面量再子集」收益都很小（≤44 KiB）且各有代价，**不划算**。
3. **`androidx.appcompat` 看似冗余（源码 0 引用），但 R8 之后仍保留 ~205 个类 → 说明运行时可达**（经 biometric / lottie / splashscreen 链路）。因此**不可盲目 exclude**，否则大概率运行时 `NoClassDefFoundError`。列为「技术验证项」，不放进安全档。若实测可删，约省 0.10–0.18 MiB。
4. **特性库（Haze/Lottie/MaterialKolor）只报告体积与移除代价**，均为产品决策，不推荐默认删除。Lucide 虽贵为图标库，但 dex 占用实测极小、且被约 50 个文件使用，**无收益也不可删**。

---

## 1. 基线构成

### 1.1 APK 分区（压缩后，即真实下载体积构成）

| 分区 | 压缩后(B) | KiB | 占压缩条目合计 | 说明 |
|---|---:|---:|---:|---|
| dex | 3,602,922 | 3518.5 | 62.44% | `classes.dex` 1,150,918 + `classes2.dex` 2,452,004 |
| res（含字体） | 1,756,489 | 1715.3 | 30.44% | 其中 `res/9A.ttf`=字体 **1,131,074**；其余 res **625,415** |
| resources.arsc | 270,284 | 263.9 | 4.68% | 未压缩存储（method 0） |
| lib | 67,480 | 65.9 | 1.17% | 原生 so（含 `libandroidx.graphics.path.so` 等） |
| assets | 55,268 | 54.0 | 0.96% | `PublicSuffixDatabase.list` 42,484 + `baseline.prof` 12,167 |
| other | 16,805 | 16.4 | 0.29% | 其余零散 |
| META-INF | 1,056 | 1.0 | 0.02% | 已排除 `LICENSE.txt` |
| **条目合计** | **5,770,304** | 5635.1 | 100% | |
| **APK 文件大小** | **5,988,120** | 5847.8 | — | 与条目合计差 217,816 B = zip 中央目录 + APK 签名块 |
| （Play download-size 估） | 5,508,950 | 5380.0 | — | |

> 与已知基线核对一致：`classes.dex`=1123.9 KiB、`classes2.dex`=2394.5 KiB（dex 合计 3.44 MiB）、字体 1104.6 KiB（18.4%）、res 其余 0.60 MiB。

### 1.2 res 细分（按压缩后）

| 类型 | 压缩后(B) | 说明 |
|---|---:|---|
| `.ttf` | 1,131,074 | 唯一字体 `misans_vf.ttf`（raw 1,614,156） |
| `.xml` | 373,969 | 布局/向量/资源 xml（binary） |
| `.jpg` | 163,764 | **4 张 Hero 底图，存储不压缩（method 0）** |
| `.png` | 74,473 | 图标/点九等 |
| `.json` | 13,209 | `res/M7.json`（aboutlibraries.json，raw 99,448） |

### 1.3 字体基线（`app/src/main/res/font/misans_vf.ttf`）

- 文件 raw **1,614,156 B**；zlib level-9 deflate **1,131,074 B = 1104.6 KiB**（与 APK 内 `res/9A.ttf` 压缩条目**完全一致**）。
- 已是**可变字体子集**：单 `wght` 轴 400–700，`maxp.numGlyphs=4274`，`cmap` 4233 码位，CJK 统一表意 **3765**（≈GB2312 一级 3755）。
- 表构成（raw）：`glyf` 911,815（56.5%）、**`gvar` 625,640（38.8%）**、`cmap` 22,276、`GPOS` 18,000、`loca` 17,100、其余 <2.5 KiB。
- **关键判断：3765 CJK ≈ GB2312 一级，字面量删字几乎无收益；字体真正杠杆是 gvar（可变轴）与是否改用系统字体。**

---

## 2. 各方案量化

> 约定：APK 体积 == zip 项存储/压缩体积差（对资源副本重新 deflate 的字节差即 APK 体积差，无需签名重打包）。
> dex 压缩率实测 = dex 压缩后/未压 = 3,602,922 / 7,796,244 = **0.4621**（用于 dex 类项估算）。

### 2.1 字体（第一杠杆）

| 方案 | 原始(B) | deflate L9(B) | 预计 APK 节省 | 视觉/功能风险 | 产品决策 |
|---|---:|---:|---:|---|---|
| **基线 MiSans VF** | 1,614,156 | 1,131,074（1104.6 KiB） | — | — | — |
| **F1 弃用 MiSans，改系统字体** | 0 | 0 | **−1,131,074（1104.6 KiB / 1.079 MiB / 18.9%）** | 全站中文字形变系统字体，品牌一致性丢失，各机型不一致 | **是（强视觉/品牌）** |
| **F2 VF→单静态 `wght=400`** | 979,868 | 675,481（659.6 KiB） | **−455,593（444.9 KiB / 0.434 MiB）** | 丢失 500/600/650/700 真实字重，粗体改合成伪粗，标题/按钮/数字观感变差 | **是（视觉）** |
| F2′ 双静态 400+700 | 1,958,732 | 1,353,361（1321.6 KiB） | +222,287（**反而更大，否决**） | 两个静态 glyf 叠加压缩 > 一个 VF | — |
| F3 收窄轴 400–600 | 1,611,524 | 1,086,084 | −44,990（43.9 KiB），但 650/700→600 | 大标题/仪表盘数字被压平为 600 | 是（视觉，收益小） |
| F3 收窄轴 500–700 | 1,612,452 | 1,088,793 | −42,281（41.3 KiB），但 400→500 | 正文整体变中等字重 | 是（视觉，收益小） |
| F3′ 合并命名实例→2 个 | 1,614,132 | 1,131,063 | −11 B（`fvar` 仅 68 B，可忽略） | — | 否 |
| **F4 字面量∪strings∪ASCII∪GB2312-1 子集（保留 VF）** | 1,546,936 | 1,098,624 | **−32,450（31.7 KiB）** | 只剩 3850 码位（删 10 个多余 CJK + 部分符号）；字体**已≈GB2312-1**，且动态文本（生僻姓名/通知）仍可能缺字 | **否（不划算）** |

**实际用到的字重**（`app/src/main/java/com/union/campus/ui/theme/Type.kt`）：**400 / 500 / 600 / 650 / 700 五档全部在用**——
- 700：`PageTitle / Display / Metric / MetricCompact / SegmentLabelSelected`
- 650：`CourseInfoTitle`（仅 1 处）
- 600：`SectionTitle / Caption / ButtonLabel / DockLabel / BodyEmphasized / MetricSmall / DialogHeadline / DetailBarTitle / CourseInfoTime` 以及默认 `emphasized()`
- 500：`Caption2 / SegmentLabelUnselected / labelMedium / labelSmall`
- 400：`regular() / ListTitle / Subhead / Reading / Footnote / DialogBody / CourseInfoLabel`

> 含义：F2（单静态）会让上述**所有标题/按钮/标签/数字**失去真实多字重；F3 收窄轴会砍掉 700 或 400 这一整端。二者都是明显的视觉降级。
> F4 数据说明「已接近 GB2312 一级，再子集不划算」：全 GB2312-1(3755) 在字体中都在，仅多 10 个 CJK；把字面量/符号也纳入后仍保留 3850/4233 码位，只省 31.7 KiB。

### 2.2 图片 WebP（4 张 Hero 底图）

4 张底图在 APK 内为 **method 0（存储、不 deflate）**，故「WebP 文件字节」即为「APK 内字节」，节省 = JPG 存储字节 − WebP 字节。

| 图 | 对应 drawable | 分辨率 | APK 内(B) | WebP q80 | WebP q70 | q80 省 | q70 省 |
|---|---|---:|---:|---:|---:|---:|---:|
| `res/BJ.jpg` | `hero_jw` | 640×399 | 61,044 | 26,820 | 21,754 | 34,224 | 39,290 |
| `res/iK.jpg` | `hero_electric` | 640×396 | 39,113 | 10,774 | 8,628 | 28,339 | 30,485 |
| `res/1t.jpg` | `hero_xxt` | 640×403 | 37,715 | 12,300 | 9,892 | 25,415 | 27,823 |
| `res/AG.jpg` | `hero_shower` | 640×397 | 25,892 | 7,176 | 5,752 | 18,716 | 20,140 |
| **合计** | | | **163,764** | **57,070** | **46,026** | **106,694** | **117,738** |

| 方案 | 原始(B) | WebP 后(B) | 预计 APK 节省 | 风险 | 产品决策 |
|---|---:|---:|---:|---|---|
| WebP q80 | 163,764 | 57,070 | **−106,694（104.2 KiB）** | 低（照片类；minSdk 26 原生支持 WebP）。**但** `CredentialHeroContrastTest` 会采样 Hero 像素校验文字对比度，lossy 后须复跑该测试 | 否 |
| WebP q70 | 163,764 | 46,026 | −117,738（115.0 KiB） | 较 q80 更省但 640px 照片在 q70 可能出现块状伪影；对比度测试同样需复跑 | 否（视觉略降） |

> 参考：4 图均为 `CredentialScreens.kt` 凭证页 Hero 底图（白色文字浮于其上），故**推荐 q80** 以尽量不扰动像素；若对比度测试抖动可提到 q85 或对 `hero_jw`（白底最敏感）单独保留原 JPG。

### 2.3 `androidx.appcompat` 冗余（dex 大头）

**来源追溯**（`./gradlew :app:dependencies --configuration releaseRuntimeClasspath`）：
- `androidx.biometric:biometric:1.1.0` → `androidx.appcompat:appcompat:1.2.0 -> 1.7.0`（**实依赖**，MainActivity 用到 BiometricPrompt）
- `com.airbnb.android:lottie:6.7.1` → `androidx.appcompat:appcompat:1.6.1 -> 1.7.0`（**实依赖**；Lottie View 层继承 AppCompat）
- `androidx.core:core-splashscreen:1.2.0` → `androidx.appcompat:appcompat-resources:1.7.0` → 约束到 `appcompat:1.7.0`

| 项 | 值 |
|---|---|
| 源码直接引用 | **0 处**（`grep androidx.appcompat app/src/main` 无命中） |
| 0.7.4 dex 中仍保留的 appcompat 类 | **约 205 个**（widget 114 + view.menu 33 + app 28 + view 12 + 顶层 1 …） |
| defined-only 未压（含方法/字段/常量引用，前次审计口径） | ~405 KiB（396 KiB） |
| 本次实测 `代码+类数据` 下界（0.7.4 真实 dex） | 153.6 KiB / 205 类 |
| 约压缩（×0.462） | ~183 KiB（0.18 MiB） |
| 保守预计 APK 节省 | **0.10–0.15 MiB** |

**可行性结论（风险优先）**：R8 `isShrinkResources`/`minify` 早已开启，若 appcompat 真的不可达，R8 会把它删掉；**现在仍保留 ~205 个类，说明它事实上可达**（biometric / lottie / splashscreen 内部链路引用）。因此 **`exclude group:'androidx.appcompat'` 不可盲删**——需同时从 biometric 与 lottie 排除，并做运行时验证；否则一旦 BiometricPrompt 或 Lottie/splash 主题路径触发 AppCompat 类，直接 `NoClassDefFoundError` 崩溃。「0 处源码引用」≠「可删」。**列为技术验证项，不进入安全档。**

### 2.4 特性库（仅报告体积与移除代价，不改）

| 库 | 0.7.4 dex 类数(实测) | defined-only 未压(参考) | `代码+类数据` 实测下界 | 约压缩(×0.462) | 用途（文件数/功能点） | 移除代价 |
|---|---:|---:|---:|---:|---|---|
| **Haze**（含 haze-glass / material3） | 190–197 | ~301 KiB | 151.0 KiB | ~139 KiB（0.136 MiB） | Dock 玻璃质感，2 文件（`PrismHaze.kt`/`PrismDock.kt`） | Dock 失去毛玻璃 → 改纯色/半透明，观感明显变化 |
| **Lottie**（lottie-compose） | 156–157 | ~115 KiB | 95.5 KiB | ~53 KiB（0.052 MiB） | `PrismLottie.kt` 封装 + `WelcomeScreen`（lottie_welcome）+ `ScreenScaffold`（lottie_empty） | 欢迎页 / 空态装饰动效变静态 |
| **MaterialKolor**（含 dynamiccolor） | 52–62 | ~147 KiB | 73.2 KiB | ~68 KiB（0.066 MiB） | `ThemePresets.kt` 单文件：种子色→M3 动态配色 | 失去种子色动态配色，退回固定调色板 |
| **Lucide**（icons-lucide-cmp） | 1（实测定义类极少） | — | 1.1 KiB | 可忽略（<2 KiB） | 约 **50** 个文件使用图标 | 海量图标需替换，**不可行**；且 dex 占用本就极小、**无收益** |
| okhttp（参考，非移除项） | 160–168 | ~263 KiB | 114.6 KiB | ~121 KiB（0.119 MiB） | 网络栈，必需 | 不可移除 |

> 说明：「defined-only 未压」与「代码+类数据下界」口径不同——前者计入每类的方法/字段/类型/字符串引用与调试信息，后者仅 sum(`code_item`+`class_data`)，为**严格下界**（已用 Toolbar 11,457 vs 旧 dump 12,697 校准，误差 ~10%）。两者共同说明**相对量级**：Haze ≳ Lottie ≳ MaterialKolor ≫ Lucide。

### 2.5 其它

| 项 | 体积 | 结论 |
|---|---|---|
| `assets/PublicSuffixDatabase.list`（okhttp，raw 132,737 → comp 42,484 = 41.5 KiB） | 41.5 KiB | **保留**。OkHttp cookie 公有后缀校验依赖它；xxt/shower 登录走 cookie 会话，删除有兼容性风险，收益小 |
| `res/M7.json`（aboutlibraries.json，raw 99,448 → comp 12,317 = 12.0 KiB） | 12.0 KiB | 收益小（minify 至多省几 KiB），且「开源许可」页依赖；**不动** |
| R8 进一步收紧 | — | release 已 `isMinifyEnabled=true` + `proguard-android-optimize.txt`；`proguard-rules.pro` 明确 **`-dontobfuscate`**（为可读崩溃栈），未开 `-repackageclasses`/`allowaccessmodification`。开启混淆式重打包可再省少量 dex（类名缩短），但**与「可读堆栈」目标冲突**，属策略取舍；本轮**不建议** |

---

## 3. 推荐组合

> 基线 APK 文件 = **5,988,120 B（5.71 MiB）**；下表「投影大小」按项字节差直接扣减（未计 zip 结构随少几项产生的数 KB 抖动）。

### A. 零视觉变化 / 安全档（可直接做）

**唯一真正「零视觉变化 + 低风险」：4 张 Hero 底图 → WebP q80。**

| 组合 | 合计节省 | 投影 APK 文件 | 前置条件 |
|---|---:|---:|---|
| WebP q80（4 张 Hero） | **104.2 KiB** | **5,881,426 B（5.61 MiB）** | 复跑 `CredentialHeroContrastTest` 确认对比度通过 |

- 若想更省一点改用 q70：省 115.0 KiB → 5,870,382 B，但照片轻微伪影，需接受视觉微降。
- **补充（技术验证项，非零风险）**：`appcompat` 排除若经运行时实测可行，可再省 ~0.18 MiB → 约 **5,694,094 B（5.43 MiB）**。当前判断为「不可盲删」，**先验证后纳入**，不建议与安全档捆绑承诺。

### B. 需拍板的视觉 / 产品档（收益大，但有取舍）

| 组合 | 合计节省 | 投影 APK 文件 | 主要代价 |
|---|---:|---:|---|
| **B1** 字体 F2 单静态（`wght=400`，合成粗）+ WebP q80 | **549.1 KiB** | **5,425,833 B（5.17 MiB）** | 所有标题/按钮/数字失去真实字重（500/600/650/700→合成粗），观感下降 |
| **B2** 字体 F1 弃用 MiSans（改系统字体）+ WebP q80 | **1.21 MiB** | **4,750,352 B（4.53 MiB）** | 全站中文字形改系统字体，品牌一致性丢失；**单项最大杠杆 18.9%** |
| **B3** 在 B2 基础上再去 Haze + Lottie + MaterialKolor（估） | **≈1.47 MiB** | **≈4,483,946 B（4.28 MiB）** | Dock 失毛玻璃、欢迎/空态动效变静态、动态配色退回固定（三项可按需勾选） |

> 上述特性库三项彼此独立，可按产品取舍逐项开关（各自的约压缩量见 §2.4）。字体 F2 与 F1 二选一，不建议叠加（本身互斥：F1 已无字体）。

---

## 4. 复现命令

实验脚本位于 `/tmp/opencode/size-exp/`（均为对副本操作，不触碰仓库）。关键步骤：

```bash
# 0) 工具环境（本机已有 /tmp/ftvenv，含 fonttools 4.69.1 / brotli / pillow）
/tmp/ftvenv/bin/python -c "import fontTools,PIL,brotli;print('ok')"

# 1) 字体 deflate 基线（应得 1,131,074）
/tmp/ftvenv/bin/python - <<'PY'
import zlib,pathlib
d=pathlib.Path('app/src/main/res/font/misans_vf.ttf').read_bytes()
c=zlib.compressobj(9,zlib.DEFLATED,-15); print(len(c.compress(d)+c.flush()))
PY

# 2) F2 单静态：instancer 到 wght=400 后 deflate
/tmp/ftvenv/bin/python - <<'PY'
import zlib,io
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont
f=TTFont('app/src/main/res/font/misans_vf.ttf')
instantiateVariableFont(f,{"wght":400},inplace=True,updateFontNames=False)
b=io.BytesIO(); f.save(b); d=b.getvalue()
c=zlib.compressobj(9,zlib.DEFLATED,-15); print('static400',len(d),'deflate',len(c.compress(d)+c.flush()))
PY

# 3) F4 子集（保留 VF/gvar）：pyftsubset 以 字面量∪strings∪ASCII∪GB2312-1 的码位集
/tmp/ftvenv/bin/pyftsubset app/src/main/res/font/misans_vf.ttf \
  --unicodes-file=/tmp/opencode/size-exp/f4_unicodes.txt \
  --layout-features='*' --output-file=/tmp/opencode/size-exp/misans_f4.ttf
# （完整码位集构建见 /tmp/opencode/size-exp/font_f4.py）

# 4) 图片 WebP q80/q70（Pillow，保持分辨率）
/tmp/ftvenv/bin/python - <<'PY'
from PIL import Image; import io
for n in ["hero_jw","hero_electric","hero_xxt","hero_shower"]:
    im=Image.open(f"app/src/main/res/drawable-nodpi/{n}.jpg").convert("RGB")
    for q in (80,70):
        b=io.BytesIO(); im.save(b,"WEBP",quality=q,method=6)
        print(n,q,len(b.getvalue()))
PY

# 5) appcompat 依赖来源
./gradlew -q :app:dependencies --configuration releaseRuntimeClasspath | grep -iE 'appcompat'

# 6) dex 逐包体积（本仓库脚本：解析真实 0.7.4 dex 的 code_item+class_data）
/tmp/ftvenv/bin/python /tmp/opencode/size-exp/dex/dexparse3.py

# 7) APK 分区体积
/tmp/ftvenv/bin/python /tmp/opencode/size-exp/breakdown.py
```

---

## 5. 边界声明与后续

- **本报告不改动任何生产代码、字体文件、图片、`build.gradle(.kts)` 或版本号**；`app/src/main/res/font/misans_vf.ttf`、4 张 `hero_*.jpg` 均原样保留。
- 所有测量基于 **v0.7.4 正式 APK** 与资源/字体/图片副本；dex 类项为**估算**（×0.4621 压缩率），字体/图片为**精确字节差**（重 deflate / WebP 实际字节），二者误差来源已在文内标注。
- **待用户拍板后再实施**：
  1. 安全档（WebP q80）可直接排期，落地时复跑 `CredentialHeroContrastTest`。
  2. `appcompat` 排除需先做运行时验证（临时 keystore 出包 + 走 Biometric/Lottie/splash 路径），确认不崩再纳入。
  3. 字体方案（F1/F2）与特性库移除（Haze/Lottie/MaterialKolor）为**视觉/产品决策**，需产品与设计确认。

---

### 附录：数据出处

- APK 分区、zip 项字节、Hero JPG method：`/tmp/opencode/size-exp/breakdown.py`
- 字体表构成 / F2 静态 / F3 收窄 / F4 子集：`/tmp/opencode/size-exp/font_exp.py`、`font_f3f4.py`、`font_f4.py`、`f4b.py`
- 图片 WebP：`/tmp/opencode/size-exp/img_exp.py`
- dex 逐包体积（真实 0.7.4 dex）：`/tmp/opencode/size-exp/dex/dexparse3.py`
- 依赖树：`/tmp/opencode/size-exp/deps-release.txt`
- 字体/字重定义：`app/src/main/java/com/union/campus/ui/theme/Type.kt`；Hero 引用：`app/src/main/java/com/union/campus/ui/screens/me/CredentialScreens.kt`；R8 规则：`app/proguard-rules.pro`；构建配置：`app/build.gradle.kts`

---

## 落地记录（本轮）

> 日期：2026-12-21　对象：v0.7.5（master，下一版；v0.7.4 已发版不动）。
> **决策：字体保留 MiSans 不动；特性库（Haze/Lottie/MaterialKolor/Lucide）不动。** 本轮仅落地「安全档」Hero 底图 WebP，并对 appcompat 做溯源＋排除实验（只出结论，不改依赖）。

### 1. Hero 底图 jpg → WebP q80（已实施并提交）

Pillow（`method=6, quality=80`，保持原分辨率、保持资源名 `hero_*`）转换，删除对应 `.jpg`。引用点核对：全仓仅 `CredentialScreens.kt` 的 `R.drawable.hero_jw/hero_xxt/hero_shower/hero_electric`（资源 id 只由文件名主体决定，改名 `.jpg→.webp` 后 `R.drawable.hero_*` 不变）；无按扩展名/路径引用；无 jpg 与 webp 并存。

| 图 | 分辨率 | 旧 jpg(B) | 新 webp q80(B) | 节省(B) |
|---|---|---:|---:|---:|
| `hero_jw` | 640×399 | 61,044 | 26,820 | 34,224 |
| `hero_electric` | 640×396 | 39,113 | 10,774 | 28,339 |
| `hero_xxt` | 640×403 | 37,715 | 12,300 | 25,415 |
| `hero_shower` | 640×397 | 25,892 | 7,176 | 18,716 |
| **合计** | | **163,764** | **57,070** | **106,694（=104.2 KiB）** |

- **APK 内口径**：debug APK 实测 4 张 WebP 均为 `STORED(method=0)`，`raw==comp`（57,070B），故「省字节 = APK 减少字节」。实测基线 release APK（含本改动）**5,988,120 → 5,881,436 B（−106,684 B）**，与预测 5,881,426 B 吻合（差 10B 为 zip 结构抖动）。
- **门禁（全绿）**：`:app:assembleDebug` ✅、`:app:testDebugUnitTest` ✅（**`CredentialHeroContrastTest` 已强制重跑：3 tests / 0 failures / 0 errors**）、`:app:lintDebug` ✅（0 告警门槛）、`:app:compileDebugAndroidTestKotlin` ✅、`tools/check-contrast.py` → `PASS`。
  - 说明：`CredentialHeroContrastTest` 以「纯白/纯黑底片极值」数学建模、**不采样实际图片像素**，因此 lossy WebP 不会改变其判定（重跑确认仍全过）；`check-contrast.py` 与 Hero 图片无关，同样不受影响。
- **提交**：`c59a7c0 perf(assets): Hero 底图转 WebP q80 减小包体`（仅这 4 张图片改动，tree 干净）。

### 2. `androidx.appcompat` 溯源与排除实验（仅验证，**未提交任何依赖/gradle 改动**）

**2.1 依赖来源**（`./gradlew :app:dependencyInsight --configuration releaseRuntimeClasspath --dependency androidx.appcompat:appcompat`）——三方引入，均为**实依赖**：

- `androidx.biometric:biometric:1.1.0` → `appcompat:1.2.0 -> 1.7.0`
- `com.airbnb.android:lottie:6.7.1`（经 `lottie-compose`）→ `appcompat:{require 1.6.1; reject _} -> 1.7.0`
- `androidx.core:core-splashscreen:1.2.0` → `appcompat-resources:1.7.0` →（atomic group 约束）`appcompat:1.7.0`

> glance / aboutlibraries / haze / materialkolor 均**不**直接引入 appcompat。源码直接引用 `androidx.appcompat` 处数 = **0**。

**2.2 基线保留量**：v0.7.4 正式 APK 与本轮同代码基线 release APK 中，`androidx.appcompat` 均保留 **205 个类**（`apkanalyzer dex packages --defined-only`，`androidx.appcompat` 包定义字节 186,704B）——说明 appcompat 在依赖图中**可达**、非死代码。

**2.3 排除实验（临时 worktree，实验后已删除、`git status` 干净）**：
- 手段：`configurations.all { exclude(group = "androidx.appcompat") }`（同组连带 `appcompat-resources`）+ 临时 keystore + `UNION_STORE_PASSWORD/UNION_KEY_PASSWORD` 环境变量 + `:app:assembleRelease`（minified）。
- 结果：**BUILD SUCCESSFUL**；R8 **无 `Missing class` / `NoClassDefFound` 告警**；产物 APK：appcompat 定义类 **0**、external 引用 **0**；类总数 **7,028 → 6,749（−279 类）**；APK **5,881,436 → 5,479,026 B（−402,410 B ≈ 393.0 KiB）**（大于审计 0.10–0.18 MiB 的估计，因连同 `appcompat-resources` 资源一并移除）。
- **关键判读**：排除后 R8 **静默裁剪了 279 个类的簇**（205 个 appcompat + 74 个仅经 appcompat 可达的类）且**无告警**。这只能证明「强制缺席时 R8 能裁掉它」，**不能证明运行时安全**——基线保留 205 类正说明其在真实依赖图中可达；无真机/模拟器的条件下**无法证明** 生物识别 / Lottie / 冷启闪屏 等运行路径不会触达 AppCompat 类（一旦触达即 `NoClassDefFoundError`）。
- **结论：不提交排除改动；标记「需真机运行时签核」。** 若真机验证通过，可再省约 393 KiB（投影 master-release ≈ 5.48 MB 量级，具体以带签名正式包实测为准）。

**2.4 真机运行时验证步骤（给用户；本机无 adb 设备/AVD 未执行）**：
1. 备两包：**A = 正常 release**（master 直接 `assembleRelease`）；**B = 排除 appcompat 的实验包**（临时加 `exclude(group="androidx.appcompat")`）。
2. `adb install -r B.apk`；`adb logcat -c`；另开 `adb logcat -s AndroidRuntime:E System.err:W | grep -iE "appcompat|NoClassDefFound|ClassNotFound"`。
3. 逐条走并观察：① **生物识别解锁**（登录/凭证中心触发 BiometricPrompt 指纹/面容）；② **欢迎页 Lottie**（首启 WelcomeScreen `lottie_welcome`）；③ **空态 Lottie**（空列表 `ScreenScaffold` `lottie_empty`）；④ **冷启动闪屏**（`core-splashscreen` 主题）；⑤ 打开任一可能 inflate `Toolbar`/AppCompat 主题的界面。
4. **判定**：任一路径出现 `java.lang.NoClassDefFoundError: androidx.appcompat…` 或崩溃/白屏 → **不可删除**，放弃该项；全部无异常 → 方可考虑纳入，并再跑一轮 monkey 冒烟。
5. 装 **A 包**走同样路径做对照，排除设备/网络等环境因素。
6. 复核后如确认删除，需同步从 biometric / lottie / splashscreen 三条链按具体库排除，避免误伤 `appcompat-resources` 资源。

### 3. 本轮边界与残余
- 未改字体、未去特性库、未改 `versionCode/versionName`；仅提交 4 张 WebP（`c59a7c0`）与本落地记录。
- 临时 `app/union-release.keystore`、临时 worktree 均已删除，主仓 `git status` 干净。
- 残余：`CredentialHeroContrastTest` 文件内注释仍写 `hero_jw.jpg`（仅文档字符串，无功能影响，未在本次改动范围）；appcompat 删除仍为未决（待真机签核）。
