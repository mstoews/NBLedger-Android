package com.nobleledger.mobile.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nobleledger.mobile.BuildConfig
import com.nobleledger.mobile.ui.banking.LaunchPlaidLinkWhenReady
import com.nobleledger.mobile.ui.banking.rememberPlaidLinkLauncher
import com.nobleledger.mobile.ui.common.ConfirmDialog
import com.nobleledger.mobile.ui.common.DetailRow
import com.nobleledger.mobile.ui.common.NobleCard
import com.nobleledger.mobile.ui.common.SectionLabel
import com.nobleledger.mobile.ui.common.SuccessPill
import com.nobleledger.mobile.ui.theme.NobleEmerald
import com.nobleledger.mobile.ui.theme.NobleWarn

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onLogout: () -> Unit,
    vm: SettingsViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var confirmLogout by remember { mutableStateOf(false) }

    val plaidLauncher = rememberPlaidLinkLauncher(
        onSuccess = vm::exchangePublicToken,
        onExit = vm::onLinkExit,
    )
    LaunchPlaidLinkWhenReady(ui.linkToken, plaidLauncher, vm::onLinkLaunched)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SectionLabel("Account", Modifier.padding(top = 8.dp, start = 4.dp))
            NobleCard(padding = 14.dp) {
                DetailRow("Name", ui.userName)
                DetailRow("Email", ui.userEmail)
                if (ui.companyName.isNotEmpty()) DetailRow("Company", ui.companyName)
                if (ui.role != null || ui.title != null) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Role",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        ui.title?.takeIf { it.isNotEmpty() }?.let {
                            Text(it, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.size(8.dp))
                        }
                        ui.role?.takeIf { it.isNotEmpty() }?.let { SuccessPill(it.uppercase()) }
                    }
                }
            }

            SectionLabel("Security", Modifier.padding(top = 12.dp, start = 4.dp))
            NobleCard(padding = 4.dp) {
                ToggleRow(
                    icon = { Icon(Icons.Filled.Fingerprint, contentDescription = null) },
                    label = "Biometric unlock",
                    checked = ui.biometricEnabled,
                    onCheckedChange = vm::setBiometricEnabled,
                )
                HorizontalDivider(Modifier.padding(start = 52.dp))
                ToggleRow(
                    icon = { Icon(Icons.Filled.DarkMode, contentDescription = null) },
                    label = "Dark appearance",
                    checked = ui.darkAppearance,
                    onCheckedChange = vm::setDarkAppearance,
                )
            }

            SectionLabel("Banking", Modifier.padding(top = 12.dp, start = 4.dp))
            NobleCard(padding = 4.dp) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = vm::connectBank,
                        enabled = !ui.isLinkingBank,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            Icons.Filled.AccountBalance,
                            contentDescription = null,
                            tint = NobleEmerald,
                            modifier = Modifier.size(18.dp),
                        )
                        Text("  Connect a bank account", color = NobleEmerald)
                        Spacer(Modifier.weight(1f))
                    }
                    if (ui.isLinkingBank) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                ui.bankMessage?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = NobleEmerald,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
                ui.bankError?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = NobleWarn,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            NobleCard(padding = 4.dp) {
                TextButton(
                    onClick = { confirmLogout = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Log Out", color = NobleWarn)
                }
            }

            Text(
                "Noble Ledger · v${BuildConfig.VERSION_NAME}.${BuildConfig.VERSION_CODE}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp),
            )
        }
    }

    if (confirmLogout) {
        ConfirmDialog(
            title = "Are you sure you want to log out?",
            confirmLabel = "Log Out",
            isDestructive = true,
            onConfirm = {
                confirmLogout = false
                onLogout()
            },
            onDismiss = { confirmLogout = false },
        )
    }
}

@Composable
private fun ToggleRow(
    icon: @Composable () -> Unit,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        icon()
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
