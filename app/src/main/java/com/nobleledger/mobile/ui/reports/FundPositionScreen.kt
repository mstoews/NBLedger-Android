package com.nobleledger.mobile.ui.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nobleledger.mobile.domain.FundPosition
import com.nobleledger.mobile.ui.common.CenteredLoader
import com.nobleledger.mobile.ui.common.EmptyView
import com.nobleledger.mobile.ui.common.ErrorView
import com.nobleledger.mobile.ui.common.MoneyText
import com.nobleledger.mobile.ui.common.NobleCard
import com.nobleledger.mobile.ui.common.SectionLabel
import com.nobleledger.mobile.ui.theme.NobleEmerald
import com.nobleledger.mobile.ui.theme.NobleWarn
import com.nobleledger.mobile.util.currencyFormat
import com.nobleledger.mobile.util.formatDate
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FundPositionScreen(
    onBack: () -> Unit,
    vm: FundPositionViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Fund Position") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        val report = ui.report
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            when {
                ui.isLoading && report == null -> CenteredLoader("Loading positions…")

                ui.error != null && report == null -> ErrorView(ui.error!!, onRetry = vm::load)

                report == null || report.positions.isEmpty() ->
                    EmptyView(Icons.Filled.AccountBalance, "No funds are set up.")

                else -> LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 16.dp, end = 16.dp, bottom = 32.dp,
                    ),
                ) {
                    item {
                        SectionLabel(ui.headerTitle, Modifier.padding(vertical = 8.dp, horizontal = 4.dp))
                        NobleCard(padding = 14.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Total position",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                MoneyText(
                                    report.totalClosing,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (report.totalClosing < 0) NobleWarn else Color.Unspecified,
                                )
                            }
                            val totalTarget = report.totalTarget
                            val totalGap = report.totalGap
                            if (totalTarget != null && totalGap != null) {
                                Row(
                                    Modifier.padding(top = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "Target",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    MoneyText(totalTarget)
                                }
                                Row(
                                    Modifier.padding(top = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        if (totalGap < 0) "Shortfall" else "Surplus",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    MoneyText(
                                        abs(totalGap),
                                        color = if (totalGap < 0) NobleWarn else NobleEmerald,
                                    )
                                }
                                if (report.hasUntargetedFunds) {
                                    val noun = if (totalGap < 0) "shortfall" else "surplus"
                                    val funds = if (report.targeted.size == 1) "fund" else "funds"
                                    Text(
                                        "Target and $noun cover the ${report.targeted.size} " +
                                            "targeted $funds only.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 8.dp),
                                    )
                                }
                            }
                        }
                    }

                    // Named explicitly: the totals above are incomplete and
                    // nothing else on screen would say so.
                    if (ui.unloadedFunds.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(12.dp))
                            WarningCard(
                                title = "${ui.unloadedFunds.size} fund" +
                                    (if (ui.unloadedFunds.size == 1) "" else "s") +
                                    " could not be loaded",
                                body = "${ui.unloadedFunds.joinToString(", ")} " +
                                    (if (ui.unloadedFunds.size == 1) "is" else "are") +
                                    " missing from the totals above. Pull to refresh.",
                            )
                        }
                    }

                    // A fund whose journals do not balance within the fund.
                    // Shown because the alternative is presenting a position
                    // the other side of the books contradicts.
                    if (ui.unbalancedFunds.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(12.dp))
                            WarningCard(
                                title = "Fund does not balance",
                                body = "${ui.unbalancedFunds.joinToString(", ")}: the change in " +
                                    "net assets does not match what was booked to revenue, " +
                                    "expense and fund balance. The position shown is the " +
                                    "balance-sheet figure.",
                            )
                        }
                    }

                    if (report.targeted.isNotEmpty()) {
                        item {
                            SectionLabel(
                                "Against target",
                                Modifier.padding(top = 16.dp, bottom = 6.dp, start = 4.dp),
                            )
                            NobleCard(padding = 14.dp) {
                                report.targeted.forEachIndexed { index, position ->
                                    if (index > 0) {
                                        HorizontalDivider(
                                            Modifier.padding(vertical = 8.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant,
                                        )
                                    }
                                    FundPositionRow(position)
                                }
                            }
                        }
                    }

                    if (report.hasUntargetedFunds) {
                        item {
                            SectionLabel(
                                "No target set",
                                Modifier.padding(top = 16.dp, bottom = 6.dp, start = 4.dp),
                            )
                            NobleCard(padding = 14.dp) {
                                report.untargeted.forEachIndexed { index, position ->
                                    if (index > 0) {
                                        HorizontalDivider(
                                            Modifier.padding(vertical = 8.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant,
                                        )
                                    }
                                    FundPositionRow(position)
                                }
                            }
                            // Precise about which total: these balances ARE in
                            // the total position, and are only left out of the
                            // target and the gap.
                            Text(
                                "Their balances are in the total position above, but not in the " +
                                    "target or the gap. A target is set on the web under Funds, " +
                                    "from the board resolution or reserve study it comes from.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WarningCard(title: String, body: String) {
    NobleCard(padding = 14.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                Icons.Filled.WarningAmber,
                contentDescription = null,
                tint = NobleWarn,
                modifier = Modifier.size(20.dp),
            )
            Column {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun FundPositionRow(position: FundPosition) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    position.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    position.fund,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                MoneyText(
                    position.closing,
                    fontWeight = FontWeight.SemiBold,
                    color = if (position.closing < 0) NobleWarn else Color.Unspecified,
                )
                val gap = position.gap
                if (gap != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (gap < 0) "short" else "over",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (position.isShort) NobleWarn else NobleEmerald,
                        )
                        Text(
                            currencyFormat(abs(gap)),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = if (position.isShort) NobleWarn else NobleEmerald,
                        )
                        position.fundedPercent?.let { pct ->
                            Text(
                                "(${"%.0f".format(pct)}%)",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (position.isShort) NobleWarn else NobleEmerald,
                            )
                        }
                    }
                } else {
                    Text(
                        "no target",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Opening → movement → closing. It is the arithmetic an auditor checks
        // first, and showing it means the closing figure is never a number the
        // reader has to take on faith.
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ContinuityFigure(currencyFormat(position.opening))
            Text("+", style = MaterialTheme.typography.labelSmall)
            Text(
                currencyFormat(position.movement),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = if (position.movement < 0) NobleWarn else NobleEmerald,
            )
            Text("=", style = MaterialTheme.typography.labelSmall)
            ContinuityFigure(currencyFormat(position.closing))
        }

        position.target?.let { target ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Target",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    currencyFormat(target),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                position.targetAsOf?.let {
                    Text(
                        "· as at ${formatDate(it)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ContinuityFigure(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
