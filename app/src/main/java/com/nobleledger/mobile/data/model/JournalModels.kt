package com.nobleledger.mobile.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// region Responses

@Serializable
data class JournalHeader(
    @SerialName("journal_id") val journalId: Int,
    val description: String,
    val booked: Boolean? = null,
    @SerialName("booked_date") val bookedDate: String? = null,
    @SerialName("booked_user") val bookedUser: String? = null,
    @SerialName("create_date") val createDate: String? = null,
    @SerialName("create_user") val createUser: String? = null,
    val period: Int? = null,
    @SerialName("period_year") val periodYear: Int? = null,
    @SerialName("transaction_date") val transactionDate: String? = null,
    val status: String? = null,
    val type: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val amount: Double? = null,
    @SerialName("sub_type") val subType: String? = null,
    @SerialName("party_id") val partyId: String? = null,
    @SerialName("template_ref") val templateRef: Int? = null,
    @SerialName("invoice_no") val invoiceNo: String? = null,
    @SerialName("due_date") val dueDate: String? = null,
    /** Only present on /read_journal_header responses. */
    @SerialName("evidence_count") val evidenceCount: Int? = null,
)

@Serializable
data class JournalDetail(
    @SerialName("journal_id") val journalId: Int? = null,
    @SerialName("journal_subid") val journalSubid: Int? = null,
    val account: Int? = null,
    val child: Int? = null,
    @SerialName("child_desc") val childDesc: String? = null,
    @SerialName("sub_type") val subType: String? = null,
    val description: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val debit: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val credit: Double? = null,
    @SerialName("create_date") val createDate: String? = null,
    @SerialName("create_user") val createUser: String? = null,
    val fund: String? = null,
    val reference: String? = null,
    @SerialName("meta_data") val metaData: String? = null,
) {
    val compositeId: String get() = "${journalId ?: 0}-${journalSubid ?: 0}"
}

@Serializable
data class JournalEntry(
    @SerialName("journal_id") val journalId: Int? = null,
    val description: String? = null,
    val booked: Boolean? = null,
    @SerialName("booked_date") val bookedDate: String? = null,
    @SerialName("booked_user") val bookedUser: String? = null,
    @SerialName("create_date") val createDate: String? = null,
    @SerialName("create_user") val createUser: String? = null,
    val period: Int? = null,
    @SerialName("period_year") val periodYear: Int? = null,
    @SerialName("transaction_date") val transactionDate: String? = null,
    val status: String? = null,
    val type: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val amount: Double? = null,
    @SerialName("sub_type") val subType: String? = null,
    @SerialName("party_id") val partyId: String? = null,
    @SerialName("template_name") val templateName: String? = null,
    @SerialName("template_ref") val templateRef: Int? = null,
    @SerialName("invoice_no") val invoiceNo: String? = null,
    @SerialName("due_date") val dueDate: String? = null,
    val details: List<JournalDetail>? = null,
) {
    val displayDescription: String
        get() = description ?: "Journal ${journalId ?: 0}"
}

@Serializable
data class GlEvidence(
    // gl_evidence.id is a Postgres uuid — decodes as a string.
    val id: String,
    @SerialName("journal_id") val journalId: Int? = null,
    val reference: String? = null,
    val description: String? = null,
    val location: String? = null,
    @SerialName("user_created") val userCreated: String? = null,
    @SerialName("date_created") val dateCreated: String? = null,
    val confirmed: Boolean? = null,
)

@Serializable
data class JournalTemplate(
    @SerialName("template_ref") val templateRef: Int,
    @SerialName("template_name") val templateName: String? = null,
    val description: String? = null,
    @SerialName("journal_type") val journalType: String? = null,
    @SerialName("create_date") val createDate: String? = null,
    @SerialName("create_user") val createUser: String? = null,
    val details: List<JournalTemplateDetail>? = null,
) {
    val displayName: String get() = templateName ?: "Template $templateRef"
}

