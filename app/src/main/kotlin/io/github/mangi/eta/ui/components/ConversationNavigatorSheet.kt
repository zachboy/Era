package io.github.mangi.eta.ui.components

// era: 会话导航面板。外壳用 v4 原生的 GlassBottomSheet（与模型面板同款窗口层），
// era: 拖拽跟手、遮罩、返回键回弹、点外关闭全部交给库实现，这里不自绘任何一层。

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.mangi.eta.R
import io.github.mangi.eta.ui.app.LocalAppearanceSettings
import io.github.mangi.eta.ui.model.ConversationNavEntry
import io.github.mangi.eta.ui.model.ConversationNavRole
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** era: 面板高度占窗口高度的比例；标题行、拖拽条、搜索框、底部按钮都是固定高度，余下全给列表。 */
private const val NavigatorSheetHeightFraction = 0.5f

/**
 * 会话导航面板：长会话里翻旧内容用的「目录 + 站内搜索」。
 *
 * 默认按轮次列出每一条用户提问（目录），输入关键词后列出正文命中的提问与回复；
 * 点任意一条就跳到该条消息，并落到命中那一行、给命中的词加色。
 *
 * @param messagesKey 会话消息列表本身，作为条目缓存的分组键。
 * @param onJump 目标消息 id + 本次查询词（空表示只看目录、没有命中词要标）。
 */
@Composable
internal fun ConversationNavigatorSheet(
    show: Boolean,
    messagesKey: Any?,
    latestMessageId: String?,
    onDismiss: () -> Unit,
    onJump: (String, String) -> Unit,
    entriesFor: (String) -> List<ConversationNavEntry>,
) {
    GlassBottomSheet(
        show = show,
        backdrop = currentGlassOverlayBackdrop(),
        progressiveBlur = LocalAppearanceSettings.current.progressiveBlurEnabled,
        title = stringResource(R.string.conversation_navigator_title),
        onDismissRequest = onDismiss,
        insideMargin = DpSize(0.dp, 0.dp),
    ) { innerPadding ->
        var query by remember { mutableStateOf("") }
        // 每次重新打开都从目录态开始，避免上次的搜索词留在面板里。
        LaunchedEffect(show) { if (show) query = "" }
        val entries = remember(show, query, messagesKey) {
            if (show) entriesFor(query) else emptyList()
        }
        val listState = rememberLazyListState()
        // 目录默认停在最新的那一轮——多数时候要找的是「刚才那几句」。
        LaunchedEffect(show, query) {
            if (show && query.isBlank() && entries.isNotEmpty()) {
                listState.scrollToItem(entries.lastIndex)
            }
        }
        val density = LocalDensity.current
        val sheetHeight = with(density) {
            LocalWindowInfo.current.containerSize.height.toDp()
        } * NavigatorSheetHeightFraction
        // era: GlassBottomSheet 把「拖拽条 + 居中标题」画在内容之上，内容从面板顶部开始，
        // era: 必须先让出 innerPadding 的顶部高度，否则搜索框会压住标题。其余留白仍按原样。
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(sheetHeight)
                .padding(top = innerPadding.calculateTopPadding())
                .navigationBarsPadding(),
        ) {
            InputField(
                query = query,
                onQueryChange = { query = it },
                onSearch = {},
                expanded = false,
                onExpandedChange = {},
                label = stringResource(R.string.conversation_navigator_search_hint),
                color = glassOverlayFieldBackgroundColor(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 4.dp, bottom = 6.dp),
            )
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                if (entries.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            text = if (query.isBlank()) {
                                stringResource(R.string.conversation_navigator_empty)
                            } else {
                                stringResource(R.string.conversation_navigator_no_match, query)
                            },
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 48.dp),
                        )
                    }
                }
                items(items = entries, key = { entry -> entry.messageId }) { entry ->
                    ConversationNavRow(
                        entry = entry,
                        query = query,
                        onClick = { onJump(entry.messageId, query.trim()) },
                    )
                }
            }
            if (latestMessageId != null) {
                TextButton(
                    text = stringResource(R.string.conversation_navigator_jump_latest),
                    onClick = { onJump(latestMessageId, "") },
                    minWidth = 0.dp,
                    minHeight = 34.dp,
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 12.dp),
                )
            }
        }
    }
}

/** era: 搜索命中高亮（大小写不敏感，命中片段用主题色加粗）。 */
private fun navHighlight(
    text: String,
    query: String,
    color: Color,
): AnnotatedString = buildAnnotatedString {
    if (query.isBlank()) {
        append(text)
        return@buildAnnotatedString
    }
    var start = 0
    while (true) {
        val hit = text.indexOf(query, start, ignoreCase = true)
        if (hit < 0) {
            append(text.substring(start))
            break
        }
        append(text.substring(start, hit))
        withStyle(
            SpanStyle(
                color = color,
                fontWeight = FontWeight.Bold,
            ),
        ) {
            append(text.substring(hit, hit + query.length))
        }
        start = hit + query.length
    }
}

@Composable
private fun ConversationNavRow(
    entry: ConversationNavEntry,
    query: String,
    onClick: () -> Unit,
) {
    val isPrompt = entry.role == ConversationNavRole.User
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.Top,
    ) {
        ConversationNavBadge(entry)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = navHighlight(
                    entry.text.ifBlank { stringResource(R.string.conversation_navigator_blank) },
                    query,
                    MiuixTheme.colorScheme.primary,
                ),
                style = MiuixTheme.textStyles.body2,
                color = if (isPrompt) MiuixTheme.colorScheme.onSurface else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontWeight = if (isPrompt) FontWeight.Medium else FontWeight.Normal,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            entry.detail?.takeIf { it.isNotBlank() }?.let { detail ->
                Text(
                    text = navHighlight(detail, query, MiuixTheme.colorScheme.primary),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 左侧标签：提问显示轮次号，其余显示说话方，便于在搜索命中里分清是谁说的。 */
@Composable
private fun ConversationNavBadge(entry: ConversationNavEntry) {
    val isPrompt = entry.role == ConversationNavRole.User
    val label = when {
        isPrompt && entry.turn > 0 -> entry.turn.toString()
        isPrompt -> stringResource(R.string.conversation_navigator_you)
        else -> stringResource(R.string.conversation_navigator_assistant)
    }
    Box(
        modifier = Modifier
            .height(22.dp)
            .width(if (label.length >= 3) 34.dp else 24.dp)
            .background(
                color = if (isPrompt) {
                    MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)
                } else {
                    MiuixTheme.colorScheme.surfaceContainerHigh
                },
                shape = RoundedCornerShape(7.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1,
            color = if (isPrompt) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}
