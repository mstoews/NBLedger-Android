package com.nobleledger.mobile.data.remote

import com.nobleledger.mobile.data.auth.AuthStore
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Rewrites outgoing URLs to inject the tenant slug and v1 prefix, matching
 * Swift's `baseURL = "\(host)/\(slug)/v1"`.
 *
 * Retrofit interfaces can declare relative paths like "read_journal_header"
 * or "api/create_link_token" (leading "api/" paths stay outside the tenant
 * and v1 prefix — see Swift's two styles of paths). To keep the rules simple:
 *
 *   - Paths that begin with "api/" are kept as-is (Plaid + invoice endpoints).
 *   - All other paths are prefixed with "{tenant|public}/v1/".
 *
 * This is pure URL rewriting, no body changes. Cheap and interceptor-safe.
 */
@Singleton
class TenantUrlInterceptor @Inject constructor(
    private val authStore: AuthStore,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val originalUrl: HttpUrl = original.url

        // Path segments without the leading "/"
        val segments = originalUrl.pathSegments.filter { it.isNotEmpty() }
        if (segments.isEmpty()) return chain.proceed(original)

        // Leave /api/* endpoints (Plaid + invoice) alone.
        if (segments.first() == "api") return chain.proceed(original)

        // Skip if we've already rewritten this request (defensive).
        if (segments.size >= 2 && segments[1] == "v1") return chain.proceed(original)

        val slug = authStore.getTenantBlocking().ifEmpty { "public" }

        val newUrl = originalUrl.newBuilder().apply {
            // Clear existing segments and reinsert with slug/v1/ prefix.
            val copy = segments.toList()
            for (i in originalUrl.pathSegments.indices) {
                removePathSegment(0)
            }
            addPathSegment(slug)
            addPathSegment("v1")
            copy.forEach { addPathSegment(it) }
        }.build()

        return chain.proceed(original.newBuilder().url(newUrl).build())
    }
}
