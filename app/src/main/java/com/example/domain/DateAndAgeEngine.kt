package com.example.domain

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

enum class ScheduleFrequency(val label: String) {
    WEEKLY("Weekly"),
    BIWEEKLY("Bi-Weekly"),
    MONTHLY("Monthly"),
    QUARTERLY("Quarterly"),
    YEARLY("Yearly"),
    CUSTOM_DAYS("Every N Days")
}

data class CalendarDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int    // 1..31
) : Comparable<CalendarDate> {

    override fun compareTo(other: CalendarDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return day.compareTo(other.day)
    }

    fun toIso(): String = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

    fun formatDisplay(): String {
        val monthShort = MONTH_NAMES_SHORT.getOrElse(month - 1) { "Jan" }
        return String.format(Locale.US, "%02d %s %04d", day, monthShort, year)
    }

    fun dayOfWeekIndex(): Int {
        // Sakamoto's algorithm: 0 = Sunday, 1 = Monday, ..., 6 = Saturday
        val t = intArrayOf(0, 3, 2, 5, 0, 3, 5, 1, 4, 6, 2, 4)
        var y = year
        if (month < 3) y -= 1
        return (y + y / 4 - y / 100 + y / 400 + t[month - 1] + day) % 7
    }

    fun dayOfWeekName(): String = DAY_NAMES[dayOfWeekIndex()]

    fun toEpochMillisUtc(): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month - 1, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun toLocalEpochMillis(): Long {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    companion object {
        private val MONTH_NAMES_SHORT = listOf(
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
        )
        private val DAY_NAMES = listOf(
            "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"
        )

        fun today(): CalendarDate {
            val cal = Calendar.getInstance()
            return CalendarDate(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH)
            )
        }

        fun fromIso(iso: String): CalendarDate? {
            val parts = iso.trim().split("-")
            if (parts.size != 3) return null
            val y = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            val d = parts[2].toIntOrNull() ?: return null
            if (m !in 1..12) return null
            val maxDay = daysInMonth(y, m)
            if (d !in 1..maxDay) return null
            return CalendarDate(y, m, d)
        }

        fun fromUtcEpochMillis(millis: Long): CalendarDate {
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                timeInMillis = millis
            }
            return CalendarDate(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH)
            )
        }

        fun fromLocalEpochMillis(millis: Long): CalendarDate {
            val cal = Calendar.getInstance().apply {
                timeInMillis = millis
            }
            return CalendarDate(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH)
            )
        }

        fun isLeapYear(year: Int): Boolean {
            return (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)
        }

        fun daysInMonth(year: Int, month: Int): Int {
            return when (month) {
                1, 3, 5, 7, 8, 10, 12 -> 31
                4, 6, 9, 11 -> 30
                2 -> if (isLeapYear(year)) 29 else 28
                else -> 30
            }
        }
    }
}

data class AgeBreakdown(
    val years: Int,
    val months: Int,
    val days: Int,
    val totalMonths: Long,
    val totalWeeks: Long,
    val totalDays: Long,
    val bornDayOfWeek: String,
    val nextBirthdayDate: CalendarDate,
    val daysUntilNextBirthday: Long
)

data class DateDifference(
    val years: Int,
    val months: Int,
    val days: Int,
    val totalDays: Long,
    val totalWeeks: Long,
    val remainderDays: Long,
    val businessDays: Long,
    val isReversed: Boolean
)

object DateAndAgeEngine {

    /**
     * Converts a Gregorian date to Rata Die (days since 0001-01-01) for exact day arithmetic.
     */
    fun toEpochDays(date: CalendarDate): Long {
        var y = date.year.toLong()
        var m = date.month.toLong()
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val era = if (y >= 0) y / 400 else (y - 399) / 400
        val yoe = y - era * 400
        val doy = (153 * (m - 3) + 2) / 5 + date.day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097 + doe - 719468
    }

    fun fromEpochDays(epochDays: Long): CalendarDate {
        val z = epochDays + 719468
        val era = if (z >= 0) z / 146097 else (z - 146096) / 146097
        val doe = z - era * 146097
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        var y = yoe + era * 400
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = doy - (153 * mp + 2) / 5 + 1
        val m = mp + if (mp < 10) 3 else -9
        if (m <= 2) y += 1
        return CalendarDate(y.toInt(), m.toInt(), d.toInt())
    }

    fun daysBetween(start: CalendarDate, end: CalendarDate): Long {
        return toEpochDays(end) - toEpochDays(start)
    }

    fun addDays(date: CalendarDate, days: Long): CalendarDate {
        return fromEpochDays(toEpochDays(date) + days)
    }

