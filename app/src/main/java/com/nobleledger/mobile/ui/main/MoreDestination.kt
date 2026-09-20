package com.nobleledger.mobile.ui.main

/**
 * Everything reachable from the More hub. Mirrors `MoreDestination` in
 * MoreView.swift — the AI assistant routes its bulk actions through these, and
 * so does the capture loop when it lands a new draft in the booking queue.
 */
enum class MoreDestination(val route: String, val label: String) {
    PaymentSignOff("payment_sign_off", "Payment Sign-Off"),
    ConfirmPayments("confirm_payments", "Confirm Payments"),
    JournalBooking("journal_booking", "Journal Booking"),
    Payables("payables", "Payables"),
    OperatingStatement("operating_statement", "Operating Statement"),
    FundPosition("fund_position", "Fund Position"),
    Receivables("receivables", "Receivables"),
    Banking("banking", "Banking"),
    Budget("budget", "Budget"),
    Journals("journals", "Journals"),
    Accounts("accounts", "Chart of Accounts"),
    Settings("settings", "Settings");

    companion object {
        fun fromRoute(route: String?): MoreDestination? =
            entries.firstOrNull { it.route == route }
    }
}
