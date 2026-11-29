package io.github.mangi.eta.ui.model

import androidx.compose.runtime.Immutable

@Immutable
data class ConversationPaneUiState(
    val conversations: List<ConversationSummaryUi>,
    val selectedConversationId: String?,
    val searchQuery: String,
    // era: 用户自建分类列表（按 sort_order 排好）
    val categories: List<CategoryUi> = emptyList(),
    // era: 当前筛选的分类；null 表示全部
    val activeCategoryId: String? = null,
    // era: 批量选择模式
    val batchMode: Boolean = false,
    // era: 批量模式下已选中的会话 id
    val selectedBatchIds: Set<String> = emptySet(),
    // era: 排序方式：0=置顶+更新时间，其它=创建时间
    val sortOrder: Int = 0,
    // era: 搜索时按会话聚合的命中摘要；非搜索态为空
    val searchHits: Map<String, ConversationSearchHitUi> = emptyMap(),
)

// era: 侧栏分类的一行
@Immutable
data class CategoryUi(
    val id: String,
    val name: String,
    val sortOrder: Long,
)

/**
 * era: 一条会话的搜索命中摘要。
 * 同一会话只出现一次，指向「第一条命中的消息」；extraCount 表示除它之外还命中几条。
 */
@Immutable
data class ConversationSearchHitUi(
    val conversationId: String,
    val messageId: String,
    /** 命中处前后各留一段上下文，空白折叠成单空格。 */
    val snippet: String,
    /** 命中消息的绝对日期：11月18日。 */
    val dateLabel: String,
    val extraCount: Int = 0,
)

/** era: 搜索结果的日期标记：11月18日。 */
internal fun conversationSearchDateLabel(timestampMillis: Long): String {
    if (timestampMillis <= 0L) return ""
    val date = java.time.Instant.ofEpochMilli(timestampMillis)
        .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    return "${date.monthValue}月${date.dayOfMonth}日"
}

@Immutable
data class ConversationSummaryUi(
    val id: String,
    val title: String,
    val preview: String,
    val timeLabel: String,
    val updatedAtMillis: Long = 0L,
    // era: 创建时间，供「按创建时间」排序
    val createdAtMillis: Long = 0L,
    // era: 所属分类；null 表示未归类
    val categoryId: String? = null,
    // era: 搜索命中片段（由搜索 UI 填充）
    val matchSnippet: String? = null,
    val mode: ConversationModeUi,
    val isPinned: Boolean = false,
    val isActiveRun: Boolean = false,
    val runStatus: String? = null,
    val characterName: String? = null,
    val characterAvatarPath: String? = null,
)

@Immutable
enum class ConversationModeUi {
    Chat,
    PhoneAgent,
    Terminal,
    Automation,
}
