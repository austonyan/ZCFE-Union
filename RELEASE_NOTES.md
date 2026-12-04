<!-- release: v0.3.7 -->
<!--
本文件是「本次发版」的 Release 正文，优先级高于 CHANGELOG.md。
每次带 tag 发版前必须：
  1) 把上面第一行的 release 标记改成本次 tag（如 v0.3.7；CI 会校验本文件包含该 tag，否则拦下不发版）；
  2) 按下方模板重写正文要点。
历史版本请追加到 CHANGELOG.md（同样会被 CI 校验是否含本次 tag 段落）。
-->

### 优化
- 关闭 R8 混淆（-dontobfuscate）：开源项目混淆没有实际收益，还会让崩溃堆栈难以阅读；代码裁剪 / 优化与资源压缩照常保留
- 语言资源仅保留中文与英文，裁掉第三方库附带的 80+ 语言翻译，进一步减小 APK

### 校验
- 单元测试全过；lint 0 error；versionCode 74 / versionName 0.3.7