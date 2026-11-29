package io.github.mangi.eta.ui.components.chat

// era: 输入栏模型按钮。单击弹出小列表（通道分组可折叠 + 模型 + 选中勾）。
// era: 弹窗用 GlassDropdownPopup + glassPopupAnchorRow（只登记坐标、不画锚点材质），
// era: 与 ⋯ 菜单同一套无残影范式；锚点取按钮上沿，向上展开不遮按钮。

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.mangi.eta.ui.components.GlassModelPopupItem
import io.github.mangi.eta.ui.components.ModelBrandMark
import io.github.mangi.eta.ui.components.TopLayer
import io.github.mangi.eta.ui.components.currentGlassOverlayBackdrop
import io.github.mangi.eta.ui.model.AgentModelPickerUiState
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.glassPopupAnchorRow
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** era: 小弹窗宽度：与顶栏模型胶囊的弹层同量级，够放模型名与勾选。 */
private val ModelButtonPopupWidth = 264.dp

/** era: 小弹窗最大高度：模型多时列表内滚动。 */
private val ModelButtonPopupMaxHeight = 380.dp

/**
 * era: 输入栏右侧的模型入口。
 *
 * 外观只显示当前模型 logo（与相邻按钮同尺寸）；点击弹出模型小列表：
 * 通道分组标题（点击折叠/展开）+ 模型行 + 当前选中打勾，选中即关闭。
 */
@Composable
internal fun EraModelPickerButton(
    state: AgentModelPickerUiState,
    enabled: Boolean,
    onModelSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = state.selectedModel
    val interactive = enabled && !state.isChanging && state.providerGroups.isNotEmpty()
    var showPopup by remember { mutableStateOf(false) }
    var buttonBounds by remember { mutableStateOf(Rect.Zero) }
    // 默认全部展开；折叠状态只在本次会话内保留，重开面板时重置更符合预期。
    var collapsedGroups by remember { mutableStateOf(emptySet<String>()) }
    val popupAnchor = rememberGlassPopupAnchor()
    val overlayBackdrop = currentGlassOverlayBackdrop()
    val density = LocalDensity.current
    // era: 锚点取按钮上沿上方 6dp 的一条线：弹窗向上展开，落在按钮之外，不遮挡按钮。
    val popupAnchorBounds = remember(buttonBounds, density) {
        val gap = with(density) { 6.dp.toPx() }
        Rect(buttonBounds.left, buttonBounds.top - gap, buttonBounds.right, buttonBounds.top - gap)
    }
    LaunchedEffect(interactive) {
        if (!interactive) {
            showPopup = false
            collapsedGroups = emptySet()
        }
    }

    Box(
        modifier = modifier
            .size(ChatInputActionSize)
            .glassPopupAnchorRow(popupAnchor)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = interactive,
            ) { showPopup = true }
            .onGloballyPositioned { buttonBounds = it.boundsInWindow() },
        contentAlignment = Alignment.Center,
    ) {
        ModelBrandMark(
            modelId = selected?.modelId,
            sourceType = selected?.providerSourceType,
            size = ChatInputActionIconSize,
        )
    }

    if (overlayBackdrop != null) {
        TopLayer {
            GlassDropdownPopup(
                show = showPopup && interactive,
                onDismissRequest = {
                    showPopup = false
                    collapsedGroups = emptySet()
                },
                anchorBounds = popupAnchorBounds,
                anchor = popupAnchor,
                backdrop = overlayBackdrop,
                sizing = GlassPopupSizing(
                    maxWidth = ModelButtonPopupWidth,
                    maxHeight = ModelButtonPopupMaxHeight,
                ),
                visuals = GlassPopupDefaults.visuals(),
            ) {
                state.providerGroups.forEach { group ->
                    val collapsed = group.providerId in collapsedGroups
                    ProviderGroupHeader(
                        name = group.providerName,
                        collapsed = collapsed,
                        onClick = {
                            collapsedGroups = if (collapsed) {
                                collapsedGroups - group.providerId
                            } else {
                                collapsedGroups + group.providerId
                            }
                        },
                    )
                    if (!collapsed) {
                        group.models.forEach { model ->
                            GlassModelPopupItem(
                                model = model,
                                summary = null,
                                selected = model.id == selected?.id,
                                onClick = {
                                    showPopup = false
                                    onModelSelected(model.id)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** era: 通道分组标题：点击折叠/展开，右侧箭头跟着旋转。 */
@Composable
private fun ProviderGroupHeader(
    name: String,
    collapsed: Boolean,
    onClick: () -> Unit,
) {
    val rotation by animateFloatAsState(
        targetValue = if (collapsed) -90f else 0f,
        label = "modelProviderChevron",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = name,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            modifier = Modifier
                .size(16.dp)
                .graphicsLayer { rotationZ = rotation },
            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.7f),
        )
    }
}
