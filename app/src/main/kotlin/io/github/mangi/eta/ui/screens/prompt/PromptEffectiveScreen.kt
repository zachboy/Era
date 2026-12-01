package io.github.mangi.eta.ui.screens.prompt

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.mangi.eta.R
import io.github.mangi.eta.agent.memory.AgentMemoryContext
import io.github.mangi.eta.agent.model.AgentPromptBuilder
import io.github.mangi.eta.agent.model.catalog.AgentToolCatalog
import io.github.mangi.eta.agent.model.catalog.PromptPresetToolPolicy
import io.github.mangi.eta.agent.model.provider.AgentModelClient
import io.github.mangi.eta.agent.skill.SkillContext
import io.github.mangi.eta.agent.tool.AgentToolCapabilities
import io.github.mangi.eta.config.Prefs
import io.github.mangi.eta.data.repository.PromptPresetStore
import io.github.mangi.eta.data.repository.RuntimeConfigRepository
import io.github.mangi.eta.ui.components.FooterHint
import io.github.mangi.eta.ui.components.ScaffoldPage
import io.github.mangi.eta.ui.components.currentGlassOverlayBackdrop
import io.github.mangi.eta.ui.state.rememberDeviceCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class EffectiveSection(val title: String, val content: String)

private data class EffectiveTools(
    val count: Int = 0,
    val descriptionChars: Int = 0,
    val schemaChars: Int = 0,
    val names: List<String> = emptyList(),
)

