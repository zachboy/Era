package io.github.mangi.eta.ui.screens.usage

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mangi.eta.R
import io.github.mangi.eta.data.repository.UsageStatsRepository
import io.github.mangi.eta.ui.components.ChoiceChip
import io.github.mangi.eta.ui.components.ScaffoldPage
import io.github.mangi.eta.ui.components.chat.formatExactTokenCount
import io.github.mangi.eta.ui.model.UsageDay
import io.github.mangi.eta.ui.model.UsageModelStat
import io.github.mangi.eta.ui.model.UsageMonth
import io.github.mangi.eta.ui.model.UsageRange
import io.github.mangi.eta.ui.model.UsageStatsUi
import io.github.mangi.eta.ui.model.UsageTotals
import io.github.mangi.eta.ui.model.buildUsageStats
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.window.WindowDialog
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 侧栏底部「统计」：聊天热力图 + Token 用量（今天/7天/30天/全部）+ 按模型。
 *
 * 数据只来自 `usage_records`，历史无法回溯，所以这里不假装有更早的记录。
 */
@Composable
internal fun UsageStatsScreen(onBack: () -> Unit) {
    val context = LocalContext.current.applicationContext
    var stats by remember { mutableStateOf<UsageStatsUi?>(null) }
    var range by remember { mutableStateOf(UsageRange.WEEK) }
    var selectedMonth by remember { mutableStateOf<YearMonth?>(null) }
    var detailDay by remember { mutableStateOf<UsageDay?>(null) }

    LaunchedEffect(Unit) {
        stats = withContext(Dispatchers.IO) {
            buildUsageStats(UsageStatsRepository.all(context))
        }
    }

    val months = stats?.monthTabs.orEmpty()
    val activeMonth = selectedMonth?.takeIf { it in months } ?: months.lastOrNull()

    ScaffoldPage(title = stringResource(R.string.usage_stats_title), onBack = onBack) {
        item(key = "usage-heatmap-title") {
            SmallTitle(stringResource(R.string.usage_stats_heatmap))
        }
        item(key = "usage-heatmap") {
            HeatmapSection(
                stats = stats,
                activeMonth = activeMonth,
                onSelectMonth = { selectedMonth = it },
                onSelectDay = { detailDay = it },
            )
        }
        item(key = "usage-token-title") {
            SmallTitle(stringResource(R.string.usage_stats_token_usage))
        }
        item(key = "usage-range") {
            RangeChips(current = range, onSelect = { range = it })
        }
        item(key = "usage-token-grid") {
            TokenPairGrid(totals = stats?.totals(range))
        }
        item(key = "usage-model-title") {
            SmallTitle(stringResource(R.string.usage_stats_by_model))
        }
        item(key = "usage-model-list") {
            ModelList(models = stats?.models(range).orEmpty())
        }
        item(key = "usage-note") {
            Text(
                text = stringResource(R.string.usage_stats_note),
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp)
                    .padding(top = 12.dp, bottom = 24.dp),
            )
        }
    }

    detailDay?.let { day ->
        DayDetailDialog(day = day, onDismiss = { detailDay = null })
    }
}

@Composable
private fun HeatmapSection(
    stats: UsageStatsUi?,
    activeMonth: YearMonth?,
    onSelectMonth: (YearMonth) -> Unit,
    onSelectDay: (UsageDay) -> Unit,
) {
    val months = stats?.monthTabs.orEmpty()
    Column(modifier = Modifier.fillMaxWidth()) {
        if (months.isEmpty()) {
            Text(
                text = stringResource(R.string.usage_stats_empty),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp),
            )
            return@Column
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 28.dp),
        ) {
            items(months.size) { index ->
                val month = months[index]
                ChoiceChip(
                    text = monthLabel(month),
                    selected = month == activeMonth,
                    onClick = { onSelectMonth(month) },
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        val month = activeMonth?.let { stats?.month(it) }
        if (month == null) {
            Text(
                text = stringResource(R.string.usage_stats_empty),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp),
            )
            return@Column
        }
        Card {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MonthGrid(month = month, onSelectDay = onSelectDay)
            }
        }
    }
}

