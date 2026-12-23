---
title: ZCFE-Union 0.7.6 · 回归与验收记录
date: 2026-12-23
status: 草稿
tags:
  - 验收
version: "0.7.6"
---

# ZCFE-Union 0.7.6 · 回归与验收记录（草稿）

阶段 E 基线 `2e488c0`。沿用 [0.7.4 已知问题](../audit/audit-0.7.4-known-issues.md)编号，以下为源码与 JVM 回归范围；设备及合并后验收另记。

## 1. DEF-D-5 · 独立课程预览保留

全仓 `git grep -nE 'ConfirmSelection|confirm-selection|confirmCourse|CourseSelectScreen|选课确认|确认选课|课程信息已过期|返回课程列表'`，另核对 `onConfirm`、`SelectableCourse`、`@Preview` 与资源文件：

- 教务「选课预览」进入 `course-select`。点击行只设置 `previewCourse`，就地展示 `PrismAlertDialog`，关闭清空临时状态。列表未调用传入的 `onConfirm`，未发现普通点行跳转独立页的路径。
- `Routes.kt` 仍声明 `confirm-selection`；`UnionApp.kt` 传入的回调写入 `AppState.confirmCourse` 并导航，注册页读取参数，缺参显示「课程信息已过期」。`ConfirmSelectionScreen` 仅展示课程并提供「返回课程列表」。这些文案为内联字符串，未发现专属 XML 字符串或 Compose Preview。
- `CourseSelectDirectPreviewRegressionTest` 检查独立页返回契约，`ConfirmationContractTest` 直接渲染并点击返回。保留页面、路由、回调、课程参数及文案；后续移除需一并处理返回栈恢复与测试迁移。

## 2. 历史回归复核

| 项目 | 复核行为 | JVM 测试 |
| --- | --- | --- |
| R-01 / R-02 | 前台恢复、过期不复活、旧超时不覆盖新预约、启动前核验；两入口确认弹窗已核对源码 | `ShowerReservationTest` |
| X-01～X-04 | 登录失败或取消回滚、退登隔离、体检互斥、并发共享；仅通知轮次不能替代完整刷新 | `XxtSessionIsolationContractTest`、`XxtCheckAccountLock075Test`、`XxtFlowTest` |
| X-05 / X-06 | 区分单课失败和成功空结果，退登或换号后待办不回退旧账号 | `XxtCourseRetention075Test`、`TodoRepository075IntegrationTest` |
| E-03 | 解绑完成后重进页可观察到变更，原页离开后跳过成功提示 | `UpdateAndRoomLifecycle075Test`、`InteractionSourceContract075Test` |
| F-03 | 同键共享，最后一个等待者取消才中断请求，迟到结果不覆盖新结果 | `FreeClassroomCancelContractTest` |
| DEF-D-5 | 同名课程按代码筛选后显示对应详情；缺失字段省略、全空显示兜底文案 | `CourseSelectDirectPreviewRegressionTest` |

## 3. 验收与延后项

- 阶段 E：`:app:testDebugUnitTest` 通过（111 个测试套件、788 项，失败、错误、跳过均为 0；其中选课预览 7 项）。
- 合并后：补录 lint、调试包及 Android 测试包构建结果；按[真机清单](../audit/audit-0.7.4-E3-device-acceptance.md)复测冷启动预约恢复、两入口取消启动、学习通换号与提醒去重、教室快速切换、同名课程预览关闭后搜索保留。C-17 以就地弹窗为正常路径。
- 延后：独立课程页清理待解除上述依赖；U5 浅色对比度及大字号布局沿用原登记，待设计评审与设备复测后更新。
