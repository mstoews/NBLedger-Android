package com.nobleledger.mobile.ui.journals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.BookJournalRequest
import com.nobleledger.mobile.data.model.CloneJournalRequest
import com.nobleledger.mobile.data.model.CloseJournalRequest
import com.nobleledger.mobile.data.model.CreateEvidenceRequest
import com.nobleledger.mobile.data.model.GlEvidence
import com.nobleledger.mobile.data.model.JournalEntry
import com.nobleledger.mobile.data.remote.NobleApiException
import com.nobleledger.mobile.data.remote.userMessage
import com.nobleledger.mobile.data.repository.AssetRepository
import com.nobleledger.mobile.data.repository.LedgerRepository
import com.nobleledger.mobile.util.CapturePayload
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class JournalDetailUiState(
    val entry: JournalEntry? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    /** The outcome of the last lifecycle action, phrased as the server phrased it. */
    val actionMessage: String? = null,
    val actionIsFailure: Boolean = false,
    val isSubmitting: Boolean = false,
    // ─── Evidence ─────────────────────────────────────────────────────────
    val evidence: List<GlEvidence> = emptyList(),
    val isLoadingEvidence: Boolean = false,
    val isUploadingEvidence: Boolean = false,
    val evidenceError: String? = null,
    val openingEvidenceId: String? = null,
) {
    val totalDebit: Double get() = entry?.details.orEmpty().sumOf { it.debit ?: 0.0 }
    val totalCredit: Double get() = entry?.details.orEmpty().sumOf { it.credit ?: 0.0 }
    val isBalanced: Boolean get() = kotlin.math.abs(totalDebit - totalCredit) <= 0.005
}

