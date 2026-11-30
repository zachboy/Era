package io.github.mangi.eta.ui.components

// era: 角色卡切换小弹窗：挂在左上角角色按钮下方，固定尺寸、原生 GlassDropdownPopup（无残影）。

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mangi.eta.R
import io.github.mangi.eta.ui.components.TopLayer
import io.github.mangi.eta.ui.model.CharacterSwitchOption
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** era: 小弹窗固定宽度。 */
private val CharacterPopupWidth = 208.dp

/** era: 小弹窗最大高度，角色多时内部滚动。 */
private val CharacterPopupMaxHeight = 320.dp

/**
 * era: 角色卡切换小弹窗。
 *
 * @param anchorBounds 顶栏角色按钮的下沿（弹窗从按钮下方展开）。
 */
@Composable
internal fun CharacterSwitcherPopup(
    show: Boolean,
    options: List<CharacterSwitchOption>,
    selectedCharacterId: String?,
    anchorBounds: Rect,
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit,
) {
    val backdrop = currentGlassOverlayBackdrop()
    if (backdrop == null) return
    TopLayer {
    GlassDropdownPopup(
        show = show,
        onDismissRequest = onDismiss,
        anchorBounds = anchorBounds,
        backdrop = backdrop,
        sizing = GlassPopupSizing(
            minWidth = CharacterPopupWidth,
            maxWidth = CharacterPopupWidth,
            maxHeight = CharacterPopupMaxHeight,
        ),
        visuals = GlassPopupDefaults.visuals(),
    ) {
        Column(
            modifier = Modifier
                .width(CharacterPopupWidth)
                // era: popup 按内容高度测量（无限约束），滚动容器必须先给出高度上限
                .heightIn(max = CharacterPopupMaxHeight - 8.dp)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 4.dp),
        ) {
            CharacterSwitchRow(
                name = stringResource(R.string.character_switch_none),
                avatarPath = null,
                selected = selectedCharacterId == null,
                onClick = {
                    onSelect(null)
                    onDismiss()
                },
            )
            options.forEach { option ->
                CharacterSwitchRow(
                    name = option.name,
                    avatarPath = option.avatarPath,
                    selected = option.id == selectedCharacterId,
                    onClick = {
                        onSelect(option.id)
                        onDismiss()
                    },
                )
            }
        }
    }
    }
}

@Composable
private fun CharacterSwitchRow(
    name: String,
    avatarPath: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val accent = MiuixTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 1.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CharacterSwitchBadge(name = name, avatarPath = avatarPath)
        Spacer(Modifier.width(10.dp))
        Text(
            text = name,
            style = MiuixTheme.textStyles.body2.copy(
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            ),
            color = if (selected) accent else MiuixTheme.colorScheme.onSurfaceContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = accent,
            )
        }
    }
}

/** era: 有头像用头像，没有头像用名字首字。 */
@Composable
internal fun CharacterSwitchBadge(
    name: String,
    avatarPath: String?,
    size: androidx.compose.ui.unit.Dp = 26.dp,
) {
    if (avatarPath != null) {
        CharacterAvatar(
            name = name,
            avatarPath = avatarPath,
            size = size,
            shape = CircleShape,
        )
    } else if (name.isBlank()) {
        // era: 普通对话没有名字，用一个人形图标代表。
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(MiuixTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                modifier = Modifier.size(size * 0.62f),
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    } else {
        // era: 首字徽标——字号跟着徽标尺寸走，主文字色 + 加粗，避免看起来像装饰。
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(MiuixTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = name.take(1),
                fontSize = (size.value * 0.52f).sp,
                lineHeight = (size.value * 0.6f).sp,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}
