package io.github.mangi.eta.ui.model

import androidx.compose.runtime.Immutable
import io.github.mangi.eta.data.repository.AgentMemoryStore

@Immutable
data class AgentMemoryUiState(
    val enabled: Boolean = true,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val draft: String = "",
    val savedContent: String = "",
    val draftBytes: Int = 0,
    val maxBytes: Int = AgentMemoryStore.MAX_FILE_BYTES,
    val coreBudgetChars: Int = 8_000,
    val entries: List<MemoryEntryUi> = emptyList(),
    val injectMode: String = "index",
    val notice: String? = null,
) {
    val hasUnsavedChanges: Boolean get() = draft != savedContent
    val canSave: Boolean
        get() = !isLoading && !isSaving && hasUnsavedChanges &&
            draftBytes <= maxBytes
}

/** era: 记忆条目——按 #/## 标题切分后的只读视图。 */
@Immutable
data class MemoryEntryUi(
    val title: String,
    val summary: String,
    val content: String,
    val bytes: Int,
    val startLine: Int,
    val endLine: Int,
)

private val MEMORY_ENTRY_HEADING = Regex("^#{1,2}\\s+.+$")

/** era: 把 MEMORY.md 切成条目，供记忆页列表展示。 */
internal fun parseMemoryEntries(content: String): List<MemoryEntryUi> {
    if (content.isBlank()) return emptyList()
    val lines = content.split('\n')
    val entries = mutableListOf<MemoryEntryUi>()
    var index = 0
    while (index < lines.size) {
        val heading = lines[index].trim()
        if (!MEMORY_ENTRY_HEADING.matches(heading)) {
            index++
            continue
        }
        var next = index + 1
        while (next < lines.size && !MEMORY_ENTRY_HEADING.matches(lines[next].trim())) next++
        val body = lines.subList(index, next).joinToString("\n")
        val summary = lines.subList(index + 1, next)
            .firstOrNull { it.isNotBlank() }
            ?.trim()
            ?.trimStart('-', '·', ' ')
            ?.take(60)
            .orEmpty()
        entries += MemoryEntryUi(
            title = heading.trimStart('#', ' ').trim(),
            summary = summary,
            content = body,
            bytes = body.toByteArray().size,
            startLine = index + 1,
            endLine = next,
        )
        index = next
    }
    return entries
}
