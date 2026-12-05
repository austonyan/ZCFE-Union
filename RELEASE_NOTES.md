### 更新说明 · v0.3.10

#### 新增
- 桌面速览小组件：今天课表 / 电费余额 / 今天待办，只读缓存渲染 + 深链跳转 + 周期刷新兜底

#### 体验 / 工程
- 接入 Baseline Profile（profileinstaller 运行时 + :baselineprofile 宏基准模块），启动路径提前 AOT 编译，冷启动更快
- lint 门槛收紧：warning 视作 error，历史 33 条告警清零（修复 26 / 豁免 1 / 忽略版本检查 5）
- CI：构建环境抽取为 composite action；发版提交与 baseline 生成物提交不再重复触发 CI；补齐 lint 版本更新检查豁免

#### 校验
- 单元测试全过；lint 0 error；versionCode 77 / versionName 0.3.10
