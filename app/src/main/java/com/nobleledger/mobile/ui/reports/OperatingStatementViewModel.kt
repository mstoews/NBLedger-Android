package com.nobleledger.mobile.ui.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.ComparisonTrialBalanceRow
import com.nobleledger.mobile.data.model.CurrentPeriod
import com.nobleledger.mobile.data.model.FundRef
import com.nobleledger.mobile.data.remote.userMessage
import com.nobleledger.mobile.data.repository.LedgerRepository
import com.nobleledger.mobile.data.repository.ReportsRepository
import com.nobleledger.mobile.domain.OperatingStatement
import com.nobleledger.mobile.domain.StatementSpan
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OperatingStatementUiState(
    val grid: List<ComparisonTrialBalanceRow> = emptyList(),
    val funds: List<FundRef> = emptyList(),
    val selectedFund: String? = null,
    val period: CurrentPeriod? = null,
    val span: StatementSpan = StatementSpan.Month,
    val isLoading: Boolean = false,
    val error: String? = null,
) {
    val statement: OperatingStatement
        get() = OperatingStatement.build(grid, period?.periodId ?: 1, span)

    val headerTitle: String
        get() {
            val fundName = funds.firstOrNull { it.fund == selectedFund }?.description
                ?: selectedFund.orEmpty()
            val period = period ?: return fundName
            val scope = if (span == StatementSpan.Month) {
                "Period ${period.periodId}"
            } else {
                "Periods 1–${period.periodId}"
            }
            return "$fundName · $scope ${period.periodYear}"
        }
}

/**
 * Operating statement — actual against budget, for a period and year-to-date.
 *
 * Everything comes from one call: `comparison_trial_balance_by_fund` returns
 * actual, budget, opening and closing per account per period, so the month is
 * one row and year-to-date is a sum over periods 1...n.
 */
@HiltViewModel
class OperatingStatementViewModel @Inject constructor(
    private val reports: ReportsRepository,
    private val ledger: LedgerRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(OperatingStatementUiState())
    val ui: StateFlow<OperatingStatementUiState> = _ui.asStateFlow()

    init {
        load()
    }

    fun setSpan(span: StatementSpan) = _ui.update { it.copy(span = span) }

    fun selectFund(fund: String) {
        _ui.update { it.copy(selectedFund = fund) }
        loadGrid()
    }

    fun load() {
        _ui.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val period = runCatching { ledger.currentActivePeriod() }.getOrNull()
            // Without a period there is no statement to draw. Saying so beats
            // falling through to "No activity in this period", which blames
            // the books for a lookup that failed.
            if (period == null) {
                _ui.update {
                    it.copy(isLoading = false, error = "No active period is open.")
                }
                return@launch
            }
            _ui.update { it.copy(period = period) }

            // Funds come from the server, never a literal: the codes are
            // OPER / RES / CAP / SPE, not what the fund_code enum suggests.
            val funds = runCatching { ledger.funds() }.getOrDefault(emptyList())
            _ui.update { state ->
                state.copy(
                    funds = funds,
                    selectedFund = state.selectedFund
                        ?: funds.firstOrNull { it.fund.uppercase().startsWith("OPER") }?.fund
                        ?: funds.firstOrNull()?.fund,
                )
            }

            loadGrid()
        }
    }

    private fun loadGrid() {
        val fund = _ui.value.selectedFund ?: return
        val year = _ui.value.period?.periodYear ?: return

        // Drop the previous fund's rows BEFORE the fetch. Left in place, a
        // failed load keeps them on screen under the newly selected fund's
        // name — and the error is suppressed, because the error state only
        // shows on an empty grid. One fund's numbers under another fund's
        // heading is the worst thing this screen could do.
        _ui.update { it.copy(grid = emptyList(), error = null, isLoading = true) }

        viewModelScope.launch {
            runCatching { reports.comparisonTrialBalance(fund, year) }
                .onSuccess { rows -> _ui.update { it.copy(grid = rows, isLoading = false) } }
                .onFailure { error ->
                    _ui.update { it.copy(isLoading = false, error = error.userMessage()) }
                }
        }
    }
}
