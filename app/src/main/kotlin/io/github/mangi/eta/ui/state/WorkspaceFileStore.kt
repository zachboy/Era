package io.github.mangi.eta.ui.state

import android.content.Context
import android.net.Uri
import io.github.mangi.eta.agent.device.AgentFileReferenceGateway
import io.github.mangi.eta.agent.device.RootAccess
import io.github.mangi.eta.agent.terminal.files.FileToolBackend
import io.github.mangi.eta.agent.terminal.files.FileToolKind
import io.github.mangi.eta.agent.terminal.files.LocalFileToolBackend
import io.github.mangi.eta.agent.terminal.files.ShellFileToolBackend
import io.github.mangi.eta.agent.terminal.ShellProcessSupervisor
import io.github.mangi.eta.agent.terminal.TerminalPrivateStorage
import io.github.mangi.eta.agent.terminal.runOneShotShell
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal data class WorkspaceEntry(val path: String, val name: String, val directory: Boolean, val size: Long)

/** era: 浏览器内联预览的文件大小上限；超过就不读全量，交给外部应用打开。 */
internal const val WORKSPACE_PREVIEW_MAX_BYTES: Long = 2L * 1024 * 1024

internal class WorkspaceFileStore(
    context: Context,
    private val backendFor: (File) -> FileToolBackend = ::workspaceBackend,
    /** era: 指定浏览根目录；为空时沿用私有工作区。 */
    rootPath: String? = null,
) {
    private val appContext = context.applicationContext
    private val root: File = (rootPath?.let(::File)
        ?: TerminalPrivateStorage.workspace(appContext.filesDir))
        .takeIf { it.isDirectory || it.mkdirs() }
        ?.canonicalFile
        ?: throw java.io.IOException("WORKSPACE_DIRECTORY_UNAVAILABLE")
    private val backend: FileToolBackend by lazy { backendFor(root) }

    /** era: 浏览根的真实路径（面板头部显示、切换目录用）。 */
    fun rootAbsolutePath(): String = root.absolutePath

    suspend fun list(path: String): List<WorkspaceEntry> = withContext(Dispatchers.IO) {
        val directory = resolveFile(path)
        if (!directory.isDirectory) throw java.io.IOException("WORKSPACE_DIRECTORY_UNAVAILABLE")
        val children = directory.listFiles() ?: throw java.io.IOException("WORKSPACE_DIRECTORY_UNREADABLE")
        children.asSequence()
            .filter { it.isFile || it.isDirectory }
            .map { child ->
                WorkspaceEntry(
                    path = child.relativeTo(root).path,
                    name = child.name,
                    directory = child.isDirectory,
                    size = if (child.isDirectory) 0L else child.length(),
                )
            }
            .sortedWith(compareByDescending<WorkspaceEntry> { it.directory }.thenBy { it.name.lowercase() })
            .toList()
    }

    /** era: 相对路径 → 绝对路径。交给外部应用打开时用。 */
    fun absolutePath(path: String): String = resolveFile(path).absolutePath

    private fun resolveFile(path: String): File {
        val candidate = if (path.isBlank()) root else File(root, path)
        val canonical = candidate.canonicalFile
        require(canonical.toPath().startsWith(root.toPath())) { "WORKSPACE_PATH_OUTSIDE_ROOT" }
        return canonical
    }

    /** era: 读取文本用于面板内预览（java.io.File，绕开 shell 后端的大文件开销）。 */
    suspend fun readText(path: String): String = withContext(Dispatchers.IO) {
        val file = resolveFile(path)
        if (!file.isFile) throw java.io.IOException("WORKSPACE_NOT_FILE")
        if (file.length() > WORKSPACE_PREVIEW_MAX_BYTES) {
            throw java.io.IOException("WORKSPACE_FILE_TOO_LARGE")
        }
        file.readText(Charsets.UTF_8)
    }

    /** era: 按字节原样复制到 destination（二进制也不受限）。 */
    suspend fun copyTo(path: String, destination: File): Long = withContext(Dispatchers.IO) {
        val source = resolveFile(path)
        if (!source.isFile) throw java.io.IOException("WORKSPACE_NOT_FILE")
        destination.parentFile?.mkdirs()
        source.inputStream().use { input ->
            destination.outputStream().use { output -> input.copyTo(output) }
        }
        destination.length()
    }

    suspend fun importFile(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        AgentFileReferenceGateway.importDocumentUri(appContext, uri) is AgentFileReferenceGateway.Resolution.Success
    }

    suspend fun exportFile(path: String, destination: Uri) = withContext(Dispatchers.IO) {
        val backend = backendFor(root)
        val source = resolve(backend, path)
        val stat = backend.stat(source)
        check(stat.kind == FileToolKind.FILE) { "WORKSPACE_NOT_FILE" }
        val output = appContext.contentResolver.openOutputStream(destination, "wt")
            ?: throw java.io.IOException("EXPORT_UNAVAILABLE")
        output.use {
            val file = File(source)
            if (file.canRead()) {
                file.inputStream().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                    }
                }
            } else {
                var offset = 0L
                while (offset < stat.sizeBytes) {
                    ensureActive()
                    val bytes = backend.readBytes(source, offset, 16 * 1024)
                    check(bytes.isNotEmpty()) { "WORKSPACE_FILE_CHANGED" }
                    output.write(bytes)
                    offset += bytes.size
                }
            }
        }
    }

    private fun resolve(backend: FileToolBackend, path: String): String = backend.resolve(path).also {
        require(File(it).toPath().startsWith(root.toPath())) { "WORKSPACE_PATH_OUTSIDE_ROOT" }
    }
}

private fun workspaceBackend(root: File): FileToolBackend {
    if (!RootAccess.isGranted) return LocalFileToolBackend(root)
    val supervisor = ShellProcessSupervisor()
    return ShellFileToolBackend("android", "root", root.path, root.path) { command, input, limit ->
        runOneShotShell(supervisor, "root", command, timeoutSeconds = 20, stdin = input, maxOutputBytes = limit)
    }
}
