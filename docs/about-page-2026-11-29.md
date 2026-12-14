---
title: 关于页改造与开源许可接入（2026-11-29）
date: 2026-11-29
status: 已完成
tags:
  - 实施记录
---

# 关于页改造与开源许可接入（2026-11-29）

## 1. 目标

把「关于」从静态信息页升级成能自解释的页面：

1. 顶部品牌卡直接给出当前版本，并支持**检查更新**（只读 GitHub Releases，不自动下载）。
2. 补齐**链接组**：发布与更新日志、问题反馈、项目主页。
3. 接入 **AboutLibraries**，把全部第三方依赖与许可证渲染成独立的「开源许可」页，替代手写 license 清单。

## 2. 依赖选择

使用 `com.mikepenz:aboutlibraries-compose-m3:14.2.1`（Maven Central，2026-05-24 发布），而不是最新的 15.3.0：

| 版本 | 编译基线 | 与本工程的关系 |
| --- | --- | --- |
| 15.x | Compose 1.11+ / **Kotlin 2.4** / Compile 37 | Kotlin 2.4 元数据，Kotlin 2.3.0 编译器读不了 |
| 14.2.1 | Compose 1.10.x / Kotlin 2.3.20 / AGP 9 | 同一 Kotlin 2.3 语言线，元数据兼容 |

工程当前 Kotlin 2.3.0（AGP 9.3.2 内置）、Compose BOM 2026.09.00（Compose 1.12.1），向上兼容 1.10 编译的库。等 Kotlin 升到 2.4 后再平移到 15.x 即可。

许可证元数据在构建期由 `com.mikepenz.aboutlibraries.plugin.android` 生成到 `res/raw/aboutlibraries.json`，运行时零解析开销。许可证全文由插件在构建期补齐（`offlineMode` 默认关闭时写入）；**不要开启 `offlineMode`**——实测开启后生成的 JSON 里 `licenses.*.content` 为空，「开源许可」页只剩名称与链接。

## 3. 改动

- `gradle/libs.versions.toml`、根/模块 `build.gradle.kts`：插件与依赖接入。
- `data/remote/update/UpdateChecker.kt`：拉取 `releases/latest`（OkHttp，8s 超时），`tag_name` 规范化后逐段比较 `versionName`；网络/解析失败抛异常由 UI 提示。
- `ui/screens/me/AboutScreen.kt`：品牌卡 + 检查更新按钮；链接组（Releases / Issues / 仓库）；应用信息；开源许可入口；数据来源与免责声明保留。
- `ui/screens/me/LicensesScreen.kt`：读取生成的 `aboutlibraries.json`，用 `LibrariesContainer` 渲染库列表与详情。
- `navigation/Routes.kt`、`app/UnionApp.kt`：新增 `licenses` 路由与入口。
- `test/.../UpdateVersionTest.kt`：版本规范化与逐段比较的单元测试。

## 4. 交互约定

- **检查更新**：点击后按钮进入 loading（`PrismButton` 自身语义），成功且无新版本 → 轻提示「已是最新版本 · vX」；有新版本 → 对话框显示版本号与发布说明前 320 字，确认后跳转 GitHub Release 页；失败 → 轻提示「检查更新失败，请检查网络后重试」。不做后台轮询、不做静默下载。
- **开源许可**：列表点击条目可查看许可证全文与项目主页，交互沿用 AboutLibraries M3 默认实现。
- 调试包 `versionName` 形如 `0.2.56-debug`，比较前会去掉构建后缀，不会把 debug 误判为新版本。

## 5. 校验

- `./gradlew.bat :app:compileDebugKotlin` — 通过
- `./gradlew.bat :app:testDebugUnitTest` — 143 项通过，0 失败；新增 `UpdateVersionTest` 3 项（tag/构建后缀规范化、逐段比较）
- `./gradlew.bat :app:assembleDebug` — 通过；APK 内 `res/raw/aboutlibraries.json` 收集 140 个依赖、2 种许可证（Apache-2.0 / BSD-3-Clause）且带完整许可证正文
- `./gradlew.bat :app:lintDebug` — 0 error；20 warning + 2 hint，均为既有项，本次改动未新增
- 设备端视觉/点按走查未做（当前未连接设备）。

## 6. 未做项

- 自动下载/应用内安装（需要存储权限与 FileProvider，另开需求）。
- 许可列表搜索与分组（v14 的 `LibrariesContainer` 不提供，15.x 的 variant/search 能力随 Kotlin 升级一起评估）。