    fun addMonths(date: CalendarDate, months: Int): CalendarDate {
        val totalMonths = (date.year.toLong() * 12L) + (date.month - 1) + months
        val newYear = Math.floorDiv(totalMonths, 12L).toInt()
        val newMonth = (Math.floorMod(totalMonths, 12L) + 1L).toInt()
        val maxDay = CalendarDate.daysInMonth(newYear, newMonth)
        return CalendarDate(newYear, newMonth, date.day.coerceAtMost(maxDay))
    }

    fun addOffset(
        start: CalendarDate,
        years: Int = 0,
        months: Int = 0,
        weeks: Int = 0,
        days: Int = 0
    ): CalendarDate {
        val afterMonths = addMonths(start, years * 12 + months)
        return addDays(afterMonths, weeks.toLong() * 7L + days.toLong())
    }

    fun calculateDifference(start: CalendarDate, end: CalendarDate): DateDifference {
        val isReversed = end < start
        val earlier = if (isReversed) end else start
        val later = if (isReversed) start else end

        var years = later.year - earlier.year
        var months = later.month - earlier.month
        var days = later.day - earlier.day

        if (days < 0) {
            months -= 1
            val prevMonthDate = addMonths(CalendarDate(later.year, later.month, 1), -1)
            val daysInPrevMonth = CalendarDate.daysInMonth(prevMonthDate.year, prevMonthDate.month)
            days += daysInPrevMonth
        }
        if (months < 0) {
            years -= 1
            months += 12
        }

        val totalDays = daysBetween(earlier, later)
        val totalWeeks = totalDays / 7L
        val remainderDays = totalDays % 7L
        val businessDays = countBusinessDays(earlier, later)

        return DateDifference(
            years = years,
            months = months,
            days = days,
            totalDays = totalDays,
            totalWeeks = totalWeeks,
            remainderDays = remainderDays,
            businessDays = businessDays,
            isReversed = isReversed
        )
    }

    private fun countBusinessDays(earlier: CalendarDate, later: CalendarDate): Long {
        val total = daysBetween(earlier, later)
        if (total <= 0L) return 0L
        val fullWeeks = total / 7L
        var business = fullWeeks * 5L
        val extra = (total % 7L).toInt()
        val startDow = earlier.dayOfWeekIndex()
        for (i in 0 until extra) {
            val dow = (startDow + i) % 7
            if (dow in 1..5) business++
        }
        return business
    }

    fun calculateAge(birthDate: CalendarDate, asOfDate: CalendarDate): AgeBreakdown? {
        if (asOfDate < birthDate) return null
        val diff = calculateDifference(birthDate, asOfDate)
        val totalMonths = diff.years.toLong() * 12L + diff.months.toLong()

        var nextBdayYear = asOfDate.year
        var candidate = clampBirthday(nextBdayYear, birthDate.month, birthDate.day)
        if (candidate < asOfDate) {
            nextBdayYear += 1
            candidate = clampBirthday(nextBdayYear, birthDate.month, birthDate.day)
        }
        val daysUntil = daysBetween(asOfDate, candidate)

        return AgeBreakdown(
            years = diff.years,
            months = diff.months,
            days = diff.days,
            totalMonths = totalMonths,
            totalWeeks = diff.totalWeeks,
            totalDays = diff.totalDays,
            bornDayOfWeek = birthDate.dayOfWeekName(),
            nextBirthdayDate = candidate,
            daysUntilNextBirthday = daysUntil
        )
    }

    private fun clampBirthday(year: Int, month: Int, day: Int): CalendarDate {
        val maxDay = CalendarDate.daysInMonth(year, month)
        return CalendarDate(year, month, day.coerceAtMost(maxDay))
    }

    fun advanceDate(
        baseDate: CalendarDate,
        frequency: ScheduleFrequency,
        customIntervalDays: Int,
        stepIndex: Int = 1
    ): CalendarDate {
        return when (frequency) {
            ScheduleFrequency.WEEKLY -> addDays(baseDate, 7L * stepIndex)
            ScheduleFrequency.BIWEEKLY -> addDays(baseDate, 14L * stepIndex)
            ScheduleFrequency.MONTHLY -> addMonths(baseDate, stepIndex)
            ScheduleFrequency.QUARTERLY -> addMonths(baseDate, 3 * stepIndex)
            ScheduleFrequency.YEARLY -> addMonths(baseDate, 12 * stepIndex)
            ScheduleFrequency.CUSTOM_DAYS -> {
                val interval = abs(customIntervalDays).coerceAtLeast(1)
                addDays(baseDate, interval.toLong() * stepIndex)
            }
        }
    }

    fun generateRecurringSchedule(
        startDate: CalendarDate,
        frequency: ScheduleFrequency,
        customIntervalDays: Int,
        count: Int
    ): List<CalendarDate> {
        val safeCount = count.coerceIn(1, 60)
        return (0 until safeCount).map { idx ->
            advanceDate(startDate, frequency, customIntervalDays, idx)
        }
    }
}
