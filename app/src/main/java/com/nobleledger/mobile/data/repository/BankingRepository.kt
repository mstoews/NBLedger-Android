package com.nobleledger.mobile.data.repository

import com.nobleledger.mobile.data.model.BankAccount
import com.nobleledger.mobile.data.model.CashMovement
import com.nobleledger.mobile.data.model.CreateLinkTokenRequest
import com.nobleledger.mobile.data.model.ExchangeTokenRequest
import com.nobleledger.mobile.data.remote.NobleLedgerApi
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BankingRepository @Inject constructor(
    private val api: NobleLedgerApi,
) {
    suspend fun accounts(): List<BankAccount> = api.fetchBankAccounts()

    /**
     * Cash movements for one bank account over a required window — the server
     * refuses an unbounded "recent" list.
     */
    suspend fun cashMovements(
        bankAccountId: String,
        from: LocalDate,
        to: LocalDate,
        outstandingOnly: Boolean = false,
    ): List<CashMovement> = api.fetchCashMovements(
        bankAccountId = bankAccountId,
        dateFrom = from.toString(),
        dateTo = to.toString(),
        outstandingOnly = if (outstandingOnly) true else null,
    )

    /** Pass [itemId] to re-link an existing Item (Plaid "update mode"). */
    suspend fun createLinkToken(itemId: String? = null): String {
        val item = itemId?.takeIf { it.isNotEmpty() }
        val response = if (item == null) {
            api.createLinkToken()
        } else {
            api.createLinkTokenForItem(CreateLinkTokenRequest(item))
        }
        return response.linkToken
    }

    suspend fun exchangePublicToken(publicToken: String) =
        api.exchangePublicToken(ExchangeTokenRequest(publicToken))

    /**
     * Manual "sync now". Ingest is normally webhook-driven; this is the only
     * path for an Item whose webhook Plaid cannot reach, so it stays an
     * explicit user action rather than something a screen calls on appear.
     */
    suspend fun syncTransactions(itemId: String? = null) =
        api.syncBankTransactions(itemId?.takeIf { it.isNotEmpty() })
}
