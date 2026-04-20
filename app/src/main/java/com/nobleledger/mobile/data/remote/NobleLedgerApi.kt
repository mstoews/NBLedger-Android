package com.nobleledger.mobile.data.remote

import com.nobleledger.mobile.data.model.*
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/**
 * Full API surface, in the order it appears in Swift's APIService.swift.
 *
 * Path conventions:
 *   - Plain paths ("read_journal_header") are rewritten to "{slug}/v1/read_journal_header"
 *     by [TenantUrlInterceptor].
 *   - Paths prefixed with "api/" ("api/create_link_token") bypass the rewrite.
 *
 * Auth: every call carries a Bearer token via [AuthInterceptor], and 401s are
 * handled automatically by [TokenAuthenticator].
 *
 * SSE-streaming endpoints (/agent/chat) are NOT here — see [AgentStreamClient].
 */
interface NobleLedgerApi {

    // ─── Journals ─────────────────────────────────────────────────────────
    @GET("read_journal_header")
    suspend fun fetchJournalHeaders(): List<JournalHeader>

    @GET("account_list")
    suspend fun fetchAccountList(): List<Account>

    @GET("read_journal_header_by_id/{id}")
    suspend fun fetchJournalHeaderById(@Path("id") id: Int): JournalHeader

    @GET("get_journal_detail/{id}")
    suspend fun fetchJournalDetails(@Path("id") journalId: Int): List<JournalDetail>

    @GET("read_open_journal_details")
    suspend fun fetchOpenJournalDetails(): List<JournalDetail>

    @GET("get_latest_journal")
    suspend fun fetchLatestJournal(): JournalEntry

    @GET("read_last_journal_no")
    suspend fun fetchLastJournalNumber(): JournalIdResponse

    @POST("create_journal_header")
    suspend fun createJournalHeader(@Body body: CreateJournalHeaderRequest): JournalIdResponse

    @POST("create_journal")
    suspend fun createFullJournal(@Body body: CreateFullJournalRequest)

    @POST("update_journal")
    suspend fun updateJournalEntry(@Body body: CreateFullJournalRequest)

    @POST("create_journal_detail")
    suspend fun createJournalDetail(@Body body: CreateJournalDetailRequest)

    @POST("book_journal_entry")
    suspend fun bookJournalEntry(@Body body: BookJournalRequest)

    @POST("close_journal_entry")
    suspend fun closeJournalEntry(@Body body: CloseJournalRequest)

    @POST("delete_journal_entry")
    suspend fun deleteJournalEntry(@Body body: DeleteJournalRequest)

    @POST("clone_journal_entry")
    suspend fun cloneJournalEntry(@Body body: CloneJournalRequest)

    @POST("read_journal_header_by_period")
    suspend fun fetchJournalsByPeriod(@Body body: JournalsByPeriodRequest): List<JournalHeader>

    @POST("read_journal_list")
    suspend fun fetchJournalsByDate(@Body body: JournalsByDateRequest): List<JournalHeader>

    @POST("read_transaction_by_account")
    suspend fun fetchTransactionsByAccount(@Body body: TransactionsByAccountRequest): List<JournalDetail>

    @POST("read_jrn_by_id")
    suspend fun fetchJournalById(@Body body: DeleteJournalRequest): List<JournalEntry>

    // ─── Templates & Evidence ─────────────────────────────────────────────
    @GET("read_templates")
    suspend fun fetchTemplates(): List<JournalTemplate>

    @GET("read_template/{reference}")
    suspend fun fetchTemplate(@Path("reference") reference: Int): JournalTemplate

    @GET("read_evidence_by_journal/{id}")
    suspend fun fetchEvidenceByJournal(@Path("id") journalId: Int): List<GlEvidence>

    @POST("create_evidence")
    suspend fun createEvidence(@Body body: CreateEvidenceRequest)

    // ─── AP Payments / Vendors ────────────────────────────────────────────
    @GET("read_ap_transactions")
    suspend fun fetchApTransactions(): List<Payment>

    @GET("read_vendors")
    suspend fun fetchVendors(): List<Vendor>

    @GET("list_ap_vendors")
    suspend fun fetchApVendors(): List<ApVendor>

    @GET("get_ap_vendor/{id}")
    suspend fun fetchApVendor(@Path("id") id: String): ApVendor

