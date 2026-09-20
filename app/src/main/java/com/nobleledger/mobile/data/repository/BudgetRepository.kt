package com.nobleledger.mobile.data.repository

import com.nobleledger.mobile.data.model.BudgetAccount
import com.nobleledger.mobile.data.model.SetBudgetAmtsRequest
import com.nobleledger.mobile.data.remote.NobleLedgerApi
import com.nobleledger.mobile.domain.BudgetReport
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BudgetRepository @Inject constructor(
    private val api: NobleLedgerApi,
    private val ledger: LedgerRepository,
) {
    /**
     * Loads the enriched chart of accounts and derives the budget report for
     * the current fiscal year. Reuses `/account_balances` (all funds) and the
     * server's active period for the year; months-elapsed is a client calc.
     */
    suspend fun report(): BudgetReport {
        val accounts = ledger.accounts()
        val year = ledger.currentFiscalYear()
        // Matches noble-web: completed calendar months, floored at 1.
        val monthsElapsed = (LocalDate.now().monthValue - 1).coerceAtLeast(1)
        return BudgetReport.build(accounts, year, monthsElapsed)
    }

    /** The per-fund budget grid (budget_1..12 pivoted from gl_account_amts). */
    suspend fun budgetAccounts(fund: String): List<BudgetAccount> = api.fetchBudgetAccounts(fund)

    /** Overwrites one account's 12 monthly budgets for a fund. */
    suspend fun setBudgetAmts(body: SetBudgetAmtsRequest) = api.setBudgetAmts(body)
}
