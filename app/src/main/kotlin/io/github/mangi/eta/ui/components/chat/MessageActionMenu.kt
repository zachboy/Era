package io.github.mangi.eta.ui.components.chat

import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.mangi.eta.R
import io.github.mangi.eta.ui.components.TopLayer
import io.github.mangi.eta.ui.components.currentGlassOverlayBackdrop
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassTransformPopup
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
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

// era: 消息 ⋯菜单（照抄 ConversationPanePanel 的 ⋯按钮 + GlassTransformPopup 原生范式）
// 弹窗锚点自动定位、按屏幕位置自动向上/向下翻转，不遮按钮，动画为原生内置动画。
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
    Box(
        modifier = Modifier
            .size(AnswerActionSize)
            .glassPopupAnchor(anchor = moreAnchor, cornerRadius = 8.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClickLabel = moreLabel) { onExpandedChange(true) },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = MiuixIcons.Glass.More,
            contentDescription = moreLabel,
            modifier = Modifier.size(16.dp).glassPopupAnchorContent(moreAnchor),
            tint = tint.copy(alpha = 0.72f),
        )
    }
    if (overlayBackdrop != null) {
        TopLayer {
            GlassTransformPopup(
                show = expanded,
                onDismissRequest = { onExpandedChange(false) },
                anchor = moreAnchor,
                backdrop = overlayBackdrop,
                anchorContent = {
                    Icon(
                        imageVector = MiuixIcons.Glass.More,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = tint,
                    )
                },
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
