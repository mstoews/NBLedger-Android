package com.nobleledger.mobile.ui.payables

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import com.nobleledger.mobile.ui.common.EmptyView
import com.nobleledger.mobile.ui.common.ErrorView
import com.nobleledger.mobile.ui.common.MoneyText
import com.nobleledger.mobile.ui.common.NobleCard
import com.nobleledger.mobile.ui.common.OpenPill
import com.nobleledger.mobile.ui.signoff.ApprovalStatusBadge
import com.nobleledger.mobile.ui.signoff.BillDetailScreen
import com.nobleledger.mobile.ui.theme.NobleWarn
import com.nobleledger.mobile.util.formatDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PayablesScreen(
    onBack: () -> Unit,
    vm: PayablesViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var selectedBill by remember { mutableStateOf<AgingBill?>(null) }
    var showVendors by remember { mutableStateOf(false) }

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

    if (showVendors) {
        VendorMaintenanceScreen(onBack = { showVendors = false })
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Payables") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showVendors = true }) {
                        Icon(Icons.Filled.Groups, contentDescription = "Vendors")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SummaryTile("Outstanding", ui.outstanding, Modifier.weight(1f))
                SummaryTile(
                    "Overdue",
                    ui.overdue,
                    Modifier.weight(1f),
                    tint = if (ui.overdue > 0) NobleWarn else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SingleChoiceSegmentedButtonRow(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                APFilterTab.entries.forEachIndexed { index, tab ->
                    SegmentedButton(
                        selected = ui.filter == tab,
                        onClick = { vm.setFilter(tab) },
                        shape = SegmentedButtonDefaults.itemShape(index, APFilterTab.entries.size),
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
                    ui.error != null && ui.bills.isEmpty() ->
                        ErrorView(ui.error!!, onRetry = vm::refresh)

                    ui.sorted.isEmpty() && !ui.isLoading ->
                        EmptyView(Icons.Filled.Inbox, ui.emptyMessage)

                    else -> LazyColumn(Modifier.fillMaxSize()) {
                        items(ui.sorted, key = { it.journalId }) { bill ->
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedBill = bill }
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                APBillRow(bill, ui.vendorNames[bill.vendorId])
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryTile(
    label: String,
    value: Double,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
) {
    NobleCard(modifier = modifier, padding = 12.dp) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        MoneyText(
            value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = tint,
        )
    }
}

/** One bill row, keyed to urgency: what is still owed, and how late it is. */
@Composable
fun APBillRow(bill: AgingBill, vendorName: String?, modifier: Modifier = Modifier) {
    val days = overdueDays(bill.dueDate)

    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                vendorName ?: bill.vendorId,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            Text(
                bill.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (bill.invoiceNumber.isNotEmpty()) {
                    Text(
                        bill.invoiceNumber,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                when {
                    days != null -> OpenPill("${days}d overdue")
                    bill.dueDate.isNotEmpty() -> Text(
                        "due ${formatDate(bill.dueDate)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // Not yet posted, so not yet a liability.
                if (bill.isDraft) OpenPill("Draft")
                if (bill.awaitsSignOff) ApprovalStatusBadge(bill.approvalStatus)
            }
        }

        Spacer(Modifier.width(8.dp))

        Column(horizontalAlignment = Alignment.End) {
            MoneyText(
                bill.remainderValue,
                fontWeight = FontWeight.SemiBold,
                color = if (days != null) NobleWarn else Color.Unspecified,
            )
            if (bill.amountPaidValue > 0) {
                Text(
                    "of ${com.nobleledger.mobile.util.currencyFormat(bill.amountValue)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
