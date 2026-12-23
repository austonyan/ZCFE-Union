---
title: ZCFE-Union 0.7.4 · E4 Release 流程与 CI 稳定性走查
date: 2026-12-20
status: 已完成
tags:
  - 审计
version: "0.7.4"
---

# ZCFE-Union 0.7.4 · E4 Release 流程与 CI 稳定性走查

> **性质：只读走查报告（不改源码、不构建、不 commit）。**
> 审计基线：`master` HEAD `797fb8a`（2026-12-20）。路径均相对仓库根目录，行号以当前工作区文件为准。
> 范围：`.github/workflows/**`、`.github/actions/setup-android/action.yml`、`app/build.gradle.kts`、`gradle.properties`、`gradle/wrapper/gradle-wrapper.properties`、`app/lint.xml`、`app/proguard-rules.pro`、`baselineprofile/build.gradle.kts`、`RELEASE_NOTES.md`、`CHANGELOG.md`、`.claude/skills/release/SKILL.md`、`README.md`、`tools/check-contrast.py` 与单测/设备测试抽样。

## 1. 计数总览

| 级别 | 含义 | 条目数 |
| --- | --- | --- |
| P1 | 会阻断本次 0.7.4 发版，或会产出核心功能损坏的正式包 | 2 |
| P2 | 有现实触发路径的发版/安全/稳定性风险，建议本轮或发版前处理 | 13 |
| S | 优化项 / 文档漂移 / 供应链加固 | 8 |
| **合计** | | **23** |

**结论先行：**

1. **当前仓库仍是 0.7.3**（`app/build.gradle.kts:34-35`、`RELEASE_NOTES.md:1`、`CHANGELOG.md:7`）。此时直接打 `v0.7.4` tag 会被 Release 流水线的说明校验 / tag-versionName 守卫拦下，必须先完成发版提交（三处文件，与历史 `aaf92f5` 一致）。
2. **Release 流水线不会校验 `JW_H5_ENCRYPT_KEY` 是否非空**：缺失时 `app/build.gradle.kts:38-43` 会静默编译进空串，正式包教务 H5 加密相关功能（课表 / 成绩 / 考试）不可用；而发版技能的前置 Secrets 清单（`.claude/skills/release/SKILL.md:55`）也没有列出该 Secret，存在按文档配置却漏配的现实路径。
3. **正常 tag 路径的主链路（三道门槛 → 人工审批环境 → 签名构建 → 验签 → 发布）结构完整**；主要风险集中在手动 dispatch 兜底路径绕过守卫、门禁覆盖缺口（对比度 / androidTest 编译 / 真实网络单测）、失败可观测性与权限最小化。

---

## 2. 逐条发现

### 2.1 P1（会阻断发版 / 会产出损坏正式包）

| 编号 | 领域 | 位置 | 现象 | 级别 | 可修 | 建议 |
| --- | --- | --- | --- | --- | --- | --- |
| E4-01 | 版本与发版说明 | `app/build.gradle.kts:34-35`；`RELEASE_NOTES.md:1`；`CHANGELOG.md:7` | 版本仍为 `versionCode = 95` / `versionName = "0.7.3"`，`RELEASE_NOTES.md` 顶部标记仍为 `<!-- release: v0.7.3 -->`，`CHANGELOG.md` 最新段落仍为 `## v0.7.3`。若现在打 `v0.7.4` tag：`verify-notes` 的 `grep -qF v0.7.4`（`.github/workflows/release.yml:49,52`）会直接失败；即使绕过说明校验，`Guard tag matches version`（`release.yml:148-154`）也会因 `versionName=0.7.3` 失败，发版被阻断。 | P1 | 否（本轮只读；属发版提交内容） | 发版提交一次性完成三处：`versionCode 95→96`、`versionName "0.7.3"→"0.7.4"`、重写 `RELEASE_NOTES.md`（顶部标记 `v0.7.4`）、`CHANGELOG.md` 顶部新增 `## v0.7.4`。历史参考 `aaf92f5` 仅改这三处文件。 |
| E4-02 | 签名/构建常量 | `.github/workflows/release.yml:121-126`；`app/build.gradle.kts:38-43`；`README.md:163`；`.claude/skills/release/SKILL.md:52-55` | `release` job 把 `secrets.JW_H5_ENCRYPT_KEY` 传入环境变量（`release.yml:125`），但没有任何空值校验；`app/build.gradle.kts:38` 在缺失时回退空串 `?: ""` 并写入 `BuildConfig.JW_H5_ENCRYPT_KEY`（`:39-43`）。README 说明缺失时课表 / 成绩 / 考试显示「当前构建没有配置教务 H5 加密常量」（`README.md:163`），即正式包核心功能失效，但流水线仍会成功发版。同时发版技能「前置条件」只列了 4 个 `UNION_*` Secret（`SKILL.md:55`），漏掉 `JW_H5_ENCRYPT_KEY`。 | P1 | 否（需另开 workflow 改动；本轮只读） | ① 在 `release.yml` 的 `Decode signing keystore` 或独立 preflight 步骤显式断言 `JW_H5_ENCRYPT_KEY` 非空并失败（与 keystore 校验同级）；② 在 `SKILL.md` §4 补列该 Secret；③ 产物校验时用 `aapt`/反编译或真机确认教务功能可用。 |

