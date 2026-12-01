package io.github.mangi.eta.ui.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.draw.clip
import io.github.mangi.eta.ui.model.CharacterSwitchOption
import io.github.mangi.eta.ui.components.CharacterSwitchBadge
import io.github.mangi.eta.ui.components.CharacterSwitcherPopup
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.mangi.eta.R
import io.github.mangi.eta.data.model.TtsProvider
import io.github.mangi.eta.data.repository.SpeechSettingsRepository
import io.github.mangi.eta.ui.components.CharacterAvatar
import io.github.mangi.eta.ui.components.AdaptiveTopAppBar
import io.github.mangi.eta.ui.components.EraPageTabsCapsule
import io.github.mangi.eta.ui.components.WorkspaceBrowserPanel
import io.github.mangi.eta.ui.components.ChatImagePreviewHost
import io.github.mangi.eta.ui.components.pane.ConversationSidePaneScaffold
import io.github.mangi.eta.ui.model.CategoryUi
import io.github.mangi.eta.ui.components.LocalChatImagePreviewer
import io.github.mangi.eta.ui.components.RoleplayChatUi
import io.github.mangi.eta.ui.components.TopBarBackButton
import io.github.mangi.eta.ui.components.TopBarBackdrop
import io.github.mangi.eta.ui.components.TopLayer
import io.github.mangi.eta.ui.components.captureGlassBackdrop
import io.github.mangi.eta.ui.components.currentGlassOverlayBackdrop
import io.github.mangi.eta.ui.components.progressiveTopBarBackdrop
import io.github.mangi.eta.ui.components.rememberGlassBackdrop
import io.github.mangi.eta.ui.layout.rememberIsWideScreen
import io.github.mangi.eta.ui.model.AgentModelPickerUiState
import io.github.mangi.eta.ui.model.ConversationPaneUiState
import io.github.mangi.eta.ui.model.ConversationSummaryUi
import io.github.mangi.eta.ui.navigation.AppRoute
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.GlassTransformPopup
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.glass.Computer
import top.yukonga.miuix.kmp.icon.glass.GlobalVpn
import top.yukonga.miuix.kmp.icon.glass.More
import top.yukonga.miuix.kmp.icon.glass.NewMessage
import top.yukonga.miuix.kmp.icon.glass.Sidebar
import top.yukonga.miuix.kmp.icon.glass.VolumeOff
import top.yukonga.miuix.kmp.icon.glass.VolumeUp
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import io.github.mangi.eta.ui.state.displayName
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBars
import top.yukonga.miuix.kmp.basic.IconButton
import androidx.compose.foundation.background
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.glassPopupAnchorRow
import androidx.compose.ui.platform.LocalDensity

/**
 * Agent App 统一壳层。
 *
 * - 负责全局 Scaffold、状态栏/横向安全边距、顶层工具栏。
 * - 首页工具栏只保留历史入口与溢出菜单，保持聊天舞台干净。
 * - 非首页子路由统一提供返回按钮与标题，避免每个页面各自像独立设置页。
 * - Settings 由标准二级页骨架自己提供 TopAppBar，壳层在此路由不重复绘制。
 */
