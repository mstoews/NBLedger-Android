package com.nobleledger.mobile.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nobleledger.mobile.data.model.AgingBill
import com.nobleledger.mobile.ui.chat.AgentChatScreen
import com.nobleledger.mobile.ui.common.MetricHero
import com.nobleledger.mobile.ui.common.MoneyText
import com.nobleledger.mobile.ui.common.NobleCard
import com.nobleledger.mobile.ui.common.OpenItemTile
import com.nobleledger.mobile.ui.common.SectionLabel
import com.nobleledger.mobile.ui.main.MoreDestination
import com.nobleledger.mobile.ui.signoff.BillDetailScreen
import com.nobleledger.mobile.ui.signoff.SignOffBillRow
import com.nobleledger.mobile.ui.theme.NobleBlue
import com.nobleledger.mobile.ui.theme.NobleEmerald
import com.nobleledger.mobile.ui.theme.NobleEmeraldOnDark
import com.nobleledger.mobile.ui.theme.NobleWarn
import com.nobleledger.mobile.ui.theme.nobleFundColor
import kotlin.math.abs

/**
 * The Home tab — cash on hand, what is open on each side of the books, fund
 * balances and anything waiting on a signature.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onOpenDestination: (MoreDestination) -> Unit,
    vm: DashboardViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var showAssistant by remember { mutableStateOf(false) }
    var selectedBill by remember { mutableStateOf<AgingBill?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Dashboard") },
                actions = {
                    IconButton(onClick = { showAssistant = true }) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = "AI Assistant")
                    }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = ui.isLoading,
            onRefresh = vm::refresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
        ) {
            if (ui.isLoading && ui.cash == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Loading dashboard…",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                return@PullToRefreshBox
            }

            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                if (ui.companyName.isNotEmpty()) {
                    item {
                        Text(
                            ui.companyName.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.4.sp,
                            color = NobleEmerald,
                        )
                    }
                }

                item { CashHero(ui) }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OpenItemTile(
                            label = "Open Payments",
                            amount = ui.apOutstanding,
                            sub = plural(ui.openAP.size, "bill", "bills"),
                            tone = NobleWarn,
                            modifier = Modifier.weight(1f),
                        )
                        OpenItemTile(
                            label = "Open Receipts",
                            amount = ui.arOutstanding,
                            sub = plural(ui.openAR.size, "invoice", "invoices"),
                            tone = NobleBlue,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                item { FundBalancesSection(ui) }

                item {
                    SignOffSection(
                        ui = ui,
                        onSelectBill = { selectedBill = it },
                    )
                }
            }
        }
    }

    if (showAssistant) {
        ModalBottomSheet(
            onDismissRequest = { showAssistant = false },
            sheetState = sheetState,
        ) {
            AgentChatScreen(
                onDismiss = { showAssistant = false },
                onOpenDestination = {
                    showAssistant = false
                    onOpenDestination(it)
                },
            )
        }
    }
}

@Composable
private fun CashHero(ui: DashboardUiState) {
    MetricHero(label = "Total cash on hand", value = ui.totalCash) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                plural(ui.fundBalances.size, "fund account", "fund accounts", prefix = "Across "),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.85f),
            )
            ui.cashTrendPercent?.let { trend ->
                Text(
                    "${if (trend >= 0) "▲" else "▼"} ${"%.1f".format(abs(trend))}% this month",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (trend >= 0) NobleEmeraldOnDark else Color.White.copy(alpha = 0.9f),
                )
            }
        }
    }
}

@Composable
private fun FundBalancesSection(ui: DashboardUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        SectionLabel("Fund balances", Modifier.padding(horizontal = 4.dp))
        NobleCard {
            if (ui.fundBalances.isEmpty()) {
                Text(
                    "No cash accounts found.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            } else {
                ui.fundBalances.forEachIndexed { index, fund ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .background(nobleFundColor(fund.code), RoundedCornerShape(3.dp))
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                fund.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (fund.note.isNotEmpty()) {
                                Text(
                                    fund.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                        MoneyText(fund.balance, fontWeight = FontWeight.SemiBold)
                    }
                    if (index != ui.fundBalances.lastIndex) {
                        HorizontalDivider(
                            Modifier.padding(start = 38.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SignOffSection(ui: DashboardUiState, onSelectBill: (AgingBill) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionLabel("Needs sign-off", Modifier.weight(1f))
            if (ui.signOffBills.isNotEmpty()) {
                Text(
                    "${ui.signOffBills.size} pending",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = NobleEmerald,
                )
            }
        }

        NobleCard {
            if (ui.signOffBills.isEmpty()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.Verified,
                        contentDescription = null,
                        tint = NobleEmerald,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "All caught up — nothing awaiting sign-off.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                ui.signOffBills.forEachIndexed { index, bill ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onSelectBill(bill) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SignOffBillRow(
                            bill = bill,
                            vendorName = ui.vendorNames[bill.vendorId],
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (index != ui.signOffBills.lastIndex) {
                        HorizontalDivider(
                            Modifier.padding(start = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                }
            }
        }
    }
}

private fun plural(count: Int, singular: String, plural: String, prefix: String = ""): String =
    if (count == 1) "${prefix}1 $singular" else "$prefix$count $plural"
