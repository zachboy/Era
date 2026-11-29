package io.github.mangi.eta.ui.components

// era: 会话导航入口回调由根层提供，避免为此逐层穿 4 层函数签名。
import androidx.compose.runtime.staticCompositionLocalOf

internal val LocalOpenConversationNavigator = staticCompositionLocalOf<() -> Unit> { {} }