@HiltViewModel
class JournalDetailViewModel @Inject constructor(
    private val ledger: LedgerRepository,
    private val assets: AssetRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(JournalDetailUiState())
    val ui: StateFlow<JournalDetailUiState> = _ui.asStateFlow()

    private var journalId: Int = 0

    fun start(journalId: Int) {
        if (this.journalId == journalId && _ui.value.entry != null) return
        this.journalId = journalId
        load()
        loadEvidence()
    }

    fun load() {
        _ui.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching { ledger.journalById(journalId) }
                .onSuccess { entry -> _ui.update { it.copy(entry = entry, isLoading = false) } }
                .onFailure { error ->
                    _ui.update { it.copy(isLoading = false, error = error.userMessage()) }
                }
        }
    }

    fun book(onUpdated: () -> Unit) = lifecycleAction(onUpdated) {
        val entry = _ui.value.entry ?: return@lifecycleAction "Journal not loaded."
        ledger.bookJournal(
            BookJournalRequest(
                journalId = entry.journalId ?: 0,
                userName = MOBILE_USER,
                period = entry.period ?: 1,
                year = entry.periodYear ?: LocalDate.now().year,
            )
        )
        "Journal booked successfully."
    }

    fun close(onUpdated: () -> Unit) = lifecycleAction(onUpdated) {
        val entry = _ui.value.entry ?: return@lifecycleAction "Journal not loaded."
        ledger.closeJournal(
            CloseJournalRequest(journalId = entry.journalId ?: 0, bookedUser = MOBILE_USER)
        )
        "Journal closed successfully."
    }

    fun delete(onDeleted: () -> Unit) {
        if (_ui.value.isSubmitting) return
        _ui.update { it.copy(isSubmitting = true, actionMessage = null) }
        viewModelScope.launch {
            runCatching { ledger.deleteJournal(journalId) }
                .onSuccess {
                    _ui.update { it.copy(isSubmitting = false) }
                    onDeleted()
                }
                .onFailure { error ->
                    // The same separation-of-duties rule as booking: the
                    // creator cannot delete it either.
                    _ui.update {
                        it.copy(
                            isSubmitting = false,
                            actionMessage = lifecycleMessage(error),
                            actionIsFailure = true,
                        )
                    }
                }
        }
    }

    fun clone(templateDescription: String, onCloned: () -> Unit) {
        if (_ui.value.isSubmitting) return
        _ui.update { it.copy(isSubmitting = true, actionMessage = null) }
        viewModelScope.launch {
            runCatching {
                ledger.cloneJournal(CloneJournalRequest(journalId, templateDescription))
            }
                .onSuccess {
                    _ui.update {
                        it.copy(
                            isSubmitting = false,
                            actionMessage = "Cloned as a template.",
                            actionIsFailure = false,
                        )
                    }
                    onCloned()
                }
                .onFailure { error ->
                    _ui.update {
                        it.copy(
                            isSubmitting = false,
                            actionMessage = error.userMessage(),
                            actionIsFailure = true,
                        )
                    }
                }
        }
    }

    // ─── Evidence ─────────────────────────────────────────────────────────

    fun loadEvidence() {
        _ui.update { it.copy(isLoadingEvidence = true, evidenceError = null) }
        viewModelScope.launch {
            runCatching { ledger.evidenceByJournal(journalId) }
                .onSuccess { list ->
                    _ui.update { it.copy(evidence = list, isLoadingEvidence = false) }
                }
                .onFailure {
                    _ui.update {
                        it.copy(isLoadingEvidence = false, evidenceError = "Could not load evidence.")
                    }
                }
        }
    }

    fun attachEvidence(payload: CapturePayload, onChanged: () -> Unit) {
        if (_ui.value.isUploadingEvidence) return
        _ui.update { it.copy(isUploadingEvidence = true, evidenceError = null) }
        viewModelScope.launch {
            runCatching {
                val asset = assets.upload(
                    bytes = payload.bytes,
                    kind = EVIDENCE_KIND,
                    contentType = payload.contentType,
                    originalName = payload.originalName,
                )
                ledger.createEvidence(
                    CreateEvidenceRequest(
                        journalId = journalId,
                        description = payload.originalName,
                        // The asset id lives in `location`; that is what makes
                        // a row previewable later.
                        location = asset.id,
                        dateCreated = LocalDate.now().toString(),
                        confirmed = false,
                    )
                )
            }
                .onSuccess {
                    _ui.update { it.copy(isUploadingEvidence = false) }
                    loadEvidence()
                    onChanged()
                }
                .onFailure { error ->
                    _ui.update {
                        it.copy(isUploadingEvidence = false, evidenceError = error.userMessage())
                    }
                }
        }
    }

    /**
     * Downloads an evidence document for display. Returns the bytes so the UI
     * can cache and hand them to a viewer.
     */
    fun openEvidence(item: GlEvidence, onReady: (ByteArray, String) -> Unit) {
        val assetId = item.assetId ?: return
        _ui.update { it.copy(openingEvidenceId = item.id, evidenceError = null) }
        viewModelScope.launch {
            runCatching { assets.download(assetId) }
                .onSuccess { bytes ->
                    _ui.update { it.copy(openingEvidenceId = null) }
                    onReady(bytes, assetId)
                }
                .onFailure { error ->
                    _ui.update {
                        it.copy(openingEvidenceId = null, evidenceError = error.userMessage())
                    }
                }
        }
    }

    fun setEvidenceError(message: String?) = _ui.update { it.copy(evidenceError = message) }

    fun clearActionMessage() = _ui.update { it.copy(actionMessage = null) }

    private fun lifecycleAction(onUpdated: () -> Unit, block: suspend () -> String) {
        if (_ui.value.isSubmitting) return
        _ui.update { it.copy(isSubmitting = true, actionMessage = null) }
        viewModelScope.launch {
            runCatching { block() }
                .onSuccess { message ->
                    _ui.update {
                        it.copy(isSubmitting = false, actionMessage = message, actionIsFailure = false)
                    }
                    onUpdated()
                    load()
                }
                .onFailure { error ->
                    // A 409 means the journal moved underneath us, so what is
                    // on screen is stale — including the button just pressed.
                    val stale = error is NobleApiException.Server && error.statusCode == 409
                    _ui.update {
                        it.copy(
                            isSubmitting = false,
                            actionMessage = lifecycleMessage(error, refreshed = stale),
                            actionIsFailure = true,
                        )
                    }
                    if (stale) {
                        onUpdated()
                        load()
                    }
                }
        }
    }

    /**
     * Frames a journal-lifecycle failure without rewriting it.
     *
     * The server's messages are already sentences a user can act on — the
     * separation-of-duties 403 ("you cannot book, close, delete, or clone a
     * journal you created") and the 409 lifecycle reasons ("journal 12 is
     * already posted", "…is cancelled", or a closed period). Prefixing those
     * with "Error:" made a rule the user just ran into look like a
     * malfunction.
     */
    private fun lifecycleMessage(error: Throwable, refreshed: Boolean = false): String {
        val server = error as? NobleApiException.Server ?: return "Error: ${error.userMessage()}"
        return when (server.statusCode) {
            // Not retryable by this user: someone else has to approve it.
            403 -> server.message.orEmpty()
            409 -> if (refreshed) "${server.message} — the entry has been refreshed."
            else server.message.orEmpty()

            else -> "Error: ${server.message}"
        }
    }

    companion object {
        const val MOBILE_USER = "MOBILE"
        const val EVIDENCE_KIND = "evidence"
    }
}

/**
 * Evidence attached from this app stores the storage asset UUID in `location`;
 * anything else (legacy or web-entered rows) has no previewable document.
 */
val GlEvidence.assetId: String?
    get() = location?.takeIf { runCatching { java.util.UUID.fromString(it) }.isSuccess }
