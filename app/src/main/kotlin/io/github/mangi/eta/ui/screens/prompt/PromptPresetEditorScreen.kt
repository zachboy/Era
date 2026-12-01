package io.github.mangi.eta.ui.screens.prompt

import android.widget.Toast
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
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
import io.github.mangi.eta.data.model.PromptPreset
import io.github.mangi.eta.data.repository.PromptPresetStore
import io.github.mangi.eta.ui.components.FooterHint
import io.github.mangi.eta.ui.components.PreferenceGroupItem
import io.github.mangi.eta.ui.components.ScaffoldPage
import io.github.mangi.eta.ui.components.SettingsTextField
import io.github.mangi.eta.ui.components.TopBarActionButton
import io.github.mangi.eta.ui.state.buildToolsState
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.preference.SwitchPreference

/** era: 预设编辑页 —— 名称、说明、追加指令各占一张卡，工具范围单独一节。 */
@Composable
internal fun PromptPresetEditorScreen(
    presetName: String?,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(presetName.orEmpty()) }
    var description by remember { mutableStateOf("") }
    var instruction by remember { mutableStateOf("") }
    var useAllTools by remember { mutableStateOf(true) }
    var includeDynamicTools by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var fromBuiltin by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }
    val toolsState = remember { buildToolsState(context) }

    LaunchedEffect(presetName) {
        if (loaded) return@LaunchedEffect
        if (presetName == null) {
            val current = PromptPresetStore.active()
            instruction = current.instruction
            useAllTools = current.usesAllTools
            includeDynamicTools = current.includeDynamicTools
            selected = current.allowedTools?.toSet().orEmpty()
        } else {
            val found = (PromptPresetStore.custom() + PromptPresetStore.builtins(context))
                .firstOrNull { it.name == presetName }
            if (found != null) {
                name = found.name
                description = found.description
                instruction = found.instruction
                useAllTools = found.usesAllTools
                includeDynamicTools = found.includeDynamicTools
                selected = found.allowedTools?.toSet().orEmpty()
                fromBuiltin = found.builtin
            }
        }
        loaded = true
    }

    val onSave: () -> Unit = {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            Toast.makeText(
                context,
                context.getString(R.string.prompt_preset_editor_need_name),
                Toast.LENGTH_SHORT,
            ).show()
        } else {
            val finalName = if (fromBuiltin && cleanName == presetName) {
                cleanName + context.getString(R.string.prompt_preset_editor_copy_suffix)
            } else {
                cleanName
            }
            scope.launch {
                val nameTaken = (PromptPresetStore.custom() + PromptPresetStore.builtins(context))
                    .any { it.name == finalName && it.name != presetName }
                if (nameTaken) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.prompt_preset_name_exists),
                        Toast.LENGTH_SHORT,
                    ).show()
                    return@launch
                }
                if (!presetName.isNullOrBlank() && presetName != finalName) {
                    PromptPresetStore.remove(presetName)
                }
                PromptPresetStore.upsert(
                    PromptPreset(
                        name = finalName,
                        description = description,
                        instruction = instruction,
                        allowedTools = if (useAllTools) null else selected.toList().sorted(),
                        includeDynamicTools = if (useAllTools) false else includeDynamicTools,
                    ),
                )
                Toast.makeText(
                    context,
                    context.getString(R.string.prompt_preset_editor_saved, finalName),
                    Toast.LENGTH_SHORT,
                ).show()
                onBack()
            }
        }
    }

    ScaffoldPage(
        title = stringResource(
            if (presetName == null) {
                R.string.prompt_preset_editor_title_new
            } else {
                R.string.prompt_preset_editor_title_edit
            },
        ),
        onBack = onBack,
        actions = {
            TopBarActionButton(
                icon = Icons.Rounded.Check,
                contentDescription = stringResource(R.string.prompt_preset_editor_save),
                onClick = onSave,
            )
        },
    ) {
        if (!loaded) {
            item(key = "loading") {
                FooterHint(stringResource(R.string.prompt_preset_editor_loading))
            }
        } else {
            item(key = "name") {
                Card(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    SettingsTextField(
                        label = stringResource(R.string.prompt_preset_editor_name),
                        value = name,
                        onChange = { name = it },
                    )
                }
            }
            item(key = "description") {
                Card(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    SettingsTextField(
                        label = stringResource(R.string.prompt_preset_editor_description),
                        value = description,
                        onChange = { description = it },
                    )
                }
            }
            item(key = "instruction") {
                Card(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 8.dp),
                ) {
                    SettingsTextField(
                        label = stringResource(R.string.prompt_preset_editor_instruction),
                        value = instruction,
                        singleLine = false,
                        inputTransformation = null,
                        onChange = { instruction = it },
                    )
                }
            }
            item(key = "instruction_meta") {
                FooterHint(
                    stringResource(R.string.prompt_preset_editor_chars, instruction.length),
                )
            }
            item(key = "instruction_hint") {
                FooterHint(stringResource(R.string.prompt_preset_editor_instruction_hint))
            }
            if (fromBuiltin) {
                item(key = "builtin_hint") {
                    FooterHint(stringResource(R.string.prompt_preset_editor_builtin_hint))
                }
            }
            item(key = "tools_title") {
                SmallTitle(stringResource(R.string.prompt_preset_editor_tools))
            }
            item(key = "tools_all") {
                Card(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    SwitchPreference(
                        title = stringResource(R.string.prompt_preset_editor_tools_all),
                        checked = useAllTools,
                        onCheckedChange = { useAllTools = it },
                    )
                }
            }
            if (!useAllTools) {
                item(key = "dynamic_tools") {
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 8.dp),
                    ) {
                        SwitchPreference(
                            title = stringResource(R.string.prompt_preset_editor_dynamic_tools),
                            checked = includeDynamicTools,
                            onCheckedChange = { includeDynamicTools = it },
                        )
                    }
                }
                item(key = "dynamic_tools_hint") {
                    FooterHint(stringResource(R.string.prompt_preset_editor_dynamic_tools_hint))
                }
                toolsState.groups.forEach { group ->
                    item(key = "group_${group.id}") {
                        SmallTitle("${group.title} · ${group.tools.count { it.id in selected }}/${group.tools.size}")
                    }
                    itemsIndexed(
                        items = group.tools,
                        key = { _, tool -> "tool_${tool.id}" },
                    ) { index, tool ->
                        PreferenceGroupItem(
                            isFirst = index == 0,
                            isLast = index == group.tools.lastIndex,
                        ) {
                            SwitchPreference(
                                title = tool.title,
                                summary = tool.summary,
                                checked = tool.id in selected,
                                onCheckedChange = { checked ->
                                    selected = if (checked) {
                                        selected + tool.id
                                    } else {
                                        selected - tool.id
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
