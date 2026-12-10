package com.eolentislabs.eolent.rates.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.MonthDay

/**
 * The days TARGET is open (hub docs/prd/rates.md, IQ2): weekdays except 1 January, Good Friday, Easter Monday, 1 May and
 * 25 and 26 December.
 */
public object TargetDays {
    /** The name of the application calendar the module registers. */
    public const val CALENDAR: String = "targetDays"

    private val FIXED = setOf(MonthDay.of(1, 1), MonthDay.of(5, 1), MonthDay.of(12, 25), MonthDay.of(12, 26))

    public fun isOpen(date: LocalDate): Boolean {
        if (date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY) return false
        if (MonthDay.from(date) in FIXED) return false
        val easter = easterSunday(date.year)
        return date != easter.minusDays(2) && date != easter.plusDays(1)
    }

    // The anonymous Gregorian computus (Meeus, Jones, Butcher).
    @Suppress("MagicNumber")
    private fun easterSunday(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = (h + l - 7 * m + 114) % 31 + 1
        return LocalDate.of(year, month, day)
    }
}
