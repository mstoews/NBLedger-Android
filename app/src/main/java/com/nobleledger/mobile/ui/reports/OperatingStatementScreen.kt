package com.nobleledger.mobile.ui.reports

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import com.nobleledger.mobile.domain.OperatingStatementRow
import com.nobleledger.mobile.domain.StatementSpan
import com.nobleledger.mobile.ui.common.CenteredLoader
import com.nobleledger.mobile.ui.common.EmptyView
import com.nobleledger.mobile.ui.common.ErrorView
import com.nobleledger.mobile.ui.common.MoneyText
import com.nobleledger.mobile.ui.common.NobleCard
import com.nobleledger.mobile.ui.common.SectionLabel
import com.nobleledger.mobile.ui.theme.NobleAmber
import com.nobleledger.mobile.ui.theme.NobleEmerald
import com.nobleledger.mobile.ui.theme.NobleWarn
import com.nobleledger.mobile.util.currencyFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OperatingStatementScreen(
    onBack: () -> Unit,
    vm: OperatingStatementViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var fundMenuOpen by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Operating Statement") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (ui.funds.size > 1) {
                        IconButton(onClick = { fundMenuOpen = true }) {
                            Icon(Icons.Filled.FilterList, contentDescription = "Choose fund")
                        }
                        DropdownMenu(
                            expanded = fundMenuOpen,
                            onDismissRequest = { fundMenuOpen = false },
                        ) {
                            ui.funds.forEach { fund ->
                                DropdownMenuItem(
                                    text = { Text(fund.displayName) },
                                    onClick = {
                                        fundMenuOpen = false
                                        vm.selectFund(fund.fund)
                                    },
                                )
                            }
                        }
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
            SingleChoiceSegmentedButtonRow(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                StatementSpan.entries.forEachIndexed { index, span ->
                    SegmentedButton(
                        selected = ui.span == span,
                        onClick = { vm.setSpan(span) },
                        shape = SegmentedButtonDefaults.itemShape(index, StatementSpan.entries.size),
                    ) { Text(span.label) }
                }
            }

            val statement = ui.statement

            when {
                ui.isLoading && ui.grid.isEmpty() -> CenteredLoader("Loading statement…")

                ui.error != null && ui.grid.isEmpty() -> ErrorView(ui.error!!, onRetry = vm::load)

                statement.rows.isEmpty() -> EmptyView(
                    Icons.Filled.BarChart,
                    if (ui.span == StatementSpan.Month) "No activity in this period."
                    else "No activity this year.",
                )

                else -> LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 16.dp, end = 16.dp, bottom = 32.dp,
                    ),
                ) {
                    item {
                        SectionLabel(ui.headerTitle, Modifier.padding(vertical = 8.dp, horizontal = 4.dp))
                        NobleCard(padding = 14.dp) {
                            SummaryLine("Revenue", statement.revenueActual, statement.revenueBudget)
                            SummaryLine("Expenses", statement.expenseActual, statement.expenseBudget)
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "Net",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Column(horizontalAlignment = Alignment.End) {
                                    MoneyText(
                                        statement.netActual,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (statement.netActual < 0) NobleWarn else Color.Unspecified,
                                    )
                                    if (!statement.hasNoBudget) {
                                        Text(
                                            "budget ${currencyFormat(statement.netBudget)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // The case that matters most in practice: budget rows can
                    // exist while no operating budget does.
                    if (statement.hasNoBudget) {
                        item {
                            Spacer(Modifier.height(12.dp))
                            NobleCard(padding = 14.dp) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(
                                        Icons.Filled.Info,
                                        contentDescription = null,
                                        tint = NobleAmber,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Column {
                                        Text(
                                            "No budget set for this fund",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            "Actuals are shown without comparison. Enter a budget " +
                                                "under More → Budget to see variance here.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    accountSection("Revenue", statement.revenue)
                    accountSection("Expenses", statement.expenses)
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.accountSection(
    title: String,
    rows: List<OperatingStatementRow>,
) {
    if (rows.isEmpty()) return
    item {
        SectionLabel(title, Modifier.padding(top = 16.dp, bottom = 6.dp, start = 4.dp))
    }
    item {
        NobleCard(padding = 14.dp) {
            rows.forEachIndexed { index, row ->
                if (index > 0) {
                    androidx.compose.material3.HorizontalDivider(
                        Modifier.padding(vertical = 6.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
                OperatingStatementLine(row)
            }
        }
    }
}

@Composable
private fun SummaryLine(label: String, actual: Double, budget: Double) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            MoneyText(actual)
            if (budget != 0.0) {
                Text(
                    "of ${currencyFormat(budget)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun OperatingStatementLine(row: OperatingStatementRow) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                row.description.ifEmpty { "Account ${row.child}" },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
            )
            Text(
                "${row.account} / ${row.child}",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.width(8.dp))

        Column(horizontalAlignment = Alignment.End) {
            MoneyText(row.actual, fontWeight = FontWeight.Medium)
            if (row.hasBudget) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        currencyFormat(row.variance),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = if (row.isAdverse) NobleWarn else NobleEmerald,
                    )
                    row.variancePercent?.let { pct ->
                        Text(
                            "(${"%.0f".format(pct)}%)",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (row.isAdverse) NobleWarn else NobleEmerald,
                        )
                    }
                }
            } else {
                Text(
                    "no budget",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
