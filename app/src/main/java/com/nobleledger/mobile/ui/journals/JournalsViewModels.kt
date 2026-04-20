package com.nobleledger.mobile.ui.journals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.BookJournalRequest
import com.nobleledger.mobile.data.model.CloneJournalRequest
import com.nobleledger.mobile.data.model.CloseJournalRequest
import com.nobleledger.mobile.data.model.CreateFullJournalRequest
import com.nobleledger.mobile.data.model.CreateJournalDetailRequest
import com.nobleledger.mobile.data.model.GlEvidence
import com.nobleledger.mobile.data.model.JournalEntry
import com.nobleledger.mobile.data.model.JournalHeader
import com.nobleledger.mobile.data.model.JournalTemplate
import com.nobleledger.mobile.data.repository.LedgerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

enum class JournalFilterTab(val label: String) {
    All("All"), Open("Open"), Booked("Booked"), Closed("Closed"),
}

// ═══════════════════════════════════════════════════════════════════════════
// List
// ═══════════════════════════════════════════════════════════════════════════

data class JournalsListUiState(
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
class JournalsListViewModel @Inject constructor(
    private val ledger: LedgerRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(JournalsListUiState())
    val ui: StateFlow<JournalsListUiState> = _ui.asStateFlow()

    init { refresh() }

    fun refresh() {
        _ui.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            try {
                _ui.update { it.copy(journals = ledger.journalHeaders(), isLoading = false) }
            } catch (t: Throwable) {
                _ui.update { it.copy(isLoading = false, error = t.localizedMessage) }
            }
        }
    }

    fun setFilter(tab: JournalFilterTab) { _ui.update { it.copy(filter = tab) } }
}

// ═══════════════════════════════════════════════════════════════════════════
// Detail
// ═══════════════════════════════════════════════════════════════════════════

data class JournalDetailUiState(
    val journalId: Int = 0,
    val entry: JournalEntry? = null,
    val evidence: List<GlEvidence> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val actionMessage: String? = null,
    val isActionSuccess: Boolean = true,
    val deleted: Boolean = false,
)

