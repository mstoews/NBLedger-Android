package com.nobleledger.mobile.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// region Aging bills (AP sign-off queue)

@Serializable
data class AgingBillFund(
    val fund: String,
    @Serializable(with = FlexibleDoubleSerializer::class) val amount: Double? = null,
    @SerialName("amount_paid")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val amountPaid: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val remainder: Double? = null,
)

/**
 * One AP bill in the aging queue, from `read_aging_bills_by_period`.
 *
 * Two distinct lifecycles ride on this row and must not be conflated:
 *  - [status] is the BILL's settlement state — OPEN = unpaid, CLOSED = paid
 *    (and back to OPEN on a payment reversal).
 *  - [journalStatus] is the GL journal lifecycle — OPEN = draft, CLOSED =
 *    posted, CANCELLED = voided. This replaced a `booked` flag that is no
 *    longer sent.
 */
@Serializable
data class AgingBill(
    @SerialName("journal_id") val journalId: Int,
    @SerialName("vendor_id") val vendorId: String = "",
    @SerialName("invoice_number") val invoiceNumber: String = "",
    val description: String = "",
    @SerialName("transaction_date") val transactionDate: String = "",
    @SerialName("due_date") val dueDate: String = "",
    @Serializable(with = FlexibleDoubleSerializer::class) val amount: Double? = null,
    @SerialName("amount_paid")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val amountPaid: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val remainder: Double? = null,
    val status: String = "",
    val funds: List<AgingBillFund> = emptyList(),
    @SerialName("journal_status") val journalStatus: String = "",
    @SerialName("approval_status") val approvalStatus: String = "",
    /** `gl_journal_header.updated_at` — the OCC token for bill writes. */
    @SerialName("update_date") val updateDate: String? = null,
) {
    val amountValue: Double get() = amount ?: 0.0
    val amountPaidValue: Double get() = amountPaid ?: 0.0
    val remainderValue: Double get() = remainder ?: 0.0

    /** Posted to the ledger. The question the retired `booked` flag answered. */
    val isPosted: Boolean get() = journalStatus == "CLOSED"
    val isDraft: Boolean get() = journalStatus == "OPEN"
    val isPaid: Boolean get() = status == "CLOSED"
    val awaitsSignOff: Boolean get() = approvalStatus == "PENDING" || approvalStatus == "REVIEW"
}

/** One payment applied to a bill, from `read_payments_for_bill`. */
@Serializable
data class BillPayment(
    @SerialName("payment_transaction_id") val paymentTransactionId: String? = null,
    @SerialName("payment_date") val paymentDate: String? = null,
    @SerialName("applied_amount")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val appliedAmount: Double? = null,
    @SerialName("apply_lines") val applyLines: Int? = null,
) {
    val id: String
        get() = paymentTransactionId ?: "${paymentDate.orEmpty()}-${appliedAmount ?: 0.0}"
}

/**
 * A future-dated payment booked against a bill, from
 * `read_scheduled_payments_for_bill`.
 */
@Serializable
data class BillPaymentSchedule(
    val id: Int,
    @SerialName("bill_journal_id") val billJournalId: Int? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val amount: Double? = null,
    @SerialName("scheduled_for") val scheduledFor: String? = null,
    val method: String? = null,
    val status: String? = null,
    @SerialName("source_account") val sourceAccount: Int? = null,
    @SerialName("source_child") val sourceChild: Int? = null,
    @SerialName("posted_journal_id") val postedJournalId: Int? = null,
    @SerialName("cancel_date") val cancelDate: String? = null,
    @SerialName("create_date") val createDate: String? = null,
) {
    val isCancelled: Boolean get() = cancelDate != null || status == "CANCELLED"
    val isPosted: Boolean get() = postedJournalId != null
}

@Serializable
data class ScheduledPaymentsResponse(
    @SerialName("bill_journal_id") val billJournalId: Int = 0,
    val schedules: List<BillPaymentSchedule> = emptyList(),
)

// endregion

// region AP payments awaiting confirmation

/**
 * A payment header from the receipts-shaped `payments` table.
 *
 * Built on the web — bank linking, the GL lines and the apply lines are all
 * web-side setup, behind that flow's separation of duties. Mobile only confirms.
 */
@Serializable
data class APPayment(
    val id: Int,
    val kind: String? = null,
    @SerialName("party_id") val partyId: String? = null,
    @SerialName("party_name") val partyName: String? = null,
    @SerialName("receipt_no") val receiptNo: String? = null,
    val reference: String? = null,
    @SerialName("receipt_date") val receiptDate: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val amount: Double? = null,
    val currency: String? = null,
    val method: String? = null,
    @SerialName("deposit_account") val depositAccount: String? = null,
    @SerialName("deposit_account_desc") val depositAccountDesc: String? = null,
    val memo: String? = null,
    @SerialName("approval_state") val approvalState: String? = null,
    /** Set once posted. Null is what "awaiting confirmation" means. */
    @SerialName("posted_journal_id") val postedJournalId: Int? = null,
    val reversed: Boolean? = null,
) {
    /** Unposted, unreversed AP — the set mobile can confirm. */
    val awaitsConfirmation: Boolean
        get() = kind.orEmpty() == "AP" && postedJournalId == null && reversed != true

    val displayParty: String
        get() = listOfNotNull(partyName, partyId).firstOrNull { it.isNotEmpty() } ?: "Payment $id"
}

