package com.nobleledger.mobile.ui.journals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.CreateFullJournalRequest
import com.nobleledger.mobile.data.model.CreateJournalDetailRequest
import com.nobleledger.mobile.data.model.JournalTemplate
import com.nobleledger.mobile.data.remote.userMessage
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
import kotlin.math.abs

/** One editable journal line. Everything stays text until submit. */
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
    // Two lines is the minimum a double-entry journal can be.
    val lines: List<EditableDetailLine> = listOf(EditableDetailLine(), EditableDetailLine()),
    val templates: List<JournalTemplate> = emptyList(),
    val selectedTemplate: JournalTemplate? = null,
    val isSubmitting: Boolean = false,
    val error: String? = null,
) {
    val totalDebit: Double get() = lines.sumOf { it.debit.toDoubleOrNull() ?: 0.0 }
    val totalCredit: Double get() = lines.sumOf { it.credit.toDoubleOrNull() ?: 0.0 }
    val outOfBalanceBy: Double get() = abs(totalDebit - totalCredit)
    val isBalanced: Boolean get() = outOfBalanceBy <= 0.005
    val canSubmit: Boolean get() = description.isNotBlank() && !isSubmitting
}

@HiltViewModel
class CreateJournalViewModel @Inject constructor(
    private val ledger: LedgerRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(CreateJournalUiState())
    val ui: StateFlow<CreateJournalUiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            _ui.update {
                it.copy(templates = runCatching { ledger.templates() }.getOrDefault(emptyList()))
            }
        }
    }

    fun onDescription(value: String) = _ui.update { it.copy(description = value) }
    fun onAmount(value: String) = _ui.update { it.copy(amount = value) }
    fun onType(value: String) = _ui.update { it.copy(journalType = value) }
    fun onPartyId(value: String) = _ui.update { it.copy(partyId = value) }
    fun onTransactionDate(value: LocalDate) = _ui.update { it.copy(transactionDate = value) }

    fun addLine() = _ui.update { it.copy(lines = it.lines + EditableDetailLine()) }

    fun removeLine(id: String) = _ui.update { state ->
        // Never below two: a journal with one line cannot balance.
        if (state.lines.size <= 2) state else state.copy(lines = state.lines.filterNot { it.id == id })
    }

    fun updateLine(id: String, transform: (EditableDetailLine) -> EditableDetailLine) =
        _ui.update { state ->
            state.copy(lines = state.lines.map { if (it.id == id) transform(it) else it })
        }

    fun applyTemplate(template: JournalTemplate?) {
        if (template == null) {
            _ui.update { it.copy(selectedTemplate = null) }
            return
        }
        _ui.update { state ->
            val details = template.details.orEmpty()
            state.copy(
                selectedTemplate = template,
                journalType = template.journalType ?: state.journalType,
                description = template.description ?: state.description,
                lines = if (details.isEmpty()) {
                    state.lines
                } else {
                    details.map { detail ->
                        EditableDetailLine(
                            account = detail.account?.toString().orEmpty(),
                            child = detail.child?.toString().orEmpty(),
                            description = detail.description.orEmpty(),
                            debit = detail.debit?.let { "%.2f".format(it) }.orEmpty(),
                            credit = detail.credit?.let { "%.2f".format(it) }.orEmpty(),
                            fund = detail.fund.orEmpty(),
                        )
                    }
                },
            )
        }
    }

    fun submit(onCreated: () -> Unit) {
        val state = _ui.value
        if (!state.canSubmit) return
        _ui.update { it.copy(isSubmitting = true, error = null) }

        viewModelScope.launch {
            val today = LocalDate.now().toString()
            // Lines with neither a debit nor a credit are placeholders the
            // user never filled in, not zero-value postings.
            val details = state.lines.mapIndexedNotNull { index, line ->
                val debit = line.debit.toDoubleOrNull() ?: 0.0
                val credit = line.credit.toDoubleOrNull() ?: 0.0
                if (debit <= 0 && credit <= 0) return@mapIndexedNotNull null
                CreateJournalDetailRequest(
                    journalId = 0,
                    journalSubid = index + 1,
                    account = line.account.toIntOrNull(),
                    child = line.child.toIntOrNull(),
                    description = line.description.ifBlank { null },
                    debit = debit.takeIf { it > 0 },
                    credit = credit.takeIf { it > 0 },
                    createDate = today,
                    createUser = JournalDetailViewModel.MOBILE_USER,
                    fund = line.fund.ifBlank { null },
                )
            }

            runCatching {
                ledger.createFullJournal(
                    CreateFullJournalRequest(
                        description = state.description,
                        createUser = JournalDetailViewModel.MOBILE_USER,
                        transactionDate = state.transactionDate.toString(),
                        type = state.journalType.ifBlank { "JE" },
                        amount = state.amount.toDoubleOrNull(),
                        partyId = state.partyId.ifBlank { null },
                        templateRef = state.selectedTemplate?.templateRef,
                        details = details.ifEmpty { null },
                    )
                )
            }
                .onSuccess {
                    _ui.update { it.copy(isSubmitting = false) }
                    onCreated()
                }
                .onFailure { error ->
                    _ui.update { it.copy(isSubmitting = false, error = error.userMessage()) }
                }
        }
    }
}
