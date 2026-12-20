package com.example.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Timezone-safe calendar day utilities compatible with Android API 24+
 * without requiring core library desugaring.
 */
object EpochDayHelper {
    private const val MILLIS_PER_DAY = 86_400_000L

    fun todayEpochDay(timeZone: TimeZone = TimeZone.getDefault()): Long {
        val cal = Calendar.getInstance(timeZone)
        return toEpochDay(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }

    fun millisToEpochDay(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val cal = Calendar.getInstance(timeZone)
        cal.timeInMillis = millis
        return toEpochDay(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }

    /**
     * Exact civil date to epoch day (days since 1970-01-01) using Howard Hinnant's algorithm.
     * Immune to DST transitions and timezone offset bugs.
     */
    fun toEpochDay(year: Int, month1to12: Int, dayOfMonth: Int): Long {
        val y = year - if (month1to12 <= 2) 1 else 0
        val era = (if (y >= 0) y else y - 399) / 400
        val yoe = (y - era * 400).toLong()
        val m = month1to12.toLong()
        val d = dayOfMonth.toLong()
        val doy = (153L * (m + if (m > 2) -3 else 9) + 2L) / 5L + d - 1L
        val doe = yoe * 365L + yoe / 4L - yoe / 100L + doy
        return era * 146097L + doe - 719468L
    }

    fun fromEpochDay(epochDay: Long): Triple<Int, Int, Int> {
        val z = epochDay + 719468L
        val era = (if (z >= 0) z else z - 146096L) / 146097L
        val doe = (z - era * 146097L)
        val yoe = (doe - doe / 1460L + doe / 36524L - doe / 146096L) / 365L
        val y = yoe + era * 400L
        val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
        val mp = (5L * doy + 2L) / 153L
        val d = doy - (153L * mp + 2L) / 5L + 1L
        val m = mp + if (mp < 10L) 3L else -9L
        val finalY = y + if (m <= 2L) 1L else 0L
        return Triple(finalY.toInt(), m.toInt(), d.toInt())
    }

    fun epochDayToLocalMidnightMillis(epochDay: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val (y, m, d) = fromEpochDay(epochDay)
        return Calendar.getInstance(timeZone).apply {
            clear()
            set(y, m - 1, d, 0, 0, 0)
        }.timeInMillis
    }

    /**
     * Converts DatePicker UTC midnight millis to civil epoch day safely.
     */
    fun utcPickerMillisToEpochDay(utcMillis: Long): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.timeInMillis = utcMillis
        return toEpochDay(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }

    fun epochDayToUtcPickerMillis(epochDay: Long): Long = epochDay * MILLIS_PER_DAY

    fun formatDate(epochDay: Long, pattern: String = "EEE, dd MMM yyyy"): String {
        val millis = epochDayToLocalMidnightMillis(epochDay)
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(millis))
    }

    fun formatShortDate(epochDay: Long): String = formatDate(epochDay, "dd MMM")

    fun formatMonthYear(year: Int, month1to12: Int): String {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month1to12 - 1, 1, 12, 0, 0)
        }
        return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    }

    fun formatTimeOfDay(hour: Int, minute: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
        }
        return SimpleDateFormat("h:mm a", Locale.getDefault()).format(cal.time)
    }

    fun formatTimestampTime(millis: Long): String =
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(millis))

    fun daysInMonth(year: Int, month1to12: Int): Int {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month1to12 - 1, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    /** 0 = Monday .. 6 = Sunday */
    fun firstDayOfWeekIndexMondayStart(year: Int, month1to12: Int): Int {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month1to12 - 1, 1)
        }
        val day = cal.get(Calendar.DAY_OF_WEEK) // Sun=1, Mon=2..Sat=7
        return (day + 5) % 7
    }

    fun dayOfWeekShort(epochDay: Long): String = formatDate(epochDay, "EEE").take(3)

    fun greetingForHour(hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): String =
        when (hourOfDay) {
            in 4..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Late night study"
        }

    fun defaultAcademicSession(): String {
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return if (month >= 4) "$year–${(year + 1) % 100}" else "${year - 1}–${year % 100}"
    }
}