/** era: 当前生效提示词（重算版，只读）——分段查看系统提示与工具体积。 */
@Composable
internal fun PromptEffectiveScreen(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val capabilities = rememberDeviceCapabilities()
    var modelName by remember { mutableStateOf("") }
    var sections by remember { mutableStateOf(listOf<EffectiveSection>()) }
    var tools by remember { mutableStateOf(EffectiveTools()) }
    var loaded by remember { mutableStateOf(false) }
    var detailSection by remember { mutableStateOf<EffectiveSection?>(null) }
    var retainedSection by remember { mutableStateOf<EffectiveSection?>(null) }
    var showTools by remember { mutableStateOf(false) }
    var exportPayload by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val activePreset = PromptPresetStore.active()
        val base = RuntimeConfigRepository.runtimeConfigFor(null)
        val config = base?.copy(
            presetInstruction = activePreset.instruction,
            presetAllowedTools = activePreset.allowedTools,
            presetIncludeDynamicTools = activePreset.includeDynamicTools,
        )
        if (config == null) {
            loaded = true
            return@LaunchedEffect
        }
        val computed = withContext(Dispatchers.Default) {
            val messages = runCatching {
                AgentPromptBuilder.buildSystemMessages(
                    config = config,
                    skillContext = SkillContext.EMPTY,
                    memoryContext = AgentMemoryContext.DISABLED,
                    rootAvailable = capabilities.root.isGranted,
                )
            }.getOrNull()
            val sectionList = mutableListOf<EffectiveSection>()
            if (messages != null) {
                for (index in 0 until messages.length()) {
                    val message = messages.optJSONObject(index) ?: continue
                    val content = message.optString("content")
                    if (content.isBlank()) continue
                    sectionList += EffectiveSection(
                        title = content.lineSequence().firstOrNull { it.isNotBlank() }
                            ?.take(28)
                            ?: "系统段 ${index + 1}",
                        content = content,
                    )
                }
            }
            val rawTools = runCatching {
                AgentToolCatalog.build(
                    terminalTools = config.terminalTools,
                    browserTools = config.browserTools,
                    deviceDirectTools = config.deviceDirectTools,
                    deviceSensitiveReadTools = config.deviceSensitiveReadTools,
                    deviceSensitiveActionTools = config.deviceSensitiveActionTools,
                    skillGitHubDiscovery = true,
                    skillGitHubInstall = true,
                    memoryTools = false,
                    memoryWritable = false,
                    capabilities = AgentToolCapabilities(rootAvailable = capabilities.root.isGranted),
                    localWebSearch = !config.usesHostedWebSearch,
                    disabledTools = Prefs.disabledTools(),
                )
            }.getOrNull()
            val filtered = rawTools?.let {
                PromptPresetToolPolicy.filter(it, config.presetAllowedTools, config.presetIncludeDynamicTools)
            }
            val names = mutableListOf<String>()
            var descriptionChars = 0
            if (filtered != null) {
                for (index in 0 until filtered.length()) {
                    val function = filtered.optJSONObject(index)?.optJSONObject("function") ?: continue
                    names += function.optString("name")
                    descriptionChars += function.optString("description").length
                }
            }
            sectionList to EffectiveTools(
                count = names.size,
                descriptionChars = descriptionChars,
                schemaChars = filtered?.toString()?.length ?: 0,
                names = names,
            )
        }
        sections = computed.first
        tools = computed.second
        modelName = config.modelDisplayName.ifBlank { config.model }
        loaded = true
    }

    val totalChars = sections.sumOf { it.content.length }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        val payload = exportPayload
        exportPayload = null
        if (uri == null || payload == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(payload.toByteArray()) }
                ?: error("no output stream")
        }.onSuccess {
            Toast.makeText(context, context.getString(R.string.prompt_effective_exported), Toast.LENGTH_SHORT).show()
        }.onFailure { failure ->
            Toast.makeText(context, failure.message.orEmpty(), Toast.LENGTH_SHORT).show()
        }
    }

    ScaffoldPage(
        title = stringResource(R.string.prompt_effective_title),
        onBack = onBack,
        overlay = {
            val backdrop = currentGlassOverlayBackdrop()
            val section = detailSection ?: retainedSection
            GlassDialog(
                show = detailSection != null,
                backdrop = backdrop,
                title = section?.title,
                summary = section?.content,
                onDismissRequest = { detailSection = null },
                onDismissFinished = { if (detailSection == null) retainedSection = null },
            ) {
                Text(
                    text = stringResource(R.string.prompt_effective_chars, section?.content?.length ?: 0),
                    style = MiuixTheme.textStyles.footnote1,
                )
            }
            GlassDialog(
                show = showTools,
                backdrop = backdrop,
                title = stringResource(R.string.prompt_effective_tools_title),
                summary = tools.names.joinToString("\n"),
                onDismissRequest = { showTools = false },
            ) {
                Text(
                    text = stringResource(R.string.prompt_effective_tools_count, tools.count),
                    style = MiuixTheme.textStyles.footnote1,
                )
            }
        },
    ) {
        item(key = "summary") {
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
            ) {
                BasicComponent(
                    title = stringResource(R.string.prompt_effective_model),
                    summary = modelName.ifBlank { "—" },
                    onClick = {},
                )
                BasicComponent(
                    title = stringResource(R.string.prompt_effective_chars, totalChars),
                    summary = stringResource(R.string.prompt_effective_sections, sections.size),
                    onClick = {},
                )
            }
        }
        item(key = "sections_title") {
            SmallTitle(stringResource(R.string.prompt_effective_system_title))
        }
        itemsIndexed(sections, key = { index, _ -> "section_$index" }) { _, section ->
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
            ) {
                ArrowPreference(
                    title = section.title,
                    summary = stringResource(R.string.prompt_effective_chars, section.content.length),
                    onClick = { detailSection = section },
                )
            }
        }
        item(key = "tools_title") {
            SmallTitle(stringResource(R.string.prompt_effective_tools_title))
        }
        item(key = "tools_card") {
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
            ) {
                ArrowPreference(
                    title = stringResource(R.string.prompt_effective_tools_count, tools.count),
                    summary = stringResource(
                        R.string.prompt_effective_tools_volume,
                        tools.descriptionChars,
                        tools.schemaChars,
                    ),
                    onClick = { showTools = true },
                )
            }
        }
        item(key = "actions_title") {
            SmallTitle(stringResource(R.string.prompt_effective_actions))
        }
        item(key = "actions_card") {
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
            ) {
                ArrowPreference(
                    title = stringResource(R.string.prompt_effective_copy),
                    onClick = {
                        val text = sections.joinToString("\n\n") { it.content }
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText("system", text))
                        Toast.makeText(
                            context,
                            context.getString(R.string.prompt_effective_copied),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.prompt_effective_export),
                    onClick = {
                        scope.launch {
                            val payload = withContext(Dispatchers.Default) {
                                buildJson(modelName, sections, tools).toString(2)
                            }
                            exportPayload = payload
                            val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                            exportLauncher.launch("Era-prompt-$stamp.json")
                        }
                    },
                )
            }
        }
        if (loaded) {
            item(key = "note") {
                FooterHint(stringResource(R.string.prompt_effective_note))
            }
        }
    }
}

private fun buildJson(
    modelName: String,
    sections: List<EffectiveSection>,
    tools: EffectiveTools,
): JSONObject = JSONObject()
    .put("model", modelName)
    .put(
        "system_sections",
        JSONArray().also { array ->
            sections.forEach { section ->
                array.put(JSONObject().put("title", section.title).put("content", section.content))
            }
        },
    )
    .put(
        "tools",
        JSONObject()
            .put("count", tools.count)
            .put("description_chars", tools.descriptionChars)
            .put("schema_chars", tools.schemaChars)
            .put(
                "names",
                JSONArray().also { array -> tools.names.forEach(array::put) },
            ),
    )
