package com.nobleledger.mobile.ui.journals

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nobleledger.mobile.data.model.GlEvidence
import com.nobleledger.mobile.data.model.JournalDetail
import com.nobleledger.mobile.ui.auth.BiometricGate
import com.nobleledger.mobile.ui.auth.findFragmentActivity
import com.nobleledger.mobile.ui.common.ConfirmDialog
import com.nobleledger.mobile.ui.common.DetailRow
import com.nobleledger.mobile.ui.common.MoneyText
import com.nobleledger.mobile.ui.common.NobleCard
import com.nobleledger.mobile.ui.common.SectionLabel
import com.nobleledger.mobile.ui.common.rememberDocumentCapture
import com.nobleledger.mobile.ui.theme.NobleEmerald
import com.nobleledger.mobile.ui.theme.NobleWarn
import com.nobleledger.mobile.util.DocumentViewer
import com.nobleledger.mobile.util.currencyFormat
import com.nobleledger.mobile.util.formatDate
import com.nobleledger.mobile.util.sniffMimeType
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalDetailScreen(
    journalId: Int,
    onBack: () -> Unit,
    onUpdate: () -> Unit,
    vm: JournalDetailViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context.findFragmentActivity()
    val scope = rememberCoroutineScope()

    var confirmBook by remember { mutableStateOf(false) }
    var confirmClose by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showClone by remember { mutableStateOf(false) }
    var showAttachOptions by remember { mutableStateOf(false) }

    LaunchedEffect(journalId) { vm.start(journalId) }
    BackHandler(onBack = onBack)

    // Previewed attachments live in the cache only while this screen does.
    DisposableEffect(Unit) {
        onDispose { DocumentViewer.clearCache(context) }
    }

    val capture = rememberDocumentCapture(
        onResult = { payload -> vm.attachEvidence(payload, onUpdate) },
        onError = vm::setEvidenceError,
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Journal $journalId") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        val entry = ui.entry
        when {
            ui.isLoading && entry == null -> Box(
                Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }

            entry == null -> com.nobleledger.mobile.ui.common.ErrorView(
                ui.error ?: "Could not load this journal.",
                onRetry = vm::load,
            )

            else -> Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SectionLabel("Header", Modifier.padding(top = 8.dp, start = 4.dp))
                NobleCard(padding = 14.dp) {
                    DetailRow("Journal #", "${entry.journalId ?: 0}")
                    DetailRow("Description", entry.displayDescription)
                    entry.type?.let { DetailRow("Type", it) }
                    entry.status?.let { DetailRow("Status", it) }
                    if (entry.booked == true) {
                        DetailRow("Booked", "Yes")
                        entry.bookedDate?.let { DetailRow("Booked Date", formatDate(it)) }
                        entry.bookedUser?.let { DetailRow("Booked By", it) }
                    }
                    entry.transactionDate?.let { DetailRow("Transaction Date", formatDate(it)) }
                    if (entry.period != null && entry.periodYear != null) {
                        DetailRow("Period", "${entry.period} / ${entry.periodYear}")
                    }
                    entry.partyId?.let { DetailRow("Party", it) }
                    entry.invoiceNo?.let { DetailRow("Invoice #", it) }
                    entry.dueDate?.let { DetailRow("Due Date", formatDate(it)) }
                    entry.templateName?.let { DetailRow("Template", it) }
                }

                SectionLabel("Amounts", Modifier.padding(top = 12.dp, start = 4.dp))
                NobleCard(padding = 14.dp) {
                    entry.amount?.let { AmountRow("Total Amount", it) }
                    if (!entry.details.isNullOrEmpty()) {
                        AmountRow("Total Debits", ui.totalDebit)
                        AmountRow("Total Credits", ui.totalCredit, NobleEmerald)
                        if (!ui.isBalanced) {
                            AmountRow(
                                "Difference",
                                ui.totalDebit - ui.totalCredit,
                                NobleWarn,
                                bold = true,
                            )
                        }
                    }
                }

                SectionLabel("Journal lines", Modifier.padding(top = 12.dp, start = 4.dp))
                NobleCard(padding = 14.dp) {
                    val details = entry.details.orEmpty()
                    if (details.isEmpty()) {
                        Text(
                            "No journal lines.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        details.forEachIndexed { index, detail ->
                            if (index > 0) {
                                HorizontalDivider(
                                    Modifier.padding(vertical = 6.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                )
                            }
                            JournalDetailRow(detail)
                        }
                    }
                }

                EvidenceSection(
                    ui = ui,
                    onAttach = { showAttachOptions = true },
                    onOpen = { item ->
                        vm.openEvidence(item) { bytes, assetId ->
                            scope.launch {
                                val file = DocumentViewer.cache(context, bytes, "evidence-$assetId")
                                if (!DocumentViewer.open(context, file, bytes.sniffMimeType())) {
                                    vm.setEvidenceError("No app on this device can open that file.")
                                }
                            }
                        }
                    },
                )

                ui.actionMessage?.let { message ->
                    NobleCard(padding = 14.dp) {
                        Text(
                            message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (ui.actionIsFailure) NobleWarn else NobleEmerald,
                        )
                    }
                }

                SectionLabel("Actions", Modifier.padding(top = 12.dp, start = 4.dp))
                NobleCard(padding = 6.dp) {
                    if (entry.booked != true) {
                        ActionRow(
                            Icons.AutoMirrored.Filled.MenuBook,
                            "Book Journal",
                            enabled = !ui.isSubmitting,
                        ) { confirmBook = true }
                    }
                    if (entry.status?.uppercase() != "CLOSED") {
                        ActionRow(Icons.Filled.Lock, "Close Journal", enabled = !ui.isSubmitting) {
                            confirmClose = true
                        }
                    }
                    ActionRow(
                        Icons.Filled.ContentCopy,
                        "Clone as Template",
                        enabled = !ui.isSubmitting,
                    ) { showClone = true }
                    ActionRow(
                        Icons.Filled.Delete,
                        "Delete Journal",
                        enabled = !ui.isSubmitting,
                        tint = NobleWarn,
                    ) { confirmDelete = true }
                }

                Spacer(Modifier.height(32.dp))
            }
        }
    }

    if (showAttachOptions) {
        AttachEvidenceDialog(
            onScan = { showAttachOptions = false; capture.scan() },
            onPhoto = { showAttachOptions = false; capture.pickPhoto() },
            onFile = { showAttachOptions = false; capture.pickFile() },
            onDismiss = { showAttachOptions = false },
        )
    }

    if (confirmBook) {
        ConfirmDialog(
            title = "Book this journal entry?",
            message = "This will post the journal to the general ledger.",
            confirmLabel = "Book",
            onConfirm = {
                confirmBook = false
                scope.launch {
                    if (BiometricGate.confirm(activity, "Book journal $journalId")) {
                        vm.book(onUpdate)
                    }
                }
            },
            onDismiss = { confirmBook = false },
        )
    }

    if (confirmClose) {
        ConfirmDialog(
            title = "Close this journal entry?",
            confirmLabel = "Close",
            onConfirm = {
                confirmClose = false
                scope.launch {
                    if (BiometricGate.confirm(activity, "Close journal $journalId")) {
                        vm.close(onUpdate)
                    }
                }
            },
            onDismiss = { confirmClose = false },
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete this journal entry?",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = {
                confirmDelete = false
                scope.launch {
                    if (BiometricGate.confirm(activity, "Delete journal $journalId")) {
                        vm.delete {
                            onUpdate()
                            onBack()
                        }
                    }
                }
            },
            onDismiss = { confirmDelete = false },
        )
    }

    if (showClone) {
        CloneJournalDialog(
            journalId = journalId,
            isSubmitting = ui.isSubmitting,
            onDismiss = { showClone = false },
            onClone = { description ->
                vm.clone(description) {
                    showClone = false
                    vm.load()
                }
            },
        )
    }
}

