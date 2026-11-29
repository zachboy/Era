package io.github.mangi.eta.data.repository

import io.github.mangi.eta.ui.model.ConversationSearchHitUi
import io.github.mangi.eta.ui.model.conversationSearchDateLabel
import android.content.Context
import androidx.room.withTransaction
import io.github.mangi.eta.data.db.ConversationDao
import io.github.mangi.eta.data.db.EtaDatabase
import io.github.mangi.eta.data.db.openTextStream
import java.io.Reader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException

/** 只返回命中的会话标识，搜索不把未打开会话的正文带回界面状态。 */
/** era: 搜索结果：会话标识集合（用于筛选）+ 按会话聚合的命中摘要（用于显示片段）。 */
internal data class ConversationSearchResult(
    val conversationIds: Set<String>,
    val hits: Map<String, ConversationSearchHitUi>,
)

internal object ConversationSearchRepository {
    /** era: 会话里参与「消息命中」的消息类型；思考与工具输出不进结果。 */
    private val hitMessageTypes = setOf("user", "assistant")

    /** era: 全量扫描，同时产出会话集合与第一条命中的片段、日期、额外命中数。 */
    suspend fun searchHits(
        context: Context,
        query: String,
        matchingNoticeCodes: List<String>,
    ): ConversationSearchResult = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext ConversationSearchResult(emptySet(), emptyMap())
        val database = EtaDatabase.get(context.applicationContext)
        database.withTransaction {
            val dao = database.conversationDao()
            val ids = mutableSetOf<String>()
            val accumulated = LinkedHashMap<String, SearchHitAccumulator>()
            val cancellation = currentCoroutineContext()
            val keyword = query.trim()
            dao.messageSearchCursor().use { cursor ->
                while (cursor.moveToNext()) {
                    cancellation.ensureActive()
                    val type = cursor.getString(2)
                    if (type !in hitMessageTypes) continue
                    val conversationId = cursor.getString(1)
                    val messageId = cursor.getString(0)
                    val stored = cursor.getString(3)
                    val matched = dao.openTextStream("conversation_messages", messageId, "content", stored)
                        .reader(Charsets.UTF_8).use { it.containsText(keyword, cancellation::ensureActive) }
                    if (!matched) continue
                    ids += conversationId
                    val existing = accumulated[conversationId]
                    if (existing == null) {
                        val full = runCatching {
                            dao.openTextStream("conversation_messages", messageId, "content", stored)
                                .reader(Charsets.UTF_8).use { it.readText() }
                        }.getOrDefault("")
                        accumulated[conversationId] = SearchHitAccumulator(
                            messageId = messageId,
                            snippet = buildSearchSnippet(full, keyword),
                            dateLabel = conversationSearchDateLabel(cursor.getLong(8)),
                            extraCount = 0,
                        )
                    } else {
                        existing.extraCount += 1
                    }
                }
            }
            dao.searchSystemNotices(matchingNoticeCodes).forEach { ids += it }
            ConversationSearchResult(
                conversationIds = ids,
                hits = accumulated.entries.associate { (id, hit) ->
                    id to ConversationSearchHitUi(
                        conversationId = id,
                        messageId = hit.messageId,
                        snippet = hit.snippet,
                        dateLabel = hit.dateLabel,
                        extraCount = hit.extraCount,
                    )
                },
            )
        }
    }

    private data class SearchHitAccumulator(
        val messageId: String,
        val snippet: String,
        val dateLabel: String,
        var extraCount: Int,
    )

    private fun buildSearchSnippet(content: String, query: String, limit: Int = 60): String {
        val text = content.replace(Regex("""\s+"""), " ").trim()
        if (text.isEmpty()) return ""
        val keyword = query.trim()
        if (keyword.isEmpty()) return text.take(limit)
        val index = text.indexOf(keyword, ignoreCase = true)
        if (index < 0) return text.take(limit)
        val start = (index - 18).coerceAtLeast(0)
        val end = (index + keyword.length + limit - 18).coerceAtMost(text.length)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < text.length) "…" else ""
        return prefix + text.substring(start, end) + suffix
    }

    suspend fun search(context: Context, query: String, matchingNoticeCodes: List<String>): Set<String> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptySet()
        val database = EtaDatabase.get(context.applicationContext)
        database.withTransaction {
            val dao = database.conversationDao()
            // 引用与分块共享读快照；内存仅保留当前块和跨块匹配所需的后缀。
            searchMessageStreams(dao, query) + dao.searchSystemNotices(matchingNoticeCodes)
        }
    }

    private suspend fun searchMessageStreams(dao: ConversationDao, query: String): Set<String> {
        val matches = mutableSetOf<String>()
        val cancellation = currentCoroutineContext()
        dao.messageSearchCursor().use { cursor ->
            while (cursor.moveToNext()) {
                cancellation.ensureActive()
                val conversationId = cursor.getString(1)
                if (conversationId in matches) continue
                val type = cursor.getString(2)
                val contentMatches = type in textMessageTypes &&
                    dao.openTextStream("conversation_messages", cursor.getString(0), "content", cursor.getString(3))
                        .reader(Charsets.UTF_8).use { it.containsText(query, cancellation::ensureActive) }
                val detailMatches = when (type) {
                    "tool" -> (4..6).any { column -> cursor.getString(column)?.contains(query, ignoreCase = true) == true }
                    "system_notice" -> cursor.getString(6)?.contains(query, ignoreCase = true) == true
                    "tool_summary" -> toolNamesMatch(cursor.getString(7), query)
                    else -> false
                }
                if (contentMatches || detailMatches) {
                    matches += conversationId
                }
            }
        }
        return matches
    }

    private fun toolNamesMatch(stored: String, query: String): Boolean {
        val names = try { JSONArray(stored) } catch (_: JSONException) { return false }
        return (0 until names.length()).any { names.optString(it).contains(query, ignoreCase = true) }
    }

    private fun Reader.containsText(query: String, checkCancelled: () -> Unit): Boolean {
        val buffer = CharArray(DEFAULT_BUFFER_SIZE)
        var overlap = ""
        while (true) {
            checkCancelled()
            val count = read(buffer)
            if (count < 0) return false
            val candidate = overlap + String(buffer, 0, count)
            if (candidate.contains(query, ignoreCase = true)) return true
            overlap = candidate.takeLast(query.length - 1)
        }
    }

    private val textMessageTypes = setOf("user", "assistant", "thinking", "tool")
}
