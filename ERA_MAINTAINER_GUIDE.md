# Era 交接文档（v4.0.0 · era.52 · 2026-12-02）

> 本文档是 Era 当前唯一有效的主交接文档，覆盖项目定位、功能全貌、关键流程、开发与发版规范、上游升级、遗留问题与踩坑记录。
> 逐版改动流水以构建树里的 `PATCHES.md` 为准；面向使用者的说明见仓库 `ERA_CHANGELOG.md`；上游升级专用流程见 `ERA_UPGRADE_GUIDE.md`。

---

## 一、项目定位与现状

Era 是基于上游 **Eta v4.0.0（GPL-3.0）** 的定制分支：保留上游全部能力（Agent Runtime、Subagent、定时任务、终端与 Linux、长期记忆、Skills、MCP、生图、角色陪伴），在其上重做界面并增加场景化功能。

| 项 | 值 |
|---|---|
| 仓库 | `github.com/zachboy/Era`（远端已有 `main`、`nova-base`、`era-v4-rebuild`） |
| 开发分支 | `era-v4-rebuild`（HEAD `b49e80e3`，已推送） |
| 发版 tag | `era-v4.0.0-era.52`（指向 `1a994707`） |
| 上游基线 | `v4.0.0`（`26e98351`） |
| 构建树 | `<build-tree>`（任意 Linux 主机上的仓库工作树） |
| 当前装机 | `Era-v4.0.0-era.52`，versionCode `2026112857` |
| 包名 / SDK | `io.github.eta.era` / minSdk 34、target 37、DB v31 |
| APK 体积 | 约 8.75 MB（9,176,539 B） |

推送凭据：仓库 Deploy key（Read/write，可 push；**不能**创建 Release，Release 需 PAT 走 API 或网页操作）。

---

## 二、功能全貌

### 2.1 界面

| 模块 | 内容 |
|---|---|
| 首页顶栏 | 自绘 52dp 纯白顶栏（`EraHomeTopBar`），中间「聊天 / 工作区」胶囊页签，左侧会话列表、右侧新建 |
| 三页骨架 | 侧栏、聊天、工作区共用横向手势与锚点 |
| 侧栏 | 页签行（聊天/分类/新建/批量/排序）、分类树增删改移、批量选择与删除、排序（更新/创建，持久化）、搜索（只搜正文 + 片段 + 绝对日期 + 点击直达 1.6s 高亮） |
| 会话导航 | 输入框上方小白条 → 半屏面板（目录 + 搜索），跳转精确到命中行 |
| 输入栏 | 模型按钮（`GlassDropdownPopup`，固定 220×280，通道折叠）、思考档位仅图标、无语音按钮、整块可点、底部空白可点 |
| 角色切换 | 左上角角色卡按钮（头像 → 首字 → 人形降级），仅影响后续对话 |
| 消息操作 | 常驻「复制 / 刷新 / 朗读」（26dp，喇叭 20dp + 1.08 描边补偿）；删除、分叉、回滚、信息在 ⋯ 菜单 |
| 用量弹窗 | 点输入栏圆环：上下文、缓存命中/未命中、输出/推理、会话统计、压缩上下文；`GlassDropdownPopup` + 固定 640dp，一次显示完 |
| 品牌 | 应用名三语、启动图标、侧栏与空状态 `era_brand`、关于页与 GitHub 链接、通知小图标，全部 Era |

### 2.2 功能

**提示词预设**
- 内置 4 条：系统默认 / 编码·文件与终端（17 工具）/ 手机·设备与日程（46）/ 纯聊天·不给工具（0）
- 数据结构：`appendInstruction` + `allowedTools(null=全部, []=一个都不给)` + `includeDynamicTools`
- 套用 = 复制快照到 DataStore（改预设不影响已生效配置）
- 点击预设 → 弹窗内「编辑 / 套用」，自定义预设另有「删除」
- 编辑页：名称 / 说明 / 追加指令各一卡（带字数）、工具分组勾选、「允许其它工具」放行技能与 MCP
- 导入导出：zip(`preset.json`) 或裸 JSON，256 KB 上限；导入同名会提示已覆盖
- 拦截：请求侧过滤工具目录 + 执行侧 `TOOL_NOT_IN_PRESET`；子智能体同样受限
- 「查看当前生效提示词」：重算版，分段展示系统提示与工具体积，可复制/导出 JSON