@HiltViewModel
class JournalDetailViewModel @Inject constructor(
    private val ledger: LedgerRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(JournalDetailUiState())
    val ui: StateFlow<JournalDetailUiState> = _ui.asStateFlow()

    fun load(journalId: Int) {
        _ui.update { it.copy(journalId = journalId, isLoading = true, error = null) }
        viewModelScope.launch {
            try {
                val entry = ledger.journalById(journalId)
                val evidence = runCatching { ledger.evidenceByJournal(journalId) }
                    .getOrDefault(emptyList())
                _ui.update { it.copy(entry = entry, evidence = evidence, isLoading = false) }
            } catch (t: Throwable) {
                _ui.update { it.copy(isLoading = false, error = t.localizedMessage) }
            }
        }
    }

    fun book() = runAction("Journal booked successfully.") {
        val entry = _ui.value.entry ?: return@runAction
        ledger.bookJournal(
            BookJournalRequest(
                journalId = entry.journalId ?: 0,
                userName = "MOBILE",
                period = entry.period ?: 1,
                year = entry.periodYear ?: LocalDate.now().year,
            )
        )
    }

    fun close() = runAction("Journal closed successfully.") {
        val entry = _ui.value.entry ?: return@runAction
        ledger.closeJournal(
            CloseJournalRequest(
                journalId = entry.journalId ?: 0,
                bookedUser = "MOBILE",
            )
        )
    }

    fun delete() {
        _ui.update { it.copy(actionMessage = null) }
        viewModelScope.launch {
            val entry = _ui.value.entry ?: return@launch
            try {
                ledger.deleteJournal(entry.journalId ?: 0)
                _ui.update { it.copy(deleted = true) }
            } catch (t: Throwable) {
                _ui.update { it.copy(actionMessage = "Error: ${t.localizedMessage}", isActionSuccess = false) }
            }
        }
    }

    fun dismissMessage() { _ui.update { it.copy(actionMessage = null) } }

    private fun runAction(successMsg: String, op: suspend () -> Unit) {
        _ui.update { it.copy(actionMessage = null) }
        viewModelScope.launch {
            try {
                op()
                _ui.update { it.copy(actionMessage = successMsg, isActionSuccess = true) }
                load(_ui.value.journalId)
            } catch (t: Throwable) {
                _ui.update { it.copy(actionMessage = "Error: ${t.localizedMessage}", isActionSuccess = false) }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════
// Create
// ═══════════════════════════════════════════════════════════════════════════

data class EditableDetailLine(
    val id: String = UUID.randomUUID().toString(),
    val account: String = "",
    val child: String = "",
    val description: String = "",
    val debit: String = "",
    val credit: String = "",
    val fund: String = "",
)

data class CreateJournalUiState(
    val description: String = "",
    val amount: String = "",
    val journalType: String = "",
    val partyId: String = "",
    val transactionDate: LocalDate = LocalDate.now(),
    val lines: List<EditableDetailLine> = listOf(EditableDetailLine(), EditableDetailLine()),
    val templates: List<JournalTemplate> = emptyList(),
    val selectedTemplate: JournalTemplate? = null,
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val created: Boolean = false,
) {
    val totalDebit: Double get() = lines.sumOf { it.debit.toDoubleOrNull() ?: 0.0 }
    val totalCredit: Double get() = lines.sumOf { it.credit.toDoubleOrNull() ?: 0.0 }
    val outOfBalance: Double get() = kotlin.math.abs(totalDebit - totalCredit)
}

@HiltViewModel
class CreateJournalViewModel @Inject constructor(
    private val ledger: LedgerRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(CreateJournalUiState())
    val ui: StateFlow<CreateJournalUiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching { ledger.templates() }.onSuccess { list ->
                _ui.update { it.copy(templates = list) }
            }
        }
    }

    fun setDescription(v: String) { _ui.update { it.copy(description = v) } }
    fun setAmount(v: String) { _ui.update { it.copy(amount = v) } }
    fun setType(v: String) { _ui.update { it.copy(journalType = v) } }
    fun setPartyId(v: String) { _ui.update { it.copy(partyId = v) } }
    fun setTransactionDate(v: LocalDate) { _ui.update { it.copy(transactionDate = v) } }

    fun addLine() { _ui.update { it.copy(lines = it.lines + EditableDetailLine()) } }
    fun removeLine(id: String) {
        _ui.update {
            if (it.lines.size <= 2) it
            else it.copy(lines = it.lines.filterNot { l -> l.id == id })
        }
    }
    fun updateLine(id: String, transform: (EditableDetailLine) -> EditableDetailLine) {
        _ui.update { st ->
            st.copy(lines = st.lines.map { if (it.id == id) transform(it) else it })
        }
    }

    fun selectTemplate(t: JournalTemplate?) {
        if (t == null) {
            _ui.update { it.copy(selectedTemplate = null) }
            return
        }
        _ui.update { st ->
            val lines = t.details?.takeIf { it.isNotEmpty() }?.map { d ->
                EditableDetailLine(
                    account = d.account?.toString().orEmpty(),
                    child = d.child?.toString().orEmpty(),
                    description = d.description.orEmpty(),
                    debit = d.debit?.let { "%.2f".format(it) }.orEmpty(),
                    credit = d.credit?.let { "%.2f".format(it) }.orEmpty(),
                    fund = d.fund.orEmpty(),
                )
            } ?: st.lines
            st.copy(
                selectedTemplate = t,
                journalType = t.journalType ?: st.journalType,
                description = t.description ?: st.description,
                lines = lines,
            )
        }
    }

    fun submit() {
        val st = _ui.value
        if (st.description.isBlank() || st.isSubmitting) return
        _ui.update { it.copy(isSubmitting = true, error = null) }
        viewModelScope.launch {
            val details = st.lines.mapIndexedNotNull { idx, line ->
                val debit = line.debit.toDoubleOrNull() ?: 0.0
                val credit = line.credit.toDoubleOrNull() ?: 0.0
                if (debit <= 0.0 && credit <= 0.0) null
                else CreateJournalDetailRequest(
                    journalId = 0,
                    journalSubid = idx + 1,
                    account = line.account.toIntOrNull(),
                    child = line.child.toIntOrNull(),
                    description = line.description.ifBlank { null },
                    debit = if (debit > 0) debit else null,
                    credit = if (credit > 0) credit else null,
                    createDate = LocalDate.now().toString(),
                    createUser = "MOBILE",
                    fund = line.fund.ifBlank { null },
                )
            }
            val body = CreateFullJournalRequest(
                description = st.description,
                createUser = "MOBILE",
                transactionDate = st.transactionDate.toString(),
                type = st.journalType.ifBlank { "JE" },
                amount = st.amount.toDoubleOrNull(),
                partyId = st.partyId.ifBlank { null },
                templateRef = st.selectedTemplate?.templateRef,
                details = details.ifEmpty { null },
            )
            try {
                ledger.createFullJournal(body)
                _ui.update { it.copy(isSubmitting = false, created = true) }
            } catch (t: Throwable) {
                _ui.update { it.copy(isSubmitting = false, error = t.localizedMessage) }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════
// Clone
// ═══════════════════════════════════════════════════════════════════════════

data class CloneJournalUiState(
    val templateDescription: String = "",
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val cloned: Boolean = false,
)

@HiltViewModel
class CloneJournalViewModel @Inject constructor(
    private val ledger: LedgerRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(CloneJournalUiState())
    val ui: StateFlow<CloneJournalUiState> = _ui.asStateFlow()

    fun setDescription(v: String) { _ui.update { it.copy(templateDescription = v) } }

    fun submit(journalId: Int) {
        val st = _ui.value
        if (st.templateDescription.isBlank() || st.isSubmitting) return
        _ui.update { it.copy(isSubmitting = true, error = null) }
        viewModelScope.launch {
            try {
                ledger.cloneJournal(CloneJournalRequest(journalId, st.templateDescription))
                _ui.update { it.copy(isSubmitting = false, cloned = true) }
            } catch (t: Throwable) {
                _ui.update { it.copy(isSubmitting = false, error = t.localizedMessage) }
            }
        }
    }
}
