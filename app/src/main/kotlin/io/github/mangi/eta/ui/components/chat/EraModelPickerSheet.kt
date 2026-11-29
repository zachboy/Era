package io.github.mangi.eta.ui.components.chat

// era: 输入栏模型面板（根层常驻渲染）。外壳用 v4 原生 GlassBottomSheet，
// era: 内容直接复用设置页同一套 ModelPickerSheetContent（搜索、服务商分组、选中态）。

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.mangi.eta.ui.app.LocalAppearanceSettings
import io.github.mangi.eta.ui.components.ModelPickerSheetContent
import io.github.mangi.eta.ui.components.currentGlassOverlayBackdrop
import io.github.mangi.eta.ui.model.AgentModelPickerUiState
import top.yukonga.miuix.kmp.glass.GlassBottomSheet

/**
 * era: 模型选择面板。只由 [show] 控制显隐（不包 if），保证库的进出动画正常。
 */
@Composable
internal fun EraModelPickerSheet(
    show: Boolean,
    state: AgentModelPickerUiState,
    onDismiss: () -> Unit,
    onModelSelected: (String) -> Unit,
) {
    // 每次重新打开都换一个 session，清掉上次的搜索词与服务商筛选。
    var session by remember { mutableIntStateOf(0) }
    LaunchedEffect(show) {
        if (show) session += 1
    }
    GlassBottomSheet(
        show = show,
        backdrop = currentGlassOverlayBackdrop(),
        progressiveBlur = LocalAppearanceSettings.current.progressiveBlurEnabled,
        onDismissRequest = onDismiss,
        insideMargin = DpSize(0.dp, 0.dp),
    ) { _ ->
        key(session) {
            ModelPickerSheetContent(
                pickerState = state,
                selectedModelId = state.selectedModel?.id,
                followOption = null,
                onSelectModel = { modelId ->
                    onDismiss()
                    if (modelId != null) onModelSelected(modelId)
                },
            )
        }
    }
}