### 2.2 P2（风险项）

| 编号 | 领域 | 位置 | 现象 | 级别 | 可修 | 建议 |
| --- | --- | --- | --- | --- | --- | --- |
| E4-03 | Release 触发/守卫 | `.github/workflows/release.yml:148-154,160,17-19` | `Guard tag matches version` 仅 `if: startsWith(github.ref, 'refs/tags/v')` 执行；`workflow_dispatch` 时 `github.ref` 是分支（通常 `refs/heads/master`），守卫被跳过。随后 `Create GitHub Release` 用 APK 的 `versionName` 拼出 `TAG="v…"`（`:160`），而不是使用 dispatch 输入 tag；若输入 tag 与 `versionName` 不一致，会发布到另一个 tag（甚至由 `gh release create` 在默认分支新建 tag）。另外 `concurrency.group` 为 `release-${{ github.ref }}`（`:17-19`），dispatch（`refs/heads/master`）与 tag push（`refs/tags/v0.7.4`）是不同组，可能并发操作同一版本的 Release。 | P2 | 否 | 守卫去掉 `if` 或改为对 push/dispatch 都校验「解析出的发布 tag == 输入 tag == versionName」；`gh release create` 用显式校验后的 tag 并加 `--target "$GITHUB_SHA"`；concurrency 改为固定组 `release` 或按目标 tag 分组。 |
| E4-04 | 安全（脚本注入） | `.github/workflows/release.yml:13-15,40-44` | `workflow_dispatch.inputs.tag` 未做格式白名单，且直接以 `TAG="${{ github.event.inputs.tag }}"` 插入 shell 脚本（`:43`）；同文件 `:49,52` 再拼接进 `grep`。有仓库写权限者可构造输入在 runner 上执行任意命令（runner 同时持有 `contents: write` token 与后续 release 环境的 secrets）。 | P2 | 否 | 用 `env: TAG_INPUT: ${{ github.event.inputs.tag }}` 传值并在 shell 内用正则 `^v[0-9]+\.[0-9]+\.[0-9]+$` 校验，禁止直接表达式插值。 |
| E4-05 | 权限最小化 | `.github/workflows/release.yml:21-23,27-95`；`.github/workflows/canary.yml:22-24`；`.github/workflows/baseline-profile.yml:26-28` | `release.yml` 在 workflow 顶层声明 `permissions: contents: write`，导致不需要写权限的 `verify-notes` / `unit-test` / `lint` 也拿到可写 token（注释却写「只给建 Release 所需的最小权限」）。`canary.yml`、`baseline-profile.yml` 同样整文件写权限；`baseline-profile.yml:39-41` 还使用可绕过分支保护的个人 PAT。 | P2 | 否 | 顶层改 `permissions: contents: read`，仅在 `release` job 单独声明 `contents: write`；canary 仅在发布 job 声明写权限；baseline 评估改用 GitHub App / 环境审批替代管理员 PAT。 |
| E4-06 | CI 门禁绕过 | `.github/workflows/ci.yml:26-28,56-57` | `build` 与 `lint` 两个 job 在 push 到 master 且提交信息以 `chore(release)` 开头时被整体跳过，理由写「由 Release 流水线兜底」。但只有随后推送 tag（或手动 dispatch）时 Release 流水线才会跑单测 + lint；如果只推了 `chore(release): vX.Y.Z` 提交而忘推 tag，该提交在 master 上完全没有 CI 结果。且任何提交只要前缀写成 `chore(release)` 都能跳过 CI。 | P2 | 否 | 保留 tag 流水线的重复验证即可，但不要在 master push 上跳过 CI；或至少用 `github.event.head_commit.message` 精确匹配 `chore(release): vX.Y.Z` 且仅在 tag 已存在时跳过，并保留 `workflow_dispatch` 手动触发。 |
| E4-07 | 门禁覆盖缺口 | `.github/workflows/release.yml:58-90`；`.github/workflows/ci.yml:24-82`；`tools/check-contrast.py:1-32` | 项目约定本地四门禁为 `assembleDebug` / `testDebugUnitTest` / `lintDebug` / `compileDebugAndroidTestKotlin` 加 `python3 tools/check-contrast.py`（见 `RELEASE_NOTES.md:22`、`README.md:153-156`）。实际 CI 只跑 `assembleDebug + testDebugUnitTest` 与 `lintDebug`；Release 只跑 `testDebugUnitTest` 与 `lintDebug`；对比度脚本与 `compileDebugAndroidTestKotlin` 均未接入任何 workflow，`androidTest` 代码（33 个文件）在 CI 中既不编译也不运行，只靠本地人工执行。 | P2 | 否 | 在 CI 增加 `python3 tools/check-contrast.py` 步骤（秒级）和 `:app:compileDebugAndroidTestKotlin`；Release 的 `lint` job 或独立 `verify` job 同步接入，确保发版门槛与本地门禁一致。 |
| E4-08 | 单测稳定性（真实网络） | `app/src/test/java/com/union/campus/ShowerSmokeTest.kt:13-49` | 单元测试 `getOrgsWithEmptyToken_mapsToAuthExpired` 与 `electricGateway_responds` 直接实例化真实客户端访问 `lz.hydream.cn` / `xqh5.17wanxiao.com` 外网；注释自述为「真实网络冒烟测试」。两个用例只捕获 `AppError`，其他异常会失败；外网慢/超时会拉长 `unit-test` job（超时 30 分钟）并引入随机失败，属于 CI flaky 源。 | P2 | 否 | 将真实网络冒烟从 `testDebugUnitTest` 移出（单独手动 workflow / 本地脚本），或用 `@Ignore` + 手动任务；CI 单测只保留 mock/本地 `ServerSocket`（如 `XxtFlowTest.kt:29-33` 的本地服务）路径。 |
| E4-09 | 失败可观测性 | `.github/workflows/release.yml:58-90` 对比 `.github/workflows/ci.yml:42-51,72-82` | CI 的 `build` / `lint` 失败时会用 `actions/upload-artifact` 上传测试报告与 lint 报告（`if: failure()`）；Release 流水线的 `unit-test` 与 `lint` job 没有对应上传步骤，发版门槛失败时只能翻原始日志。 | P2 | 否 | 给 Release 的 `unit-test` / `lint` 补上与 `ci.yml` 相同的 `if: failure()` artifact 上传，或在 composite action 中复用。 |
| E4-10 | 发布产物归档 | `.github/workflows/release.yml:120-154,156-197`；`app/build.gradle.kts:65-67`；`app/proguard-rules.pro:12-16` | Release 构建成功后只把 APK 挂到 GitHub Release，没有 `actions/upload-artifact` 备份 APK，也没有归档 `app/build/outputs/mapping/release/mapping.txt` 等 R8 产物；若 `gh release create/upload` 失败或 Release 被误删，需重新审批+重建。当前 `proguard-rules.pro:12` 设了 `-dontobfuscate`（类名保留，降低了反混淆的紧迫性），但 R8 内联/裁剪后的行号映射仍需 mapping 才能精确定位堆栈。 | P2 | 否 | 在 `Assemble release APK` 后增加 `upload-artifact`（APK + mapping.txt + outputs 元数据，短保留期），失败时可用同一 run 产物；Release 资产可额外附 SHA-256 校验文件。 |
| E4-11 | 验签与签名预检 | `.github/workflows/release.yml:109-126,142-145`；`app/build.gradle.kts:46-53` | `apksigner verify --print-certs` 只验证 APK 签名可被校验并打印证书，没有断言证书 CN / SHA-256 指纹等于既有发布证书；如果环境里误配了另一把 keystore，验签仍会通过并发布。签名 keystore 缺失时有显式检查（`release.yml:114-116`），但 `UNION_STORE_PASSWORD` / `UNION_KEY_PASSWORD` 为空时没有 preflight，只能等 `assembleRelease` 阶段由 AGP 报错（且报错信息不指向具体 Secret）；`keyAlias` 缺失回退 `"union"`（`build.gradle.kts:50`）是有意兜底。 | P2 | 否 | 验签步骤增加指纹比对（`apksigner verify --print-certs` 输出 `SHA-256 digest` / `Signer #1 certificate DN` 与固定期望值 `CN=Zhengcai Union` 比较，不符即 fail）；`Decode signing keystore` 同步断言 store/key password 非空，把失败提前到构建前。 |
| E4-12 | 发布溯源 | `.github/workflows/release.yml:93-104` | `release` job 按 tag/dispatch 输入 checkout，不校验该提交是否位于 `master` 历史、是否等于 `origin/master` HEAD，也不校验 `versionCode` 相对上一版递增。任意分支提交打上 `v*` tag 都可进入发布流水线；若忘改 `versionCode` 会产出无法覆盖安装升级的正式包（versionCode 未递增），流水线不会发现。 | P2 | 否 | 在 `verify-notes` 增加 `git merge-base --is-ancestor "$GITHUB_SHA" origin/master` 或断言 tag 指向 `master`；增加上一版 Release `versionCode` 对比（可通过 GitHub API 读取上一版 APK 或维护简单校验）。发版检查清单也保留人工核对。 |
| E4-13 | 发版说明校验 | `.github/workflows/release.yml:37-55,163-176`；`RELEASE_NOTES.md:1`；`CHANGELOG.md:4-7` | `verify-notes` 只用 `grep -qF "$TAG"` 在整份文件中找子串：不要求 `RELEASE_NOTES.md` 顶部标记正是本次 tag（`<!-- release: vX.Y.Z -->`），也不要求 `CHANGELOG.md` 存在行首 `## vX.Y.Z` 标题；正文里任何旧段落提到该 tag 都会误通过。发布正文阶段只要 `RELEASE_NOTES.md` 存在就直接取用（`release.yml:165-167`），不会核对顶部标记是否等于当前 tag，存在把旧版正文发到新版 Release 的路径。 | P2 | 否 | 校验改为锚定正则：`grep -qE "^<!-- release: ${TAG} -->$" RELEASE_NOTES.md`、`grep -qE "^## ${TAG}( |$)" CHANGELOG.md`；发布正文前同样校验顶部标记匹配，不匹配时回退 CHANGELOG 对应段或失败。 |
| E4-14 | Baseline Profile 流水线 | `.github/workflows/baseline-profile.yml:10-13,39-41,67-81`；`.github/workflows/ci.yml:6-9`；`app/build.gradle.kts:183-190` | `baseline-profile.yml` 注释称「commit 回 master 后 ci.yml 会自动跑一轮 assembleDebug/单测/lint 兜底校验」，但 `ci.yml:8-9` 的 `paths-ignore` 明确忽略 `app/src/release/generated/baselineProfiles/**`，因此仅改 profile 的提交实际不会触发 CI，注释与行为矛盾。该 workflow 用个人 PAT 直推 master 绕过 PR/审批，产物随后被 `assembleRelease` 自动打包进正式 APK（`app/build.gradle.kts:183-190`），没有独立校验 profile 是否合法或是否对应近期代码。 | P2 | 否 | 统一说法与行为：要么把 profile 回写改为 PR（走 CI），要么保留直推但补一个仅在 profile 变更时跑的校验 job（至少 `:app:assembleRelease` 或配置解析）；明确 PAT 过期/权限变更的失败处理。 |
| E4-15 | Gradle 资源与稳定性 | `gradle.properties:2,12,17`；`.github/workflows/release.yml:61,78,97` | `org.gradle.jvmargs=-Xmx4096m` 同时 `org.gradle.parallel=true`，未限制 Kotlin daemon 内存；`assembleRelease` 要跑 R8 压缩 + 资源压缩 + baseline profile 合并，release job 超时 40 分钟，单测/lint 各 30 分钟。GitHub 托管 runner 内存/CPU 波动时存在 OOM 或接近超时的风险；同时 `gradle.properties` 不在 `setup-android` 缓存 key 的 `cache-dependency-path` 中（`.github/actions/setup-android/action.yml:14-17`）。 | P2 | 否 | 视 runner 规格设置 `kotlin.daemon.jvmargs=-Xmx2g`（或统一 3g）并考虑 `org.gradle.workers.max`；为 release 构建保留足够超时但监控耗时；缓存 key 增补 `gradle.properties` 或按需拆分。 |

