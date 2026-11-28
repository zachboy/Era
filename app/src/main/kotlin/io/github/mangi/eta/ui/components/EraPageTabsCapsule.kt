package io.github.mangi.eta.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * era: 顶栏分页胶囊（聊天 | 工作区）。宽度由内容决定、居中，两边自然留白。
 * activePage: -1 侧栏（两段都不高亮）/ 0 聊天 / 1 工作区。
 */
@Composable
internal fun EraPageTabsCapsule(
    activePage: Int,
    onOpenChat: () -> Unit,
    onOpenWorkspace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = modifier
            .clip(shape)
            // era: 胶囊底板比原版(surfaceContainer #F4F5F7)深约 10 阶
            .background(scheme.surfaceContainerHigh)
            .border(0.5.dp, scheme.outline.copy(alpha = 0.22f), shape)
            .padding(3.dp),
    ) {
        CapsuleTab(
            text = "聊天",
            selected = activePage == 0,
            shape = shape,
            onClick = onOpenChat,
        )
        CapsuleTab(
            text = "工作区",
            selected = activePage == 1,
            shape = shape,
            onClick = onOpenWorkspace,
        )
    }
}

@Composable
private fun CapsuleTab(
    text: String,
    selected: Boolean,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    // era: 选中态改中性灰（去蓝色），与图2低调样式一致
    // era: 选中底比原版(≈#E0E2E7)深约 10 阶（浅色下约 #D5D7DC）；随主题走，深色模式下自动往亮处混合
    val selectedBg = lerp(scheme.outline, scheme.onSurface, 0.03f)
    val bg = if (selected) selectedBg else Color.Transparent
    val fg = if (selected) scheme.onSurface else scheme.onSurface.copy(alpha = 0.55f)
    Text(
        text = text,
        color = fg,
        fontSize = 16.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        modifier = Modifier
            .clip(shape)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}
