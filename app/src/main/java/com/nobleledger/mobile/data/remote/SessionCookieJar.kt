package com.nobleledger.mobile.data.remote

import android.content.Context
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Holds the server's HttpOnly refresh cookie across process restarts.
 *
 * The refresh credential is never readable by this app — it only ever travels
 * back to `/v1/auth/refresh` inside a Cookie header — so the jar IS the
 * credential store. Losing it means the user must log in with a password
 * again, which is why it is persisted rather than kept in memory.
 *
 * Expired cookies are dropped on read, and [clear] is what "log out" means for
 * the half of the session this process cannot see.
 */
@Singleton
class SessionCookieJar @Inject constructor(context: Context) : CookieJar {

    private val prefs = context.getSharedPreferences("session_cookies", Context.MODE_PRIVATE)

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        prefs.edit().apply {
            cookies.forEach { putString(keyOf(it), it.toString()) }
        }.apply()
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        val stale = mutableListOf<String>()
        val matching = prefs.all.mapNotNull { (key, value) ->
            val cookie = (value as? String)?.let { Cookie.parse(url, it) }
            when {
                cookie == null -> { stale += key; null }
                cookie.expiresAt < now -> { stale += key; null }
                cookie.matches(url) -> cookie
                else -> null
            }
        }
        if (stale.isNotEmpty()) {
            prefs.edit().apply { stale.forEach { remove(it) } }.apply()
        }
        return matching
    }

    @Synchronized
    fun clear() {
        prefs.edit().clear().apply()
    }

    private fun keyOf(cookie: Cookie) = "${cookie.domain}|${cookie.path}|${cookie.name}"
}
