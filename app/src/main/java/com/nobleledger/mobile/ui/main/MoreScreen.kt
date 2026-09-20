package com.nobleledger.mobile.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nobleledger.mobile.BuildConfig
import com.nobleledger.mobile.R
import com.nobleledger.mobile.ui.chat.AgentChatScreen
import com.nobleledger.mobile.ui.common.SectionLabel
import com.nobleledger.mobile.ui.theme.NobleAmber
import com.nobleledger.mobile.ui.theme.NobleEmerald
import com.nobleledger.mobile.ui.theme.NobleEmeraldOnDark
import com.nobleledger.mobile.ui.theme.NobleEmeraldSoft
import com.nobleledger.mobile.ui.theme.NobleSlate
import com.nobleledger.mobile.ui.theme.NobleSlateInk
import com.nobleledger.mobile.ui.theme.NobleSlateMuted
import com.nobleledger.mobile.ui.theme.NobleWarn
import com.nobleledger.mobile.util.currencyFormat

/**
 * The More hub — profile card, a "Needs your action" group with live counts,
 * and links to everything outside the two primary tabs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(
    onSelect: (MoreDestination) -> Unit,
    vm: MoreViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var showAssistant by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        item {
            Text(
                "More",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
            )
        }

        item {
            ProfileCard(
                companyName = ui.companyName,
                subtitle = profileSubtitle(ui),
                role = ui.role,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Spacer(Modifier.height(20.dp))
        }

        moreSection("Needs your action") {
            MoreRow(
                icon = Icons.Filled.Check,
                iconTint = Color.White,
                iconBackground = NobleEmerald,
                title = MoreDestination.PaymentSignOff.label,
                subtitle = signOffSubtitle(ui),
                badge = ui.signOffCount,
                badgeColor = NobleWarn,
                onClick = { onSelect(MoreDestination.PaymentSignOff) },
            )
            MoreRow(
                icon = Icons.Filled.Draw,
                iconTint = Color.White,
                iconBackground = NobleEmerald,
                title = MoreDestination.ConfirmPayments.label,
                subtitle = confirmSubtitle(ui),
                badge = ui.confirmCount,
                badgeColor = NobleWarn,
                onClick = { onSelect(MoreDestination.ConfirmPayments) },
            )
            MoreRow(
                icon = Icons.Filled.Description,
                iconTint = Color.White,
                iconBackground = NobleEmerald,
                title = MoreDestination.JournalBooking.label,
                subtitle = journalSubtitle(ui),
                badge = ui.openJournalCount,
                badgeColor = NobleAmber,
                onClick = { onSelect(MoreDestination.JournalBooking) },
            )
        }

        moreSection("Money") {
            MoreRow(
                icon = Icons.Filled.ArrowUpward,
                iconTint = NobleEmerald,
                iconBackground = NobleEmeraldSoft,
                title = MoreDestination.Payables.label,
                subtitle = "Bills & vendor payments",
                onClick = { onSelect(MoreDestination.Payables) },
            )
            MoreRow(
                icon = Icons.Filled.BarChart,
                iconTint = NobleEmerald,
                iconBackground = NobleEmeraldSoft,
                title = MoreDestination.OperatingStatement.label,
                subtitle = "Actual against budget",
                onClick = { onSelect(MoreDestination.OperatingStatement) },
            )
            MoreRow(
                icon = Icons.Filled.AccountBalance,
                iconTint = NobleEmerald,
                iconBackground = NobleEmeraldSoft,
                title = MoreDestination.FundPosition.label,
                subtitle = "Balances against board targets",
                onClick = { onSelect(MoreDestination.FundPosition) },
            )
            MoreRow(
                icon = Icons.Filled.ArrowDownward,
                iconTint = NobleEmerald,
                iconBackground = NobleEmeraldSoft,
                title = MoreDestination.Receivables.label,
                subtitle = "Customer invoices",
                onClick = { onSelect(MoreDestination.Receivables) },
            )
            MoreRow(
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                iconTint = NobleEmerald,
                iconBackground = NobleEmeraldSoft,
                title = MoreDestination.Banking.label,
                subtitle = "Accounts connected via Plaid",
                onClick = { onSelect(MoreDestination.Banking) },
            )
        }

        moreSection("Planning") {
            MoreRow(
                icon = Icons.Filled.PieChart,
                iconTint = NobleEmerald,
                iconBackground = NobleEmeraldSoft,
                title = MoreDestination.Budget.label,
                subtitle = "Actuals vs plan, variance & forecast",
                onClick = { onSelect(MoreDestination.Budget) },
            )
        }

        moreSection("Ledger") {
            MoreRow(
                icon = Icons.Filled.Description,
                iconTint = NobleSlate,
                iconBackground = MaterialTheme.colorScheme.surfaceVariant,
                title = MoreDestination.Journals.label,
                subtitle = "Browse, create & manage entries",
                onClick = { onSelect(MoreDestination.Journals) },
            )
            MoreRow(
                icon = Icons.AutoMirrored.Filled.ListAlt,
                iconTint = NobleSlate,
                iconBackground = MaterialTheme.colorScheme.surfaceVariant,
                title = MoreDestination.Accounts.label,
                subtitle = "GL accounts & balances",
                onClick = { onSelect(MoreDestination.Accounts) },
            )
        }

        moreSection("Assistant") {
            MoreRow(
                icon = Icons.Filled.AutoAwesome,
                iconTint = NobleSlate,
                iconBackground = MaterialTheme.colorScheme.surfaceVariant,
                title = "AI Assistant",
                subtitle = "Ask about your books",
                onClick = { showAssistant = true },
            )
        }

        moreSection("Account") {
            MoreRow(
                icon = Icons.Filled.Settings,
                iconTint = NobleSlate,
                iconBackground = MaterialTheme.colorScheme.surfaceVariant,
                title = MoreDestination.Settings.label,
                subtitle = "Security, biometrics, log out",
                onClick = { onSelect(MoreDestination.Settings) },
            )
        }

        item {
            Text(
                "Noble Ledger · $APP_VERSION",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp),
            )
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
                    onSelect(it)
                },
            )
        }
    }
}

private val APP_VERSION = "v${BuildConfig.VERSION_NAME}.${BuildConfig.VERSION_CODE}"

private fun profileSubtitle(ui: MoreUiState): String {
    val name = ui.userName.ifEmpty { ui.userEmail }
    val title = ui.title
    return if (!title.isNullOrEmpty()) "$name · $title" else name
}

private fun signOffSubtitle(ui: MoreUiState): String = when (ui.signOffCount) {
    null -> "Approve vendor bills"
    0 -> "Nothing awaiting approval"
    else -> "${currencyFormat(ui.signOffAmount)} awaiting approval"
}

private fun confirmSubtitle(ui: MoreUiState): String = when (ui.confirmCount) {
    null -> "Post payments raised on the web"
    0 -> "Nothing awaiting confirmation"
    else -> "${currencyFormat(ui.confirmAmount)} awaiting confirmation"
}

private fun journalSubtitle(ui: MoreUiState): String {
    val count = ui.openJournalCount ?: return "Close & book journal entries"
    if (count == 0) return "All entries booked"
    val entries = if (count == 1) "1 open entry" else "$count open entries"
    return "$entries · ${currencyFormat(ui.openJournalAmount)}"
}

/** A titled group of rows, rendered as one inset card like the iOS list. */
private fun androidx.compose.foundation.lazy.LazyListScope.moreSection(
    title: String,
    rows: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    item {
        SectionLabel(title, Modifier.padding(start = 20.dp, bottom = 6.dp))
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(content = rows)
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun ProfileCard(
    companyName: String,
    subtitle: String,
    role: String?,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = NobleSlateInk,
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .border(1.5.dp, NobleSlate, RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_noble_crown),
                    contentDescription = null,
                    tint = NobleEmeraldOnDark,
                    modifier = Modifier.size(27.dp),
                )
            }

            Column(Modifier.weight(1f)) {
                Text(
                    companyName.ifEmpty { "Noble Ledger" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = NobleSlateMuted,
                    maxLines = 1,
                )
            }

            if (!role.isNullOrEmpty()) {
                Surface(shape = CircleShape, color = NobleEmerald.copy(alpha = 0.35f)) {
                    Text(
                        role.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp,
                        color = NobleEmeraldOnDark,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MoreRow(
    icon: ImageVector,
    iconTint: Color,
    iconBackground: Color,
    title: String,
    subtitle: String? = null,
    badge: Int? = null,
    badgeColor: Color = NobleWarn,
    onClick: () -> Unit,
) {
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier
                    .size(30.dp)
                    .background(iconBackground, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(17.dp))
            }

            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }

            if (badge != null && badge > 0) {
                Surface(shape = CircleShape, color = badgeColor) {
                    Text(
                        badge.toString(),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
                Spacer(Modifier.width(2.dp))
            }
        }
        HorizontalDivider(
            Modifier.padding(start = 56.dp),
            color = MaterialTheme.colorScheme.outlineVariant,
        )
    }
}
