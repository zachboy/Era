# Era

[简体中文](README.md) | **English**

Era is a customized fork of [Eta](https://github.com/Mangi-11/Eta). It keeps every upstream capability (Agent Runtime, subagents, scheduled tasks, terminal & Linux, long-term memory, Skills, MCP, image generation, roleplay) and reworks the interface with scenario-based features on top. Upstream is GPL-3.0; Era is released under the same license.

- Package: `io.github.eta.era` (independent from upstream `io.github.mangi.eta`, can coexist, data is not shared)
- Baseline: upstream `v4.0.0`
- Current version: `4.0.0-era.52`

## Differences from upstream

### Interface

- Self-drawn 52dp solid top bar with a centered "Chat / Workspace" capsule
- Redesigned sidebar: tab row, category tree with create/rename/move/delete, batch selection, sort by updated or created time
- Sidebar search: matched snippet, absolute date, tap-to-jump with a 1.6s highlight
- Conversation navigator: white handle above the input bar opens a half-screen panel, jumps exactly to the matched line
- Input bar: model button (glass popup with collapsible channel groups), reasoning chip as icon only, whole card tappable
- Character-card switcher at the top-left; message actions are "copy / retry / read aloud", the rest moved into the ⋯ menu
- Usage popover has a fixed height so everything fits without scrolling

### Features

- **Prompt presets**: four built-ins (default / coding / phone / pure chat), each = extra instruction + tool allowlist; editable, importable/exportable, optional pass-through for skills and MCP; enforced on both request and execution side
- **Indexed memory**: three injection modes (off / index only / core + index); index mode injects only titles, line ranges and summaries; entries are read and edited per `#`/`##` section
- **Local TTS**: system voice, chunked playback, rate and pitch
- **Token usage statistics**: heatmap, per-model breakdown, compact numbers
- **Effective prompt viewer**: shows system sections and tool size, with copy and JSON export

See [ERA_CHANGELOG.md](ERA_CHANGELOG.md) for the full list.

### Stability

Fixes over upstream include: preset config lost across the process boundary, missing tools in the allowlist, subagents bypassing the allowlist, tool-call markup leaking when no tools are available, notification icon branding, preset page crash, memory mode not applying, entry editing downgrading the top-level heading, entry actions overwriting unsaved drafts, and unbounded subagent runs.

## Download

- Latest: [Releases](https://github.com/zachboy/Era/releases/latest)
- Requires Android 14+. Core features work without root; root and LSPosed unlock more.

## Build

Same as upstream (Android SDK 34+, JDK):

```bash
./gradlew :app:assembleRelease
```

Output: `app/build/outputs/apk/release/`.

## Documentation

- [ERA_CHANGELOG.md](ERA_CHANGELOG.md): user-facing changes
- [ERA_UPGRADE_GUIDE.md](ERA_UPGRADE_GUIDE.md): how to rebase on a new upstream release
- [PATCHES.md](PATCHES.md): per-version change log

## Upstream & License

- Upstream: [Mangi-11/Eta](https://github.com/Mangi-11/Eta)
- License: [GPL-3.0](LICENSE). All Era changes are released under the same license.
- This repository keeps the upstream commit history for reference and merging.
