package com.nobleledger.mobile.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

// region Plaid / Banking

@Serializable
data class LinkTokenResponse(
    @SerialName("link_token") val linkToken: String,
)

@Serializable
data class ExchangeTokenRequest(
    @SerialName("public_token") val publicToken: String,
)

@Serializable
data class BankAccount(
    @SerialName("account_id") val accountId: String,
    val name: String? = null,
    @SerialName("official_name") val officialName: String? = null,
    val type: String? = null,
    val subtype: String? = null,
    val mask: String? = null,
    @SerialName("current_balance") val currentBalance: Double? = null,
    @SerialName("available_balance") val availableBalance: Double? = null,
    @SerialName("iso_currency_code") val isoCurrencyCode: String? = null,
    @SerialName("institution_name") val institutionName: String? = null,
) {
    val id: String get() = accountId
    val displayName: String get() = officialName ?: name ?: "Account ••${mask ?: ""}"
}

@Serializable
data class BankTransaction(
    @SerialName("transaction_id") val transactionId: String,
    @SerialName("account_id") val accountId: String? = null,
    val name: String? = null,
    @SerialName("merchant_name") val merchantName: String? = null,
    val amount: Double? = null,
    val date: String? = null,
    val category: List<String>? = null,
    val pending: Boolean? = null,
    @SerialName("iso_currency_code") val isoCurrencyCode: String? = null,
) {
    val id: String get() = transactionId
    val displayName: String get() = merchantName ?: name ?: "Transaction"
    val primaryCategory: String? get() = category?.firstOrNull()
}

// endregion

// region AI Agent

/**
 * ChatMessage is constructed client-side with a fresh UUID that the server never
 * sees (matches the Swift behaviour — `id` is not a CodingKey there either,
 * but `Codable` auto-synthesis includes it. To stay compatible with the Go
 * `AgentRequest` handler we only send role+content on the wire).
 */
@Serializable
data class ChatMessage(
    val role: String,
    val content: String,
) {
    // Client-side identifier for Compose lists; NOT serialised.
    @kotlinx.serialization.Transient
    val clientId: String = UUID.randomUUID().toString()
}

@Serializable
data class AgentRequest(val messages: List<ChatMessage>)

@Serializable
data class AgentResponse(val message: String)

/** Stream event envelope from /agent/chat SSE. */
@Serializable
data class AgentStreamEvent(
    val type: String,
    val content: String? = null,
)

// endregion

// region Invoice AI extraction

@Serializable
data class InvoiceExtraction(
    @SerialName("vendor_name") val vendorName: String? = null,
    @SerialName("invoice_number") val invoiceNumber: String? = null,
    val amount: Double? = null,
    val date: String? = null,
    @SerialName("due_date") val dueDate: String? = null,
    val description: String? = null,
)

@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
@Serializable
data class AnalyzeInvoiceRequest(
    val image: String, // base64
    // @EncodeDefault forces this to serialize even though the global Json config
    // has `encodeDefaults = false` — the backend requires the media type.
    @kotlinx.serialization.EncodeDefault
    @SerialName("media_type")
    val mediaType: String = "image/jpeg",
)

// endregion
