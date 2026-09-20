package com.nobleledger.mobile.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// region Vendor (minimal) / AP Vendor (full)

@Serializable
data class Vendor(
    @SerialName("party_id") val partyId: String,
    val name: String? = null,
    @SerialName("party_type") val partyType: String? = null,
    @SerialName("address_id") val addressId: Int? = null,
    @SerialName("create_date") val createDate: String? = null,
    @SerialName("create_user") val createUser: String? = null,
    @SerialName("update_date") val updateDate: String? = null,
    @SerialName("update_user") val updateUser: String? = null,
) {
    val displayName: String get() = name ?: partyId
}

@Serializable
data class ApVendor(
    val id: String,
    val name: String,
    @SerialName("short_name") val shortName: String? = null,
    val address1: String? = null,
    val address2: String? = null,
    val address3: String? = null,
    @SerialName("postal_code") val postalCode: String? = null,
    val phone: String? = null,
    val fax: String? = null,
    val account: Double? = null,
    val child: Double? = null,
    @SerialName("vat_account") val vatAccount: Double? = null,
    @SerialName("vat_child") val vatChild: Double? = null,
    @SerialName("ap_account") val apAccount: Double? = null,
    @SerialName("ap_child") val apChild: Double? = null,
    val description: String? = null,
    val contact: String? = null,
    val type: String? = null,
    val status: String? = null,
    @SerialName("vendor_terms") val vendorTerms: Double? = null,
    @SerialName("create_date") val createDate: String? = null,
    @SerialName("create_user") val createUser: String? = null,
    @SerialName("update_date") val updateDate: String? = null,
    @SerialName("update_user") val updateUser: String? = null,
    /**
     * OCC token for `update_ap_vendor`. Distinct from [updateDate] (a date):
     * this is the row's `updated_at` timestamp column.
     */
    @SerialName("updated_at") val updatedAt: String? = null,
) {
    val displayName: String get() = shortName ?: name
}

@Serializable
data class CreateApVendorRequest(
    val name: String,
    @SerialName("short_name") val shortName: String? = null,
    val address1: String? = null,
    val address2: String? = null,
    val address3: String? = null,
    @SerialName("postal_code") val postalCode: String? = null,
    val phone: String? = null,
    val fax: String? = null,
    val account: Double? = null,
    val child: Double? = null,
    @SerialName("vat_account") val vatAccount: Double? = null,
    @SerialName("vat_child") val vatChild: Double? = null,
    @SerialName("ap_account") val apAccount: Double? = null,
    @SerialName("ap_child") val apChild: Double? = null,
    val description: String? = null,
    val contact: String? = null,
    val type: String? = null,
    val status: String? = null,
    @SerialName("vendor_terms") val vendorTerms: Double? = null,
    @SerialName("create_date") val createDate: String? = null,
    @SerialName("create_user") val createUser: String? = null,
)

@Serializable
data class UpdateApVendorRequest(
    val id: String,
    val name: String,
    @SerialName("short_name") val shortName: String? = null,
    val address1: String? = null,
    val address2: String? = null,
    val address3: String? = null,
    @SerialName("postal_code") val postalCode: String? = null,
    val phone: String? = null,
    val fax: String? = null,
    val account: Double? = null,
    val child: Double? = null,
    @SerialName("vat_account") val vatAccount: Double? = null,
    @SerialName("vat_child") val vatChild: Double? = null,
    @SerialName("ap_account") val apAccount: Double? = null,
    @SerialName("ap_child") val apChild: Double? = null,
    val description: String? = null,
    val contact: String? = null,
    val type: String? = null,
    val status: String? = null,
    @SerialName("vendor_terms") val vendorTerms: Double? = null,
    @SerialName("update_date") val updateDate: String? = null,
    @SerialName("update_user") val updateUser: String? = null,
    /**
     * §22 OCC token: the row's `updated_at` from the read that produced this
     * edit. Required — omitting it is a 400, and a mismatch is a 409.
     */
    @SerialName("expected_updated_at") val expectedUpdatedAt: String,
)

// endregion

// region AR Customer

