package com.nobleledger.mobile.ui.journals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.BulkJournalResponse
import com.nobleledger.mobile.data.model.CurrentPeriod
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
import kotlin.math.abs

/** Per-journal line sums, which decide whether an entry can be booked. */
data class JournalBalance(val debit: Double, val credit: Double)

data class JournalBookingUiState(
    val journals: List<JournalHeader> = emptyList(),
    val balanceByJournal: Map<Int, JournalBalance> = emptyMap(),
    val currentPeriod: CurrentPeriod? = null,
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val bulkResult: BulkJournalResponse? = null,
) {
    /** Eligible for booking: open and not yet booked. */
    val openJournals: List<JournalHeader>
        get() = journals
            .filter { it.status == "OPEN" && it.booked != true }
            .sortedByDescending { it.journalId }

    fun isBalanced(journal: JournalHeader): Boolean {
        val sums = balanceByJournal[journal.journalId] ?: return false
        return abs(sums.debit - sums.credit) < 0.005
    }

    val balancedJournals: List<JournalHeader> get() = openJournals.filter { isBalanced(it) }
    val unbalancedCount: Int get() = openJournals.size - balancedJournals.size
    val openTotal: Double get() = openJournals.sumOf { it.amount ?: 0.0 }
    val canBook: Boolean
        get() = balancedJournals.isNotEmpty() && !isSubmitting && currentPeriod != null
}

/**
 * Booking and closing open GL journals in bulk.
 *
 * Booking flips the booked flag and triggers regeneration of the account
 * balances server-side. The server enforces separation of duties per journal:
 * the creator of a journal cannot book or close it.
 */
@HiltViewModel
class JournalBookingViewModel @Inject constructor(
    private val ledger: LedgerRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(JournalBookingUiState())
    val ui: StateFlow<JournalBookingUiState> = _ui.asStateFlow()

    init {
        refresh()
    }

    fun dismissBulkResult() = _ui.update { it.copy(bulkResult = null) }

    fun refresh() {
        _ui.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching { ledger.journalHeaders() }
                .onSuccess { list -> _ui.update { it.copy(journals = list) } }
                .onFailure { error -> _ui.update { it.copy(error = error.userMessage()) } }

            _ui.update {
                it.copy(currentPeriod = runCatching { ledger.currentActivePeriod() }.getOrNull())
            }

            // Line sums decide the balanced/unbalanced state per entry.
            val sums = runCatching { ledger.openJournalDetails() }
                .map { details ->
                    details.groupBy { it.journalId }
                        .mapNotNull { (journalId, lines) ->
                            journalId?.let {
                                it to JournalBalance(
                                    debit = lines.sumOf { line -> line.debit ?: 0.0 },
                                    credit = lines.sumOf { line -> line.credit ?: 0.0 },
                                )
                            }
                        }
                        .toMap()
                }
                .getOrDefault(emptyMap())

            _ui.update { it.copy(balanceByJournal = sums, isLoading = false) }
        }
    }

    fun bookBalanced() {
        val state = _ui.value
        val period = state.currentPeriod ?: return
        if (state.isSubmitting || state.balancedJournals.isEmpty()) return

        _ui.update { it.copy(isSubmitting = true, error = null) }
        viewModelScope.launch {
            runCatching {
                ledger.bulkBookJournals(
                    journalIds = state.balancedJournals.map { it.journalId }.sorted(),
                    period = period.periodId,
                    periodYear = period.periodYear,
                )
            }
                .onSuccess { result ->
                    _ui.update { it.copy(isSubmitting = false, bulkResult = result) }
                    refresh()
                }
                .onFailure { error ->
                    _ui.update { it.copy(isSubmitting = false, error = error.userMessage()) }
                }
        }
    }
}
