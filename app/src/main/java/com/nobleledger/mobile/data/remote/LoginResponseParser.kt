package com.nobleledger.mobile.data.remote

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Normalised shape of the login response after Firebase-style auth.
 * Matches Swift's `LoginResponse` exactly.
 */
data class LoginResult(
    val token: String,
    val refreshToken: String,
    val userName: String,
    val userEmail: String,
    val companyName: String,
    val tenant: String,
)

object LoginResponseParser {

    /**
     * Extracts LoginResult from a raw login JsonObject. Tolerates both
     * flat and nested user/company shapes, matching Swift:
     *
     *   userName   = user.name   OR name
     *   userEmail  = user.email  OR email OR (fallback: request email)
     *   company    = company.name OR company_name
     */
    fun parse(
        json: JsonObject,
        fallbackEmail: String,
        tenant: String,
    ): LoginResult {
        val token = json.string("idToken").orEmpty()
        val refreshToken = json.string("refreshToken").orEmpty()

        val userObj = json["user"] as? JsonObject
        val companyObj = json["company"] as? JsonObject

        val userName = userObj?.string("name")
            ?: json.string("name").orEmpty()
        val userEmail = userObj?.string("email")
            ?: json.string("email")
            ?: fallbackEmail
        val companyName = companyObj?.string("name")
            ?: json.string("company_name").orEmpty()

        return LoginResult(
            token = token,
            refreshToken = refreshToken,
            userName = userName,
            userEmail = userEmail,
            companyName = companyName,
            tenant = tenant.trim(),
        )
    }

    /** Pulls a server error message out of a login error body, if present. */
    fun errorMessage(json: JsonObject): String? =
        json.string("message") ?: json.string("error")

    private fun JsonObject.string(key: String): String? =
        runCatching { this[key]?.jsonPrimitive?.content }.getOrNull()
}
