# Era 上游升级对接指南

本文档说明 Era 与上游 Eta 的同步方式，保证每次上游发版后能低成本重放我们的改造层。

---

## 一、分支与基线

| 名称 | 用途 |
|---|---|
| `main` | 上游同步分支，只用于 `git fetch` 与对照，**不做任何提交** |
| `era-v4-rebuild` | 当前开发线，所有 Era 改动都在这里 |
| `nova-base` / `nova-v344` | 历史分支（基于上游 main / v3.4.4 的旧改造），仅作参考 |
| tag `v4.0.0` | 上游基线 tag |
| tag `era-v4.0.0-era.N` | 每次发版的存档点 |

**原则：不 rebase 上游提交历史，只在新分支上重放我们的改动。** 上游改写过的文件（包结构重排、库替换）一旦 rebase 会产生大量无意义冲突。

当前基线：上游 `v4.0.0`（`26e98351`）。

---

## 二、改动分层

我们的改动按「是否依赖上游内部结构」分三层，升级时按层处理：

### 第一层：可直接复制（新增文件，零冲突）

```
data/model/PromptPreset.kt
data/repository/PromptPresetStore.kt
agent/model/catalog/AgentBuiltinToolNames.kt
agent/model/catalog/PromptPresetToolPolicy.kt
agent/model/AgentToolCallMarkupCleaner.kt
ui/screens/prompt/PromptPresetsScreen.kt
ui/screens/prompt/PromptPresetEditorScreen.kt
ui/screens/prompt/PromptEffectiveScreen.kt
assets/prompt_presets/*.json
```

这些文件只依赖 `org.json`、`SettingsDataStore` 与本项目自有类型，升级后整包复制即可。

### 第二层：小改动锚点（需要逐处确认）

| 文件 | 我们加了什么 |
|---|---|
| `agent/model/AgentPromptBuilder.kt` | 空工具硬约束常量、预设指令段（角色人格之后） |
| `agent/model/provider/AgentModelClient.kt` | `ModelConfig` 三个预设字段、`toolsFor()` 白名单过滤、`complete()` 的预算参数与 `stopReason` |
| `agent/runtime/AgentRuntimeRunExecutor.kt` | 执行侧 `TOOL_NOT_IN_PRESET` 守卫、子智能体传参 |
| `agent/runtime/ipc/AgentRuntimeWire.kt` | RunRequest Bundle 的预设三字段读写 |
| `agent/subagent/SubagentExecutor.kt` | 预设守卫参数、子任务预算常量 |
| `agent/memory/AgentMemoryContext.kt` | 注入档位、索引生成（标题+行号+摘要） |
| `agent/memory/ConversationMemoryPins.kt` | 缓存键加入档位 |
| `data/datastore/SettingsDataStore.kt` | 预设列表与生效快照键 |
| `data/repository/AgentMemoryRepository.kt` | `memory_get(heading=)` 分节读取 |
| `ui/state/AgentMemoryStore.kt` | 条目保存/删除、草稿保护 |
| `ui/screens/memory/AgentMemoryScreen.kt` | 统计、档位下拉、条目列表与编辑弹窗 |
| `ui/navigation/AppRoute.kt` / `ui/app/AgentAppRoot.kt` / `AgentAppShell.kt` | 三个新路由与标题 |
| `ui/screens/settings/SettingsScreen.kt` | 预设入口 |
| `ui/components/chat/ChatStatsPopover.kt` | 用量弹窗改 GlassDropdownPopup、固定高度 |
| `ui/components/chat/AgentChatModelControls.kt` | 圆环锚点上移 12dp |

### 第三层：大块界面（升级时对照效果重放）

自绘顶栏 `EraHomeTopBar`、三页骨架、侧栏改造、会话导航、消息操作行。这些改动面广且与上游 UI 强耦合，升级时以「效果一致」为准，不追求逐行一致。

---

## 三、上游发新版时的操作流程

```bash
cd /data/eta-build/work/era-v4-fresh

# 1. 拉取上游
git fetch origin --tags

# 2. 确认新 tag 与新基线
git log --oneline -1 <new-tag>
git diff --stat v4.0.0 <new-tag> | tail -5   # 看规模

# 3. 从新 tag 建分支
git checkout -b era-v5-rebuild <new-tag>

# 4. 先搬第一层（新增文件），编译验证
#    这些文件不依赖上游内部结构，通常直接可用

# 5. 再按 PATCHES.md 逐条重放第二层锚点，每类改动编译一次

# 6. 最后对照 `ERA_CHANGELOG.md` 核对第三层界面效果

# 7. 全量自检（见第六节），通过后打 tag 发版
```

**每完成一层都要 `:app:compileReleaseKotlin` 通过再继续**，不要攒到最后一次编译——上游重构时错误会互相掩盖。

---

## 四、冲突热点（升级时优先看这里）

| 位置 | 冲突原因 | 处理 |
|---|---|---|
| `ModelConfig` 字段 | 上游新增模型能力字段 | 保留上游字段，把我们的三个预设字段追加在末尾（带默认值） |
| `RunRequest` Bundle | 手写读写，字段多 | 新字段必须**同时**加写入与读回，漏一个就静默失效（曾发生：预设整整 6 个版本没生效） |
| `AgentPromptBuilder.buildSystemMessages` | 上游会加新段落 | 预设段固定在「角色人格之后、记忆之前」 |
| `AgentLoop.run()` | 上游会调整循环结构 | 预算检查插在「拿到 toolCalls 之后、执行工具之前」 |
| `ConversationPanePanel` | 侧栏改动面大 | 以上游新版为底，重放我们的页签行/分类树/搜索 |
| `ChatStatsPopover` | 上游会加统计项 | 保留上游内容，只替换外壳为 GlassDropdownPopup + 固定高度 |
| DB schema | 上游加版本 | 我们的预设/记忆都在文件与 SharedPreferences 中，不占 DB 版本 |

---

## 五、数据兼容

- **DB**：Era 不额外加表；升级时沿用上游 Room 版本。若上游改 schema，按上游迁移处理。
- **SharedPreferences**（`eta_agent_preferences`）：
  - `agent_memory_inject_mode`：记忆注入档位（`off` / `index` / `core`）
  - 预设列表与生效快照在 DataStore（`prompt_presets_v1`、`prompt_preset_active_v1`）
- **记忆文件**：`files/memory/MEMORY.md`，纯 Markdown，按 `#`/`##` 分条，升级不需要迁移。
- **预设资源**：`assets/prompt_presets/*.json`，格式稳定（`schema: 1`）。

---

## 六、发版前自检清单

1. `:app:compileReleaseKotlin` 通过，且日志里没有新增 `e:`；
2. 预设：套用「纯聊天」→ 让它操作设备 → 应被拒绝；切回默认 → 恢复正常；
3. 记忆：档位切「关闭」→ 已有会话下一条消息不再注入；条目编辑/删除/新建各走一遍；
4. 用量弹窗：内容完整显示，压缩按钮无需滚动；
5. 通知：状态栏图标为 Era；
6. 侧栏：分类增删改移、批量长按勾选、搜索点击直达高亮；
7. 版本号与 `PATCHES.md` 同步递增；
8. 打 tag：`era-v<上游版本>-era.N`，并附 APK 快照。

---

## 七、仓库结构补充

- `PATCHES.md`：逐版改动流水账，**升级时以它为准逐条核对**；
- `ERA_CHANGELOG.md`：面向用户的功能说明；
- `ERA_UPGRADE_GUIDE.md`：本文档。
