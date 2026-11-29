package io.github.mangi.eta.ui.components.chat

import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.mangi.eta.R
import io.github.mangi.eta.ui.components.TopLayer
import io.github.mangi.eta.ui.components.currentGlassOverlayBackdrop
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.glassPopupAnchorRow
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.glass.More
import top.yukonga.miuix.kmp.icon.glass.Copy
import top.yukonga.miuix.kmp.icon.glass.Edit
import top.yukonga.miuix.kmp.icon.glass.VolumeUp
import top.yukonga.miuix.kmp.icon.glass.Reply
import top.yukonga.miuix.kmp.icon.glass.Refresh
import top.yukonga.miuix.kmp.icon.glass.Info
import top.yukonga.miuix.kmp.icon.glass.Delete
import top.yukonga.miuix.kmp.theme.MiuixTheme

// era: 消息 ⋯菜单（照抄 era.5 顶栏无残影范式：glassPopupAnchorRow + GlassDropdownPopup）
// 只登记锚点坐标不画锚点材质 -> 关闭无残影；锚点取按钮下沿 -> 菜单不遮按钮；
// GlassDropdownPopup 内部按 bounds 自动上/下翻转，动画为原生内置。
@Composable
internal fun MessageActionMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    canCopy: Boolean,
    canEdit: Boolean,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onRollback: () -> Unit,
    onBranch: (() -> Unit)?,
    onInfo: () -> Unit,
    onReadAloud: (() -> Unit)?,
) {
    val moreAnchor = rememberGlassPopupAnchor()
    val overlayBackdrop = currentGlassOverlayBackdrop()
    val moreLabel = stringResource(R.string.action_more)
    val tint = MiuixTheme.colorScheme.onSurfaceVariantSummary
    var moreBounds by remember { mutableStateOf(Rect.Zero) }
    val density = LocalDensity.current
    // era: 传整个按钮矩形并向四周外扩，弹窗向上/向下展开都不会盖住按钮行。
    // 之前用"按钮下沿一条线"当锚点，库向上翻转时弹窗底边贴着按钮底部，正好盖住整排按钮。
    val popupAnchorBounds = remember(moreBounds, density) {
        if (moreBounds == Rect.Zero) {
            moreBounds
        } else {
            val pad = with(density) { 4.dp.toPx() }
            Rect(
                moreBounds.left - pad,
                moreBounds.top - pad,
                moreBounds.right + pad,
                moreBounds.bottom + pad,
            )
        }
    }
    Box(
        modifier = Modifier
            .size(AnswerActionSize)
            .glassPopupAnchorRow(moreAnchor)
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClickLabel = moreLabel) { onExpandedChange(true) }
            .onGloballyPositioned { moreBounds = it.boundsInWindow() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.MoreHoriz, // era: 横排省略号
            contentDescription = moreLabel,
            modifier = Modifier.size(16.dp),
            tint = tint.copy(alpha = 0.72f),
        )
    }
    if (overlayBackdrop != null) {
        TopLayer {
            GlassDropdownPopup(
                show = expanded,
                onDismissRequest = { onExpandedChange(false) },
                anchorBounds = popupAnchorBounds,
                anchor = moreAnchor,
                backdrop = overlayBackdrop,
                sizing = GlassPopupSizing(),
                visuals = GlassPopupDefaults.visuals(),
            ) {
                if (canCopy) {
                    GlassPopupItem(text = stringResource(R.string.ui_copy_4edd1d), icon = MiuixIcons.Glass.Copy, onClick = {
                        onExpandedChange(false); onCopy()
                    })
                }
                if (canEdit) {
                    GlassPopupItem(text = stringResource(R.string.ui_edit_a7f814), icon = MiuixIcons.Glass.Edit, onClick = {
                        onExpandedChange(false); onEdit()
                    })
                }
                if (onReadAloud != null) {
                    GlassPopupItem(text = stringResource(R.string.speech_read_aloud), icon = MiuixIcons.Glass.VolumeUp, onClick = {
                        onExpandedChange(false); onReadAloud()
                    })
                }
                if (onBranch != null) {
                    GlassPopupItem(text = stringResource(R.string.conversation_branch), icon = MiuixIcons.Glass.Reply, onClick = {
                        onExpandedChange(false); onBranch()
                    })
                }
                GlassPopupItem(text = stringResource(R.string.message_action_rollback), icon = MiuixIcons.Glass.Refresh,
                    contentColor = MiuixTheme.colorScheme.error, onClick = {
                        onExpandedChange(false); onRollback()
                    })
                GlassPopupItem(text = stringResource(R.string.message_action_info), icon = MiuixIcons.Glass.Info, onClick = {
                    onExpandedChange(false); onInfo()
                })
                HorizontalDivider(
                    modifier = Modifier.padding(
                        horizontal = GlassPopupDefaults.DividerPaddingHorizontal,
                        vertical = GlassPopupDefaults.DividerPaddingVertical,
                    ),
                    thickness = GlassPopupDefaults.DividerThickness,
                )
                GlassPopupItem(text = stringResource(R.string.ui_delete_3755f5), icon = MiuixIcons.Glass.Delete,
                    contentColor = MiuixTheme.colorScheme.error, onClick = {
                        onExpandedChange(false); onDelete()
                    })
            }
        }
    }
}
