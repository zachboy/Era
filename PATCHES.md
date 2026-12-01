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


## era.6（4.0.0-era.6 / versionCode 2026112811）消息操作/菜单

- 回滚到此处：复用 v4 原生 `messageRevisionImpact` + `AgentConversationRevisionReducer.boundary/deleteFromTurn`；新增 `AgentAppState.rollbackToMessage`（删该轮及之后 + 把提问/图片/文件引用回填输入框 + 聚焦，不重发）。新增 `AgentHomeAction.RollbackToMessage`，AppRoot 加标红 destructive GlassDialog 确认框，HomeScreen→AgentChatBody→ChatMessageItem 逐层透传 `onRollbackMessage`。
- ⋯菜单：新增 `MessageActionMenu.kt`（照抄 ConversationPanePanel 的 ⋯按钮 + `GlassTransformPopup` 常驻+show 范式；锚点自动定位、随屏幕位置自动翻转不遮按钮、原生动画）。条目：复制(分层)/编辑/朗读(占位)/分叉/回滚(标红 error)/信息/删除(标红)。图标用上游原版 `MiuixIcons.Glass.*`（More/Copy/Edit/VolumeUp/Reply/Refresh/Info/Delete），与玻璃弹窗同一套视觉。
- 助手常驻行收敛为：复制(开分层复制)/刷新/删除三个，间隙 0.dp 收紧；保留原版性能胶囊 TurnStatsPill、候选切换器、⋯按钮。朗读/编辑/分叉移入 ⋯菜单；朗读 TTS 本体留后续项目（菜单项为占位、点击无副作用）。
- 分层复制：整份搬 `SelectionCopyDialog.kt`（按空行切段、逐段可拖选+单段复制、复制全部、1400ms 复位），Miuix WindowDialog，只改包到 ui.components.chat。
- 信息面板：整份搬 `MessageInfoDialog.kt`（时间/字数/token/性能），TPS 行改用同包 `formatTokensPerSecond`，内联 `compactStatTokens` 避免跨文件 private 不可见。v4 UI 消息模型无 createdAt，时间行自动省略（数据层 era.2 已加 created_at，UI 未贯通）。
- 三语 strings 各加 16 条（selection_copy_* / message_action_* / message_info_*）。
- 未做：朗读 TTS 本体、导航跳转精确行、侧栏分类/排序/搜索、完成通知。


## era.7（4.0.0-era.7 / versionCode 2026112812）常驻按钮行修复 + ⋯弹窗去残影

- 修复 era.6「常驻只剩 ⋯」：根因是助手常驻行套在 showMessageActions（仅每轮最终结果 true）+ AnimatedVisibility 依赖 showCopyAction，导致普通消息整行不显示。
  - 用户消息：气泡下方补回 4 个常驻按钮「复制(分层)/编辑/删除/⋯」，Row spacedBy 2dp（照 3.4.4 效果），长按 tooltip 保留。
  - 助手消息：AnimatedVisibility 不再依赖 showCopyAction；复制/刷新/删除从 showMessageActions 块移出为常驻；保留性能胶囊 TurnStatsPill、候选切换器、⋯；间距恢复 2dp；不加 TTS（照参考截图）。
- 修复 ⋯弹窗遮按钮 + 关闭残影：根因 era.6 用 glassPopupAnchor（挂按钮本体、画锚点材质）+ GlassTransformPopup，锚点=按钮矩形→菜单盖按钮、关闭留材质残影。
  - 重写 MessageActionMenu：照 era.5 顶栏验证过的无残影范式——glassPopupAnchorRow（只登记坐标不画材质）+ onGloballyPositioned 取按钮 bounds + GlassDropdownPopup(anchorBounds=按钮下沿下移 6dp, anchor=moreAnchor)。锚点在按钮下方→不遮按钮；GlassDropdownPopup 内部按 bounds 自动上/下翻转；关闭无残影；原生动画。
  - 菜单项不变：复制(分层)/编辑/朗读(占位)/分叉/回滚(标红)/信息/删除(标红)，图标仍 MiuixIcons.Glass.*。


## era.8（4.0.0-era.8 / versionCode 2026112813）横排省略号 + 信息面板时间 + 弹窗不遮按钮 + 按钮间距

