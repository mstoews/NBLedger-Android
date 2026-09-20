package com.nobleledger.mobile.data.remote

import com.nobleledger.mobile.data.auth.AuthStore
import com.nobleledger.mobile.data.model.AgentRequest
import com.nobleledger.mobile.data.model.AgentStreamEvent
import com.nobleledger.mobile.data.model.ChatMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

/**
 * Streams text chunks from /agent/chat as a cold Flow<String>.
 *
 * This is the direct analogue of Swift's `streamAgentMessage(messages:)` which
 * returns `AsyncStream<String>`. The server emits server-sent events shaped like:
 *
 *   data: {"type":"text","content":"Hello"}
 *   data: {"type":"text","content":", world"}
 *   data: {"type":"done"}
 *
 * We read line-by-line, decode the JSON after `data: `, and emit the content
 * on text events. On `done` or `error` we close the flow cleanly. Unlike the
 * generated Retrofit methods, this one carries its own auth header manually
 * and does NOT auto-refresh — callers should refresh ahead of time or retry
 * on failure. (Matches the limited Swift behaviour too: the Swift version
 * quietly `continuation.finish()`s on any non-2xx.)
 */
@Singleton
class AgentStreamClient @Inject constructor(
    @Named(com.nobleledger.mobile.di.NetworkModule.API_CLIENT)
    private val httpClient: OkHttpClient,
    private val authStore: AuthStore,
    private val json: Json,
) {
    private val mediaType = "application/json; charset=utf-8".toMediaType()

    fun streamAgentMessage(messages: List<ChatMessage>): Flow<String> = flow {
        val token = authStore.getTokenBlocking()
        // No "public" fallback: that schema is the template every tenant is
        // cloned from, and the server refuses it. No tenant means no session.
        val tenant = authStore.getTenantBlocking()
        if (tenant.isEmpty()) return@flow
        val host = com.nobleledger.mobile.BuildConfig.NBLEDGER_HOST.trimEnd('/')
        val url = "$host/$tenant/v1/agent/chat"

        val bodyJson = json.encodeToString(AgentRequest.serializer(), AgentRequest(messages))
        val request = Request.Builder()
            .url(url)
            .post(bodyJson.toRequestBody(mediaType))
            .header("Authorization", "Bearer $token")
            .header("Accept", "text/event-stream")
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@flow
            val source = response.body?.source() ?: return@flow

            while (!source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                val trimmed = line.trim()
                if (!trimmed.startsWith("data: ")) continue

                val payload = trimmed.removePrefix("data: ")
                val event = runCatching {
                    json.decodeFromString(AgentStreamEvent.serializer(), payload)
                }.getOrNull() ?: continue

                when (event.type) {
                    "text" -> event.content?.let { emit(it) }
                    "done", "error" -> return@flow
                    // Ignore unknown event types (forward-compat).
                    else -> {}
                }
            }
        }
    }.flowOn(Dispatchers.IO)
}
