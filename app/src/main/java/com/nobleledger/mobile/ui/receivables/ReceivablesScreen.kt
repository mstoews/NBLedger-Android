package com.nobleledger.mobile.ui.receivables

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nobleledger.mobile.data.model.ArTransaction
import com.nobleledger.mobile.ui.common.EmptyView
import com.nobleledger.mobile.ui.common.ErrorView
import com.nobleledger.mobile.ui.common.MoneyText
import com.nobleledger.mobile.ui.common.NobleCard
import com.nobleledger.mobile.ui.common.OverduePill
import com.nobleledger.mobile.ui.theme.NobleBlue
import com.nobleledger.mobile.ui.theme.NobleRadius
import com.nobleledger.mobile.ui.theme.NobleWarn
import com.nobleledger.mobile.util.formatDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceivablesScreen(
    onBack: () -> Unit,
    vm: ReceivablesViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf<ArTransaction?>(null) }
    var creating by remember { mutableStateOf(false) }
    var showCustomers by remember { mutableStateOf(false) }

    if (showCustomers) {
        CustomerMaintenanceScreen(onBack = { showCustomers = false })
        return
    }

    selected?.let { transaction ->
        ReceivableDetailScreen(
            transaction = transaction,
            customerName = ui.customerName(transaction),
            onBack = { selected = null },
            vm = vm,
        )
        return
    }

    if (creating) {
        CreateReceivableScreen(
            ui = ui,
            onDismiss = {
                vm.clearFormError()
                creating = false
            },
            onSubmit = { form -> vm.create(form) { creating = false } },
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Receivables") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showCustomers = true }) {
                        Icon(Icons.Filled.Groups, contentDescription = "Customers")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { creating = true }) {
                Icon(Icons.Filled.Add, contentDescription = "New receivable")
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            NobleCard(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                padding = 16.dp,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Outstanding",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        MoneyText(
                            ui.outstandingTotal,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    if (ui.overdueTransactions.isNotEmpty()) {
                        OverduePill(
                            if (ui.overdueTransactions.size == 1) "1 overdue"
                            else "${ui.overdueTransactions.size} overdue"
                        )
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                ARFilterTab.entries.forEachIndexed { index, tab ->
                    SegmentedButton(
                        selected = ui.filter == tab,
                        onClick = { vm.setFilter(tab) },
                        shape = SegmentedButtonDefaults.itemShape(index, ARFilterTab.entries.size),
                    ) {
                        Text(tab.label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            PullToRefreshBox(
                isRefreshing = ui.isLoading,
                onRefresh = vm::refresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    ui.error != null && ui.transactions.isEmpty() ->
                        ErrorView(ui.error!!, onRetry = vm::refresh)

                    ui.filtered.isEmpty() && !ui.isLoading -> EmptyView(
                        Icons.Filled.RequestQuote,
                        if (ui.filter == ARFilterTab.All) "No receivables."
                        else "No ${ui.filter.label.lowercase()} receivables.",
                    )

                    else -> LazyColumn(Modifier.fillMaxSize()) {
                        items(ui.filtered, key = { it.id }) { transaction ->
                            ARTransactionRow(
                                transaction = transaction,
                                customerName = ui.customerName(transaction),
                                modifier = Modifier.clickable { selected = transaction },
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        item {
                            Text(
                                "Showing ${ui.filtered.size} of ${ui.transactions.size} invoices",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                            )
                            Spacer(Modifier.padding(bottom = 60.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ARTransactionRow(
    transaction: ArTransaction,
    customerName: String?,
    modifier: Modifier = Modifier,
) {
    val title = customerName ?: transaction.displayDescription
    val isSettled = transaction.status?.uppercase() == "CLOSED"
    val overdue = !isSettled && isPastDue(transaction.dueDate)
    val initials = title.split(" ").take(2)
        .mapNotNull { it.firstOrNull()?.uppercase() }
        .joinToString("")
        .ifEmpty { "?" }

    val reference = transaction.receiptNo ?: transaction.reference
    val subtitle = when {
        // Overdue leads so it survives truncation after long references.
        overdue -> listOfNotNull(
            pastDueDays(transaction.dueDate)?.let { "Overdue $it day${if (it == 1) "" else "s"}" },
            reference,
        ).joinToString(" · ")

        else -> {
            val whenLabel = when {
                transaction.dueDate != null && !isSettled -> "Due ${formatDate(transaction.dueDate)}"
                transaction.datePaid != null -> "Paid ${formatDate(transaction.datePaid)}"
                else -> formatDate(transaction.transactionDate)
            }
            listOfNotNull(reference, whenLabel.ifEmpty { null }).joinToString(" · ")
        }
    }

    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(NobleRadius.avatar),
            color = NobleBlue.copy(alpha = 0.12f),
            modifier = Modifier.size(38.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    initials,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = NobleBlue,
                )
            }
        }

        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (overdue) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (overdue) NobleWarn else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        transaction.amount?.let {
            MoneyText(it, fontWeight = FontWeight.SemiBold)
        }
    }
}
