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

- 新增实体：`ConversationCategoryEntity.kt`（conversation_categories 表）、`UsageRecordEntities.kt`（usage_records 表 + UsageRecordDao），均取自 3.4.4 tag。
- `ConversationEntity` 增加 `category_id`；`ConversationMessageEntity` 增加 `created_at`（default 0）；新增投影 `ConversationCategoryAssignment`、`ConversationCreatedAtRow`。
- `EtaDatabase`：version 30→31；entities 增加 UsageRecordEntity/ConversationCategoryEntity；新增 `usageRecordDao()`；新增 `MIGRATION_30_31`（2 个 ALTER + 2 个建表 + 3 个索引）。
- 迁移等价校验：用 v30 生成建库 SQL 建库 → 执行 30_31 → 与 v31 生成 schema 逐表/列/默认值/索引/外键比对，结果一致。
- 注：设备当前无旧库（era.1 未启动过），安装 era.2 会直接按 v31 新建；30_31 迁移为升级路径保险。
