package com.nobleledger.mobile.ui.dashboard

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.nobleledger.mobile.data.model.JournalHeader
import com.nobleledger.mobile.util.currencyFormat
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private val CardShape = RoundedCornerShape(12.dp)
private val Green = Color(0xFF2E7D32)
private val Red = Color(0xFFC62828)
private val Orange = Color(0xFFEF6C00)
private val Blue = Color(0xFF1976D2)
private val Purple = Color(0xFF7B1FA2)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(vm: DashboardViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()

    PullToRefreshBox(
        isRefreshing = state.isLoading,
        onRefresh = { vm.refresh() },
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Greeting(state.userName, state.companyName)

            if (state.isLoading && state.accounts.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Loading dashboard…",
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        )
                    }
                }
            } else {
                FinancialSummaryWidget(
                    assets = state.totalAssets,
                    liabilities = state.totalLiabilities,
                    equity = state.totalEquity,
                    netPosition = state.netPosition,
                )
                AgingWidget(
                    title = "Receivables",
                    icon = Icons.Filled.Savings,
                    outstanding = state.arOutstanding,
                    overdueCount = state.arOverdue.size,
                    overdueAmount = state.arOverdue.sumOf { it.remainingBalance },
                    due7Count = state.arDueWithin7.size,
                    due7Amount = state.arDueWithin7.sumOf { it.remainingBalance },
                    paidLabel = "Received This Month",
                    paidAmount = state.arReceivedThisMonth,
                    buckets = state.arAgingBuckets,
                )
                AgingWidget(
                    title = "Payables",
                    icon = Icons.Filled.CreditCard,
                    outstanding = state.apOutstanding,
                    overdueCount = state.apOverdue.size,
                    overdueAmount = state.apOverdue.sumOf { it.remainingBalance },
                    due7Count = state.apDueWithin7.size,
                    due7Amount = state.apDueWithin7.sumOf { it.remainingBalance },
                    paidLabel = "Paid This Month",
                    paidAmount = state.apPaidThisMonth,
                    buckets = state.apAgingBuckets,
                )
                CashFlowWidget(data = state.cashFlowData)
                BudgetWidget(
                    actualRevenue = state.ytdActualRevenue,
                    budgetRevenue = state.ytdBudgetRevenue,
                    actualExpenses = state.ytdActualExpenses,
                    budgetExpenses = state.ytdBudgetExpenses,
                )
                OpenJournalsWidget(
                    count = state.unbookedJournals.size,
                    amount = state.unbookedAmount,
                )
                RecentEntriesWidget(entries = state.recentEntries)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun Greeting(userName: String, companyName: String) {
    Column(
        Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            "Hello, ${userName.ifEmpty { "there" }}",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        if (companyName.isNotEmpty()) {
            Text(
                companyName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            )
        }
    }
}

// ─── Financial Summary ──────────────────────────────────────────────────────

@Composable
private fun FinancialSummaryWidget(
    assets: Double,
    liabilities: Double,
    equity: Double,
    netPosition: Double,
) {
    Column(
        Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryCard("Assets", assets, Blue, Icons.Filled.ArrowUpward, Modifier.weight(1f))
            SummaryCard("Liabilities", liabilities, Red, Icons.Filled.ArrowDownward, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryCard("Net Equity", equity, Purple, Icons.Filled.AccountBalance, Modifier.weight(1f))
            SummaryCard("Net Position", netPosition, Green, Icons.Filled.Scale, Modifier.weight(1f))
        }
    }
}

@Composable
private fun SummaryCard(
    title: String,
    amount: Double,
    color: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
    ) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                )
                Text(
                    currencyFormat(amount),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (amount < 0) Red else MaterialTheme.colorScheme.onSurface,
                )
            }
            Box(
                Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(color.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            }
        }
    }
}

// ─── Aging Widget (AR / AP) ─────────────────────────────────────────────────