### 2.3 S（优化项）

| 编号 | 领域 | 位置 | 现象 | 级别 | 可修 | 建议 |
| --- | --- | --- | --- | --- | --- | --- |
| E4-16 | 单测时间依赖 | `app/src/test/java/com/union/campus/ShowerReservationTest.kt:36-38,59,73`；`app/src/test/java/com/union/campus/ShowerDeviceParseTest.kt:61`；`app/src/test/java/com/union/campus/ElectricCurrentRoomTest.kt:202,229,258,276` | 多个单测用 `System.currentTimeMillis()` 取「当前」构造预约/缓存夹具，并在断言里再次读取当前时间（如 `expiresAt > System.currentTimeMillis()`）。跨秒/跨分钟边界或 CI 负载抖动时存在低概率失败；`ElectricCurrentRoomTest` 部分用例使用 `Clock.system(...)` 而非固定 Clock。 | S | 否 | 统一注入固定 `Clock` / `now`（多数仓库已支持），避免断言两侧各取一次系统时间。 |
| E4-17 | 测试数量/覆盖率门槛 | `app/build.gradle.kts:171-177`；`scripts/verify.sh:14-22`；`.github/workflows/release.yml:71-72` | 发版说明反复声明「单元测试 677/700 项、90 套件」，但 CI/Release 只跑 `:app:testDebugUnitTest`，不校验实际执行测试数（当前工作区 grep 统计 `@Test` 为 700 项 / 96 个测试文件），也没有覆盖率或失败/跳过数汇总门槛；测试被误删或过滤掉时门禁仍会通过。 | S | 否 | 在 CI 增加解析 `app/build/test-results/testDebugUnitTest/*.xml` 的小脚本（可复用 `scripts/verify.sh:14-22` 的 Python），断言 failures/errors/skipped 为 0 且测试数不低于基线。 |
| E4-18 | 供应链加固 | `.github/actions/setup-android/action.yml:9,20`；`.github/workflows/*.yml` 中 `actions/checkout@v7`、`actions/upload-artifact@v7`、`reactivecircus/android-emulator-runner@v2`；`gradle/wrapper/gradle-wrapper.properties:3-5` | 所有 action 只按主版本 tag 引用，未 pin 到 commit SHA；Gradle wrapper 没有配置 `distributionSha256Sum`（`:3-5` 只有 `validateDistributionUrl=true`）；依赖只靠 `libs.versions.toml` 版本号，无 Gradle dependency verification / lock。供应链被上游 tag 重写或镜像污染的防护较弱。 | S | 否 | 关键 workflow（release / baseline / canary）的第三方 action pin SHA（可用 Dependabot 更新）；在 `gradle-wrapper.properties` 补 `distributionSha256Sum`；评估启用 `verification-metadata.xml`。 |
| E4-19 | Lint 基线脆弱性 | `app/build.gradle.kts:108-113`；`app/lint.xml:11-17` | `warningsAsErrors = true` 使任何新告警（包括升级 AGP/依赖后新增的检查项）都成为 error，当前只 ignore 了 `NewerVersionAvailable` / `GradleDependency` / `AndroidGradlePluginVersion`。0 告警是好基线，但依赖/工具链升级时容易一次性大面积变红，需要同步维护 `lint.xml`。 | S | 否 | 保持 0 告警基线；在升级 AGP/依赖的 PR 中同步跑 `lintDebug` 并补豁免/修复；可将 `lint.xml` 的豁免项在注释里注明原因（当前已有注释）。 |
| E4-20 | Baseline Profile 产物 | `app/src/release/generated/baselineProfiles/baseline-prof.txt` 与 `startup-prof.txt`（各 19,957 行 / 1,996,082 B，md5 均为 `32e590eee6163202c21a072a77ca1ae6`）；`app/build.gradle.kts:183-190` | 两个 profile 文件内容完全相同且各约 2 MB 纯文本，最近一次提交在 2026-12-16（`a793eab` 之前），此后 0.7.4 的多轮 UI 改动未重新采集；release 构建自动打包该产物，但 CI 不校验其是否仍匹配当前代码，可能带来 APK 体积与启动优化收益漂移。 | S | 否 | 发版前评估是否需要重新跑 `baseline-profile.yml`；确认 `startup-prof.txt` 与 `baseline-prof.txt` 相同是否符合插件预期；在 Release 检查中记录 APK 体积与 profile 是否进入 APK。 |
| E4-21 | Canary 流水线 | `.github/workflows/canary.yml:9-15,22-24,53-56,75-103`；`app/src/main/java/com/union/campus/data/remote/update/UpdateChecker.kt:31-32` | Canary 仅 `workflow_dispatch`，用 `canary-<时间戳>-<短sha>` tag（`:54`）和 `--prerelease`（`:102`）发布 debug 包；`UpdateChecker` 读取 GitHub `/releases/latest`（`UpdateChecker.kt:31-32`），GitHub 的 latest 接口排除 prerelease，因此**不会与正式版更新通道冲突**，tag 也不匹配 `v*` 不会触发 release.yml。风险仅在于 canary 无单测/lint 门禁、无 environment 审批却拥有 `contents: write`（`:23-24`），以及 `GH_TOKEN` 写权限。 | S | 否 | 保持 prerelease 隔离；若担心权限，可给 canary 加 environment 审批或限制为仅管理员可触发；可考虑在 canary 前跑一次 `:app:lintDebug` 或至少不授予无关权限。 |
| E4-22 | 发版正文内容 | `RELEASE_NOTES.md:24-26`；`.github/workflows/release.yml:163-186`；`app/src/main/java/com/union/campus/data/remote/update/UpdateChecker.kt:92-99` | Release 正文直接取 `RELEASE_NOTES.md`（仅剥离 HTML 注释），当前文件末尾包含内部性质说明「### 本轮未覆盖」（未连接真机、本地缺 release keystore 等，`RELEASE_NOTES.md:24-26`），会原样进入 GitHub Release 正文和 App 内更新弹窗，面向用户暴露内部流程信息。 | S | 否 | 发版时把「本轮未覆盖 / 本地缺 keystore」移出 `RELEASE_NOTES.md`（或改写为面向用户的「已知限制」），或让 workflow 按标题裁剪内部小节。 |
| E4-23 | 文档 / 技能漂移 | `.claude/skills/release/SKILL.md:35,44,49,55,63`；`README.md:155,168-169,174` | 发版技能仍写「`verify` job」单个（实际是 `verify-notes` + `unit-test` + `lint` 三个 job，`release.yml:27,58,75`），写「单测基线 171 项」（当前 700 项 / 96 文件），前置 Secrets 漏 `JW_H5_ENCRYPT_KEY`（见 E4-02）；README 写「674 项单元测试」「28 个设备端测试文件」（实际 33 个 androidTest 文件）、「最新一版 v0.3.10」（实际 0.7.3）。 | S | 否 | 随 0.7.4 发版提交顺带更新 `SKILL.md` 与 `README.md` 的流程/基线/版本描述，避免后续操作者按过期文档配置。 |

