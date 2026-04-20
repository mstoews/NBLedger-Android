package com.nobleledger.mobile.util

import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/**
 * Formats a Double as currency. Mirrors Swift's
 *   `.currency(code: account.isoCurrencyCode ?? "USD")`
 *
 * Unknown ISO codes fall back to USD.
 */
fun currencyFormat(amount: Double, isoCode: String? = null): String {
    val fmt = NumberFormat.getCurrencyInstance(Locale.getDefault())
    runCatching {
        fmt.currency = Currency.getInstance(isoCode ?: "USD")
    }.onFailure {
        fmt.currency = Currency.getInstance("USD")
    }
    return fmt.format(amount)
}
