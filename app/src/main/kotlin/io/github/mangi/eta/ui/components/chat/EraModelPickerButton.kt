package io.github.mangi.eta.ui.components.chat

// era: 输入栏模型按钮。单击弹出小列表（通道分组 + 模型 + 选中勾），
// era: 弹窗用与思考胶囊同一套原生 GlassTransformPopup，只换里面列的内容。

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.github.mangi.eta.ui.components.GlassModelPopupItem
import io.github.mangi.eta.ui.components.ModelBrandMark
import io.github.mangi.eta.ui.components.TopLayer
import io.github.mangi.eta.ui.components.currentGlassOverlayBackdrop
import io.github.mangi.eta.ui.model.AgentModelPickerUiState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.GlassTransformPopup
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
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
 * 通道分组标题 + 模型行 + 当前选中打勾，选中即关闭。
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
    val popupAnchor = rememberGlassPopupAnchor()
    LaunchedEffect(interactive) {
        if (!interactive) showPopup = false
    }

    val buttonContent: @Composable () -> Unit = {
        ModelBrandMark(
            modelId = selected?.modelId,
            sourceType = selected?.providerSourceType,
            size = ChatInputActionIconSize,
        )
    }

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(ChatInputActionSize)
                .clip(CircleShape)
                .glassPopupAnchor(anchor = popupAnchor, cornerRadius = ChatInputActionSize / 2)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = interactive,
                    onClick = { showPopup = true },
                ),
            contentAlignment = Alignment.Center,
        ) {
            buttonContent()
        }

        TopLayer {
            GlassTransformPopup(
                show = showPopup && interactive,
                onDismissRequest = { showPopup = false },
                anchor = popupAnchor,
                backdrop = currentGlassOverlayBackdrop(),
                sizing = GlassPopupSizing(
                    maxWidth = ModelButtonPopupWidth,
                    maxHeight = ModelButtonPopupMaxHeight,
                ),
                anchorContent = buttonContent,
            ) {
                state.providerGroups.forEach { group ->
                    ProviderGroupHeader(name = group.providerName)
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

/** era: 通道分组标题（只作分组标识，不带交互）。 */
@Composable
private fun ProviderGroupHeader(name: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = name,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
        )
    }
}
