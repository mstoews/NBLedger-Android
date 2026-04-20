package com.nobleledger.mobile.ui.journals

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.nobleledger.mobile.data.model.GlEvidence
import com.nobleledger.mobile.data.model.JournalDetail
import com.nobleledger.mobile.data.model.JournalEntry
import com.nobleledger.mobile.util.currencyFormat
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalDetailScreen(
    journalId: Int,
    onBack: () -> Unit,
    vm: JournalDetailViewModel = hiltViewModel(),
) {
    val state by vm.ui.collectAsState()

    LaunchedEffect(journalId) { vm.load(journalId) }
    LaunchedEffect(state.deleted) { if (state.deleted) onBack() }

    var showBook by remember { mutableStateOf(false) }
    var showClose by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showClone by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        DetailHeaderBar(title = "Journal $journalId", onBack = onBack)

        when {
            state.isLoading && state.entry == null -> CenteredLoader("Loading journal…")
            state.entry != null -> JournalContent(
                entry = state.entry!!,
                evidence = state.evidence,
                actionMessage = state.actionMessage,
                isActionSuccess = state.isActionSuccess,
                onBook = { showBook = true },
                onClose = { showClose = true },
                onClone = { showClone = true },
                onDelete = { showDelete = true },
            )
            state.error != null -> ErrorView(state.error!!) { vm.load(journalId) }
        }
    }

    if (showBook) ConfirmDialog(
        title = "Book this journal entry?",
        message = "This will post the journal to the general ledger.",
        confirmLabel = "Book",
        onConfirm = { showBook = false; vm.book() },
        onDismiss = { showBook = false },
    )
    if (showClose) ConfirmDialog(
        title = "Close this journal entry?",
        confirmLabel = "Close",
        onConfirm = { showClose = false; vm.close() },
        onDismiss = { showClose = false },
    )
    if (showDelete) ConfirmDialog(
        title = "Delete this journal entry?",
        confirmLabel = "Delete",
        isDestructive = true,
        onConfirm = { showDelete = false; vm.delete() },
        onDismiss = { showDelete = false },
    )
    if (showClone) {
        CloneJournalSheet(
            journalId = state.entry?.journalId ?: journalId,
            onDismiss = { showClone = false },
            onCloned = {
                showClone = false
                vm.load(journalId)
            },
        )
    }
}

@Composable
private fun DetailHeaderBar(title: String, onBack: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Text(title, style = MaterialTheme.typography.titleMedium)
    }
    HorizontalDivider()
}

