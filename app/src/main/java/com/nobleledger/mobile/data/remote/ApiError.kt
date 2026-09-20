package com.nobleledger.mobile.data.remote

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException

/**
 * Typed failures, mirroring Swift's `APIError`.
 *
 * Thrown from [ErrorInterceptor], which runs as an *application* interceptor
 * and therefore sees the response only after OkHttp's authenticator has had
 * its chance to refresh and retry — so a 401 reaching here is terminal.
 */
sealed class NobleApiException(message: String) : IOException(message) {

    /** The session is gone and could not be rotated. */
    class Unauthorized : NobleApiException("Session expired. Please log in again.")

    /**
     * An optimistic-concurrency rejection: the row changed since the read that
     * produced the edit. [currentUpdatedAt] is the row's present token, which
     * the server returns so a client can re-read and retry.
     *
     * Distinct from a plain 409 because the wire body carries only
     * `"error": "stale"`, and showing the user the word "stale" tells them
     * nothing about what to do. It is also NOT every 409: a lifecycle conflict
     * from book_journal_entry stays a [Server] error with its own message.
     */
    class Conflict(val currentUpdatedAt: String?) : NobleApiException(
        "Someone else changed this record while you were editing. " +
            "Reload to see the current values, then reapply your change."
    )

    /** The server refused, with its own message. */
    class Server(val statusCode: Int, message: String) : NobleApiException(message)

    /** No tenant on this device, so there is no URL to address. */
    class NoTenant : NobleApiException("No workspace selected. Please log in again.")

    companion object {
        private val lenient = Json { ignoreUnknownKeys = true; isLenient = true }

        /**
         * Maps a non-2xx body to an error, singling out the OCC conflict shape
         * (`{"error":"stale","current_updated_at":…}`) so callers can offer a
         * reload instead of showing the user "stale".
         */
        fun from(status: Int, body: String?): NobleApiException {
            if (status == 401) return Unauthorized()

            val json = body?.takeIf { it.isNotBlank() }?.let {
                runCatching { lenient.parseToJsonElement(it) as? JsonObject }.getOrNull()
            }
            fun field(name: String): String? =
                json?.get(name)?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }

            if (status == 409 && (field("error") == "stale" || json?.containsKey("current_updated_at") == true)) {
                return Conflict(field("current_updated_at"))
            }

            val message = field("message") ?: field("error") ?: "Server error ($status)."
            return Server(status, message)
        }
    }
}

/** A human-readable message for any throwable that reaches the UI. */
fun Throwable.userMessage(): String =
    (this as? NobleApiException)?.message
        ?: message?.takeIf { it.isNotBlank() }
        ?: "Something went wrong. Please try again."