---

## 3. 发版前检查清单（0.7.4）

> 以下为可在本地/GitHub 逐项勾选的步骤；每项均对应上文证据或既有发版约定。

### 3.1 A. 门禁 4 项

- [ ] `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:compileDebugAndroidTestKotlin --stacktrace --console=plain` 全部通过（本地四门禁；当前 CI 缺 `compileDebugAndroidTestKotlin`，见 E4-07）
- [ ] 单测结果 0 failure / 0 error / 0 skipped，且测试数不低于当前基线（工作区统计 700 项 `@Test` / 96 文件；参考 E4-17）
- [ ] `lintDebug` 输出 `No issues found.`（`warningsAsErrors = true`，`app/build.gradle.kts:108-113`）
- [ ] 推 `master` 后 CI `CI / build` 与 `CI / lintDebug` 均为绿（注意 `chore(release)` 提交会跳过 CI，见 E4-06；建议先推普通改动让 CI 跑绿，再推发版提交）

### 3.2 B. 对比度

- [ ] `python3 tools/check-contrast.py` 返回 0（PASS；当前未接入 CI/Release，见 E4-07）
- [ ] 单测中 `ThemePresetContrastTest` 与 `CredentialHeroContrastTest` 通过（各 18 套预设）

### 3.3 C. 版本 bump（三处，缺一不可）

