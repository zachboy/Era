package io.github.mangi.eta.ui.components.chat

// era: 输入栏模型按钮。单击弹出固定尺寸的小列表（通道分组可折叠 + 模型 + 选中勾）。
// era: 弹窗用 GlassDropdownPopup + glassPopupAnchorRow（只登记坐标、不画锚点材质），无残影；
// era: 锚点贴在按钮上沿，配合固定的 280dp 高度让库自动向上展开，动画原点落在按钮上。

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

/** era: 弹窗固定宽度：折叠前后不随内容伸缩。 */
private val ModelButtonPopupWidth = 220.dp

/** era: 弹窗固定高度：少于这个高度也在列表内滚动，不塌成一条。 */
private val ModelButtonPopupHeight = 280.dp

/** era: 弹窗与按钮之间的间隙。 */
private val ModelButtonPopupGap = 6.dp

/**
 * era: 输入栏右侧的模型入口。
 *
 * 外观只显示当前模型 logo（与相邻按钮同尺寸）；点击弹出固定尺寸的模型列表：
 * 通道分组标题（名称 + 模型数，可点击折叠）+ 模型行 + 当前选中打勾，选中即关闭。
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
    // 默认全部展开；关闭面板时重置。
    var collapsedGroups by remember { mutableStateOf(emptySet<String>()) }
    val popupAnchor = rememberGlassPopupAnchor()
    val overlayBackdrop = currentGlassOverlayBackdrop()
    val density = LocalDensity.current
    // era: 锚点贴在按钮上沿上方 6dp；弹窗固定 280dp 高，按钮下方放不下时库会向上展开。
    val popupAnchorBounds = remember(buttonBounds, density) {
        val gap = with(density) { ModelButtonPopupGap.toPx() }
        val lineY = buttonBounds.top - gap
        Rect(buttonBounds.left, lineY, buttonBounds.right, lineY)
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
                    minWidth = ModelButtonPopupWidth,
                    maxWidth = ModelButtonPopupWidth,
                    maxHeight = ModelButtonPopupHeight,
                ),
                visuals = GlassPopupDefaults.visuals(),
            ) {
                // era: 固定尺寸内容容器：折叠后也不塌缩，超出部分在列表内滚动。
                Column(
                    modifier = Modifier
                        .width(ModelButtonPopupWidth)
                        .height(ModelButtonPopupHeight)
                        .verticalScroll(rememberScrollState()),
                ) {
                    state.providerGroups.forEach { group ->
                        val collapsed = group.providerId in collapsedGroups
                        ProviderGroupHeader(
                            name = group.providerName,
                            modelCount = group.models.size,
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
                                    compact = true,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** era: 通道分组标题：名称 + 该通道模型数，点击折叠/展开，右侧箭头跟着旋转。 */
@Composable
private fun ProviderGroupHeader(
    name: String,
    modelCount: Int,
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
            // era: 通道标题自带一层浅底色，和下面的模型行分开层次
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.045f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(start = 10.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = name,
            fontSize = 14.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = modelCount.toString(),
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            modifier = Modifier.padding(end = 6.dp),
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
