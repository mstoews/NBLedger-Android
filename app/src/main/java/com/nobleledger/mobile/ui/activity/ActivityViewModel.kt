package com.nobleledger.mobile.ui.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.AgingBill
import com.nobleledger.mobile.data.model.ArTransaction
import com.nobleledger.mobile.data.remote.userMessage
import com.nobleledger.mobile.data.repository.AuthRepository
import com.nobleledger.mobile.data.repository.LedgerRepository
import com.nobleledger.mobile.data.repository.PayablesRepository
import com.nobleledger.mobile.data.repository.ReceivablesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** One row of the unified feed: money out (an AP bill) or money in (a receipt). */
sealed interface ActivityItem {
    data class Bill(val bill: AgingBill) : ActivityItem
    data class Receipt(val transaction: ArTransaction) : ActivityItem

    val id: String
        get() = when (this) {
            is Bill -> "ap-${bill.journalId}"
            is Receipt -> "ar-${transaction.id}"
        }

    /** ISO `yyyy-MM-dd` strings sort correctly lexicographically. */
    val sortDate: String
        get() = when (this) {
            is Bill -> bill.transactionDate
            is Receipt -> transaction.transactionDate.orEmpty()
        }

    val isMoneyIn: Boolean get() = this is Receipt
}

enum class ActivitySegment { All, SignOff }

data class ActivityUiState(
    val segment: ActivitySegment = ActivitySegment.All,
    val bills: List<AgingBill> = emptyList(),
    val arTransactions: List<ArTransaction> = emptyList(),
    val vendorNames: Map<String, String> = emptyMap(),
    val customerNames: Map<String, String> = emptyMap(),
    val readOnlyRole: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
) {
    val signOffBills: List<AgingBill> get() = bills.filter { it.awaitsSignOff }

    val feed: List<ActivityItem>
        get() = (bills.map { ActivityItem.Bill(it) } +
            arTransactions.map { ActivityItem.Receipt(it) })
            .sortedByDescending { it.sortDate }

    fun partyName(item: ActivityItem): String? = when (item) {
        is ActivityItem.Bill -> vendorNames[item.bill.vendorId]
        is ActivityItem.Receipt -> item.transaction.customerId?.let { customerNames[it] }
    }
}

/**
 * The Activity tab — a unified feed of AP bills and AR receipts, with a
 * "Needs sign-off" segment fed by the bill-approval queue.
 */
@HiltViewModel
class ActivityViewModel @Inject constructor(
    private val payables: PayablesRepository,
    private val receivables: ReceivablesRepository,
    private val ledger: LedgerRepository,
    private val auth: AuthRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(ActivityUiState())
    val ui: StateFlow<ActivityUiState> = _ui.asStateFlow()

    init {
        refresh()
    }

    fun setSegment(segment: ActivitySegment) = _ui.update { it.copy(segment = segment) }

    fun refresh() {
        _ui.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val year = ledger.currentFiscalYear()

            // One read serves both the AP side of the feed and the sign-off
            // filter.
            runCatching { payables.agingBills(periodYear = year, status = "ALL") }
                .onSuccess { bills -> _ui.update { it.copy(bills = bills) } }
                .onFailure { error -> _ui.update { it.copy(error = error.userMessage()) } }

            runCatching { receivables.transactions() }
                .onSuccess { list -> _ui.update { it.copy(arTransactions = list) } }
                .onFailure { error ->
                    _ui.update { if (it.error == null) it.copy(error = error.userMessage()) else it }
                }

            // Feed loaded — a failure past this point should not blank the screen.
            _ui.update { state ->
                if (state.error != null && (state.bills.isNotEmpty() || state.arTransactions.isNotEmpty())) {
                    state.copy(error = null)
                } else {
                    state
                }
            }

            _ui.update { it.copy(vendorNames = payables.vendorNames()) }

            runCatching { receivables.customers() }.getOrNull()?.let { customers ->
                _ui.update { state ->
                    state.copy(customerNames = customers.associate { it.customerId to it.customerName })
                }
            }

            runCatching { auth.profile() }.getOrNull()?.let { profile ->
                _ui.update { it.copy(readOnlyRole = profile.isReadOnlyRole) }
            }

            _ui.update { it.copy(isLoading = false) }
        }
    }
}
