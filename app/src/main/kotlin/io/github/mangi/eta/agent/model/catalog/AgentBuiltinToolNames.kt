package io.github.mangi.eta.agent.model.catalog

/**
 * era: 内置工具名快照（与「工具」设置页的目录一致，113 项）。
 *
 * 用途只是区分「内置工具」与「运行时动态注册的工具」（技能、Subagent、MCP 服务器），
 * 预设开启「允许其它工具」时，不在这份清单里的工具一律放行。
 * 新增内置工具时记得同步这里；漏加只会让该工具被当成动态工具放行，不会误拦。
 */
internal object AgentBuiltinToolNames {
    val names: Set<String> = setOf(
        // 屏幕与控件
        "observe_screen", "present_to_user", "release_gui", "tap_element", "tap_area",
        "long_press", "swipe", "scroll",
        // 文本与剪贴板
        "type_text", "wait_for_text", "press_key", "set_clipboard", "get_clipboard",
        // 应用与系统面板
        "open_system_panel", "launch_app", "open_uri", "search_apps",
        "app_usage_summary", "app_state_control", "inspect_app",
        "top_memory_apps", "top_storage_apps",
        // 网络与网页
        "web_search", "fetch_url", "browser_use",
        // 设备状态与开关
        "get_current_context", "get_current_location", "get_device_environment",
        "device_status", "get_device_state", "set_device_state",
        "get_sound_state", "set_sound_mode", "set_volume", "set_do_not_disturb",
        "set_brightness", "set_screen_timeout", "get_display_state",
        "get_flashlight", "set_flashlight", "get_hotspot", "set_hotspot",
        "network_info", "wifi_credentials", "media_control",
        "get_setting", "set_setting",
        // 日程、闹钟与计时
        "set_alarm", "list_alarms", "delete_alarm", "set_alarm_enabled", "update_alarm_time",
        "set_timer", "list_active_timers",
        "create_calendar_event", "create_calendar_events", "update_calendar_event",
        "delete_calendar_event", "read_calendar_event", "list_calendars",
        "search_calendar_events",
        // 便签、通知与个人数据
        "create_note", "read_note", "delete_note", "search_notes",
        "recent_notifications", "search_notification_history",
        "search_contacts", "search_messages", "search_call_history", "read_sms_code",
        "search_downloads", "search_files", "search_media", "search_audio",
        "search_recordings", "search_coloros_recordings", "search_recording_summaries",
        "search_system_memories", "search_saved_places", "search_personal_orders",
        "search_bills", "search_todos", "search_calendar_todos", "search_daily_events",
        "search_flights", "search_hotels", "search_trains", "search_memory_collections",
        "recent_app_activity", "search_clipboard_history", "summarize_bills",
        "read_personal_item", "read_image", "generate_image",
        "get_health_summary",
        // 记忆
        "memory_get", "memory_write", "character_memory_get", "character_memory_write",
        // 终端与文件
        "terminal", "terminal_job", "terminal_daemon", "get_logcat",
        "edit_file", "read_file", "write_file", "stat_file", "glob_files", "grep_files",
        "list_directory",
    )
}