**记忆**
- 注入三档：`off` / `index`（默认）/ `core`，存 `agent_memory_inject_mode`
- 索引格式：`- ## 标题（L5-L11）：首行摘要`，总长 ≤3000 字符
- `memory_get(heading="…")` 按章节取；`query` 关键词检索；`start_line` 分页
- 记忆页：共 N 条 · X KB、档位下拉、核心预算、条目列表（点击编辑 / 底部新建 / 删除此条）、整篇编辑
- 写入收紧：仅用户明确要求时写，禁止版本号与任务过程

**其他**：Token 统计页（热力图/按模型/紧凑数字）、本地 TTS（系统语音、分块、语速音调）、工作区文件浏览。

### 2.3 相对上游的稳定性修复

预设跨进程丢失、工具白名单漏 30 项、子智能体绕过白名单、二级模型丢预设、无工具时漏出调用标记（DSML/tool_call 等）、通知图标品牌、预设页 LazyColumn 键冲突崩溃、记忆档位切换不生效、编辑破坏一级标题、条目操作覆盖草稿、子任务无上限。

---

## 三、架构与关键流程

### 3.1 模块划分（源码包 `io.github.mangi.eta`，仅 applicationId 为 Era）

```
ui/            界面：app(路由/壳)、screens(页面)、components(组件)、state(状态与仓库)、model(UiState)
agent/         运行时：model(循环/提示词/工具目录)、runtime(服务/执行器/IPC)、subagent、memory、voice、scheduler
data/          数据：db(Room)、repository、datastore(SettingsDataStore)、provider
config/        Prefs（SharedPreferences 开关与本地偏好）
```

### 3.2 一次对话的完整链路

```
用户发送
 → AgentAppState.prepareRun（读 Prefs 开关 + 预设快照 + 模型配置）
 → AgentRuntimeWire.RunRequest（手写 Bundle 跨进程，含预设三字段）
 → AgentRuntimeService（前台服务）
 → AgentRuntimeRunExecutor：权限收敛 → 记忆上下文 → 工具目录
 → AgentModelClient.complete：
       buildSystemMessages（Provider 提示 → 内置规则 → 工具说明 → 角色人格 → 预设指令 → 记忆 → 技能 → extra）
       toolsFor（目录 → additionalTools → 预设白名单过滤 → toolFilter）
       AgentLoop.run（模型请求 → 工具执行 → 回写历史，循环）
 → AgentEvent 流式回传 → UI 渲染
 → RunResult 落库（消息、用量、checkpoint）
```

### 3.3 系统提示的组装顺序（重要）

1. `config.systemPrompt`（Provider 级；**角色会话下整段丢弃**）
2. 内置运行时规则（含当前模型身份注入）
3. 终端/搜索/浏览器/subagent 说明（按开关）
4. 角色人格（角色会话）
5. **预设追加指令**（`<preset_instructions>`，角色会话也生效）
6. 记忆（核心 + 索引，按档位）
7. 技能索引
8. `extraSystemContext`（定时任务等）

> 系统提示是请求前缀，任何字节变化都会让该会话后续历史失去缓存。预设、记忆快照在会话内保持稳定。

### 3.4 工具的三层过滤

1. **用户黑名单**：`Prefs.disabledTools()`（设置 → 工具）
2. **预设白名单**：`PromptPresetToolPolicy.allows()`；`includeDynamicTools` 时放行不在 `AgentBuiltinToolNames`（111 项）里的动态工具
3. **能力投影**：`AgentToolCapabilities.project()`（Root/无障碍/日历等）

请求侧在 `AgentModelClient.toolsFor()` 过滤；执行侧在 `AgentRuntimeRunExecutor` 的 `runToolExecutor` 入口用同一策略兜底，拒绝码 `TOOL_NOT_IN_PRESET`。

