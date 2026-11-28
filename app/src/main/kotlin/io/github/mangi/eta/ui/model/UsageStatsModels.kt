package io.github.mangi.eta.ui.model

import io.github.mangi.eta.data.db.UsageRecordEntity
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** 统计页的时间范围；「今天 / 7天 / 30天 / 全部」。 */
internal enum class UsageRange { TODAY, WEEK, MONTH, ALL }

/** 一段时间内的用量合计。 */
internal data class UsageTotals(
    val inputTokens: Int = 0,
    val outputTokens: Int = 0,
    val cachedTokens: Int = 0,
    val cacheWriteTokens: Int = 0,
    val reasoningTokens: Int = 0,
    val requests: Int = 0,
) {
    val totalTokens: Int get() = inputTokens + outputTokens

    /** 缓存节省 = 缓存读取（读缓存按 0.1× 计价，这里只算省下来的量）。 */
    val cacheSavedTokens: Int get() = cachedTokens

    /** 缓存命中率 = 缓存读取 ÷ 输入（输入已含缓存部分）。 */
    val cacheHitPercent: Double?
        get() = if (cachedTokens > 0 && inputTokens > 0) {
            (cachedTokens.toDouble() / inputTokens.toDouble() * 100.0).coerceIn(0.0, 100.0)
        } else {
            null
        }

    operator fun plus(other: UsageTotals): UsageTotals = UsageTotals(
        inputTokens = inputTokens + other.inputTokens,
        outputTokens = outputTokens + other.outputTokens,
        cachedTokens = cachedTokens + other.cachedTokens,
        cacheWriteTokens = cacheWriteTokens + other.cacheWriteTokens,
        reasoningTokens = reasoningTokens + other.reasoningTokens,
        requests = requests + other.requests,
    )
}

/** 单个模型在某个范围内的用量；`label` 是展示名。 */
internal data class UsageModelStat(
    val label: String,
    val totals: UsageTotals,
) {
    val tokens: Int get() = totals.totalTokens
}

/** 一天的热力图格子。 */
internal data class UsageDay(
    val date: LocalDate,
    val totals: UsageTotals,
    val models: List<UsageModelStat>,
) {
    val requests: Int get() = totals.requests
}

/** 一个月的格子集合（只包含有数据的天）。 */
internal data class UsageMonth(
    val yearMonth: YearMonth,
    val days: List<UsageDay>,
) {
    val requests: Int get() = days.sumOf { it.requests }
}

/** 统计页一次算好的全部数据。 */
internal data class UsageStatsUi(
    val months: List<UsageMonth> = emptyList(),
    val totalsByRange: Map<UsageRange, UsageTotals> = emptyMap(),
    val modelsByRange: Map<UsageRange, List<UsageModelStat>> = emptyMap(),
) {
    /** 有数据的月份，从早到晚；药丸按这个顺序排。 */
    val monthTabs: List<YearMonth> get() = months.map { it.yearMonth }

    fun totals(range: UsageRange): UsageTotals = totalsByRange[range] ?: UsageTotals()

    fun models(range: UsageRange): List<UsageModelStat> = modelsByRange[range].orEmpty()

    fun month(yearMonth: YearMonth): UsageMonth? = months.firstOrNull { it.yearMonth == yearMonth }
}

/**
 * 把 usage_records 折成统计页要的形状。
 *
 * - 热力图只列有数据的月份，每天一格；同一天的请求数决定颜色深浅。
 * - 今天 / 7天 / 30天 / 全部 四个范围各自算总量与按模型分布。
 */
internal fun buildUsageStats(
    records: List<UsageRecordEntity>,
    zone: ZoneId = ZoneId.systemDefault(),
    today: LocalDate = LocalDate.now(zone),
): UsageStatsUi {
    if (records.isEmpty()) return UsageStatsUi()

    val days = LinkedHashMap<LocalDate, MutableList<UsageRecordEntity>>()
    records.forEach { record ->
        val date = Instant.ofEpochMilli(record.createdAt).atZone(zone).toLocalDate()
        days.getOrPut(date) { ArrayList() }.add(record)
    }

    val dayStats = days.entries
        .sortedBy { it.key }
        .map { (date, dayRecords) -> buildDay(date, dayRecords) }

    val months = dayStats
        .groupBy { YearMonth.from(it.date) }
        .toSortedMap()
        .map { (yearMonth, list) -> UsageMonth(yearMonth, list) }

    val ranges = UsageRange.entries.associateWith { range ->
        val since = rangeStart(range, today)
        val rangeRecords = if (since == null) {
            records
        } else {
            records.filter { Instant.ofEpochMilli(it.createdAt).atZone(zone).toLocalDate() >= since }
        }
        buildTotals(rangeRecords) to buildModelStats(rangeRecords)
    }

    return UsageStatsUi(
        months = months,
        totalsByRange = ranges.mapValues { it.value.first },
        modelsByRange = ranges.mapValues { it.value.second },
    )
}

private fun rangeStart(range: UsageRange, today: LocalDate): LocalDate? = when (range) {
    UsageRange.TODAY -> today
    UsageRange.WEEK -> today.minusDays(6)
    UsageRange.MONTH -> today.minusDays(29)
    UsageRange.ALL -> null
}

private fun buildDay(date: LocalDate, records: List<UsageRecordEntity>): UsageDay {
    val byModel = records.groupBy { modelLabelOf(it) }
        .map { (label, list) -> UsageModelStat(label, buildTotals(list)) }
        .sortedByDescending { it.tokens }
    return UsageDay(date = date, totals = buildTotals(records), models = byModel)
}

private fun buildTotals(records: List<UsageRecordEntity>): UsageTotals {
    var input = 0
    var output = 0
    var cached = 0
    var cacheWrite = 0
    var reasoning = 0
    var requests = 0
    records.forEach { record ->
        input += record.inputTokens ?: 0
        output += record.outputTokens ?: 0
        cached += record.cachedTokens ?: 0
        cacheWrite += record.cacheWriteTokens ?: 0
        reasoning += record.reasoningTokens ?: 0
        requests += (record.requestCount ?: 1).coerceAtLeast(1)
    }
    return UsageTotals(
        inputTokens = input,
        outputTokens = output,
        cachedTokens = cached,
        cacheWriteTokens = cacheWrite,
        reasoningTokens = reasoning,
        requests = requests,
    )
}

private fun buildModelStats(records: List<UsageRecordEntity>): List<UsageModelStat> =
    records.groupBy { modelLabelOf(it) }
        .map { (label, list) -> UsageModelStat(label, buildTotals(list)) }
        .sortedByDescending { it.tokens }

private fun modelLabelOf(record: UsageRecordEntity): String =
    record.modelLabel?.takeIf { it.isNotBlank() }
        ?: record.modelId?.takeIf { it.isNotBlank() }
        ?: UNKNOWN_MODEL_LABEL

internal const val UNKNOWN_MODEL_LABEL = "未记录模型"
