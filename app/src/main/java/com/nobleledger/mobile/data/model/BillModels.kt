package com.nobleledger.mobile.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Reference data and the create_bill contract for the AP bill flow
 * (noble-go-server api/create_bill.go + api/bill_attachments.go).
 */

/**
 * A row of `ap_vendors` as returned by `GET list_ap_vendors`.
 * `id` is the uuid `vendor_id` that `create_bill` requires.
 */
@Serializable
data class APVendorRef(
    val id: String,
    val name: String? = null,
    @SerialName("short_name") val shortName: String? = null,
    /** Vendor's default expense account/child — a prefill hint only. */
    val account: Int? = null,
    val child: Int? = null,
    @SerialName("ap_account") val apAccount: Int? = null,
    @SerialName("ap_child") val apChild: Int? = null,
    val description: String? = null,
    val type: String? = null,
    val status: String? = null,
    @SerialName("vendor_terms") val vendorTerms: Int? = null,
) {
    val displayName: String get() = name ?: shortName ?: id
}

/** A row of `gl_funds` as returned by `GET funds_list`. */
@Serializable
data class FundRef(
    val id: String,
    val fund: String,
    val description: String? = null,
    val restriction: String? = null,
) {
    val displayName: String
        get() = if (!description.isNullOrEmpty()) "$fund — $description" else fund
}

/**
 * A row of `gl_accounts` as returned by the v1 `GET account_list`.
 * (The balances-bearing [Account] model is the `/account_balances` shape.)
 */
@Serializable
data class GLAccountRef(
    val id: String,
    val account: Int,
    val child: Int,
    @SerialName("parent_account") val parentAccount: Boolean? = null,
    @SerialName("acct_type") val acctType: String? = null,
    val description: String? = null,
    val status: String? = null,
) {
    val displayName: String get() = description ?: "Account $account/$child"
    val codeLabel: String get() = "$account / $child"
}

@Serializable
data class CreateBillExpenseLine(
    val fund: String,
    val account: Int,
    val child: Int,
    /** Money as a STRING — the server parses and requires > 0. */
    val amount: String,
    val description: String,
)

@Serializable
data class CreateBillRequest(
    /** uuid of an `ap_vendors` row ([APVendorRef.id]). */
    @SerialName("vendor_id") val vendorId: String,
    @SerialName("invoice_no") val invoiceNo: String,
    /** RFC3339 timestamps, e.g. "2026-06-28T00:00:00Z". */
    @SerialName("transaction_date") val transactionDate: String,
    @SerialName("due_date") val dueDate: String,
    val description: String,
    @SerialName("expense_lines") val expenseLines: List<CreateBillExpenseLine>,
    /** Always false from mobile — booked:true requires ADMIN/ACCT. */
    val booked: Boolean = false,
)

/**
 * `header` of the create_bill 201 response. [journalId] is the id to pass to
 * attach_bill_asset.
 */
@Serializable
data class CreateBillHeader(
    @SerialName("journal_id") val journalId: Int,
    @SerialName("transaction_date") val transactionDate: String? = null,
    @SerialName("due_date") val dueDate: String? = null,
    val description: String? = null,
    @SerialName("invoice_no") val invoiceNo: String? = null,
    @SerialName("party_id") val partyId: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val amount: Double? = null,
    val period: Int? = null,
    @SerialName("period_year") val periodYear: Int? = null,
    val status: String? = null,
    val booked: Boolean? = null,
)

@Serializable
data class CreateBillResponse(val header: CreateBillHeader)

@Serializable
data class AttachBillAssetRequest(
    @SerialName("journal_id") val journalId: Int,
    @SerialName("asset_id") val assetId: String,
)

@Serializable
data class BillAssetLink(
    @SerialName("journal_id") val journalId: Int,
    @SerialName("asset_id") val assetId: String,
)
