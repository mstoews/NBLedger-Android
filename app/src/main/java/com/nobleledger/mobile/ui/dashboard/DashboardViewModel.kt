package com.nobleledger.mobile.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.auth.AuthStore
import com.nobleledger.mobile.data.model.Account
import com.nobleledger.mobile.data.model.ArTransaction
import com.nobleledger.mobile.data.model.JournalHeader
import com.nobleledger.mobile.data.model.Payment
import com.nobleledger.mobile.data.repository.LedgerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class DashboardUiState(
    val userName: String = "",
    val companyName: String = "",
    val accounts: List<Account> = emptyList(),
    val payments: List<Payment> = emptyList(),
    val arTransactions: List<ArTransaction> = emptyList(),
    val journals: List<JournalHeader> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val ledger: LedgerRepository,
    private val authStore: AuthStore,
) : ViewModel() {

    private val _ui = MutableStateFlow(DashboardUiState())
    val ui: StateFlow<DashboardUiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            val session = authStore.session.first()
            _ui.update { it.copy(userName = session.userName, companyName = session.companyName) }
            refresh()
        }
    }

    fun refresh() {
        _ui.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            try {
                coroutineScope {
                    val accounts = async { runCatching { ledger.accounts() }.getOrDefault(emptyList()) }
                    val journals = async { runCatching { ledger.journalHeaders() }.getOrDefault(emptyList()) }
                    val payments = async { runCatching { ledger.apTransactions() }.getOrDefault(emptyList()) }
                    val ar = async { runCatching { ledger.arTransactions() }.getOrDefault(emptyList()) }
                    _ui.update {
                        it.copy(
                            accounts = accounts.await(),
                            journals = journals.await(),
                            payments = payments.await(),
                            arTransactions = ar.await(),
                            isLoading = false,
                        )
                    }
                }
            } catch (t: Throwable) {
                _ui.update { it.copy(isLoading = false, error = t.localizedMessage) }
            }
        }
    }
}

// ── Derived values (pure, kept outside the VM for easy reuse in composables) ────

val DashboardUiState.totalAssets: Double
    get() = accounts.filter { it.acctType?.lowercase() == "assets" }.mapNotNull { it.balance }.sum()

val DashboardUiState.totalLiabilities: Double
    get() = accounts.filter { it.acctType?.lowercase() == "liabilities" }.mapNotNull { it.balance }.sum()

val DashboardUiState.totalEquity: Double
    get() = accounts.filter { it.acctType?.lowercase() == "net assets" }.mapNotNull { it.balance }.sum()

val DashboardUiState.netPosition: Double get() = totalAssets - totalLiabilities

val DashboardUiState.openAR: List<ArTransaction>
    get() = arTransactions.filter {
        val s = it.status?.uppercase().orEmpty(); s == "OPEN" || s == "PARTIAL"
    }
val DashboardUiState.arOutstanding: Double get() = openAR.sumOf { it.remainingBalance }
val DashboardUiState.arOverdue: List<ArTransaction>
    get() = openAR.filter { daysBetween(it.dueDate)?.let { d -> d > 0 } == true }
val DashboardUiState.arDueWithin7: List<ArTransaction>
    get() = openAR.filter { daysBetween(it.dueDate)?.let { d -> d in -7..0 } == true }
val DashboardUiState.arReceivedThisMonth: Double
    get() = arTransactions.filter { it.datePaid.isInCurrentMonth() }
        .mapNotNull { it.amountReceived }.sum()
val DashboardUiState.arAgingBuckets: List<AgingBucket>
    get() = computeAgingBuckets(openAR.map { it.dueDate to it.remainingBalance })

val DashboardUiState.openAP: List<Payment>
    get() = payments.filter { it.status?.uppercase() == "OPEN" }
val DashboardUiState.apOutstanding: Double get() = openAP.sumOf { it.remainingBalance }
val DashboardUiState.apOverdue: List<Payment>
    get() = openAP.filter { daysBetween(it.dueDate)?.let { d -> d > 0 } == true }