- [ ] `app/build.gradle.kts:34`：`versionCode` 95 → **96**（单调递增）
- [ ] `app/build.gradle.kts:35`：`versionName` `"0.7.3"` → `"0.7.4"`
- [ ] 确认本次发版 diff 仅包含 `app/build.gradle.kts`、`RELEASE_NOTES.md`、`CHANGELOG.md`（参考历史提交 `aaf92f5`）

### 3.4 D. 发版说明更新

- [ ] `RELEASE_NOTES.md:1` 顶部标记改为 `<!-- release: v0.7.4 -->`
- [ ] `RELEASE_NOTES.md` 按模板重写正文（`新增` / `修复` / `体验 / 工程` / `校验`），并决定是否保留「本轮未覆盖」内部段落（见 E4-22）
- [ ] `CHANGELOG.md` 在标题说明之后、`## v0.7.3` 之前新增 `## v0.7.4` 段落
- [ ] 本地预演流水线校验：`grep -qF v0.7.4 RELEASE_NOTES.md && grep -qF v0.7.4 CHANGELOG.md`（建议同时人工确认是顶部标记 / 行首标题，见 E4-13）
- [ ] 核对 `RELEASE_NOTES.md` / `CHANGELOG.md` 中版本、测试数、签名描述与实际一致

