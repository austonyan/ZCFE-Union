<!-- release: v0.3.4 -->
<!--
本文件是「本次发版」的 Release 正文，优先级高于 CHANGELOG.md。
每次带 tag 发版前必须：
  1) 把上面第一行的 release 标记改成本次 tag（如 v0.3.5；CI 会校验本文件包含该 tag，否则拦下不发版）；
  2) 按下方模板重写正文要点。
历史版本请追加到 CHANGELOG.md（同样会被 CI 校验是否含本次 tag 段落）。
-->

### 新增
- 品牌启动页：冷启动不再闪白（core-splashscreen + Compose 首帧兜底）
- 洗浴「再来一次上次设备」快捷预约：记住上次设备与位置，一键复用
- 空闲教室 / 洗浴页内手动刷新入口

### 体验
- 登录/绑定页返回「放弃填写？」确认，避免误丢输入
- 可访问性：补全非装饰性图标 contentDescription
- 动效收尾：剩余列表项 animateItem、可展开区块 animateContentSize

### 工程
- 新增 GitHub Actions CI 与 Release 发布流水线（verify 关卡 + 签名构建 + 自动发版）
- 修复设备端 5 项既有测试失败；新增 ShowerReadyLayoutTest
- lint 清理（StaticFieldLeak 等），保持 0 error

### 校验
- 单元测试 171 项全过；versionCode 71 / versionName 0.3.4；v2 签名 CN=Zhengcai Union
