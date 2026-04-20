package com.nobleledger.mobile.ui.dashboard

import androidx.compose.ui.graphics.Color
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

internal val DashDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

internal fun parseDate(s: String?): LocalDate? =
    s?.let { runCatching { LocalDate.parse(it, DashDateFormatter) }.getOrNull() }

/** Days from [dateString] to [reference]. Positive = past (overdue). Null if unparseable. */
internal fun daysBetween(dateString: String?, reference: LocalDate = LocalDate.now()): Long? {
    val date = parseDate(dateString) ?: return null
    return ChronoUnit.DAYS.between(date, reference)
}

data class AgingBucket(
    val label: String,
    val amount: Double,
    val count: Int,
    val color: Color,
)

internal fun computeAgingBuckets(
    items: List<Pair<String?, Double>>,
): List<AgingBucket> {
    var current = 0.0 to 0
    var d1to30 = 0.0 to 0
    var d31to60 = 0.0 to 0
    var d61to90 = 0.0 to 0
    var d90plus = 0.0 to 0

    items.forEach { (dueDate, amount) ->
        val days = daysBetween(dueDate)
        when {
            days == null || days <= 0L -> current = (current.first + amount) to (current.second + 1)
            days in 1L..30L -> d1to30 = (d1to30.first + amount) to (d1to30.second + 1)
            days in 31L..60L -> d31to60 = (d31to60.first + amount) to (d31to60.second + 1)
            days in 61L..90L -> d61to90 = (d61to90.first + amount) to (d61to90.second + 1)
            else -> d90plus = (d90plus.first + amount) to (d90plus.second + 1)
        }
    }
    return listOf(
        AgingBucket("Current", current.first, current.second, Color(0xFF2E7D32)),
        AgingBucket("1-30", d1to30.first, d1to30.second, Color(0xFFFBC02D)),
        AgingBucket("31-60", d31to60.first, d31to60.second, Color(0xFFEF6C00)),
        AgingBucket("61-90", d61to90.first, d61to90.second, Color(0xFFFF6633)),
        AgingBucket("90+", d90plus.first, d90plus.second, Color(0xFFC62828)),
    )
}

internal val MonthAbbreviations = listOf(
    "", "Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
)