### 3.5 预设的存储与生效

- 内置：`assets/prompt_presets/*.json`（编码/手机/纯聊天），系统默认由代码构造
- 自定义：DataStore `prompt_presets_v1`（JSON 数组，上限 30 条）
- 生效快照：DataStore `prompt_preset_active_v1`（name/instruction/allowedTools/includeDynamicTools/version）
- 每次 run 开始时读取快照并写入 `ModelConfig`（三个字段），随 `RunRequest` 的 Bundle 跨进程传递
- **新增字段必须同时改 Bundle 的写入与读回**，否则静默失效（曾发生预设 6 个版本没生效）

### 3.6 记忆的注入与读取

- 文件：`files/memory/MEMORY.md`（纯 Markdown，`#`/`##` 分条，1 MiB 上限）
- 构建：`AgentMemoryContextBuilder.build(snapshot, contextWindow, mode)`
  - `core`：抽取 `# 核心记忆` 段，预算 `contextWindow/16`，夹在 4000～32000 字符
  - `index`：逐标题生成「标题 + 行号 + 摘要」，≤3000 字符
  - `off`：只注入一段"未自动加载"的说明
- 缓存：`ConversationMemoryPins` 按会话固定快照，键为 `(revision, contextWindow, mode)`
- 读取：`memory_get(heading/query/start_line)`；写入：`memory_write(replace_range/append/clear)`，带 revision 乐观锁
- 记忆页条目编辑：按行替换单段，保留原标题级别（`#` 不会被降级）

### 3.7 子任务的预算

- `AgentLoop` 支持 `maxRounds` 与 `outputTokenBudget`（主对话默认 `MAX_VALUE`，不受影响）
- 子任务：8000 输出 token、24 轮兜底、连续两轮完全相同的工具调用判为无进展
- 命中后**软停止**：返回已有内容，`stop_reason` 为 `TOKEN_BUDGET` / `NO_PROGRESS` / `MAX_ROUNDS`

---

## 四、开发流程

### 4.1 环境与命令

- 构建：`./gradlew :app:assembleRelease`（低优先级示例：`nice -n 19 ionice -c3 ./gradlew --no-daemon -Xmx4g :app:assembleRelease`）
  - 输出：`app/build/outputs/apk/release/Era-v<version>.apk`
- 装机：`adb install -r -d <apk>`，或把 APK 放到 `/data/local/tmp/` 后 `pm install -r -d`（部分系统直接读 `/storage` 会被 SELinux 拒绝）
- 快照：每次发版另存一份 APK，建议按版本号命名
- 构建耗时参考：增量 compile 约 1～2.5 分钟；assemble 全量 4～10 分钟（4 核机器，R8 是瓶颈）

### 4.2 改动纪律（长期有效）

1. **未经同意不编译/打包/装机**；先出方案、等点头；
2. 得到同意后：编译 + 打包 + 装机**一次完成**，不挤牙膏；
3. 装完**不启动 App**，测试由用户自己做；
4. **不 push**，除非明确许可；
5. 改动加 `// era:` 注释，并在 `PATCHES.md` 追加一条；
6. 界面类改动先给方案与 diff（标注「照抄 / 改动」），不顺手改无关处。

### 4.3 代码原则

- **能复用原版就绝不另起一套**：容器、动画、尺寸、圆角、材质、坐标计算一律照抄上游或库自带实现；
- 改原版组件时先整段复制原函数，只改参数与内容；修饰符顺序保持原样；
- 新增回调要**核对整条透传链**（AppRoot → AgentAppShell → Scaffold → Panel），漏一层就是一片 "No parameter"；
- 状态只有一个来源：优先写进现有 State/DataStore，不引入并行状态。

---

## 五、发版流程

