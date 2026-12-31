package com.iamsandeshk.calculator.engine

import java.math.BigDecimal
import java.time.LocalDate
import java.time.Period

/** A value, with a short explanation when the number alone would be ambiguous. */
data class Answer(val value: BigDecimal, val note: String? = null)

/**
 * Understands a fixed set of everyday phrases. Amounts may themselves be calculations or tape
 * references, so "18% GST on L1 + 200" works. Anything else goes to the expression parser unchanged.
 */
class Natural(private val calc: Calculator, private val today: LocalDate) {

    private class Rule(pattern: String, val answer: (List<String>) -> Answer?) {
        val regex = Regex(pattern, RegexOption.IGNORE_CASE)
    }

    private fun n(s: String) = calc.evaluate(s)
    private fun show(x: BigDecimal) = NumberFormatter.format(x)
    private fun part(rate: BigDecimal, amount: BigDecimal) = BigMath.round(amount.multiply(rate).movePointLeft(2))
    private fun date(s: String) = Dates.parse(s, today) ?: fail("Write the date like 14 Aug 2027")

    private val rules = listOf(
        // Tax
        Rule("(?:add )?(.+?)\\s*%\\s*(gst|vat|tax) (?:on|to) (.+)") { (r, t, a) -> tax(n(r), t, n(a)) },
        Rule("(?:add )?(gst|vat|tax) (?:of |at )?(.+?)\\s*% (?:on|to) (.+)") { (t, r, a) -> tax(n(r), t, n(a)) },
        Rule("(?:remove|take) (.+?)\\s*%\\s*(gst|vat|tax) from (.+)") { (r, t, a) -> untax(n(r), t, n(a)) },
        Rule("(.+?) (?:including|incl|inclusive of) (.+?)\\s*%\\s*(gst|vat|tax)") { (a, r, t) -> untax(n(r), t, n(a)) },
        // Sharing
        Rule("(?:split|divide|share) (.+?) (?:by|between|among) (.+?)(?: people| persons| friends)? with (.+?)\\s*% tip") { (a, k, t) ->
            val total = n(a).let { it.add(part(n(t), it)) }
            Answer(BigMath.divide(total, people(k)), "each, from ${show(total)} with tip")
        },
        Rule("(?:split|divide|share) (.+?) (?:by|between|among) (.+?)(?: people| persons| friends)?") { (a, k) ->
            Answer(BigMath.divide(n(a), people(k)), "each")
        },
        Rule("(.+?)\\s*% tip on (.+)") { (r, a) ->
            val tip = part(n(r), n(a))
            Answer(BigMath.round(n(a).add(tip)), "with tip of ${show(tip)}")
        },
        // Percentages
        Rule("(.+?)\\s*% (?:off|discount on) (.+)") { (r, a) ->
            val cut = part(n(r), n(a))
            Answer(BigMath.round(n(a).subtract(cut)), "you save ${show(cut)}")
        },
        Rule("(?:what )?(?:percent|percentage|%) of (.+?) is (.+)") { (b, a) -> share(n(a), n(b)) },
        Rule("(.+?) (?:is what|as|as a) (?:percent|percentage|%) of (.+)") { (a, b) -> share(n(a), n(b)) },
        Rule("(.+?)\\s*% of (.+)") { (r, a) -> Answer(part(n(r), n(a))) },
        Rule("(?:increase|raise) (.+?) by (.+?)\\s*%") { (a, r) -> Answer(BigMath.round(n(a).add(part(n(r), n(a))))) },
        Rule("(?:decrease|reduce) (.+?) by (.+?)\\s*%") { (a, r) -> Answer(BigMath.round(n(a).subtract(part(n(r), n(a))))) },
        // Dates
        Rule("(?:how many )?days (?:until|till|to) (.+)") { (d) -> days(Dates.days(today, date(d))) },
        Rule("(?:how many )?days since (.+)") { (d) -> days(Dates.days(date(d), today)) },
        Rule("(?:how many )?days (?:between|from) (.+?) (?:and|to) (.+)") { (a, b) -> days(Dates.days(date(a), date(b))) },
        Rule("(?:my )?age (?:if |when )?(?:born )?(?:on |in )?(.+)") { (d) ->
            val born = date(d)
            if (born > today) fail("The date of birth is in the future")
            val p = Period.between(born, today)
            Answer(BigDecimal(p.years), "years" + if (p.months + p.days > 0) ", ${Dates.period(p.withYears(0))}" else "")
        },
    )