@Composable
private fun JournalContent(
    entry: JournalEntry,
    evidence: List<GlEvidence>,
    actionMessage: String?,
    isActionSuccess: Boolean,
    onBook: () -> Unit,
    onClose: () -> Unit,
    onClone: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        HeaderSection(entry)
        AmountsSection(entry)
        LinesSection(entry.details.orEmpty())
        if (evidence.isNotEmpty()) EvidenceSection(evidence)
        actionMessage?.let {
            Surface(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = (if (isActionSuccess) Color(0xFF2E7D32) else Color(0xFFC62828)).copy(alpha = 0.1f),
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    it,
                    modifier = Modifier.padding(12.dp),
                    color = if (isActionSuccess) Color(0xFF2E7D32) else Color(0xFFC62828),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        ActionsSection(
            canBook = entry.booked != true,
            canClose = entry.status?.uppercase() != "CLOSED",
            onBook = onBook,
            onClose = onClose,
            onClone = onClone,
            onDelete = onDelete,
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
private fun HeaderSection(entry: JournalEntry) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHeader("Header")
        SectionCard {
            LabeledRow("Journal #", (entry.journalId ?: 0).toString())
            LabeledRow("Description", entry.displayDescription)
            entry.type?.let { LabeledRow("Type", it) }
            entry.status?.let {
                LabeledRow("Status") {
                    StatusChip(it, journalStatusColor(it, entry.booked))
                }
            }
            if (entry.booked == true) {
                LabeledRow("Booked") {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color(0xFF1976D2))
                }
                entry.bookedDate?.let { LabeledRow("Booked Date", it) }
                entry.bookedUser?.let { LabeledRow("Booked By", it) }
            }
            entry.transactionDate?.let { LabeledRow("Transaction Date", it) }
            if (entry.period != null && entry.periodYear != null) {
                LabeledRow("Period", "${entry.period} / ${entry.periodYear}")
            }
            entry.partyId?.let { LabeledRow("Party", it) }
            entry.invoiceNo?.let { LabeledRow("Invoice #", it) }
            entry.dueDate?.let { LabeledRow("Due Date", it) }
            entry.templateName?.let { LabeledRow("Template", it) }
        }
    }
}

@Composable
private fun AmountsSection(entry: JournalEntry) {
    val details = entry.details.orEmpty()
    val totalDebit = details.mapNotNull { it.debit }.sum()
    val totalCredit = details.mapNotNull { it.credit }.sum()
    val diff = totalDebit - totalCredit

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHeader("Amounts")
        SectionCard {
            entry.amount?.let { LabeledRow("Total Amount", currencyFormat(it)) }
            if (details.isNotEmpty()) {
                LabeledRow("Total Debits", currencyFormat(totalDebit))
                LabeledRow("Total Credits") {
                    Text(
                        currencyFormat(totalCredit),
                        color = Color(0xFF2E7D32),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (abs(diff) > 0.005) {
                    LabeledRow("Difference") {
                        Text(
                            currencyFormat(diff),
                            color = Color(0xFFC62828),
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LinesSection(details: List<JournalDetail>) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHeader("Journal Lines")
        SectionCard {
            if (details.isEmpty()) {
                Text(
                    "No journal lines.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            } else {
                details.forEachIndexed { idx, detail ->
                    JournalDetailRow(detail)
                    if (idx != details.lastIndex) HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun JournalDetailRow(detail: JournalDetail) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                detail.description ?: "Line ${detail.journalSubid ?: 0}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                detail.account?.let {
                    Text(
                        "Acct: $it",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                    if ((detail.child ?: 0) > 0) {
                        Text(
                            ".${detail.child}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                }
                detail.childDesc?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        maxLines = 1,
                    )
                }
            }
            detail.fund?.takeIf { it.isNotEmpty() }?.let {
                Text(
                    "Fund: $it",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                )
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            detail.debit?.takeIf { it > 0 }?.let {
                Text(
                    "Dr: ${currencyFormat(it)}",
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            detail.credit?.takeIf { it > 0 }?.let {
                Text(
                    "Cr: ${currencyFormat(it)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF2E7D32),
                )
            }
        }
    }
}

@Composable
private fun EvidenceSection(evidence: List<GlEvidence>) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHeader("Evidence")
        SectionCard {
            evidence.forEachIndexed { idx, item ->
                EvidenceRow(item)
                if (idx != evidence.lastIndex) HorizontalDivider()
            }
        }
    }
}

@Composable
private fun EvidenceRow(evidence: GlEvidence) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(evidence.description ?: "Evidence", style = MaterialTheme.typography.bodyMedium)
            Row {
                evidence.reference?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                evidence.dateCreated?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                }
            }
        }
        if (evidence.confirmed == true) {
            Icon(
                Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = Color(0xFF2E7D32),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun ActionsSection(
    canBook: Boolean,
    canClose: Boolean,
    onBook: () -> Unit,
    onClose: () -> Unit,
    onClone: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHeader("Actions")
        SectionCard {
            if (canBook) ActionRow("Book Journal", Icons.Filled.Book, onClick = onBook)
            if (canClose) {
                if (canBook) HorizontalDivider()
                ActionRow("Close Journal", Icons.Filled.Lock, onClick = onClose)
            }
            if (canBook || canClose) HorizontalDivider()
            ActionRow("Clone as Template", Icons.Filled.ContentCopy, onClick = onClone)
            HorizontalDivider()
            ActionRow("Delete Journal", Icons.Filled.Delete, destructive = true, onClick = onDelete)
        }
    }
}

@Composable
private fun ActionRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    val color = if (destructive) Color(0xFFC62828) else MaterialTheme.colorScheme.primary
    Surface(onClick = onClick, color = Color.Transparent) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(12.dp))
            Text(label, color = color, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

// ─── small building blocks ──────────────────────────────────────────────────

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(10.dp),
    ) {
        Column(Modifier.padding(vertical = 4.dp)) { content() }
    }
}

@Composable
private fun LabeledRow(label: String, value: String) {
    LabeledRow(label) {
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun LabeledRow(label: String, trailing: @Composable () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            modifier = Modifier.weight(1f),
        )
        trailing()
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    message: String? = null,
    isDestructive: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = message?.let { { Text(it) } },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    confirmLabel,
                    color = if (isDestructive) Color(0xFFC62828) else MaterialTheme.colorScheme.primary,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun CenteredLoader(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(Modifier.height(12.dp))
            Text(text, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        }
    }
}

@Composable
private fun ErrorView(message: String, onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                Icons.Filled.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.size(40.dp),
            )
            Text(
                message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
            )
            OutlinedButton(onClick = onRetry) { Text("Retry") }
        }
    }
}
