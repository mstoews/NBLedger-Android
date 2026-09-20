package com.nobleledger.mobile.data.remote

import com.nobleledger.mobile.data.model.*
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * The tenant-scoped API surface, in the order it appears in the iOS
 * `APIService.swift` and its service extensions.
 *
 * Every path here is bare: [TenantUrlInterceptor] rewrites it to
 * `{host}/{tenant}/v1/{path}`. The `/v1/auth` routes are the one family that does
 * NOT ride this interface — see [AuthApi].
 *
 * Bearer tokens are attached by [AuthInterceptor], 401s rotate through
 * [TokenAuthenticator], and non-2xx bodies become [NobleApiException]s in
 * [ErrorInterceptor]. The SSE endpoint (`agent/chat`) is not here — see
 * [AgentStreamClient].
 */
interface NobleLedgerApi {

    // ─── Chart of accounts ────────────────────────────────────────────────

    /**
     * Chart of accounts with real balances. `/account_balances` aggregates the
     * authoritative gl_account_amts store across all funds for the current
     * fiscal year; `/account_list` is the bare catalog whose balance/period
     * columns are always 0.
     */
    @GET("account_balances")
    suspend fun fetchAccountList(): List<Account>

    /** The v1 catalog shape, for the bill form's expense-account picker. */
    @GET("account_list")
    suspend fun fetchGlAccounts(): List<GLAccountRef>

    @GET("funds_list")
    suspend fun fetchFunds(): List<FundRef>

    // ─── Journals ─────────────────────────────────────────────────────────

    @GET("read_journal_header")
    suspend fun fetchJournalHeaders(): List<JournalHeader>

    @GET("read_journal_header_by_id/{id}")
    suspend fun fetchJournalHeaderById(@Path("id") id: Int): JournalHeader

    @GET("get_journal_detail/{id}")
    suspend fun fetchJournalDetails(@Path("id") journalId: Int): List<JournalDetail>

    @GET("read_journal_details")
    suspend fun fetchOpenJournalDetails(): List<JournalDetail>

    @GET("get_latest_journal")
    suspend fun fetchLatestJournal(): JournalEntry

    /** Responds with a bare JSON integer. */
    @GET("read_last_journal_no")
    suspend fun fetchLastJournalNumber(): Int

    @POST("create_journal_header")
    suspend fun createJournalHeader(@Body body: CreateJournalHeaderRequest): JsonObject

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

    // ─── Templates & evidence ─────────────────────────────────────────────

    @GET("read_templates")
    suspend fun fetchTemplates(): List<JournalTemplate>

    @GET("read_template_details/{reference}")
    suspend fun fetchTemplate(@Path("reference") reference: Int): JournalTemplate

    @GET("read_evidence_by_journal/{id}")
    suspend fun fetchEvidenceByJournal(@Path("id") journalId: Int): List<GlEvidence>

    @POST("create_evidence")
    suspend fun createEvidence(@Body body: CreateEvidenceRequest)

    // ─── Vendors ──────────────────────────────────────────────────────────

    @GET("read_vendors")
    suspend fun fetchVendors(): List<Vendor>

    @GET("list_ap_vendors")
    suspend fun fetchApVendors(): List<ApVendor>

    /** Same route, projected to the fields the bill form needs. */
    @GET("list_ap_vendors")
    suspend fun fetchApVendorRefs(): List<APVendorRef>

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

    // ─── Customers ────────────────────────────────────────────────────────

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

    // ─── AR transactions ──────────────────────────────────────────────────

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

    @POST("update_ar_transaction_amount_received")
    suspend fun updateArTransactionAmountReceived(@Body body: UpdateArAmountReceivedRequest)

    @POST("update_ar_transaction_status")
    suspend fun updateArTransactionStatus(@Body body: UpdateArStatusRequest)

    @DELETE("delete_ar_transaction/{id}")
    suspend fun deleteArTransaction(@Path("id") id: String)

