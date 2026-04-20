package com.nobleledger.mobile.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Payment(
    @SerialName("transaction_id") val transactionId: String,
    val status: String? = null,
    @SerialName("cash_child") val cashChild: Double? = null,
    @SerialName("payable_child") val payableChild: Double? = null,
    @SerialName("vendor_id") val vendorId: String? = null,
    @SerialName("invoice_id") val invoiceId: String? = null,
    val description: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val amount: Double? = null,
    @SerialName("amount_paid")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val amountPaid: Double? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val payment: Double? = null,
    @SerialName("transaction_date") val transactionDate: String? = null,
    @SerialName("due_date") val dueDate: String? = null,
    @SerialName("date_paid") val datePaid: String? = null,
    @SerialName("order_no") val orderNo: String? = null,
    @SerialName("payment_reference") val paymentReference: String? = null,
    val reference: String? = null,
    @SerialName("gst_amount") val gstAmount: Double? = null,
    @SerialName("pst_amount") val pstAmount: Double? = null,
    @SerialName("adjustment_amt") val adjustmentAmt: Double? = null,
    @SerialName("rebate_amt") val rebateAmt: Double? = null,
    @SerialName("remainder_amt") val remainderAmt: Double? = null,
    @SerialName("create_date") val createDate: String? = null,
    @SerialName("create_user") val createUser: String? = null,
    @SerialName("update_date") val updateDate: String? = null,
    @SerialName("update_user") val updateUser: String? = null,
) {
    val displayDescription: String get() = description ?: "Payment"
    val remainingBalance: Double get() = (amount ?: 0.0) - (amountPaid ?: 0.0)
}

@Serializable
data class PaymentEvent(
    @SerialName("transaction_id") val transactionId: String,
    @SerialName("transaction_event_id") val transactionEventId: Int,
    @SerialName("transaction_type") val transactionType: String? = null,
    @SerialName("create_date") val createDate: String? = null,
    @SerialName("create_user") val createUser: String? = null,
    @SerialName("update_date") val updateDate: String? = null,
    @SerialName("update_user") val updateUser: String? = null,
) {
    val compositeId: String get() = "$transactionId-$transactionEventId"
}

@Serializable
data class PaymentDetail(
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
data class PaymentTxnDetail(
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
data class CreatePaymentRequest(
    val status: String? = null,
    @SerialName("vendor_id") val vendorId: String? = null,
    @SerialName("invoice_id") val invoiceId: String? = null,
    val description: String? = null,
    val amount: Double? = null,
    @SerialName("transaction_date") val transactionDate: String? = null,
    @SerialName("due_date") val dueDate: String? = null,
    @SerialName("order_no") val orderNo: String? = null,
    val reference: String? = null,
    @SerialName("create_date") val createDate: String? = null,
    @SerialName("create_user") val createUser: String? = null,
)

@Serializable
data class UpdatePaymentRequest(
    @SerialName("transaction_id") val transactionId: String,
    val status: String? = null,
    @SerialName("cash_child") val cashChild: Double? = null,
    @SerialName("payable_child") val payableChild: Double? = null,
    @SerialName("vendor_id") val vendorId: String? = null,
    @SerialName("invoice_id") val invoiceId: String? = null,
    val description: String? = null,
    val amount: Double? = null,
    @SerialName("amount_paid") val amountPaid: Double? = null,
    val payment: Double? = null,
    @SerialName("transaction_date") val transactionDate: String? = null,
    @SerialName("due_date") val dueDate: String? = null,
    @SerialName("date_paid") val datePaid: String? = null,
    @SerialName("order_no") val orderNo: String? = null,
    @SerialName("payment_reference") val paymentReference: String? = null,
    val reference: String? = null,
    @SerialName("gst_amount") val gstAmount: Double? = null,
    @SerialName("pst_amount") val pstAmount: Double? = null,
    @SerialName("adjustment_amt") val adjustmentAmt: Double? = null,
    @SerialName("rebate_amt") val rebateAmt: Double? = null,
    @SerialName("remainder_amt") val remainderAmt: Double? = null,
    @SerialName("update_date") val updateDate: String? = null,
    @SerialName("update_user") val updateUser: String? = null,
)

@Serializable
data class ReadPaymentsByDateRequest(
    @SerialName("transaction_date") val transactionDate: String,
    @SerialName("transaction_date_2") val transactionDate2: String,
)