val DashboardUiState.apDueWithin7: List<Payment>
    get() = openAP.filter { daysBetween(it.dueDate)?.let { d -> d in -7..0 } == true }
val DashboardUiState.apPaidThisMonth: Double
    get() = payments.filter { it.datePaid.isInCurrentMonth() }
        .mapNotNull { it.amountPaid }.sum()
val DashboardUiState.apAgingBuckets: List<AgingBucket>
    get() = computeAgingBuckets(openAP.map { it.dueDate to it.remainingBalance })

val DashboardUiState.currentPeriod: Int get() = LocalDate.now().monthValue

private fun Account.periodValue(period: Int): Double = when (period) {
    1 -> period1 ?: 0.0
    2 -> period2 ?: 0.0
    3 -> period3 ?: 0.0
    4 -> period4 ?: 0.0
    5 -> period5 ?: 0.0
    6 -> period6 ?: 0.0
    7 -> period7 ?: 0.0
    8 -> period8 ?: 0.0
    9 -> period9 ?: 0.0
    10 -> period10 ?: 0.0
    11 -> period11 ?: 0.0
    12 -> period12 ?: 0.0
    else -> 0.0
}

private fun Account.budgetValue(period: Int): Double = when (period) {
    1 -> budget1 ?: 0.0
    2 -> budget2 ?: 0.0
    3 -> budget3 ?: 0.0
    4 -> budget4 ?: 0.0
    5 -> budget5 ?: 0.0
    6 -> budget6 ?: 0.0
    7 -> budget7 ?: 0.0
    8 -> budget8 ?: 0.0
    9 -> budget9 ?: 0.0
    10 -> budget10 ?: 0.0
    11 -> budget11 ?: 0.0
    12 -> budget12 ?: 0.0
    else -> 0.0
}

fun DashboardUiState.monthlyRevenue(period: Int): Double =
    accounts.filter {
        val t = it.acctType?.lowercase(); t == "revenue" || t == "income"
    }.sumOf { it.periodValue(period) }

fun DashboardUiState.monthlyExpenses(period: Int): Double =
    accounts.filter { it.acctType?.lowercase() == "expense" }
        .sumOf { it.periodValue(period) }

data class CashFlowPoint(val period: Int, val revenue: Double, val expenses: Double) {
    val net: Double get() = revenue - expenses
}

val DashboardUiState.cashFlowData: List<CashFlowPoint>
    get() {
        val start = maxOf(1, currentPeriod - 5)
        return (start..currentPeriod).map { CashFlowPoint(it, monthlyRevenue(it), monthlyExpenses(it)) }
    }

val DashboardUiState.ytdActualRevenue: Double
    get() = (1..currentPeriod).sumOf { monthlyRevenue(it) }
val DashboardUiState.ytdBudgetRevenue: Double
    get() {
        val accts = accounts.filter { val t = it.acctType?.lowercase(); t == "revenue" || t == "income" }
        return (1..currentPeriod).sumOf { p -> accts.sumOf { it.budgetValue(p) } }
    }
val DashboardUiState.ytdActualExpenses: Double
    get() = (1..currentPeriod).sumOf { monthlyExpenses(it) }
val DashboardUiState.ytdBudgetExpenses: Double
    get() {
        val accts = accounts.filter { it.acctType?.lowercase() == "expense" }
        return (1..currentPeriod).sumOf { p -> accts.sumOf { it.budgetValue(p) } }
    }

val DashboardUiState.unbookedJournals: List<JournalHeader>
    get() = journals.filter { it.booked != true }
val DashboardUiState.unbookedAmount: Double
    get() = unbookedJournals.mapNotNull { it.amount }.sum()
val DashboardUiState.recentEntries: List<JournalHeader>
    get() = journals.sortedByDescending { it.journalId }.take(5)

private fun String?.isInCurrentMonth(): Boolean {
    val d = parseDate(this) ?: return false
    return YearMonth.from(d) == YearMonth.now()
}
