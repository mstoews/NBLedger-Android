package com.nobleledger.mobile.data.model

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import java.util.UUID

/**
 * A chat turn. `clientId` is @Transient so it never reaches the Go
 * `AgentRequest` handler, which accepts only `{role, content}`.
 */
@Serializable
data class ChatMessage(
    val role: String,
    val content: String,
) {
    @Transient
    val clientId: String = UUID.randomUUID().toString()
}

@Serializable
data class AgentRequest(val messages: List<ChatMessage>)

@Serializable
data class AgentResponse(val message: String)

/** Stream event envelope from the /agent/chat SSE feed. */
@Serializable
data class AgentStreamEvent(
    val type: String,
    val content: String? = null,
)

@Serializable
data class InvoiceExtraction(
    @SerialName("vendor_name") val vendorName: String? = null,
    @SerialName("invoice_number") val invoiceNumber: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class) val amount: Double? = null,
    val date: String? = null,
    @SerialName("due_date") val dueDate: String? = null,
    val description: String? = null,
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class AnalyzeInvoiceRequest(
    val image: String,
    // @EncodeDefault forces this out even though the Json config has
    // encodeDefaults = false — the backend requires the media type.
    @EncodeDefault
    @SerialName("media_type")
    val mediaType: String = "image/jpeg",
)