- ⋯图标：MiuixIcons.Glass.More（竖排三点）改为 Icons.Rounded.MoreHoriz（横排省略号，照 3.4.4 效果）。菜单内图标仍 MiuixIcons.Glass.*。
- 信息面板时间：DB 层 ConversationMessageEntity 已有 created_at（era.2 加的），本次贯通 UI 全链——
  - UI model：UserMessageUi / AgentMessageUi 加 createdAt: Long = 0L。
  - 映射层 AgentConversationStore：toEntityOrNull 两分支写 createdAt（为 0 时补 System.currentTimeMillis），toMessageOrNull 两分支读 createdAt。
  - 创建打点：AgentAppState（用户消息 3 处）+ AgentRunMessageProjector（助手 1 处）加 createdAt = System.currentTimeMillis()，保证当前会话内即时显示。
  - 调用点：ChatMessageItem 两处 MessageInfoDialog 传 createdAt = message.createdAt。历史消息（DB 已有值）与新消息都能显示时间。
- 弹窗不遮按钮：根因 era.7 传"⋯按钮下沿一条零高度线"作 anchorBounds，GlassDropdownPopup 向上翻转时弹窗底边贴着按钮底部、盖住整排常驻按钮。改为传按钮完整矩形并向四周外扩 4dp，库向上/向下翻转弹窗都落在按钮行之外，不遮挡。
- 按钮间距：AnswerActionSize 28dp → 26dp（图标仍 16dp），常驻按钮更紧凑。


## era.9（4.0.0-era.9 / versionCode 2026112814）弹窗定位回退 + 服务器 fail2ban 修复

- 弹窗遮按钮：era.8 改成"按钮矩形外扩"后上下都遮，反而倒退。根因是 GlassDropdownPopup 在弹窗高于剩余空间时强制挤压/贴边，单个 anchorBounds 无法同时满足上不遮+下不遮。参考 3.4.4 用的是 COUI Menu（v4 已删 COUI 无法搬）；v4 原生 ChatStatsPopover 用 GlassTransformPopup（按钮变形展开、按钮被吸收），与"按钮保留+弹窗在旁边"的诉求不符。结论：受库限制无法两全。
- 按宁宁决定：退回 era.7 的"按钮下沿一条线"锚点，保证向下展开不遮按钮；清除 era.8 多加的矩形外扩代码，不留多余代码。其余三项（横排省略号/信息面板时间/按钮 26dp）保留。
- 服务器 fail2ban（非代码）：sshd jail 原 maxretry=4、bantime=1h 且 bantime.increment=true（封禁时间指数增长到 1 周），ignoreip 是旧 IP 223.74.137.120，导致我们动态 IP（112.96.111.52 等）频繁被误封、表现为 SSH 卡 KEXINIT。已改：ignoreip 加当前 IP、maxretry=15、bantime=10m、关闭 increment；只重启 fail2ban 未重启服务器。备份 sshd.local.bak-20261129232636。


## era.10（4.0.0-era.10 / versionCode 2026112815）侧栏基础 + 分类CRUD + 批量 + 排序 + 搜索（整段照旧 v4）

- 整段照抄旧 v4（225094b4）已验证侧栏实现：页签行（聊天/分类/新建/批量/排序）、分类树、批量条、排序菜单、搜索结果（命中片段/绝对日期/命中词加色/+N）。
- 数据层：ConversationIdentity 加 categoryId；ConversationDao 加 6 分类方法 + conversationCreatedAtRows，conversationIdentities 加 category_id；Store 加 CategoryExtras + loadCategories/createCategory/renameCategory/deleteCategory/moveCategory/moveConversationToCategory + searchConversationHits，save 时保留 categoryId。
- Projector：project() 加 categoryIdByConversation/activeCategoryId/sortOrder/createdAtById 四参数 + 排序/分类过滤 + createdAtMillis。
- UiState：ConversationPaneUiState 加 categories/activeCategoryId/batchMode/selectedBatchIds/sortOrder/searchHits；ConversationSummaryUi 加 createdAtMillis/categoryId/matchSnippet；新增 CategoryUi/ConversationSearchHitUi/conversationSearchDateLabel。
- AppState：加 categoryIdByConversation/conversationCreatedAtById/conversationSearchHits 字段 + loadCategories + 分类CRUD/批量/排序 11 方法 + jumpToMessage/consumeSearchJump/jumpToSearchHit；init 读排序偏好+loadCategories；refresh 传新参数；selectConversation 触发 jumpToSearchHit；updateSearchQuery 改用 searchConversationHits。
- 搜索链：ConversationSearchRepository 加 ConversationSearchResult+searchHits；AgentChatUiState 加 SearchJumpUiState+searchJump；AgentUiActions 加 SearchJumpConsumed；AgentChatBody 三函数透传 searchJump + 高亮 LaunchedEffect（滚到命中消息 + 1.6s 高亮）+ ChatMessageItem 高亮 modifier；HomeScreen 接 searchJump；AppRoot 接 SearchJumpConsumed。
- UI 层：ConversationPanePanel 整段用旧 v4（超集，含分组标题 15sp SemiBold）；ChoiceChip 加 emphasized；Scaffold/AgentAppShell 加 12 个分类/批量/排序/onEnterSearchView 回调透传；Chrome 加 onEnterSearchView；AppRoot 加 4 状态+12 接线+4 对话框（分类新建重命名/删除/删除含对话/移动到分类）+ CategoryInputTarget。
- 字符串：18 条 ui_sidebar_* 三语。
- 未做（下一版）：点击直达命中行已有（selectConversation 内触发 jumpToSearchHit），但仅高亮整条消息、未改 markdown 渲染栈逐块定位。


