package com.nobleledger.mobile.data.repository

import com.nobleledger.mobile.data.model.AnalyzeInvoiceRequest
import com.nobleledger.mobile.data.model.ChatMessage
import com.nobleledger.mobile.data.model.InvoiceExtraction
import com.nobleledger.mobile.data.remote.AgentStreamClient
import com.nobleledger.mobile.data.remote.NobleLedgerApi
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AgentRepository @Inject constructor(
    private val api: NobleLedgerApi,
    private val stream: AgentStreamClient,
) {
    fun streamMessage(history: List<ChatMessage>): Flow<String> = stream.streamAgentMessage(history)

    suspend fun analyzeInvoice(base64Image: String, mediaType: String = "image/jpeg"): InvoiceExtraction =
        api.analyzeInvoice(AnalyzeInvoiceRequest(image = base64Image, mediaType = mediaType))
}