/** 每月分块：1–10 / 11–20 / 21–月末，每行 10 个格子，格子里是日号。 */
@Composable
private fun MonthGrid(month: UsageMonth, onSelectDay: (UsageDay) -> Unit) {
    val byDay = remember(month) { month.days.associateBy { it.date.dayOfMonth } }
    val total = month.yearMonth.lengthOfMonth()
    val today = remember { LocalDate.now() }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        (1..total).chunked(10).forEach { week ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                week.forEach { dayOfMonth ->
                    val date = month.yearMonth.atDay(dayOfMonth)
                    val day = byDay[dayOfMonth]
                    HeatmapCell(
                        dayOfMonth = dayOfMonth,
                        requests = day?.requests ?: 0,
                        future = date.isAfter(today),
                        onClick = day?.let { clicked -> { onSelectDay(clicked) } },
                    )
                }
                // 末行不足 10 格时补占位，保证列宽与上面几行一致。
                repeat(10 - week.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun RowScope.HeatmapCell(
    dayOfMonth: Int,
    requests: Int,
    future: Boolean,
    onClick: (() -> Unit)?,
) {
    val base = MiuixTheme.colorScheme.primary
    val empty = MiuixTheme.colorScheme.surfaceContainerHigh
    val color = when {
        requests <= 0 -> empty
        requests == 1 -> base.copy(alpha = 0.28f)
        requests <= 4 -> base.copy(alpha = 0.46f)
        requests <= 9 -> base.copy(alpha = 0.64f)
        requests <= 19 -> base.copy(alpha = 0.82f)
        else -> base
    }
    val textColor = when {
        requests >= 5 -> Color.White
        future -> MiuixTheme.colorScheme.disabledOnSurface
        else -> MiuixTheme.colorScheme.onSurfaceVariantSummary
    }
    Box(
        modifier = Modifier
            .weight(1f)
            .aspectRatio(1f)
            .clip(RoundedCornerShape(7.dp))
            .background(color)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = dayOfMonth.toString(),
            style = MiuixTheme.textStyles.footnote2.copy(fontSize = 10.sp, lineHeight = 12.sp),
            color = textColor,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun RangeChips(current: UsageRange, onSelect: (UsageRange) -> Unit) {
    val ranges = listOf(
        UsageRange.TODAY to stringResource(R.string.usage_stats_range_today),
        UsageRange.WEEK to stringResource(R.string.usage_stats_range_week),
        UsageRange.MONTH to stringResource(R.string.usage_stats_range_month),
        UsageRange.ALL to stringResource(R.string.usage_stats_range_all),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ranges.forEach { (value, label) ->
            ChoiceChip(
                text = label,
                selected = value == current,
                onClick = { onSelect(value) },
            )
        }
    }
}

/** 两排四项：输入｜输出 / 缓存节省｜缓存命中率。 */
@Composable
private fun TokenPairGrid(totals: UsageTotals?) {
    val value = totals ?: UsageTotals()
    val inputShare = value.cacheHitPercent?.let { "${formatCacheHitPercent(it)}%" } ?: "--"
    Card {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            StatCell(
                label = stringResource(R.string.usage_stats_total_tokens),
                value = compactStatTokens(value.totalTokens),
                caption = stringResource(R.string.usage_stats_total_caption),
                modifier = Modifier.weight(1f),
            )
            StatCell(
                label = stringResource(R.string.usage_stats_requests),
                value = formatExactTokenCount(value.requests),
                caption = stringResource(R.string.usage_stats_requests_caption),
                modifier = Modifier.weight(1f),
            )
        }
        UsageCellDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            StatCell(
                label = stringResource(R.string.usage_stats_input),
                value = compactStatTokens(value.inputTokens),
                caption = stringResource(R.string.usage_stats_input_caption),
                modifier = Modifier.weight(1f),
            )
            StatCell(
                label = stringResource(R.string.usage_stats_output),
                value = compactStatTokens(value.outputTokens),
                caption = if (value.reasoningTokens > 0) {
                    stringResource(
                        R.string.usage_stats_output_caption_reasoning,
                        compactStatTokens(value.reasoningTokens),
                    )
                } else {
                    stringResource(R.string.usage_stats_output_caption)
                },
                modifier = Modifier.weight(1f),
            )
        }
        UsageCellDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            StatCell(
                label = stringResource(R.string.usage_stats_cache_saved),
                value = compactStatTokens(value.cacheSavedTokens),
                caption = stringResource(R.string.usage_stats_cache_read_caption, inputShare),
                modifier = Modifier.weight(1f),
            )
            StatCell(
                label = stringResource(R.string.usage_stats_cache_hit),
                value = value.cacheHitPercent?.let { "${formatCacheHitPercent(it)}%" } ?: "--",
                caption = stringResource(R.string.usage_stats_cache_hit_caption),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun UsageCellDivider() {
    HorizontalDivider(
        thickness = 0.33.dp,
        color = MiuixTheme.colorScheme.onBackground.copy(alpha = 0.1f),
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

@Composable
private fun StatCell(
    label: String,
    value: String,
    caption: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            style = MiuixTheme.textStyles.subtitle.copy(fontSize = 17.sp, lineHeight = 22.sp),
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        if (caption != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = caption,
                style = MiuixTheme.textStyles.footnote1.copy(fontSize = 11.sp, lineHeight = 15.sp),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ModelList(models: List<UsageModelStat>) {
    if (models.isEmpty()) {
        Text(
            text = stringResource(R.string.usage_stats_no_model_data),
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp),
        )
        return
    }
    val total = models.sumOf { it.tokens }.coerceAtLeast(1)
    Card {
        models.forEachIndexed { index, model ->
            if (index > 0) {
                HorizontalDivider(
                    thickness = 0.33.dp,
                    color = MiuixTheme.colorScheme.onBackground.copy(alpha = 0.1f),
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            ModelRow(model = model, total = total)
        }
    }
}

@Composable
private fun ModelRow(model: UsageModelStat, total: Int) {
    val fraction = (model.tokens.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = model.label,
                style = MiuixTheme.textStyles.body1,
                color = MiuixTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(
                    R.string.usage_stats_model_value,
                    compactStatTokens(model.tokens),
                    formatCacheHitPercent(fraction * 100.0),
                ),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(MiuixTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(2.dp)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(4.dp)
                    .background(MiuixTheme.colorScheme.primary, RoundedCornerShape(2.dp)),
            )
        }
    }
}

@Composable
private fun DayDetailDialog(day: UsageDay, onDismiss: () -> Unit) {
    val totals = day.totals
    WindowDialog(
        show = true,
        title = stringResource(
            R.string.usage_stats_day_title,
            day.date.monthValue,
            day.date.dayOfMonth,
        ),
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            DayDetailRow(
                label = stringResource(R.string.usage_stats_day_total),
                value = compactStatTokens(totals.totalTokens),
            )
            DayDetailRow(
                label = stringResource(R.string.usage_stats_day_input),
                value = stringResource(
                    R.string.usage_stats_day_input_detail,
                    compactStatTokens(totals.inputTokens),
                    compactStatTokens(totals.cachedTokens),
                    totals.cacheHitPercent?.let { "${formatCacheHitPercent(it)}%" } ?: "--",
                ),
            )
            DayDetailRow(
                label = stringResource(R.string.usage_stats_day_output),
                value = stringResource(
                    R.string.usage_stats_day_output_detail,
                    compactStatTokens(totals.outputTokens),
                    compactStatTokens(totals.reasoningTokens),
                ),
            )
            DayDetailRow(
                label = stringResource(R.string.usage_stats_day_requests),
                value = stringResource(R.string.usage_stats_requests_value, totals.requests),
            )
            if (day.models.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.usage_stats_by_model),
                    style = MiuixTheme.textStyles.footnote1,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                val dayTotal = day.models.sumOf { it.tokens }.coerceAtLeast(1)
                day.models.forEach { model ->
                    DayDetailRow(
                        label = model.label,
                        value = stringResource(
                            R.string.usage_stats_model_value,
                            compactStatTokens(model.tokens),
                            formatCacheHitPercent(model.tokens.toDouble() / dayTotal * 100.0),
                        ),
                    )
                }
            }
            DayDetailRow(
                label = stringResource(R.string.usage_stats_exact_value),
                value = stringResource(
                    R.string.usage_stats_token_value,
                    formatExactTokenCount(totals.totalTokens),
                ),
            )
            Spacer(Modifier.height(10.dp))
            TextButton(
                text = stringResource(R.string.usage_stats_close),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun DayDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun tokenValue(tokens: Int): String =
    stringResource(R.string.usage_stats_token_value, formatExactTokenCount(tokens))

private fun monthLabel(month: YearMonth): String = "${month.monthValue}月"


private fun compactStatTokens(value: Int): String {
    val absolute = kotlin.math.abs(value.toLong())
    fun trimmed(v: Double): String {
        val t = String.format(java.util.Locale.US, "%.1f", v)
        return if (t.endsWith(".0")) t.dropLast(2) else t
    }
    return when {
        absolute < 10000L -> formatExactTokenCount(value)
        absolute < 100000000L -> trimmed(value / 10000.0) + "万"
        absolute < 1000000000000L -> trimmed(value / 100000000.0) + "亿"
        else -> trimmed(value / 1000000000000.0) + "万亿"
    }
}

// era: v4 没有 ui.components.compactStatTokens，按 v344 ChatStatsPopover 原样自带；精确值仍走 formatExactTokenCount
private fun formatCacheHitPercent(percent: Double): String {
    val clamped = percent.coerceIn(0.0, 100.0)
    if (clamped >= 100.0) return "100"
    val rounded = clamped.toInt()
    if (rounded < 100) return rounded.toString()
    val oneDecimal = (clamped * 10.0).toInt() / 10.0
    return if (oneDecimal < 100.0) String.format(java.util.Locale.US, "%.1f", oneDecimal) else "99.9"
}
