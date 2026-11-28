package io.github.mangi.eta.data.repository

import android.content.Context
import io.github.mangi.eta.data.db.EtaDatabase
import io.github.mangi.eta.data.db.UsageRecordEntity
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Token 用量记录的读写口。
 *
 * 写入跟着运行事件走：一次 run 的每个 round 都会带着累计用量上报，
 * 表里用 `run_id + purpose` 唯一键覆盖，所以一次 run 最终只留一条总量。
 */
internal object UsageStatsRepository {

    private val initialized = AtomicBoolean(false)

    fun init(context: Context) {
        if (initialized.compareAndSet(false, true)) {
            // 只做一次预热，真正的读写都走 Room 的单例。
            runCatching { EtaDatabase.get(context.applicationContext) }
        }
    }

    suspend fun record(
        context: Context,
        runId: String,
        purpose: String,
        conversationId: String?,
        conversationTitle: String?,
        modelId: String?,
        modelLabel: String?,
        inputTokens: Int?,
        outputTokens: Int?,
        cachedTokens: Int?,
        cacheWriteTokens: Int?,
        reasoningTokens: Int?,
        requestCount: Int?,
        durationMs: Long?,
        createdAt: Long = System.currentTimeMillis(),
    ) {
        if (runId.isBlank()) return
        val record = UsageRecordEntity(
            createdAt = createdAt,
            runId = runId,
            purpose = purpose,
            conversationId = conversationId,
            conversationTitle = conversationTitle?.take(200),
            modelId = modelId?.take(200),
            modelLabel = modelLabel?.take(200),
            inputTokens = inputTokens,
            outputTokens = outputTokens,
            cachedTokens = cachedTokens,
            cacheWriteTokens = cacheWriteTokens,
            reasoningTokens = reasoningTokens,
            requestCount = requestCount,
            durationMs = durationMs,
        )
        EtaDatabase.get(context.applicationContext).usageRecordDao().upsert(record)
    }

    suspend fun all(context: Context): List<UsageRecordEntity> =
        EtaDatabase.get(context.applicationContext).usageRecordDao().all()

    suspend fun count(context: Context): Int =
        EtaDatabase.get(context.applicationContext).usageRecordDao().count()
}
