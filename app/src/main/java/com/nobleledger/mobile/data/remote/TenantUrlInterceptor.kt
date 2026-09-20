package com.nobleledger.mobile.data.remote

import com.nobleledger.mobile.data.auth.AuthStore
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Rewrites every outgoing path to the tenant-scoped base, matching Swift's
 * `baseURL = "\(host)/\(tenant)/v1"`. Retrofit interfaces declare bare paths
 * like `read_journal_header`; this is what turns them into
 * `{host}/{tenant}/v1/read_journal_header`.
 *
 * There is no `public` fallback. `public` is the template schema every tenant
 * is cloned FROM, and the server rejects it on every request path — reads
 * would serve the seed ledger and a write would contaminate every tenant
 * provisioned afterwards. An absent tenant means there is no session, so this
 * says that instead of quietly addressing the template.
 */
@Singleton
class TenantUrlInterceptor @Inject constructor(
    private val authStore: AuthStore,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val url = original.url
        val segments = url.pathSegments.filter { it.isNotEmpty() }

        // Defensive: never prefix twice.
        if (segments.size >= 2 && segments[1] == "v1") return chain.proceed(original)

        val tenant = authStore.getTenantBlocking()
        if (tenant.isEmpty()) throw NobleApiException.NoTenant()

        val rewritten = url.newBuilder().apply {
            repeat(url.pathSegments.size) { removePathSegment(0) }
            addPathSegment(tenant)
            addPathSegment("v1")
            segments.forEach { addPathSegment(it) }
        }.build()

        return chain.proceed(original.newBuilder().url(rewritten).build())
    }
}
