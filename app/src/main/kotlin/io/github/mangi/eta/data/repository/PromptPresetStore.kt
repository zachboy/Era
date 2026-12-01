package io.github.mangi.eta.data.repository

import android.content.Context
import io.github.mangi.eta.data.datastore.SettingsDataStore
import io.github.mangi.eta.data.model.ActivePromptPreset
import io.github.mangi.eta.data.model.PromptPreset
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * era: 提示词预设的读写、套用与导入导出。
 *
 * 内置预设放在 assets/prompt_presets 下的 json，用户自定义存在 DataStore；
 * 套用 = 复制一份快照，之后改预设不会影响已生效的配置。
 */
internal object PromptPresetStore {
    private const val ASSET_DIR = "prompt_presets"
    private val ASSET_FILES = listOf("coding.json", "phone.json", "pure_chat.json")
    private const val ZIP_ENTRY = "preset.json"

    fun customFlow(): Flow<List<PromptPreset>> = SettingsDataStore.promptPresetsFlow()

    fun activeFlow(): Flow<ActivePromptPreset> = SettingsDataStore.activePromptPresetFlow()

    suspend fun active(): ActivePromptPreset = SettingsDataStore.activePromptPreset()

    suspend fun custom(): List<PromptPreset> = SettingsDataStore.promptPresets()

    /** 系统默认永远排第一：不改提示词、不限制工具。 */
    fun defaultPreset(): PromptPreset = PromptPreset(
        name = "",
        description = "",
        instruction = "",
        allowedTools = null,
        builtin = true,
    )

    suspend fun builtins(context: Context): List<PromptPreset> {
        val result = mutableListOf(defaultPreset())
        ASSET_FILES.forEach { file ->
            val raw = runCatching {
                context.assets.open("$ASSET_DIR/$file").bufferedReader().use { it.readText() }
            }.getOrNull() ?: return@forEach
            decodeText(raw)?.let { preset -> result += preset.copy(builtin = true) }
        }
        return result
    }

    suspend fun apply(preset: PromptPreset) {
        val previous = SettingsDataStore.activePromptPreset()
        SettingsDataStore.setActivePromptPreset(
            ActivePromptPreset(
                name = preset.name,
                instruction = preset.instruction,
                allowedTools = preset.allowedTools,
                includeDynamicTools = preset.includeDynamicTools,
                appliedAt = System.currentTimeMillis(),
                version = previous.version + 1,
            ),
        )
    }

    suspend fun reset() {
        val previous = SettingsDataStore.activePromptPreset()
        SettingsDataStore.setActivePromptPreset(ActivePromptPreset(version = previous.version + 1))
    }

    suspend fun upsert(preset: PromptPreset) {
        val clean = preset.sanitized()
        if (clean.name.isBlank()) return
        val rest = SettingsDataStore.promptPresets().filterNot { it.name == clean.name }
        SettingsDataStore.setPromptPresets(
            (listOf(clean.copy(builtin = false, createdAt = System.currentTimeMillis())) + rest)
                .take(PromptPreset.MAX_CUSTOM_PRESETS),
        )
    }

    suspend fun remove(name: String) {
        SettingsDataStore.setPromptPresets(SettingsDataStore.promptPresets().filterNot { it.name == name })
    }

    suspend fun exportCurrent(): PromptPreset {
        val active = SettingsDataStore.activePromptPreset()
        return PromptPreset(
            name = active.name.ifBlank { "当前配置" },
            description = "",
            instruction = active.instruction,
            allowedTools = active.allowedTools,
            includeDynamicTools = active.includeDynamicTools,
        )
    }

    // ---- 导入导出：zip(preset.json) 或裸 JSON，单包上限 256 KB ----

    fun encode(preset: PromptPreset): ByteArray {
        val text = toJson(preset).toString(2)
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry(ZIP_ENTRY))
            zip.write(text.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        return out.toByteArray()
    }

    fun decode(bytes: ByteArray): Result<PromptPreset> {
        if (bytes.isEmpty()) return Result.failure(IllegalArgumentException("空文件"))
        if (bytes.size > PromptPreset.MAX_PACKAGE_BYTES) {
            return Result.failure(IllegalArgumentException("超过 256 KB 上限"))
        }
        val isZip = bytes.size > 2 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
        if (!isZip) {
            val text = String(bytes, Charsets.UTF_8)
            val preset = decodeText(text)
                ?: return Result.failure(IllegalArgumentException("不是有效的预设 JSON"))
            return Result.success(preset)
        }
        return runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name.endsWith(ZIP_ENTRY, ignoreCase = true)) {
                        val buffer = ByteArrayOutputStream()
                        val chunk = ByteArray(8 * 1024)
                        var total = 0
                        while (true) {
                            val read = zip.read(chunk)
                            if (read <= 0) break
                            total += read
                            if (total > PromptPreset.MAX_PACKAGE_BYTES) {
                                throw IllegalArgumentException("解压后超过 256 KB 上限")
                            }
                            buffer.write(chunk, 0, read)
                        }
                        return@use decodeText(String(buffer.toByteArray(), Charsets.UTF_8))
                            ?: throw IllegalArgumentException("压缩包里没有有效的 preset.json")
                    }
                    entry = zip.nextEntry
                }
                throw IllegalArgumentException("压缩包里没有 preset.json")
            }
        }
    }

    private fun decodeText(text: String): PromptPreset? = runCatching {
        val json = JSONObject(text)
        val name = json.optString("name").trim()
        if (name.isEmpty()) return@runCatching null
        val rawTools = when {
            json.has("allowed_tools") -> json.opt("allowed_tools")
            json.has("allowedTools") -> json.opt("allowedTools")
            else -> null
        }
        val tools = when {
            rawTools == null || rawTools === JSONObject.NULL -> null
            rawTools is JSONArray -> (0 until rawTools.length())
                .mapNotNull { index -> rawTools.optString(index).takeIf { it.isNotBlank() } }
                .distinct()
                .take(300)
            else -> null
        }
        PromptPreset(
            name = name.take(PromptPreset.MAX_NAME_CHARS),
            description = json.optString("description").take(PromptPreset.MAX_DESCRIPTION_CHARS),
            instruction = (json.optString("instruction").ifBlank { json.optString("append_instructions") })
                .take(PromptPreset.MAX_INSTRUCTION_CHARS),
            allowedTools = tools,
            includeDynamicTools = json.optBoolean("include_dynamic_tools") || json.optBoolean("includeDynamicTools"),
        )
    }.getOrNull()

    private fun toJson(preset: PromptPreset): JSONObject = JSONObject()
        .put("schema", 1)
        .put("name", preset.name)
        .put("description", preset.description)
        .put("instruction", preset.instruction)
        .put("include_dynamic_tools", preset.includeDynamicTools)
        .put(
            "allowed_tools",
            preset.allowedTools?.let { list -> JSONArray().also { array -> list.forEach(array::put) } },
        )
}
