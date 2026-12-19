<div align="center">
  <img src="docs/img/readme/banner.svg" alt="郑财校园 Union" width="100%" />
</div>

<div align="center">

[![Release](https://img.shields.io/github/v/release/austonyan/ZCFE-Union?style=flat-square&color=F82850&label=release)](https://github.com/austonyan/ZCFE-Union/releases/latest)
[![CI](https://github.com/austonyan/ZCFE-Union/actions/workflows/ci.yml/badge.svg?branch=master)](https://github.com/austonyan/ZCFE-Union/actions/workflows/ci.yml)
![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-BOM%202026.09-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![Material 3](https://img.shields.io/badge/Material%203-Expressive-F82850?style=flat-square&logo=materialdesign&logoColor=white)

**课表、成绩、学习通作业、洗浴、电费 —— 一个 App 装下校园生活。**

原生 Android · 非官方客户端 · 数据只读同步、本地优先

</div>

---

## 目录

- [功能](#功能)
- [界面与设计](#界面与设计)
- [下载安装](#下载安装)
- [架构](#架构)
- [技术栈](#技术栈)
- [本地构建](#本地构建)
- [质量与工程化](#质量与工程化)
- [文档地图](#文档地图)
- [隐私与边界](#隐私与边界)
- [参与贡献](#参与贡献)
- [免责声明](#免责声明)
- [致谢](#致谢)

## 功能

| 模块 | 能做什么 |
| --- | --- |
| 🏠 **今天** | 今日课程与「正在上课」倒计时；电费、洗浴、空闲教室生活卡；待办聚合。空闲 30 秒刷新，上课中切到 1 秒 |
| 📅 **课表** | 周视图网格、左右滑动切周、当前时间线；课程地点与教师；按课次精确调度的上课提醒 |
| 🎓 **教务** | 成绩与 GPA、考试安排、教务通知、学籍档案、教学评价、选课、空闲教室查询 |
| 📚 **学习通** | 只读同步课程与未交作业；24 / 6 / 1 小时分档提醒；通知中心；作业行内展开详情 |
| 🚿 **洗浴** | 楼栋 / 区域 / 设备四级选择；空闲状态、排队进度、预约倒计时；钱包余额与消费记录 |
| ⚡ **电费** | 余额、今日 / 本周 / 近 6 个月用量；用量明细可自选区间；低余额提醒（低于 20 度时每日 20:00） |
| 👤 **我的** | 教务 / 学习通 / 洗浴 / 电费四套账号独立绑定与体检；凭证中心；提醒中心；设置、帮助、检查更新（自动检查更新默认每 24 小时，关于页可调 6 / 12 / 24 / 72 小时或关闭） |
| 🧩 **桌面组件** | 今天课表、电费余额、今日待办；只读缓存渲染，点击深链直达对应页面 |

五个 Tab：**今天 · 课表 · 教务 · 生活 · 我的**，共 42 个页面。

## 界面与设计

界面基于自研 **prism** 设计层（复刻 [FlClash](https://github.com/chen08209/FlClash) 的 `prism_ui`）并遵循 **Material 3 Expressive**：

- 连续圆角：普通卡 20dp、主卡 28dp、对话框 34dp、底部 sheet 38dp
- 四级 Surface 色阶，亮色「灰页白卡」、暗色「近黑页 + tone15 卡」
- 无涟漪按压反馈，按钮带轻微形变；双档 SnapSheet 使用临界阻尼弹簧
- 统一 Prism 字阶与文字语义角色，图标补全 `contentDescription`
- 动效跟随系统「减少动效」设置，列表增删用 `animateItem`

**prism 材质升级（三档）**：

- **Prism 材质**：原生 `Modifier.shadow` 硬件阴影（Control 1dp / Hero Card 2dp / Floating 10dp，RenderNode 绘制投影；标准卡默认不投影，走 tonal 底色 + `PrismEdge` 1px 渐变高光边，仅 Hero 主卡与浮层保留落影）+ 轻量渐变 `Mesh` 氛围底（按尺寸缓存 LinearGradient + 半透明 RadialGradient，绘制仅两次 `drawRect`）+ `MaterialShapes` 有机形状，用于每屏主渐变（Today Hero、Welcome 舞台、教务学期主卡、我的账号主卡、生活服务卡、空/错误态、成绩/电费/洗浴/设备详情等）；Mesh 只叠在不透明卡面内部，阴影只落在卡片外圈
- **Dock 清透毛玻璃（Haze 仅 Dock）**：底部 Dock 恢复 Haze 2.2.0 `GlassStyle.clear` 清透玻璃——更低底色 alpha（亮 0.49 / 暗 0.44）+ 白色低 alpha tint（亮 0.05 / 暗 0.10）+ 上下缘高光（`rimHighlight` 强度亮 0.42 / 暗 0.18、宽 1dp），胶囊与 `PrismSmoothing` 连续圆角一致；选中胶囊另叠白色低 alpha 垂直高光（亮 0.18 / 暗 0.08）+ 顶部 1px 亮边；只在 compact 且 Dock 可见时注册同窗口模糊源，详情页与宽屏 Rail 不采样，无源（Preview / 测试）与设备不支持模糊时退回实色卡片底
- **其余面板静态玻璃**：SnapSheet、AlertDialog 仍保持不透明 `surface` 底 + `prismShadow(Floating)` + `PrismEdge` 高光边，不跨窗口采样、不做实时模糊，此前的全屏模糊掉帧与粉色斑块不再出现
- **Dock 长按滑动选 Tab**：在 Dock 上长按后胶囊指示器跟手在 5 个 Tab 间滑动，手指下的候选 Tab 高亮（实心图标、放大），松手切到该 Tab 并带触感；仅切换选中项，不排序、不改 Tab 顺序、不持久化
- **沉浸式标题栏与全面屏**：`PrismNavigationScaffold` 在根背景层从屏幕 `y=0`（含状态栏）绘制全宽垂直渐变（主题主色 → 透明，亮 0.12 / 暗 0.16），Tab 页头只做 `statusBarsPadding()`；详情页 `TopAppBar` 自消费状态栏 inset 并叠全宽垂直渐变；`Scaffold` 透明 + `contentWindowInsets = 0`，页面内容铺满全屏并延伸至 Dock 与系统导航栏后方（Dock 玻璃采样真实滚动内容），各滚动容器通过 `LocalPrismBottomInset` 留出 Dock/导航栏空间
- **字体与配色**：自托管 **MiSans** 可变字体统一中文字形，**MaterialKolor** 从 9 个种子以 `Expressive` 风格生成 18 套亮暗 `ColorScheme`（先评估 `Vibrant`，因浅色表面层级对比跌破 1.2 阈值退回 `Expressive`），**Lucide** 统一图标语言，**Lottie** 承载欢迎页与空态动画
- **共享元素转场**：成绩行↔成绩详情、通知行↔通知详情经 `SharedTransitionLayout` 边界动画衔接，减少动效时回退
- **四轮质感打磨与性能优化**：核心绘制缓存（`PrismEdge` / `prismInset`、`PrismMesh`、`PressNode`、`rememberPrismMorphShape` 复用 Outline / Brush / Paint / Shader / Morph）、材质一致性（SnapSheet 顶边高光、Haze 仅 Dock）、无障碍细节（heading / `stateDescription` / 触感 / 整行 `mergeDescendants` 语义），以及页面高频重组减负（长文本与统计 `remember` 缓存）
- **第五轮现代感专项**：页标题 32/38sp、分组头 18/24sp、详情顶栏 20/26sp、指标数字 36/42sp；Tab 页头顶部留白 8dp；欢迎页品牌 Hero 舞台（有机形状容器 + 128dp Lottie + tagline + 加高主按钮）与教务/我的/生活主卡 Mesh 统一；Dock 选中胶囊玻璃高光；交互与无障碍门槛不变
- **凭证中心图片 Hero**：`PrismCard` 新增 `heroImage` / `heroImageScrim` / `heroImageAlignment` 图片 Hero 能力（`ContentScale.Crop` 居中裁剪 + 主题色遮罩保对比度）；凭证中心教务 / 学习通 / 洗浴 / 电费四张平台卡改用各自平台底片 + `primaryContainer` 主题色 Hero（`heightIn(min = 196dp)`，遮罩亮 0.88 / 暗 0.91，按纯白 + 纯黑底片最坏情况校准，18 套预设合成卡面 `onPrimaryContainer` 最小 4.62:1；凭证 Hero 有意不叠 Mesh 以守住文字对比度）

设计逐条证据见 [`docs/reference/design-flclash-spec.md`](docs/reference/design-flclash-spec.md)。

## 下载安装

1. 打开 [**Releases**](https://github.com/austonyan/ZCFE-Union/releases/latest) 下载最新 `ZCFE-Union-vX.Y.Z.apk`，或直接看 [v0.3.10](https://github.com/austonyan/ZCFE-Union/releases/tag/v0.3.10)
2. 需要 **Android 8.0（API 26）及以上**，允许「安装未知应用」
3. 首次启动按引导绑定账号，四套账号均可跳过；未绑定的模块会显示可解释的空态

调试包包名为 `com.union.campus.debug`，可与正式版共存。构建产物与签名密钥不入库。

## 架构

```mermaid
flowchart TB
    subgraph UI["界面层"]
        SC["Compose · 5 Tab / 42 页面"]
        WG["Glance · 桌面速览组件"]
    end

    subgraph BIZ["业务层"]
        VM["ViewModel · 页面状态"]
        RP["Repository · 缓存优先 + 会话状态"]
        WK["WorkManager · 上课 / 作业 / 低电费"]
    end

    subgraph NET["接入层"]
        JW["教务 · CAS 登录 + H5"]
        XXT["学习通 · AES-128-CBC"]
        SH["洗浴 · DES/CBC"]
        EL["电费 · 命令通道"]
    end

    DS[("DataStore · JSON 缓存<br/>AndroidKeyStore · 凭证")]

    SC --> VM --> RP
    WG --> RP
    WK --> RP
    RP --> JW & XXT & SH & EL
    RP <--> DS
```

```text
app/src/main/java/com/union/campus/
├── app/          单 Activity、42 路由导航、启动与恢复
├── ui/           页面、prism 设计层、主题、锁屏
├── domain/       用例与纯模型（GPA、课表、洗浴账本、作业…）
├── data/
│   ├── remote/   教务 / 学习通 / 洗浴 / 电费 / 更新 五套协议客户端
│   ├── repo/     缓存优先仓库、刷新策略与会话状态
│   └── store/    DataStore 设置、JSON 实体缓存、Keystore 凭证
├── widget/       Glance 桌面速览小组件与刷新 Worker
├── work/         上课提醒、学习通作业同步、低余额检查
└── di/           ServiceLocator 轻量依赖注入
```

## 技术栈

| 层 | 选型 |
| --- | --- |
| 语言 / UI | Kotlin 2.4、Jetpack Compose（BOM 2026.09）、Material 3 `1.5.0` Expressive |
| 构建 | AGP 9.5.3（内置 Kotlin）、Gradle 9.9.3、JDK 17 |
| 视觉 / 动效 | 原生 RenderNode 阴影 + 轻量渐变 Mesh、Haze 2.2.0（清透毛玻璃，仅底部 Dock）、MaterialKolor 6.1.0（配色）、Lucide 2.2.1（图标）、Lottie 6.7.1（JSON 动画）、MiSans 可变字体 |
| 设备 | `minSdk 26` / `targetSdk 37` / `compileSdk 37`，竖屏 |
| 架构 | 单 Activity + 类型安全路由枚举、ServiceLocator、Repository |
| 网络 | OkHttp 5.5.1（五个客户端共享连接池）、kotlinx.serialization |
| 存储 | DataStore、JSON 实体缓存、AndroidKeyStore 加密凭证 |
| 后台 | WorkManager 2.12、Glance 1.2（桌面组件） |
| 性能 | Baseline Profile（`:baselineprofile` 宏基准模块 + profileinstaller 1.4.1） |
| 工程 | GitHub Actions、lint `warningsAsErrors`、R8 代码裁剪与资源压缩 |

## 本地构建

环境：**JDK 17**、Android SDK（`compileSdk 37`），并在 `local.properties` 里配置 `sdk.dir`。

```bash
git clone https://github.com/austonyan/ZCFE-Union.git
cd ZCFE-Union

./gradlew.bat :app:assembleDebug        # 调试包，可与正式版共存
./gradlew.bat :app:assembleRelease      # 签名 release 包
./gradlew.bat :app:testDebugUnitTest    # 单元测试（674 项）
./gradlew.bat :app:lintDebug            # 静态检查（warning 即 error）
```

macOS / Linux 把 `gradlew.bat` 换成 `./gradlew`。

需要额外配置的本地常量（**均不入库**）：

- **教务 H5 加密常量**：`local.properties` 的 `jw.h5EncryptKey`，或环境变量 `JW_H5_ENCRYPT_KEY`。缺失时课表 / 成绩 / 考试会显示「当前构建没有配置教务 H5 加密常量」，而不是空数据
- **Release 签名**：`app/union-release.keystore`（仅本地保留）、`union.storePassword` / `union.keyPassword`，或环境变量 `UNION_STORE_PASSWORD` / `UNION_KEY_PASSWORD`；alias 为 `union`

## 质量与工程化

- **674 项单元测试**，含加密算法基准对照、页面解析 fixture、完整学习通链路 mock（真实 OkHttp）、配色对比度校验、自动检查更新策略
- **28 个设备端测试文件**，覆盖布局验收、通知到达、可访问性语义
- **CI**：每次 push / PR 到 `master` 并行跑 `assembleDebug + testDebugUnitTest` 与 `lintDebug`；lint 告警已清零并设为 error
- **Release 流水线**：推送 `v*` tag 后先 verify（单测 + lint + 发版说明校验），再签名打包并发布 GitHub Release
- **Baseline Profile**：把启动热点编译进 APK 并安装到设备 ART，冷启动更快

最新一版 **v0.3.10** 带来桌面速览小组件、Baseline Profile、lint 告警清零与 CI 构建环境复用。完整历史见 [`CHANGELOG.md`](CHANGELOG.md)。

## 文档地图

| 文档 | 内容 |
| --- | --- |
| [`CHANGELOG.md`](CHANGELOG.md) | 每个版本的变更与校验记录 |
| [`EVIDENCE.md`](EVIDENCE.md) | 学习通作业提醒的需求 → 代码 → 测试 → 发布证据 |
| [`docs/record/record-baseline-profile-2026-12-05.md`](docs/record/record-baseline-profile-2026-12-05.md) | Baseline Profile 的接入与实测 |
| [`docs/record/record-glance-widget-2026-12-05.md`](docs/record/record-glance-widget-2026-12-05.md) | Glance 桌面速览小组件设计 |
| [`docs/record/record-lint-zero-2026-12-05.md`](docs/record/record-lint-zero-2026-12-05.md) | lint 告警清零与门槛收紧 |
| [`docs/record/record-study-homework-v0.2.51-2026-11-27.md`](docs/record/record-study-homework-v0.2.51-2026-11-27.md) | 学习通协议、加密与提醒策略 |
| [`docs/reference/design-flclash-spec.md`](docs/reference/design-flclash-spec.md) | prism 设计规范逐条证据 |
| [`docs/audit/audit-ux-heuristic-2026-11-28.md`](docs/audit/audit-ux-heuristic-2026-11-28.md) | 可用性走查与改进项 |

## 隐私与边界

- 四套账号**独立绑定、全部可跳过**；凭证经 AndroidKeyStore 加密，不离开设备
- `allowBackup=false`，课表 / 成绩 / 学籍等明文缓存不进入系统或云端备份
- 读接口缓存优先并显示更新时间；写操作（开关设备、绑定房间、评教、选课）全部二次确认、不自动重试
- 支付只做跳转与链接指引，不托管支付密码
- 电费学号固定为本人，不提供任意学号查询
- 无假数据：上游不可达或未绑定时显示可解释的空态与引导
- 支持自动锁定与生物识别解锁，冷启动保持锁定状态

## 参与贡献

欢迎提 Issue 或 PR。提交前请先跑：

```bash
./gradlew.bat :app:testDebugUnitTest :app:lintDebug
```

- 新增或修改协议解析时，请补一个 fixture / 单测
- UI 改动请说明是否符合 prism 设计约定；动效需兼容「减少动效」
- 发版流程见 [`.claude/skills/release/SKILL.md`](.claude/skills/release/SKILL.md)，需同步更新 `CHANGELOG.md` 与 `RELEASE_NOTES.md`

## 免责声明

本项目是**非官方**的校园生活客户端，与郑州财经学院及任何第三方平台无隶属关系。所有数据来自学校与平台公开接口，仅供个人学习与日常生活使用；请勿用于商业用途、大规模抓取或传播他人账号信息。上游接口可能随时变更，使用风险由使用者自行承担。

## 致谢

- [FlClash](https://github.com/chen08209/FlClash) 的 `prism_ui` 设计系统，是本项目视觉语言的参考
- [xxt-assistant](https://github.com/led629263224-cmyk/xxt-assistant) 提供的学习通协议结论
- [awesome-readme](https://github.com/matiassingers/awesome-readme) 的 README 结构与表达参考
- AndroidX、Kotlin、Material 3 以及所有开源依赖的作者

---

<div align="center">

如果这个项目对你有帮助，点个 ⭐️ 支持一下。

</div>