## era.11（4.0.0-era.11 / versionCode 2026112816）侧栏三处微调

- 去掉侧栏顶栏的新建会话按钮（ConversationPaneChrome.ConversationPaneTopBar 里删 PaneNewChatButton + 函数定义）；新建入口仍在页签行"新建"和底部。
- 去掉会话标题后的竖排 ⋯ 图标（ConversationPanePanel.ConversationHistoryRow 里删 selected 时的 More 按钮）；会话操作改长按行弹出（combinedClickable onLongClick 早已存在），菜单统一改 GlassPopup(anchorBounds=rowBounds)，删除 GlassTransformPopup/moreAnchor/glassPopupAnchor 相关分支与 import。
- 修复搜索框展开不同步切搜索视图：3.4.4 靠 Chrome 的 onSearchExpandedChange 回传，v4 缺此链。Chrome 加 onSearchExpandedChange 参数 + LaunchedEffect(searchExpanded) 回传，Panel 传 onSearchExpandedChange={searchExpanded=it}。点搜索框 → 键盘弹出 + Panel searchActive=true → 列表切"输入关键词搜索"视图。


## era.12（4.0.0-era.12 / versionCode 2026112817）会话导航面板 + 精确到命中行 + 侧栏口径统一

- 新增 ui/model/ConversationNavigation.kt：目录（每轮用户提问 + 该轮助手首段摘要）与搜索（正文命中）条目；搜索范围只含用户正文（去掉 @文件引用）与助手回复正文。
- 新增 ui/components/ConversationNavigatorSheet.kt：外壳用 v4 原生 GlassBottomSheet（照 AgentModelPicker：show/backdrop/progressiveBlur/title/insideMargin），高度 = 窗口高 × 0.5；搜索框 + 列表 + 跳到最新；行左侧标签显示轮次号 / 你 / 助手。
- 新增 ui/components/LocalConversationNavigator.kt：入口回调用 staticCompositionLocalOf 提供，避免逐层穿 4 层签名。
- 新增 ui/markdown/MarkdownJumpFocus.kt：LocalMarkdownJumpQuery / LocalMarkdownJumpLineSink / LocalMarkdownHitFocus + findMarkdownHit（按阅读顺序找第一处命中）+ highlightMarkdownHit（命中词叠 primary@22% 底色）+ JumpHighlightedText（纯文本消息共用同一套高亮与行上报）。
- MarkdownContent：MarkdownContent 计算命中块并下发；MarkdownText 命中块叠色，并用 onGloballyPositioned + onTextLayout.getLineTop 把「命中行」的窗口根坐标上报。
- ChatMessageItem：用户提问正文与非 markdown 回复改走 JumpHighlightedText（其余路径不变）。
- AgentChatBody：SearchJump 消费改为两阶段——先 scrollToItem(消息)，等排版（最多 20 帧）读 item 顶边与命中行，再 scrollToItem(消息, delta) 精确落行；随后卡片 + 命中词高亮 1.6s。新增 JumpAnchorState 记录几何。
- AgentChatAppState（ui/state/AgentAppState.kt）：jumpToMessage 增加 query 参数；抽出 revealMessage（按页往前翻，上限 10 页）供搜索与导航共用；新增 jumpToMessageFromNav（scope.launch 翻转页 + 跳转）。
- AgentChatInputBar：读 LocalOpenConversationNavigator，在 Column 顶部插入 ChatNavigatorHandle（照 v3.4.4：可见小白条 40×4dp、热区 44×14dp、上滑 ≥16dp 也打开）。
- AgentAppRoot：会话导航开关 + 常驻 ConversationNavigatorSheet（show 控制，动画正常），onJump 关闭面板并 jumpToMessageFromNav。
- 侧栏口径统一：ConversationSearch.matches 删掉 Thinking / ToolActivity / ToolSummary 三个分支，与 ConversationSearchRepository 的 DB 扫描（只扫 user/assistant）一致，修掉「打开过的会话能凭思考/工具命中、没打开的不能」的不一致；侧栏搜索点击也带查询词，同样精确到行。
- 文案：8 条 conversation_navigator_* × values / Hans / Hant（英文 AI、繁体「助理」避免标签截断）。
- 已知边界：代码块保持不折行，命中在超长代码行右侧时需横滑查看；命中块 markdown 尚未解析完（>20 帧）时退化为滚到消息卡片。


