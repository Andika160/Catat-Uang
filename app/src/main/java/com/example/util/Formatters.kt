package com.example.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Formatters {
    private val indonesiaLocale = Locale.Builder().setLanguage("id").setRegion("ID").build()

    private val rupiahFormatSymbols = DecimalFormatSymbols(indonesiaLocale).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }

    private val integerFormatter = DecimalFormat("#,##0", rupiahFormatSymbols)

    fun formatRupiah(amount: Long): String {
        val absValue = kotlin.math.abs(amount)
        val formatted = integerFormatter.format(absValue)
        return if (amount < 0) "-Rp $formatted" else "Rp $formatted"
    }

    fun formatRupiahInput(amount: Long): String {
        if (amount <= 0L) return ""
        return integerFormatter.format(amount)
    }

    fun formatRupiahCompact(amount: Long): String {
        return when {
            amount >= 1_000_000L -> {
                val millions = amount / 1_000_000.0
                if (millions % 1.0 == 0.0) {
                    "Rp ${millions.toInt()} jt"
                } else {
                    String.format(indonesiaLocale, "Rp %.1f jt", millions)
                }
            }
            amount >= 1_000L -> "${amount / 1_000L} rb"
            else -> "Rp $amount"
        }
    }

    fun todayDateKey(): String = formatCalendarAsKey(Calendar.getInstance())

    fun yesterdayDateKey(): String = shiftDateKey(todayDateKey(), -1)

    fun currentMonthPrefix(): String = todayDateKey().take(7)

    fun shiftDateKey(dateKey: String, deltaDays: Int): String {
        val cal = parseDateKeyToCalendar(dateKey)
        cal.add(Calendar.DAY_OF_MONTH, deltaDays)
        return formatCalendarAsKey(cal)
    }

    fun lastNDaysKeys(days: Int): List<String> {
        val today = todayDateKey()
        return (days - 1 downTo 0).map { offset ->
            shiftDateKey(today, -offset)
        }
    }

    fun formatDateKeyLabel(dateKey: String): String {
        val today = todayDateKey()
        val yesterday = yesterdayDateKey()
        val cal = parseDateKeyToCalendar(dateKey)
        val shortDate = SimpleDateFormat("d MMM", indonesiaLocale).format(cal.time)
        val fullDay = SimpleDateFormat("EEE, d MMM", indonesiaLocale).format(cal.time)
        return when (dateKey) {
            today -> "Hari Ini, $shortDate"
            yesterday -> "Kemarin, $shortDate"
            else -> fullDay
        }
    }

    fun formatShortDayLabel(dateKey: String): String {
        val cal = parseDateKeyToCalendar(dateKey)
        return SimpleDateFormat("EEE", indonesiaLocale).format(cal.time).take(3)
    }

    fun formatMonthLabel(): String {
        val formatter = SimpleDateFormat("MMMM yyyy", indonesiaLocale)
        return formatter.format(Date())
    }

    fun formatTimeFromDate(date: Date?): String {
        if (date == null) return ""
        return SimpleDateFormat("HH:mm", indonesiaLocale).format(date)
    }

    fun formatClockTime(hour: Int, minute: Int): String {
        return String.format(indonesiaLocale, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))
    }

    data class DateRangeCycle(
        val startDateKey: String,
        val endDateKey: String,
        val label: String
    )

    /**
     * Computes the active budget cycle date range [startDateKey..endDateKey] for a given payday start day (1..28)
     * and offset (0 = current cycle, -1 = previous cycle, etc.).
     */
    fun cycleRangeForPayday(
        paydayStartDay: Int,
        cycleOffset: Int = 0,
        todayKey: String = todayDateKey()
    ): DateRangeCycle {
        val safePayday = paydayStartDay.coerceIn(1, 28)
        if (safePayday == 1) {
            return calendarMonthRange(cycleOffset, todayKey)
        }
        val todayCal = parseDateKeyToCalendar(todayKey)
        val dayOfMonth = todayCal.get(Calendar.DAY_OF_MONTH)

        val startCal = (todayCal.clone() as Calendar).apply {
            if (dayOfMonth < safePayday) {
                add(Calendar.MONTH, -1)
            }
            add(Calendar.MONTH, cycleOffset)
            set(Calendar.DAY_OF_MONTH, safePayday.coerceAtMost(getActualMaximum(Calendar.DAY_OF_MONTH)))
        }
        val endCal = (startCal.clone() as Calendar).apply {
            add(Calendar.MONTH, 1)
            add(Calendar.DAY_OF_MONTH, -1)
        }
        val startKey = formatCalendarAsKey(startCal)
        val endKey = formatCalendarAsKey(endCal)
        val shortFmt = SimpleDateFormat("d MMM", indonesiaLocale)
        val yearFmt = SimpleDateFormat("yyyy", indonesiaLocale)
        val label = "${shortFmt.format(startCal.time)} – ${shortFmt.format(endCal.time)} ${yearFmt.format(endCal.time)}"
        return DateRangeCycle(startDateKey = startKey, endDateKey = endKey, label = label)
    }

    fun calendarMonthRange(
        monthOffset: Int = 0,
        todayKey: String = todayDateKey()
    ): DateRangeCycle {
        val cal = parseDateKeyToCalendar(todayKey)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.add(Calendar.MONTH, monthOffset)
        val startKey = formatCalendarAsKey(cal)
        val endCal = (cal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
        }
        val endKey = formatCalendarAsKey(endCal)
        val monthLabel = SimpleDateFormat("MMMM yyyy", indonesiaLocale).format(cal.time)
        return DateRangeCycle(startDateKey = startKey, endDateKey = endKey, label = monthLabel)
    }

    fun formatShortRangeLabel(startKey: String, endKey: String): String {
        val fmt = SimpleDateFormat("d MMM yy", indonesiaLocale)
        val s = parseDateKeyToCalendar(startKey).time
        val e = parseDateKeyToCalendar(endKey).time
        return "${fmt.format(s)} – ${fmt.format(e)}"
    }

    fun computeNextDueDateKey(
        currentDueDateKey: String,
        frequency: String,
        dayOfSchedule: Int
    ): String {
        val cal = parseDateKeyToCalendar(currentDueDateKey)
        if (frequency == "WEEKLY") {
            cal.add(Calendar.WEEK_OF_YEAR, 1)
            return formatCalendarAsKey(cal)
        }
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.add(Calendar.MONTH, 1)
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, dayOfSchedule.coerceIn(1, maxDay))
        return formatCalendarAsKey(cal)
    }

    fun computeInitialDueDateKey(
        frequency: String,
        dayOfSchedule: Int,
        todayKey: String = todayDateKey()
    ): String {
        val cal = parseDateKeyToCalendar(todayKey)
        if (frequency == "WEEKLY") {
            val targetIsoDay = dayOfSchedule.coerceIn(1, 7)
            val targetCalDay = if (targetIsoDay == 7) Calendar.SUNDAY else targetIsoDay + 1
            var diff = targetCalDay - cal.get(Calendar.DAY_OF_WEEK)
            if (diff < 0) diff += 7
            cal.add(Calendar.DAY_OF_MONTH, diff)
            return formatCalendarAsKey(cal)
        }
        val todayDay = cal.get(Calendar.DAY_OF_MONTH)
        val maxCurrentMonthDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val clampedDay = dayOfSchedule.coerceIn(1, maxCurrentMonthDay)
        if (clampedDay >= todayDay) {
            cal.set(Calendar.DAY_OF_MONTH, clampedDay)
            return formatCalendarAsKey(cal)
        }
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.add(Calendar.MONTH, 1)
        val maxNextMonthDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, dayOfSchedule.coerceIn(1, maxNextMonthDay))
        return formatCalendarAsKey(cal)
    }

    private fun formatCalendarAsKey(cal: Calendar): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    private fun parseDateKeyToCalendar(dateKey: String): Calendar {
        val cal = Calendar.getInstance()
        val parsed = runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(dateKey)
        }.getOrNull()
        if (parsed != null) {
            cal.time = parsed
        }
        return cal
    }
}