@Composable
private fun EvidenceSection(
    ui: JournalDetailUiState,
    onAttach: () -> Unit,
    onOpen: (GlEvidence) -> Unit,
) {
    SectionLabel("Evidence", Modifier.padding(top = 12.dp, start = 4.dp))
    NobleCard(padding = 14.dp) {
        when {
            ui.isLoadingEvidence && ui.evidence.isEmpty() -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Text(
                    "Loading evidence…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            ui.evidence.isEmpty() -> Text(
                "No evidence attached",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            else -> ui.evidence.forEachIndexed { index, item ->
                if (index > 0) {
                    HorizontalDivider(
                        Modifier.padding(vertical = 6.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
                val previewable = item.assetId != null
                Row(
                    Modifier
                        .fillMaxWidth()
                        .then(
                            if (previewable && ui.openingEvidenceId == null) {
                                Modifier.clickable { onOpen(item) }
                            } else {
                                Modifier
                            }
                        )
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.description ?: "Evidence",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item.reference?.let {
                                Text(
                                    it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            item.dateCreated?.let {
                                Text(
                                    formatDate(it),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    when {
                        ui.openingEvidenceId == item.id ->
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)

                        item.confirmed == true -> Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = "Confirmed",
                            tint = NobleEmerald,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        if (ui.isUploadingEvidence) {
            Row(
                Modifier.padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Text(
                    "Uploading evidence…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            TextButton(onClick = onAttach, modifier = Modifier.padding(top = 4.dp)) {
                Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("  Attach Evidence")
            }
        }

        ui.evidenceError?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = NobleWarn)
        }
    }
}

@Composable
private fun AttachEvidenceDialog(
    onScan: () -> Unit,
    onPhoto: () -> Unit,
    onFile: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Attach Evidence") },
        text = {
            Column {
                TextButton(onClick = onScan, modifier = Modifier.fillMaxWidth()) {
                    Text("Scan Document", Modifier.weight(1f))
                }
                TextButton(onClick = onPhoto, modifier = Modifier.fillMaxWidth()) {
                    Text("Choose Photo", Modifier.weight(1f))
                }
                TextButton(onClick = onFile, modifier = Modifier.fillMaxWidth()) {
                    Text("Choose File", Modifier.weight(1f))
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun CloneJournalDialog(
    journalId: Int,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onClone: (String) -> Unit,
) {
    var description by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Clone Journal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Clone journal $journalId as a template",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                com.nobleledger.mobile.ui.common.FormField(
                    label = "Template Description",
                    value = description,
                    onValueChange = { description = it },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onClone(description) },
                enabled = !isSubmitting && description.isNotBlank(),
            ) { Text("Clone as Template") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun AmountRow(
    label: String,
    amount: Double,
    color: Color = Color.Unspecified,
    bold: Boolean = false,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        MoneyText(
            amount,
            color = color,
            fontWeight = if (bold) FontWeight.SemiBold else null,
        )
    }
}

@Composable
fun JournalDetailRow(detail: JournalDetail) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                detail.description ?: "Line ${detail.journalSubid ?: 0}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                detail.account?.let {
                    Text(
                        "Acct: $it",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                detail.child?.takeIf { it > 0 }?.let {
                    Text(
                        ".$it",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                detail.childDesc?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            detail.fund?.takeIf { it.isNotEmpty() }?.let {
                Text(
                    "Fund: $it",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            detail.debit?.takeIf { it > 0 }?.let {
                Text(
                    "Dr: ${currencyFormat(it)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                )
            }
            detail.credit?.takeIf { it > 0 }?.let {
                Text(
                    "Cr: ${currencyFormat(it)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = NobleEmerald,
                )
            }
        }
    }
}

@Composable
private fun ActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    tint: Color = Color.Unspecified,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (tint == Color.Unspecified) MaterialTheme.colorScheme.primary else tint,
            modifier = Modifier.size(18.dp),
        )
        Text(
            "  $label",
            color = if (tint == Color.Unspecified) MaterialTheme.colorScheme.primary else tint,
            modifier = Modifier.weight(1f),
        )
    }
}