@Composable
internal fun AgentAppShell(
    currentRoute: AppRoute?,
    isCurrentRoute: Boolean,
    conversationPaneState: ConversationPaneUiState?,
    isConversationPaneOpen: Boolean,
    onBack: () -> Unit,
    onOpenConversationPane: () -> Unit,
    // era: 左上角角色卡切换（按钮 + 小弹窗）
    characterSwitchOptions: List<CharacterSwitchOption> = emptyList(),
    selectedCharacterId: String? = null,
    onSelectCharacter: (String?) -> Unit = {},
    // era: 打开角色切换前刷新角色库（导入/删除后不用重启）
    onCharacterSwitcherOpen: () -> Unit = {},
    onDismissConversationPane: () -> Unit,
    onSearchConversations: (String) -> Unit,
    onNewConversation: () -> Unit,
    onOpenTerminal: () -> Unit,
    onOpenBrowser: () -> Unit,
    onSelectConversation: (String) -> Unit,
    onConversationTogglePin: (ConversationSummaryUi) -> Unit,
    onConversationRename: (ConversationSummaryUi) -> Unit,
    onConversationExport: (ConversationSummaryUi) -> Unit,
    onConversationDelete: (ConversationSummaryUi) -> Unit,
    onOpenTools: () -> Unit,
    onOpenSkills: () -> Unit,
    onOpenScheduledTasks: () -> Unit = {},
    onOpenCharacters: () -> Unit,
    onOpenPermissions: () -> Unit,
    // era: 侧栏分类/批量/排序回调
    onCategoryCreate: () -> Unit = {},
    onCategoryRename: (CategoryUi) -> Unit = {},
    onCategoryDelete: (CategoryUi) -> Unit = {},
    onSetActiveCategory: (String?) -> Unit = {},
    onMoveToCategory: (String) -> Unit = {},
    onRemoveFromCategory: (String) -> Unit = {},
    onSetBatchMode: (Boolean) -> Unit = {},
    onToggleBatchSelection: (String) -> Unit = {},
    onDeleteBatch: () -> Unit = {},
    onSetSortOrder: (Int) -> Unit = {},
    onEnterSearchView: () -> Unit = {},
    onMoveCategory: (String, Boolean) -> Unit = { _, _ -> },
    onDeleteCategoryWithChats: (CategoryUi) -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenModelProviders: () -> Unit,
    modifier: Modifier = Modifier,
    homeTitle: String? = null,
    homeCharacter: RoleplayChatUi? = null,
    homeModelPickerState: AgentModelPickerUiState? = null,
    isHomeStreaming: Boolean = false,
    hasPermissionAttention: Boolean = false,
    onHomeModelSelected: (String) -> Unit = {},
    onOpenCharacter: () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    // era: 工作区三页骨架（玻璃顶栏保留，中间胶囊承载 聊天/工作区 切换）
    var isWorkspaceOpen by remember { mutableStateOf(false) }
    var topBarInset by remember { mutableStateOf(0.dp) }
    var livePage by remember { mutableStateOf(0) }
    val openWorkspacePage: () -> Unit = { isWorkspaceOpen = true; onDismissConversationPane() }
    val openChatPage: () -> Unit = { isWorkspaceOpen = false; onDismissConversationPane() }

    val pageContent: @Composable () -> Unit = {
        // 首页顶栏高度固定，不参与折叠；未绑定顶栏的滚动行为会吞掉聊天列表的单向滑动。
        val scrollBehavior = if (currentRoute is AppRoute.Home) null else MiuixScrollBehavior()
        val pageBackdrop = rememberGlassBackdrop()
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            // era: 页面底色与顶栏/工作区统一为 surface，避免接缝处露出异色
            containerColor = MiuixTheme.colorScheme.surface,
            contentWindowInsets = WindowInsets.safeDrawing.only(
                WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
            ),
            topBar = {
                if (currentRoute !is AppRoute.Settings) {
                    AgentTopBar(
                        route = currentRoute,
                        isCurrentRoute = isCurrentRoute,
                        scrollBehavior = scrollBehavior,
                        backdrop = pageBackdrop,
                        onBack = onBack,
                        onOpenConversationPane = onOpenConversationPane,
                        characterSwitchOptions = characterSwitchOptions,
                        selectedCharacterId = selectedCharacterId,
                        onSelectCharacter = onSelectCharacter,
                        onCharacterSwitcherOpen = onCharacterSwitcherOpen,
                        onNewConversation = onNewConversation,
                        onOpenTerminal = onOpenTerminal,
                        onOpenBrowser = onOpenBrowser,
                        homeTitle = homeTitle,
                        homeCharacter = homeCharacter,
                        homeModelPickerState = homeModelPickerState,
                        isHomeStreaming = isHomeStreaming,
                        onHomeModelSelected = onHomeModelSelected,
                        onOpenCharacter = onOpenCharacter,
                        // era: 玻璃顶栏中间的 聊天/工作区 胶囊
                        activePage = livePage,
                        onOpenChat = openChatPage,
                        onOpenWorkspace = openWorkspacePage,
                    )
                }
            },
        ) { padding ->
            // era: 工作区面板从顶栏下方开始
            SideEffect { topBarInset = padding.calculateTopPadding() }
            CompositionLocalProvider(LocalGlassPageBackdrop provides pageBackdrop) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .captureGlassBackdrop(pageBackdrop)
                        .then(
                            if (scrollBehavior != null) Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
                            else Modifier,
                        ),
                ) {
                    content(padding)
                }
            }
        }
    }

    val shellContent: @Composable () -> Unit = {
        if (conversationPaneState != null && currentRoute is AppRoute.Home) {
            ConversationSidePaneScaffold(
                state = conversationPaneState,
                visible = isConversationPaneOpen,
                backHandlerEnabled = isCurrentRoute,
                onOpen = onOpenConversationPane,
                onDismiss = onDismissConversationPane,
                onSearchChange = onSearchConversations,
                onNewConversation = onNewConversation,
                onConversationSelected = onSelectConversation,
                onConversationTogglePin = onConversationTogglePin,
                onConversationRename = onConversationRename,
                onConversationExport = onConversationExport,
                onConversationDelete = onConversationDelete,
                onOpenSettings = onOpenSettings,
                onOpenModelProviders = onOpenModelProviders,
                onOpenTools = onOpenTools,
                onOpenSkills = onOpenSkills,
                onOpenScheduledTasks = onOpenScheduledTasks,
                onOpenCharacters = onOpenCharacters,
                onOpenPermissions = onOpenPermissions,
                // era: 透传侧栏分类/批量/排序回调
                onCategoryCreate = onCategoryCreate,
                onCategoryRename = onCategoryRename,
                onCategoryDelete = onCategoryDelete,
                onSetActiveCategory = onSetActiveCategory,
                onMoveToCategory = onMoveToCategory,
                onRemoveFromCategory = onRemoveFromCategory,
                onSetBatchMode = onSetBatchMode,
                onToggleBatchSelection = onToggleBatchSelection,
                onDeleteBatch = onDeleteBatch,
                onSetSortOrder = onSetSortOrder,
                onEnterSearchView = onEnterSearchView,
                onMoveCategory = onMoveCategory,
                onDeleteCategoryWithChats = onDeleteCategoryWithChats,
                // era: 三页骨架（聊天 / 工作区）
                workspaceVisible = isWorkspaceOpen,
                onWorkspaceOpen = { isWorkspaceOpen = true },
                onWorkspaceDismiss = { isWorkspaceOpen = false },
                onPageChanged = { livePage = it },
                workspaceContent = {
                    WorkspaceBrowserPanel(
                        topInset = (topBarInset - 1.dp).coerceAtLeast(0.dp),
                        onDismiss = openChatPage,
                    )
                },
                activeModelLabel = homeModelPickerState?.selectedModel?.displayName,
                hasPermissionAttention = hasPermissionAttention,
            ) {
                pageContent()
            }
        } else {
            pageContent()
        }
    }

    if (LocalChatImagePreviewer.current != null) {
        Box(modifier = modifier.fillMaxSize()) {
            shellContent()
        }
    } else {
        ChatImagePreviewHost(modifier = modifier) {
            shellContent()
        }
    }
}