    @GET("list_ap_vendors_by_status/{status}")
    suspend fun fetchApVendorsByStatus(@Path("status") status: String): List<ApVendor>

    @POST("create_ap_vendor")
    suspend fun createApVendor(@Body body: CreateApVendorRequest)

    @POST("update_ap_vendor")
    suspend fun updateApVendor(@Body body: UpdateApVendorRequest)

    @DELETE("delete_ap_vendor/{id}")
    suspend fun deleteApVendor(@Path("id") id: String)

    // ─── AR Customers ─────────────────────────────────────────────────────
    @GET("list_ar_customers")
    suspend fun fetchArCustomers(): List<ArCustomer>

    @GET("get_ar_customer/{id}")
    suspend fun fetchArCustomer(@Path("id") id: String): ArCustomer

    @GET("list_ar_customers_by_status/{status}")
    suspend fun fetchArCustomersByStatus(@Path("status") status: String): List<ArCustomer>

    @POST("create_ar_customer")
    suspend fun createArCustomer(@Body body: CreateArCustomerRequest)

    @POST("update_ar_customer")
    suspend fun updateArCustomer(@Body body: UpdateArCustomerRequest)

    @DELETE("delete_ar_customer/{id}")
    suspend fun deleteArCustomer(@Path("id") id: String)

    // ─── Payments (CRUD) ──────────────────────────────────────────────────
    @POST("create_payment")
    suspend fun createPayment(@Body body: CreatePaymentRequest)

    @GET("read_payment/{id}")
    suspend fun fetchPaymentById(@Path("id") id: String): Payment

    @POST("update_payment")
    suspend fun updatePayment(@Body body: UpdatePaymentRequest)

    @DELETE("delete_payment/{id}")
    suspend fun deletePayment(@Path("id") id: String)

    @POST("read_payments_by_date")
    suspend fun fetchPaymentsByDate(@Body body: ReadPaymentsByDateRequest): List<Payment>

    @GET("read_payment_events/{id}")
    suspend fun fetchPaymentEvents(@Path("id") transactionId: String): List<PaymentEvent>

    @GET("read_payment_details/{id}")
    suspend fun fetchPaymentDetails(@Path("id") transactionId: String): List<PaymentDetail>

    @GET("read_payment_txn_details/{id}")
    suspend fun fetchPaymentTxnDetails(@Path("id") transactionId: String): List<PaymentTxnDetail>

    // ─── Plaid / Banking (api/* — bypasses tenant prefix) ─────────────────
    @POST("api/create_link_token")
    suspend fun createLinkToken(): LinkTokenResponse

    @POST("api/exchange_public_token")
    suspend fun exchangePublicToken(@Body body: ExchangeTokenRequest)

    @GET("api/accounts")
    suspend fun fetchBankAccounts(): List<BankAccount>

    @GET("api/bank_transactions")
    suspend fun fetchBankTransactions(): List<BankTransaction>

    // ─── AI Invoice Analysis ──────────────────────────────────────────────
    @POST("agent/analyze-invoice")
    suspend fun analyzeInvoice(@Body body: AnalyzeInvoiceRequest): InvoiceExtraction

    // ─── AR Transactions ──────────────────────────────────────────────────
    @GET("list_ar_transactions")
    suspend fun fetchArTransactions(): List<ArTransaction>

    @GET("get_ar_transaction/{id}")
    suspend fun fetchArTransaction(@Path("id") id: String): ArTransaction

    @GET("list_ar_transactions_by_status/{status}")
    suspend fun fetchArTransactionsByStatus(@Path("status") status: String): List<ArTransaction>

    @GET("list_overdue_ar_transactions")
    suspend fun fetchOverdueArTransactions(): List<ArTransaction>

    @POST("create_ar_transaction")
    suspend fun createArTransaction(@Body body: CreateArTransactionRequest)

    @POST("update_ar_amount_received")
    suspend fun updateArTransactionAmountReceived(@Body body: UpdateArAmountReceivedRequest)

    @POST("update_ar_status")
    suspend fun updateArTransactionStatus(@Body body: UpdateArStatusRequest)

    @DELETE("delete_ar_transaction/{id}")
    suspend fun deleteArTransaction(@Path("id") id: String)

    @GET("read_ar_transaction_details/{id}")
    suspend fun fetchArTransactionDetails(@Path("id") transactionId: String): List<ArTransactionDetail>
}
