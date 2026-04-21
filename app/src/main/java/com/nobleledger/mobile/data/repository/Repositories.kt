package com.nobleledger.mobile.data.repository

import com.nobleledger.mobile.data.auth.AuthStore
import com.nobleledger.mobile.data.model.AgentRequest
import com.nobleledger.mobile.data.model.BankAccount
import com.nobleledger.mobile.data.model.BankTransaction
import com.nobleledger.mobile.data.model.ChatMessage
import com.nobleledger.mobile.data.model.CloneJournalRequest
import com.nobleledger.mobile.data.model.CreateFullJournalRequest
import com.nobleledger.mobile.data.model.DeleteJournalRequest
import com.nobleledger.mobile.data.model.GlEvidence
import com.nobleledger.mobile.data.model.JournalEntry
import com.nobleledger.mobile.data.model.JournalTemplate
import com.nobleledger.mobile.data.remote.AgentStreamClient
import com.nobleledger.mobile.data.remote.AuthApi
import com.nobleledger.mobile.data.remote.LoginRequest
import com.nobleledger.mobile.data.remote.LoginResponseParser
import com.nobleledger.mobile.data.remote.LoginResult
import com.nobleledger.mobile.data.remote.NobleLedgerApi
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository @Inject constructor(
    private val authApi: AuthApi,
    private val authStore: AuthStore,
) {
    /** Performs login, persists the session, and returns the normalised result. */
    suspend fun login(
        email: String,
        password: String,
        companyId: String,
    ): Result<LoginResult> = runCatching {
        val raw = authApi.login(LoginRequest(email = email, password = password))
        val parsed = LoginResponseParser.parse(
            json = raw,
            fallbackEmail = email,
            tenant = companyId,
        )
        authStore.saveLogin(
            authToken = parsed.token,
            refreshToken = parsed.refreshToken,
            userName = parsed.userName,
            userEmail = parsed.userEmail,
            companyName = parsed.companyName,
            tenant = parsed.tenant,
        )
        parsed
    }

    suspend fun logout() = authStore.clear()
}

@Singleton
class BankRepository @Inject constructor(
    private val api: NobleLedgerApi,
) {
    suspend fun listAccounts(): List<BankAccount> = api.fetchBankAccounts()
    suspend fun listTransactions(): List<BankTransaction> = api.fetchBankTransactions()
    suspend fun createLinkToken(): String = api.createLinkToken().linkToken
    suspend fun exchangePublicToken(publicToken: String) =
        api.exchangePublicToken(com.nobleledger.mobile.data.model.ExchangeTokenRequest(publicToken))
}

@Singleton
class AgentRepository @Inject constructor(
    private val stream: AgentStreamClient,
) {
    fun streamMessage(history: List<ChatMessage>): Flow<String> =
        stream.streamAgentMessage(history)
}

@Singleton
class PayablesRepository @Inject constructor(
    private val api: NobleLedgerApi,
) {
    suspend fun list() = api.fetchApTransactions()
    suspend fun byId(id: String) = api.fetchPaymentById(id)
    suspend fun details(id: String) = api.fetchPaymentDetails(id)
    suspend fun txnDetails(id: String) = api.fetchPaymentTxnDetails(id)
    suspend fun events(id: String) = api.fetchPaymentEvents(id)
    suspend fun create(body: com.nobleledger.mobile.data.model.CreatePaymentRequest) =
        api.createPayment(body)
    suspend fun update(body: com.nobleledger.mobile.data.model.UpdatePaymentRequest) =
        api.updatePayment(body)
    suspend fun delete(id: String) = api.deletePayment(id)
    suspend fun vendors() = api.fetchVendors()
    suspend fun apVendors() = api.fetchApVendors()
    suspend fun apVendor(id: String) = api.fetchApVendor(id)
    suspend fun createApVendor(body: com.nobleledger.mobile.data.model.CreateApVendorRequest) =
        api.createApVendor(body)
    suspend fun updateApVendor(body: com.nobleledger.mobile.data.model.UpdateApVendorRequest) =
        api.updateApVendor(body)
    suspend fun deleteApVendor(id: String) = api.deleteApVendor(id)
    suspend fun analyzeInvoice(base64Image: String) = api.analyzeInvoice(
        com.nobleledger.mobile.data.model.AnalyzeInvoiceRequest(image = base64Image)
    )
}

@Singleton
class ReceivablesRepository @Inject constructor(
    private val api: NobleLedgerApi,
) {
    suspend fun list() = api.fetchArTransactions()
    suspend fun overdue() = api.fetchOverdueArTransactions()
    suspend fun byId(id: String) = api.fetchArTransaction(id)
    suspend fun details(id: String) = api.fetchArTransactionDetails(id)
    suspend fun create(body: com.nobleledger.mobile.data.model.CreateArTransactionRequest) =
        api.createArTransaction(body)
    suspend fun updateAmountReceived(body: com.nobleledger.mobile.data.model.UpdateArAmountReceivedRequest) =
        api.updateArTransactionAmountReceived(body)
    suspend fun delete(id: String) = api.deleteArTransaction(id)
    suspend fun customers() = api.fetchArCustomers()
    suspend fun customer(id: String) = api.fetchArCustomer(id)
    suspend fun createCustomer(body: com.nobleledger.mobile.data.model.CreateArCustomerRequest) =
        api.createArCustomer(body)
    suspend fun updateCustomer(body: com.nobleledger.mobile.data.model.UpdateArCustomerRequest) =
        api.updateArCustomer(body)
    suspend fun deleteCustomer(id: String) = api.deleteArCustomer(id)
}

@Singleton
class LedgerRepository @Inject constructor(
    private val api: NobleLedgerApi,
) {
    suspend fun accounts() = api.fetchAccountList()
    suspend fun journalHeaders() = api.fetchJournalHeaders()
    suspend fun openJournalDetails() = api.fetchOpenJournalDetails()
    suspend fun apTransactions() = api.fetchApTransactions()
    suspend fun arTransactions() = api.fetchArTransactions()
    suspend fun closeJournal(body: com.nobleledger.mobile.data.model.CloseJournalRequest) =
        api.closeJournalEntry(body)
    suspend fun bookJournal(body: com.nobleledger.mobile.data.model.BookJournalRequest) =
        api.bookJournalEntry(body)
    suspend fun journalById(id: Int): JournalEntry? =
        api.fetchJournalById(DeleteJournalRequest(id)).firstOrNull()
    suspend fun evidenceByJournal(id: Int): List<GlEvidence> =
        api.fetchEvidenceByJournal(id)
    suspend fun templates(): List<JournalTemplate> = api.fetchTemplates()
    suspend fun createFullJournal(body: CreateFullJournalRequest) = api.createFullJournal(body)
    suspend fun deleteJournal(id: Int) = api.deleteJournalEntry(DeleteJournalRequest(id))
    suspend fun cloneJournal(body: CloneJournalRequest) = api.cloneJournalEntry(body)
}