@Composable
private fun AgentTopBar(
    route: AppRoute?,
    isCurrentRoute: Boolean,
    scrollBehavior: ScrollBehavior?,
    backdrop: Backdrop?,
    onBack: () -> Unit,
    onOpenConversationPane: () -> Unit,
    characterSwitchOptions: List<CharacterSwitchOption>,
    selectedCharacterId: String?,
    onSelectCharacter: (String?) -> Unit,
    onCharacterSwitcherOpen: () -> Unit,
    onNewConversation: () -> Unit,
    onOpenTerminal: () -> Unit,
    onOpenBrowser: () -> Unit,
    homeTitle: String?,
    homeCharacter: RoleplayChatUi?,
    homeModelPickerState: AgentModelPickerUiState?,
    isHomeStreaming: Boolean,
    onHomeModelSelected: (String) -> Unit,
    onOpenCharacter: () -> Unit,
    activePage: Int,
    onOpenChat: () -> Unit,
    onOpenWorkspace: () -> Unit,
) {
    val isHome = route is AppRoute.Home
    if (isHome && homeModelPickerState != null) {
        HomeTopBar(
            backdrop = backdrop,
            isCurrentRoute = isCurrentRoute,
            onOpenConversationPane = onOpenConversationPane,
            characterName = homeCharacter?.characterName,
            characterAvatarPath = homeCharacter?.avatarPath,
            characterSwitchOptions = characterSwitchOptions,
            selectedCharacterId = selectedCharacterId,
            onSelectCharacter = onSelectCharacter,
            onCharacterSwitcherOpen = onCharacterSwitcherOpen,
            onNewConversation = onNewConversation,
            onOpenTerminal = onOpenTerminal,
            onOpenBrowser = onOpenBrowser,
            activePage = activePage,
            onOpenChat = onOpenChat,
            onOpenWorkspace = onOpenWorkspace,
        )
        return
    }

    AdaptiveTopAppBar(
        title = titleForRoute(route),
        backdrop = backdrop,
        expandable = route !is AppRoute.Terminal && !rememberIsWideScreen(),
        scrollBehavior = scrollBehavior,
        navigationIcon = { TopBarBackButton(onClick = onBack) },
        actions = {},
    )
}