## era.13（4.0.0-era.13 / versionCode 2026112818）跳转高亮收窄 + 导航面板标题让位

- 跳转高亮只保留命中词：AgentChatBody 去掉跳转目标消息 item 上的 `.background(primary@10%)`，卡片与整段不再染色；`onGloballyPositioned` 记录 item 顶边的逻辑保留（精确滚动仍需要）。侧栏搜索跳转走同一通道，同样只标命中词。
- 会话导航面板标题被搜索框压住：`GlassBottomSheet` 把「拖拽条 + 居中标题」画在内容之上、content 从面板顶部开始；改为消费 content 的 `innerPadding`，用 `padding(top = innerPadding.calculateTopPadding())` 让出标题区。行样式、徽章、字号、「跳到最新」按钮全部维持 era.12 的 v4 风格，未改。

## era.14（4.0.0-era.14 / versionCode 2026112819）导航面板去标题、收紧间距

- 面板不再传 `title`，删掉「会话导航」四字（三语 conversation_navigator_title 一并删除，避免死字符串）。
- 内容顶部改为 `innerPadding.top + 6.dp`，搜索框自身去掉顶部 4dp：层级变成 拖拽条 → 搜索框 → 列表，紧凑排列，列表多显示约一行半。
- 行样式、徽章、字号、「跳到最新」按钮、搜索框宽度保持 era.12 的 v4 风格，未改。

## era.15（4.0.0-era.15 / versionCode 2026112820）输入栏整块：模型按钮 + 去语音 + 思考 chip 只留图标 + 底部空白可点

- 模型按钮：新增 `ui/components/chat/EraModelPickerButton.kt`（只显示 `ModelBrandMark` 当前模型 logo，40dp，与相邻按钮同尺寸）与 `EraModelPickerSheet.kt`（GlassBottomSheet + `ModelPickerSheetContent`，搜索/服务商分组/选中态与设置页同一套；每次打开换 session 清搜索词）。
- 面板放在**根层**（AgentAppRoot，与会话导航面板同层）常驻渲染，只用 show 控制；入口回调用 `LocalOpenModelPicker`（与 `LocalOpenConversationNavigator` 同文件），避免被底部栏高度裁剪，也不碰 glassPopupAnchor / GlassTransformPopup 两个老坑。
- 去掉语音输入：删 `SpeechDictationButton`、`SpeechInputFeedback`、`rememberSpeechInput` 初始化、`recognitionEnabled`/`holdCancelling`/`isHoldingSpeech` 及其描边与占位文案分支，`submitCurrentDraft` 里的 `dictation.cancel()` 一并删除；`SpeechControls.kt` 与语音设置页保留。
- 思考 chip 只留图标：`chipContent` 去掉文字与间距，仅 `ic_atom` 15dp；胶囊内边距 10dp → 8dp；读屏语义仍为 `chat_reasoning_effort`。删掉不再使用的 `reasoning_chip_off` / `reasoning_chip_default` 三语文案。
- 输入栏下方空白可点：`focusRequester` 从 InputBar 提升到 `AgentChatBottomBar`（新增 `focusRequester: FocusRequester?` 参数），底部（10dp + 导航栏高度）加透明点击层 `requestFocus()` + 键盘；同时补回 v3.4.4 的「输入卡片整块可点」（点卡片空白也聚焦）。
- 最终按钮行：附件 → 思考(图标) … 上下文用量 → 模型 → 发送/停止。