    @GET("list_ar_transaction_details_by_txn/{id}")
    suspend fun fetchArTransactionDetails(@Path("id") transactionId: String): List<ArTransactionDetail>

    // ─── Plaid / banking ──────────────────────────────────────────────────

    /**
     * Mints a Plaid Link token for a new connection.
     *
     * Bodyless on purpose: Retrofit refuses a null `@Body`, so "no item" is a
     * separate method rather than a nullable argument.
     */
    @POST("plaid_link_token")
    suspend fun createLinkToken(): LinkTokenResponse

    /** Re-links an existing Item (Plaid "update mode"). */
    @POST("plaid_link_token")
    suspend fun createLinkTokenForItem(@Body body: CreateLinkTokenRequest): LinkTokenResponse

    /**
     * Exchanges Plaid Link's `public_token`. The access token is stored
     * server-side encrypted and never crosses the wire.
     */
    @POST("get_access_token")
    suspend fun exchangePublicToken(@Body body: ExchangeTokenRequest)

    @GET("list_bank_accounts")
    suspend fun fetchBankAccounts(): List<BankAccount>

    /**
     * Cash movements for one bank account. The date window is required by the
     * server, so the caller must choose one rather than getting an unbounded
     * "recent" list.
     */
    @GET("cash_movements/by_account/{id}")
    suspend fun fetchCashMovements(
        @Path("id") bankAccountId: String,
        @Query("dateFrom") dateFrom: String,
        @Query("dateTo") dateTo: String,
        @Query("outstanding") outstandingOnly: Boolean? = null,
    ): List<CashMovement>

    /**
     * Manual "sync now". Ingest is normally webhook-driven; this is the only
     * path for an Item whose webhook Plaid cannot reach, so it is an explicit
     * user action rather than something a screen calls on appear.
     */
    @POST("api/transactions")
    suspend fun syncBankTransactions(@Query("item_id") itemId: String? = null)

    // ─── AI ───────────────────────────────────────────────────────────────

    @POST("agent/analyze-invoice")
    suspend fun analyzeInvoice(@Body body: AnalyzeInvoiceRequest): InvoiceExtraction

    // ─── Reporting ────────────────────────────────────────────────────────

    /**
     * Per-period comparison trial balance for one fund and year — actual,
     * budget, opening and closing per account per period. The whole operating
     * statement comes from this one call: the month is the selected period's
     * row, year-to-date is the sum of periods 1...n.
     */
    @GET("comparison_trial_balance_by_fund")
    suspend fun fetchComparisonTrialBalance(
        @Query("fund") fund: String,
        @Query("year") year: Int,
    ): List<ComparisonTrialBalanceRow>

    /**
     * Board-set targets, one row per fund that has one. Funds without a target
     * are simply absent — absence must not be read as a target of zero.
     */
    @GET("fund_targets_list")
    suspend fun fetchFundTargets(): List<FundTarget>

    @GET("read_cash_position_history")
    suspend fun fetchCashPosition(
        @Query("from") from: String,
        @Query("to") to: String,
        @Query("interval") interval: String = "monthly",
    ): CashPositionResponse

    // ─── Approval workflow ────────────────────────────────────────────────

    @GET("read_aging_bills_by_period")
    suspend fun fetchAgingBills(
        @Query("period_year") periodYear: Int,
        @Query("period_from") periodFrom: Int = 1,
        @Query("period_to") periodTo: Int = 12,
        @Query("status") status: String = "ALL",
    ): List<AgingBill>

    /** Payments already applied to a bill. */
    @GET("read_payments_for_bill/{id}")
    suspend fun fetchBillPayments(@Path("id") billJournalId: Int): List<BillPayment>

    /** Payments scheduled against a bill but not yet posted. */
    @GET("read_scheduled_payments_for_bill/{id}")
    suspend fun fetchBillPaymentSchedules(@Path("id") billJournalId: Int): ScheduledPaymentsResponse

