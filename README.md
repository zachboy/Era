# Era

**简体中文** | [English](README_EN.md)

Era 是基于 [Eta](https://github.com/Mangi-11/Eta) 的定制分支，保留上游全部能力（Agent Runtime、Subagent、定时任务、终端与 Linux、长期记忆、Skills、MCP、生图、角色陪伴），并在此基础上重做界面、补充场景化功能。上游采用 GPL-3.0，Era 同样以 GPL-3.0 发布。

- 包名：`io.github.eta.era`（与上游 `io.github.mangi.eta` 独立，可共存，数据互不相通）
- 基线：上游 `v4.0.0`
- 当前版本：`4.0.0-era.52`

## 与上游的差异

### 界面

- 首页自绘 52dp 纯白顶栏，中间为「聊天 / 工作区」胶囊页签
- 侧栏改版：页签行、分类树增删改移、批量选择、按更新时间/创建时间排序
- 侧栏搜索：命中片段 + 绝对日期 + 点击直达并高亮 1.6 秒
- 会话导航：输入框上方小白条打开半屏面板，跳转精确到命中行
- 输入栏：模型按钮（玻璃小弹窗，通道分组可折叠）、思考档位仅图标、整块可点
- 左上角角色卡切换；消息操作行「复制 / 刷新 / 朗读」，其余收进 ⋯ 菜单
- 用量弹窗固定高度，内容一次显示完

### 功能

- **提示词预设**：4 条内置（默认 / 编码 / 手机 / 纯聊天），每条 = 追加指令 + 工具白名单；支持编辑、导入导出、按需放行技能与 MCP；请求侧过滤 + 执行侧兜底
- **记忆索引化**：注入档位三选（关闭 / 仅索引 / 核心+索引），仅索引时只带「标题 + 行号 + 摘要」；按 `#`/`##` 分条读取与编辑
- **本地 TTS 朗读**：系统语音、分块播放、语速音调
- **Token 用量统计页**：热力图、按模型、紧凑数字
- **当前生效提示词**：分段展示系统提示与工具体积，可复制与导出

完整说明见 [ERA_CHANGELOG.md](ERA_CHANGELOG.md)。

### 稳定性

相对上游修复了：预设配置跨进程丢失、工具白名单漏项、子智能体绕过白名单、无工具时漏出调用标记、通知图标品牌、预设页崩溃、记忆档位不生效、编辑破坏一级标题、条目操作覆盖草稿、子任务无上限等问题。

## 下载

- 最新版本：[Releases](https://github.com/zachboy/Era/releases/latest)
- 系统要求：Android 14+；基础功能免 Root，Root 与 LSPosed 可解锁更多能力

## 构建

与上游一致，需要 Android SDK 34+ 与 JDK：

```bash
./gradlew :app:assembleRelease
```

产物位于 `app/build/outputs/apk/release/`。

## 文档

- [ERA_CHANGELOG.md](ERA_CHANGELOG.md)：面向使用者的更新说明
- [ERA_UPGRADE_GUIDE.md](ERA_UPGRADE_GUIDE.md)：上游发新版时的对接流程（改动分层、冲突热点、自检清单）
- [PATCHES.md](PATCHES.md)：逐版改动流水

## 上游与许可

- 上游项目：[Mangi-11/Eta](https://github.com/Mangi-11/Eta)
- 许可证：[GPL-3.0](LICENSE)，Era 的所有改动同样以 GPL-3.0 开源
- 本仓库保留了上游的提交历史，便于对照与合并