1. 递增 `versionCode`（`yyyyMMdd` + 两位当日序号）与 `versionName`（`4.0.0-era.N`）；
2. `PATCHES.md` 追加上一版的内容；
3. 编译 + `assembleRelease` + 装机验证；
4. APK 快照存到工作区；
5. `git tag -a era-v4.0.0-era.N -m "..."`，push 分支与 tag；
6. 创建 Release：
   - 网页：`https://github.com/zachboy/Era/releases/new?tag=<tag>`
   - 或 PAT（Contents: Read and write）走 API 上传 APK（本次 era.52 即此法）

---

## 六、上游升级

完整流程见 `ERA_UPGRADE_GUIDE.md`，要点：

- **不 rebase 上游历史**，从新 tag 建分支重放我们的改动；
- 改动分三层：可直接复制的 9 个新文件 / 14 个需要逐处确认的锚点 / 5 块需要照效果重放的界面；
- 每完成一层就编译一次，不要攒到最后；
- 冲突热点：`ModelConfig` 字段、`RunRequest` Bundle、`AgentPromptBuilder` 顺序、`AgentLoop` 循环、`ConversationPanePanel`、`ChatStatsPopover`、DB schema；
- 上游发版后 1～2 周内先做一次 `git diff --stat v4.0.0 <新tag>` 评估规模，再排期。

---

## 七、已知问题与待办

### 7.1 明确未做（设计取舍）

| 项 | 原因 |
|---|---|
| 用户消息「分叉」 | 缺可分支消息判定（`eligibleMessageIds`） |
| 分支会话继承分类 | `ConversationMetadata` 不含 `categoryId` |
| 玻璃被禁用时的排序/分类菜单 | 需要另做一套非玻璃弹层 |
| 全选取消选中 | 只有"退出批量" |
| 繁体 105 条缺失 | 与上游同缺 |
| 子任务墙钟超时 | 阻塞式调用，改造风险高于收益 |
| 预设 30 条上限静默丢弃 | 尚未加提示 |
| 预设编辑页说明字段 | 只读保留，无输入框 |
| 朗读高亮跟随 | 明确不做 |

### 7.2 已知边界

- 会话导航：命中在超长代码行右侧需横滑（不折行）；
- markdown 未解析完（>20 帧）时跳转退化为滚到消息卡片；
- `values` 默认资源有 184 条中文，非中文系统下会显示中文（上游写法）；
- 朗读的语速/音调只对系统语音生效；
- 子任务提前结束会在结果里带 `stop_reason`。

---

## 八、关键决策记录

| 决策 | 结论与理由 |
|---|---|
| 基线 | 跟官方稳定 tag（v3.4.4 → v4.0.0），不跟 main 超前版 |
| 顶栏 | 自绘 52dp 纯白：`CouiTopAppBar` 底部固定叠 96dp 渐变模糊，改色无效（era.50/57/58 三次验证） |
| 模型弹窗 | `GlassDropdownPopup` + 固定 220×280 + 手算 anchorBounds：无残影、位置可控 |
| 用量弹窗 | 同样改 `GlassDropdownPopup` + 固定 640dp + 锚点上移 12dp |
| 预设范围 | 只保留"追加指令 + 工具白名单"，不做系统提示词/人格/替换模式（与 Provider 设置、角色卡重叠） |
| 记忆 | 索引化 + 三档注入，默认仅索引；条目化编辑；用户明确要求才写 |
| 子任务 | 预算 + 无进展检测 + 软停止，而不是固定轮数 |
| 通知/流体云 | 复用上游原生，不重做自研三件套 |
| 三语 | 我们新增的 key 必须三份齐全；上游同缺不补 |

---

## 九、踩坑清单（累计 20 条）

**架构与数据**
1. 回调链三层（AppRoot→AgentAppShell→Scaffold→Panel），漏一层报一片 "No parameter"。
2. DB 迁移必须逐表 schema 校验，只验 SQL 不报错不够。
3. 跨进程 `RunRequest` 是手写 Bundle，新字段必须同时改写入与读回（预设曾因此 6 版失效）。
4. `Room` 首次启动才迁移，装机后未启动时 DB 仍是旧版本。

