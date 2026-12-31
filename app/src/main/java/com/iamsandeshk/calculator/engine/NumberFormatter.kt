package com.iamsandeshk.calculator.engine

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

enum class Grouping { INDIAN, WESTERN, NONE }

object NumberFormatter {
    const val DIGITS = 14

    /** Rounds for display, then shows plain digits, or scientific form when that would be unreadable. */
    fun format(value: BigDecimal, grouping: Grouping = Grouping.WESTERN, digits: Int = DIGITS): String {
        val x = value.round(MathContext(digits, RoundingMode.HALF_UP))
        if (x.signum() == 0) return "0"
        val v = x.stripTrailingZeros()
        val exponent = BigMath.exponentOf(v)
        if (exponent >= 15 || exponent < -9) {
            val mantissa = v.scaleByPowerOfTen(-exponent.toInt()).stripTrailingZeros().toPlainString()
            return "${mantissa}E$exponent".replace('-', MINUS)
        }
        return group(v.toPlainString(), grouping).replace('-', MINUS)
    }

    /** Fixed decimals for money. */
    fun fixed(value: BigDecimal, places: Int, grouping: Grouping): String =
        group(value.setScale(places, RoundingMode.HALF_UP).toPlainString(), grouping).replace('-', MINUS)

    /** Every digit that was kept, in a form the parser reads back. */
    fun exact(value: BigDecimal): String {
        if (value.signum() == 0) return "0"
        val v = value.stripTrailingZeros()
        val e = BigMath.exponentOf(v)
        return if (e in -20..40) v.toPlainString()
        else v.scaleByPowerOfTen(-e.toInt()).stripTrailingZeros().toPlainString() + "E" + e
    }

    fun group(plain: String, grouping: Grouping): String {
        if (grouping == Grouping.NONE) return plain
        val sign = if (plain.startsWith("-")) "-" else ""
        val body = plain.removePrefix("-")
        val whole = body.substringBefore('.')
        val rest = if ('.' in body) "." + body.substringAfter('.') else ""
        if (whole.length <= 3) return plain
        val head = whole.dropLast(3)
        val size = if (grouping == Grouping.INDIAN) 2 else 3
        val grouped = head.reversed().chunked(size).joinToString(",").reversed()
        return "$sign$grouped,${whole.takeLast(3)}$rest"
    }

    const val MINUS = '−'
}
