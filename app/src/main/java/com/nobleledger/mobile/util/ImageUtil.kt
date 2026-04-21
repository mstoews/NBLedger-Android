package com.nobleledger.mobile.util

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream

/**
 * Loads the bytes at [uri] via [resolver] and returns both the decoded bitmap
 * (for preview) and a base64-encoded JPEG (for the `/agent/analyze-invoice`
 * endpoint). Re-encoding to JPEG at 80% matches Swift's
 * `image.jpegData(compressionQuality: 0.8).base64EncodedString()`.
 */
data class InvoiceImage(val bitmap: Bitmap, val base64Jpeg: String)

fun loadInvoiceImage(resolver: ContentResolver, uri: Uri): InvoiceImage? {
    val bitmap = resolver.openInputStream(uri)?.use(BitmapFactory::decodeStream) ?: return null
    val jpegBytes = ByteArrayOutputStream().use { out ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
        out.toByteArray()
    }
    val base64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
    return InvoiceImage(bitmap, base64)
}
