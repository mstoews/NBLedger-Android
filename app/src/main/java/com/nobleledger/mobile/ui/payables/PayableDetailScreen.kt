package com.nobleledger.mobile.ui.payables

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.nobleledger.mobile.data.model.Payment
import com.nobleledger.mobile.data.model.PaymentDetail
import com.nobleledger.mobile.data.model.PaymentEvent
import com.nobleledger.mobile.data.model.PaymentTxnDetail
import com.nobleledger.mobile.ui.common.ConfirmDialog
import com.nobleledger.mobile.ui.common.DetailHeaderBar
import com.nobleledger.mobile.ui.common.LabeledRow
import com.nobleledger.mobile.ui.common.SectionCard
import com.nobleledger.mobile.ui.common.SectionHeader
import com.nobleledger.mobile.ui.common.StatusChip
import com.nobleledger.mobile.util.currencyFormat
import java.time.LocalDate

@Composable
fun PayableDetailScreen(
    payment: Payment,
    onBack: () -> Unit,
    vm: PayableDetailViewModel = hiltViewModel(),
) {
    val state by vm.ui.collectAsState()
    LaunchedEffect(payment.transactionId) { vm.load(payment) }
    LaunchedEffect(state.deleted) { if (state.deleted) onBack() }

    var showRecord by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    val current = state.payment ?: payment

    Column(Modifier.fillMaxSize()) {
        DetailHeaderBar(title = "Payment", onBack = onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PaymentInfoSection(current)
            AmountsSection(current)
            LineItemsSection(state.details, state.isLoadingDetails)
            if (state.txnDetails.isNotEmpty()) TxnDetailsSection(state.txnDetails)
            if (state.events.isNotEmpty()) EventsSection(state.events)
            state.error?.let {
                Text(
                    it,
                    color = Color(0xFFC62828),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            ActionsSection(
                canRecord = current.remainingBalance > 0,
                onRecord = { showRecord = true },
                onDelete = { showDelete = true },
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showRecord) {
        RecordPaymentSheet(
            payment = current,
            onDismiss = { showRecord = false },
            onRecorded = {
                showRecord = false
                onBack()
            },
        )
    }

    if (showDelete) {
        ConfirmDialog(
            title = "Delete this payment?",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = { showDelete = false; vm.delete() },
            onDismiss = { showDelete = false },
        )
    }
}

@Composable
private fun PaymentInfoSection(payment: Payment) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHeader("Payment Info")
        SectionCard {
            LabeledRow("Description", payment.displayDescription)
            payment.vendorId?.let { LabeledRow("Vendor", it) }
            payment.invoiceId?.let { LabeledRow("Invoice #", it) }
            payment.status?.let {
                LabeledRow("Status") { StatusChip(it, paymentStatusColor(it)) }
            }
            payment.transactionDate?.let { LabeledRow("Transaction Date", it) }
            payment.dueDate?.let { LabeledRow("Due Date", it) }
            payment.orderNo?.let { LabeledRow("Order #", it) }
            payment.reference?.let { LabeledRow("Reference", it) }
            payment.paymentReference?.let { LabeledRow("Payment Ref", it) }
        }
    }
}

@Composable
private fun AmountsSection(payment: Payment) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHeader("Amounts")
        SectionCard {
            payment.amount?.let { LabeledRow("Amount", currencyFormat(it)) }
            payment.amountPaid?.let {
                LabeledRow("Amount Paid") {
                    Text(
                        currencyFormat(it),
                        color = Color(0xFF2E7D32),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            LabeledRow("Remaining") {
                val rem = payment.remainingBalance
                Text(
                    currencyFormat(rem),
                    color = if (rem > 0) Color(0xFFC62828) else Color(0xFF2E7D32),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            payment.datePaid?.let { LabeledRow("Date Paid", it) }
            payment.gstAmount?.takeIf { it != 0.0 }?.let { LabeledRow("GST", currencyFormat(it)) }
            payment.pstAmount?.takeIf { it != 0.0 }?.let { LabeledRow("PST", currencyFormat(it)) }
            payment.adjustmentAmt?.takeIf { it != 0.0 }?.let { LabeledRow("Adjustment", currencyFormat(it)) }
            payment.rebateAmt?.takeIf { it != 0.0 }?.let { LabeledRow("Rebate", currencyFormat(it)) }
        }
    }
}

@Composable
private fun LineItemsSection(details: List<PaymentDetail>, isLoading: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHeader("Line Items")
        SectionCard {
            when {
                isLoading -> Text(
                    "Loading details…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
                details.isEmpty() -> Text(
                    "No line items.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                else -> details.forEachIndexed { idx, d ->
                    DrCrRow(
                        title = d.description ?: "Line Item",
                        accountLabel = d.account?.let { "Acct: $it" },
                        reference = d.reference,
                        debit = d.debit,
                        credit = d.credit,
                    )
                    if (idx != details.lastIndex) HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun TxnDetailsSection(details: List<PaymentTxnDetail>) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHeader("Transaction Details")
        SectionCard {
            details.forEachIndexed { idx, d ->
                DrCrRow(
                    title = d.description ?: "Txn Detail",
                    accountLabel = d.account?.let { "Acct: $it" },
                    reference = d.fund,
                    debit = d.debit,
                    credit = d.credit,
                )
                if (idx != details.lastIndex) HorizontalDivider()
            }
        }
    }
}

@Composable
private fun EventsSection(events: List<PaymentEvent>) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHeader("Events")
        SectionCard {
            events.forEachIndexed { idx, event ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            event.transactionType ?: "Event",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        event.createDate?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            )
                        }
                    }
                    event.createUser?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        )
                    }
                }
                if (idx != events.lastIndex) HorizontalDivider()
            }
        }
    }
}

