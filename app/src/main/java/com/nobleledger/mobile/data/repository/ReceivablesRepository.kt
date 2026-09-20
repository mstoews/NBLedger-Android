package com.nobleledger.mobile.data.repository

import com.nobleledger.mobile.data.model.*
import com.nobleledger.mobile.data.remote.NobleLedgerApi
import javax.inject.Inject
import javax.inject.Singleton

/** Accounts receivable: customer invoices, receipts and customer maintenance. */
@Singleton
class ReceivablesRepository @Inject constructor(
    private val api: NobleLedgerApi,
) {
    suspend fun transactions(): List<ArTransaction> = api.fetchArTransactions()
    suspend fun transaction(id: String): ArTransaction = api.fetchArTransaction(id)
    suspend fun transactionsByStatus(status: String): List<ArTransaction> =
        api.fetchArTransactionsByStatus(status)

    /** Overdue is a dedicated server route: the date comparison is server-side. */
    suspend fun overdueTransactions(): List<ArTransaction> = api.fetchOverdueArTransactions()

    suspend fun details(transactionId: String): List<ArTransactionDetail> =
        api.fetchArTransactionDetails(transactionId)

    suspend fun create(body: CreateArTransactionRequest) = api.createArTransaction(body)
    suspend fun delete(id: String) = api.deleteArTransaction(id)

    suspend fun updateAmountReceived(body: UpdateArAmountReceivedRequest) {
        val token = resolveOccToken(body.expectedUpdatedAt) { api.fetchArTransaction(body.id).updatedAt }
        api.updateArTransactionAmountReceived(body.copy(expectedUpdatedAt = token))
    }

    suspend fun updateStatus(body: UpdateArStatusRequest) {
        val token = resolveOccToken(body.expectedUpdatedAt) { api.fetchArTransaction(body.id).updatedAt }
        api.updateArTransactionStatus(body.copy(expectedUpdatedAt = token))
    }

    // ─── Customers ────────────────────────────────────────────────────────

    suspend fun customers(): List<ArCustomer> = api.fetchArCustomers()
    suspend fun customer(id: String): ArCustomer = api.fetchArCustomer(id)
    suspend fun customersByStatus(status: String): List<ArCustomer> =
        api.fetchArCustomersByStatus(status)
    suspend fun createCustomer(body: CreateArCustomerRequest) = api.createArCustomer(body)
    suspend fun deleteCustomer(id: String) = api.deleteArCustomer(id)

    suspend fun updateCustomer(body: UpdateArCustomerRequest) {
        val token = resolveOccToken(body.expectedUpdatedAt) {
            api.fetchArCustomer(body.customerId).updatedAt
        }
        api.updateArCustomer(body.copy(expectedUpdatedAt = token))
    }
}
