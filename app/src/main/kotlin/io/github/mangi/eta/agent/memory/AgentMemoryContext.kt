package io.github.mangi.eta.agent.memory

import io.github.mangi.eta.config.Prefs
import io.github.mangi.eta.data.repository.AgentMemorySnapshot

internal data class AgentMemoryContext(
    val enabled: Boolean,
    val mode: String,
    val revision: String,
    val byteSize: Int,
    val coreContent: String,
    val coreTruncated: Boolean,
    val headingIndex: String,
    val coreBudgetChars: Int,
) {
    companion object {
        val DISABLED = AgentMemoryContext(
            enabled = false,
            mode = "off",
            revision = "",
            byteSize = 0,
            coreContent = "",
            coreTruncated = false,
            headingIndex = "",
            coreBudgetChars = 0,
        )
    }
}

internal object AgentMemoryContextBuilder {
    fun empty(contextWindow: Int?): AgentMemoryContext = build(
        snapshot = AgentMemorySnapshot(
            content = "",
            revision = EMPTY_SHA256,
            byteSize = 0,
            lineCount = 0,
        ),
        contextWindow = contextWindow,
    )

    fun build(
        snapshot: AgentMemorySnapshot,
        contextWindow: Int?,
        mode: String = Prefs.memoryInjectMode(),
    ): AgentMemoryContext {
        val coreBudget = coreBudgetChars(contextWindow)
        val core = if (mode == MODE_CORE) extractCore(snapshot.content) else ""
        val index = buildIndex(snapshot.content)
        return AgentMemoryContext(
            enabled = true,
            mode = mode,
            revision = snapshot.revision,
            byteSize = snapshot.byteSize,
            coreContent = core.take(coreBudget),
            coreTruncated = core.length > coreBudget,
            headingIndex = index,
            coreBudgetChars = coreBudget,
        )
    }

    /** era: 记忆索引——标题 + 行号区间 + 首行摘要，让模型知道去哪取，而不是整本读取。 */
    private fun buildIndex(content: String): String {
        if (content.isBlank()) return ""
        val lines = content.split('\n')
        val builder = StringBuilder()
        var index = 0
        while (index < lines.size && builder.length < MAX_INDEX_CHARS) {
            val heading = lines[index].trim()
            if (!HEADING.matches(heading)) {
                index++
                continue
            }
            var next = index + 1
            while (next < lines.size && !HEADING.matches(lines[next].trim())) next++
            val summary = lines.subList(index + 1, next)
                .firstOrNull { it.isNotBlank() }
                ?.trim()
                ?.trimStart('-', '·', ' ')
                ?.take(44)
                .orEmpty()
            val startLine = index + 1
            val entry = if (summary.isBlank()) {
                "- $heading（L$startLine-L$next）"
            } else {
                "- $heading（L$startLine-L$next）：$summary"
            }
            if (builder.isNotEmpty()) builder.append('\n')
            builder.append(entry.take(MAX_INDEX_CHARS - builder.length))
            index = next
        }
        return builder.toString().take(MAX_INDEX_CHARS)
    }

    fun coreBudgetChars(contextWindow: Int?): Int {
        val resolvedWindow = contextWindow?.takeIf { it > 0 } ?: DEFAULT_CONTEXT_WINDOW
        return (resolvedWindow / CONTEXT_WINDOW_DIVISOR)
            .coerceIn(MIN_CORE_CHARS, MAX_CORE_CHARS)
    }

    private fun extractCore(content: String): String {
        if (content.isEmpty()) return ""
        val lines = content.split('\n')
        val start = lines.indexOfFirst { it.trim() == CORE_HEADING }
        if (start < 0) return ""
        val end = ((start + 1) until lines.size)
            .firstOrNull { index -> lines[index].startsWith("# ") }
            ?: lines.size
        return lines.subList(start, end).joinToString("\n")
    }

    private val HEADING = Regex("^#{1,2}\\s+.+$")
    private const val CORE_HEADING = "# 核心记忆"
    /** 窗口未知时用于按比例分配记忆、世界书等注入预算的保守基准，不参与压缩判定。 */
    const val DEFAULT_CONTEXT_WINDOW = 128_000
    private const val CONTEXT_WINDOW_DIVISOR = 16
    private const val MIN_CORE_CHARS = 4_000
    private const val MAX_CORE_CHARS = 32_000
    private const val MAX_HEADING_INDEX_CHARS = 4_000
    private const val MAX_INDEX_CHARS = 3_000
    const val MODE_OFF = "off"
    const val MODE_INDEX = "index"
    const val MODE_CORE = "core"
    private const val EMPTY_SHA256 =
        "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"
}
