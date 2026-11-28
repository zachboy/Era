# Era 改造补丁记录（v4.0.0 基线，编号从 era.1 重新开始）

> 约定：改动上游文件处加 `// era:`、XML 加注释；本文件按 version 记录改动点。
> 基线：上游 Mangi-11/Eta v4.0.0（commit 26e98351，分支 era-v4-clean）。

## era.1（4.0.0-era.1 / versionCode 2026112801）身份改造全套

### 构建与清单
- app/build.gradle.kts：applicationId `io.github.mangi.eta`→`io.github.eta.era`；versionName `4.0.0`→`4.0.0-era.1`；versionCode→2026112801；输出名 `Eta-v`→`Era-v`。
- AndroidManifest.xml：自定义权限/uses-permission→`${applicationId}...`；accessibility.health authority→`${applicationId}.accessibility.health`；AgentRuntimeService `exported=false`→`true` + `tools:ignore="ExportedService"`（照抄 3.4.4）。

### 包名统一（改为 BuildConfig.APPLICATION_ID）
- AccessibilityProtectionProtocol：PERMISSION、HEALTH_AUTHORITY（const val→val）。
- AgentRuntimeWire：ACTION_BIND、MODULE_PACKAGE（否则改名后 bind 不到自身 runtime 服务）。
- AccessibilityServiceEnforcer：APP_PACKAGE（system_server hook 按真实包名查 App）。
- CanvasRoutingPolicy：ownPackage 默认值 ×2（调用方实际传 context.packageName）。
- ModuleConfig：ETA_PACKAGE、ETA_VOICE_INTERACTION_COMPONENT（const val→val；类名仍保留 namespace）。
- EntrySurfaceGuard：ETA_PACKAGE_NAME。
- AgentAppRoot：ColorOS 耗电页 `--es pkgName`→`${context.packageName}`（3.4.4 漏改，顺手修正）。
- 不动：所有 package/import、SERVICE_CLASS 类名（namespace）、内部广播 action/extra 常量。

### 品牌与资源
- strings.xml ×3：app_name→Era；ui_about_github_star_hint 的 Eta→Era。
- 桌面图标全套：drawable/ic_launcher_{background,foreground,monochrome}.xml、mipmap-anydpi-v26/*.xml、mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher{,_round}.png（逐字节取自 tag era-v3.4.4-final-628c437）。
- 应用内品牌图标：新增 drawable-nodpi/era_brand.png；ConversationPaneChrome 品牌位改 Image(era_brand)（去圆形底卡）；ConversationPanePanel 空状态改 Image(era_brand, 40dp)（搜索态保留 Search 图标）。
- 更新源：AppUpdateChecker URL→zachboy/Era、UA→Era-Update-Checker；SettingsScreen 2 处 GitHub 链接→zachboy/Era；CommunityCatalogRepository UA→Era-Model-Catalog。

### 已知遗留
- AccessibilityServiceEnforcer.SERVICE_CLASS / ModuleConfig 里的类名保持 `io.github.mangi.eta.agent.*`（namespace，不能随 applicationId 改）。
- 深层 Eta 文案（系统提示词/助手显示名/UA 等）留 era.14 统一扫。

### era.1 体积修正（同日）
- 删除 mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher{,_round}.png 共 10 张（minSdk 34，系统只用 anydpi-v26 自适应图标，密度 PNG 实际用不到，3.4.4 属历史遗留）。保留 mipmap-anydpi-v26 两个自适应图标 XML + drawable 前景/背景/单色 + drawable-nodpi/era_brand.png。APK 可省约 62.8 KB，桌面图标视觉不变。


## era.2（4.0.0-era.2 / versionCode 2026112802）数据层 DB 30→31

- 新增实体：`ConversationCategoryEntity.kt`（conversation_categories 表）、`UsageRecordEntities.kt`（usage_records 表 + UsageRecordDao），取自 3.4.4（仅保留仍在用的结构，不搬历史迁移）。
- `ConversationEntity` 增加 `category_id`；`ConversationMessageEntity` 增加 `created_at`（default 0）；新增投影 `ConversationCategoryAssignment`、`ConversationCreatedAtRow`。
- `EtaDatabase`：version 30→31；entities 增加 UsageRecordEntity/ConversationCategoryEntity；新增 `usageRecordDao()`。
- **不写 30→31 迁移**：本项目按“全新安装、代码最简”原则，v31 由 Room 直接建库；旧 v30 库若存在会走既有 destructive fallback（清库重建）。以后新增 DB 结构同样不堆历史迁移。
- 校验：v31 建库 schema 由 Room 生成，编译通过。


## era.3（4.0.0-era.3 / versionCode 2026112803）Token 用量统计页

- 新增：`ui/screens/usage/UsageStatsScreen.kt`、`ui/model/UsageStatsModels.kt`、`data/repository/UsageStatsRepository.kt`（取旧 era-v4 eaca2cbe 已验证的 v4 适配版）。
- `ChatStatsPopover.kt`：整文件取旧提交版（精确数字→compactStatTokens 万/亿，追加 compactStatTokens）。
- 路由：`AppRoute.UsageStats`；`AgentAppRoot` entry；`AgentAppShell` 标题；`SettingsScreen` 在「记忆」下加入口（Dashboard 图标）。
- 数据写入：`AgentAppState` 补 `recordUsage` + `UsageReceived` 分支（旧 v4 分支漏了写入，统计页当时无数据），`EtaApp` 启动初始化仓库。
- 三语 strings 各加 37 条（usage_stats_* + ui_stats_title）。
- 不改 DB 结构。


## era.5（4.0.0-era.5 / versionCode 2026112805）三页骨架 + 玻璃顶栏胶囊 + 工作区

- 顶栏：保留 v4 玻璃 60dp，不改自绘；`HomeTopBar` 中间槽换成 `EraPageTabsCapsule`（聊天｜工作区）。
- 三页骨架：`ConversationPaneState` 加 Workspace 锚点；`ConversationSidePaneScaffold` 加工作区槽位、滑动过半判定、页面上报、第三层布局（取自旧 era-v4 aef29cdd）。
- 工作区：新增 `WorkspaceBrowserPanel.kt`（791 行）与 `WorkspaceFileStore` 扩展（rootPath/absolutePath/readText/copyTo）；`eta_file_paths.xml` 加 shared_docs；三语各 17 条 workspace_browser_*。
- 流体云图标：`AgentExecutionService.setSmallIcon` 改为 `applicationInfo.icon`（彩色 Era）。
- 未做：消息操作、分类/排序/搜索、导航、完成通知/无障碍告警。


### era.5 顶栏修复（纯色 + 接缝 + ⋯ 去玻璃）

- 首页顶栏改为 3.4.4 自绘纯色：`surface` + `statusBars` + 52dp + 12dp，移除玻璃/渐进模糊。
- `Scaffold` 显式 `containerColor = surface`；工作区根层保持 `topInset` 透明，不遮盖顶栏。
- 最右 ⋯ 改为「透明 glassPopupAnchor 空壳（floating=false）+ Miuix IconButton」，去掉玻璃材质与回弹残影。
