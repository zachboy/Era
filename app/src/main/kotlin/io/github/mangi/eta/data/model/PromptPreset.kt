package io.github.mangi.eta.data.model

import kotlinx.serialization.Serializable

/**
 * era: 提示词预设 —— 一段追加到系统提示词末尾的指令 + 可选工具白名单。
 *
 * [allowedTools] 为 null 表示不限制工具；为空列表表示一个工具都不给（纯聊天）。
 * 预设只描述"模板"，真正生效的是 [ActivePromptPreset] 快照（套用即复制）。
 */
@Serializable
data class PromptPreset(
    val name: String,
    val description: String = "",
    val instruction: String = "",
    val allowedTools: List<String>? = null,
    val includeDynamicTools: Boolean = false,
    val builtin: Boolean = false,
    val createdAt: Long = 0L,
) {
    val usesAllTools: Boolean get() = allowedTools == null
    val toolCount: Int get() = allowedTools?.size ?: 0
    val charCount: Int get() = instruction.length
    val isDefault: Boolean get() = name.isBlank()

    fun sanitized(): PromptPreset = copy(
        name = name.trim().take(MAX_NAME_CHARS),
        description = description.trim().take(MAX_DESCRIPTION_CHARS),
        instruction = instruction.take(MAX_INSTRUCTION_CHARS),
        allowedTools = allowedTools?.map { it.trim() }?.filter { it.isNotEmpty() }?.distinct(),
    )

    companion object {
        const val MAX_NAME_CHARS = 60
        const val MAX_DESCRIPTION_CHARS = 280
        const val MAX_INSTRUCTION_CHARS = 20_000
        const val MAX_PACKAGE_BYTES = 256 * 1024
        const val MAX_CUSTOM_PRESETS = 30
    }
}

/** era: 当前生效的预设快照；version 每次套用/重置自增，便于界面提示。 */
@Serializable
data class ActivePromptPreset(
    val name: String = "",
    val instruction: String = "",
    val allowedTools: List<String>? = null,
    val includeDynamicTools: Boolean = false,
    val appliedAt: Long = 0L,
    val version: Int = 0,
) {
    val isDefault: Boolean
        get() = name.isBlank() && instruction.isBlank() && allowedTools == null
    val usesAllTools: Boolean get() = allowedTools == null
    val toolCount: Int get() = allowedTools?.size ?: 0
}
