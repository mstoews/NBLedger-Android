package com.nobleledger.mobile.ui.payables

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.AgingBill
import com.nobleledger.mobile.data.remote.userMessage
import com.nobleledger.mobile.data.repository.AuthRepository
import com.nobleledger.mobile.data.repository.LedgerRepository
import com.nobleledger.mobile.data.repository.PayablesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** How the queue is sliced. Spans both the GL lifecycle and settlement state. */
enum class APFilterTab(val label: String) {
    Open("Open"),
    Drafts("Drafts"),
    Paid("Paid"),
    All("All"),
}

data class PayablesUiState(
    val bills: List<AgingBill> = emptyList(),
    val vendorNames: Map<String, String> = emptyMap(),
    val filter: APFilterTab = APFilterTab.Open,
    val periodYear: Int = LocalDate.now().year,
    val readOnlyRole: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
) {
    private val filtered: List<AgingBill>
        get() = when (filter) {
            // Owed money: posted to the ledger and not yet settled. A draft is
            // not yet a liability, so it gets its own tab rather than padding
            // this one.
            APFilterTab.Open -> bills.filter { it.isPosted && !it.isPaid }
            APFilterTab.Drafts -> bills.filter { it.isDraft }
            APFilterTab.Paid -> bills.filter { it.isPaid }
            APFilterTab.All -> bills
        }

    /** Most overdue first, then by due date — this screen is read by urgency. */
    val sorted: List<AgingBill>
        get() = filtered.sortedWith(
            compareByDescending<AgingBill> { overdueDays(it.dueDate) ?: -1 }
                .thenBy { it.dueDate }
        )

    val outstanding: Double
        get() = bills.filter { it.isPosted && !it.isPaid }.sumOf { it.remainderValue }

    val overdue: Double
        get() = bills
            .filter { it.isPosted && !it.isPaid && overdueDays(it.dueDate) != null }
            .sumOf { it.remainderValue }

    val emptyMessage: String
        get() = when (filter) {
            APFilterTab.Open -> "Nothing outstanding in $periodYear."
            APFilterTab.Drafts -> "No unposted bills."
            APFilterTab.Paid -> "No settled bills in $periodYear."
            APFilterTab.All -> "No bills in $periodYear."
        }
}

/** Days past due, or null when the bill is not overdue. */
fun overdueDays(dueDate: String?): Int? {
    val due = com.nobleledger.mobile.util.parseServerDate(dueDate) ?: return null
    val days = java.time.temporal.ChronoUnit.DAYS.between(due, LocalDate.now()).toInt()
    return if (days > 0) days else null
}

/**
 * Payables — what the tenant owes, by period.
 *
 * Built on the bills surface: the `ap_transactions` family this screen was
 * originally written against was deleted server-side, and the live source of
 * truth is `read_aging_bills_by_period` over ap_bills / gl_journal_header.
 *
 * Creating a payable is deliberately absent: bills enter through the capture
 * flow's `create_bill`, and the deleted routes had no replacement for a
 * hand-entered AP transaction.
 */
@HiltViewModel
class PayablesViewModel @Inject constructor(
    private val payables: PayablesRepository,
    private val ledger: LedgerRepository,
    private val auth: AuthRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(PayablesUiState())
    val ui: StateFlow<PayablesUiState> = _ui.asStateFlow()

    init {
        refresh()
    }

    fun setFilter(tab: APFilterTab) = _ui.update { it.copy(filter = tab) }

    fun refresh() {
        _ui.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val year = ledger.currentFiscalYear()
            _ui.update { it.copy(periodYear = year) }

            // ALL, then filtered on the client: the server's `status` query
            // narrows by journal lifecycle, while the tabs here span both that
            // and the settlement state.
            runCatching { payables.agingBills(periodYear = year, status = "ALL") }
                .onSuccess { bills -> _ui.update { it.copy(bills = bills) } }
                .onFailure { error -> _ui.update { it.copy(error = error.userMessage()) } }

            _ui.update { it.copy(vendorNames = payables.vendorNames()) }

            runCatching { auth.profile() }.getOrNull()?.let { profile ->
                _ui.update { it.copy(readOnlyRole = profile.isReadOnlyRole) }
            }

            _ui.update { it.copy(isLoading = false) }
        }
    }
}