### 3.5 E. 提交、tag 与发布

- [ ] `git commit -m "chore(release): v0.7.4"` 并 `git push origin master`
- [ ] 确认发布 Secrets 已配置且非空：`UNION_KEYSTORE_BASE64`、`UNION_STORE_PASSWORD`、`UNION_KEY_PASSWORD`、`UNION_KEY_ALIAS`，以及 **`JW_H5_ENCRYPT_KEY`**（见 E4-02；当前技能前置清单漏列）
- [ ] 确认 `release` 环境的 Required reviewers 已配置（人工审批关卡）
- [ ] 确认 tag 指向发版提交且与 `master` 一致：`git tag v0.7.4 <release-commit>`；`git rev-parse v0.7.4^{commit}` == `git rev-parse origin/master`（见 E4-12）
- [ ] `git push origin v0.7.4`（避免用 `workflow_dispatch` 兜底；如必须手动触发，先确认输入 tag 与 `versionName` 完全一致，见 E4-03/E4-04）
- [ ] 在 GitHub Actions 确认 Release 流水线三个门槛（`verify-notes` / `unit-test` / `lint`）全部通过，再批准 `release` 环境
- [ ] 如任一门禁失败：下载日志/（CI 有 artifact，Release 暂无，见 E4-09）定位后修复，不要绕过

