package com.nobleledger.mobile.data.repository

import com.nobleledger.mobile.data.remote.NobleApiException

/**
 * Resolves the optimistic-concurrency token for a guarded write, re-reading
 * the row when the caller has none in hand.
 *
 * It never synthesises one. Sending `now()` or an empty string would either
 * 400 or — worse, if the server ever relaxed — reopen the lost-update hole the
 * token exists to close.
 */
suspend fun resolveOccToken(provided: String, reread: suspend () -> String?): String {
    if (provided.isNotEmpty()) return provided
    val token = reread()
    if (token.isNullOrEmpty()) {
        throw NobleApiException.Server(
            0,
            "Could not determine this record's version. Reload and try again."
        )
    }
    return token
}
