package io.github.mangi.eta.ui.model

// era: 会话导航条目构造（照抄旧 v4 的纯逻辑；搜索范围收窄为用户正文 + 助手回复正文）

import androidx.compose.runtime.Immutable
import io.github.mangi.eta.agent.model.AgentFileReferencePromptCodec

/** 会话导航条目对应的说话方，仅用于列表左侧标签。 */
internal enum class ConversationNavRole {
    User,
    Assistant,
}

/**
 * 会话导航面板的一行。
 *
 * @property turn 该消息所属的轮次（用户第几次提问，从 1 开始）。
 * @property detail 目录模式下补一行该轮回复的摘要，方便扫读；搜索模式下为 null。
 */
@Immutable
internal data class ConversationNavEntry(
    val messageId: String,
    val turn: Int,
    val role: ConversationNavRole,
    val text: String,
    val detail: String? = null,
)

/** 目录模式下摘要的长度：手机上一行放不下整段，太长反而看不出区别。 */
private const val NavOutlineSnippetChars = 120

/** 搜索模式下命中片段的长度：命中点前后各留一点上下文。 */
private const val NavSearchSnippetChars = 140

/**
 * era: 只有这两类文本参与导航搜索：用户提问正文、助手回复正文。
 * 思考过程、工具调用、系统通知一律不参与，也不出现在结果里。
 * 用户消息里的 @文件引用只按正文参与匹配，文件名与路径不算正文。
 */
private fun AgentChatMessageUi.navSearchableText(): String? = when (this) {
    is UserMessageUi -> AgentFileReferencePromptCodec.parse(content).request
    is AgentMessageUi -> content
    else -> null
}

/**
 * 构造会话导航条目。
 *
 * - [query] 为空时只列每轮的用户提问，干的就是「目录」这件事；
 * - [query] 非空时列出正文命中的用户提问与助手回复，点一条就跳过去。
 */
internal fun AgentChatHomeUiState.navEntries(query: String): List<ConversationNavEntry> {
    val trimmed = query.trim()
    val entries = ArrayList<ConversationNavEntry>()
    var turn = 0
    messages.forEachIndexed { index, message ->
        if (message is UserMessageUi) turn += 1
        val text = message.navSearchableText()
        if (trimmed.isEmpty()) {
            if (message is UserMessageUi) {
                entries += ConversationNavEntry(
                    messageId = message.id,
                    turn = turn,
                    role = ConversationNavRole.User,
                    text = navSnippet(text.orEmpty(), query = null, limit = NavOutlineSnippetChars),
                    detail = navReplyPreview(messages, index),
                )
            }
            return@forEachIndexed
        }
        if (text == null || !text.contains(trimmed, ignoreCase = true)) return@forEachIndexed
        entries += ConversationNavEntry(
            messageId = message.id,
            turn = turn,
            role = if (message is UserMessageUi) ConversationNavRole.User else ConversationNavRole.Assistant,
            text = navSnippet(text, query = trimmed, limit = NavSearchSnippetChars),
        )
    }
    return entries
}

/** 用户提问下面的那一行：这一轮助手最先说了什么。 */
private fun navReplyPreview(messages: List<AgentChatMessageUi>, fromIndex: Int): String? {
    for (index in fromIndex + 1 until messages.size) {
        val next = messages[index]
        if (next is UserMessageUi) return null
        if (next is AgentMessageUi) {
            val preview = navSnippet(next.content, query = null, limit = NavOutlineSnippetChars)
            if (preview.isNotBlank()) return preview
        }
    }
    return null
}

/** 压平换行与多余空白，命中时以命中点为中心截一段。 */
private fun navSnippet(text: String, query: String?, limit: Int): String {
    val flat = text.replace('\n', ' ').replace("\r", " ").replace(Regex("\\s{2,}"), " ").trim()
    if (flat.isEmpty()) return ""
    val needle = query?.takeIf { it.isNotBlank() } ?: return flat.take(limit)
    val hit = flat.indexOf(needle, ignoreCase = true)
    if (hit < 0) return flat.take(limit)
    val start = (hit - limit / 4).coerceAtLeast(0)
    val end = (hit + needle.length + limit / 2).coerceAtMost(flat.length)
    val head = if (start > 0) "…" else ""
    val tail = if (end < flat.length) "…" else ""
    return head + flat.substring(start, end) + tail
}
