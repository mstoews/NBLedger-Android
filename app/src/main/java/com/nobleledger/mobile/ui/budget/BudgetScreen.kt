package com.nobleledger.mobile.ui.budget

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Tune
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
import com.nobleledger.mobile.domain.BudgetLine
import com.nobleledger.mobile.domain.BudgetReport
import com.nobleledger.mobile.ui.common.CenteredLoader
import com.nobleledger.mobile.ui.common.DetailRow
import com.nobleledger.mobile.ui.common.ErrorView
import com.nobleledger.mobile.ui.common.MoneyText
import com.nobleledger.mobile.ui.common.NobleCard
import com.nobleledger.mobile.ui.common.OpenPill
import com.nobleledger.mobile.ui.common.SectionLabel
import com.nobleledger.mobile.ui.theme.NobleBlue
import com.nobleledger.mobile.ui.theme.NobleEmerald
import com.nobleledger.mobile.ui.theme.NobleSlate
import com.nobleledger.mobile.ui.theme.NobleWarn
import com.nobleledger.mobile.util.currencyFormat
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetScreen(
    onBack: () -> Unit,
    vm: BudgetViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(false) }
    var selectedLine by remember { mutableStateOf<BudgetLine?>(null) }

    if (editing) {
        BudgetEditorScreen(
            onBack = {
                editing = false
                vm.load()
            },
        )
        return
    }

    selectedLine?.let { line ->
        BudgetLineDetailScreen(
            line = line,
            monthsElapsed = ui.report?.monthsElapsed ?: 12,
            onBack = { selectedLine = null },
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Budget") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { editing = true }) {
                        Icon(Icons.Filled.Tune, contentDescription = "Edit budget")
                    }
                },
            )
        },
    ) { padding ->
        val report = ui.report
        when {
            ui.isLoading && report == null -> CenteredLoader("Loading budget…")

            ui.error != null && report == null -> ErrorView(ui.error!!, onRetry = vm::load)

            report == null -> ErrorView("No budget data.", onRetry = vm::load)

            else -> Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .background(MaterialTheme.colorScheme.background)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    BudgetTab.entries.forEachIndexed { index, tab ->
                        SegmentedButton(
                            selected = ui.tab == tab,
                            onClick = { vm.setTab(tab) },
                            shape = SegmentedButtonDefaults.itemShape(index, BudgetTab.entries.size),
                        ) { Text(tab.label) }
                    }
                }

                Text(
                    "All funds · FY ${report.year} · YTD through ${report.throughMonthLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (report.revenueLines.isEmpty() && report.expenseLines.isEmpty()) {
                    NobleCard(padding = 20.dp) {
                        Column(
                            Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Filled.BarChart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp),
                            )
                            Text(
                                "No budget data for FY ${report.year}",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                "Budgets are set per fund in the web app. Once entered, " +
                                    "they'll roll up here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                } else {
                    when (ui.tab) {
                        BudgetTab.Overview -> BudgetOverview(report)
                        BudgetTab.Analysis -> BudgetAnalysis(report)
                        BudgetTab.Forecast -> BudgetForecast(report) { selectedLine = it }
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetOverview(report: BudgetReport) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BudgetKpiTile(
                label = "Revenue YTD",
                value = report.totalRevenueYTD,
                variancePct = variancePct(report.totalRevenueYTD, report.totalRevenueBudgetYTD),
                favourable = report.totalRevenueYTD >= report.totalRevenueBudgetYTD,
                modifier = Modifier.weight(1f),
            )
            BudgetKpiTile(
                label = "Expenses YTD",
                value = report.totalExpenseYTD,
                variancePct = variancePct(report.totalExpenseYTD, report.totalExpenseBudgetYTD),
                favourable = report.totalExpenseYTD <= report.totalExpenseBudgetYTD,
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BudgetKpiTile(
                label = "Net Cash Flow YTD",
                value = report.netCashFlowYTD,
                variancePct = variancePct(report.netCashFlowYTD, report.netCashFlowBudgetYTD),
                favourable = report.netCashFlowYTD >= report.netCashFlowBudgetYTD,
                modifier = Modifier.weight(1f),
            )
            BudgetKpiTile(
                label = "Year-End Projection",
                value = report.projectedNet,
                variancePct = variancePct(report.projectedNet, report.fullYearBudgetNet),
                favourable = report.projectedNet >= report.fullYearBudgetNet,
                modifier = Modifier.weight(1f),
            )
        }

        ChartCard(
            title = "Revenue vs Expenses",
            legend = {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    LegendSwatch(NobleEmerald, "Revenue")
                    LegendSwatch(NobleBlue, "Expenses")
                }
            },
        ) {
            GroupedMonthlyBarChart(
                first = report.revenueMonthly,
                second = report.expenseMonthly,
                firstColor = NobleEmerald,
                secondColor = NobleBlue,
            )
        }

        ChartCard(
            title = "Cash Flow — Actual vs Budget",
            legend = {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    LegendSwatch(NobleEmerald, "Actual")
                    LegendSwatch(NobleSlate, "Budget", dashed = true)
                }
            },
        ) {
            ActualVsBudgetLineChart(report.cashFlowMonthly)
        }

        if (report.expenseCategories.isNotEmpty()) {
            ChartCard(title = "Expense Distribution (YTD)") {
                CategoryDonutChart(report.expenseCategories)
            }
        }
    }
}

