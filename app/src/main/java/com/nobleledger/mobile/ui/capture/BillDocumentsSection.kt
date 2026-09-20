package com.nobleledger.mobile.ui.capture

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.nobleledger.mobile.data.model.AssetRecord
import com.nobleledger.mobile.data.remote.userMessage
import com.nobleledger.mobile.data.repository.AssetRepository
import com.nobleledger.mobile.data.repository.PayablesRepository
import com.nobleledger.mobile.ui.common.NobleCard
import com.nobleledger.mobile.ui.common.SectionLabel
import com.nobleledger.mobile.ui.theme.NobleBlue
import com.nobleledger.mobile.ui.theme.NobleWarn
import com.nobleledger.mobile.util.DocumentViewer
import com.nobleledger.mobile.util.sniffMimeType
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BillDocumentsUiState(
    val assets: List<AssetRecord> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val openingAssetId: String? = null,
    val previewError: String? = null,
)

/**
 * The documents attached to a saved bill.
 *
 * Signed download URLs expire in about fifteen minutes, so a fresh one is
 * fetched for every preview and never cached, persisted or logged.
 */
@HiltViewModel
class BillDocumentsViewModel @Inject constructor(
    private val payables: PayablesRepository,
    private val assets: AssetRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(BillDocumentsUiState())
    val ui: StateFlow<BillDocumentsUiState> = _ui.asStateFlow()

    fun load(journalId: Int) {
        _ui.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching { payables.billAssets(journalId) }
                .onSuccess { list -> _ui.update { it.copy(assets = list, isLoading = false) } }
                .onFailure { error ->
                    _ui.update { it.copy(isLoading = false, error = error.userMessage()) }
                }
        }
    }

    fun open(asset: AssetRecord, onReady: (ByteArray, String) -> Unit) {
        _ui.update { it.copy(openingAssetId = asset.id, previewError = null) }
        viewModelScope.launch {
            runCatching { assets.download(asset.id) }
                .onSuccess { bytes ->
                    _ui.update { it.copy(openingAssetId = null) }
                    onReady(bytes, asset.id)
                }
                .onFailure { error ->
                    _ui.update {
                        it.copy(openingAssetId = null, previewError = error.userMessage())
                    }
                }
        }
    }

    fun setPreviewError(message: String?) = _ui.update { it.copy(previewError = message) }
}

@Composable
fun BillDocumentsSection(
    journalId: Int,
    modifier: Modifier = Modifier,
    vm: BillDocumentsViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(journalId) { vm.load(journalId) }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("Documents", Modifier.padding(start = 4.dp))
        NobleCard(padding = 14.dp) {
            when {
                ui.isLoading -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(
                        "Loading documents…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                ui.error != null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(ui.error!!, style = MaterialTheme.typography.bodyMedium, color = NobleWarn)
                    TextButton(onClick = { vm.load(journalId) }) { Text("Retry") }
                }

                ui.assets.isEmpty() -> Text(
                    "No documents attached.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                else -> ui.assets.forEachIndexed { index, asset ->
                    if (index > 0) {
                        HorizontalDivider(
                            Modifier.padding(vertical = 6.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(enabled = ui.openingAssetId == null) {
                                vm.open(asset) { bytes, assetId ->
                                    scope.launch {
                                        val file = DocumentViewer.cache(
                                            context,
                                            bytes,
                                            "bill-doc-$assetId",
                                        )
                                        val opened = DocumentViewer.open(
                                            context,
                                            file,
                                            asset.contentType ?: bytes.sniffMimeType(),
                                        )
                                        if (!opened) {
                                            vm.setPreviewError(
                                                "No app on this device can open that file."
                                            )
                                        }
                                    }
                                }
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            when {
                                asset.contentType == "application/pdf" -> Icons.Filled.PictureAsPdf
                                asset.contentType?.startsWith("image/") == true -> Icons.Filled.Image
                                else -> Icons.Filled.Description
                            },
                            contentDescription = null,
                            tint = NobleBlue,
                            modifier = Modifier.size(24.dp),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                asset.originalName ?: "Document",
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                asset.contentType?.let {
                                    Text(
                                        it,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                asset.sizeBytes?.let {
                                    Text(
                                        formatBytes(it),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        if (ui.openingAssetId == asset.id) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        }
                    }
                }
            }

            ui.previewError?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = NobleWarn,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

private fun formatBytes(bytes: Int): String = when {
    bytes >= 1_000_000 -> "%.1f MB".format(bytes / 1_000_000.0)
    bytes >= 1_000 -> "%.0f KB".format(bytes / 1_000.0)
    else -> "$bytes B"
}