@Composable
private fun HomeTopBar(
    backdrop: Backdrop? = null,
    isCurrentRoute: Boolean = true,
    onOpenConversationPane: () -> Unit = {},
    characterName: String? = null,
    characterAvatarPath: String? = null,
    characterSwitchOptions: List<CharacterSwitchOption> = emptyList(),
    selectedCharacterId: String? = null,
    onSelectCharacter: (String?) -> Unit = {},
    onCharacterSwitcherOpen: () -> Unit = {},
    onNewConversation: () -> Unit = {},
    onOpenTerminal: () -> Unit = {},
    onOpenBrowser: () -> Unit = {},
    onOpenWorkspace: () -> Unit = {},
    activePage: Int = 0,
    onOpenChat: () -> Unit = {},
    centerContent: @Composable () -> Unit = {},
) {
    // era: 首页自绘顶栏（照抄 v344 era.62 EraHomeTopBar 结构）。
    // 用 Miuix IconButton + 纯色 surface，不再用 v4 的 60dp Glass bandBrush/TopBarBackdrop。
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MiuixTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.statusBars)
            .height(52.dp)
            .padding(horizontal = 12.dp),
    ) {
        // era: 左上角角色卡切换（按钮显示头像 / 名字首字；点开按钮下方的小弹窗切换）。
        var characterPopupOpen by remember { mutableStateOf(false) }
        var characterButtonBounds by remember { mutableStateOf(Rect.Zero) }
        val characterDensity = LocalDensity.current
        val characterAnchorBounds = remember(characterButtonBounds, characterDensity) {
            val gap = with(characterDensity) { 6.dp.toPx() }
            Rect(
                characterButtonBounds.left,
                characterButtonBounds.bottom + gap,
                characterButtonBounds.right,
                characterButtonBounds.bottom + gap,
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(40.dp)
                .clip(CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    onCharacterSwitcherOpen()
                    characterPopupOpen = true
                }
                .onGloballyPositioned { characterButtonBounds = it.boundsInWindow() },
            contentAlignment = Alignment.Center,
        ) {
            CharacterSwitchBadge(
                name = characterName.orEmpty(),
                avatarPath = characterAvatarPath,
                size = 28.dp,
            )
        }
        CharacterSwitcherPopup(
            show = characterPopupOpen,
            options = characterSwitchOptions,
            selectedCharacterId = selectedCharacterId,
            anchorBounds = characterAnchorBounds,
            onDismiss = { characterPopupOpen = false },
            onSelect = onSelectCharacter,
        )
        // era: 三页胶囊绝对居中（聊天 | 工作区），替代原 GlassIconButton(Computer) 工作区入口。
        EraPageTabsCapsule(
            activePage = activePage,
            onOpenChat = onOpenChat,
            onOpenWorkspace = onOpenWorkspace,
            modifier = Modifier.align(Alignment.Center),
        )
        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // era: 独立新建按钮（era.65）：40dp + 与 overflow 2dp 间距，照抄 v344 EraHomeTopBar。
            IconButton(
                onClick = onNewConversation,
                minWidth = 40.dp,
                minHeight = 40.dp,
            ) {
                Icon(
                    imageVector = MiuixIcons.Glass.NewMessage,
                    contentDescription = stringResource(R.string.action_new_conversation),
                    modifier = Modifier.size(24.dp),
                    tint = MiuixTheme.colorScheme.onSurface,
                )
            }
            Spacer(Modifier.width(2.dp))
            // era: v4 现成 overflow（新建/终端/浏览器/自动朗读全保留，COUI 版在 v4 已移除）。
            TopBarOverflowMenu(
                backdrop = backdrop,
                isCurrentRoute = isCurrentRoute,
                onNewConversation = onNewConversation,
                onOpenTerminal = onOpenTerminal,
                onOpenBrowser = onOpenBrowser,
            )
        }
    }
}

