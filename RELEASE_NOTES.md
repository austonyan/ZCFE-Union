<!-- release: v0.7.3 -->
### 新增
- 凭证中心图片 Hero：`PrismCard` 新增 `heroImage` / `heroImageScrim` / `heroImageAlignment` 能力（`ContentScale.Crop` 居中裁剪 + 主题色遮罩保对比度）；凭证中心教务 / 学习通 / 洗浴 / 电费四张平台卡改用各自平台底图 + `primaryContainer` 主题色 Hero（`heightIn(min = 196dp)`），新增 `CredentialHeroContrastTest` 守 18 套预设对比度
- 新增手动触发的 Canary 发布流水线（`.github/workflows/canary.yml`）：一键构建 debug 包并发布预发布（prerelease）canary Release（tag `canary-<时间戳>-<短sha>`，附 APK 与构建产物），便于快速验证
- 用量明细页数据范围选择改为双向可调滑块（替代「7 / 30 / 84 天」芯片），可自由拖动起止

### 修复
- 深色模式页标题发黑：`PrismNavigationScaffold` 透明 `Scaffold` 补 `contentColor`，`PrismPageHeader` 标题显式取 `onSurface`，根治整棵内容树
- 电费模块选择兜底：`selectElectricMod` 不再回退到首条模块（可能是冷水 / 热水），无电费模块时置无余额状态，避免把非电费当电费
- 洗浴底层加固：`ShowerOrder` 增设备类型 / 订单状态 / 退款 / 精确时长字段并按服务端键解析；`recentOrders` 分页可按 `limit` 取满（原固定上限 50 条）；时长保存精确秒数，避免展示文本二次解析截断
- 凭证 Hero 暗色可见度：去掉 0.16 Mesh，scrim 重校准为亮 0.88 / 暗 0.91（按纯白 + 纯黑最坏情况），18 套预设对比度仍 ≥ 4.5

### 体验 / 工程
- 电费页简化：生活页电费卡改「今日 X 度　单价 ¥X/度」；详情页删除「单价样本 · 详细日期」行；费用估算三卡等高对齐（数值自适应）；用量趋势删除「展开数据表」与「点按/拖动柱子查看某天」「有效/缺失/今日未结算」文案；诊断脚注收敛为「数据异常（N 项）」；清理死代码；区间改双滑块
- 文案精简 19 项：合并同屏重复（洗浴排队、课表过期横幅、主题脚注）、去技术词外泄（「解析失败」→「无法识别」/「余额异常」）、压缩隐私 / 凭证长脚注与破坏性确认框、关于页去复读副标题；保留全部受测试断言的文案
- Dock 选中态：有机形状 → 16dp 连续圆角，并做成「清透玻璃」（复用底栏同一 haze 源做 `hazeGlass`，无源退半透明静态玻璃），与整条 Dock 玻璃语言统一；位置/动画/测试标识不变
- 主题配色柔和化：MaterialKolor 生成风格由 `Expressive` 改回 `TonalSpot`（仅降彩度，色相与明暗层级不变），整体更柔和克制；9 套品牌种子与 `PresetPalettes.kt` 未动，18 套对比度仍达标
- 现代化打磨：Dock 指示器改布局期读 State（拖动不再整条每帧重组）、`rememberPrismOrganicShape` 真正 `remember`、`HomeworkHero` 补 Mesh 统一材质、长按滑动松手误触抑制 350→150ms、对比度测试纳入纯白 + 纯黑最坏情况
- README 校正电费（今日/本周/近6个月/明细自选区间）与洗浴（钱包余额与消费记录）功能描述

### 校验
- 单元测试 **677 项全过**（90 套件，0 失败 / 错误 / 跳过）；`lintDebug`：`No issues found.`；本地 `assembleDebug` / `testDebugUnitTest` / `lintDebug` / `compileDebugAndroidTestKotlin` 全部通过；`ThemePresetContrastTest` 与 `CredentialHeroContrastTest` 各 18/18；`versionCode 95 / versionName 0.7.3`；正式 APK 由 Release 流水线构建并校验 v2 签名 CN=Zhengcai Union

### 本轮未覆盖
- 未连接真机：Dock 选中「双层玻璃」的实际厚度 / 通透感、`TonalSpot` 全站观感、凭证 Hero 底图取景与暗色可见度、大字号 / TalkBack 均待真机复核
- 本地缺 release keystore，正式 APK 由 Release 流水线用 CI Secret 签名并校验 v2 签名 CN=Zhengcai Union
