package io.github.mangi.eta.ui.components

import android.content.Context
import android.content.Intent
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import io.github.mangi.eta.R
import io.github.mangi.eta.agent.terminal.ShellProcessSupervisor
import io.github.mangi.eta.agent.terminal.TerminalRuntime
import io.github.mangi.eta.agent.terminal.runOneShotShell
import io.github.mangi.eta.ui.state.WorkspaceEntry
import io.github.mangi.eta.ui.state.WorkspaceFileStore
import io.github.mangi.eta.ui.markdown.MarkdownTone
import io.github.mangi.eta.ui.markdown.StaticMarkdown
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * era: 工作区文件浏览器面板。
 *
 * 移植自 beta 的 WorkspaceBrowserSheet，去掉 Era 没有的依赖（新手引导 PaneHintBar / tourAnchor、
 * ImagePreviewOverlay、MarkdownFileDialog）；预览改为面板内自绘：
 * - Markdown 走 Era 自己的 StaticMarkdown；
 * - 其它文本按等宽纯文本显示；
 * - 图片与二进制仍交给外部应用（优先 MT 管理器）。
 *
 * 位置与形态照 beta：从顶栏下方开始（[topInset]），顶部 20dp 圆角，铺满剩余空间。
 */
@Composable
internal fun WorkspaceBrowserPanel(
    topInset: Dp,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences(WORKSPACE_BROWSER_PREFS, Context.MODE_PRIVATE)
    }
    var rootPath by remember {
        mutableStateOf(
            prefs.getString(KEY_ROOT, TerminalRuntime.ROOT_WORKSPACE_PATH)
                ?: TerminalRuntime.ROOT_WORKSPACE_PATH,
        )
    }
    val store = remember(context.applicationContext, rootPath) {
        WorkspaceFileStore(context, rootPath = rootPath)
    }
    val scope = rememberCoroutineScope()

    var pickerOpen by remember { mutableStateOf(false) }
    var savedPaths by remember { mutableStateOf(readSavedPaths(prefs)) }
    var expanded by remember { mutableStateOf<Set<String>>(emptySet()) }
    var rootEntries by remember { mutableStateOf<List<WorkspaceEntry>?>(null) }
    var rows by remember { mutableStateOf<List<TreeRow>>(emptyList()) }
    var revision by remember { mutableIntStateOf(0) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<FilePreview?>(null) }

    fun switchRoot(place: String) {
        rootPath = place
        prefs.edit().putString(KEY_ROOT, place).apply()
        pickerOpen = false
        expanded = emptySet()
        // 切根必须重读：revision 触发根目录重列，refreshTick 触发整棵树重算。
        revision++
        refreshTick++
    }

    fun announce(text: String) {
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }

    fun openExternal(relativePath: String) {
        scope.launch {
            loading = true
            val error = openFileExternal(context, store, relativePath)
            loading = false
            if (error != null) announce(errorText(context, error))
        }
    }

    LaunchedEffect(revision, refreshTick, rootPath) {
        expanded = emptySet()
        rootEntries = try {
            store.list("")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }
    }

    LaunchedEffect(rootEntries, expanded, revision, refreshTick) {
        val base = rootEntries
        val snapshot = expanded
        rows = if (base == null) {
            emptyList()
        } else {
            withContext(Dispatchers.IO) { flattenTree(store, base, snapshot) }
        }
    }

    val backState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = backState,
        isBackEnabled = true,
        onBackCompleted = {
            if (preview != null) preview = null else onDismiss()
        },
    )

    Box(modifier = modifier.fillMaxSize().padding(top = topInset)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(MiuixTheme.colorScheme.surface),
        ) {
            // 面板自己的头：当前根路径 + 上一级 + 刷新 + 在 MT 中打开。
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 4.dp, top = 12.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = rootPath,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { pickerOpen = !pickerOpen },
                )
                val parentDir = remember(rootPath) { File(rootPath).parentFile }
                IconButton(
                    onClick = { parentDir?.let { switchRoot(it.absolutePath) } },
                    enabled = parentDir != null,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = stringResource(R.string.workspace_browser_up),
                        modifier = Modifier.size(20.dp),
                        tint = if (parentDir == null) {
                            MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.4f)
                        } else {
                            MiuixTheme.colorScheme.onSurfaceVariantSummary
                        },
                    )
                }
                IconButton(onClick = { refreshTick++ }) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.workspace_browser_refresh),
                        modifier = Modifier.size(20.dp),
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                IconButton(
                    onClick = {
                        scope.launch {
                            val error = openFolderExternal(context, rootPath)
                            if (error != null) announce(errorText(context, error))
                        }
                    },
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = stringResource(R.string.workspace_browser_open_in_mt),
                        modifier = Modifier.size(20.dp),
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }

            if (pickerOpen) {
                RootPicker(
                    rootPath = rootPath,
                    savedPaths = savedPaths,
                    onPick = { place -> if (place != rootPath) switchRoot(place) else pickerOpen = false },
                    onForget = { place ->
                        savedPaths = savedPaths - place
                        writeSavedPaths(prefs, savedPaths)
                    },
                    onSave = { place ->
                        savedPaths = (savedPaths - place) + place
                        writeSavedPaths(prefs, savedPaths)
                        switchRoot(place)
                    },
                    onAnnounce = { announce(it) },
                )
            }

            val current = rootEntries
            when {
                current == null -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) { InfiniteProgressIndicator(size = 24.dp) }

                rows.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.workspace_browser_empty),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }

                else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(rows, key = { it.path }) { row ->
                        WorkspaceTreeRow(
                            row = row,
                            expanded = row.path in expanded,
                            onOpenWith = { openExternal(row.path) },
                            onClick = {
                                if (row.entry.directory) {
                                    expanded = if (row.path in expanded) {
                                        expanded - row.path
                                    } else {
                                        expanded + row.path
                                    }
                                } else if (isReadableText(row.entry.name)) {
                                    loading = true
                                    scope.launch {
                                        val result = runCatching { store.readText(row.path) }
                                        loading = false
                                        val text = result.getOrNull()
                                        when {
                                            text != null -> preview = FilePreview(row.path, text)
                                            result.exceptionOrNull()?.message == "WORKSPACE_FILE_TOO_LARGE" -> {
                                                announce(context.getString(R.string.workspace_browser_too_large))
                                                openExternal(row.path)
                                            }
                                            else -> announce(context.getString(R.string.workspace_browser_read_failed))
                                        }
                                    }
                                } else {
                                    openExternal(row.path)
                                }
                            },
                        )
                    }
                }
            }
        }

        if (loading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MiuixTheme.colorScheme.surface.copy(alpha = 0.4f)),
                contentAlignment = Alignment.Center,
            ) { InfiniteProgressIndicator(size = 28.dp) }
        }

        preview?.let { current ->
            WorkspaceFilePreview(
                preview = current,
                onClose = { preview = null },
                onOpenExternal = { openExternal(current.path) },
            )
        }
    }
}

