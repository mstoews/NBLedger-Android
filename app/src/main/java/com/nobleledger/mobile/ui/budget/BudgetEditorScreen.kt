package com.nobleledger.mobile.ui.budget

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nobleledger.mobile.domain.BudgetReport
import com.nobleledger.mobile.domain.EditableBudgetRow
import com.nobleledger.mobile.domain.SpreadMode
import com.nobleledger.mobile.ui.common.CenteredLoader
import com.nobleledger.mobile.ui.common.ConfirmDialog
import com.nobleledger.mobile.ui.common.ErrorView
import com.nobleledger.mobile.ui.common.FormField
import com.nobleledger.mobile.ui.common.MoneyText
import com.nobleledger.mobile.ui.common.NobleCard
import com.nobleledger.mobile.ui.common.SectionLabel
import com.nobleledger.mobile.ui.common.SuccessPill
import com.nobleledger.mobile.ui.theme.NobleAmber
import com.nobleledger.mobile.ui.theme.NobleEmerald
import com.nobleledger.mobile.util.currencyFormat

/**
 * Budget maintenance: pick a fund, edit each account's twelve monthly budgets
 * in display space, optionally bulk-generate from prior-year actuals or spread
 * an annual across the year, then save.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetEditorScreen(
    onBack: () -> Unit,
    vm: BudgetEditorViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var fundMenuOpen by remember { mutableStateOf(false) }
    var editingChild by remember { mutableStateOf<Int?>(null) }

    BackHandler(onBack = onBack)

    val editingRow = editingChild?.let { child -> ui.rows.firstOrNull { it.child == child } }
    if (editingRow != null) {
        BudgetAccountEditorScreen(
            row = editingRow,
            growthPct = ui.growthPct,
            spreadMode = ui.spreadMode,
            onBack = { editingChild = null },
            onMonthChange = { index, value -> vm.updateMonth(editingRow.child, index, value) },
            onSpread = { annual, mode -> vm.spreadRow(editingRow.child, annual, mode) },
            onGenerate = { vm.generateRow(editingRow.child) },
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Edit Budget") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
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
                                trailingIcon = {
                                    if (fund.fund == ui.selectedFund) SuccessPill("current")
                                },
                                onClick = {
                                    fundMenuOpen = false
                                    vm.requestFund(fund.fund)
                                },
                            )
                        }
                    }
                    TextButton(
                        onClick = vm::save,
                        enabled = ui.dirtyCount > 0 && !ui.isSaving,
                    ) {
                        Text("Save", fontWeight = FontWeight.SemiBold)
                    }
                },
            )
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            when {
                ui.isLoading && ui.rows.isEmpty() -> CenteredLoader("Loading budget…")

                ui.error != null && ui.rows.isEmpty() -> ErrorView(ui.error!!, onRetry = vm::initialLoad)

                else -> Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    BulkToolsCard(ui, vm)

                    if (ui.isSaving) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }

                    EditorGroup("Revenue", ui.revenueRows) { editingChild = it.child }
                    EditorGroup("Expenses", ui.expenseRows) { editingChild = it.child }

                    Text(
                        "Editing ${ui.fundName} · values shown as positive; saved in the " +
                            "ledger's sign convention.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(24.dp))
                }
            }

            ui.banner?.let { message ->
                Surface(
                    shape = CircleShape,
                    color = NobleEmerald,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp),
                ) {
                    Text(
                        message,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }

    if (ui.pendingFund != null) {
        ConfirmDialog(
            title = "Discard unsaved changes?",
            confirmLabel = "Discard & switch",
            isDestructive = true,
            onConfirm = vm::confirmPendingFund,
            onDismiss = vm::dismissPendingFund,
        )
    }
}

@Composable
private fun BulkToolsCard(ui: BudgetEditorUiState, vm: BudgetEditorViewModel) {
    var growthText by remember(ui.selectedFund) { mutableStateOf("") }

    NobleCard(padding = 14.dp) {
        SectionLabel("Generate from prior year")
        Spacer(Modifier.height(10.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Growth", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            FormField(
                label = "%",
                value = growthText,
                onValueChange = {
                    growthText = it
                    vm.setGrowthPct(it.toDoubleOrNull() ?: 0.0)
                },
                keyboardType = KeyboardType.Number,
                modifier = Modifier.width(110.dp),
            )
        }

        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Blend", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(
                ui.weightLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            value = ui.weight.toFloat(),
            onValueChange = { vm.setWeight(it.toDouble()) },
            valueRange = 0f..1f,
            steps = 19,
        )

        Button(
            onClick = vm::generateAll,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = NobleEmerald),
        ) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("  Generate all accounts", fontWeight = FontWeight.SemiBold)
        }

        HorizontalDivider(
            Modifier.padding(vertical = 14.dp),
            color = MaterialTheme.colorScheme.outlineVariant,
        )

        SectionLabel("Spread annual across months")
        Spacer(Modifier.height(8.dp))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            SpreadMode.entries.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = ui.spreadMode == mode,
                    onClick = { vm.setSpreadMode(mode) },
                    shape = SegmentedButtonDefaults.itemShape(index, SpreadMode.entries.size),
                ) { Text(mode.label) }
            }
        }
        OutlinedButton(
            onClick = vm::spreadAll,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
        ) {
            Icon(Icons.Filled.BarChart, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("  Spread each annual", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun EditorGroup(
    title: String,
    rows: List<EditableBudgetRow>,
    onSelect: (EditableBudgetRow) -> Unit,
) {
    if (rows.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel(title, Modifier.weight(1f))
            Text(
                currencyFormat(rows.sumOf { it.annual }),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        NobleCard {
            rows.forEachIndexed { index, row ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(row) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (row.isDirty) {
                        Box(
                            Modifier
                                .size(7.dp)
                                .background(NobleAmber, CircleShape)
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            row.description,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                        Text(
                            "#${row.child}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    MoneyText(row.annual, fontWeight = FontWeight.SemiBold)
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (index != rows.lastIndex) {
                    HorizontalDivider(
                        Modifier.padding(start = 14.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BudgetAccountEditorScreen(
    row: EditableBudgetRow,
    growthPct: Double,
    spreadMode: SpreadMode,
    onBack: () -> Unit,
    onMonthChange: (index: Int, value: Double) -> Unit,
    onSpread: (annual: Double, mode: SpreadMode) -> Unit,
    onGenerate: () -> Unit,
) {
    var localMode by remember { mutableStateOf(spreadMode) }
    var annualText by remember(row.child) {
        mutableStateOf(if (row.annual == 0.0) "" else "%.0f".format(row.annual))
    }
    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(row.description, maxLines = 1) },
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
            NobleCard(padding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SuccessPill(if (row.isRevenue) "REVENUE" else "EXPENSE")
                    Spacer(Modifier.weight(1f))
                    Text(
                        "#${row.child}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    "Annual total",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
                MoneyText(
                    row.annual,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
            }

            NobleCard(padding = 14.dp) {
                SectionLabel("Spread an annual amount")
                Spacer(Modifier.height(10.dp))
                FormField(
                    label = "Annual",
                    value = annualText,
                    onValueChange = { annualText = it },
                    keyboardType = KeyboardType.Decimal,
                )
                Spacer(Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SpreadMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = localMode == mode,
                            onClick = { localMode = mode },
                            shape = SegmentedButtonDefaults.itemShape(index, SpreadMode.entries.size),
                        ) { Text(mode.label) }
                    }
                }
                OutlinedButton(
                    onClick = { onSpread(annualText.toDoubleOrNull() ?: row.annual, localMode) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                ) {
                    Text("Spread across 12 months", fontWeight = FontWeight.SemiBold)
                }

                HorizontalDivider(
                    Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )

                OutlinedButton(
                    onClick = {
                        onGenerate()
                        annualText = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text("  Generate from prior year", fontWeight = FontWeight.SemiBold)
                }
                Text(
                    "Growth ${"%.1f".format(growthPct)}% · blend set on the previous screen",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            NobleCard(padding = 14.dp) {
                SectionLabel("Monthly budget")
                Spacer(Modifier.height(10.dp))
                // Two columns: twelve full-width fields is a long scroll for
                // what is really a grid.
                (0 until 12 step 2).forEach { start ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        (start until minOf(start + 2, 12)).forEach { index ->
                            MonthField(
                                label = BudgetReport.MONTH_LABELS[index],
                                value = row.months[index],
                                onValueChange = { onMonthChange(index, it) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun MonthField(
    label: String,
    value: Double,
    onValueChange: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The field keeps its own text so a partially typed "12." is not rewritten
    // out from under the caret.
    var text by remember(value) {
        mutableStateOf(if (value == 0.0) "" else trimTrailingZeros(value))
    }
    FormField(
        label = label,
        value = text,
        onValueChange = {
            text = it
            onValueChange(it.toDoubleOrNull() ?: 0.0)
        },
        keyboardType = KeyboardType.Decimal,
        modifier = modifier,
    )
}

private fun trimTrailingZeros(value: Double): String =
    if (value % 1.0 == 0.0) "%.0f".format(value) else "%.2f".format(value)
