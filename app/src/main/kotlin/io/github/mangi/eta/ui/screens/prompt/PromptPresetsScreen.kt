package io.github.mangi.eta.ui.screens.prompt

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mangi.eta.R
import io.github.mangi.eta.data.model.ActivePromptPreset
import io.github.mangi.eta.data.model.PromptPreset
import io.github.mangi.eta.data.repository.PromptPresetStore
import io.github.mangi.eta.ui.components.DialogActions
import io.github.mangi.eta.ui.components.FooterHint
import io.github.mangi.eta.ui.components.ScaffoldPage
import io.github.mangi.eta.ui.components.currentGlassOverlayBackdrop
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** era: 提示词预设列表 —— 点预设弹窗里选择套用或编辑。 */
@Composable
internal fun PromptPresetsScreen(
    onBack: () -> Unit,
    onEditPreset: (String?) -> Unit,
    onOpenEffective: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val custom by PromptPresetStore.customFlow()
        .collectAsStateWithLifecycle(initialValue = emptyList<PromptPreset>())
    val active by PromptPresetStore.activeFlow()
        .collectAsStateWithLifecycle(initialValue = ActivePromptPreset())
    var builtins by remember { mutableStateOf(listOf(PromptPresetStore.defaultPreset())) }
    LaunchedEffect(Unit) { builtins = PromptPresetStore.builtins(context) }

    var pendingApply by remember { mutableStateOf<PromptPreset?>(null) }
    var retainedApply by remember { mutableStateOf<PromptPreset?>(null) }
    var resetPending by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<PromptPreset?>(null) }
    var retainedDelete by remember { mutableStateOf<PromptPreset?>(null) }
    var exportTarget by remember { mutableStateOf<PromptPreset?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri: Uri? ->
        val target = exportTarget
        exportTarget = null
        if (uri == null || target == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { output ->
                output.write(PromptPresetStore.encode(target))
            } ?: error("no output stream")
        }.onSuccess {
            Toast.makeText(context, context.getString(R.string.prompt_preset_exported), Toast.LENGTH_SHORT).show()
        }.onFailure { failure ->
            Toast.makeText(context, failure.message.orEmpty(), Toast.LENGTH_SHORT).show()
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull()
        if (bytes == null) {
            Toast.makeText(
                context,
                context.getString(R.string.prompt_preset_import_failed, ""),
                Toast.LENGTH_SHORT,
            ).show()
            return@rememberLauncherForActivityResult
        }
        PromptPresetStore.decode(bytes).fold(
            onSuccess = { preset ->
                scope.launch {
                    val replaced = PromptPresetStore.custom().any { it.name == preset.name }
                    PromptPresetStore.upsert(preset)
                    PromptPresetStore.apply(preset)
                    Toast.makeText(
                        context,
                        context.getString(
                            if (replaced) R.string.prompt_preset_imported_replaced else R.string.prompt_preset_imported,
                            preset.name,
                        ),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            },
            onFailure = { failure ->
                Toast.makeText(
                    context,
                    context.getString(R.string.prompt_preset_import_failed, failure.message.orEmpty()),
                    Toast.LENGTH_SHORT,
                ).show()
            },
        )
    }

    val defaultLabel = stringResource(R.string.prompt_preset_default)
    val toolsAllLabel = stringResource(R.string.prompt_preset_tools_all)
    val inUseLabel = stringResource(R.string.prompt_preset_in_use)

    ScaffoldPage(
        title = stringResource(R.string.prompt_preset_title),
        onBack = onBack,
        overlay = {
            val backdrop = currentGlassOverlayBackdrop()
            val applyTarget = pendingApply ?: retainedApply
            GlassDialog(
                show = pendingApply != null,
                backdrop = backdrop,
                title = applyTarget?.let { preset -> preset.name.ifBlank { defaultLabel } },
                summary = applyTarget?.let { preset ->
                    presetSummary(preset, toolsAllLabel, isInUse(preset, active), inUseLabel)
                },
                onDismissRequest = { pendingApply = null },
                onDismissFinished = { if (pendingApply == null) retainedApply = null },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (applyTarget != null && applyTarget.name.isNotBlank()) {
                        GlassDialogButton(
                            onClick = {
                                val name = applyTarget.name
                                pendingApply = null
                                onEditPreset(name)
                            },
                            role = GlassDialogButtonRole.Normal,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = stringResource(R.string.prompt_preset_edit),
                                style = MiuixTheme.textStyles.button,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (applyTarget != null && !applyTarget.builtin) {
                        GlassDialogButton(
                            onClick = {
                                deleteTarget = applyTarget
                                pendingApply = null
                            },
                            role = GlassDialogButtonRole.Destructive,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = stringResource(R.string.prompt_preset_delete),
                                style = MiuixTheme.textStyles.button,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    GlassDialogButton(
                        onClick = {
                            val preset = applyTarget
                            pendingApply = null
                            if (preset != null) {
                                scope.launch {
                                    PromptPresetStore.apply(preset)
                                    Toast.makeText(
                                        context,
                                        context.getString(
                                            R.string.prompt_preset_applied,
                                            preset.name.ifBlank { defaultLabel },
                                        ),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            }
                        },
                        role = GlassDialogButtonRole.Primary,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = stringResource(R.string.prompt_preset_apply),
                            style = MiuixTheme.textStyles.button,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            GlassDialog(
                show = resetPending,
                backdrop = backdrop,
                title = stringResource(R.string.prompt_preset_reset),
                summary = stringResource(R.string.prompt_preset_reset_summary),
                onDismissRequest = { resetPending = false },
            ) {
                DialogActions(
                    confirmText = stringResource(R.string.prompt_preset_reset),
                    onCancel = { resetPending = false },
                    onConfirm = {
                        resetPending = false
                        scope.launch {
                            PromptPresetStore.reset()
                            Toast.makeText(
                                context,
                                context.getString(R.string.prompt_preset_reset_done),
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                )
            }

            val deletePreset = deleteTarget ?: retainedDelete
            GlassDialog(
                show = deleteTarget != null,
                backdrop = backdrop,
                title = stringResource(R.string.prompt_preset_delete),
                summary = deletePreset?.let { preset ->
                    stringResource(R.string.prompt_preset_delete_summary, preset.name)
                },
                onDismissRequest = { deleteTarget = null },
                onDismissFinished = { if (deleteTarget == null) retainedDelete = null },
            ) {
                DialogActions(
                    confirmText = stringResource(R.string.prompt_preset_delete),
                    destructive = true,
                    onCancel = { deleteTarget = null },
                    onConfirm = {
                        val target = deletePreset
                        deleteTarget = null
                        if (target != null) {
                            scope.launch {
                                PromptPresetStore.remove(target.name)
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.prompt_preset_deleted, target.name),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                    },
                )
            }
        },
    ) {
        item(key = "active_title") {
            SmallTitle(stringResource(R.string.prompt_preset_section_active))
        }
        item(key = "active_card") {
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
            ) {
                BasicComponent(
                    title = if (active.isDefault) defaultLabel else active.name,
                    summary = if (active.usesAllTools) {
                        toolsAllLabel
                    } else {
                        stringResource(R.string.prompt_preset_tools_count, active.toolCount)
                    },
                    onClick = {},
                )
                ArrowPreference(
                    title = stringResource(R.string.prompt_preset_reset),
                    onClick = { resetPending = true },
                )
            }
        }

        item(key = "builtin_title") {
            SmallTitle(stringResource(R.string.prompt_preset_section_builtin))
        }
        itemsIndexed(builtins, key = { index, _ -> "builtin_$index" }) { _, preset ->
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
            ) {
                ArrowPreference(
                    title = preset.name.ifBlank { defaultLabel },
                    summary = presetSummary(preset, toolsAllLabel, isInUse(preset, active), inUseLabel),
                    onClick = { pendingApply = preset },
                )
            }
        }

        item(key = "custom_title") {
            SmallTitle(stringResource(R.string.prompt_preset_section_custom))
        }
        if (custom.isEmpty()) {
            item(key = "custom_empty") {
                FooterHint(stringResource(R.string.prompt_preset_empty_custom))
            }
        }
        items(custom, key = { "custom_${it.name}" }) { preset ->
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
            ) {
                ArrowPreference(
                    title = preset.name,
                    summary = presetSummary(preset, toolsAllLabel, isInUse(preset, active), inUseLabel),
                    onClick = { pendingApply = preset },
                )
            }
        }

        item(key = "actions_title") {
            SmallTitle(stringResource(R.string.prompt_preset_section_actions))
        }
        item(key = "actions_card") {
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
            ) {
                ArrowPreference(
                    title = stringResource(R.string.prompt_preset_new),
                    onClick = { onEditPreset(null) },
                )
                ArrowPreference(
                    title = stringResource(R.string.prompt_preset_import),
                    summary = stringResource(R.string.prompt_preset_import_summary),
                    onClick = {
                        importLauncher.launch(arrayOf("application/zip", "application/json", "*/*"))
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.prompt_preset_export_current),
                    onClick = {
                        scope.launch {
                            val preset = PromptPresetStore.exportCurrent()
                            exportTarget = preset
                            exportLauncher.launch(exportFileName(preset.name))
                        }
                    },
                )
            }
        }

        item(key = "effective_entry") {
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
            ) {
                ArrowPreference(
                    title = stringResource(R.string.prompt_effective_entry),
                    summary = stringResource(R.string.prompt_effective_entry_summary),
                    onClick = onOpenEffective,
                )
            }
        }

        item(key = "hint") {
            FooterHint(stringResource(R.string.prompt_preset_footer_hint))
        }
    }
}

@Composable
private fun presetSummary(
    preset: PromptPreset,
    toolsAllLabel: String,
    inUse: Boolean,
    inUseLabel: String,
): String {
    val tools = if (preset.usesAllTools) {
        toolsAllLabel
    } else {
        stringResource(R.string.prompt_preset_tools_count, preset.toolCount)
    }
    val head = preset.description.ifBlank { preset.instruction.take(30) }
    val base = if (head.isBlank()) tools else "$head · $tools"
    return if (inUse) "$inUseLabel · $base" else base
}

private fun isInUse(preset: PromptPreset, active: ActivePromptPreset): Boolean =
    active.name == preset.name &&
        active.instruction == preset.instruction &&
        active.allowedTools == preset.allowedTools &&
        active.includeDynamicTools == preset.includeDynamicTools

private fun exportFileName(name: String): String {
    val safe = name.ifBlank { "preset" }
        .replace(Regex("[\\\\/:*?\"<>|\\s]"), "-")
        .take(40)
    val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
    return "Era-preset-$safe-$stamp.zip"
}
