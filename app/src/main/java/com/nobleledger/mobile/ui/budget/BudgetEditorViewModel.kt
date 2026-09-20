package com.nobleledger.mobile.ui.budget

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.FundRef
import com.nobleledger.mobile.data.model.SetBudgetAmtsRequest
import com.nobleledger.mobile.data.remote.userMessage
import com.nobleledger.mobile.data.repository.BudgetRepository
import com.nobleledger.mobile.data.repository.LedgerRepository
import com.nobleledger.mobile.domain.BudgetMath
import com.nobleledger.mobile.domain.BudgetReport
import com.nobleledger.mobile.domain.EditableBudgetRow
import com.nobleledger.mobile.domain.SpreadMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt

data class BudgetEditorUiState(
    val funds: List<FundRef> = emptyList(),
    val selectedFund: String = "",
    val rows: List<EditableBudgetRow> = emptyList(),
    /** child → 12 prior-year actuals in display space, for Generate. */
    val priorActualByChild: Map<Int, List<Double>> = emptyMap(),
    val growthPct: Double = 0.0,
    val weight: Double = 1.0,
    val spreadMode: SpreadMode = SpreadMode.Seasonal,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
    val banner: String? = null,
    /** Set when switching funds would discard unsaved edits. */
    val pendingFund: String? = null,
) {
    val dirtyRows: List<EditableBudgetRow> get() = rows.filter { it.isDirty }
    val dirtyCount: Int get() = dirtyRows.size
    val revenueRows: List<EditableBudgetRow> get() = rows.filter { it.isRevenue }
    val expenseRows: List<EditableBudgetRow> get() = rows.filter { !it.isRevenue }

    val fundName: String
        get() = funds.firstOrNull { it.fund == selectedFund }?.displayName ?: selectedFund

    val weightLabel: String
        get() = when {
            weight < 0.01 -> "prior budget"
            weight >= 0.99 -> "prior actuals"
            else -> "${(weight * 100).roundToInt()}% actuals"
        }
}

/**
 * The write counterpart to the read-only budget screens.
 *
 * Rows are edited in display space (everything positive) and flipped back to
 * the ledger's credit-natured convention on save.
 */
