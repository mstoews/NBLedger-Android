package com.nobleledger.mobile.ui.journals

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LibraryAddCheck
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nobleledger.mobile.data.model.BulkJournalResponse
import com.nobleledger.mobile.data.model.JournalHeader
import com.nobleledger.mobile.ui.auth.BiometricGate
import com.nobleledger.mobile.ui.auth.findFragmentActivity
import com.nobleledger.mobile.ui.common.ErrorView
import com.nobleledger.mobile.ui.common.MoneyText
import com.nobleledger.mobile.ui.common.NobleCard
import com.nobleledger.mobile.ui.common.OverduePill
import com.nobleledger.mobile.ui.common.SuccessPill
import com.nobleledger.mobile.ui.theme.NobleEmerald
import com.nobleledger.mobile.ui.theme.NobleEmeraldSoft
import com.nobleledger.mobile.ui.theme.NobleWarn
import com.nobleledger.mobile.ui.theme.NobleWarnSoft
import com.nobleledger.mobile.util.formatDate
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalBookingScreen(
    onBack: () -> Unit,
    banner: String?,
    onBannerShown: () -> Unit,
    vm: JournalBookingViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val activity = LocalContext.current.findFragmentActivity()
    val scope = rememberCoroutineScope()
    var confirmBook by remember { mutableStateOf(false) }
    var selectedJournalId by remember { mutableStateOf<Int?>(null) }

    selectedJournalId?.let { journalId ->
        JournalDetailScreen(
            journalId = journalId,
            onBack = { selectedJournalId = null },
            onUpdate = vm::refresh,
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Journal Booking") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        bottomBar = {
            if (ui.openJournals.isNotEmpty()) {
                Column(
                    Modifier
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Button(
                        onClick = { confirmBook = true },
                        enabled = ui.canBook,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = NobleEmerald),
                    ) {
                        if (ui.isSubmitting) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Text(
                                "Book ${entryCount(ui.balancedJournals.size)}",
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    if (ui.unbalancedCount > 0) {
                        Text(
                            "${entryCount(ui.unbalancedCount)} skipped",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            banner?.let { text ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = NobleEmerald.copy(alpha = 0.15f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Row(
                        Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = NobleEmerald,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onBannerShown, modifier = Modifier.size(24.dp)) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Dismiss",
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            PullToRefreshBox(
                isRefreshing = ui.isLoading,
                onRefresh = vm::refresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    ui.error != null && ui.journals.isEmpty() ->
                        ErrorView(ui.error!!, onRetry = vm::refresh)

                    ui.openJournals.isEmpty() && !ui.isLoading -> Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            Icons.Filled.LibraryAddCheck,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("No open journals", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "All journal entries have been booked.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    else -> LazyColumn(Modifier.fillMaxSize()) {
                        item {
                            NobleCard(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                padding = 16.dp,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "Open entries",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        MoneyText(
                                            ui.openTotal,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    if (ui.unbalancedCount > 0) {
                                        OverduePill("${ui.unbalancedCount} unbalanced")
                                    } else {
                                        SuccessPill("All balanced")
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                "${entryCount(ui.openJournals.size)} to review",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                            )
                        }

                        items(ui.openJournals, key = { it.journalId }) { journal ->
                            BookingJournalRow(
                                journal = journal,
                                balanced = ui.isBalanced(journal),
                                modifier = Modifier.clickable { selectedJournalId = journal.journalId },
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }

                        item {
                            Text(
                                ui.currentPeriod?.let {
                                    "Booking posts into period ${it.periodId}/${it.periodYear} and " +
                                        "updates account balances. You cannot book journals you created."
                                } ?: "You cannot book journals you created.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmBook) {
        val count = ui.balancedJournals.size
        val period = ui.currentPeriod
        AlertDialog(
            onDismissRequest = { confirmBook = false },
            title = {
                Text(
                    if (period != null) {
                        "Book $count balanced journal${if (count == 1) "" else "s"} into " +
                            "period ${period.periodId}/${period.periodYear}?"
                    } else {
                        "Book $count balanced journal${if (count == 1) "" else "s"}?"
                    }
                )
            },
            text = {
                Text(
                    "Booking sets the booked flag and regenerates the affected account " +
                        "balances. Booked journals cannot be edited or deleted."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmBook = false
                    scope.launch {
                        if (BiometricGate.confirm(activity, "Book ${entryCount(count)}")) {
                            vm.bookBalanced()
                        }
                    }
                }) {
                    Text("Book $count Journal${if (count == 1) "" else "s"}")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmBook = false }) { Text("Cancel") }
            },
        )
    }

    ui.bulkResult?.let { result ->
        BulkResultDialog(result = result, onDismiss = vm::dismissBulkResult)
    }
}

private fun entryCount(count: Int): String =
    if (count == 1) "1 entry" else "$count entries"

@Composable
private fun BookingJournalRow(
    journal: JournalHeader,
    balanced: Boolean,
    modifier: Modifier = Modifier,
) {
    val subtitle = if (!balanced) {
        "J-${journal.journalId} · Debits ≠ credits"
    } else {
        listOfNotNull(
            "J-${journal.journalId}",
            journal.type,
            journal.transactionDate?.let { formatDate(it) },
        ).joinToString(" · ")
    }

    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (balanced) NobleEmeraldSoft else NobleWarnSoft,
            modifier = Modifier.size(34.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    if (balanced) Icons.Filled.Check else Icons.Filled.PriorityHigh,
                    contentDescription = if (balanced) "Balanced" else "Unbalanced",
                    tint = if (balanced) NobleEmerald else NobleWarn,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        Column(Modifier.weight(1f)) {
            Text(
                journal.description,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (balanced) FontWeight.Normal else FontWeight.SemiBold,
                color = if (balanced) MaterialTheme.colorScheme.onSurfaceVariant else NobleWarn,
                maxLines = 1,
            )
        }

        Spacer(Modifier.width(8.dp))

        journal.amount?.let { MoneyText(it, fontWeight = FontWeight.SemiBold) }
    }
}

@Composable
private fun BulkResultDialog(result: BulkJournalResponse, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (result.operation == "bulk_book") "Booking Results" else "Closing Results")
        },
        text = {
            Column(
                Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        "${result.succeeded} succeeded",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = NobleEmerald,
                    )
                    if (result.failed > 0) {
                        Text(
                            "${result.failed} failed",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = NobleWarn,
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                result.results.forEach { row ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            if (row.ok) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
                            contentDescription = null,
                            tint = if (row.ok) NobleEmerald else NobleWarn,
                            modifier = Modifier.size(16.dp),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                "J-${row.journalId}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            if (!row.ok) {
                                row.error?.let {
                                    Text(
                                        it,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NobleWarn,
                                    )
                                }
                            }
                        }
                        row.status?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}
