package com.nobleledger.mobile.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Opens a downloaded ledger attachment in whatever app can display it — the
 * Android counterpart to iOS's QuickLook sheet.
 *
 * The bytes are written to the app's own cache and shared through a
 * [FileProvider] grant that lasts only as long as the viewer, because these
 * are ledger documents and the public Downloads folder is readable by
 * anything on the device.
 */
object DocumentViewer {

    /** Writes [bytes] to the shared cache folder and returns the file. */
    suspend fun cache(context: Context, bytes: ByteArray, baseName: String): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "documents").apply { mkdirs() }
            // One file per asset, overwritten on re-open: the cache must not
            // grow a copy per preview.
            File(dir, "$baseName.${bytes.sniffFileExtension()}").apply { writeBytes(bytes) }
        }

    /**
     * Hands [file] to an external viewer. Returns false when the device has
     * nothing that can open it, so the caller can say so rather than failing
     * silently.
     */
    fun open(context: Context, file: File, mimeType: String): Boolean {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.documents", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    /** Drops every cached attachment. Called when a screen holding them closes. */
    fun clearCache(context: Context) {
        runCatching { File(context.cacheDir, "documents").deleteRecursively() }
    }
}
