package com.nobleledger.mobile.util

import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.FormatStyle
import java.util.Currency
import java.util.Locale

/**
 * Formats a Double as currency with the user's locale conventions but an
 * explicit currency. Unknown ISO codes fall back to USD rather than throwing.
 */
fun currencyFormat(amount: Double, isoCode: String? = null): String {
    val format = NumberFormat.getCurrencyInstance(Locale.getDefault())
    format.currency = runCatching { Currency.getInstance(isoCode ?: "USD") }
        .getOrElse { Currency.getInstance("USD") }
    return format.format(amount)
}

/** A signed amount with an explicit leading sign, for money-in/money-out rows. */
fun signedCurrency(amount: Double, isMoneyIn: Boolean, isoCode: String? = null): String {
    val sign = if (isMoneyIn) "+" else "–"
    return sign + currencyFormat(kotlin.math.abs(amount), isoCode)
}

private val shortDate: DateTimeFormatter =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault())

private val shortDateTime: DateTimeFormatter =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withLocale(Locale.getDefault())

/**
 * Renders a server date for display. The API mixes bare `yyyy-MM-dd` dates
 * with RFC3339 timestamps, so both are accepted; anything else is passed
 * through untouched rather than replaced with a guess.
 */
fun formatDate(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    parseServerDate(raw)?.let { return it.format(shortDate) }
    return raw
}

/**
 * Renders an RFC3339 timestamp. Go marshals `time.Time` WITH fractional
 * seconds, which a strict second-precision parser rejects, so this accepts
 * both spellings.
 */
fun formatTimestamp(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    return runCatching {
        OffsetDateTime.parse(raw, DateTimeFormatter.ISO_OFFSET_DATE_TIME)
            .atZoneSameInstant(ZoneId.systemDefault())
            .format(shortDateTime)
    }.getOrElse {
        runCatching {
            Instant.parse(raw).atZone(ZoneId.systemDefault()).format(shortDateTime)
        }.getOrElse { raw }
    }
}

/** The date part of a server value, for sorting and date arithmetic. */
fun parseServerDate(raw: String?): LocalDate? {
    if (raw.isNullOrBlank()) return null
    return try {
        LocalDate.parse(raw.take(10))
    } catch (_: DateTimeParseException) {
        null
    }
}

/** RFC3339 midnight UTC, the shape `create_bill` expects for its dates. */
fun LocalDate.toRfc3339Midnight(): String = "${this}T00:00:00Z"
