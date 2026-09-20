package com.nobleledger.mobile.ui.activity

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
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nobleledger.mobile.data.model.AgingBill
import com.nobleledger.mobile.data.model.ArTransaction
import com.nobleledger.mobile.ui.common.EmptyView
import com.nobleledger.mobile.ui.common.ErrorView
import com.nobleledger.mobile.ui.receivables.ReceivableDetailScreen
import com.nobleledger.mobile.ui.receivables.ReceivablesViewModel
import com.nobleledger.mobile.ui.signoff.BillDetailScreen
import com.nobleledger.mobile.ui.signoff.SignOffBillRow
import com.nobleledger.mobile.ui.theme.NobleEmerald
import com.nobleledger.mobile.ui.theme.NobleWarn
import com.nobleledger.mobile.util.formatDate
import com.nobleledger.mobile.util.signedCurrency

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityScreen(
    vm: ActivityViewModel = hiltViewModel(),
    receivablesVm: ReceivablesViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var selectedBill by remember { mutableStateOf<AgingBill?>(null) }
    var selectedReceipt by remember { mutableStateOf<ArTransaction?>(null) }

    selectedBill?.let { bill ->
        BillDetailScreen(
            bill = bill,
            vendorName = ui.vendorNames[bill.vendorId],
            readOnlyRole = ui.readOnlyRole,
            onBack = { selectedBill = null },
            onUpdated = vm::refresh,
        )
        return
    }

    selectedReceipt?.let { transaction ->
        ReceivableDetailScreen(
            transaction = transaction,
            customerName = transaction.customerId?.let { ui.customerNames[it] },
            onBack = {
                selectedReceipt = null
                vm.refresh()
            },
            vm = receivablesVm,
        )
        return
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Activity") }) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            SingleChoiceSegmentedButtonRow(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                SegmentedButton(
                    selected = ui.segment == ActivitySegment.All,
                    onClick = { vm.setSegment(ActivitySegment.All) },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                ) { Text("All") }
                SegmentedButton(
                    selected = ui.segment == ActivitySegment.SignOff,
                    onClick = { vm.setSegment(ActivitySegment.SignOff) },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                ) { Text("Needs sign-off · ${ui.signOffBills.size}") }
            }

            PullToRefreshBox(
                isRefreshing = ui.isLoading,
                onRefresh = vm::refresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    ui.error != null -> ErrorView(ui.error!!, onRetry = vm::refresh)

                    ui.segment == ActivitySegment.SignOff -> if (ui.signOffBills.isEmpty()) {
                        EmptyView(Icons.Filled.Verified, "Nothing awaiting sign-off.")
                    } else {
                        LazyColumn(Modifier.fillMaxSize()) {
                            items(ui.signOffBills, key = { it.journalId }) { bill ->
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedBill = bill }
                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                ) {
                                    SignOffBillRow(bill, ui.vendorNames[bill.vendorId])
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }

                    ui.feed.isEmpty() && !ui.isLoading ->
                        EmptyView(Icons.AutoMirrored.Filled.ShowChart, "No transactions yet.")

                    else -> LazyColumn(Modifier.fillMaxSize()) {
                        items(ui.feed, key = { it.id }) { item ->
                            ActivityRow(
                                item = item,
                                partyName = ui.partyName(item),
                                modifier = Modifier.clickable {
                                    when (item) {
                                        is ActivityItem.Bill -> selectedBill = item.bill
                                        is ActivityItem.Receipt -> selectedReceipt = item.transaction
                                    }
                                },
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityRow(
    item: ActivityItem,
    partyName: String?,
    modifier: Modifier = Modifier,
) {
    val title = when (item) {
        is ActivityItem.Bill -> partyName ?: item.bill.description
        is ActivityItem.Receipt -> partyName ?: item.transaction.displayDescription
    }
    val subtitle = when (item) {
        is ActivityItem.Bill -> listOf(item.bill.invoiceNumber, formatDate(item.bill.transactionDate))
            .filter { it.isNotEmpty() }
            .joinToString(" · ")

        is ActivityItem.Receipt -> listOfNotNull(
            item.transaction.receiptNo ?: item.transaction.reference,
            formatDate(item.transaction.transactionDate).ifEmpty { null },
        ).joinToString(" · ")
    }
    val amount = when (item) {
        is ActivityItem.Bill -> item.bill.amountValue
        is ActivityItem.Receipt -> item.transaction.amount ?: 0.0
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
            color = if (item.isMoneyIn) NobleEmerald else NobleWarn,
            modifier = Modifier.size(38.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    if (item.isMoneyIn) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
                    contentDescription = if (item.isMoneyIn) "Money in" else "Money out",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        Text(
            signedCurrency(amount, item.isMoneyIn),
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = if (item.isMoneyIn) NobleEmerald else Color.Unspecified,
        )
    }
}