@Serializable
data class JournalTemplateDetail(
    @SerialName("template_ref") val templateRef: Int,
    @SerialName("journal_sub") val journalSub: Int,
    val description: String? = null,
    val account: Int? = null,
    val child: Int? = null,
    @SerialName("sub_type") val subType: String? = null,
    val fund: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val debit: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val credit: Double? = null,
) {
    val compositeId: String get() = "$templateRef-$journalSub"
}

// endregion

// region Requests

@Serializable
data class CreateJournalHeaderRequest(
    val description: String,
    @SerialName("transaction_date") val transactionDate: String? = null,
    val amount: Double? = null,
    val type: String? = null,
    @SerialName("template_ref") val templateRef: Int? = null,
    @SerialName("party_id") val partyId: String? = null,
    val status: String? = null,
)

@Serializable
data class CreateJournalDetailRequest(
    @SerialName("journal_id") val journalId: Int,
    @SerialName("journal_subid") val journalSubid: Int,
    val account: Int? = null,
    val child: Int? = null,
    @SerialName("sub_type") val subType: String? = null,
    val description: String? = null,
    val debit: Double? = null,
    val credit: Double? = null,
    @SerialName("create_date") val createDate: String? = null,
    @SerialName("create_user") val createUser: String? = null,
    val fund: String? = null,
    val reference: String? = null,
    @SerialName("child_desc") val childDesc: String? = null,
    @SerialName("meta_data") val metaData: String? = null,
)

@Serializable
data class CreateFullJournalRequest(
    @SerialName("journal_id") val journalId: Int? = null,
    val description: String,
    @SerialName("booked_user") val bookedUser: String? = null,
    @SerialName("create_user") val createUser: String? = null,
    val period: Int? = null,
    @SerialName("period_year") val periodYear: Int? = null,
    @SerialName("transaction_date") val transactionDate: String? = null,
    val type: String? = null,
    val amount: Double? = null,
    @SerialName("sub_type") val subType: String? = null,
    @SerialName("party_id") val partyId: String? = null,
    @SerialName("template_ref") val templateRef: Int? = null,
    @SerialName("invoice_no") val invoiceNo: String? = null,
    @SerialName("due_date") val dueDate: String? = null,
    val details: List<CreateJournalDetailRequest>? = null,
)

@Serializable
data class BookJournalRequest(
    @SerialName("journal_id") val journalId: Int,
    @SerialName("user_name") val userName: String,
    val period: Int,
    val year: Int,
)

@Serializable
data class CloseJournalRequest(
    @SerialName("journal_id") val journalId: Int,
    @SerialName("booked_user") val bookedUser: String? = null,
)

@Serializable
data class JournalsByPeriodRequest(
    val period: Int,
    @SerialName("period_year") val periodYear: Int,
)

@Serializable
data class JournalsByDateRequest(
    @SerialName("start_date") val startDate: String,
    @SerialName("end_date") val endDate: String,
)

@Serializable
data class TransactionsByAccountRequest(
    val child: Int,
    val period: Int,
    @SerialName("period_year") val periodYear: Int,
)

@Serializable
data class DeleteJournalRequest(
    @SerialName("journal_id") val journalId: Int,
)

@Serializable
data class CloneJournalRequest(
    @SerialName("journal_id") val journalId: Int,
    @SerialName("template_description") val templateDescription: String,
)

@Serializable
data class CreateEvidenceRequest(
    @SerialName("journal_id") val journalId: Int? = null,
    val reference: String? = null,
    val description: String? = null,
    val location: String? = null,
    @SerialName("user_created") val userCreated: String? = null,
    @SerialName("date_created") val dateCreated: String? = null,
    val confirmed: Boolean? = null,
)

// Generic envelope returned by createJournalHeader
@Serializable
data class JournalIdResponse(@SerialName("journal_id") val journalId: Int)

// endregion