## era.16（4.0.0-era.16 / versionCode 2026112821）模型按钮改为原生小弹窗

- 放弃 era.15 的半屏玻璃面板：删除 `EraModelPickerSheet.kt`、`LocalOpenModelPicker` 及 AppRoot 里的面板状态与渲染。
- `EraModelPickerButton` 改为自带小弹窗：`GlassTransformPopup`（与思考胶囊同一套，按钮即锚点，`glassPopupAnchor` + `anchorContent` 重绘 logo），`GlassPopupSizing(maxWidth = 264.dp, maxHeight = 380.dp)`。
- 弹窗内容只有「通道分组标题 + 模型行 + 选中打勾」：不再有搜索框、服务商筛选 chips、"管理配置"行；模型行复用 `GlassModelPopupItem`（该函数由 private 改 internal）。
- 不做长按跳转（宁宁决定）：不提供长按进服务商列表 / 长按通道分组进通道编辑。
- 接线：`AgentChatInputBar` / `AgentChatBottomBar` 恢复 `onModelSelected` 透传（Body 已有该参数）。

## era.17（4.0.0-era.17 / versionCode 2026112822）模型弹窗去残影 + 通道分组折叠

- 残影修复：`GlassTransformPopup`（按钮被吸收 + 材质留在原位，关闭后残留模糊方块与图标）换成 `GlassDropdownPopup` + `glassPopupAnchorRow`（只登记锚点坐标、不画材质），与 ⋯ 菜单 era.7 验证过的无残影范式一致；锚点取按钮上沿上方 6dp 一条线，向上展开不遮按钮。
- 通道分组折叠：分组标题可点击，右侧箭头 `animateFloatAsState` 旋转；折叠状态记在 `collapsedGroups`，面板关闭或不可用时重置。
- 其余不变：无搜索框、无"管理配置"行、无长按跳转；模型行仍复用 `GlassModelPopupItem`。

## era.18（4.0.0-era.18 / versionCode 2026112823）模型弹窗固定尺寸 + 通道计数 + 通道分层

- 固定尺寸：`GlassPopupSizing(minWidth = maxWidth = 264.dp, maxHeight = 380.dp)`，内容容器固定 `width(264.dp).height(380.dp)` 并内部垂直滚动；折叠后不再塌成一条。
- 通道计数：分组标题右侧显示该通道模型数，折叠时仍显示。
- 固定落点：锚点线上移到「按钮上沿 - 6dp - 380dp」，弹窗底边正好落在按钮上方 6dp，不压输入栏。
- 通道分层：分组标题改成自带浅底色块（onSurface@4.5%、圆角 8dp、左右内缩 8dp），与下方模型行区分层次。

## era.19（4.0.0-era.19 / versionCode 2026112824）模型弹窗缩到 220×280 + 字号层级调整 + 动画原点回按钮

- 尺寸：264×380dp → 220×280dp（固定宽高 + 内部滚动）。
- 字号层级：通道标题 footnote1(12sp) → 14sp Medium + onSurface 主色（更明显）；模型名 body1(16sp) → 12sp Medium；模型图标 20dp → 16dp；行高 34dp、垂直内边距 6dp。
  做法：给共用 `GlassModelPopupItem` 加 `compact: Boolean = false` 参数，默认不传时行为完全不变（顶栏弹窗沿用原样式）。
- 动画：锚点从「按钮上沿 - 6dp - 380dp」改回「按钮上沿 - 6dp」。弹窗固定 280dp 高后按钮下方空间不足，库自动向上展开，缩放/模糊动画的原点回到按钮本身。

## era.20（4.0.0-era.20 / versionCode 2026112825）品牌残留 Cleanup：Eta → Era

- 只改用户可见文本与功能品牌，不动包名/类名/文件名/注释。
- 字符串资源：27 个 strings*.xml（含 values 主文件与 strings_*.xml 分文件、简繁），共 147 处值里的 Eta → Era；key 名一律不动。含 agent_accessibility_label、通知历史/语音识别服务名、思考中、输入提示、浏览器、Root 授权提示等。
- Kotlin 字符串字面量：57 个文件、102 处，含
  - 系统提示词 `BuiltinProviders`（"你是 Era，运行在 Android 设备上的 AI 助手…"）
  - 助手显示名 `AssistantBinding`、内置角色作者 `CharacterRepository`、设置页助手名
  - UA（`OAuthHttpClient`、`ProviderRequestHeaders`）、MCP client name、PhoneProviderAccess
  - 无障碍/Root/语音/调度/画布等工具说明与错误文案、AppStrings 回退文案、WakeLock tag、VirtualDisplay 名称、日志 TAG（ModuleConfig）
