package com.nobleledger.mobile.ui.capture

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nobleledger.mobile.ui.common.NobleCard
import com.nobleledger.mobile.ui.common.SectionLabel
import com.nobleledger.mobile.ui.common.rememberDocumentCapture
import com.nobleledger.mobile.ui.theme.NobleBlue
import com.nobleledger.mobile.ui.theme.NobleEmerald
import com.nobleledger.mobile.ui.theme.NobleWarn
import com.nobleledger.mobile.util.currencyFormat
import com.nobleledger.mobile.util.formatDate

/**
 * Capture: scan, pick or import an invoice, upload it, let the server read it,
 * then confirm the bill.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptureScreen(
    onClose: () -> Unit,
    onDraftSaved: () -> Unit,
    vm: CaptureViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val capture = rememberDocumentCapture(
        onResult = vm::startCapture,
        onError = vm::setUploadError,
    )

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            when (ui.tab) {
                                CaptureTab.Capture -> "Invoices"
                                CaptureTab.Confirm -> "Confirm Bill"
                                CaptureTab.Manual -> "Manual Entry"
                                CaptureTab.Payments -> "Payments"
                            }
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onClose) {
                            Icon(Icons.Filled.Close, contentDescription = "Close")
                        }
                    },
                )
            },
            bottomBar = {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        CaptureTabButton(
                            label = "Confirm",
                            icon = Icons.Filled.CheckCircleOutline,
                            selected = ui.tab == CaptureTab.Confirm,
                            enabled = ui.canConfirm,
                            modifier = Modifier.weight(1f),
                        ) { vm.setTab(CaptureTab.Confirm) }
                        CaptureTabButton(
                            label = "Manual",
                            icon = Icons.Filled.Edit,
                            selected = ui.tab == CaptureTab.Manual,
                            modifier = Modifier.weight(1f),
                        ) { vm.setTab(CaptureTab.Manual) }
                        CaptureTabButton(
                            label = "Payments",
                            icon = Icons.Filled.CreditCard,
                            selected = ui.tab == CaptureTab.Payments,
                            modifier = Modifier.weight(1f),
                        ) { vm.setTab(CaptureTab.Payments) }
                        CaptureTabButton(
                            label = "Back",
                            icon = Icons.AutoMirrored.Filled.Undo,
                            selected = ui.tab == CaptureTab.Capture,
                            modifier = Modifier.weight(1f),
                        ) { vm.setTab(CaptureTab.Capture) }
                    }
                }
            },
        ) { padding ->
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                when (ui.tab) {
                    CaptureTab.Capture -> CaptureTabContent(
                        ui = ui,
                        onScan = capture.scan,
                        onPickPhoto = capture.pickPhoto,
                        onPickFile = capture.pickFile,
                        onClear = vm::reset,
                        onRetryUpload = vm::retryUpload,
                        onRetryAnalysis = vm::retryAnalysis,
                    )

                    CaptureTab.Confirm -> BillFormScreen(
                        assetId = ui.uploadedAssetId,
                        capturedPayload = ui.payload,
                        prefill = ui.prefill,
                        onDone = vm::reset,
                        onViewInBooking = onDraftSaved,
                    )

                    CaptureTab.Manual -> BillFormScreen(
                        assetId = null,
                        capturedPayload = null,
                        prefill = null,
                        onViewInBooking = onDraftSaved,
                    )

                    CaptureTab.Payments -> CapturePaymentsList()
                }
            }
        }
    }
}

@Composable
private fun CaptureTabContent(
    ui: CaptureUiState,
    onScan: () -> Unit,
    onPickPhoto: () -> Unit,
    onPickFile: () -> Unit,
    onClear: () -> Unit,
    onRetryUpload: () -> Unit,
    onRetryAnalysis: () -> Unit,
) {
    val busy = ui.isUploading || ui.isAnalyzing

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val payload = ui.payload
        when {
            payload == null -> Column(
                Modifier.padding(vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(
                    Icons.Filled.DocumentScanner,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(48.dp),
                )
                Text(
                    "Capture or select an invoice",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = onScan) {
                        Icon(
                            Icons.Filled.DocumentScanner,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text("  Scan")
                    }
                    OutlinedButton(onClick = onPickPhoto) {
                        Icon(Icons.Filled.Photo, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("  Photos")
                    }
                    OutlinedButton(onClick = onPickFile) {
                        Icon(Icons.Filled.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("  Files")
                    }
                }
            }

            else -> {
                val bitmap = payload.previewBitmap()
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Captured document",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    )
                } else {
                    // A PDF has no single frame to preview, so it gets a
                    // document card instead of a blank thumbnail.
                    NobleCard(padding = 16.dp) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                Icons.Filled.Description,
                                contentDescription = null,
                                tint = NobleBlue,
                                modifier = Modifier.size(32.dp),
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    payload.originalName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                )
                                Text(
                                    payload.contentType,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                TextButton(onClick = onClear, enabled = !busy) {
                    Text("Clear Document", color = NobleWarn)
                }
            }
        }

        if (ui.isUploading) ProgressRow("Uploading document…")
        if (ui.isAnalyzing) ProgressRow("Analysing invoice…")
        if (ui.uploadedAssetId != null && !ui.isUploading) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    Icons.Filled.CloudDone,
                    contentDescription = null,
                    tint = NobleEmerald,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    "Document uploaded",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Upload failed: the captured bytes stay in memory, so retry sends the
        // same document rather than asking for it again.
        if (ui.uploadError != null && ui.payload != null) {
            OutlinedButton(onClick = onRetryUpload, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("  Retry Upload")
            }
        }

        // Analysis failed but the document is uploaded: retry, or fill the
        // form by hand with the document still attached on save.
        if (ui.analysisError != null && ui.uploadedAssetId != null) {
            OutlinedButton(onClick = onRetryAnalysis, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("  Retry Analysis")
            }
            HintText(
                "Or tap Confirm below to enter the details manually — the document is " +
                    "uploaded and will still be attached."
            )
        }

        if (ui.payload != null && !ui.isAnalyzable && ui.uploadedAssetId != null) {
            HintText(
                "PDF uploaded. AI analysis is not available for PDFs — tap Confirm below to " +
                    "enter the details; the document will still be attached."
            )
        }

        ui.prefill?.let { prefill ->
            NobleCard(padding = 16.dp) {
                SectionLabel("Extracted data")
                Spacer(Modifier.height(8.dp))
                prefill.vendorName?.let { ExtractionRow("Vendor", it) }
                prefill.invoiceNumber?.let { ExtractionRow("Invoice #", it) }
                prefill.amount?.let {
                    ExtractionRow("Amount", currencyFormat(it.toDoubleOrNull() ?: 0.0))
                }
                prefill.invoiceDate?.let { ExtractionRow("Date", formatDate(it.toString())) }
            }
            HintText("Tap Confirm below to review and save.")
        }

        ui.uploadError?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = NobleWarn)
        }
        ui.analysisError?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = NobleWarn)
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ExtractionRow(label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ProgressRow(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HintText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun CaptureTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val tint = when {
        selected -> MaterialTheme.colorScheme.primary
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(
        modifier
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}
