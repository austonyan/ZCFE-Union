<!-- release: v0.3.9 -->
<!--
本文件是「本次发版」的 Release 正文，优先级高于 CHANGELOG.md。
每次带 tag 发版前必须：
  1) 把上面第一行的 release 标记改成本次 tag（如 v0.3.9；CI 会校验本文件包含该 tag，否则拦下不发版）；
  2) 按下方模板重写正文要点。
历史版本请追加到 CHANGELOG.md（同样会被 CI 校验是否含本次 tag 段落）。
-->

### 修复
- 更新弹窗不再把发布说明里的 HTML 注释模板原样显示，只展示干净的更新要点
- GitHub Release 正文发布时自动去掉模板注释，网页端也不再露出

### 校验
- 单元测试全过（新增更新正文过滤用例）；lint 0 error；versionCode 76 / versionName 0.3.9