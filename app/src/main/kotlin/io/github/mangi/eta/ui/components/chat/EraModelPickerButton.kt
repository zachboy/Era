package io.github.mangi.eta.ui.components.chat

// era: 输入栏模型按钮。只显示当前模型 logo；点击通过根层回调打开模型面板
// era: （面板本身在 AppRoot 常驻渲染，避免被底部栏高度裁剪）。

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import io.github.mangi.eta.ui.components.LocalOpenModelPicker
import io.github.mangi.eta.ui.components.ModelBrandMark
import io.github.mangi.eta.ui.model.AgentModelPickerUiState

@Composable
internal fun EraModelPickerButton(
    state: AgentModelPickerUiState,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val selected = state.selectedModel
    val interactive = enabled && !state.isChanging && state.providerGroups.isNotEmpty()
    val openModelPicker = LocalOpenModelPicker.current

    Box(
        modifier = modifier
            .size(ChatInputActionSize)
            .clip(CircleShape)
            .clickable(
                enabled = interactive,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { openModelPicker() },
        contentAlignment = Alignment.Center,
    ) {
        ModelBrandMark(
            modelId = selected?.modelId,
            sourceType = selected?.providerSourceType,
            size = ChatInputActionIconSize,
        )
    }
}
