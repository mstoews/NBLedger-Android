package com.nobleledger.mobile.ui.receivables

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.nobleledger.mobile.data.model.ArTransaction
import com.nobleledger.mobile.ui.common.CenteredLoader
import com.nobleledger.mobile.ui.common.EmptyView
import com.nobleledger.mobile.ui.common.ErrorView
import com.nobleledger.mobile.ui.common.StatusChip
import com.nobleledger.mobile.util.currencyFormat

@Composable
fun ReceivablesScreen(vm: ReceivablesListViewModel = hiltViewModel()) {
    var selected by remember { mutableStateOf<ArTransaction?>(null) }
    var showCreate by rememberSaveable { mutableStateOf(false) }
    var showCustomers by rememberSaveable { mutableStateOf(false) }

    when {
        showCustomers -> CustomerMaintenanceScreen(onBack = { showCustomers = false })
        selected != null -> ReceivableDetailScreen(
            transaction = selected!!,
            onBack = {
                selected = null
                vm.refresh()
            },
        )
        else -> ReceivablesListView(
            vm = vm,
            onSelect = { selected = it },
            onCreateClick = { showCreate = true },
            onCustomersClick = { showCustomers = true },
        )
    }

    if (showCreate) {
        CreateReceivableSheet(
            onDismiss = { showCreate = false },
            onCreated = {
                showCreate = false
                vm.refresh()
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReceivablesListView(
    vm: ReceivablesListViewModel,
    onSelect: (ArTransaction) -> Unit,
    onCreateClick: () -> Unit,
    onCustomersClick: () -> Unit,
) {
    val state by vm.ui.collectAsState()

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            FilterTabs(state.filter, onSelect = { vm.setFilter(it) })

            PullToRefreshBox(
                isRefreshing = state.isLoading,
                onRefresh = { vm.refresh() },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    state.isLoading && state.transactions.isEmpty() ->
                        CenteredLoader("Loading receivables…")
                    state.error != null && state.transactions.isEmpty() ->
                        ErrorView(state.error!!) { vm.refresh() }
                    state.filtered.isEmpty() ->
                        EmptyView(Icons.Filled.Savings, "No receivables found.")
                    else -> LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        items(state.filtered, key = { it.id }) { txn ->
                            ArTransactionRow(txn, onClick = { onSelect(txn) })
                            HorizontalDivider()
                        }
                        item { Spacer(Modifier.height(80.dp)) }
                    }
                }
            }
        }

        Column(
            Modifier.align(Alignment.BottomEnd).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.End,
        ) {
            SmallFloatingActionButton(onClick = onCustomersClick) {
                Icon(Icons.Filled.Groups, contentDescription = "Manage customers")
            }
            ExtendedFloatingActionButton(
                onClick = onCreateClick,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("New Receivable") },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterTabs(selected: ReceivableFilterTab, onSelect: (ReceivableFilterTab) -> Unit) {
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        val tabs = ReceivableFilterTab.entries
        tabs.forEachIndexed { idx, tab ->
            SegmentedButton(
                selected = selected == tab,
                onClick = { onSelect(tab) },
                shape = SegmentedButtonDefaults.itemShape(idx, tabs.size),
            ) {
                Text(tab.label)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArTransactionRow(txn: ArTransaction, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Color.Transparent) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(txn.displayDescription, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    txn.customerId?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    txn.status?.let {
                        StatusChip(it, arStatusColor(it))
                        Spacer(Modifier.width(6.dp))
                    }
                    txn.transactionDate?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        )
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                txn.amount?.let {
                    Text(
                        currencyFormat(it),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                }
                txn.amountReceived?.takeIf { it > 0 }?.let {
                    Text(
                        "Rcvd: ${currencyFormat(it)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF2E7D32),
                    )
                }
            }
        }
    }
}

internal fun arStatusColor(status: String): Color = when (status.uppercase()) {
    "OPEN" -> Color(0xFFEF6C00)
    "PARTIAL" -> Color(0xFFFBC02D)
    "CLOSED" -> Color(0xFF2E7D32)
    "OVERDUE" -> Color(0xFFC62828)
    else -> Color(0xFF1976D2)
}
