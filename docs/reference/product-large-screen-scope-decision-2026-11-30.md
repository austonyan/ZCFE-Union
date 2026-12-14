---
title: 大屏 / 横屏适配范围：产品决策归档（2026-11-30）
date: 2026-11-30
status: 已完成
tags:
  - 产品
---

# 大屏 / 横屏适配范围：产品决策归档（2026-11-30）

## 1. 背景

[`docs/redesign/redesign-ui-polish-direction.md`](../redesign/redesign-ui-polish-direction.md)（2026-11-19）与 [`docs/record/record-layout-regression-1200x2670-2026-11-19.md`](../record/record-layout-regression-1200x2670-2026-11-19.md) 都记录过同一个观察：

App 用 `android:screenOrientation="portrait"` 锁定竖屏，没有做 window size class 适配、没有 List-Detail 双栏、没有折叠屏/平板画布。两份文档都把它写成「留白」「未做」，没有写成「决定不做」——导致这一点在后续审查（包括 2026-11-30 的 MD3 合规审查）里被反复当作「未决缺口」提出，每次都要重新判断一遍。

实际上 `app/src/main/AndroidManifest.xml` 里已经有明确的产品决策注释：

```xml
<!-- 竖屏是产品决定；Android 16 起系统会忽略竖屏锁，大屏限宽已由 pageWidth() 兜底。 -->
<activity
    android:name=".MainActivity"
    android:screenOrientation="portrait"
    tools:ignore="LockedOrientationActivity,DiscouragedApi">
```

本文档的作用只是**把这条已经存在的决定提升为归档记录**，补上理由与边界，避免代码注释之外没有可检索的决策依据。

## 2. 决定

**不追加大屏（≥840dp）/ 横屏 / 折叠屏双栏布局。** 产品范围是手机竖屏单栏，面向校园场景下的单手持握使用。

## 3. 理由

1. **产品形态**：这是一个校园生活服务 App（教务 + 洗浴 + 电费），核心场景是学生在校园里单手操作手机，不是办公场景下的平板/桌面多任务。
2. **系统行为变化**：`tools:ignore="LockedOrientationActivity"` 的注释已经指出，Android 16 起系统会忽略应用层的竖屏锁——这意味着**即使不主动适配**，系统也可能在某些设备/模式下强制以非竖屏方式渲染。当前的兜底是 `pageWidth()`（大屏限宽，正文不铺满超宽容器），不是完整的双栏/多栏自适应布局。
3. **投入产出比**：`SharedTransitionLayout` 跨页共享动效、`NavHost` 作用域重构、双栏 List-Detail 都是改动面很大的工作，且必须在真机/平板模拟器上调时序才能验证——本机当前无法做这类设备验证（见下方「未覆盖」）。在没有平板/折叠屏用户需求信号的情况下投入这些工作，优先级低于产品本身的功能迭代。

## 4. 范围边界（明确写死，避免被误读为"完全不管大屏"）

- **已实现并保留**：`ui/prism/PrismDock.kt` 的 `PrismNavigationScaffold` 在 `maxWidth >= 600dp` 时已经把底部 Dock 切换为原生 `NavigationRail`（`PrismNavigationRail`），保留选中态与返回栈；`AdaptiveNavigationTest.kt` 的 `resize_preservesSelection_andSwitchesAt600dp` 用 599dp↔600dp 的 resize 验证了切换时机与选中态保留。这是单一窗口尺寸断点上的响应式导航切换，**不是**本文档要放弃的范围，继续保留且继续受既有测试保护。
- **仍然保留**：`ui/common/PageWidth.kt` 对大屏的限宽兜底——即使系统忽略竖屏锁、在大屏/横屏窗口下运行，正文也不会铺成不可读的超宽单栏。
- **不会做**：双栏 / List-Detail 布局、折叠屏铰链避让、平板优化的多栏信息架构、除了 600dp 导航栏/导航条断点之外的其他 window size class 分支。
- **如果未来需要**：这个决定是当前产品范围下的结论，不是技术限制——如果产品方向改为支持平板/桌面場景，需要重新评估，而不是直接推翻本文档。

## 5. 未做项

- 未在真实平板、折叠屏或横屏模式下实测系统忽略竖屏锁时的实际渲染效果（本机当前无连接设备）。`pageWidth()` 兜底的理论行为未经设备验证。

## 6. 后续审查指引

下次做 UI/MD3/布局审查时，遇到「大屏/横屏/自适应布局未做」这一类观察，**先查这份文档**，不要再当作新发现的未决缺口重复提出。如果决定本身需要重新评估（如产品方向变化），应直接修改本文档的「决定」章节并标注变更日期，而不是另开一份新文档重复记录同一个问题。
