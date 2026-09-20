package com.nobleledger.mobile.ui.payments

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nobleledger.mobile.data.model.APPayment
import com.nobleledger.mobile.ui.auth.BiometricGate
import com.nobleledger.mobile.ui.auth.findFragmentActivity
import com.nobleledger.mobile.ui.common.CenteredLoader
import com.nobleledger.mobile.ui.common.ConfirmDialog
import com.nobleledger.mobile.ui.common.DetailRow
import com.nobleledger.mobile.ui.common.ErrorView
import com.nobleledger.mobile.ui.common.MoneyText
import com.nobleledger.mobile.ui.common.NobleCard
import com.nobleledger.mobile.ui.common.SectionLabel
import com.nobleledger.mobile.ui.signoff.ApprovalStatusBadge
import com.nobleledger.mobile.ui.theme.NobleWarn
import com.nobleledger.mobile.util.currencyFormat
import com.nobleledger.mobile.util.formatDate
import kotlin.math.max
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentConfirmationScreen(
    onBack: () -> Unit,
    vm: PaymentConfirmationViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf<APPayment?>(null) }

    selected?.let { payment ->
        PaymentConfirmationDetailScreen(
            payment = payment,
            ui = ui,
            onBack = { selected = null },
            onLoad = { vm.loadDetail(payment) },
            onConfirm = { vm.confirm(payment) { selected = null } },
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Confirm Payments") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = ui.isLoading,
            onRefresh = vm::load,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
        ) {
            when {
                ui.isLoading && ui.payments.isEmpty() -> CenteredLoader("Loading payments…")

                ui.error != null && ui.payments.isEmpty() -> ErrorView(ui.error!!, onRetry = vm::load)

                ui.payments.isEmpty() -> Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        Icons.Filled.Verified,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(32.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Nothing awaiting confirmation",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Payments are raised on the web.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                else -> LazyColumn(Modifier.fillMaxSize()) {
                    items(ui.payments, key = { it.id }) { payment ->
                        PaymentAwaitingRow(
                            payment = payment,
                            modifier = Modifier.clickable { selected = payment },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentAwaitingRow(payment: APPayment, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                payment.displayParty,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                payment.reference?.takeIf { it.isNotEmpty() }?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                payment.method?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                payment.approvalState?.takeIf { it != "APPROVED" }?.let {
                    ApprovalStatusBadge(it)
                }
            }
            payment.receiptDate?.let {
                Text(
                    formatDate(it),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        MoneyText(
            payment.amount ?: 0.0,
            currency = payment.currency ?: "USD",
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaymentConfirmationDetailScreen(
    payment: APPayment,
    ui: PaymentConfirmationUiState,
    onBack: () -> Unit,
    onLoad: () -> Unit,
    onConfirm: () -> Unit,
) {
    val currency = payment.currency ?: "USD"
    var showConfirm by remember { mutableStateOf(false) }
    val activity = LocalContext.current.findFragmentActivity()
    val scope = rememberCoroutineScope()

    LaunchedEffect(payment.id) { onLoad() }
    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Payment ${payment.id}") },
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
            SectionLabel("Payment", Modifier.padding(top = 8.dp, start = 4.dp))
            NobleCard(padding = 14.dp) {
                DetailRow("Party", payment.displayParty)
                payment.reference?.let { DetailRow("Reference", it) }
                payment.receiptNo?.let { DetailRow("Receipt #", it) }
                payment.method?.let { DetailRow("Method", it) }
                payment.receiptDate?.let { DetailRow("Paid on", formatDate(it)) }
                (payment.depositAccountDesc ?: payment.depositAccount)?.let {
                    DetailRow("From", it)
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Amount",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    MoneyText(
                        payment.amount ?: 0.0,
                        currency = currency,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            if (ui.isLoadingDetail) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }
            } else {
                // The journal the web built, shown before it is committed.
                SectionLabel("Journal to post", Modifier.padding(top = 12.dp, start = 4.dp))
                NobleCard(padding = 14.dp) {
                    ui.lines.forEachIndexed { index, line ->
                        if (index > 0) {
                            HorizontalDivider(
                                Modifier.padding(vertical = 6.dp),
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                val side = if ((line.debit ?: 0.0) > 0) "DR" else "CR"
                                Text(
                                    "$side ${line.accountName ?: line.accountCode ?: "—"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    listOfNotNull(line.accountCode, line.fund).joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            MoneyText(
                                max(line.debit ?: 0.0, line.credit ?: 0.0),
                                currency = currency,
                            )
                        }
                    }

                    val footnote: Pair<String, Boolean>? = when {
                        ui.lines.isEmpty() -> "This payment has no GL lines, so it can't be " +
                            "posted. It needs finishing on the web." to true

                        !ui.isBalanced -> "Debits ${currencyFormat(ui.totalDebit, currency)} ≠ " +
                            "credits ${currencyFormat(ui.totalCredit, currency)}. The server " +
                            "will refuse it; it needs correcting on the web." to true

                        ui.period != null -> "Posts to period ${ui.period.periodId}/" +
                            "${ui.period.periodYear}, and closes any bill it settles in full." to false

                        else -> null
                    }
                    footnote?.let { (text, isWarning) ->
                        Text(
                            text,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isWarning) NobleWarn else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }

                if (ui.applies.isNotEmpty()) {
                    SectionLabel("Settles", Modifier.padding(top = 12.dp, start = 4.dp))
                    NobleCard(padding = 14.dp) {
                        ui.applies.forEachIndexed { index, apply ->
                            if (index > 0) {
                                HorizontalDivider(
                                    Modifier.padding(vertical = 6.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                )
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        apply.chargeDescription ?: apply.chargeNo ?: "Charge",
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                    )
                                    apply.billJournalId?.let {
                                        Text(
                                            "Bill J-$it",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                MoneyText(apply.applyAmount ?: 0.0, currency = currency)
                            }
                        }
                    }
                }
            }

            ui.detailError?.let { message ->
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

            if (!ui.readOnlyRole) {
                Button(
                    onClick = { showConfirm = true },
                    enabled = ui.canConfirm,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                ) {
                    if (ui.isSubmitting) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            Icons.Filled.CheckCircleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text("  Confirm payment")
                    }
                }
                Text(
                    "Confirming posts the journal above. An admin can reverse it afterwards.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            Spacer(Modifier.height(32.dp))
        }
    }

    if (showConfirm) {
        val amountLabel = currencyFormat(payment.amount ?: 0.0, currency)
        ConfirmDialog(
            title = "Post this payment of $amountLabel?",
            confirmLabel = "Confirm payment",
            onConfirm = {
                showConfirm = false
                scope.launch {
                    if (BiometricGate.confirm(activity, "Confirm a $amountLabel payment")) {
                        onConfirm()
                    }
                }
            },
            onDismiss = { showConfirm = false },
        )
    }
}
