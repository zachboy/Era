package io.github.mangi.eta.ui.model

// era: 角色卡切换弹窗的列表项（只带界面需要的字段）。

import androidx.compose.runtime.Immutable

@Immutable
internal data class CharacterSwitchOption(
    val id: String,
    val name: String,
    val avatarPath: String?,
)
