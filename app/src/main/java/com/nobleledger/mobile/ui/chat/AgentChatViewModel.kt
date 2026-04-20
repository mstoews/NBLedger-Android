package com.nobleledger.mobile.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.BookJournalRequest
import com.nobleledger.mobile.data.model.ChatMessage
import com.nobleledger.mobile.data.model.CloseJournalRequest
import com.nobleledger.mobile.data.repository.AgentRepository
import com.nobleledger.mobile.data.repository.LedgerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val input: String = "",
    val isSending: Boolean = false,
    val isRunningQuickAction: Boolean = false,
) {
    val canSend: Boolean get() = input.isNotBlank() && !isSending
}

@HiltViewModel
class AgentChatViewModel @Inject constructor(
    private val agent: AgentRepository,
    private val ledger: LedgerRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(ChatUiState())
    val ui: StateFlow<ChatUiState> = _ui.asStateFlow()

    fun onInput(v: String) = _ui.update { it.copy(input = v) }
    fun clearMessages() = _ui.update { it.copy(messages = emptyList()) }

    fun sendMessage() {
        val state = _ui.value
        val text = state.input.trim()
        if (text.isEmpty() || state.isSending) return

        val userMessage = ChatMessage(role = "user", content = text)
        val placeholder = ChatMessage(role = "assistant", content = "")
        val updatedHistory = state.messages + userMessage + placeholder

        _ui.update {
            it.copy(
                input = "",
                isSending = true,
                messages = updatedHistory,
            )
        }

        viewModelScope.launch {
            val assistantIndex = updatedHistory.lastIndex
            val history = updatedHistory.dropLast(1) // exclude the empty placeholder
            var accumulated = ""
            try {
                agent.streamMessage(history).collect { chunk ->
                    accumulated += chunk
                    _ui.update { st ->
                        val msgs = st.messages.toMutableList()
                        if (assistantIndex in msgs.indices) {
                            msgs[assistantIndex] = msgs[assistantIndex].copy(content = accumulated)
                        }
                        st.copy(messages = msgs)
                    }
                }
            } catch (_: Throwable) {
                // Stream failed; fall through to the empty-response guard below.
            }

            if (accumulated.isEmpty()) {
                _ui.update { st ->
                    val msgs = st.messages.toMutableList()
                    if (assistantIndex in msgs.indices) {
                        msgs[assistantIndex] = msgs[assistantIndex].copy(
                            content = "Sorry, I couldn't get a response. Please try again.",
                        )
                    }
                    st.copy(messages = msgs)
                }
            }
            _ui.update { it.copy(isSending = false) }
        }
    }

    // Quick actions — direct ports of Swift's closeAllOpenJournals / bookAllOpenJournals
    fun closeAllOpenJournals() {
        runQuickAction(
            userPrompt = "Close all open journal entries",
            emptyMessage = "No open journal entries found. All journals are already closed or booked.",
        ) { statusUpdate ->
            val headers = ledger.journalHeaders()
            val open = headers.filter {
                it.booked != true && it.status?.uppercase() != "CLOSED"
            }
            if (open.isEmpty()) return@runQuickAction null

            var closed = 0
            var failed = 0
            for (j in open) {
                try {
                    ledger.closeJournal(CloseJournalRequest(
                        journalId = j.journalId,
                        bookedUser = "MOBILE",
                    ))
                    closed++
                    statusUpdate("Closing journals... $closed/${open.size}")
                } catch (_: Throwable) { failed++ }
            }
            buildString {
                append("Closed $closed journal${if (closed == 1) "" else "s"}.")
                if (failed > 0) append(" $failed failed.")
            }
        }
    }

    fun bookAllOpenJournals() {
        runQuickAction(
            userPrompt = "Book all open journal entries",
            emptyMessage = "No open journal entries to book. All journals are already booked or closed.",
        ) { statusUpdate ->
            val headers = ledger.journalHeaders()
            val open = headers.filter {
                it.booked != true && it.status?.uppercase() != "CLOSED"
            }
            if (open.isEmpty()) return@runQuickAction null

            val cal = Calendar.getInstance()
            val currentMonth = cal.get(Calendar.MONTH) + 1
            val currentYear = cal.get(Calendar.YEAR)

            var booked = 0
            var failed = 0
            for (j in open) {
                try {
                    ledger.bookJournal(BookJournalRequest(
                        journalId = j.journalId,
                        userName = "MOBILE",
                        period = j.period ?: currentMonth,
                        year = j.periodYear ?: currentYear,
                    ))
                    booked++
                    statusUpdate("Booking journals... $booked/${open.size}")
                } catch (_: Throwable) { failed++ }
            }
            buildString {
                append("Booked $booked journal${if (booked == 1) "" else "s"} to the general ledger.")
                if (failed > 0) append(" $failed failed.")
            }
        }
    }

    /**
     * Shared scaffolding: append user+assistant messages, run the work,
     * update the assistant placeholder as progress happens, swap in the
     * final text (or the "empty" message if the work found nothing to do).
     * Returning null from [work] signals the empty-state branch.
     */
    private fun runQuickAction(
        userPrompt: String,
        emptyMessage: String,
        work: suspend (statusUpdate: (String) -> Unit) -> String?,
    ) {
        if (_ui.value.isRunningQuickAction) return

        val user = ChatMessage(role = "user", content = userPrompt)
        val placeholder = ChatMessage(role = "assistant", content = "Working...")
        val baseHistory = _ui.value.messages + user + placeholder
        _ui.update { it.copy(messages = baseHistory, isRunningQuickAction = true) }
        val assistantIndex = baseHistory.lastIndex

        fun setAssistant(text: String) = _ui.update { st ->
            val msgs = st.messages.toMutableList()
            if (assistantIndex in msgs.indices) {
                msgs[assistantIndex] = msgs[assistantIndex].copy(content = text)
            }
            st.copy(messages = msgs)
        }

        viewModelScope.launch {
            val outcome = try {
                work(::setAssistant) ?: emptyMessage
            } catch (t: Throwable) {
                "Error: ${t.localizedMessage ?: "unknown error"}"
            }
            setAssistant(outcome)
            _ui.update { it.copy(isRunningQuickAction = false) }
        }
    }
}
