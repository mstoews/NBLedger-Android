package com.nobleledger.mobile.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.AgingBill
import com.nobleledger.mobile.data.model.ArTransaction
import com.nobleledger.mobile.data.model.CashPositionResponse
import com.nobleledger.mobile.data.model.CashPositionRow
import com.nobleledger.mobile.data.model.FundRef
import com.nobleledger.mobile.data.repository.AuthRepository
import com.nobleledger.mobile.data.repository.LedgerRepository
import com.nobleledger.mobile.data.repository.PayablesRepository
import com.nobleledger.mobile.data.repository.ReceivablesRepository
import com.nobleledger.mobile.data.repository.ReportsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject
import kotlin.math.abs

/** One fund's cash, as the balances list renders it. */
data class FundBalance(
    val code: String,
    val name: String,
    val note: String,
    val balance: Double,
)

data class DashboardUiState(
    val companyName: String = "",
    val cash: CashPositionResponse? = null,
    /**
     * The asset accounts, used to keep the cash rows honest. The server's cash
     * filter is description-based and can leak expense accounts like "Bank
     * Charges" until its cash_flow_section column ships.
     */
    val assetChildren: Set<Int> = emptySet(),
    val funds: List<FundRef> = emptyList(),
    val bills: List<AgingBill> = emptyList(),
    val arTransactions: List<ArTransaction> = emptyList(),
    val vendorNames: Map<String, String> = emptyMap(),
    val readOnlyRole: Boolean = false,
    val isLoading: Boolean = false,
) {
    private fun cashRows(anchor: String?): List<CashPositionRow> {
        val response = cash ?: return emptyList()
        if (anchor == null) return emptyList()
        return response.rows.filter { row ->
            row.asOf == anchor && (assetChildren.isEmpty() || row.child in assetChildren)
        }
    }

    private val latestCashRows: List<CashPositionRow>
        get() = cashRows(cash?.anchors?.lastOrNull())

    val totalCash: Double get() = latestCashRows.sumOf { it.balanceValue }

    private val previousTotalCash: Double?
        get() {
            val anchors = cash?.anchors ?: return null
            if (anchors.size < 2) return null
            val rows = cashRows(anchors[anchors.size - 2])
            return if (rows.isEmpty()) null else rows.sumOf { it.balanceValue }
        }

    val cashTrendPercent: Double?
        get() {
            val previous = previousTotalCash ?: return null
            if (previous == 0.0) return null
            return (totalCash - previous) / abs(previous) * 100
        }

    val fundBalances: List<FundBalance>
        get() = latestCashRows
            .groupBy { it.fund }
            .map { (code, rows) ->
                FundBalance(
                    code = code,
                    name = funds.firstOrNull { it.fund == code }?.description ?: code,
                    note = rows.map { it.childDesc }.distinct().joinToString(" · "),
                    balance = rows.sumOf { it.balanceValue },
                )
            }
            .sortedByDescending { it.balance }

    /**
     * An aging bill's `status` is its settlement state: OPEN = unpaid,
     * CLOSED = paid. (`journal_status` is the separate GL lifecycle.)
     */
    val openAP: List<AgingBill> get() = bills.filter { !it.isPaid }
    val apOutstanding: Double get() = openAP.sumOf { it.remainderValue }

    val openAR: List<ArTransaction>
        get() = arTransactions.filter {
            val status = it.status?.uppercase().orEmpty()
            status == "OPEN" || status == "PARTIAL"
        }
    val arOutstanding: Double get() = openAR.sumOf { it.remainingBalance }

    val signOffBills: List<AgingBill> get() = bills.filter { it.awaitsSignOff }
}

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val ledger: LedgerRepository,
    private val reports: ReportsRepository,
    private val payables: PayablesRepository,
    private val receivables: ReceivablesRepository,
    private val auth: AuthRepository,
    authStore: com.nobleledger.mobile.data.auth.AuthStore,
) : ViewModel() {

    private val _ui = MutableStateFlow(DashboardUiState())
    val ui: StateFlow<DashboardUiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            authStore.session.collect { session ->
                _ui.update { it.copy(companyName = session.companyName) }
            }
        }
        refresh()
    }

    /**
     * Sequential reads, matching the iOS convention. Each section degrades on
     * its own: a dashboard missing one widget still beats a blank screen.
     */
    fun refresh() {
        _ui.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            runCatching { ledger.accounts() }
                .onSuccess { accounts ->
                    _ui.update { state ->
                        state.copy(
                            assetChildren = accounts
                                .filter { it.acctType?.lowercase() == "asset" }
                                .map { it.child }
                                .toSet(),
                        )
                    }
                }
                .onFailure { _ui.update { it.copy(assetChildren = emptySet()) } }

            // Previous month end plus current month end → hero total and the
            // month-to-date trend.
            val monthStart = LocalDate.now().withDayOfMonth(1)
            val cash = runCatching {
                reports.cashPosition(
                    from = monthStart.minusMonths(1),
                    to = monthStart.plusMonths(1).minusDays(1),
                    interval = "monthly",
                )
            }.getOrNull()
            _ui.update { it.copy(cash = cash) }

            _ui.update { it.copy(funds = runCatching { ledger.funds() }.getOrDefault(emptyList())) }

            _ui.update {
                it.copy(
                    arTransactions = runCatching { receivables.transactions() }
                        .getOrDefault(emptyList()),
                )
            }

            // One aging-bills read feeds both the AP outstanding total and the
            // sign-off list.
            val year = ledger.currentFiscalYear()
            _ui.update {
                it.copy(
                    bills = runCatching { payables.agingBills(periodYear = year, status = "ALL") }
                        .getOrDefault(emptyList()),
                )
            }

            _ui.update { it.copy(vendorNames = payables.vendorNames()) }

            runCatching { auth.profile() }.getOrNull()?.let { profile ->
                _ui.update { it.copy(readOnlyRole = profile.isReadOnlyRole) }
            }

            _ui.update { it.copy(isLoading = false) }
        }
    }
}