**Miuix / 界面**
5. `GlassDropdownPopup` 必须在 `TopLayer {}` 内，否则 Unresolved reference。
6. popup 里的滚动容器必须先 `heightIn(max=…)`，否则 infinity height 崩溃。
7. `glassPopupAnchor` 会隐藏挂载控件 → 锚点挂透明壳或独立 `anchorContent`。
8. `glassPopupAnchorRow` 只登记坐标，不会隐藏按钮（模型/用量弹窗用它）。
9. `GlassTransformPopup` 没有 offset 参数，位置只能靠 anchorBounds 调。
10. 矢量图标放大渲染会等比加粗描边，需按 16/20 补偿（1.08）。
11. `ScaffoldPage` 自带 `item(key="bottom_spacer")`，页面里不要再加同名 key（曾直接崩溃）。
12. Miuix Glass 图标是扩展属性，需同时 import `MiuixIcons` 与具体图标。
13. `CouiTopAppBar` 底部固定 96dp 渐变模糊，改底色/alpha 都无效。

**功能**
14. 消息 ⋯ 菜单的「朗读」曾是空实现占位，点了没反应也不报错——排查"没反应"先看回调是否连上。
15. 角色库导入后顶栏不刷新：两处各自持有 `CharacterLibraryStore`，打开面板前 `loadLibrary()`。
16. 预设列表自定义项 key 依赖名称唯一；预设改名要先删旧名。
17. 记忆条目编辑统一写 `##` 会把 `# 核心记忆` 降级，导致 core 档失效。
18. 记忆 pin 缓存必须包含注入档位，否则切"关闭"后旧会话仍注入。

**构建与工具**
19. `assembleRelease` 的 ssh 管道偶发卡住（APK 已生成、任务不结束）：校验产物 + 停任务，不要重跑。
20. 写补丁脚本不要用内联 heredoc（反引号/`$`/单引号会被 shell 吞掉），一律走文件传输。

---

## 十、文件与文档索引

| 用途 | 路径 |
|---|---|
| 交接主文档（本文） | 仓库 `ERA_MAINTAINER_GUIDE.md` |
| 历史交接（era.34 及之前） | 本地存档（不入库） |
| 自检报告 | 本地存档（不入库） |
| 验收清单（3.4.4 对照） | 本地存档（不入库） |
| 改动流水 | 构建树 `PATCHES.md` |
| 更新说明 / 升级指南 | 仓库 `ERA_CHANGELOG.md` / `ERA_UPGRADE_GUIDE.md` |
| APK 快照 | 本地存档 |
| 历史参考实现 | 本地只读副本（不入库） |
| 3.4.4 成品 tag | `era-v3.4.4-final-628c437` |

**关键源码位置**

| 主题 | 文件 |
|---|---|
| 系统提示组装 | `agent/model/AgentPromptBuilder.kt` |
| 模型客户端 / 工具过滤 / 预算 | `agent/model/provider/AgentModelClient.kt` |
| Agent 循环 | `agent/model/AgentLoop.kt` |
| 运行执行器 / 执行侧守卫 | `agent/runtime/AgentRuntimeRunExecutor.kt` |
| 跨进程 Bundle | `agent/runtime/ipc/AgentRuntimeWire.kt` |
| 子智能体 | `agent/subagent/SubagentExecutor.kt` |
| 记忆上下文 / 缓存 | `agent/memory/AgentMemoryContext.kt`、`ConversationMemoryPins.kt` |
| 记忆存储 | `data/repository/AgentMemoryRepository.kt` |
| 预设存储 / 策略 | `data/repository/PromptPresetStore.kt`、`agent/model/catalog/PromptPresetToolPolicy.kt` |
| 预设 / 记忆 / 生效提示词页面 | `ui/screens/prompt/*`、`ui/screens/memory/AgentMemoryScreen.kt` |
| 侧栏 | `ui/components/pane/ConversationPanePanel.kt`、`ConversationSidePaneScaffold.kt` |
| 用量弹窗 | `ui/components/chat/ChatStatsPopover.kt`、`AgentChatModelControls.kt` |
