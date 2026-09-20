package com.nobleledger.mobile.ui.main

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.nobleledger.mobile.ui.accounts.AccountsScreen
import com.nobleledger.mobile.ui.banking.BankingScreen
import com.nobleledger.mobile.ui.budget.BudgetScreen
import com.nobleledger.mobile.ui.journals.JournalBookingScreen
import com.nobleledger.mobile.ui.journals.JournalsScreen
import com.nobleledger.mobile.ui.payables.PayablesScreen
import com.nobleledger.mobile.ui.payments.PaymentConfirmationScreen
import com.nobleledger.mobile.ui.receivables.ReceivablesScreen
import com.nobleledger.mobile.ui.reports.FundPositionScreen
import com.nobleledger.mobile.ui.reports.OperatingStatementScreen
import com.nobleledger.mobile.ui.settings.SettingsScreen
import com.nobleledger.mobile.ui.signoff.PaymentSignOffScreen

private const val HUB = "more_hub"

/**
 * The More tab's own back stack. Nested inside [MainScaffold] so the tab bar
 * stays put while a destination is pushed, which is how the iOS
 * `NavigationStack` inside the tab behaves.
 */
@Composable
fun MoreNavHost(
    navController: NavHostController,
    captureBanner: String?,
    onCaptureBannerShown: () -> Unit,
    onLogout: () -> Unit,
) {
    val back: () -> Unit = { navController.popBackStack() }

    NavHost(navController = navController, startDestination = HUB) {
        composable(HUB) {
            MoreScreen(onSelect = { navController.navigate(it.route) { launchSingleTop = true } })
        }
        composable(MoreDestination.PaymentSignOff.route) { PaymentSignOffScreen(onBack = back) }
        composable(MoreDestination.ConfirmPayments.route) { PaymentConfirmationScreen(onBack = back) }
        composable(MoreDestination.JournalBooking.route) {
            JournalBookingScreen(
                onBack = back,
                banner = captureBanner,
                onBannerShown = onCaptureBannerShown,
            )
        }
        composable(MoreDestination.Payables.route) { PayablesScreen(onBack = back) }
        composable(MoreDestination.OperatingStatement.route) { OperatingStatementScreen(onBack = back) }
        composable(MoreDestination.FundPosition.route) { FundPositionScreen(onBack = back) }
        composable(MoreDestination.Receivables.route) { ReceivablesScreen(onBack = back) }
        composable(MoreDestination.Banking.route) { BankingScreen(onBack = back) }
        composable(MoreDestination.Budget.route) { BudgetScreen(onBack = back) }
        composable(MoreDestination.Journals.route) { JournalsScreen(onBack = back) }
        composable(MoreDestination.Accounts.route) { AccountsScreen(onBack = back) }
        composable(MoreDestination.Settings.route) {
            SettingsScreen(onBack = back, onLogout = onLogout)
        }
    }
}