    fun answer(text: String): Answer {
        if (text.length > Calculator.MAX_LENGTH) fail("The calculation is too long")
        val clean = text.trim().trimEnd('?', '=').trim()
            .replace(Regex("^(what is|what's|calculate|find|how much is)\\s+", RegexOption.IGNORE_CASE), "")
            .replace(Regex("(?<=[\\d)])\\s*per ?cent\\b", RegexOption.IGNORE_CASE), "%")
            .replace(Regex("[₹$€£]"), "")
            .replace(Regex("\\s+"), " ")
        if (clean.none { it.isLetter() }) return Answer(n(clean))
        conversion(clean)?.let { return it }
        for (rule in rules) {
            val m = rule.regex.matchEntire(clean) ?: continue
            rule.answer(m.groupValues.drop(1).map(::words))?.let { return it }
        }
        return Answer(n(words(clean)))
    }

    private fun tax(rate: BigDecimal, name: String, amount: BigDecimal): Answer {
        val t = part(rate, amount)
        return Answer(BigMath.round(amount.add(t)), "with ${taxName(name)} of ${show(t)}")
    }

    private fun untax(rate: BigDecimal, name: String, total: BigDecimal): Answer {
        val before = BigMath.divide(total.movePointRight(2), rate.add(BigDecimal(100)))
        return Answer(before, "before ${taxName(name)} of ${show(total.subtract(before))}")
    }

    private fun taxName(s: String) = if (s.equals("tax", true)) "tax" else s.uppercase()

    private fun share(a: BigDecimal, b: BigDecimal) = Answer(BigMath.divide(a.movePointRight(2), b), "percent")

    private fun people(s: String): BigDecimal {
        val k = n(s)
        if (k.signum() <= 0) fail("Split between 1 or more")
        return k
    }

    private fun days(d: Long) = Answer(BigDecimal(d), if (d == 1L || d == -1L) "day" else "days")

    private fun conversion(text: String): Answer? {
        val m = Regex("(.+?) (?:in|to|into|as) ([a-z°/²³ ]+)", RegexOption.IGNORE_CASE).matchEntire(text) ?: return null
        val to = m.groupValues[2].trim()
        if (!Units.known(to)) return null
        val left = m.groupValues[1].trim()
        // The unit is the longest known name at the end of the left side.
        for (i in 1 until left.length) {
            val unit = left.substring(i).trim()
            if (left[i - 1].isLetter() || !Units.known(unit)) continue
            val amount = left.substring(0, i).trim()
            if (amount.isEmpty()) return null
            val (a, b) = Units.pair(unit, to) ?: fail("$unit and $to measure different things")
            return Answer(Units.convert(n(words(amount)), a, b), b.symbol)
        }
        return null
    }

    companion object {
        private val replacements = listOf(
            "divided by" to "÷", "multiplied by" to "×", "to the power of" to "^", "to the power" to "^",
            "square root of" to "√", "plus" to "+", "minus" to "−", "times" to "×", "into" to "×",
            "over" to "÷", "squared" to "^2", "cubed" to "^3", "half of" to "0.5×", "double" to "2×",
        ).map { (w, s) -> Regex("\\b$w\\b", RegexOption.IGNORE_CASE) to s }
        private val scales = listOf("thousand" to 3, "lakhs?" to 5, "million" to 6, "crores?" to 7, "billion" to 9)
            .map { (w, p) -> Regex("([\\d.,]+)\\s*$w\\b", RegexOption.IGNORE_CASE) to p }

        internal fun words(text: String): String {
            var s = text
            for ((re, p) in scales) s = re.replace(s) { "(${it.groupValues[1]}×1${"0".repeat(p)})" }
            for ((re, symbol) in replacements) s = re.replace(s, Regex.escapeReplacement(symbol))
            return s
        }

        val examples = listOf(
            "18% GST on 1200", "split 2400 by 5", "20% off 1500", "15% of 640", "5 km in miles",
            "days until 14 Aug 2027", "1180 including 18% GST", "increase 500 by 12%", "2.5 lakh plus 40000",
        )
    }
}