@HiltViewModel
class BudgetEditorViewModel @Inject constructor(
    private val budget: BudgetRepository,
    private val ledger: LedgerRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(BudgetEditorUiState())
    val ui: StateFlow<BudgetEditorUiState> = _ui.asStateFlow()

    init {
        initialLoad()
    }

    fun setGrowthPct(value: Double) = _ui.update { it.copy(growthPct = value) }
    fun setWeight(value: Double) = _ui.update { it.copy(weight = value) }
    fun setSpreadMode(mode: SpreadMode) = _ui.update { it.copy(spreadMode = mode) }
    fun dismissPendingFund() = _ui.update { it.copy(pendingFund = null) }

    fun requestFund(fund: String) {
        val state = _ui.value
        if (fund == state.selectedFund) return
        if (state.dirtyCount > 0) {
            _ui.update { it.copy(pendingFund = fund) }
        } else {
            selectFund(fund)
        }
    }

    fun confirmPendingFund() {
        val fund = _ui.value.pendingFund ?: return
        _ui.update { it.copy(pendingFund = null) }
        selectFund(fund)
    }

    private fun selectFund(fund: String) {
        _ui.update { it.copy(selectedFund = fund) }
        loadFund()
    }

    fun updateRow(child: Int, months: List<Double>) = _ui.update { state ->
        state.copy(
            rows = state.rows.map { if (it.child == child) it.copy(months = months) else it }
        )
    }

    fun updateMonth(child: Int, monthIndex: Int, value: Double) = _ui.update { state ->
        state.copy(
            rows = state.rows.map { row ->
                if (row.child != child) return@map row
                row.copy(months = row.months.mapIndexed { i, old -> if (i == monthIndex) value else old })
            }
        )
    }

    fun generateAll() {
        _ui.update { state ->
            state.copy(
                rows = state.rows.map { row ->
                    row.copy(
                        months = BudgetMath.generate(
                            priorActual = state.priorActualByChild[row.child] ?: List(12) { 0.0 },
                            existingBudget = row.months,
                            growthPct = state.growthPct,
                            weight = state.weight,
                        )
                    )
                }
            )
        }
        flash("Generated ${_ui.value.rows.size} accounts — review, then Save")
    }

    fun spreadAll() {
        _ui.update { state ->
            state.copy(
                rows = state.rows.map { it.copy(months = BudgetMath.spread(it.annual, state.spreadMode)) }
            )
        }
        flash("Spread ${_ui.value.rows.size} annuals — review, then Save")
    }

    fun generateRow(child: Int) = _ui.update { state ->
        state.copy(
            rows = state.rows.map { row ->
                if (row.child != child) return@map row
                row.copy(
                    months = BudgetMath.generate(
                        priorActual = state.priorActualByChild[child] ?: List(12) { 0.0 },
                        existingBudget = row.months,
                        growthPct = state.growthPct,
                        weight = state.weight,
                    )
                )
            }
        )
    }

    fun spreadRow(child: Int, annual: Double, mode: SpreadMode) = _ui.update { state ->
        state.copy(
            rows = state.rows.map { row ->
                if (row.child == child) row.copy(months = BudgetMath.spread(annual, mode)) else row
            }
        )
    }

    fun initialLoad() {
        _ui.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching { ledger.funds() }
                .onSuccess { funds ->
                    _ui.update { it.copy(funds = funds, selectedFund = defaultFund(funds)) }
                }
                .onFailure { error ->
                    _ui.update { it.copy(isLoading = false, error = error.userMessage()) }
                    return@launch
                }

            // Prior-year actuals (all-funds aggregate) for Generate, flipped
            // into display space to match the editor's rows.
            runCatching { ledger.accounts() }.getOrNull()?.let { accounts ->
                val prior = accounts.associate { account ->
                    val sign = if (account.isRevenueAccount) -1.0 else 1.0
                    account.child to account.monthlyPrevious.map { BudgetReport.flip(it, sign) }
                }
                _ui.update { it.copy(priorActualByChild = prior) }
            }

            loadFund()
        }
    }

    private fun loadFund() {
        val fund = _ui.value.selectedFund
        if (fund.isEmpty()) {
            _ui.update { it.copy(isLoading = false) }
            return
        }
        _ui.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            runCatching { budget.budgetAccounts(fund) }
                .onSuccess { accounts ->
                    val rows = accounts
                        .filter { it.isRevenue || it.isExpense }
                        .sortedWith(
                            compareBy({ if (it.isRevenue) 0 else 1 }, { it.account }, { it.child })
                        )
                        .map { EditableBudgetRow.from(it) }
                    _ui.update { it.copy(rows = rows, isLoading = false) }
                }
                .onFailure { error ->
                    _ui.update { it.copy(isLoading = false, error = error.userMessage()) }
                }
        }
    }

    /**
     * Writes each changed row. Sequential rather than fanned out, and each
     * failure is counted rather than aborting the rest: a half-saved budget
     * the user can see is better than an all-or-nothing that loses the lot.
     */
    fun save() {
        val state = _ui.value
        val dirty = state.dirtyRows
        if (dirty.isEmpty() || state.isSaving) return

        _ui.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            var failures = 0
            for (row in dirty) {
                val ok = runCatching {
                    budget.setBudgetAmts(
                        SetBudgetAmtsRequest.of(
                            account = row.account,
                            child = row.child,
                            fund = state.selectedFund,
                            monthly = row.rawMonths,
                        )
                    )
                }.isSuccess
                if (!ok) failures++
            }
            _ui.update { it.copy(isSaving = false) }

            flash(
                if (failures == 0) {
                    "Saved ${dirty.size} account${if (dirty.size == 1) "" else "s"}"
                } else {
                    "Saved ${dirty.size - failures} of ${dirty.size} — $failures failed"
                }
            )
            // Reset dirty state from server truth.
            loadFund()
        }
    }

    private fun flash(message: String) {
        _ui.update { it.copy(banner = message) }
        viewModelScope.launch {
            delay(2_500)
            _ui.update { if (it.banner == message) it.copy(banner = null) else it }
        }
    }

    /** Prefer the operating fund, matching the web's default. */
    private fun defaultFund(funds: List<FundRef>): String =
        funds.firstOrNull {
            it.fund.contains("oper", ignoreCase = true) ||
                it.description.orEmpty().contains("oper", ignoreCase = true)
        }?.fund ?: funds.firstOrNull()?.fund.orEmpty()
}