### 3.6 F. 产物校验

- [ ] GitHub Release `v0.7.4` 已创建，资产为 `ZCFE-Union-v0.7.4.apk`（命名规则见 `release.yml:135`）
- [ ] `aapt dump badging` 核对：`package: name='com.union.campus'`、`versionCode='96'`、`versionName='0.7.4'`
- [ ] `apksigner verify --print-certs` 通过（v2 签名），且证书 DN 为 `CN=Zhengcai Union`、SHA-256 指纹与 0.7.3 正式包一致（见 E4-11）
- [ ] 在装有 0.7.3 正式版的设备上覆盖安装 0.7.4 成功（同签名、versionCode 递增），冷启动正常
- [ ] 真机/模拟器验证教务 H5 相关功能（课表 / 成绩 / 考试）可用，确认 `JW_H5_ENCRYPT_KEY` 已正确注入（见 E4-02）
- [ ] 确认 APK 内含 baseline profile（`unzip -l ZCFE-Union-v0.7.4.apk | grep baseline.prof`），并记录 APK 体积变化（见 E4-20）
- [ ] App 内「检查更新」能识别 `v0.7.4` 为最新正式版且更新说明可读（`/releases/latest` 不受 canary prerelease 影响，见 E4-21）
- [ ] 归档本次发布产物与 `mapping.txt`（建议补充，见 E4-10）
