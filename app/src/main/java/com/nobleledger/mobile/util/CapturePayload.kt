package com.nobleledger.mobile.util

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import java.io.ByteArrayOutputStream

/**
 * A document the user captured or picked, ready to upload.
 *
 * Only images and PDFs are accepted — the same set the iOS capture flow takes,
 * and the only kinds the invoice analyser and the document previewer can make
 * sense of.
 */
data class CapturePayload(
    val bytes: ByteArray,
    val contentType: String,
    val originalName: String,
) {
    val isPdf: Boolean get() = contentType == "application/pdf"

    /** Base64 for `/agent/analyze-invoice`, which takes the image inline. */
    fun base64(): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    /** A preview bitmap, or null for a PDF (which has no single frame to show). */
    fun previewBitmap(): Bitmap? =
        if (isPdf) null else BitmapFactory.decodeByteArray(bytes, 0, bytes.size)

    // Data classes with an array member need these by hand: the generated ones
    // compare references, so two payloads holding identical bytes would differ.
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CapturePayload) return false
        return contentType == other.contentType &&
            originalName == other.originalName &&
            bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int =
        (bytes.contentHashCode() * 31 + contentType.hashCode()) * 31 + originalName.hashCode()

    companion object {
        /**
         * Sniffs the bytes rather than trusting a file extension, then
         * re-encodes anything that is not already a JPEG or a PDF.
         *
         * A HEIC from the photo picker or a PNG screenshot both reach the
         * server as JPEG; a PDF passes through untouched, because rasterising
         * it would throw away the pages after the first.
         */
        fun from(bytes: ByteArray, fileName: String): CapturePayload? {
            if (bytes.isEmpty()) return null

            if (bytes.startsWithPdfHeader()) {
                return CapturePayload(bytes, "application/pdf", fileName.ensureExtension("pdf"))
            }

            if (bytes.startsWithJpegHeader()) {
                return CapturePayload(bytes, "image/jpeg", fileName.ensureExtension("jpg"))
            }

            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val jpeg = ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                out.toByteArray()
            }
            return CapturePayload(jpeg, "image/jpeg", fileName.ensureExtension("jpg"))
        }

        /** Reads a picked or scanned [uri] and normalises it. */
        fun fromUri(resolver: ContentResolver, uri: Uri, fallbackName: String): CapturePayload? {
            val bytes = runCatching {
                resolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull() ?: return null
            return from(bytes, resolver.displayName(uri) ?: fallbackName)
        }

        private const val JPEG_QUALITY = 85

        private fun ByteArray.startsWithPdfHeader(): Boolean =
            size >= 4 && this[0] == 0x25.toByte() && this[1] == 0x50.toByte() &&
                this[2] == 0x44.toByte() && this[3] == 0x46.toByte()

        private fun ByteArray.startsWithJpegHeader(): Boolean =
            size >= 3 && this[0] == 0xFF.toByte() && this[1] == 0xD8.toByte() &&
                this[2] == 0xFF.toByte()

        private fun String.ensureExtension(extension: String): String =
            if (substringAfterLast('.', "").equals(extension, ignoreCase = true)) this
            else "$this.$extension"

        private fun ContentResolver.displayName(uri: Uri): String? = runCatching {
            query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }
}

/** The extension QuickLook-equivalent viewers need, sniffed from the bytes. */
fun ByteArray.sniffFileExtension(): String = when {
    size >= 4 && this[0] == 0x25.toByte() && this[1] == 0x50.toByte() &&
        this[2] == 0x44.toByte() && this[3] == 0x46.toByte() -> "pdf"

    size >= 4 && this[0] == 0x89.toByte() && this[1] == 0x50.toByte() &&
        this[2] == 0x4E.toByte() && this[3] == 0x47.toByte() -> "png"

    else -> "jpg"
}

/** The MIME type matching [sniffFileExtension]. */
fun ByteArray.sniffMimeType(): String = when (sniffFileExtension()) {
    "pdf" -> "application/pdf"
    "png" -> "image/png"
    else -> "image/jpeg"
}
