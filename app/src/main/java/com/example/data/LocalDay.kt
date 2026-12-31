package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * API 24-safe local calendar day representation backed by java.util.Calendar.
 * Avoids requiring java.time desugaring while keeping date math reliable across DST and midnight.
 */
data class LocalDay(
    val year: Int,
    val month: Int, // 1..12
    val dayOfMonth: Int, // 1..31
) {
    val isoKey: String
        get() = String.format(Locale.US, "%04d-%02d-%02d", year, month, dayOfMonth)

    fun toCalendar(): Calendar {
        return Calendar.getInstance().apply {
            clear()
            set(year, month - 1, dayOfMonth, 12, 0, 0) // Noon avoids DST boundary shifts when adding days
        }
    }

    fun plusDays(days: Int): LocalDay {
        val cal = toCalendar()
        cal.add(Calendar.DAY_OF_MONTH, days)
        return fromCalendar(cal)
    }

    fun weekdayShortLabel(locale: Locale = Locale.getDefault()): String {
        val formatter = SimpleDateFormat("EEE", locale)
        return formatter.format(toCalendar().time)
    }

    fun fullDisplayLabel(locale: Locale = Locale.getDefault()): String {
        val formatter = SimpleDateFormat("EEEE, MMM d", locale)
        return formatter.format(toCalendar().time)
    }

    fun shortDisplayLabel(locale: Locale = Locale.getDefault()): String {
        val formatter = SimpleDateFormat("EEE, MMM d", locale)
        return formatter.format(toCalendar().time)
    }

    fun dayNumberLabel(): String = dayOfMonth.toString()

    companion object {
        fun today(nowMillis: Long = System.currentTimeMillis()): LocalDay {
            val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
            return fromCalendar(cal)
        }

        fun fromCalendar(calendar: Calendar): LocalDay {
            return LocalDay(
                year = calendar.get(Calendar.YEAR),
                month = calendar.get(Calendar.MONTH) + 1,
                dayOfMonth = calendar.get(Calendar.DAY_OF_MONTH),
            )
        }

        fun fromIsoKey(isoKey: String): LocalDay? {
            val parts = isoKey.split("-")
            if (parts.size != 3) return null
            val year = parts[0].toIntOrNull() ?: return null
            val month = parts[1].toIntOrNull() ?: return null
            val day = parts[2].toIntOrNull() ?: return null
            if (month !in 1..12 || day !in 1..31) return null
            return LocalDay(year, month, day)
        }

        /**
         * Returns exactly 7 local calendar days ordered from oldest (today - 6) to today.
         */
        fun lastSevenDays(endDay: LocalDay): List<LocalDay> {
            return (-6..0).map { offset -> endDay.plusDays(offset) }
        }

        /**
         * Calculates milliseconds from nowMillis until the next local midnight (00:00:00.000).
         */
        fun millisUntilNextMidnight(nowMillis: Long = System.currentTimeMillis()): Long {
            val nextMidnight = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return (nextMidnight.timeInMillis - nowMillis).coerceAtLeast(1_000L)
        }
    }
}
