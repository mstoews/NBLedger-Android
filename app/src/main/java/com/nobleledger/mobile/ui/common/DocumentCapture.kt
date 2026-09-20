package com.nobleledger.mobile.ui.common

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.nobleledger.mobile.ui.auth.findFragmentActivity
import com.nobleledger.mobile.util.CapturePayload

/**
 * The three ways a document gets into the app, as one handle.
 *
 * ML Kit's document scanner replaces iOS's VisionKit
 * `VNDocumentCameraViewController`: same crop-and-enhance capture, and it can
 * return a multi-page PDF, which a plain camera intent cannot.
 */
class DocumentCaptureLaunchers internal constructor(
    val scan: () -> Unit,
    val pickPhoto: () -> Unit,
    val pickFile: () -> Unit,
)

@Composable
fun rememberDocumentCapture(
    onResult: (CapturePayload) -> Unit,
    onError: (String) -> Unit,
): DocumentCaptureLaunchers {
    val context = LocalContext.current
    val resolver = context.contentResolver
    val activity = context.findFragmentActivity()

    val scanLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val scanned = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
        if (scanned == null) {
            // A cancelled scan is not a failure; only say something when the
            // user actually went through with one and we got nothing back.
            if (result.resultCode == android.app.Activity.RESULT_OK) {
                onError("Could not read the scanned document.")
            }
            return@rememberLauncherForActivityResult
        }
        // Prefer the PDF: a multi-page scan collapses to one attachment, and
        // the first page alone would silently drop the rest.
        val uri = scanned.pdf?.uri ?: scanned.pages?.firstOrNull()?.imageUri
        if (uri == null) {
            onError("The scan produced no pages.")
            return@rememberLauncherForActivityResult
        }
        val payload = CapturePayload.fromUri(resolver, uri, "scan-${System.currentTimeMillis()}")
        if (payload == null) onError("Could not read the scanned document.") else onResult(payload)
    }

    val photoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val payload = CapturePayload.fromUri(resolver, uri, "photo-${System.currentTimeMillis()}")
        if (payload == null) onError("Could not load the selected photo.") else onResult(payload)
    }

    val fileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val payload = CapturePayload.fromUri(resolver, uri, "document-${System.currentTimeMillis()}")
        if (payload == null) {
            onError("Unsupported file. Choose an image or a PDF.")
        } else {
            onResult(payload)
        }
    }

    return remember(activity) {
        DocumentCaptureLaunchers(
            scan = {
                val host = activity
                if (host == null) {
                    onError("The scanner is unavailable on this screen.")
                } else {
                    val options = GmsDocumentScannerOptions.Builder()
                        .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                        .setGalleryImportAllowed(true)
                        .setPageLimit(PAGE_LIMIT)
                        .setResultFormats(
                            GmsDocumentScannerOptions.RESULT_FORMAT_PDF,
                            GmsDocumentScannerOptions.RESULT_FORMAT_JPEG,
                        )
                        .build()
                    GmsDocumentScanning.getClient(options)
                        .getStartScanIntent(host)
                        .addOnSuccessListener { sender ->
                            scanLauncher.launch(IntentSenderRequest.Builder(sender).build())
                        }
                        .addOnFailureListener { error ->
                            onError(error.localizedMessage ?: "Could not start the scanner.")
                        }
                }
            },
            pickPhoto = {
                photoLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            pickFile = { fileLauncher.launch(arrayOf("image/*", "application/pdf")) },
        )
    }
}

/** Ten pages is well past what a vendor invoice needs and keeps uploads sane. */
private const val PAGE_LIMIT = 10
