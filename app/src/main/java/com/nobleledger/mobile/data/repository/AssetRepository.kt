package com.nobleledger.mobile.data.repository

import com.nobleledger.mobile.data.model.AssetConfirmRequest
import com.nobleledger.mobile.data.model.AssetRecord
import com.nobleledger.mobile.data.model.AssetUploadTicket
import com.nobleledger.mobile.data.model.AssetUploadUrlRequest
import com.nobleledger.mobile.data.remote.NobleApiException
import com.nobleledger.mobile.data.remote.NobleLedgerApi
import com.nobleledger.mobile.di.NetworkModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

/**
 * The direct-to-storage asset flow:
 *
 *   1. POST assets/upload_url   -> a minted row plus a short-lived signed PUT URL
 *   2. PUT  <upload_url> bytes  -> straight to storage, no backend bandwidth
 *   3. POST assets/{id}/confirm -> the server verifies the object and returns the row
 *
 * Signed URLs are minted by the backend; the app never sees storage credentials.
 */
@Singleton
class AssetRepository @Inject constructor(
    private val api: NobleLedgerApi,
    @Named(NetworkModule.PLAIN_CLIENT) private val plainClient: OkHttpClient,
) {

    /**
     * One-shot upload. A successful confirm IS success — the asset is stored
     * server-side and this returns the confirmed row. Callers that need to
     * display the document fetch a fresh signed URL via [downloadUrl] at
     * display time, because signed URLs expire in about fifteen minutes and a
     * failure minting one must not read as a failed upload.
     */
    suspend fun upload(
        bytes: ByteArray,
        kind: String,
        contentType: String,
        originalName: String? = null,
    ): AssetRecord {
        val ticket = api.requestAssetUploadUrl(
            AssetUploadUrlRequest(kind = kind, contentType = contentType, originalName = originalName)
        )
        putBytes(bytes, ticket, contentType)
        return api.confirmAsset(ticket.id, AssetConfirmRequest(sizeBytes = bytes.size))
    }

    suspend fun downloadUrl(id: String): String = api.assetDownloadUrl(id).downloadUrl

    /**
     * Fetches a fresh signed URL and pulls the bytes down it.
     *
     * A new URL every time by design: signed URLs expire in about fifteen
     * minutes, so caching one would hand the caller a link that works now and
     * 404s an hour later.
     */
    suspend fun download(id: String): ByteArray = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(api.assetDownloadUrl(id).downloadUrl).get().build()
        plainClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw NobleApiException.Server(
                    response.code,
                    "Could not download the document (${response.code}).",
                )
            }
            response.body?.bytes() ?: ByteArray(0)
        }
    }

    suspend fun list(kind: String? = null): List<AssetRecord> = api.listAssets(kind)

    suspend fun delete(id: String) = api.deleteAsset(id)

    /**
     * Step 2 — PUT the bytes directly to storage. The signed URL carries its
     * own auth, so this rides the plain client with no Authorization header.
     */
    private suspend fun putBytes(
        bytes: ByteArray,
        ticket: AssetUploadTicket,
        fallbackContentType: String,
    ) = withContext(Dispatchers.IO) {
        val headers = ticket.headers.orEmpty().toMutableMap()
        val contentType = headers["Content-Type"] ?: fallbackContentType
        headers.remove("Content-Type")

        val body = bytes.toRequestBody(contentType.toMediaTypeOrNull())
        val request = Request.Builder()
            .url(ticket.uploadUrl)
            .method((ticket.httpMethod ?: "PUT").uppercase(), body)
            .apply { headers.forEach { (field, value) -> header(field, value) } }
            .build()

        plainClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw NobleApiException.Server(
                    response.code,
                    "Upload to storage failed (${response.code})."
                )
            }
        }
    }
}