@Composable
private fun AgingWidget(
    title: String,
    icon: ImageVector,
    outstanding: Double,
    overdueCount: Int,
    overdueAmount: Double,
    due7Count: Int,
    due7Amount: Double,
    paidLabel: String,
    paidAmount: Double,
    buckets: List<AgingBucket>,
) {
    var expanded by rememberSaveable(title) { mutableStateOf(false) }
    Card {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Icon(
                    if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                )
            }
            Row(Modifier.fillMaxWidth()) {
                KpiCell("Outstanding", outstanding, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                KpiCell("Overdue ($overdueCount)", overdueAmount, Red, Modifier.weight(1f))
                KpiCell("Due 7d ($due7Count)", due7Amount, Orange, Modifier.weight(1f))
            }
            if (expanded) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        paidLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        currencyFormat(paidAmount),
                        style = MaterialTheme.typography.labelMedium,
                        color = Green,
                    )
                }
                val total = buckets.sumOf { it.amount }
                if (total > 0) {
                    Text(
                        "Aging",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                    Column(
                        modifier = Modifier.animateContentSize(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        buckets.filter { it.count > 0 }.forEach { bucket ->
                            AgingBarRow(bucket, total)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiCell(label: String, value: Double, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            currencyFormat(value),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        )
    }
}

@Composable
private fun AgingBarRow(bucket: AgingBucket, total: Double) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            bucket.label,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.width(48.dp),
        )
        Box(
            Modifier
                .weight(1f)
                .height(12.dp)
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            val fraction = if (total > 0) (bucket.amount / total).toFloat() else 0f
            Box(
                Modifier
                    .fillMaxWidth(fraction.coerceIn(0.02f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(bucket.color.copy(alpha = 0.7f)),
            )
        }
        Text(
            currencyFormat(bucket.amount),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.width(88.dp),
            textAlign = TextAlign.End,
        )
    }
}

// ─── Cash Flow ──────────────────────────────────────────────────────────────

@Composable
private fun CashFlowWidget(data: List<CashFlowPoint>) {
    val currentNet = data.lastOrNull()?.net ?: 0.0
    val previousNet = if (data.size >= 2) data[data.size - 2].net else 0.0
    val trendingUp = currentNet >= previousNet

    Card {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.BarChart, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Cash Flow", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Icon(
                    if (trendingUp) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                    contentDescription = null,
                    tint = if (trendingUp) Green else Red,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    currencyFormat(currentNet),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (currentNet >= 0) Green else Red,
                )
            }
            if (data.isNotEmpty()) {
                val maxVal = data.maxOf { max(abs(it.revenue), abs(it.expenses)) }.takeIf { it > 0 } ?: 1.0
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(80.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    data.forEach { point ->
                        Column(
                            Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val positive = point.net >= 0
                            val heightFrac = (abs(point.net) / maxVal).toFloat().coerceIn(0.05f, 1f)
                            Box(
                                Modifier
                                    .fillMaxWidth(0.6f)
                                    .height((60 * heightFrac).dp.coerceAtLeast(4.dp))
                                    .clip(RoundedCornerShape(3.dp))
                                    .background((if (positive) Green else Red).copy(alpha = 0.7f)),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                MonthAbbreviations.getOrElse(point.period) { point.period.toString() },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            )
                        }
                    }
                }
            }
        }
    }
}

// ─── Budget vs Actual ───────────────────────────────────────────────────────

@Composable
private fun BudgetWidget(
    actualRevenue: Double,
    budgetRevenue: Double,
    actualExpenses: Double,
    budgetExpenses: Double,
) {
    Card {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.PieChart, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Budget vs Actual (YTD)", style = MaterialTheme.typography.titleSmall)
            }
            BudgetRow("Revenue", actualRevenue, budgetRevenue, overIsGood = true)
            BudgetRow("Expenses", actualExpenses, budgetExpenses, overIsGood = false)
        }
    }
}

@Composable
private fun BudgetRow(label: String, actual: Double, budget: Double, overIsGood: Boolean) {
    val variance = if (budget != 0.0) ((actual - budget) / abs(budget)) * 100 else 0.0
    val progress = if (budget != 0.0) min(actual / abs(budget), 1.5) else 0.0
    val isHealthy = if (overIsGood) actual >= budget else actual <= budget
    val barColor = if (isHealthy) Green else Red

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(
                "${currencyFormat(actual)} / ${currencyFormat(budget)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .weight(1f)
                    .height(10.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(min(1.0, progress).toFloat())
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(3.dp))
                        .background(barColor.copy(alpha = 0.7f)),
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                String.format("%+.1f%%", variance),
                style = MaterialTheme.typography.labelSmall,
                color = if (isHealthy) Green else Red,
                modifier = Modifier.width(56.dp),
                textAlign = TextAlign.End,
            )
        }
    }
}

// ─── Open Journals ──────────────────────────────────────────────────────────

@Composable
private fun OpenJournalsWidget(count: Int, amount: Double) {
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Open Journals", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            if (count > 0) {
                Surface(
                    color = Orange,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        count.toString(),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    currencyFormat(amount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                )
            } else {
                Text("All booked", style = MaterialTheme.typography.bodyMedium, color = Green)
            }
        }
    }
}

// ─── Recent Entries ─────────────────────────────────────────────────────────

@Composable
private fun RecentEntriesWidget(entries: List<JournalHeader>) {
    Column(
        Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Recent Entries", style = MaterialTheme.typography.titleSmall)
        if (entries.isEmpty()) {
            Surface(shape = CardShape, color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)) {
                Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "No entries yet.",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                }
            }
        } else {
            Surface(shape = CardShape, color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)) {
                Column {
                    entries.forEachIndexed { idx, entry ->
                        RecentEntryRow(entry)
                        if (idx != entries.lastIndex) HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentEntryRow(entry: JournalHeader) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                entry.description,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                entry.transactionDate?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                entry.type?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                }
            }
        }
        entry.amount?.let { amt ->
            Text(
                currencyFormat(amt),
                style = MaterialTheme.typography.bodyMedium,
                color = if (amt < 0) Red else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
    ) {
        Box(Modifier.padding(14.dp)) { content() }
    }
}
