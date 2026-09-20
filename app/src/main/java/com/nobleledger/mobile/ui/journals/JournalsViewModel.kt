package com.nobleledger.mobile.ui.journals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.JournalHeader
import com.nobleledger.mobile.data.remote.userMessage
import com.nobleledger.mobile.data.repository.LedgerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class JournalFilterTab(val label: String) {
    All("All"),
    Open("Open"),
    Booked("Booked"),
    Closed("Closed"),
}

data class JournalsUiState(
    val journals: List<JournalHeader> = emptyList(),
    val filter: JournalFilterTab = JournalFilterTab.All,
    val isLoading: Boolean = false,
    val error: String? = null,
) {
    val filtered: List<JournalHeader>
        get() = when (filter) {
            JournalFilterTab.All -> journals
            JournalFilterTab.Open -> journals.filter { it.status?.uppercase() == "OPEN" }
            JournalFilterTab.Booked -> journals.filter { it.booked == true }
            JournalFilterTab.Closed -> journals.filter { it.status?.uppercase() == "CLOSED" }
        }
}

@HiltViewModel
class JournalsViewModel @Inject constructor(
    private val ledger: LedgerRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(JournalsUiState())
    val ui: StateFlow<JournalsUiState> = _ui.asStateFlow()

    init {
        refresh()
    }

    fun setFilter(tab: JournalFilterTab) = _ui.update { it.copy(filter = tab) }

    fun refresh() {
        _ui.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching { ledger.journalHeaders() }
                .onSuccess { list -> _ui.update { it.copy(journals = list, isLoading = false) } }
                .onFailure { error ->
                    _ui.update { it.copy(isLoading = false, error = error.userMessage()) }
                }
        }
    }
}
