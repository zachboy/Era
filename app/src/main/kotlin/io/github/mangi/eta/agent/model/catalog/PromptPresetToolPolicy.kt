package io.github.mangi.eta.agent.model.catalog

import org.json.JSONArray

/**
 * era: 提示词预设的工具策略 —— 请求侧过滤与执行侧兜底共用同一套判断。
 *
 * [allowed] 为 null 表示不限制；否则只保留白名单内的工具。
 * [includeDynamic] 为 true 时，不在 [AgentBuiltinToolNames] 里的工具（技能 / Subagent / MCP）一律放行。
 */
internal object PromptPresetToolPolicy {
    fun allows(name: String, allowed: Collection<String>?, includeDynamic: Boolean): Boolean {
        if (allowed == null) return true
        if (name in allowed) return true
        return includeDynamic && name !in AgentBuiltinToolNames.names
    }

    fun filter(tools: JSONArray, allowed: List<String>?, includeDynamic: Boolean): JSONArray {
        if (allowed == null) return tools
        val filtered = JSONArray()
        for (index in 0 until tools.length()) {
            val tool = tools.optJSONObject(index) ?: continue
            val name = tool.optJSONObject("function")?.optString("name").orEmpty()
            if (allows(name, allowed, includeDynamic)) filtered.put(tool)
        }
        return filtered
    }
}
