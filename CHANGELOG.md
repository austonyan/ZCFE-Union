# 更新日志 / Changelog

> **Release 正文来源优先级**：`RELEASE_NOTES.md`（若存在）→ 本文件里对应 `## vX.Y.Z` 段落 → GitHub 自动生成。
> 每次发版前，在下面加一段 `## vX.Y.Z`（标题里必须带 tag 名），Release 流水线会按 tag 抓取该段作为正文。
> 段落从 `## vX.Y.Z` 开始，到下一个 `## ` 标题为止。

## v0.3.7

### 优化
- 关闭 R8 混淆（-dontobfuscate）：开源项目混淆无收益、堆栈还难读；代码裁剪 / 优化与资源压缩照常保留
- 语言资源仅保留中文与英文，裁掉第三方库附带的 80+ 语言翻译，进一步减小 APK

### 校验
- 单元测试全过；lint 0 error；versionCode 74 / versionName 0.3.7

## v0.3.6

### 优化
- release 构建开启 R8 代码压缩/混淆与资源压缩（isMinifyEnabled / isShrinkResources），补全 kotlinx.serialization 与 aboutLibraries 保留规则：APK 更小、冷启更快、反编译更难
- 五个网络客户端（教务 / 学习通 / 电费 / 洗浴 / 更新检查）改为共用同一个 OkHttp 连接池与线程池，各自保留超时与独立 CookieJar

### 体验
- 今日页空闲时改为 30 秒刷新，仅在上课进行中保持 1 秒，减少每秒整屏重组与耗电

### 精简
- 移除不可达的「教室详情」页面及路由（数据源错误、从未被导航）
- 移除学籍页无效的「查看家庭信息」按钮（只显示固定文案、无真实数据）
- 删除未使用的占位页 ScreenPlaceholder 与 AppState.clear()

### 隐私
- 关闭 android:allowBackup：课表 / 成绩 / 学籍 / 通知等明文缓存不再进入系统或云端备份

### 校验
- 单元测试全过（新增账号体检汇总与 HttpBase 共享连接池用例）；lint 0 error；versionCode 73 / versionName 0.3.6

## v0.3.5

### 新增
- 洗浴账本：洗浴页显示本月洗澡次数、总时长与花费（按消费明细聚合）

### 体验
- 今日页电费副标题改为「今日 X 度」，去掉「预计可用天数」
- 刷新按钮统一为按钮内图标转圈，去掉点击后额外加载动画
- 学习通作业支持行内展开详情（不新增页面）
- 关于页品牌卡流光描边动效（随主题取色，卡内固定品牌色）

### 精简
- 移除教材确认 / 免修申请 / 学籍异动三个低频入口与教材页

### 校验
- 单元测试 171 项全过；lint 0 error；versionCode 72 / versionName 0.3.5

## v0.3.4

### 新增
- 品牌启动页：冷启动不再闪白（core-splashscreen + Compose 首帧兜底）
- 洗浴「再来一次上次设备」快捷预约：记住上次设备与位置，一键复用
- 空闲教室 / 洗浴页内手动刷新入口

### 体验
- 登录/绑定页返回「放弃填写？」确认，避免误丢输入
- 可访问性：补全非装饰性图标 contentDescription
- 动效收尾：剩余列表项 animateItem、可展开区块 animateContentSize

### 工程
- 新增 GitHub Actions CI（assemble + 单测 + lint）与 Release 发布流水线
- 修复设备端 5 项既有测试失败；新增 ShowerReadyLayoutTest（洗浴页布局验收）
- lint 清理（StaticFieldLeak 等），保持 0 error

### 校验
- 单元测试 171 项全过；assembleRelease 通过；versionCode 71 / versionName 0.3.4；v2 签名 CN=Zhengcai Union

<!--
模板（复制到上面，改版本号和内容）：

## vX.Y.Z

### 新增
- ...

### 修复
- ...

### 体验 / 工程
- ...

### 校验
- 单元测试 N 项全过；versionCode NN / versionName X.Y.Z
-->
