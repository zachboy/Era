package io.github.mangi.eta.ui.components.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.github.mangi.eta.R
import io.github.mangi.eta.ui.model.TokenUsageUi
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * era: 消息信息面板（照 beta，居中 Dialog）。时间、字数、Token、性能，只读一屏。
 */
@Composable
internal fun MessageInfoDialog(
    content: String,
    usage: TokenUsageUi?,
    createdAt: Long = 0L,
    onDismiss: () -> Unit,
) {
    val rows = buildList {
        formatMessageTimestamp(createdAt)?.let { add(stringResource(R.string.message_info_time) to it) }
        add(stringResource(R.string.message_info_chars) to content.length.toString())
        if (usage != null) {
            val tokenParts = buildList {
                usage.inputTokens?.let { add(stringResource(R.string.message_info_input, compactStatTokens(it))) }
                usage.outputTokens?.let { add(stringResource(R.string.message_info_output, compactStatTokens(it))) }
                usage.cachedTokens?.takeIf { it > 0 }?.let { add(stringResource(R.string.message_info_cached, compactStatTokens(it))) }
            }
            if (tokenParts.isNotEmpty()) add(stringResource(R.string.message_info_tokens) to tokenParts.joinToString(" · "))
            val steps = (usage.stepCount ?: 1).coerceAtLeast(1)
            val perfParts = buildList {
                usage.ttftMs?.takeIf { it > 0L }?.let { add(stringResource(R.string.message_info_ttft, formatDur(it / steps))) }
                usage.decodeTokens?.takeIf { it > 0 }?.let { d ->
                    usage.llmMs?.takeIf { it > 0L }?.let { ms ->
                        // era: v4 无 chat_stats_tps_value，改用同包 formatTokensPerSecond
                        add("${formatTokensPerSecond(d * 1000.0 / ms)} tok/s")
                    }
                }
                usage.llmMs?.takeIf { it > 0L }?.let { add(stringResource(R.string.message_info_duration, formatDur(it))) }
            }
            if (perfParts.isNotEmpty()) add(stringResource(R.string.message_info_perf) to perfParts.joinToString(" · "))
        }
    }
    if (rows.isEmpty()) return
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(MiuixTheme.colorScheme.surfaceContainer)
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Text(
                text = stringResource(R.string.message_action_info),
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Spacer(Modifier.height(10.dp))
            rows.forEach { (label, value) ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = label,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        modifier = Modifier.width(56.dp),
                    )
                    Text(
                        text = value,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            TextButton(text = stringResource(R.string.action_close), onClick = onDismiss, modifier = Modifier.fillMaxWidth())
        }
    }
}

internal fun formatMessageTimestamp(millis: Long, now: Long = System.currentTimeMillis()): String? {
    if (millis <= 0L) return null
    val target = Calendar.getInstance().apply { timeInMillis = millis }
    val today = Calendar.getInstance().apply { timeInMillis = now }
    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis))
    val sameYear = target.get(Calendar.YEAR) == today.get(Calendar.YEAR)
    val dayDiff = if (sameYear) today.get(Calendar.DAY_OF_YEAR) - target.get(Calendar.DAY_OF_YEAR) else -1
    return when {
        sameYear && dayDiff == 0 -> time
        sameYear && dayDiff == 1 -> "昨天 $time"
        sameYear -> "${target.get(Calendar.MONTH) + 1}月${target.get(Calendar.DAY_OF_MONTH)}日 $time"
        else -> "${target.get(Calendar.YEAR)}年${target.get(Calendar.MONTH) + 1}月${target.get(Calendar.DAY_OF_MONTH)}日 $time"
    }
}

private fun formatDur(ms: Long): String {
    val s = ms / 1000.0
    return if (s < 60) String.format(Locale.US, "%.1f秒", s) else "${(s / 60).toInt()}分${(s % 60).toInt()}秒"
}

// era: 紧凑数字（照抄 ChatStatsPopover.compactStatTokens，避免跨文件 private 不可见）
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
