package io.github.mangi.eta.agent.model

/**
 * era: 拦截「没有可用工具」时模型仍写出的伪工具调用标记。
 *
 * 各家格式不同（DeepSeek 的 <||DSML||>、GLM 的 <tool_calls:...>、部分模型的
 * <tool_call:name(...)> 与 <arg_key:...>），统一按特征串识别，命中就把整段替换成一句说明，
 * 避免原始标记漏到对话里。正常 Markdown（如 <div>）不含这些特征串，不受影响。
 */
internal object AgentToolCallMarkupCleaner {
    private val markers = listOf(
        "<||dsml||",
        "</||dsml||",
        "<tool_call",
        "<tool_calls",
        "<arg_key:",
        "<arg_value:",
        "<function=",
    )

    const val BLOCKED_NOTICE = "（当前没有可用工具，已拦截一次工具调用）"

    fun containsMarkup(text: String): Boolean {
        if (text.isBlank()) return false
        val lower = text.lowercase()
        return markers.any { lower.contains(it) }
    }

    fun clean(text: String): String = if (containsMarkup(text)) BLOCKED_NOTICE else text
}
