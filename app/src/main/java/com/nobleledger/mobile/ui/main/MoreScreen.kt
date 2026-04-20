package com.nobleledger.mobile.ui.main

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector

enum class MoreDestination(val label: String, val icon: ImageVector) {
    Payables("Payables", Icons.Filled.ShoppingCart),
    Banking("Banking", Icons.Filled.AccountBalanceWallet),
    Receivables("Receivables", Icons.Filled.Inventory),
    Settings("Settings", Icons.Filled.Settings),
}

@Composable
fun MoreScreen(onSelect: (MoreDestination) -> Unit) {
    LazyColumn(Modifier.fillMaxSize()) {
        items(MoreDestination.entries) { dest ->
            ListItem(
                headlineContent = { Text(dest.label) },
                leadingContent = { Icon(dest.icon, contentDescription = null) },
                trailingContent = {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                },
                modifier = Modifier.clickable { onSelect(dest) },
            )
            HorizontalDivider()
        }
    }
}
