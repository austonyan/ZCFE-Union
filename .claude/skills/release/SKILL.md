---
name: release
description: 郑财校园（Union）发版流程。日常修复/变更直接普通提交、不打 tag；需要发版时 bump versionCode/versionName、写发版说明并打 v* tag 推送，Release 流水线会自动跑单测+lint（不过不发版）、签名构建 APK、发布 GitHub Release。当用户提到「发版 / 发布 / release / 打 tag / 出 APK」时使用本技能。
---

# 郑财校园（Union）发版流程

工作区：`D:\Code\Union`（仓库 `austonyan/ZCFE-Union`，默认分支 `master`）。

## 1. 日常开发（大多数时候）

- 修复和变更都是**普通提交**，不动版本号、不打 tag。
- 提交信息用 `feat: / fix: / chore:` 前缀（可带中英文说明）。
- 推送后 GitHub Actions 的 **CI**（`.github/workflows/ci.yml`）自动跑 `assembleDebug + testDebugUnitTest + lintDebug`，要求全绿。

## 2. 发版（确实要发的时候才做）

1. **bump 版本**：改 `app/build.gradle.kts`
   - `versionCode` +1
   - `versionName` 升版本（如 `0.3.4` → `0.3.5`）
2. **写发版说明（推荐）**：二选一
   - 往 `CHANGELOG.md` 顶部加一段 `## v0.3.5`（标题必须带 tag 名），或
   - 新建 / 编辑 `RELEASE_NOTES.md`（作为本次正文，优先级最高）
   - 都不写则 Release 正文走 GitHub 自动生成。
3. **提交**：`git commit -m "chore(release): v0.3.5"` 并 `git push origin master`
4. **打 tag 并推送**（tag 触发 Release 流水线）：
   ```bash
   git tag v0.3.5
   git push origin v0.3.5
   ```
5. 去 GitHub → Actions → **Release**：
   - `verify` job 自动跑 `testDebugUnitTest + lintDebug`（不过则**不发版**）
   - 通过后 `release` job 停在受保护的 **release 环境**等待**人工审批**（Required reviewer = austonyan，可自批）
   - 点 **Approve** → 自动签名构建 APK、校验、发 GitHub Release（带 APK 资产）

> 也可以不走 tag：GitHub → Actions → Release → Run workflow，填 tag（需已存在的 tag）手动触发。

## 3. Release 流水线做了什么（`.github/workflows/release.yml`）

- **触发**：push `v*` tag，或 `workflow_dispatch`（填 tag）。
- **verify job**（无 environment，立即跑）：`testDebugUnitTest + lintDebug`，失败即拦下，`release` 不会启动。
- **release job**（`needs: verify`，`environment: release`）：
  - 从**环境级** Secrets 还原签名 keystore → `app/union-release.keystore`
  - `assembleRelease`（密码走 `UNION_STORE_PASSWORD` / `UNION_KEY_PASSWORD` / `UNION_KEY_ALIAS`）
  - aapt 读 `versionName/versionCode` 命名资产；apksigner 验签
  - 打 tag 时**强制 tag == versionName**（不一致则失败）
  - `gh release create`（已存在则 `upload --clobber`），正文来源：`RELEASE_NOTES.md` > `CHANGELOG.md` 对应段 > 自动生成

## 4. 前置条件（一次性，已配置）

- 环境 `release`：Settings → Environments → release，Required reviewers = austonyan（可自批）。
  想**完全免审批**：删掉 Required reviewers 即可。
- 环境级 Secrets：`UNION_KEYSTORE_BASE64` / `UNION_STORE_PASSWORD` / `UNION_KEY_PASSWORD` / `UNION_KEY_ALIAS`。

## 5. 注意事项

- **不要每次提交都发版**；版本号由人决定，别自动涨。
- **keystore 是命根子**，绝不入库（`.gitignore` 已挡）；签名轮换极其痛苦，务必离线多备份。
- **撤版**：`gh release delete vX.Y.Z --yes --cleanup-tag`（同时删 tag），必要时再 `git tag -d vX.Y.Z && git push origin :refs/tags/vX.Y.Z`。
- 单测基线：171 项；lint 基线：0 error。
