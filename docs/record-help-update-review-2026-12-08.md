---
title: 帮助与常见问题改版，更新弹窗展示修复
date: 2026-12-08
status: 已完成
tags:
  - 实施记录
---

# 帮助与常见问题改版，更新弹窗展示修复

Date: 2026-12-08
基线: `v0.4.0`
范围: `HelpScreen`、`AboutScreen.UpdateReleaseSheet`；不新增页面、不改导航。
课表设置页曾同步改版，随后按要求回退到 v0.4.0 原样，不在本次改动内。

---

## 1. 帮助与常见问题：先搜再读

旧版是 7 个主题、20 个问题的长折叠列表，没有检索；答案用 13sp 脚注字号，长段落偏难读。

改版后：

- 顶部搜索框：同时匹配**主题名、问题、答案**，大小写不敏感；输入即筛选。
- 搜索命中后自动展开答案，并记住「搜索前的展开状态」，清空搜索时还原。
- 主题下的问题行改为 `PrismGroupedList` + `PrismRow`；展开答案留在同一分组项内，
  `animateContentSize` 与学习通作业列表同一套动效，不再用卡片内的自定义分隔线。
- 答案正文使用 `readingStyle`（16/26），比列表副标题更适合连续阅读。
- 搜索框下方显示「共 N 个问题 · M 个主题」或「找到 N 个相关问题」，右侧是「全部展开 / 全部收起」。
- 无结果时走 `NullStatus`，给「清除搜索」动作；反馈入口独立成「没有解决？」分组。

## 2. 更新弹窗：内容展示不全

截图对应的旧布局里，说明区与底部各吃一半剩余高度：

```kotlin
Box(Modifier.weight(1f, fill = false).heightIn(max = 320.dp).verticalScroll(...))
Spacer(Modifier.weight(1f))
```

`weight(1f, fill = false)` 让说明区最多拿到剩余空间的一半，另一个 `Spacer(weight(1f))`
把另一半留白；再叠加半屏（`Half`）detent 与 320dp 高度上限，正文只露出前几条。
同时所有 bullet 被拼成一个用 `\n` 连接的长 `subtitle`，读起来是一整块，进一步放大了「没加载完」的错觉。

修复：

1. 面板默认 `SnapSheetDefaults.Full`，并恢复内容顶部的 `pageTitleStyle` 标题
   （`发现新版本 vX.Y.Z` + 发布日期）；`paneTitle` 继续只服务读屏。
2. 说明区改为 `Modifier.weight(1f).verticalScroll(...)`，占满剩余高度，取消 320dp 上限与对侧 Spacer。
3. Release Markdown 改为「小节 + 条目」结构（`releaseNoteSections`），每条 bullet 单独一行，
   带圆点，长文自然折行；小节之间 16dp。
4. 内容放不下时在标题右侧显示「上滑查看全部」，滚到底后隐藏。
5. 新增单测覆盖：小节拆分、bullet 独立成行、列表标记与行内 Markdown 清理、空正文占位。

## 3. 验证

- `:app:compileDebugKotlin` 通过
- `:app:testDebugUnitTest` 通过（含新增的 `UpdateNotesTest` 用例）
- `:app:lintDebug` 通过（warningsAsErrors）
- 真机走查：MuMu 模拟器（1080×2340 @ 440dpi）安装 debug 包；帮助页浏览/搜索、更新弹窗均可用
