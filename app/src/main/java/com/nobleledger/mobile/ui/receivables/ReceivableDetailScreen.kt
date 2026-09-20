package com.nobleledger.mobile.ui.receivables

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nobleledger.mobile.data.model.ArTransaction
import com.nobleledger.mobile.ui.auth.BiometricGate
import com.nobleledger.mobile.ui.auth.findFragmentActivity
import com.nobleledger.mobile.ui.common.ConfirmDialog
import com.nobleledger.mobile.ui.common.DateField
import com.nobleledger.mobile.ui.common.DetailRow
import com.nobleledger.mobile.ui.common.FormField
import com.nobleledger.mobile.ui.common.MoneyText
import com.nobleledger.mobile.ui.common.NobleCard
import com.nobleledger.mobile.ui.common.OpenPill
import com.nobleledger.mobile.ui.common.OverduePill
import com.nobleledger.mobile.ui.common.SectionLabel
import com.nobleledger.mobile.ui.common.StatusPill
import com.nobleledger.mobile.ui.common.SuccessPill
import com.nobleledger.mobile.ui.theme.NobleEmerald
import com.nobleledger.mobile.ui.theme.NobleWarn
import com.nobleledger.mobile.util.currencyFormat
import com.nobleledger.mobile.util.formatDate
import java.time.LocalDate
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceivableDetailScreen(
    transaction: ArTransaction,
    customerName: String?,
    onBack: () -> Unit,
    vm: ReceivablesViewModel,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var showPaymentSheet by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(transaction.id) { vm.loadDetails(transaction.id) }
    BackHandler(onBack = onBack)

    if (showPaymentSheet) {
        RecordPaymentScreen(
            transaction = transaction,
            ui = ui,
            onDismiss = {
                vm.clearFormError()
                showPaymentSheet = false
            },
            onSubmit = { amount, date ->
                vm.recordPayment(transaction, amount, date) {
                    showPaymentSheet = false
                    onBack()
                }
            },
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AR Detail") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        bottomBar = {
            if (transaction.remainingBalance > 0) {
                Button(
                    onClick = { showPaymentSheet = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    Text("Record payment received", fontWeight = FontWeight.SemiBold)
                }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(8.dp))

            Text(
                if (transaction.remainingBalance > 0) "AMOUNT DUE" else "AMOUNT",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            MoneyText(
                if (transaction.remainingBalance > 0) transaction.remainingBalance
                else (transaction.amount ?: 0.0),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                customerName ?: transaction.displayDescription,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            (transaction.receiptNo ?: transaction.reference)?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusPillFor(transaction)

            Spacer(Modifier.height(8.dp))

            SectionLabel("Transaction info", Modifier.align(Alignment.Start).padding(start = 4.dp))
            NobleCard(padding = 14.dp) {
                DetailRow("Description", transaction.displayDescription)
                transaction.customerId?.let { DetailRow("Customer", it) }
                transaction.status?.let { DetailRow("Status", it) }
                DetailRow("Transaction Date", formatDate(transaction.transactionDate))
                DetailRow("Due Date", formatDate(transaction.dueDate))
                transaction.receiptNo?.let { DetailRow("Receipt #", it) }
                transaction.reference?.let { DetailRow("Reference", it) }
            }

            SectionLabel("Amounts", Modifier.align(Alignment.Start).padding(top = 12.dp, start = 4.dp))
            NobleCard(padding = 14.dp) {
                transaction.amount?.let { AmountRow("Amount", it) }
                transaction.amountReceived?.let { AmountRow("Amount Received", it, NobleEmerald) }
                AmountRow(
                    "Remaining",
                    transaction.remainingBalance,
                    if (transaction.remainingBalance > 0) NobleWarn else NobleEmerald,
                )
                transaction.datePaid?.let { DetailRow("Date Paid", formatDate(it)) }
                transaction.adjustmentAmt?.takeIf { it != 0.0 }?.let { AmountRow("Adjustment", it) }
            }

            SectionLabel("Line items", Modifier.align(Alignment.Start).padding(top = 12.dp, start = 4.dp))
            NobleCard(padding = 14.dp) {
                when {
                    ui.isLoadingDetails -> CircularProgressIndicator(
                        Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                    )

                    ui.details.isEmpty() -> Text(
                        "No line items.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    else -> ui.details.forEachIndexed { index, detail ->
                        if (index > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp))
                        Row(Modifier.fillMaxWidth()) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    detail.description ?: "Line Item",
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
                                    detail.reference?.let {
                                        Text(
                                            it,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                detail.debit?.takeIf { it > 0 }?.let {
                                    Text(
                                        "Dr: ${currencyFormat(it)}",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                detail.credit?.takeIf { it > 0 }?.let {
                                    Text(
                                        "Cr: ${currencyFormat(it)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NobleEmerald,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            ui.formError?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = NobleWarn)
            }

            TextButton(
                onClick = { confirmDelete = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            ) {
                Icon(Icons.Filled.Delete, contentDescription = null, tint = NobleWarn)
                Text("  Delete Transaction", color = NobleWarn)
            }

            Spacer(Modifier.height(32.dp))
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete this transaction?",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = {
                confirmDelete = false
                vm.delete(transaction, onBack)
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun StatusPillFor(transaction: ArTransaction) {
    val status = transaction.status?.uppercase() ?: return
    val overdue = isPastDue(transaction.dueDate)
    when {
        (status == "OPEN" || status == "PARTIAL") && overdue -> OverduePill("Overdue")
        status == "OPEN" -> OpenPill("Open")
        status == "PARTIAL" -> OpenPill("Partial")
        status == "CLOSED" -> SuccessPill("Paid")
        else -> StatusPill(
            status.lowercase().replaceFirstChar(Char::uppercase),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            background = MaterialTheme.colorScheme.surfaceVariant,
        )
    }
}

@Composable
private fun AmountRow(
    label: String,
    amount: Double,
    color: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified,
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
        MoneyText(amount, color = color)
    }
}

/**
 * Records a receipt. The running total is computed from the amount this client
 * last read, so an OCC rejection here is kept apart from other errors: the
 * remedy is a re-read, not a retry.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordPaymentScreen(
    transaction: ArTransaction,
    ui: ReceivablesUiState,
    onDismiss: () -> Unit,
    onSubmit: (amount: Double, datePaid: LocalDate) -> Unit,
) {
    var amountText by remember { mutableStateOf("") }
    var datePaid by remember { mutableStateOf(LocalDate.now()) }
    val activity = LocalContext.current.findFragmentActivity()
    val scope = rememberCoroutineScope()
    BackHandler(onBack = onDismiss)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Record Payment") },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cancel")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Payment for",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(transaction.displayDescription, style = MaterialTheme.typography.titleMedium)

            NobleCard(padding = 14.dp) {
                AmountRow("Total Amount", transaction.amount ?: 0.0)
                AmountRow("Previously Received", transaction.amountReceived ?: 0.0, NobleEmerald)
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                AmountRow("Remaining", transaction.remainingBalance, NobleWarn)
            }

            FormField(
                label = "Payment Amount",
                value = amountText,
                onValueChange = { amountText = it },
                keyboardType = KeyboardType.Decimal,
            )
            DateField("Date Paid", datePaid, { datePaid = it })

            val amount = amountText.toDoubleOrNull()
            Button(
                onClick = {
                    val value = amount ?: return@Button
                    scope.launch {
                        if (BiometricGate.confirm(
                                activity,
                                "Record a received payment of ${currencyFormat(value)}",
                            )
                        ) {
                            onSubmit(value, datePaid)
                        }
                    }
                },
                enabled = !ui.isSubmitting && amount != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (ui.isSubmitting) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text("Record Payment")
                }
            }

            ui.formError?.let { message ->
                Text(message, style = MaterialTheme.typography.bodyMedium, color = NobleWarn)
                if (ui.isConflict) {
                    // Retrying would post a total derived from a balance that
                    // has moved — reload and let the user re-enter against the
                    // current figure.
                    TextButton(onClick = onDismiss) { Text("Discard & reload") }
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}
