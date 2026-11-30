package io.github.mangi.eta.agent.model.catalog

/**
 * era: 内置工具名快照（与「工具」设置页的目录一致）。
 *
 * 用途只是区分「内置工具」与「运行时动态注册的工具」（技能、Subagent、MCP 服务器），
 * 预设开启「允许其它工具」时，不在这份清单里的工具一律放行。
 * 新增内置工具时记得同步这里；漏加只会让该工具被当成动态工具放行，不会拦截。
 */
internal object AgentBuiltinToolNames {
    val names: Set<String> = setOf(
        "observe_screen", "present_to_user", "release_gui", "tap_element", "tap_area",
        "long_press", "swipe", "scroll", "type_text", "wait_for_text", "press_key",
        "set_clipboard", "get_clipboard", "open_system_panel", "launch_app", "open_uri",
        "web_search", "fetch_url", "browser_use",
        "get_current_context", "get_current_location", "get_device_environment",
        "device_status", "get_sound_state", "media_control", "network_info", "wifi_credentials",
        "get_setting", "set_setting", "get_device_state", "set_device_state",
        "set_alarm", "list_alarms", "set_timer", "list_active_timers",
        "search_calendar_events", "search_contacts", "search_messages", "search_call_history",
        "search_notes", "search_downloads", "search_files", "search_media", "search_audio",
        "search_recordings", "search_coloros_recordings", "search_recording_summaries",
        "search_system_memories", "search_saved_places", "search_personal_orders",
        "search_notification_history", "recent_notifications", "recent_app_activity",
        "app_usage_summary", "app_state_control", "inspect_app", "top_memory_apps",
        "top_storage_apps", "summarize_bills", "read_sms_code", "search_clipboard_history",
        "search_qq_chat_images", "search_wechat_chat_images", "get_health_summary",
        "read_image", "generate_image", "read_personal_item",
        "memory_get", "memory_write", "character_memory_get", "character_memory_write",
        "terminal", "terminal_job", "terminal_daemon", "get_logcat",
        "edit_file", "read_file", "write_file", "stat_file", "glob_files", "grep_files",
        "list_directory", "search_apps",
    )
}
