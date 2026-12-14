---
title: 学业进展 fixture 来源
date: 2026-12-12
status: 现行
tags:
  - 测试
---

# 学业进展 fixture 来源

- `xqjs_documented_anonymous.json`：只摘录接口文档 `apidetail.md` 中完整的必修行，专业替换为示例值，不补造文档省略号行。
- `xqjs_probe_anonymous.json`：用户测试账户只读查询得到的四类别形状及学分尺度，专业替换为示例值，移除毕业年级/日期/结论等无关字段；无学号、姓名、手机号、口令或会话数据。所有 `hxxdkc` 均为空，不能证明非空行结构或毕业要求语义。
- `pyfa_missing_user_id_empty.json`：上轮遗漏 `userID` 的错误请求返回双空数组，用作负例，不再据此声称学校未提供方案。
- `pyfa_grouped_anonymous.json`：依据同一会话补齐 `userID` 后得到的真实分组结构与官方 `h5ckpyfa` 页面制作的小样本。保留 `resultSet.llkc/sjhj -> xq/kc`、理论 `kcmc/kclb/xf` 与实践 `hjmc/hjlb/xf`；课程名称全部替换为示例名称，学分只保留数值尺度，非完整原始响应。没有学号、姓名、手机号、专业、年级身份或会话数据。真实接口没有课码与明确已修标记。
- `xqjs_synthetic_incomplete.json`、`pyfa_synthetic_edge_cases.json`：**明确合成**，用于当前未获明细、脏学分、相对学期、父组继承与非法元素测试，不代表接口曾返回这些异常值。`hxxdkc` 不是完整培养方案未修清单，零值/空清单也不代表毕业修满。

运行时代码不读取这些文件，也不依赖本机忽略的接口研究目录。v3 口径统一见 `AcademicProgressCalc` 注释：展示当前应修/已获/未获，培养方案按有效成绩名称精确匹配派生建议学期落后提醒，不计算毕业要求或毕业缺口。