- 三语补全（繁体上游缺 105 条）按决定**不做**：经核实与上游 v4.0.0 完全一致，不是我们引入的缺口。

## era.21（4.0.0-era.21 / versionCode 2026112826）左上角改角色卡切换 + 搜索态隐藏页签行

- 左上角按钮：汉堡（打开侧栏）→ 角色卡切换入口。有绑定角色时显示该角色头像（CharacterAvatar 28dp），否则显示人形图标；侧栏继续靠右滑打开（容器本身就带 anchoredDraggable，锚点 Closed/Open/Workspace）。
- 新增 `CharacterSwitcherSheet`：玻璃半屏面板，第一行「普通对话」，其后角色卡列表（头像 + 名字，当前绑定打勾）；不提供角色库入口（侧栏卡片已有）。选中即绑定当前会话。
- 新增 `AgentAppState.bindRoleplayToCurrentConversation(binding?)`：只改当前会话的角色绑定与 conversationCharacterId，保留已有历史；流式/编辑态时不响应。
- 角色列表来自 `CharacterLibraryStore`（AppRoot 持有实例，面板打开时 loadLibrary），角色 → binding 复用 `startConversation(id)` 的构造逻辑。
- 修：侧栏搜索框展开时页签行还显示（`pane_tabs` 条件补 `!searchActive`）。
- 底部统计入口按决定不做。

## era.26（4.0.0-era.26 / versionCode 2026112831）移植本地 TTS（系统语音）

- 数据层：`TtsProvider` 增加 `SYSTEM`（插在 NONE 之后；设置按枚举名序列化，旧配置不受影响）。
- 新增 `agent/voice/tts/SystemTtsSpeaker.kt`（移植自 beta）：常驻 Android TextToSpeech 引擎，初始化/播报均有超时与取消，离线音色优先、语言/语速/音调校验、失败码映射。
- `SpeechProtocol`：`SpeechFailure` 增加可选 `detail`（便于排查，不展示）；`validateSpeechSettings` 对 SYSTEM 直接放行（不需要云端凭据）。
- 流式/逐段合成：SYSTEM 归入“不支持整篇流式”的分支；`synthesizeSpeech` 对 SYSTEM 直接报错（不会走到）。
- `SpeechPlaybackController`：新增 SYSTEM 分支，正文按 300 字分块交给 `SystemTtsSpeaker` 逐段播报；`stop()` 同时停止系统引擎，播放结束回到正常状态。
- 设置页：服务列表多出「系统语音」；连接/音色/风格等云端字段对 SYSTEM 隐藏，音色区给出一条说明（音色、语言、语速跟随系统设置）。
- 朗读入口：助手消息操作行新增 `SpeechReadAloudButton`（已有组件，未启用语音时自行隐藏）；播放中显示停止。
- 三语文案：speech_tts_system、speech_system_voice_note。
- 未做（后续可选）：系统语音下的语速/音调滑块（当前固定 1.0）。

## era.35 提示词预设

- 新增 `data/model/PromptPreset.kt`、`data/repository/PromptPresetStore.kt`（DataStore 存自定义列表 + 当前生效快照，导入导出 zip/JSON，上限 256 KB）。
- 新增 `assets/prompt_presets/{coding,phone,pure_chat}.json`；「系统默认」由代码构造。
- `AgentModelClient.ModelConfig` 增加 `presetInstruction` / `presetAllowedTools`；`toolsFor()` 在 additionalTools 之后按白名单过滤。
- `AgentPromptBuilder` 在角色人格之后、记忆之前插入 `<preset_instructions>` 段（角色会话同样生效）。
- `AgentRuntimeRunExecutor` 的 `runToolExecutor` 入口补 `TOOL_NOT_IN_PRESET` 兜底。
- `AgentAppState` 每次 run 读取生效快照写入 config。
- 新增 `ui/screens/prompt/{PromptPresetsScreen,PromptPresetEditorScreen}.kt` + 路由 `PromptPresets` / `PromptPresetEditor` + 设置入口。
- 三语文案 45 条（values / zh-Hans / zh-Hant）。

