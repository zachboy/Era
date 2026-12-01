package io.github.mangi.eta.ui.state

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.mangi.eta.R
import io.github.mangi.eta.agent.memory.AgentMemoryContextBuilder
import io.github.mangi.eta.core.AndroidAgentLogger
import io.github.mangi.eta.core.safeLogType
import io.github.mangi.eta.data.repository.AgentMemoryMutation
import io.github.mangi.eta.data.repository.AgentMemoryRepository
import io.github.mangi.eta.data.repository.AgentMemoryWriteResult
import io.github.mangi.eta.data.repository.RuntimeConfigRepository
import io.github.mangi.eta.config.Prefs
import io.github.mangi.eta.ui.model.AgentMemoryUiState
import io.github.mangi.eta.ui.model.MemoryEntryUi
import io.github.mangi.eta.ui.model.parseMemoryEntries
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 记忆页的读取、编辑与保存状态；与会话和 Agent run 无共享状态。 */
internal class AgentMemoryStore(
    context: Context,
    private val scope: CoroutineScope,
) {
    private val appContext = context.applicationContext

    private var hasLoadedOnce = false

    var memoryState by mutableStateOf(AgentMemoryUiState())
        private set

    fun refreshMemory() {
        if (!hasLoadedOnce) {
            memoryState = memoryState.copy(isLoading = true, notice = null)
        }
        scope.launch(Dispatchers.IO) {
            runCatching {
                val snapshot = AgentMemoryRepository.snapshot()
                val enabled = AgentMemoryRepository.isEnabled()
                val contextWindow = RuntimeConfigRepository.currentRuntimeConfig()?.contextWindow
                Triple(snapshot, enabled, AgentMemoryContextBuilder.coreBudgetChars(contextWindow))
            }.fold(
                onSuccess = { (snapshot, enabled, coreBudget) ->
                    withContext(Dispatchers.Main) {
                        val keepDraft = hasLoadedOnce && memoryState.hasUnsavedChanges
                        val nextDraft = if (keepDraft) memoryState.draft else snapshot.content
                        val nextBytes = if (keepDraft) memoryState.draftBytes else snapshot.byteSize
                        hasLoadedOnce = true
                        memoryState = AgentMemoryUiState(
                            enabled = enabled,
                            isLoading = false,
                            draft = nextDraft,
                            savedContent = snapshot.content,
                            draftBytes = nextBytes,
                            coreBudgetChars = coreBudget,
                            entries = parseMemoryEntries(nextDraft),
                            injectMode = Prefs.memoryInjectMode(),
                            notice = memoryState.notice,
                        )
                    }
                },
                onFailure = { throwable ->
                    AndroidAgentLogger.warnThrottled("agent_memory_ui_load_failed") {
                        "Agent memory UI load failed: type=${throwable.safeLogType()}"
                    }
                    withContext(Dispatchers.Main) {
                        memoryState = memoryState.copy(
                            isLoading = false,
                            notice = appContext.getString(R.string.state_ui_failed_to_read_memory_please_try_again_later_caeaa6),
                        )
                    }
                },
            )
        }
    }

    fun updateMemoryDraft(content: String) {
        memoryState = memoryState.copy(
            draft = content,
            draftBytes = content.toByteArray(Charsets.UTF_8).size,
            notice = null,
        )
    }

    fun setInjectMode(mode: String) {
        Prefs.setMemoryInjectMode(mode)
        memoryState = memoryState.copy(injectMode = mode)
    }

    fun setMemoryEnabled(enabled: Boolean) {
        scope.launch(Dispatchers.IO) {
            runCatching { AgentMemoryRepository.setEnabled(enabled) }
                .fold(
                    onSuccess = {
                        withContext(Dispatchers.Main) {
                            memoryState = memoryState.copy(enabled = enabled, notice = null)
                        }
                    },
                    onFailure = { throwable ->
                        AndroidAgentLogger.warnThrottled("agent_memory_toggle_failed") {
                            "Agent memory setting update failed: type=${throwable.safeLogType()}"
                        }
                        withContext(Dispatchers.Main) {
                            memoryState = memoryState.copy(notice = appContext.getString(R.string.state_ui_memory_switch_failed_to_save_83b5d6))
                        }
                    },
                )
        }
    }

    fun saveEntry(original: MemoryEntryUi?, title: String, body: String) {
        if (memoryState.isSaving) return
        val cleanTitle = title.trim().trimStart('#', ' ').trim()
        if (cleanTitle.isEmpty()) return
        val headingPrefix = original?.let { entry ->
            entry.content.lineSequence().firstOrNull()
                ?.trimStart()
                ?.takeWhile { it == '#' }
                ?.takeIf { it.isNotEmpty() }
        } ?: "##"
        val block = if (body.isBlank()) "$headingPrefix $cleanTitle" else "$headingPrefix $cleanTitle\n${body.trim()}"
        memoryState = memoryState.copy(isSaving = true, notice = null)
        scope.launch(Dispatchers.IO) {
            runCatching {
                val revision = AgentMemoryRepository.snapshot().revision
                val mutation = if (original == null) {
                    AgentMemoryMutation.Append(
                        revision = revision,
                        content = if (memoryState.draft.isBlank()) block else "\n$block",
                    )
                } else {
                    AgentMemoryMutation.ReplaceRange(
                        revision = revision,
                        startLine = original.startLine,
                        endLine = original.endLine,
                        content = block,
                    )
                }
                AgentMemoryRepository.mutate(mutation)
            }.fold(
                onSuccess = { result ->
                    when (result) {
                        is AgentMemoryWriteResult.Success -> withContext(Dispatchers.Main) {
                            applySnapshot(
                                result.snapshot,
                                appContext.getString(R.string.state_ui_memory_saved_a2c61c),
                            )
                        }
                        is AgentMemoryWriteResult.Conflict -> withContext(Dispatchers.Main) {
                            memoryState = memoryState.copy(
                                isSaving = false,
                                notice = appContext.getString(R.string.memory_entry_conflict),
                            )
                        }
                    }
                },
                onFailure = { throwable ->
                    withContext(Dispatchers.Main) {
                        memoryState = memoryState.copy(
                            isSaving = false,
                            notice = throwable.message
                                ?: appContext.getString(R.string.state_ui_memory_save_failed_1f501e),
                        )
                    }
                },
            )
        }
    }

    fun deleteEntry(entry: MemoryEntryUi) {
        if (memoryState.isSaving) return
        memoryState = memoryState.copy(isSaving = true, notice = null)
        scope.launch(Dispatchers.IO) {
            runCatching {
                val revision = AgentMemoryRepository.snapshot().revision
                AgentMemoryRepository.mutate(
                    AgentMemoryMutation.ReplaceRange(
                        revision = revision,
                        startLine = entry.startLine,
                        endLine = entry.endLine,
                        content = "",
                    ),
                )
            }.fold(
                onSuccess = { result ->
                    when (result) {
                        is AgentMemoryWriteResult.Success -> withContext(Dispatchers.Main) {
                            applySnapshot(
                                result.snapshot,
                                appContext.getString(R.string.memory_entry_deleted),
                            )
                        }
                        is AgentMemoryWriteResult.Conflict -> withContext(Dispatchers.Main) {
                            memoryState = memoryState.copy(
                                isSaving = false,
                                notice = appContext.getString(R.string.memory_entry_conflict),
                            )
                        }
                    }
                },
                onFailure = { throwable ->
                    withContext(Dispatchers.Main) {
                        memoryState = memoryState.copy(
                            isSaving = false,
                            notice = throwable.message
                                ?: appContext.getString(R.string.state_ui_memory_save_failed_1f501e),
                        )
                    }
                },
            )
        }
    }

    private fun applySnapshot(snapshot: io.github.mangi.eta.data.repository.AgentMemorySnapshot, notice: String) {
        // era: 整篇编辑里有未保存内容时不清掉草稿，避免条目操作把用户正在改的东西冲掉。
        val keepDraft = memoryState.hasUnsavedChanges && memoryState.draft != snapshot.content
        val nextDraft = if (keepDraft) memoryState.draft else snapshot.content
        memoryState = memoryState.copy(
            isSaving = false,
            draft = nextDraft,
            savedContent = snapshot.content,
            draftBytes = nextDraft.toByteArray(Charsets.UTF_8).size,
            entries = parseMemoryEntries(nextDraft),
            notice = if (keepDraft) appContext.getString(R.string.memory_entry_keep_draft) else notice,
        )
    }

    fun saveMemory() {
        if (!memoryState.canSave) return
        val target = memoryState.draft
        memoryState = memoryState.copy(isSaving = true, notice = null)
        scope.launch(Dispatchers.IO) {
            runCatching { AgentMemoryRepository.replaceAll(target) }
                .fold(
                    onSuccess = { snapshot ->
                        withContext(Dispatchers.Main) {
                            memoryState = memoryState.copy(
                                isSaving = false,
                                savedContent = snapshot.content,
                                draft = if (memoryState.draft == target) {
                                    snapshot.content
                                } else {
                                    memoryState.draft
                                },
                                draftBytes = memoryState.draft.toByteArray(Charsets.UTF_8).size,
                                notice = appContext.getString(R.string.state_ui_memory_saved_a2c61c),
                            )
                        }
                    },
                    onFailure = { throwable ->
                        AndroidAgentLogger.warnThrottled("agent_memory_ui_save_failed") {
                            "Agent memory UI save failed: type=${throwable.safeLogType()}"
                        }
                        withContext(Dispatchers.Main) {
                            memoryState = memoryState.copy(
                                isSaving = false,
                                notice = throwable.message ?: appContext.getString(R.string.state_ui_memory_save_failed_1f501e),
                            )
                        }
                    },
                )
        }
    }

    fun clearMemory() {
        if (memoryState.isSaving) return
        memoryState = memoryState.copy(isSaving = true, notice = null)
        scope.launch(Dispatchers.IO) {
            runCatching { AgentMemoryRepository.replaceAll("") }
                .fold(
                    onSuccess = {
                        withContext(Dispatchers.Main) {
                            memoryState = memoryState.copy(
                                isSaving = false,
                                draft = "",
                                savedContent = "",
                                draftBytes = 0,
                                notice = appContext.getString(R.string.state_ui_memory_cleared_b415bb),
                            )
                        }
                    },
                    onFailure = { throwable ->
                        AndroidAgentLogger.warnThrottled("agent_memory_ui_clear_failed") {
                            "Agent memory UI clear failed: type=${throwable.safeLogType()}"
                        }
                        withContext(Dispatchers.Main) {
                            memoryState = memoryState.copy(
                                isSaving = false,
                                notice = throwable.message ?: appContext.getString(R.string.state_ui_memory_clearing_failed_7f0aba),
                            )
                        }
                    },
                )
        }
    }

    fun dismissMemoryNotice() {
        memoryState = memoryState.copy(notice = null)
    }
}