private data class FilePreview(val path: String, val text: String)

private data class TreeRow(val path: String, val entry: WorkspaceEntry, val depth: Int)

/** 把已展开的目录递归读出来，扁平化成可见行。 */
private suspend fun flattenTree(
    store: WorkspaceFileStore,
    entries: List<WorkspaceEntry>,
    expanded: Set<String>,
): List<TreeRow> {
    val out = mutableListOf<TreeRow>()
    suspend fun walk(list: List<WorkspaceEntry>, depth: Int) {
        list.forEach { entry ->
            out += TreeRow(entry.path, entry, depth)
            if (entry.directory && entry.path in expanded) {
                val children = try {
                    store.list(entry.path)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    emptyList()
                }
                walk(children, depth + 1)
            }
        }
    }
    walk(entries, 0)
    return out
}

@Composable
private fun RootPicker(
    rootPath: String,
    savedPaths: List<String>,
    onPick: (String) -> Unit,
    onForget: (String) -> Unit,
    onSave: (String) -> Unit,
    onAnnounce: (String) -> Unit,
) {
    val context = LocalContext.current
    var manual by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
    ) {
        DEFAULT_ROOTS.forEach { place ->
            RootPickerRow(
                text = place,
                selected = place == rootPath,
                onClick = { onPick(place) },
            )
        }
        savedPaths.forEach { place ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    RootPickerRow(
                        text = place,
                        selected = place == rootPath,
                        onClick = { onPick(place) },
                    )
                }
                Text(
                    text = "\u2715",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier
                        .clickable { onForget(place) }
                        .padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                if (manual.isEmpty()) {
                    Text(
                        text = stringResource(R.string.workspace_browser_manual_hint),
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = manual,
                    onValueChange = { manual = it },
                    singleLine = true,
                    textStyle = MiuixTheme.textStyles.footnote1.copy(
                        color = MiuixTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Text(
                text = stringResource(R.string.workspace_browser_save),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(start = 10.dp)
                    .clickable {
                        val target = manual.trim().trimEnd('/').ifEmpty { "/" }
                        if (File(target).isDirectory) {
                            onSave(target)
                            manual = ""
                        } else {
                            onAnnounce(context.getString(R.string.workspace_browser_manual_invalid, target))
                        }
                    },
            )
        }
    }
}

@Composable
private fun RootPickerRow(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = text,
        style = MiuixTheme.textStyles.footnote1,
        color = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
    )
}

@Composable
private fun WorkspaceTreeRow(
    row: TreeRow,
    expanded: Boolean,
    onClick: () -> Unit,
    onOpenWith: () -> Unit,
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = (12 + row.depth * 18).dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val icon: ImageVector = when {
            // 展开时换成「打开的文件夹」：形态本身变化，比只改颜色更像状态切换。
            row.entry.directory && expanded -> Icons.Outlined.FolderOpen
            row.entry.directory -> Icons.Outlined.Folder
            isMarkdown(row.entry.name) -> Icons.Rounded.Description
            else -> Icons.AutoMirrored.Rounded.InsertDriveFile
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = if (row.entry.directory) {
                MiuixTheme.colorScheme.primary
            } else {
                MiuixTheme.colorScheme.onSurfaceVariantSummary
            },
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = row.entry.name,
                style = MiuixTheme.textStyles.body1,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val summary = when {
                row.entry.directory -> null
                isMarkdown(row.entry.name) -> stringResource(
                    R.string.workspace_browser_markdown_summary,
                    Formatter.formatShortFileSize(context, row.entry.size),
                )
                else -> stringResource(
                    R.string.workspace_browser_binary_summary,
                    Formatter.formatShortFileSize(context, row.entry.size),
                )
            }
            if (summary != null) {
                Text(
                    text = summary,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (row.entry.directory) {
            // 未展开朝左、展开朝下：起点 -90°，收起态才不会看着像朝上。
            val arrowRotation by animateFloatAsState(
                targetValue = if (expanded) 0f else -90f,
                animationSpec = tween(220, easing = FastOutSlowInEasing),
                label = "tree-arrow",
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = stringResource(
                    if (expanded) R.string.workspace_browser_collapse else R.string.workspace_browser_expand,
                ),
                modifier = Modifier.size(22.dp).rotate(arrowRotation),
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        } else {
            IconButton(onClick = onOpenWith) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = stringResource(R.string.workspace_browser_open_with),
                    modifier = Modifier.size(18.dp),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun WorkspaceFilePreview(
    preview: FilePreview,
    onClose: () -> Unit,
    onOpenExternal: () -> Unit,
) {
    val name = preview.path.substringAfterLast('/')
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 4.dp, top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = name,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onOpenExternal) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = stringResource(R.string.workspace_browser_open_with),
                    modifier = Modifier.size(20.dp),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Text(
                text = stringResource(R.string.workspace_browser_close),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable(onClick = onClose)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
        )
        val scroll = rememberScrollState()
        if (isMarkdown(name)) {
            StaticMarkdown(
                content = preview.text,
                tone = MarkdownTone.Answer,
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            )
        } else {
            Text(
                text = preview.text,
                style = MiuixTheme.textStyles.footnote1.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                ),
                color = MiuixTheme.colorScheme.onSurface,
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
    }
}

// ---------------------------------------------------------------- 打开方式

/** MT2 管理器 canary 通道（用户装的这个）。 */
private const val MT_PACKAGE_CANARY = "bin.mt.plus.canary"

/** MT2 管理器正式版。 */
private const val MT_PACKAGE_STABLE = "bin.mt.plus"

private const val WORKSPACE_BROWSER_PREFS = "workspace_browser"
private const val KEY_ROOT = "root"
private const val KEY_SAVED = "saved"

private val DEFAULT_ROOTS = listOf(
    TerminalRuntime.ROOT_WORKSPACE_PATH,
    "/sdcard/Download",
    "/sdcard",
)

private fun readSavedPaths(prefs: android.content.SharedPreferences): List<String> =
    prefs.getString(KEY_SAVED, null)
        ?.split('\n')
        ?.filter { it.isNotBlank() }
        ?: emptyList()

private fun writeSavedPaths(prefs: android.content.SharedPreferences, paths: List<String>) {
    prefs.edit().putString(KEY_SAVED, paths.joinToString("\n")).apply()
}

private fun installed(context: Context, pkg: String): Boolean =
    runCatching { context.packageManager.getPackageInfo(pkg, 0) }.isSuccess

private fun mtPackage(context: Context): String? =
    listOf(MT_PACKAGE_CANARY, MT_PACKAGE_STABLE).firstOrNull { installed(context, it) }

private fun runShell(command: String) = runOneShotShell(
    ShellProcessSupervisor(),
    "root",
    command,
    timeoutSeconds = 10,
)

private fun errorText(context: Context, code: String): String = when (code) {
    "MT_NOT_INSTALLED" -> context.getString(R.string.workspace_browser_mt_missing)
    else -> context.getString(R.string.workspace_browser_mt_failed)
}

/**
 * 把工作区里的文件交给外部应用。
 *
 * 两条路，按目标应用有没有 root 能力区分：
 * 1. MT2 管理器：它有 root，能直接读真实路径，所以把 file:// 真实路径交给它，不复制；
 *    file:// 在 app 进程里发会撞 FileUriExposedException，所以由 root shell 发 am start。
 * 2. 其他应用：读不到工作区原路径，只能复制进 cache 再给 content:// URI。
 *
 * MIME 一律用通配类型：MT2 注册的是 text / image / audio / video / application 这类静态类型，
 * 给精确 mime 反而匹配不上。
 *
 * @return null 表示已交付；否则是要显示给用户的原因
 */
private suspend fun openFileExternal(
    context: Context,
    store: WorkspaceFileStore,
    relativePath: String,
): String? = withContext(Dispatchers.IO) {
    val realPath = store.absolutePath(relativePath)
    val mt = mtPackage(context)
    if (mt != null) {
        val command = "am start -a android.intent.action.VIEW " +
            "-d 'file://$realPath' -t '*/*' -p '$mt'"
        val result = runCatching { runShell(command) }.getOrNull()
        if (result != null && result.exitCode == 0) return@withContext null
    }
    val uri = stageToCache(context, store, relativePath) ?: return@withContext "STAGE_FAILED"
    if (mt != null) {
        val mtIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            setPackage(mt)
        }
        if (runCatching { context.startActivity(mtIntent) }.isSuccess) return@withContext null
    }
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "*/*")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(intent, null).apply {
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    if (runCatching { context.startActivity(chooser) }.isSuccess) null else "LAUNCH_FAILED"
}

/** 把当前根目录交给 MT 打开（面板头部的按钮）。 */
private suspend fun openFolderExternal(context: Context, dirPath: String): String? =
    withContext(Dispatchers.IO) {
        val mt = mtPackage(context) ?: return@withContext "MT_NOT_INSTALLED"
        val command = "am start -a android.intent.action.VIEW " +
            "-d 'file://$dirPath' -t '*/*' -p '$mt'"
        val result = runCatching { runShell(command) }.getOrNull()
        if (result != null && result.exitCode == 0) null else "LAUNCH_FAILED"
    }

/**
 * 按字节把文件复制进 cacheDir/shared_docs，再经 FileProvider 拿到 content URI。
 *
 * 只给「没有 root 的目标应用」用；用 copyTo 而不是 readText——后者强制 UTF-8 解码
 * 且受 2 MB 预览上限约束，APK / 图片 / 压缩包会被误判成读取失败。
 */
private suspend fun stageToCache(
    context: Context,
    store: WorkspaceFileStore,
    relativePath: String,
): android.net.Uri? = withContext(Dispatchers.IO) {
    val name = relativePath.substringAfterLast('/')
    val dir = File(context.cacheDir, "shared_docs").apply { mkdirs() }
    val staged = File(dir, "$name-${System.currentTimeMillis()}")
    val copied = runCatching { store.copyTo(relativePath, staged) }
    if (copied.isFailure) {
        staged.delete()
        return@withContext null
    }
    val uri = runCatching {
        androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            staged,
        )
    }
    if (uri.isFailure) {
        staged.delete()
        return@withContext null
    }
    uri.getOrNull()
}

private fun isMarkdown(name: String): Boolean =
    name.endsWith(".md", ignoreCase = true) || name.endsWith(".markdown", ignoreCase = true)

/** 能当纯文本直接读的扩展名：这些不值得为了一次预览去调外部编辑器。 */
private val READABLE_TEXT_SUFFIXES = setOf(
    "md", "markdown", "txt", "text", "log",
    "json", "jsonl", "ndjson", "xml", "yaml", "yml", "toml", "ini", "conf", "cfg", "properties",
    "csv", "tsv", "env", "gitignore", "gradle", "kts", "pro",
    "kt", "java", "py", "js", "ts", "tsx", "jsx", "sh", "bash", "ps1", "bat", "zsh",
    "html", "htm", "css", "scss", "sql", "patch", "diff", "lua", "rs", "go", "c", "h", "cpp", "hpp",
)

private fun isReadableText(name: String): Boolean {
    if (isMarkdown(name)) return true
    val dot = name.lastIndexOf('.')
    if (dot <= 0 || dot == name.lastIndex) return false
    return name.substring(dot + 1).lowercase() in READABLE_TEXT_SUFFIXES
}
