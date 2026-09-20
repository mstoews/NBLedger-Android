package com.nobleledger.mobile.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.auth.AuthStore
import com.nobleledger.mobile.data.model.ChatMessage
import com.nobleledger.mobile.data.repository.AgentRepository
import com.nobleledger.mobile.data.repository.LedgerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AgentChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val input: String = "",
    val isSending: Boolean = false,
    val companyName: String = "",
    val openJournalCount: Int? = null,
) {
    val canSend: Boolean get() = input.isNotBlank() && !isSending
}

@HiltViewModel
class AgentChatViewModel @Inject constructor(
    private val agent: AgentRepository,
    private val ledger: LedgerRepository,
    authStore: AuthStore,
) : ViewModel() {

    private val _ui = MutableStateFlow(AgentChatUiState())
    val ui: StateFlow<AgentChatUiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            authStore.session.collect { session ->
                _ui.update { it.copy(companyName = session.companyName) }
            }
        }
        viewModelScope.launch {
            runCatching { ledger.journalHeaders() }.getOrNull()?.let { journals ->
                val open = journals.count { it.status == "OPEN" && it.booked != true }
                _ui.update { it.copy(openJournalCount = open) }
            }
        }
    }

    fun onInput(value: String) = _ui.update { it.copy(input = value) }

    fun clear() = _ui.update { it.copy(messages = emptyList()) }

    fun send(prompt: String? = null) {
        val text = (prompt ?: _ui.value.input).trim()
        if (text.isEmpty() || _ui.value.isSending) return

        // The placeholder is what the stream fills in, chunk by chunk.
        _ui.update {
            it.copy(
                messages = it.messages + ChatMessage("user", text) + ChatMessage("assistant", ""),
                input = "",
                isSending = true,
            )
        }

        viewModelScope.launch {
            // History excludes the empty placeholder the stream is about to fill.
            val history = _ui.value.messages.dropLast(1)
            val accumulated = StringBuilder()

            runCatching {
                agent.streamMessage(history).collect { chunk ->
                    accumulated.append(chunk)
                    replaceLast(ChatMessage("assistant", accumulated.toString()))
                }
            }

            if (accumulated.isEmpty()) {
                replaceLast(
                    ChatMessage(
                        "assistant",
                        "Sorry, I couldn't get a response. Please try again.",
                    )
                )
            }
            _ui.update { it.copy(isSending = false) }
        }
    }

    private fun replaceLast(message: ChatMessage) {
        _ui.update { state ->
            if (state.messages.isEmpty()) state
            else state.copy(messages = state.messages.dropLast(1) + message)
        }
    }

    companion object {
        val SUGGESTIONS = listOf(
            "What's overdue right now?",
            "How are we tracking against budget?",
            "Summarize this month's utilities spend",
        )
    }
}
