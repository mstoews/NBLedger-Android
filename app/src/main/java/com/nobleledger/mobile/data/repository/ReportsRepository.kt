package com.nobleledger.mobile.data.repository

import com.nobleledger.mobile.data.model.CashPositionResponse
import com.nobleledger.mobile.data.model.ComparisonTrialBalanceRow
import com.nobleledger.mobile.data.model.FundTarget
import com.nobleledger.mobile.data.remote.NobleLedgerApi
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReportsRepository @Inject constructor(
    private val api: NobleLedgerApi,
) {
    /**
     * Per-period comparison trial balance for one fund and year. The whole
     * operating statement comes from this one call.
     */
    suspend fun comparisonTrialBalance(fund: String, year: Int): List<ComparisonTrialBalanceRow> =
        api.fetchComparisonTrialBalance(fund, year)

    /**
     * Board-set targets, one row per fund that has one. Funds without a target
     * are absent — the caller must not read absence as a target of zero.
     */
    suspend fun fundTargets(): List<FundTarget> = api.fetchFundTargets()

    /** Cash balances per cash account × fund at each anchor in the range. */
    suspend fun cashPosition(
        from: LocalDate,
        to: LocalDate,
        interval: String = "monthly",
    ): CashPositionResponse = api.fetchCashPosition(from.toString(), to.toString(), interval)
}