    /**
     * Transition an AP bill's approval state (PENDING/REVIEW/APPROVED/DENIED).
     * The server enforces role permissions and forbids self-sign-off.
     */
    @POST("update_bill_approval")
    suspend fun updateBillApproval(@Body body: UpdateBillApprovalRequest): BillApprovalResponse

    @GET("read_journal_approval_history/{id}")
    suspend fun fetchJournalApprovalHistory(@Path("id") journalId: Int): ApprovalHistory

    /** Close up to 200 journals; per-row results (already-closed counts as success). */
    @POST("bulk_close_journal_entries")
    suspend fun bulkCloseJournalEntries(@Body body: BulkCloseJournalsRequest): BulkJournalResponse

    /**
     * Book up to 200 journals into a period: flips booked=true and updates
     * account balances server-side. Per-row separation-of-duties results.
     */
    @POST("bulk_book_journal_entries")
    suspend fun bulkBookJournalEntries(@Body body: BulkBookJournalsRequest): BulkJournalResponse

    // ─── Confirming an AP payment ─────────────────────────────────────────

    @POST("read_payments_by_date")
    suspend fun fetchPaymentsByDate(@Body body: ReadPaymentsByDateRequest): List<APPayment>

    /** The GL lines the web built for this payment. */
    @GET("read_payment_txn_details/{id}")
    suspend fun fetchPaymentTxnLines(@Path("id") paymentId: Int): List<PaymentTxnLine>

    /** Which charges this payment settles. */
    @GET("read_payment_details/{id}")
    suspend fun fetchPaymentApplyLines(@Path("id") paymentId: Int): List<PaymentApplyLine>

    @POST("post_payment")
    suspend fun postPayment(@Body body: PostPaymentRequest): PostPaymentResponse

    // ─── Bills & attachments ──────────────────────────────────────────────

    /**
     * Saves an AP bill plus a balanced journal entry atomically, returning
     * `header.journal_id` — the id documents attach to.
     */
    @POST("create_bill")
    suspend fun createBill(@Body body: CreateBillRequest): CreateBillResponse

    /**
     * Links a confirmed asset to a journal entry. Only pass journal ids
     * returned by the server, and only after a successful asset confirm — a
     * nonexistent journal_id surfaces as a raw 500 (FK violation, no pre-check).
     */
    @POST("attach_bill_asset")
    suspend fun attachBillAsset(@Body body: AttachBillAssetRequest): BillAssetLink

    @GET("list_bill_assets/{id}")
    suspend fun listBillAssets(@Path("id") journalId: Int): List<AssetRecord>

    // ─── Assets (direct-to-storage) ───────────────────────────────────────

    @POST("assets/upload_url")
    suspend fun requestAssetUploadUrl(@Body body: AssetUploadUrlRequest): AssetUploadTicket

    @POST("assets/{id}/confirm")
    suspend fun confirmAsset(@Path("id") id: String, @Body body: AssetConfirmRequest): AssetRecord

    @GET("assets/{id}/download_url")
    suspend fun assetDownloadUrl(@Path("id") id: String): AssetDownloadUrl

    @GET("assets")
    suspend fun listAssets(@Query("kind") kind: String? = null): List<AssetRecord>

    @DELETE("assets/{id}")
    suspend fun deleteAsset(@Path("id") id: String)

    // ─── Budget ───────────────────────────────────────────────────────────

    /** The per-fund budget grid (budget_1..12 pivoted from gl_account_amts). */
    @GET("read_budget_accounts")
    suspend fun fetchBudgetAccounts(@Query("fund") fund: String): List<BudgetAccount>

    /** Overwrites one account's 12 monthly budgets for a fund. Year is server-derived. */
    @POST("set_budget_amts")
    suspend fun setBudgetAmts(@Body body: SetBudgetAmtsRequest)

    // ─── Session-scoped reads ─────────────────────────────────────────────

    @GET("get_current_active_period")
    suspend fun fetchCurrentActivePeriod(): CurrentPeriod

    @GET("profile")
    suspend fun fetchMyProfile(): UserProfile
}
