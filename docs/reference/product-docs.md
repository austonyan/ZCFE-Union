---
title: 郑财校园文档索引
date: 2026-12-23
status: 现行
tags:
  - 产品
---

# 郑财校园文档索引

查功能与安装步骤请看[项目首页](../../README.md)，确认某项改动属于哪个发布版本请查[更新日志](../../CHANGELOG.md)。

## 1. 验收与排查

| 需求 | 入口 | 阅读提示 |
| --- | --- | --- |
| 复测 v0.7.4 | [真机验收清单](../audit/audit-0.7.4-E3-device-acceptance.md) | 按设备和安装包记录结果，静态走查不能代替实测 |
| 跟踪遗留问题 | [已知问题与后续进展](../audit/audit-0.7.4-known-issues.md) | 区分发布时登记与开发分支的后续改动 |
| 核对包体变化 | [体积分析及实施结果](../audit/audit-0.7.5-size-optimization.md) | 第 7 节记录实际采用的方案，前文为候选方案估算 |
| 追溯界面问题 | [模块审计汇总](../audit/ui-audit/00-complete-audit-report.md)、[文案审查](../audit/audit-ui-copy-2026-11-30.md)、[文案明细](../前端文本审计.csv) | 按报告日期查当时的界面和代码位置 |

## 2. 设计与维护

- [设计参考](design-flclash-spec.md)与[大屏范围决策](product-large-screen-scope-decision-2026-11-30.md)说明设计依据。材质与动效的落地过程见[实施记录](../record/record-material-expressive-upgrade-2026-12-18.md)。
- [审计报告](../audit/)记录检查结果，[改版方案](../redesign/)保留设计取舍，[实施记录](../record/)说明改动及验证范围。报告标为「已完成」只表示检查结束，具体问题是否解决需查后续记录。
- 新增文档请遵循[文档格式规范](spec-doc-format.md)。引用旧报告时保留原始版本、问题编号和证据路径。
