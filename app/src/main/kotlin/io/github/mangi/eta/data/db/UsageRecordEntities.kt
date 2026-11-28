package io.github.mangi.eta.data.db

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

/**
 * 一次 run 的用量记录（统计页的唯一数据源）。
 *
 * `run_id + purpose` 唯一：run 内的每个 round 都会上报累计用量，
 * 用 REPLACE 覆盖同一条，最后留下的就是这次 run 的总量，不会越写越多。
 */
@Entity(
    tableName = "usage_records",
    indices = [
        Index(value = ["created_at"]),
        Index(value = ["model_id"]),
        Index(value = ["run_id", "purpose"], unique = true),
    ],
)
internal data class UsageRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "run_id") val runId: String = "",
    /** 请求来源：chat / compaction / reply_rewrite / transcript_refine / comparison。 */
    val purpose: String = "CHAT",
    @ColumnInfo(name = "conversation_id") val conversationId: String? = null,
    @ColumnInfo(name = "conversation_title") val conversationTitle: String? = null,
    @ColumnInfo(name = "model_id") val modelId: String? = null,
    @ColumnInfo(name = "model_label") val modelLabel: String? = null,
    /** 输入（含缓存命中部分）。 */
    @ColumnInfo(name = "input_tokens") val inputTokens: Int? = null,
    @ColumnInfo(name = "output_tokens") val outputTokens: Int? = null,
    @ColumnInfo(name = "cached_tokens") val cachedTokens: Int? = null,
    @ColumnInfo(name = "cache_write_tokens") val cacheWriteTokens: Int? = null,
    @ColumnInfo(name = "reasoning_tokens") val reasoningTokens: Int? = null,
    @ColumnInfo(name = "request_count") val requestCount: Int? = null,
    @ColumnInfo(name = "duration_ms") val durationMs: Long? = null,
)

@Dao
internal interface UsageRecordDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: UsageRecordEntity): Long

    @Query("SELECT * FROM usage_records ORDER BY created_at ASC")
    suspend fun all(): List<UsageRecordEntity>

    @Query("SELECT * FROM usage_records WHERE created_at >= :sinceMillis ORDER BY created_at ASC")
    suspend fun since(sinceMillis: Long): List<UsageRecordEntity>

    @Query("SELECT COUNT(*) FROM usage_records")
    suspend fun count(): Int

    @Query("SELECT MIN(created_at) FROM usage_records")
    suspend fun earliest(): Long?
}
