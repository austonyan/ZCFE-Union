<!-- release: v0.4.6 -->
### 新增
- 全应用动效统一升级至 Material 3 MotionScheme（Expressive）规格：自研 Prism 动效桥接官方六规格，导航转场与今天 / 学习 / 生活 / 我的四组页面动画统一迁移
- Expressive 组件试点落地：电费详情分段切换采用 ButtonGroup，空教室节次快捷预设采用 FilledTonalToggleButton，欢迎页完成度轨采用 LinearWavyProgressIndicator，下拉单选菜单项层采用 SelectableDropdownMenuItem（组件层试点）

### 修复
- 各页状态动画由硬切或散落规格收口为成对的 effects / spatial 规格，统一透明度、颜色与位移、缩放等动画的配合
- 确认无限动画在关闭系统动画时停建，避免零时长循环；保留既有静态兜底
- 三处整屏仪器测试的过期文案断言对齐现行界面文案

### 体验 / 工程
- Material 3 从 1.5.0-rc01 升级至 1.5.0 stable
- 新增动效桥接层纯 JVM 单元测试 17 项，覆盖六规格映射、缓存、类型适配与系统动画开关判定
- 清理零调用的旧动效工厂与常量，完成设计文档覆盖矩阵（42 路由）的收口登记；真机主观体验与真人无障碍走读仍待验证

### 校验
- 单元测试 315 项全过（0 失败）；lint 0 error；versionCode 87 / versionName 0.4.6；v2 签名 CN=Zhengcai Union
