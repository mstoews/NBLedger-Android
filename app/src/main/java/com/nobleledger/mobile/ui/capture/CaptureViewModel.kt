package com.nobleledger.mobile.ui.capture

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.InvoiceExtraction
import com.nobleledger.mobile.data.remote.userMessage
import com.nobleledger.mobile.data.repository.AgentRepository
import com.nobleledger.mobile.data.repository.AssetRepository
import com.nobleledger.mobile.util.CapturePayload
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** The four stops in the capture flow, as the bottom bar presents them. */
enum class CaptureTab(val label: String) {
    Capture("Back"),
    Confirm("Confirm"),
    Manual("Manual"),
    Payments("Payments"),
}

/**
 * Prefill derived from the AI extraction. Fields the server could not read
 * arrive as "" or 0 and are mapped to null here, so the form stays empty
 * instead of showing a confident "0.00".
 */
data class BillPrefill(
    val invoiceNumber: String? = null,
    val amount: String? = null,
    val description: String? = null,
    val invoiceDate: LocalDate? = null,
    val dueDate: LocalDate? = null,
    val vendorName: String? = null,
)

data class CaptureUiState(
    val tab: CaptureTab = CaptureTab.Capture,
    val payload: CapturePayload? = null,
    val isUploading: Boolean = false,
    val uploadError: String? = null,
    val uploadedAssetId: String? = null,
    val isAnalyzing: Boolean = false,
    val analysisError: String? = null,
    val extraction: InvoiceExtraction? = null,
    val prefill: BillPrefill? = null,
) {
    /**
     * Only standard image types can be analysed; PDFs are uploaded and
     * attached but go straight to manual entry.
     */
    val isAnalyzable: Boolean get() = payload?.isPdf == false

    val canConfirm: Boolean get() = uploadedAssetId != null
}

/**
 * Capture flow: scan, pick or import a document → upload to the asset store
 * → server-side AI analysis → a prefilled bill form the user confirms.
 *
 * Failures keep enough state to retry: a failed upload keeps the captured
 * bytes in memory, and a failed analysis keeps the uploaded asset and falls
 * back to manual field entry with the document still attached on save.
 */
@HiltViewModel
class CaptureViewModel @Inject constructor(
    private val assets: AssetRepository,
    private val agent: AgentRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(CaptureUiState())
    val ui: StateFlow<CaptureUiState> = _ui.asStateFlow()

    fun setTab(tab: CaptureTab) = _ui.update { it.copy(tab = tab) }

    fun setUploadError(message: String?) = _ui.update { it.copy(uploadError = message) }

    fun startCapture(payload: CapturePayload) {
        _ui.update {
            it.copy(
                payload = payload,
                uploadedAssetId = null,
                extraction = null,
                prefill = null,
                uploadError = null,
                analysisError = null,
            )
        }
        uploadAndAnalyze()
    }

    fun uploadAndAnalyze() {
        viewModelScope.launch {
            upload()
            if (_ui.value.uploadedAssetId != null && _ui.value.isAnalyzable) analyze()
        }
    }

    fun retryUpload() = uploadAndAnalyze()

    fun retryAnalysis() {
        viewModelScope.launch { analyze() }
    }

    private suspend fun upload() {
        val payload = _ui.value.payload ?: return
        _ui.update { it.copy(isUploading = true, uploadError = null) }
        runCatching {
            assets.upload(
                bytes = payload.bytes,
                kind = RECEIPT_KIND,
                contentType = payload.contentType,
                originalName = payload.originalName,
            )
        }
            .onSuccess { asset ->
                _ui.update { it.copy(isUploading = false, uploadedAssetId = asset.id) }
            }
            .onFailure { error ->
                _ui.update {
                    it.copy(isUploading = false, uploadError = "Upload failed: ${error.userMessage()}")
                }
            }
    }

    private suspend fun analyze() {
        val payload = _ui.value.payload ?: return
        if (payload.isPdf) return

        _ui.update { it.copy(isAnalyzing = true, analysisError = null) }
        runCatching { agent.analyzeInvoice(payload.base64(), payload.contentType) }
            .onSuccess { extraction ->
                _ui.update {
                    it.copy(
                        isAnalyzing = false,
                        extraction = extraction,
                        prefill = makePrefill(extraction),
                    )
                }
            }
            .onFailure { error ->
                _ui.update {
                    it.copy(
                        isAnalyzing = false,
                        analysisError = "Analysis failed: ${error.userMessage()}",
                    )
                }
            }
    }

    fun reset() = _ui.update { CaptureUiState() }

    companion object {
        const val RECEIPT_KIND = "receipts"

        /**
         * Maps an extraction to form prefill. Empty strings and a zero amount
         * mean the server could not read that field, so they become null.
         */
        fun makePrefill(extraction: InvoiceExtraction): BillPrefill = BillPrefill(
            invoiceNumber = extraction.invoiceNumber?.trim()?.ifEmpty { null },
            amount = extraction.amount?.takeIf { it > 0 }?.let { "%.2f".format(it) },
            description = extraction.description?.trim()?.ifEmpty { null },
            invoiceDate = com.nobleledger.mobile.util.parseServerDate(extraction.date),
            dueDate = com.nobleledger.mobile.util.parseServerDate(extraction.dueDate),
            vendorName = extraction.vendorName?.trim()?.ifEmpty { null },
        )
    }
}
