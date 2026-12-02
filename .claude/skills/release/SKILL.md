---
name: release
description: 郑财校园（Union）发版流程。日常修复/变更直接普通提交、不打 tag；需要发版时 bump versionCode/versionName、**必须按模板更新 RELEASE_NOTES.md 和 CHANGELOG.md**、打 v* tag 推送。Release 流水线会自动跑单测+lint（不过或不更新发版说明则不发版）、签名构建 APK、发布 GitHub Release。当用户提到「发版 / 发布 / release / 打 tag / 出 APK」时使用本技能。
---

# 郑财校园（Union）发版流程

工作区：`D:\Code\Union`（仓库 `austonyan/ZCFE-Union`，默认分支 `master`）。

## 1. 日常开发（大多数时候）

- 修复和变更都是**普通提交**，不动版本号、不打 tag、不碰发版说明文件。
- 提交信息用 `feat: / fix: / chore:` 前缀。
- 推送后 GitHub Actions 的 **CI**（`.github/workflows/ci.yml`）自动跑 `assembleDebug + testDebugUnitTest + lintDebug`，要求全绿。

## 2. 发版（确实要发的时候才做）—— 步骤缺一不可

> ⚠️ **硬规则**：每次带 tag 发版，**必须**按模板更新 `RELEASE_NOTES.md` 和 `CHANGELOG.md` 两个文件。
> Release 流水线的 `verify` 关卡会校验：`RELEASE_NOTES.md` 含本次 tag、`CHANGELOG.md` 含本次 tag 段落；**缺一个就拦下不发版**。

1. **bump 版本**：改 `app/build.gradle.kts`
   - `versionCode` +1；`versionName` 升版本（如 `0.3.4` → `0.3.5`）
2. **更新 `RELEASE_NOTES.md`（必须）**
   - 把顶部 release 标记改成本次 tag：`<!-- release: v0.3.5 -->`
   - 按模板重写正文（见 §6 模板）
3. **更新 `CHANGELOG.md`（必须）**
   - 在最上方（标题说明之后、旧版本之前）新增一段 `## v0.3.5`（标题必须带 tag 名），按模板填写（见 §6）
4. **提交**：`git commit -m "chore(release): v0.3.5"` 并 `git push origin master`
5. **打 tag 并推送**：
   ```bash
   git tag v0.3.5
   git push origin v0.3.5
   ```
6. GitHub → Actions → **Release**：
   - `verify` job 先跑「发版说明校验 + 单元测试 + lint」（任一不过则**不发版**）
   - 通过后 `release` job 停在受保护的 **release 环境**等**人工审批**（Required reviewer = austonyan，可自批）
   - 点 Approve → 自动签名构建 APK、校验、发 GitHub Release（正文取自 RELEASE_NOTES.md）

> 也可以不走 tag：Actions → Release → Run workflow，填已存在的 tag 手动触发。

## 3. Release 流水线做了什么（`.github/workflows/release.yml`）

- **触发**：push `v*` tag，或 `workflow_dispatch`（填 tag）。
- **verify job**（无 environment，立即跑）：① 校验 RELEASE_NOTES.md / CHANGELOG.md 含本次 tag；② `testDebugUnitTest + lintDebug`。任一失败 → `release` 不启动。
- **release job**（`needs: verify`，`environment: release`）：
  - 从环境级 Secrets 还原签名 keystore → `app/union-release.keystore`
  - `assembleRelease`（密码走 `UNION_STORE_PASSWORD` / `UNION_KEY_PASSWORD` / `UNION_KEY_ALIAS`）
  - aapt 读版本命名资产；apksigner 验签
  - 打 tag 时**强制 tag == versionName**
  - `gh release create`（已存在则 `upload --clobber`）；正文优先级：`RELEASE_NOTES.md` > `CHANGELOG.md` 对应段 > 自动生成

## 4. 前置条件（一次性，已配置）

- 环境 `release`：Settings → Environments → release，Required reviewers = austonyan（可自批）。想全自动：删掉 Required reviewers。
- 环境级 Secrets：`UNION_KEYSTORE_BASE64` / `UNION_STORE_PASSWORD` / `UNION_KEY_PASSWORD` / `UNION_KEY_ALIAS`。

## 5. 注意事项

- **不要每次提交都发版**；版本号由人决定。
- **RELEASE_NOTES.md / CHANGELOG.md 必须与 tag 同步更新**，否则 verify 关卡直接拦下。
- keystore 是命根子，绝不入库；签名轮换极痛苦，离线多备份。
- 撤版：`gh release delete vX.Y.Z --yes --cleanup-tag`，必要时再删远端 tag。
- 单测基线 171 项；lint 基线 0 error。

## 6. 模板

### RELEASE_NOTES.md（本次发版正文；每次整体重写）
```markdown
<!-- release: vX.Y.Z -->
### 新增
- …

### 修复
- …

### 体验 / 工程
- …

### 校验
- 单元测试 N 项全过；versionCode NN / versionName X.Y.Z；v2 签名 CN=Zhengcai Union
```

### CHANGELOG.md（累积历史；每次在最上方新增一段 `## vX.Y.Z`）
```markdown
## vX.Y.Z

### 新增
- …

### 修复
- …

### 体验 / 工程
- …

### 校验
- 单元测试 N 项全过；versionCode NN / versionName X.Y.Z
```