@Serializable
data class ArCustomer(
    @SerialName("customer_id") val customerId: String,
    @SerialName("customer_name") val customerName: String,
    @SerialName("customer_short_name") val customerShortName: String? = null,
    @SerialName("customer_address1") val customerAddress1: String? = null,
    @SerialName("customer_address2") val customerAddress2: String? = null,
    @SerialName("customer_address3") val customerAddress3: String? = null,
    @SerialName("customer_postal_code") val customerPostalCode: String? = null,
    @SerialName("customer_phone") val customerPhone: String? = null,
    @SerialName("customer_fax") val customerFax: String? = null,
    @SerialName("customer_account") val customerAccount: Double? = null,
    @SerialName("customer_child") val customerChild: Double? = null,
    @SerialName("customer_vat_account") val customerVatAccount: Double? = null,
    @SerialName("customer_vat_child") val customerVatChild: Double? = null,
    @SerialName("customer_ap_account") val customerApAccount: Double? = null,
    @SerialName("customer_ap_child") val customerApChild: Double? = null,
    @SerialName("customer_description") val customerDescription: String? = null,
    @SerialName("customer_contact") val customerContact: String? = null,
    @SerialName("customer_type") val customerType: String? = null,
    @SerialName("customer_status") val customerStatus: String? = null,
    @SerialName("customer_terms") val customerTerms: Double? = null,
    @SerialName("create_date") val createDate: String? = null,
    @SerialName("create_user") val createUser: String? = null,
    @SerialName("update_date") val updateDate: String? = null,
    @SerialName("update_user") val updateUser: String? = null,
    /** OCC token for `update_ar_customer` — the row's `updated_at` column. */
    @SerialName("updated_at") val updatedAt: String? = null,
) {
    val displayName: String get() = customerShortName ?: customerName
}

@Serializable
data class CreateArCustomerRequest(
    @SerialName("customer_id") val customerId: String,
    @SerialName("customer_name") val customerName: String,
    @SerialName("customer_short_name") val customerShortName: String? = null,
    @SerialName("customer_address1") val customerAddress1: String? = null,
    @SerialName("customer_address2") val customerAddress2: String? = null,
    @SerialName("customer_address3") val customerAddress3: String? = null,
    @SerialName("customer_postal_code") val customerPostalCode: String? = null,
    @SerialName("customer_phone") val customerPhone: String? = null,
    @SerialName("customer_fax") val customerFax: String? = null,
    @SerialName("customer_account") val customerAccount: Double? = null,
    @SerialName("customer_child") val customerChild: Double? = null,
    @SerialName("customer_vat_account") val customerVatAccount: Double? = null,
    @SerialName("customer_vat_child") val customerVatChild: Double? = null,
    @SerialName("customer_ap_account") val customerApAccount: Double? = null,
    @SerialName("customer_ap_child") val customerApChild: Double? = null,
    @SerialName("customer_description") val customerDescription: String? = null,
    @SerialName("customer_contact") val customerContact: String? = null,
    @SerialName("customer_type") val customerType: String? = null,
    @SerialName("customer_status") val customerStatus: String? = null,
    @SerialName("customer_terms") val customerTerms: Double? = null,
    @SerialName("create_date") val createDate: String? = null,
    @SerialName("create_user") val createUser: String? = null,
)

@Serializable
data class UpdateArCustomerRequest(
    @SerialName("customer_id") val customerId: String,
    @SerialName("customer_name") val customerName: String,
    @SerialName("customer_short_name") val customerShortName: String? = null,
    @SerialName("customer_address1") val customerAddress1: String? = null,
    @SerialName("customer_address2") val customerAddress2: String? = null,
    @SerialName("customer_address3") val customerAddress3: String? = null,
    @SerialName("customer_postal_code") val customerPostalCode: String? = null,
    @SerialName("customer_phone") val customerPhone: String? = null,
    @SerialName("customer_fax") val customerFax: String? = null,
    @SerialName("customer_account") val customerAccount: Double? = null,
    @SerialName("customer_child") val customerChild: Double? = null,
    @SerialName("customer_vat_account") val customerVatAccount: Double? = null,
    @SerialName("customer_vat_child") val customerVatChild: Double? = null,
    @SerialName("customer_ap_account") val customerApAccount: Double? = null,
    @SerialName("customer_ap_child") val customerApChild: Double? = null,
    @SerialName("customer_description") val customerDescription: String? = null,
    @SerialName("customer_contact") val customerContact: String? = null,
    @SerialName("customer_type") val customerType: String? = null,
    @SerialName("customer_status") val customerStatus: String? = null,
    @SerialName("customer_terms") val customerTerms: Double? = null,
    @SerialName("update_date") val updateDate: String? = null,
    @SerialName("update_user") val updateUser: String? = null,
    /**
     * §22 OCC token: the row's `updated_at` from the read that produced this
     * edit. Required — omitting it is a 400, and a mismatch is a 409.
     */
    @SerialName("expected_updated_at") val expectedUpdatedAt: String,
)

