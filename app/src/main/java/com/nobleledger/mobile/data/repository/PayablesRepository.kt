package com.nobleledger.mobile.data.repository

import com.nobleledger.mobile.data.model.*
import com.nobleledger.mobile.data.remote.NobleLedgerApi
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Accounts payable: the aging-bill queue, vendor maintenance, bill approval
 * and bill creation from a captured document.
 */
@Singleton
class PayablesRepository @Inject constructor(
    private val api: NobleLedgerApi,
) {
    suspend fun agingBills(
        periodYear: Int,
        periodFrom: Int = 1,
        periodTo: Int = 12,
        status: String = "ALL",
    ): List<AgingBill> = api.fetchAgingBills(periodYear, periodFrom, periodTo, status)

    suspend fun billPayments(billJournalId: Int): List<BillPayment> =
        api.fetchBillPayments(billJournalId)

    suspend fun billPaymentSchedules(billJournalId: Int): List<BillPaymentSchedule> =
        api.fetchBillPaymentSchedules(billJournalId).schedules

    /**
     * Transitions an AP bill's approval state. The server enforces role
     * permissions and forbids self-sign-off.
     */
    suspend fun updateBillApproval(journalId: Int, approvalStatus: String): BillApprovalResponse =
        api.updateBillApproval(UpdateBillApprovalRequest(journalId, approvalStatus))

    suspend fun createBill(body: CreateBillRequest): CreateBillResponse = api.createBill(body)

    suspend fun attachBillAsset(journalId: Int, assetId: String): BillAssetLink =
        api.attachBillAsset(AttachBillAssetRequest(journalId, assetId))

    suspend fun billAssets(journalId: Int): List<AssetRecord> = api.listBillAssets(journalId)

    // ─── Vendors ──────────────────────────────────────────────────────────

    suspend fun vendors(): List<Vendor> = api.fetchVendors()
    suspend fun apVendors(): List<ApVendor> = api.fetchApVendors()
    suspend fun apVendorRefs(): List<APVendorRef> = api.fetchApVendorRefs()
    suspend fun apVendor(id: String): ApVendor = api.fetchApVendor(id)
    suspend fun apVendorsByStatus(status: String): List<ApVendor> = api.fetchApVendorsByStatus(status)
    suspend fun createApVendor(body: CreateApVendorRequest) = api.createApVendor(body)
    suspend fun deleteApVendor(id: String) = api.deleteApVendor(id)

    /** Vendor id → display name, for screens that render a bill's vendor. */
    suspend fun vendorNames(): Map<String, String> =
        runCatching { api.fetchApVendors().associate { it.id to it.name } }.getOrDefault(emptyMap())

    /**
     * Updates a vendor, resolving the OCC token first when the caller has none
     * in hand. Never synthesises one — see [resolveOccToken].
     */
    suspend fun updateApVendor(body: UpdateApVendorRequest) {
        val token = resolveOccToken(body.expectedUpdatedAt) { api.fetchApVendor(body.id).updatedAt }
        api.updateApVendor(body.copy(expectedUpdatedAt = token))
    }
}
