package com.rupayflow.app.util

import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object CurrencyFormatter {
    private val indianLocale = Locale("en", "IN")

    fun formatInr(paise: Long, showDecimals: Boolean = false, signed: Boolean = false): String {
        val isNegative = paise < 0L
        val absPaise = kotlin.math.abs(paise)
        val rupees = absPaise / 100.0
        val fmt = NumberFormat.getCurrencyInstance(indianLocale).apply {
            minimumFractionDigits = if (showDecimals || (absPaise % 100L != 0L)) 2 else 0
            maximumFractionDigits = if (showDecimals || (absPaise % 100L != 0L)) 2 else 0
        }
        val formatted = fmt.format(rupees)
        return when {
            isNegative -> "-$formatted"
            signed && paise > 0L -> "+$formatted"
            else -> formatted
        }
    }

    fun formatCompactInr(paise: Long): String {
        val rupees = kotlin.math.abs(paise) / 100.0
        val prefix = if (paise < 0L) "-₹" else "₹"
        return when {
            rupees >= 10_000_000 -> "${prefix}${String.format(Locale.US, "%.1fCr", rupees / 10_000_000)}"
            rupees >= 100_000 -> "${prefix}${String.format(Locale.US, "%.1fL", rupees / 100_000)}"
            rupees >= 1_000 -> "${prefix}${String.format(Locale.US, "%.1fk", rupees / 1_000)}"
            else -> "${prefix}${rupees.toLong()}"
        }
    }
}

object DateFormatter {
    private val timeFmt = DateTimeFormatter.ofPattern("hh:mm a", Locale.US)
    private val dateHeaderFmt = DateTimeFormatter.ofPattern("EEE, dd MMM", Locale.US)
    private val fullDateFmt = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a", Locale.US)
    private val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)
    private val shortMonthFmt = DateTimeFormatter.ofPattern("MMM", Locale.US)

    fun formatTime(timestamp: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(timestamp).atZone(zoneId).format(timeFmt)

    fun formatFull(timestamp: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(timestamp).atZone(zoneId).format(fullDateFmt)

    fun formatDayHeader(timestamp: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val date = Instant.ofEpochMilli(timestamp).atZone(zoneId).toLocalDate()
        val today = LocalDate.now(zoneId)
        return when (date) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            else -> date.format(dateHeaderFmt)
        }
    }

    fun formatMonth(yearMonth: YearMonth): String = yearMonth.format(monthFmt)

    fun formatShortMonth(monthKey: String): String =
        runCatching { YearMonth.parse(monthKey).format(shortMonthFmt) }.getOrDefault(monthKey)

    fun dayKey(timestamp: Long, zoneId: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(timestamp).atZone(zoneId).toLocalDate()
}