@Composable
private fun BudgetAnalysis(report: BudgetReport) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        AnalysisGroup(
            title = "Revenue",
            actual = report.totalRevenueYTD,
            budget = report.totalRevenueBudgetYTD,
            favourable = report.totalRevenueYTD >= report.totalRevenueBudgetYTD,
            lines = report.revenueLines,
        )
        AnalysisGroup(
            title = "Expenses",
            actual = report.totalExpenseYTD,
            budget = report.totalExpenseBudgetYTD,
            favourable = report.totalExpenseYTD <= report.totalExpenseBudgetYTD,
            lines = report.expenseLines,
        )
    }
}

@Composable
private fun AnalysisGroup(
    title: String,
    actual: Double,
    budget: Double,
    favourable: Boolean,
    lines: List<BudgetLine>,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel(title, Modifier.weight(1f))
            Text(
                "${currencyFormat(actual)} / ${currencyFormat(budget)}",
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = if (favourable) NobleEmerald else NobleWarn,
            )
        }
        NobleCard {
            if (lines.isEmpty()) {
                Text(
                    "No ${title.lowercase()} accounts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                )
            } else {
                lines.forEachIndexed { index, line ->
                    BudgetMetricRow(
                        title = line.description,
                        subtitle = "#${line.child}",
                        value = line.ytdActual,
                        compareLabel = "of ${currencyFormat(line.ytdBudget)} YTD",
                        variancePct = if (line.ytdBudget == 0.0) null else line.ytdVariancePct,
                        favourable = line.ytdFavorable,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                    if (index != lines.lastIndex) {
                        HorizontalDivider(
                            Modifier.padding(start = 14.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetForecast(report: BudgetReport, onSelectLine: (BudgetLine) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ForecastGroup("Revenue", report.revenueLines, onSelectLine)
        ForecastGroup("Expenses", report.expenseLines, onSelectLine)
    }
}

@Composable
private fun ForecastGroup(
    title: String,
    lines: List<BudgetLine>,
    onSelectLine: (BudgetLine) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("$title · Year-End Projection")
        NobleCard {
            if (lines.isEmpty()) {
                Text(
                    "No ${title.lowercase()} accounts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                )
            } else {
                lines.forEachIndexed { index, line ->
                    BudgetMetricRow(
                        title = line.description,
                        subtitle = "#${line.child}",
                        value = line.yearEndProjection,
                        compareLabel = "of ${currencyFormat(line.fullYearBudget)} plan",
                        variancePct = if (line.fullYearBudget == 0.0) {
                            null
                        } else {
                            line.yearEndVariance / abs(line.fullYearBudget) * 100
                        },
                        favourable = line.yearEndFavorable,
                        showChevron = true,
                        modifier = Modifier
                            .clickable { onSelectLine(line) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                    if (index != lines.lastIndex) {
                        HorizontalDivider(
                            Modifier.padding(start = 14.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BudgetLineDetailScreen(
    line: BudgetLine,
    monthsElapsed: Int,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(line.description, maxLines = 1) },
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
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ChartCard(
                title = "Monthly Actual vs Budget",
                legend = {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        LegendSwatch(NobleEmerald, "Actual")
                        LegendSwatch(NobleSlate, "Budget")
                    }
                },
            ) {
                GroupedMonthlyBarChart(
                    first = line.monthly,
                    second = line.monthly,
                    firstColor = NobleEmerald,
                    secondColor = NobleSlate,
                    secondValue = { it.budget },
                    height = 220.dp,
                )
            }

            NobleCard {
                line.monthly.forEach { point ->
                    val elapsed = point.month <= monthsElapsed
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            point.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.width(42.dp),
                        )
                        // Months past the elapsed line show budget, not actual:
                        // labelling that as a projection keeps the two apart.
                        if (!elapsed) OpenPill("proj")
                        Spacer(Modifier.weight(1f))
                        MoneyText(if (elapsed) point.actual else point.budget)
                        Text(
                            "/ ${currencyFormat(point.budget)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (point.month != 12) {
                        HorizontalDivider(
                            Modifier.padding(start = 14.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                }
            }

            NobleCard(padding = 14.dp) {
                DetailRow("YTD Actual", currencyFormat(line.ytdActual))
                DetailRow("YTD Budget", currencyFormat(line.ytdBudget))
                DetailRow("Full-Year Plan", currencyFormat(line.fullYearBudget))
                DetailRow("Year-End Projection", currencyFormat(line.yearEndProjection))
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun BudgetKpiTile(
    label: String,
    value: Double,
    variancePct: Double?,
    favourable: Boolean,
    modifier: Modifier = Modifier,
) {
    NobleCard(modifier = modifier, padding = 14.dp) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        MoneyText(
            value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 4.dp),
        )
        VarianceChip(variancePct, favourable)
    }
}

@Composable
private fun BudgetMetricRow(
    title: String,
    subtitle: String,
    value: Double,
    compareLabel: String,
    variancePct: Double?,
    favourable: Boolean,
    modifier: Modifier = Modifier,
    showChevron: Boolean = false,
) {
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            MoneyText(value, fontWeight = FontWeight.SemiBold)
            Text(
                compareLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            VarianceChip(variancePct, favourable)
        }
        if (showChevron) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * A null percentage means there is no budget baseline to compare against — a
 * neutral chip rather than a misleading 0.0%.
 */
@Composable
private fun VarianceChip(pct: Double?, favourable: Boolean) {
    if (pct == null) {
        Text(
            "no budget",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            if (pct >= 0) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
            contentDescription = null,
            tint = if (favourable) NobleEmerald else NobleWarn,
            modifier = Modifier.size(12.dp),
        )
        Text(
            "${"%.1f".format(abs(pct))}%",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = if (favourable) NobleEmerald else NobleWarn,
        )
    }
}

private fun variancePct(actual: Double, budget: Double): Double? =
    if (budget == 0.0) null else (actual - budget) / abs(budget) * 100