// endregion

// region AR Transactions

@Serializable
data class ArTransaction(
    val id: String,
    @SerialName("customer_id") val customerId: String? = null,
    @SerialName("journal_id") val journalId: Double? = null,
    @SerialName("ar_cash_child") val arCashChild: Double? = null,
    val status: String? = null,
    @SerialName("ar_child") val arChild: Double? = null,
    @SerialName("transaction_date") val transactionDate: String? = null,
    @SerialName("due_date") val dueDate: String? = null,
    @SerialName("receipt_no") val receiptNo: String? = null,
    val reference: String? = null,
    val description: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val amount: Double? = null,
    @SerialName("amount_received")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val amountReceived: Double? = null,
    @SerialName("date_paid") val datePaid: String? = null,
    @SerialName("adjustment_amt") val adjustmentAmt: Double? = null,
    @SerialName("remainder_amt") val remainderAmt: Double? = null,
    @SerialName("receipt_req") val receiptReq: Int? = null,
    @SerialName("create_date") val createDate: String? = null,
    @SerialName("create_user") val createUser: String? = null,
    @SerialName("update_date") val updateDate: String? = null,
    @SerialName("update_user") val updateUser: String? = null,
    /** OCC token for the AR transaction writes — the row's `updated_at`. */
    @SerialName("updated_at") val updatedAt: String? = null,
) {
    val displayDescription: String get() = description ?: "AR Transaction"
    val remainingBalance: Double get() = (amount ?: 0.0) - (amountReceived ?: 0.0)
}

@Serializable
data class ArTransactionDetail(
    @SerialName("transaction_id") val transactionId: String,
    @SerialName("transaction_item_id") val transactionItemId: Int,
    val account: Int? = null,
    val child: Int? = null,
    @SerialName("class") val clazz: String? = null,
    val description: String? = null,
    val fund: String? = null,
    val reference: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val debit: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val credit: Double? = null,
    @SerialName("create_date") val createDate: String? = null,
    @SerialName("create_user") val createUser: String? = null,
) {
    val compositeId: String get() = "$transactionId-$transactionItemId"
}

@Serializable
data class CreateArTransactionRequest(
    @SerialName("customer_id") val customerId: String? = null,
    val status: String? = null,
    @SerialName("transaction_date") val transactionDate: String? = null,
    @SerialName("due_date") val dueDate: String? = null,
    @SerialName("receipt_no") val receiptNo: String? = null,
    val reference: String? = null,
    val description: String? = null,
    val amount: Double? = null,
    @SerialName("create_date") val createDate: String? = null,
    @SerialName("create_user") val createUser: String? = null,
)

@Serializable
data class UpdateArAmountReceivedRequest(
    val id: String,
    @SerialName("amount_received") val amountReceived: Double? = null,
    @SerialName("date_paid") val datePaid: String? = null,
    @SerialName("update_user") val updateUser: String? = null,
    /** §22 OCC token — see [UpdateArCustomerRequest.expectedUpdatedAt]. */
    @SerialName("expected_updated_at") val expectedUpdatedAt: String,
)

@Serializable
data class UpdateArStatusRequest(
    val id: String,
    val status: String? = null,
    @SerialName("update_user") val updateUser: String? = null,
    /** §22 OCC token — see [UpdateArCustomerRequest.expectedUpdatedAt]. */
    @SerialName("expected_updated_at") val expectedUpdatedAt: String,
)

// endregion