@Composable
internal fun DrCrRow(
    title: String,
    accountLabel: String?,
    reference: String?,
    debit: Double?,
    credit: Double?,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Row {
                accountLabel?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                reference?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                }
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            debit?.takeIf { it > 0 }?.let {
                Text("Dr: ${currencyFormat(it)}", style = MaterialTheme.typography.labelSmall)
            }
            credit?.takeIf { it > 0 }?.let {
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
private fun ActionsSection(
    canRecord: Boolean,
    onRecord: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHeader("Actions")
        SectionCard {
            if (canRecord) {
                ActionRow("Record Payment", Icons.Filled.AttachMoney, onClick = onRecord)
                HorizontalDivider()
            }
            ActionRow("Delete Payment", Icons.Filled.Delete, destructive = true, onClick = onDelete)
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
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(12.dp))
            Text(label, color = color, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

// ═══ Record Payment Sheet ═══════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordPaymentSheet(
    payment: Payment,
    onDismiss: () -> Unit,
    onRecorded: () -> Unit,
    vm: RecordPaymentViewModel = hiltViewModel(),
) {
    val state by vm.ui.collectAsState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    LaunchedEffect(state.submitted) { if (state.submitted) onRecorded() }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Record Payment") },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel")
                        }
                    },
                )
            },
        ) { padding ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column {
                    Text(
                        "Payment for",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                    Text(
                        payment.displayDescription,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    payment.vendorId?.let {
                        Text(
                            "Vendor: $it",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SummaryLine("Total Amount", payment.amount ?: 0.0)
                        SummaryLine(
                            "Previously Paid",
                            payment.amountPaid ?: 0.0,
                            color = Color(0xFF2E7D32),
                        )
                        HorizontalDivider()
                        Row {
                            Text(
                                "Remaining",
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                currencyFormat(payment.remainingBalance),
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFC62828),
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = state.amount,
                    onValueChange = vm::setAmount,
                    label = { Text("Payment Amount") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.datePaid.toString(),
                    onValueChange = { s ->
                        runCatching { LocalDate.parse(s) }.onSuccess { vm.setDatePaid(it) }
                    },
                    label = { Text("Date Paid") },
                    placeholder = { Text("yyyy-MM-dd") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Button(
                    onClick = { vm.submit(payment) },
                    enabled = !state.isSubmitting && state.amount.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    if (state.isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Text("Record Payment")
                    }
                }

                state.error?.let {
                    Text(
                        it,
                        color = Color(0xFFC62828),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun SummaryLine(label: String, value: Double, color: Color? = null) {
    Row {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            modifier = Modifier.weight(1f),
        )
        Text(
            currencyFormat(value),
            style = MaterialTheme.typography.bodyMedium,
            color = color ?: MaterialTheme.colorScheme.onSurface,
        )
    }
}