/**
 * One GL line of a payment, from `read_payment_txn_details/{id}`. The web
 * builds these; `post_payment` refuses unless they balance.
 */
@Serializable
data class PaymentTxnLine(
    val id: Int = 0,
    @SerialName("transaction_id") val transactionId: Int? = null,
    @SerialName("account_code") val accountCode: String? = null,
    @SerialName("account_name") val accountName: String? = null,
    val description: String? = null,
    val fund: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val debit: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val credit: Double? = null,
)

/**
 * One apply line — which charge a payment settles, from
 * `read_payment_details/{id}`. `charge_id` carries the bill's journal id.
 */
@Serializable
data class PaymentApplyLine(
    val id: Int = 0,
    @SerialName("charge_id") val chargeId: String? = null,
    @SerialName("charge_no") val chargeNo: String? = null,
    @SerialName("charge_description") val chargeDescription: String? = null,
    val fund: String? = null,
    @SerialName("apply_amount")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val applyAmount: Double? = null,
    @SerialName("outstanding_amount")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val outstandingAmount: Double? = null,
) {
    /** The bill this settles, when the charge is a GL bill. */
    val billJournalId: Int? get() = chargeId?.toIntOrNull()
}

@Serializable
data class ReadPaymentsByDateRequest(
    @SerialName("from_date") val fromDate: String,
    @SerialName("to_date") val toDate: String,
)

@Serializable
data class PostPaymentRequest(
    val id: Int,
    val period: Int,
    @SerialName("period_year") val periodYear: Int,
    /** Max 200 characters. */
    val description: String,
)

@Serializable
data class PostPaymentResponse(
    @SerialName("journal_id") val journalId: Int? = null,
    @SerialName("payment_id") val paymentId: Int? = null,
)

// endregion

// region Bill approval

@Serializable
data class UpdateBillApprovalRequest(
    @SerialName("journal_id") val journalId: Int,
    @SerialName("approval_status") val approvalStatus: String,
)

@Serializable
data class BillApprovalResponse(
    @SerialName("journal_id") val journalId: Int,
    @SerialName("approval_status") val approvalStatus: String,
    @SerialName("update_date") val updateDate: String? = null,
)

@Serializable
data class ApprovalEvent(
    val id: Int,
    @SerialName("occurred_at") val occurredAt: String? = null,
    @SerialName("actor_user_id") val actorUserId: String? = null,
    @SerialName("actor_display_name") val actorDisplayName: String? = null,
    @SerialName("actor_email") val actorEmail: String? = null,
    val action: String? = null,
    @SerialName("prior_state") val priorState: String? = null,
    @SerialName("new_state") val newState: String? = null,
    @SerialName("rejection_reason") val rejectionReason: String? = null,
    val note: String? = null,
)

@Serializable
data class ApprovalHistory(
    @SerialName("journal_id") val journalId: Int,
    @SerialName("journal_type") val journalType: String? = null,
    val events: List<ApprovalEvent> = emptyList(),
)

// endregion

// region Bulk journal operations

@Serializable
data class BulkJournalResult(
    @SerialName("journal_id") val journalId: Int,
    val ok: Boolean = false,
    val status: String? = null,
    val error: String? = null,
)

@Serializable
data class BulkJournalResponse(
    val operation: String = "",
    val total: Int = 0,
    val succeeded: Int = 0,
    val failed: Int = 0,
    val results: List<BulkJournalResult> = emptyList(),
)

@Serializable
data class BulkCloseJournalsRequest(
    @SerialName("journal_ids") val journalIds: List<Int>,
)

@Serializable
data class BulkBookJournalsRequest(
    @SerialName("journal_ids") val journalIds: List<Int>,
    val period: Int,
    @SerialName("period_year") val periodYear: Int,
)

// endregion

// region Session-scoped reads

@Serializable
data class CurrentPeriod(
    @SerialName("period_id") val periodId: Int,
    @SerialName("period_year") val periodYear: Int,
    val description: String? = null,
)

@Serializable
data class UserProfile(
    val uid: String? = null,
    @SerialName("user_name") val userName: String? = null,
    val name: String? = null,
    val email: String? = null,
    /**
     * Display name of the tenant. The session login response carries no
     * company name, so this read is where the app learns it.
     */
    val company: String? = null,
    val role: String? = null,
    val title: String? = null,
) {
    /**
     * Best available human name: the profile's display name, else the login
     * handle, else the email local part.
     */
    val bestDisplayName: String
        get() = listOfNotNull(name, userName).firstOrNull { it.isNotEmpty() }
            ?: email.orEmpty().substringBefore('@')

    /** Roles that may read the ledger but not act on it. */
    val isReadOnlyRole: Boolean
        get() = role?.uppercase().let { it == "AUDITOR" || it == "REVIEWER" }
}

// endregion