@Composable
private fun TopBarOverflowMenu(
    backdrop: Backdrop?,
    isCurrentRoute: Boolean,
    onNewConversation: () -> Unit,
    onOpenTerminal: () -> Unit,
    onOpenBrowser: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    LaunchedEffect(isCurrentRoute) {
        if (!isCurrentRoute) showMenu = false
    }
    val moreAnchor = rememberGlassPopupAnchor()
    val scope = rememberCoroutineScope()
    val speechSettings by remember { SpeechSettingsRepository.settingsFlow() }.collectAsStateWithLifecycle(initialValue = null)
    val hasSpeechPlayback = speechSettings?.let { it.tts != TtsProvider.NONE } == true
    val autoReadEnabled = speechSettings?.chatAutoSpeak == true
    val newConversationText = stringResource(R.string.action_new_conversation)
    val openTerminalText = stringResource(R.string.action_open_terminal)
    val openBrowserText = stringResource(R.string.action_open_browser)
    val autoReadText = stringResource(
        if (autoReadEnabled) R.string.speech_disable_auto_read else R.string.speech_enable_auto_read,
    )
    val overlayBackdrop = currentGlassOverlayBackdrop() ?: backdrop

    // era: ⋯ 用普通 IconButton；玻璃弹窗改由 GlassDropdownPopup 按 bounds 定位，避免锚点残影
    var moreBounds by remember { mutableStateOf(Rect.Zero) }
    val density = LocalDensity.current
    // era: 弹窗从按钮下沿展开，避免盖住按钮
    val popupAnchorBounds = remember(moreBounds, density) {
        val gap = with(density) { 6.dp.toPx() }
        Rect(moreBounds.left, moreBounds.bottom + gap, moreBounds.right, moreBounds.bottom + gap)
    }
    IconButton(
        onClick = { showMenu = true },
        modifier = Modifier
            .size(GlassTopAppBarDefaults.ButtonSize)
            // era: 只登记锚点坐标，不画锚点材质；弹窗按锚点下方定位
            .glassPopupAnchorRow(moreAnchor)
            .onGloballyPositioned { moreBounds = it.boundsInWindow() },
    ) {
        Icon(
            imageVector = MiuixIcons.Glass.More,
            modifier = Modifier.size(24.dp),
            tint = MiuixTheme.colorScheme.onSurface,
            contentDescription = stringResource(R.string.action_more),
        )
    }

    if (isCurrentRoute) {
        TopLayer {
            GlassDropdownPopup(
                show = showMenu,
                onDismissRequest = { showMenu = false },
                anchorBounds = popupAnchorBounds,
                backdrop = overlayBackdrop,
                anchor = moreAnchor,
                sizing = GlassPopupSizing(),
                visuals = GlassPopupDefaults.visuals(),
            ) {
                GlassPopupItem(
                    text = newConversationText,
                    icon = MiuixIcons.Glass.NewMessage,
                    onClick = {
                        showMenu = false
                        onNewConversation()
                    },
                )
                GlassPopupItem(
                    text = openTerminalText,
                    icon = MiuixIcons.Glass.Computer,
                    onClick = {
                        showMenu = false
                        onOpenTerminal()
                    },
                )
                GlassPopupItem(
                    text = openBrowserText,
                    icon = MiuixIcons.Glass.GlobalVpn,
                    onClick = {
                        showMenu = false
                        onOpenBrowser()
                    },
                )
                if (hasSpeechPlayback) {
                    GlassPopupItem(
                        text = autoReadText,
                        icon = if (autoReadEnabled) MiuixIcons.Glass.VolumeUp else MiuixIcons.Glass.VolumeOff,
                        onClick = {
                            showMenu = false
                            speechSettings?.let { current ->
                                scope.launch {
                                    SpeechSettingsRepository.save(current.copy(chatAutoSpeak = !current.chatAutoSpeak))
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun titleForRoute(route: AppRoute?): String = when (route) {
    is AppRoute.Home, is AppRoute.Browser -> ""
    is AppRoute.Terminal -> stringResource(R.string.route_terminal)
    is AppRoute.Tools -> stringResource(R.string.route_tools)
    is AppRoute.WebToolsSettings -> stringResource(R.string.web_tools_settings_title)
    is AppRoute.ImageGenSettings -> stringResource(R.string.image_gen_settings_title)
    is AppRoute.ImageGenGallery -> stringResource(R.string.image_gen_gallery_title)
    is AppRoute.Skills -> stringResource(R.string.route_skills)
    is AppRoute.ScheduledTasks -> stringResource(R.string.route_scheduled_tasks)
    is AppRoute.ScheduledTaskDetail -> stringResource(R.string.route_scheduled_task_detail)
    is AppRoute.ScheduledTaskEditor -> stringResource(
        if (route.taskId.isNullOrBlank()) R.string.route_scheduled_task_new else R.string.route_scheduled_task_edit,
    )
    is AppRoute.Subagents -> stringResource(R.string.ui_misc_route_subagents)
    is AppRoute.ConversationTitleSettings -> stringResource(R.string.conversation_title_settings_title)
    is AppRoute.AssistantOverlaySettings -> stringResource(R.string.assistant_overlay_settings_title)
    is AppRoute.Characters -> stringResource(R.string.conversation_dock_characters)
    is AppRoute.CharacterDetail -> stringResource(R.string.ui_misc_route_character_detail)
    is AppRoute.CharacterEditor -> stringResource(R.string.ui_misc_route_character_editor)
    is AppRoute.CharacterPersona -> stringResource(R.string.ui_misc_route_character_persona)
    is AppRoute.CharacterMemory -> stringResource(R.string.ui_misc_route_character_memory)
    is AppRoute.Permissions -> stringResource(R.string.route_permissions)
    is AppRoute.SystemEnhance -> stringResource(R.string.route_system_enhancements)
    is AppRoute.Settings -> stringResource(R.string.route_settings)
    is AppRoute.SpeechSettings -> stringResource(R.string.speech_settings_title)
    is AppRoute.SpeechRecognition -> stringResource(R.string.speech_recognition_title)
    is AppRoute.SpeechSynthesis -> stringResource(R.string.speech_synthesis_title)
    is AppRoute.SpeechOss -> stringResource(R.string.speech_oss_title)
    is AppRoute.AppearanceSettings -> stringResource(R.string.appearance_title)
    is AppRoute.DataBackup -> stringResource(R.string.data_backup_title)
    is AppRoute.Memory -> stringResource(R.string.route_memory)
    is AppRoute.UsageStats -> stringResource(R.string.ui_stats_title)
    is AppRoute.PromptPresets -> stringResource(R.string.prompt_preset_title)
    is AppRoute.PromptPresetEditor -> stringResource(R.string.prompt_preset_title)
    is AppRoute.PromptEffective -> stringResource(R.string.prompt_effective_title)
    is AppRoute.LinuxEnvironment -> stringResource(R.string.route_linux_environment)
    is AppRoute.Workspace -> stringResource(R.string.capability_workspace)
    is AppRoute.SharedFolders -> stringResource(R.string.route_shared_folders)
    is AppRoute.LinuxFiles -> stringResource(R.string.route_linux_files)
    is AppRoute.ModelProviders -> stringResource(R.string.route_model_providers)
    is AppRoute.CommunityCatalog -> stringResource(R.string.catalog_i18n_title)
    is AppRoute.CommunityCatalogProvider -> stringResource(R.string.catalog_i18n_select_models)
    is AppRoute.McpServers -> stringResource(R.string.route_mcp_servers)
    is AppRoute.McpServerDetail -> stringResource(R.string.route_mcp_server_detail)
    is AppRoute.ModelProviderDetail -> stringResource(R.string.route_provider_details)
    is AppRoute.ModelProviderNew -> stringResource(R.string.route_new_provider)
    null -> stringResource(R.string.app_name)
}
