package com.iamsandeshk.calculator.engine

import java.time.DateTimeException
import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

object Dates {
    private val months = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
    private val full = listOf(
        "january", "february", "march", "april", "may", "june", "july",
        "august", "september", "october", "november", "december",
    )
    private val output = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

    fun show(date: LocalDate): String = date.format(output)

    /** Reads 14 Aug 2004, Aug 14 2004, 14/8/2004, 14-08-2004 and 2004-08-14. Day comes before month. */
    fun parse(text: String, today: LocalDate): LocalDate? {
        val t = text.trim().lowercase().replace(",", " ")
        when (t) {
            "today", "now" -> return today
            "tomorrow" -> return today.plusDays(1)
            "yesterday" -> return today.minusDays(1)
        }
        Regex("(\\d{4})-(\\d{1,2})-(\\d{1,2})").matchEntire(t)?.destructured?.let { (y, m, d) -> return of(y, m.toInt(), d) }
        Regex("(\\d{1,2})[/.-](\\d{1,2})[/.-](\\d{4})").matchEntire(t)?.destructured
            ?.let { (d, m, y) -> return of(y, m.toInt(), d) }
        Regex("(\\d{1,2})(?:st|nd|rd|th)?\\s+([a-z]+)\\s+(\\d{4})").matchEntire(t)?.destructured
            ?.let { (d, m, y) -> return month(m)?.let { of(y, it, d) } }
        Regex("([a-z]+)\\s+(\\d{1,2})(?:st|nd|rd|th)?\\s+(\\d{4})").matchEntire(t)?.destructured
            ?.let { (m, d, y) -> return month(m)?.let { of(y, it, d) } }
        return null
    }

    private fun month(s: String): Int? {
        val i = full.indexOf(s).takeIf { it >= 0 } ?: months.indexOf(if (s == "sept") "sep" else s)
        return if (i >= 0) i + 1 else null
    }

    private fun of(y: String, m: Int, d: String): LocalDate? = try {
        LocalDate.of(y.toInt(), m, d.toInt())
    } catch (_: DateTimeException) {
        null
    }

    fun days(a: LocalDate, b: LocalDate): Long = ChronoUnit.DAYS.between(a, b)

    /** The next birthday strictly after [on]. Someone born on 29 February has 28 February in other years. */
    fun nextBirthday(birth: LocalDate, on: LocalDate): LocalDate {
        var years = Period.between(birth, on).years.toLong()
        while (true) {
            val d = birth.plusYears(years)
            if (d > on) return d
            years++
        }
    }

    fun period(p: Period): String {
        val parts = listOf(p.years to "year", p.months to "month", p.days to "day")
            .filter { it.first != 0 }
            .map { (n, w) -> "$n $w" + if (n == 1) "" else "s" }
        return when (parts.size) {
            0 -> "0 days"
            1 -> parts[0]
            else -> parts.dropLast(1).joinToString(", ") + " and " + parts.last()
        }
    }
}
