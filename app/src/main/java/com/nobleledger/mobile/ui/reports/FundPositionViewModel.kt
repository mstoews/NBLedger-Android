package com.nobleledger.mobile.ui.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.ComparisonTrialBalanceRow
import com.nobleledger.mobile.data.model.CurrentPeriod
import com.nobleledger.mobile.data.repository.LedgerRepository
import com.nobleledger.mobile.data.repository.ReportsRepository
import com.nobleledger.mobile.domain.FundPositionReport
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.abs

data class FundPositionUiState(
    val report: FundPositionReport? = null,
    val period: CurrentPeriod? = null,
    /** Funds whose journals do not balance within the fund. */
    val unbalancedFunds: List<String> = emptyList(),
    /** Funds left out of the report entirely because their balances would not load. */
    val unloadedFunds: List<String> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
) {
    val headerTitle: String
        get() = period?.let { "As at period ${it.periodId} ${it.periodYear}" } ?: "Position"
}

/**
 * Fund position against board target — opening, movement, closing, gap.
 *
 * For a condominium corporation this is the report with statutory weight:
 * owners and auditors ask whether the reserve fund holds what the board
 * resolved it should hold.
 */
@HiltViewModel
class FundPositionViewModel @Inject constructor(
    private val reports: ReportsRepository,
    private val ledger: LedgerRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(FundPositionUiState())
    val ui: StateFlow<FundPositionUiState> = _ui.asStateFlow()

    init {
        load()
    }

    fun load() {
        _ui.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val period = runCatching { ledger.currentActivePeriod() }.getOrNull()
            if (period == null) {
                _ui.update { it.copy(isLoading = false, error = "No active period is open.") }
                return@launch
            }
            _ui.update { it.copy(period = period) }

            // Funds and their codes come from the server; nothing here is
            // keyed off a literal fund code.
            val funds = runCatching { ledger.funds() }.getOrDefault(emptyList())
            val targets = runCatching { reports.fundTargets() }.getOrDefault(emptyList())

            // One grid per fund, sequentially — four funds is not worth
            // fanning out with mixed error handling.
            val grids = mutableMapOf<String, List<ComparisonTrialBalanceRow>>()
            val unbalanced = mutableListOf<String>()
            val unloaded = mutableListOf<String>()

            for (fund in funds) {
                val grid = runCatching {
                    reports.comparisonTrialBalance(fund.fund, period.periodYear)
                }.getOrNull()

                if (grid == null) {
                    // A fund whose trial balance did not load has no position —
                    // which is NOT a position of zero. Left silent it would
                    // show $0.00 and be totalled as such, understating the
                    // corporation by whatever that fund holds.
                    unloaded += fund.fund
                    continue
                }
                grids[fund.fund] = grid

                val fromBalanceSheet = FundPositionReport
                    .build(mapOf(fund.fund to grid), listOf(fund), emptyList(), period.periodId)
                    .positions.firstOrNull()?.movement ?: 0.0
                val fromFlows = FundPositionReport.movementFromFlows(grid, period.periodId)
                // A cent of tolerance: these are two float sums over the same
                // decimals, not an equality of exact values.
                if (abs(fromBalanceSheet - fromFlows) > 0.01) unbalanced += fund.fund
            }

            if (grids.isEmpty() && funds.isNotEmpty()) {
                _ui.update { it.copy(isLoading = false, error = "Could not load fund balances.") }
                return@launch
            }

            // Funds that did not load are dropped from the report rather than
            // carried at zero, so no total silently includes them as empty.
            val loaded = funds.filter { grids.containsKey(it.fund) }
            _ui.update {
                it.copy(
                    report = FundPositionReport.build(grids, loaded, targets, period.periodId),
                    unbalancedFunds = unbalanced,
                    unloadedFunds = unloaded,
                    isLoading = false,
                )
            }
        }
    }
}
