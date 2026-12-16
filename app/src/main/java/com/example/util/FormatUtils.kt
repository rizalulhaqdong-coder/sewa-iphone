package com.example.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private val indonesianLocale = Locale("id", "ID")

fun formatRupiah(amount: Long): String {
    val formatter = NumberFormat.getNumberInstance(indonesianLocale)
    return "Rp ${formatter.format(amount)}"
}

fun formatDateTime(millis: Long): String {
    val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", indonesianLocale)
    return sdf.format(Date(millis))
}

fun formatShortDate(millis: Long): String {
    val sdf = SimpleDateFormat("dd MMM", indonesianLocale)
    return sdf.format(Date(millis))
}

fun formatTimeOnly(millis: Long): String {
    val sdf = SimpleDateFormat("HH:mm", indonesianLocale)
    return sdf.format(Date(millis))
}

fun formatDayName(millis: Long): String {
    val sdf = SimpleDateFormat("EEE", indonesianLocale)
    return sdf.format(Date(millis))
}

fun formatDayNumber(millis: Long): String {
    val sdf = SimpleDateFormat("dd", indonesianLocale)
    return sdf.format(Date(millis))
}

fun formatMonthYear(millis: Long): String {
    val sdf = SimpleDateFormat("MMMM yyyy", indonesianLocale)
    return sdf.format(Date(millis))
}

fun generateInvoiceNumber(nowMillis: Long = System.currentTimeMillis()): String {
    val datePart = SimpleDateFormat("yyMMdd-HHmm", Locale.US).format(Date(nowMillis))
    val suffix = (nowMillis % 100).toString().padStart(2, '0')
    return "SIE-$datePart$suffix"
}

data class CalendarDaySlot(
    val dayIndex: Int,
    val startOfDayMillis: Long,
    val endOfDayMillis: Long,
    val dayName: String,
    val dayNumber: String,
    val monthShort: String,
    val isToday: Boolean
)

fun buildNext30Days(): List<CalendarDaySlot> {
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val monthFmt = SimpleDateFormat("MMM", indonesianLocale)
    return (0 until 30).map { offset ->
        val dayStart = cal.timeInMillis
        val dayEnd = dayStart + 24L * 3600L * 1000L - 1L
        val slot = CalendarDaySlot(
            dayIndex = offset,
            startOfDayMillis = dayStart,
            endOfDayMillis = dayEnd,
            dayName = formatDayName(dayStart),
            dayNumber = formatDayNumber(dayStart),
            monthShort = monthFmt.format(Date(dayStart)),
            isToday = offset == 0
        )
        cal.add(Calendar.DAY_OF_YEAR, 1)
        slot
    }
}

fun startOfDayMillis(millis: Long): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
        sin(dLon / 2) * sin(dLon / 2)
    val c = 2 * atan2(sqrt(a), sqrt(1 - a))
    return r * c
}
