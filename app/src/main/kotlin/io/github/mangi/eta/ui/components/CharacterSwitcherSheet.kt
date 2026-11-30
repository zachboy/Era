package io.github.mangi.eta.ui.components

// era: 角色卡切换面板：只负责把角色绑到当前会话（不提供角色库入口，角色库在侧栏卡片里）。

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.mangi.eta.R
import io.github.mangi.eta.agent.roleplay.CharacterProfile
import io.github.mangi.eta.ui.app.LocalAppearanceSettings
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val CharacterSheetHeightFraction = 0.5f

/**
 * era: 角色卡切换面板。
 *
 * 第一行是「普通对话」（不绑定角色），其后是角色卡列表；当前绑定的那条打勾。
 * 选中即回调，由调用方负责绑定当前会话。
 */
@Composable
internal fun CharacterSwitcherSheet(
    show: Boolean,
    characters: List<CharacterProfile>,
    selectedCharacterId: String?,
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit,
) {
    GlassBottomSheet(
        show = show,
        backdrop = currentGlassOverlayBackdrop(),
        progressiveBlur = LocalAppearanceSettings.current.progressiveBlurEnabled,
        onDismissRequest = onDismiss,
        insideMargin = DpSize(0.dp, 0.dp),
    ) { _ ->
        val density = LocalDensity.current
        val sheetHeight = with(density) {
            LocalWindowInfo.current.containerSize.height.toDp()
        } * CharacterSheetHeightFraction
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(sheetHeight)
                .navigationBarsPadding(),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                item(key = "none") {
                    CharacterSwitchRow(
                        name = stringResource(R.string.character_switch_none),
                        avatarPath = null,
                        selected = selectedCharacterId == null,
                        onClick = {
                            onSelect(null)
                            onDismiss()
                        },
                    )
                }
                items(items = characters, key = { it.id }) { profile ->
                    CharacterSwitchRow(
                        name = profile.card.name.ifBlank { profile.id },
                        avatarPath = profile.avatarPath,
                        selected = profile.id == selectedCharacterId,
                        onClick = {
                            onSelect(profile.id)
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
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (avatarPath != null) {
            CharacterAvatar(
                name = name,
                avatarPath = avatarPath,
                size = 36.dp,
                shape = CircleShape,
            )
        } else {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = name.take(1),
                    style = MiuixTheme.textStyles.body1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = name,
            style = MiuixTheme.textStyles.body1.copy(fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal),
            color = if (selected) accent else MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = accent,
            )
        }
    }
}