## era.36~39 预设完善

- era.36 修复预设页 LazyColumn 底部占位 key 冲突（ScaffoldPage 已内置 bottom_spacer）。
- era.37 内置预设增加编辑入口（保存另存副本）。
- era.38 预设改为点击后在弹窗内选择「编辑 / 套用」，自定义预设另有「删除」，卡片不再挂操作行。
- era.39 编辑页重排：名称、说明、追加指令各自一张卡，追加指令下方显示字数；
  列表显示「使用中」；新增「允许其它工具」开关与 `PromptPreset.includeDynamicTools` /
  `ActivePromptPreset.includeDynamicTools` / `ModelConfig.presetIncludeDynamicTools`；
  请求侧与执行侧统一走 `PromptPresetToolPolicy`，新增 `AgentBuiltinToolNames` 区分内置与动态工具
  （技能 / Subagent / MCP），导入导出 JSON 增加 `include_dynamic_tools`。

- era.40 修复预设未跨进程生效：`AgentRuntimeWire` 的 RunRequest Bundle 补写/读 `preset_instruction` / `preset_allowed_tools` / `preset_include_dynamic_tools`。此前 era.35~39 的工具白名单与追加指令在运行进程里均为空。

- era.41 新增 AgentToolCallMarkupCleaner：工具集为空时拦截模型写出的伪工具调用标记（DSML / tool_calls / tool_call / arg_key 等），并替换为一句说明；同时在无工具时向系统提示追加强约束。

- era.42 新增「当前生效提示词」重算页（PromptEffective）：分段展示 system 消息与字数、工具数与 schema 体积，支持复制全部与导出 JSON；入口在预设页底部。

- era.43 自检 P1 修复：AgentBuiltinToolNames 补全到 113 项（白名单不再漏设备/日程工具）；SubagentExecutor 增加预设守卫并接收主 run 白名单；RuntimeConfigRepository 二级模型配置继承预设三件套；通知小图标 ic_notification 换回 3.4.4 的 Era 版。

- era.44 自检 P2（预设相关）：导入 allowed_tools:null 视为不限制；伪调用标记清洗同步到 transcript；空工具硬约束改为按实际工具数量插入；预设改名保存时删除旧条目；删除两条死字符串。

- era.45 自检 P2（侧栏交互）：残留分类的会话按未归类显示；分类内会话菜单新增「移出分类」；批量删除加二次确认。分支继承分类与用户消息分叉因数据源限制暂未做。

- era.46 自检 P3 收尾：execution_service\/root_capabilities 三语与设备工具提示里的 Eta 改 Era；删除死代码 ConversationPaneIcons（BrandEta）；预设当前配置卡改为无箭头 BasicComponent。

- era.47 用量弹窗改用 GlassDropdownPopup（照模型按钮的玻璃弹窗做法）：手算 anchorBounds 取圆环上沿再抬高 12dp，固定 maxHeight 640dp，内容不再被截断、「压缩上下文」无需滚动。

- era.48 记忆注入瘦身：新增注入档位（off/index/core，默认 index），系统提示只给「标题+行号+摘要」索引（3000 字符上限）；memory_get 支持 heading 按章节取；写入策略收紧为仅在用户明确要求时写、禁止过程记录。

- era.49 记忆页第一步：新增「共 N 条 · X KB」统计、自动注入三档下拉（关闭/仅索引/核心+索引）、条目列表（标题+摘要+大小，点击只读预览）。单条编辑/删除/新建留待 era.50。

- era.50 记忆页第二步：条目支持新建/编辑/删除（对话框编辑标题与正文，按行替换单段或追加），冲突时提示刷新；只读预览改为可编辑。

- era.51 审计修复：记忆注入档位参与 pin 缓存判断（切档即时生效）；条目编辑保留 #/## 标题级别；整篇编辑未保存时不被条目操作覆盖；批量模式长按改为勾选；清理死常量与重复 import、孤儿图标；生效提示词页两行改无箭头；预设改名撞名拦截、导入同名明确提示；补回核心记忆预算显示。

- era.52 子任务预算：AgentLoop 增加输出 token 预算、轮数兜底与重复工具调用检测（无进展即软停止并返回已有结果）；complete 透传参数；SubagentExecutor 固定 8000 token / 24 轮，结果带 stop_reason。主对话默认不受影响。
