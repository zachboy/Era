package io.github.mangi.eta.ui.markdown

// era: 跳转高亮 / 命中行定位的公共通道。
// era: 消息列表在跳转期间注入查询词与坐标上报回调；markdown 块与纯文本消息共用同一套坐标口径。

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** era: 本条消息要标出的查询词；非跳转目标的普通渲染为 null。 */
internal val LocalMarkdownJumpQuery = compositionLocalOf<String?> { null }

/** era: 命中行位置上报；参数是命中行左端在窗口根坐标系里的 y（px）。 */
internal val LocalMarkdownJumpLineSink = compositionLocalOf<((Float) -> Unit)?> { null }

/** era: 当前文档里命中的那一段文本；由 [MarkdownContent] 自己算出后向下传递。 */
internal val LocalMarkdownHitFocus = compositionLocalOf<MarkdownHitFocus?> { null }

/** era: markdown 文档里命中的那一段文本。 */
@Immutable
internal class MarkdownHitFocus(
    val blockOffset: Int,
    val charIndex: Int,
    val length: Int,
)

/** era: 命中词底色；与消息卡片的临时高亮同色系，只是更集中在一句话上。 */
@Composable
internal fun markdownJumpHighlightColor(): Color =
    MiuixTheme.colorScheme.primary.copy(alpha = 0.22f)

/**
 * era: 按阅读顺序找出文档里第一处正文命中。
 *
 * 与导航条目同一口径：只有可见文本参与，思考/工具不在文档里，不用处理。
 */
internal fun findMarkdownHit(blocks: List<MarkdownBlock>, query: String): MarkdownHitFocus? {
    for (block in blocks) {
        when (block) {
            is MarkdownTextBlock -> {
                val index = block.text.text.indexOf(query, ignoreCase = true)
                if (index >= 0) return MarkdownHitFocus(block.offset, index, query.length)
            }
            is MarkdownQuote -> findMarkdownHit(block.blocks, query)?.let { return it }
            is MarkdownAlert -> findMarkdownHit(block.blocks, query)?.let { return it }
            is MarkdownList -> {
                for (item in block.items) {
                    findMarkdownHit(item.blocks, query)?.let { return it }
                }
            }
            is MarkdownTable -> {
                for (cell in block.header) {
                    val index = cell.text.text.indexOf(query, ignoreCase = true)
                    if (index >= 0) return MarkdownHitFocus(cell.offset, index, query.length)
                }
                for (row in block.rows) {
                    for (cell in row) {
                        val index = cell.text.text.indexOf(query, ignoreCase = true)
                        if (index >= 0) return MarkdownHitFocus(cell.offset, index, query.length)
                    }
                }
            }
            else -> Unit
        }
    }
    return null
}

/** era: 只给命中词叠一层底色，文字内容与其余样式保持原样。 */
internal fun highlightMarkdownHit(
    text: AnnotatedString,
    hit: MarkdownHitFocus,
    color: Color,
): AnnotatedString {
    val start = hit.charIndex.coerceIn(0, text.length)
    val end = (start + hit.length).coerceAtMost(text.length)
    if (start >= end) return text
    return buildAnnotatedString {
        append(text)
        addStyle(SpanStyle(background = color), start, end)
    }
}

/**
 * era: 纯文本消息（用户提问、非 markdown 回复）的命中高亮 + 命中行定位。
 *
 * 与 markdown 块共用 [LocalMarkdownJumpQuery] / [LocalMarkdownJumpLineSink]：
 * 只有跳转目标消息会被注入查询词，其余消息走原来的渲染路径，不做任何额外计算。
 */
@Composable
internal fun JumpHighlightedText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    val lineSink = LocalMarkdownJumpLineSink.current
    val query = LocalMarkdownJumpQuery.current?.takeIf { it.isNotBlank() }
    val hitIndex = remember(text, query) {
        if (query == null) -1 else text.indexOf(query, ignoreCase = true)
    }
    // 只有跳转目标消息、且正文里确实命中时才做额外工作，其余消息与改动前一致。
    val trackedQuery = query?.takeIf { lineSink != null && hitIndex >= 0 }
    val highlightColor = markdownJumpHighlightColor()
    val display = remember(text, trackedQuery, hitIndex, highlightColor) {
        if (trackedQuery == null) {
            AnnotatedString(text)
        } else {
            val start = hitIndex.coerceAtMost(text.length)
            val end = (hitIndex + trackedQuery.length).coerceAtMost(text.length)
            buildAnnotatedString {
                append(text)
                if (start < end) addStyle(SpanStyle(background = highlightColor), start, end)
            }
        }
    }
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    if (trackedQuery != null && lineSink != null) {
        LaunchedEffect(coords, layout) {
            val coordinates = coords ?: return@LaunchedEffect
            val textLayout = layout ?: return@LaunchedEffect
            val line = textLayout.getLineForOffset(
                hitIndex.coerceIn(0, textLayout.layoutInput.text.length),
            )
            lineSink(coordinates.localToRoot(Offset(0f, textLayout.getLineTop(line))).y)
        }
    }
    Text(
        text = display,
        style = style,
        color = color,
        softWrap = softWrap,
        maxLines = maxLines,
        overflow = overflow,
        modifier = modifier.then(
            if (trackedQuery != null) {
                Modifier.onGloballyPositioned { if (coords == null) coords = it }
            } else {
                Modifier
            },
        ),
        onTextLayout = { result -> if (trackedQuery != null && layout == null) layout = result },
    )
}
