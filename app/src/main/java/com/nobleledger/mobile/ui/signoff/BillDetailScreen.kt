package com.nobleledger.mobile.ui.signoff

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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nobleledger.mobile.data.model.AgingBill
import com.nobleledger.mobile.ui.auth.BiometricGate
import com.nobleledger.mobile.ui.auth.findFragmentActivity
import com.nobleledger.mobile.ui.common.ConfirmDialog
import com.nobleledger.mobile.ui.common.DetailRow
import com.nobleledger.mobile.ui.common.MoneyText
import com.nobleledger.mobile.ui.common.NobleCard
import com.nobleledger.mobile.ui.common.OpenPill
import com.nobleledger.mobile.ui.common.SectionLabel
import com.nobleledger.mobile.ui.theme.NobleEmerald
import com.nobleledger.mobile.ui.theme.NobleWarn
import com.nobleledger.mobile.util.formatDate
import com.nobleledger.mobile.util.formatTimestamp
import kotlinx.coroutines.launch

/**
 * The one bill detail screen, opened from Payment Sign-Off, Activity, Payables
 * and the dashboard. It carries approval — its original job — plus what has
 * been paid and what is scheduled, so those screens do not each grow their own.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillDetailScreen(
    bill: AgingBill,
    vendorName: String?,
    readOnlyRole: Boolean,
    onBack: () -> Unit,
    onUpdated: () -> Unit,
    vm: BillDetailViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val activity = LocalContext.current.findFragmentActivity()
    val scope = rememberCoroutineScope()
    var pendingTransition by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(bill.journalId) { vm.start(bill.journalId, bill.approvalStatus) }
    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Bill J-${bill.journalId}") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SectionLabel("Bill", Modifier.padding(top = 8.dp, start = 4.dp))
            NobleCard(padding = 14.dp) {
                DetailRow("Description", bill.description)
                DetailRow("Vendor", vendorName ?: bill.vendorId)
                DetailRow("Invoice #", bill.invoiceNumber)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Approval",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    ApprovalStatusBadge(ui.approvalStatus)
                }
                DetailRow("Bill Status", bill.status)
                DetailRow("Transaction Date", formatDate(bill.transactionDate))
                DetailRow("Due Date", formatDate(bill.dueDate))
            }

            SectionLabel("Amounts", Modifier.padding(top = 12.dp, start = 4.dp))
            NobleCard(padding = 14.dp) {
                AmountRow("Amount", bill.amountValue)
                AmountRow("Paid", bill.amountPaidValue, NobleEmerald)
                AmountRow(
                    "Remaining",
                    bill.remainderValue,
                    if (bill.remainderValue > 0) NobleWarn else NobleEmerald,
                )
            }

            if (bill.funds.isNotEmpty()) {
                SectionLabel("Funds", Modifier.padding(top = 12.dp, start = 4.dp))
                NobleCard(padding = 14.dp) {
                    bill.funds.forEach { fund ->
                        AmountRow(fund.fund, fund.amount ?: 0.0)
                    }
                }
            }

            if (ui.isLoadingPayments) {
                SectionLabel("Payments", Modifier.padding(top = 12.dp, start = 4.dp))
                NobleCard(padding = 14.dp) {
                    CircularProgressIndicator(
                        Modifier
                            .padding(8.dp)
                            .size(20.dp),
                        strokeWidth = 2.dp,
                    )
                }
            } else if (ui.payments.isNotEmpty()) {
                SectionLabel("Payments applied", Modifier.padding(top = 12.dp, start = 4.dp))
                NobleCard(padding = 14.dp) {
                    ui.payments.forEach { payment ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    formatDate(payment.paymentDate).ifEmpty { "—" },
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                val lines = payment.applyLines ?: 0
                                if (lines > 1) {
                                    Text(
                                        "$lines apply lines",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            MoneyText(payment.appliedAmount ?: 0.0, color = NobleEmerald)
                        }
                    }
                }
            }

            // Read-only here by design: schedules are created and cancelled on
            // the web.
            val liveSchedules = ui.schedules.filter { !it.isCancelled }
            if (liveSchedules.isNotEmpty()) {
                SectionLabel("Scheduled", Modifier.padding(top = 12.dp, start = 4.dp))
                NobleCard(padding = 14.dp) {
                    liveSchedules.forEach { schedule ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    formatDate(schedule.scheduledFor).ifEmpty { "—" },
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    schedule.method?.let {
                                        Text(
                                            it,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (schedule.isPosted) OpenPill("Posted")
                                }
                            }
                            MoneyText(schedule.amount ?: 0.0)
                        }
                    }
                }
            }

            SectionLabel("Approval history", Modifier.padding(top = 12.dp, start = 4.dp))
            NobleCard(padding = 14.dp) {
                val events = ui.history?.events.orEmpty()
                when {
                    ui.isLoadingHistory -> CircularProgressIndicator(
                        Modifier.padding(8.dp).size(20.dp),
                        strokeWidth = 2.dp,
                    )

                    events.isEmpty() -> Text(
                        "No approval activity yet",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    else -> events.forEachIndexed { index, event ->
                        if (index > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    event.actorDisplayName ?: event.actorEmail
                                        ?: event.actorUserId ?: "Unknown",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    formatTimestamp(event.occurredAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                event.priorState?.let {
                                    ApprovalStatusBadge(it)
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                event.newState?.let { ApprovalStatusBadge(it) }
                                event.rejectionReason?.let {
                                    Text(
                                        it,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NobleWarn,
                                    )
                                }
                            }
                            event.note?.takeIf { it.isNotEmpty() }?.let {
                                Text(
                                    it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            ui.error?.let { message ->
                NobleCard(padding = 14.dp) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Filled.WarningAmber,
                            contentDescription = null,
                            tint = NobleWarn,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(message, style = MaterialTheme.typography.bodyMedium, color = NobleWarn)
                    }
                }
            }

            if (!readOnlyRole) {
                SectionLabel("Sign-off", Modifier.padding(top = 12.dp, start = 4.dp))
                if (ui.approvalStatus == "APPROVED") {
                    NobleCard(padding = 14.dp) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Filled.Verified,
                                contentDescription = null,
                                tint = NobleEmerald,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                "Approved — no further action available",
                                style = MaterialTheme.typography.bodyMedium,
                                color = NobleEmerald,
                            )
                        }
                    }
                } else {
                    NobleCard(padding = 14.dp) {
                        availableTransitions(ui.approvalStatus).forEach { target ->
                            TransitionButton(
                                label = transitionLabel(target, ui.approvalStatus),
                                icon = transitionIcon(target),
                                isDestructive = target == "DENIED",
                                isBusy = ui.isSubmitting && ui.submittingTarget == target,
                                enabled = !ui.isSubmitting,
                                onClick = { pendingTransition = target },
                            )
                        }
                        Text(
                            "You cannot approve or deny a bill you created — another " +
                                "administrator must sign it off.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }

    pendingTransition?.let { target ->
        ConfirmDialog(
            title = "${transitionLabel(target, ui.approvalStatus)} bill J-${bill.journalId}?",
            confirmLabel = transitionLabel(target, ui.approvalStatus),
            isDestructive = target == "DENIED",
            onConfirm = {
                pendingTransition = null
                scope.launch {
                    // Local authentication in front of a ledger mutation. The
                    // server still enforces roles and separation of duties.
                    if (BiometricGate.confirm(
                            activity,
                            "Confirm sign-off for bill J-${bill.journalId}",
                        )
                    ) {
                        vm.applyTransition(target, onUpdated)
                    }
                }
            },
            onDismiss = { pendingTransition = null },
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

@Composable
private fun TransitionButton(
    label: String,
    icon: ImageVector,
    isDestructive: Boolean,
    isBusy: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        colors = if (isDestructive) {
            ButtonDefaults.buttonColors(containerColor = NobleWarn)
        } else {
            ButtonDefaults.buttonColors()
        },
    ) {
        if (isBusy) {
            CircularProgressIndicator(
                Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(Modifier.size(8.dp))
        } else {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
        }
        Text(label)
    }
}

/**
 * Allowed transitions mirror the server state machine. The server is still the
 * authority — role and self-sign-off checks happen there.
 */
private fun availableTransitions(current: String): List<String> = when (current) {
    "PENDING" -> listOf("REVIEW", "APPROVED", "DENIED")
    "REVIEW" -> listOf("APPROVED", "DENIED", "PENDING")
    "DENIED" -> listOf("PENDING")
    else -> emptyList()
}

private fun transitionLabel(target: String, current: String): String = when (target) {
    "REVIEW" -> if (current == "PENDING") "Move to Review" else "Return to Review"
    "APPROVED" -> "Approve"
    "DENIED" -> "Deny"
    "PENDING" -> if (current == "DENIED") "Resubmit" else "Return to Pending"
    else -> target
}

private fun transitionIcon(target: String): ImageVector = when (target) {
    "REVIEW" -> Icons.Filled.RemoveRedEye
    "APPROVED" -> Icons.Filled.Verified
    "DENIED" -> Icons.Filled.Cancel
    "PENDING" -> Icons.AutoMirrored.Filled.Undo
    else -> Icons.Filled.WarningAmber
}
