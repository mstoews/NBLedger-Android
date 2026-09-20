package com.nobleledger.mobile.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The direct-to-GCS asset flow (noble-go-server api/assets.go):
 *
 *   1. POST assets/upload_url  -> { id, upload_url, http_method, headers }
 *   2. PUT  <upload_url> bytes -> direct to storage, no backend bandwidth
 *   3. POST assets/{id}/confirm -> updated asset row
 *
 * Signed URLs are minted by the backend; the app never sees storage credentials.
 */

@Serializable
data class AssetUploadUrlRequest(
    val kind: String,
    @SerialName("content_type") val contentType: String,
    @SerialName("original_name") val originalName: String? = null,
)

/** Response of `POST assets/upload_url`. */
@Serializable
data class AssetUploadTicket(
    val id: String,
    @SerialName("upload_url") val uploadUrl: String,
    @SerialName("object_key") val objectKey: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("http_method") val httpMethod: String? = null,
    val headers: Map<String, String>? = null,
)

@Serializable
data class AssetConfirmRequest(
    @SerialName("size_bytes") val sizeBytes: Int,
)

/** A row of `public.assets` as returned by confirm/list endpoints. */
@Serializable
data class AssetRecord(
    val id: String,
    val kind: String? = null,
    @SerialName("object_key") val objectKey: String? = null,
    @SerialName("content_type") val contentType: String? = null,
    @SerialName("original_name") val originalName: String? = null,
    @SerialName("size_bytes") val sizeBytes: Int? = null,
    val uploaded: Boolean? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("confirmed_at") val confirmedAt: String? = null,
)

/** Response of `GET assets/{id}/download_url`. */
@Serializable
data class AssetDownloadUrl(
    @SerialName("download_url") val downloadUrl: String,
    @SerialName("expires_at") val expiresAt: String? = null,
)
