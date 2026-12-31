package com.iamsandeshk.calculator.tools

import com.iamsandeshk.calculator.engine.BigMath
import com.iamsandeshk.calculator.engine.Calculator
import com.iamsandeshk.calculator.engine.Dates
import com.iamsandeshk.calculator.engine.Natural
import com.iamsandeshk.calculator.engine.Units
import com.iamsandeshk.calculator.engine.fail
import com.iamsandeshk.calculator.engine.unfinished
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.time.Period
import java.time.format.TextStyle
import java.util.Locale

private val ZERO = BigDecimal.ZERO
private val ONE = BigDecimal.ONE
private val HUNDRED = BigDecimal(100)
private fun big(n: Long) = BigDecimal(n)
private operator fun BigDecimal.div(o: BigDecimal) = BigMath.divide(this, o)
private operator fun BigDecimal.times(o: BigDecimal) = BigMath.round(this.multiply(o))
private fun BigDecimal.of(rate: BigDecimal) = BigMath.round(multiply(rate).movePointLeft(2))
private fun fixed(vararg f: Field): (Map<String, String>) -> List<Field> = { f.toList() }
private fun plural(n: Long, one: String, many: String = one + "s") = if (n == 1L) "1 $one" else "$n $many"
private fun BigDecimal.ceil() = setScale(0, RoundingMode.CEILING)
private fun BigDecimal.floor() = setScale(0, RoundingMode.FLOOR)

object Tools {
        private fun number(key: String, label: String, default: String = "", vararg presets: String) =
        Field.Number(key, label, default, presets.toList())

    private fun signed(key: String, label: String, default: String = "") = Field.Number(key, label, default, signed = true)

    private fun optional(key: String, label: String) = Field.Number(key, "$label (optional)", optional = true)

    // ---- Study ----

    private val formula = arrayOf(number("factor", "Multiply CGPA by", "9.5"), number("minus", "Then subtract", "0"))

    private fun ToolInput.toPercent(cgpa: BigDecimal): BigDecimal {
        val p = cgpa * amount("factor") - amount("minus")
        if (p.signum() < 0 || p > HUNDRED) fail("This formula gives ${ctx.percent(p)}. Check the formula your university uses")
        return p
    }

    private fun ToolInput.weighted(rows: List<List<BigDecimal>>): Pair<BigDecimal, BigDecimal> {
        val credits = rows.fold(ZERO) { s, r -> s + r[1] }
        if (credits.signum() == 0) fail("Total credits must be more than 0")
        return rows.fold(ZERO) { s, r -> s + r[0] * r[1] } / credits to credits
    }

    private fun ToolInput.points(x: BigDecimal) =
        com.iamsandeshk.calculator.engine.NumberFormatter.fixed(x, 2, ctx.grouping)

    private val cgpa = Tool("cgpa", Section.STUDY, "CGPA", "grade semester gpa",
        fixed(Field.Table("rows", "Semesters", "Semester", listOf("SGPA", "Credits"), "\t\n\t"), *formula),
    ) {
        val rows = table("rows", listOf(BigDecimal.TEN, big(1000)))
        val (avg, credits) = weighted(rows)
        ToolResult("CGPA", points(avg), listOf(
            "Percentage" to ctx.percent(toPercent(avg)),
            "Total credits" to ctx.show(credits),
            "Semesters" to "${rows.size}",
        ), "Universities use different percentage formulas, so check yours.", avg.setScale(2, RoundingMode.HALF_UP))
    }

    private val sgpa = Tool("sgpa", Section.STUDY, "SGPA", "grade semester subject gpa",
        fixed(Field.Table("rows", "Subjects", "Subject", listOf("Grade point", "Credits"), "\t\n\t\n\t")),
    ) {
        val rows = table("rows", listOf(BigDecimal.TEN, big(1000)))
        val (avg, credits) = weighted(rows)
        ToolResult("SGPA", points(avg), listOf(
            "Credit points" to ctx.show(rows.fold(ZERO) { s, r -> s + r[0] * r[1] }),
            "Total credits" to ctx.show(credits),
        ), "Common scale: O 10, A+ 9, A 8, B+ 7, B 6, C 5, P 4, F 0.", avg.setScale(2, RoundingMode.HALF_UP))
    }

    private val cgpaPercent = Tool("cgpa_percent", Section.STUDY, "CGPA to percent", "convert percentage marks",
        fixed(number("cgpa", "CGPA"), *formula),
    ) {
        val p = toPercent(number("cgpa", ZERO, BigDecimal.TEN))
        ToolResult("Percentage", ctx.percent(p), note = "Universities use different formulas, so check yours.", number = p)
    }

    private val attendance = Tool("attendance", Section.STUDY, "Attendance", "classes bunk miss planner lecture",
        fixed(number("held", "Classes held"), number("attended", "Classes attended"),
            number("target", "Target %", "75", "65", "75", "80", "85"), optional("left", "Classes left")),
    ) {
        val held = whole("held", 1, 100_000)
        val attended = whole("attended", 0, 100_000)
        if (attended > held) fail("Classes attended can't be more than classes held")
        val target = number("target", ONE, HUNDRED)
        val now = big(attended) * HUNDRED / big(held)
        val left = optional("left")?.let { whole("left", 0, 100_000) }
        val rows = mutableListOf("Attendance now" to ctx.percent(now))
        val (title, value) = if (now >= target) {
            val miss = (big(attended).multiply(HUNDRED).divide(target, 0, RoundingMode.FLOOR) - big(held)).toLong()
            "You can miss" to plural(if (left != null) minOf(miss, left) else miss, "class", "classes")
        } else if (target.compareTo(HUNDRED) == 0) {
            "Target of 100%" to "Out of reach"
        } else {
            val need = (target.multiply(big(held)) - big(attended).multiply(HUNDRED))
                .divide(HUNDRED - target, 0, RoundingMode.CEILING).toLong()
            "Attend in a row" to plural(need, "class", "classes")
        }
        if (left != null) {
            val best = big(attended + left) * HUNDRED / big(held + left)
            val must = maxOf(0L, ((big(held + left).multiply(target)).movePointLeft(2) - big(attended)).ceil().toLong())
            rows += "If you attend all $left" to ctx.percent(best)
            rows += "To finish on target" to if (must > left) "Not possible" else "Attend $must of $left"
        }
        ToolResult(title, value, rows)
    }

    private val marks = Tool("marks", Section.STUDY, "Marks needed", "exam final pass target score",
        fixed(number("got", "Marks so far"), number("outOf", "Out of"), number("final", "Final exam out of", "100"),
            number("target", "Overall target %", "40", "35", "40", "60", "75", "90")),
    ) {
        val got = amount("got")
        val outOf = amount("outOf")
        if (got > outOf) fail("Marks so far can't be more than the total")
        val final = positive("final")
        val need = (outOf + final).of(number("target", ZERO, HUNDRED)) - got
        val best = (got + final) * HUNDRED / (outOf + final)
        val rows = listOf("Best possible overall" to ctx.percent(best))
        when {
            need.signum() <= 0 -> ToolResult("In the final you need", "0 marks", rows, "You have already reached this target.", ZERO)
            need > final -> ToolResult("In the final you need", "Out of reach", rows + ("Marks required" to "${ctx.show(need)} of ${ctx.show(final)}"))
            else -> ToolResult("In the final you need", "${ctx.show(need)} of ${ctx.show(final)}",
                rows + ("As a percentage" to ctx.percent(need * HUNDRED / final)), number = need)
        }
    }

    // ---- Money ----

    private val emi = Tool("emi", Section.MONEY, "EMI", "loan home car instalment mortgage",
        fixed(number("loan", "Loan amount"), number("rate", "Interest rate % a year"), number("term", "Loan term"),
            Field.Choice("unit", "Term in", listOf("Years", "Months"))),
    ) {
        val p = positive("loan")
        val i = number("rate", ZERO, big(1000)) / big(1200)
        val months = (positive("term") * big(if (text("unit") == "Years") 12 else 1))
        if (!BigMath.isInteger(months) || months > big(1200)) fail("Loan term must be whole months, up to 100 years")
        val emi = if (i.signum() == 0) p / months else {
            val growth = BigMath.pow(ONE + i, months)
            p * i * growth / (growth - ONE)
        }
        val total = emi * months
        ToolResult("Monthly EMI", ctx.money(emi), listOf(
            "Total interest" to ctx.money(total - p),
            "Total to repay" to ctx.money(total),
            "Payments" to ctx.show(months),
        ), number = emi.setScale(2, RoundingMode.HALF_UP))
    }

    private val gst = Tool("gst", Section.MONEY, "GST", "tax cgst sgst igst vat",
        fixed(number("amount", "Amount"), number("rate", "GST rate %", "18", "5", "18", "40"),
            Field.Choice("mode", "Amount is", listOf("Before GST", "Including GST")),
            Field.Choice("place", "Supply", listOf("Same state", "Other state"))),
    ) {
        val amount = amount("amount")
        val rate = number("rate", ZERO, HUNDRED)
        val before = if (text("mode") == "Before GST") amount else amount * HUNDRED / (HUNDRED + rate)
        val tax = if (text("mode") == "Before GST") amount.of(rate) else amount - before
        val total = before + tax
        val half = ctx.percent(rate / big(2), 3)
        val split = if (text("place") == "Same state")
            listOf("CGST $half" to ctx.money(tax / big(2)), "SGST $half" to ctx.money(tax / big(2)))
        else listOf("IGST ${ctx.percent(rate, 3)}" to ctx.money(tax))
        val main = if (text("mode") == "Before GST") total else before
        ToolResult(if (text("mode") == "Before GST") "Total with GST" else "Amount before GST", ctx.money(main),
            listOf((if (main === total) "Amount before GST" to ctx.money(before) else "Total with GST" to ctx.money(total)),
                "GST" to ctx.money(tax)) + split, number = main.setScale(2, RoundingMode.HALF_UP))
    }

    private val discount = Tool("discount", Section.MONEY, "Discount", "sale off price offer",
        fixed(number("price", "Price"), number("off", "Discount %", "", "10", "20", "30", "50"), number("extra", "Extra discount %", "0")),
    ) {
        val price = amount("price")
        val first = price - price.of(number("off", ZERO, HUNDRED))
        val final = first - first.of(number("extra", ZERO, HUNDRED))
        val rows = mutableListOf("You save" to ctx.money(price - final))
        if (price.signum() > 0) rows += "Total discount" to ctx.percent((price - final) * HUNDRED / price)
        ToolResult("You pay", ctx.money(final), rows, number = final.setScale(2, RoundingMode.HALF_UP))
    }

    private val sip = Tool("sip", Section.MONEY, "SIP returns", "investment mutual fund monthly",
        fixed(number("monthly", "Monthly investment"), number("rate", "Expected return % a year", "12", "8", "10", "12", "15"), number("years", "Years")),
    ) {
        val m = positive("monthly")
        val i = number("rate", ZERO, HUNDRED) / big(1200)
        val n = big(whole("years", 1, 60) * 12)
        val value = if (i.signum() == 0) m * n else m * (BigMath.pow(ONE + i, n) - ONE) / i * (ONE + i)
        ToolResult("Estimated value", ctx.money(value), listOf("You invest" to ctx.money(m * n), "Estimated gain" to ctx.money(value - m * n)),
            "Assumes the same return every month. Real returns go up and down.", value.setScale(2, RoundingMode.HALF_UP))
    }

    private val periods = linkedMapOf("Yearly" to 1L, "Half-yearly" to 2L, "Quarterly" to 4L, "Monthly" to 12L)
    private val interest = Tool("interest", Section.MONEY, "Interest", "simple compound fd deposit",
        { v ->
            listOfNotNull(
                Field.Choice("type", "Interest type", listOf("Simple", "Compound")),
                number("principal", "Principal"), number("rate", "Rate % a year"), number("years", "Years"),
                if (v["type"] == "Compound") Field.Choice("every", "Compounded", periods.keys.toList()) else null,
            )
        },
    ) {
        val p = positive("principal")
        val r = number("rate", ZERO, big(1000))
        val y = number("years", ZERO, big(200))
        val total = if (text("type") == "Simple") p + (p.of(r) * y) else {
            val k = big(periods.getValue(text("every")))
            if (y.signum() == 0) p else p * BigMath.pow(ONE + r / (k * HUNDRED), k * y)
        }
        ToolResult("Interest earned", ctx.money(total - p), listOf("Principal" to ctx.money(p), "Total" to ctx.money(total)),
            number = (total - p).setScale(2, RoundingMode.HALF_UP))
    }

    private val profit = Tool("profit", Section.MONEY, "Profit and margin", "markup cost selling loss business",
        fixed(number("cost", "Cost price"), number("sale", "Selling price")),
    ) {
        val cost = amount("cost")
        val sale = amount("sale")
        val p = sale - cost
        ToolResult(if (p.signum() < 0) "Loss" else "Profit", ctx.money(p.abs()), listOf(
            "Margin on selling price" to if (sale.signum() == 0) "Not defined" else ctx.percent(p * HUNDRED / sale),
            "Markup on cost" to if (cost.signum() == 0) "Not defined" else ctx.percent(p * HUNDRED / cost),
        ), number = p)
    }

    private val split = Tool("split", Section.MONEY, "Split and tip", "bill share friends restaurant",
        fixed(number("bill", "Bill"), number("tip", "Tip %", "0", "0", "5", "10", "15"), number("people", "People", "2")),
    ) {
        val bill = amount("bill")
        val tip = bill.of(number("tip", ZERO, big(1000)))
        val each = (bill + tip) / big(whole("people", 1, 100_000))
        ToolResult("Each person pays", ctx.money(each), listOf("Tip" to ctx.money(tip), "Total" to ctx.money(bill + tip)),
            number = each.setScale(2, RoundingMode.HALF_UP))
    }

    private val fuel = Tool("fuel", Section.MONEY, "Fuel cost", "petrol diesel mileage trip car bike",
        fixed(number("distance", "Distance in km"), number("mileage", "Mileage in km per litre"), number("price", "Fuel price per litre"),
            Field.Choice("trip", "Trip", listOf("One way", "Round trip"))),
    ) {
        val d = amount("distance") * big(if (text("trip") == "Round trip") 2 else 1)
        val litres = d / positive("mileage")
        val cost = litres * amount("price")
        ToolResult("Fuel cost", ctx.money(cost), listOfNotNull("Distance" to "${ctx.show(d)} km", "Fuel" to "${ctx.show(litres, 4)} L",
            if (d.signum() > 0) "Cost per km" to ctx.money(cost / d) else null), number = cost.setScale(2, RoundingMode.HALF_UP))
    }

    private val currency = Tool("currency", Section.MONEY, "Currency", "exchange rate dollar euro convert forex",
        fixed(number("amount", "Amount"), number("rate", "Exchange rate"), Field.Choice("way", "Convert", listOf("Amount × rate", "Amount ÷ rate"))),
    ) {
        val r = positive("rate")
        val a = amount("amount")
        val v = if (text("way") == "Amount × rate") a * r else a / r
        ToolResult("Converted amount", com.iamsandeshk.calculator.engine.NumberFormatter.fixed(v, 2, ctx.grouping),
            note = "The app is offline, so enter today's rate from your bank.", number = v.setScale(2, RoundingMode.HALF_UP))
    }

    // ---- Everyday ----

    private val natural = Tool("natural", Section.EVERYDAY, "Natural calculator", "words phrase ask sentence",
        fixed(Field.Text("question", "Type a sum in words", "", Natural.examples)),
    ) {
        val q = text("question")
        if (q.isBlank()) unfinished("Type a sum, or tap an example")
        val a = Natural(Calculator(ctx.degrees), ctx.today).answer(q)
        ToolResult("Answer", ctx.show(a.value, 14), note = a.note?.replaceFirstChar { it.uppercase() }, number = a.value)
    }

    private val age = Tool("age", Section.EVERYDAY, "Age", "birthday born years old date",
        fixed(Field.Date("birth", "Date of birth"), Field.Date("on", "Age on", "today")),
    ) {
        val birth = date("birth")
        val on = date("on")
        if (birth > on) fail("Date of birth must be before the other date")
        val p = Period.between(birth, on)
        val next = Dates.nextBirthday(birth, on)
        val days = Dates.days(birth, on)
        ToolResult("Age", plural(p.years.toLong(), "year"), listOf(
            "Exact age" to Dates.period(p),
            "Total months" to ctx.show(big(p.toTotalMonths())),
            "Total days" to ctx.show(big(days)),
            "Born on a" to birth.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH),
            "Next birthday" to "${Dates.show(next)}, in ${plural(Dates.days(on, next), "day")}",
        ), number = big(p.years.toLong()))
    }

    private val dates = Tool("dates", Section.EVERYDAY, "Date difference", "days between add calendar deadline",
        { v ->
            val mode = Field.Choice("mode", "Find", listOf("Days between", "Add days", "Subtract days"))
            if ((v["mode"] ?: "Days between") == "Days between") listOf(mode, Field.Date("from", "From", "today"), Field.Date("to", "To"))
            else listOf(mode, Field.Date("from", "From", "today"), number("days", "Days", "", "7", "30", "90"))
        },
    ) {
        val from = date("from")
        if (text("mode") == "Days between") {
            val to = date("to")
            val d = Dates.days(from, to)
            val gap = Period.between(minOf(from, to), maxOf(from, to))
            ToolResult(if (d < 0) "Days ago" else "Days between", plural(kotlin.math.abs(d), "day"), listOf(
                "As years, months, days" to Dates.period(gap),
                "Weeks" to "${kotlin.math.abs(d) / 7} weeks and ${plural(kotlin.math.abs(d) % 7, "day")}",
                "Counting both dates" to plural(kotlin.math.abs(d) + 1, "day"),
            ), number = big(d))
        } else {
            val n = whole("days", 0, 1_000_000) * if (text("mode") == "Add days") 1 else -1
            val r = from.plusDays(n)
            ToolResult("Date", Dates.show(r), listOf("Day" to r.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)))
        }
    }

    private val units = Tool("units", Section.EVERYDAY, "Unit converter", "length weight mass temperature area volume speed data energy km kg feet",
        { v ->
            val g = Units.groups.firstOrNull { it.name == v["group"] } ?: Units.groups.first()
            val names = g.units.map { it.name }
            listOf(Field.Choice("group", "Measure", Units.groups.map { it.name }), signed("value", "Value", "1"),
                // Keys include the group, so each measure remembers its own units.
                Field.Choice("from_${g.name}", "From", names), Field.Choice("to_${g.name}", "To", names, names[1]))
        },
    ) {
        val g = Units.group(text("group"))
        val a = g.units.first { it.name == text("from_${g.name}") }
        val b = g.units.first { it.name == text("to_${g.name}") }
        val value = number("value")
        val r = Units.convert(value, a, b)
        ToolResult(b.name, "${ctx.show(r)} ${b.symbol}",
            g.units.filter { it !== b && it !== a }.map { it.name to "${ctx.show(Units.convert(value, a, it), 8)} ${it.symbol}" }, number = r)
    }

    private val time = Tool("time", Section.EVERYDAY, "Time", "hours minutes seconds add duration work",
        fixed(Field.Choice("mode", "Work out", listOf("Add all", "First minus the rest")),
            Field.Table("rows", "Times", "Time", listOf("Hours", "Minutes", "Seconds"), "\t0\t0\n\t0\t0")),
    ) {
        val limits = listOf(big(1_000_000), big(1_000_000), big(1_000_000))
        val f = text("rows").split("\n").filter { it.split("\t").firstOrNull().orEmpty().isNotBlank() }
        if (f.isEmpty()) unfinished("Enter the hours for time 1")
        val seconds = ToolInput(listOf(Field.Table("rows", "Times", "Time", listOf("Hours", "Minutes", "Seconds"), "")),
            mapOf("rows" to f.joinToString("\n")), ctx).table("rows", limits)
            .map { (h, m, s) -> h * big(3600) + m * big(60) + s }
        val total = if (text("mode") == "Add all") seconds.fold(ZERO) { a, b -> a + b } else seconds.drop(1).fold(seconds[0]) { a, b -> a - b }
        val t = total.abs().setScale(0, RoundingMode.HALF_UP).toLong()
        ToolResult("Total time", (if (total.signum() < 0) "−" else "") + "${t / 3600} h ${t / 60 % 60} min ${t % 60} s", listOf(
            "In hours" to ctx.show(total / big(3600), 8), "In minutes" to ctx.show(total / big(60), 8), "In seconds" to ctx.show(total),
        ), number = total / big(3600))
    }

    private val percentage = Tool("percentage", Section.EVERYDAY, "Percentage", "percent change increase decrease of",
        { v ->
            val mode = Field.Choice("mode", "Find", listOf("Part", "Percent", "Change"))
            when (v["mode"] ?: "Part") {
                "Part" -> listOf(mode, signed("a", "Percent"), signed("b", "Of"))
                "Percent" -> listOf(mode, signed("a", "Value"), signed("b", "Out of"))
                else -> listOf(mode, signed("a", "Old value"), signed("b", "New value"))
            }
        },
    ) {
        val a = number("a")
        val b = number("b")
        when (text("mode")) {
            "Part" -> b.of(a).let { ToolResult("${ctx.show(a)}% of ${ctx.show(b)}", ctx.show(it), number = it) }
            "Percent" -> {
                if (b.signum() == 0) fail("“Out of” can't be 0")
                (a * HUNDRED / b).let { ToolResult("Percentage", ctx.show(it) + "%", number = it) }
            }
            else -> {
                if (a.signum() == 0) fail("The old value can't be 0")
                ((b - a) * HUNDRED / a.abs()).let {
                    ToolResult(if (it.signum() < 0) "Decrease" else "Increase", ctx.show(it.abs()) + "%", listOf("Difference" to ctx.show(b - a)), number = it)
                }
            }
        }
    }

    private val bmi = Tool("bmi", Section.EVERYDAY, "BMI", "body mass weight height health",
        fixed(number("weight", "Weight in kg"), number("height", "Height in cm")),
    ) {
        val w = positive("weight")
        val h = number("height", big(30), big(300)).movePointLeft(2)
        val v = (w / (h * h)).setScale(1, RoundingMode.HALF_UP)
        val range = when {
            v < BigDecimal("18.5") -> "Underweight"
            v < big(25) -> "Normal"
            v < big(30) -> "Overweight"
            else -> "Obese"
        }
        fun kg(b: String) = ctx.show((BigDecimal(b) * h * h).setScale(1, RoundingMode.HALF_UP))
        ToolResult("BMI", v.toPlainString(), listOf("WHO range" to range, "Normal weight for this height" to "${kg("18.5")} to ${kg("24.9")} kg"),
            "For adults only. BMI doesn't measure muscle or body fat.", v)
    }

    // ---- Maths ----

    private fun ToolInput.integer(key: String): BigInteger {
        val n = number(key)
        if (!BigMath.isInteger(n) || n.abs() > BigDecimal("1E30")) fail("Fractions need whole numbers")
        return n.toBigInteger()
    }

    private fun fraction(n: BigInteger, d: BigInteger): Pair<BigInteger, BigInteger> {
        val g = n.gcd(d).max(BigInteger.ONE).let { if (d.signum() < 0) it.negate() else it }
        return n / g to d / g
    }

    private fun showFraction(n: BigInteger, d: BigInteger) =
        (if (d == BigInteger.ONE) "$n" else "$n/$d").replace('-', '−')

    private val fractions = Tool("fractions", Section.MATHS, "Fractions", "numerator denominator simplify mixed",
        fixed(signed("a", "First numerator"), signed("b", "First denominator"), Field.Choice("op", "Operation", listOf("+", "−", "×", "÷")),
            signed("c", "Second numerator"), signed("d", "Second denominator")),
    ) {
        val (a, b) = integer("a") to integer("b")
        val (c, d) = integer("c") to integer("d")
        if (b.signum() == 0 || d.signum() == 0) fail("A denominator can't be 0")
        val (n, m) = when (text("op")) {
            "+" -> fraction(a * d + c * b, b * d)
            "−" -> fraction(a * d - c * b, b * d)
            "×" -> fraction(a * c, b * d)
            else -> if (c.signum() == 0) fail("Can't divide by zero") else fraction(a * d, b * c)
        }
        val decimal = BigDecimal(n) / BigDecimal(m)
        val whole = n / m
        val rows = mutableListOf("Decimal" to ctx.show(decimal, 14))
        if (m != BigInteger.ONE && whole.signum() != 0) {
            rows += "Mixed number" to "$whole ${showFraction((n % m).abs(), m)}".replace('-', '−')
        }
        ToolResult("Answer", showFraction(n, m), rows, number = decimal)
    }

    private val equations = Tool("equations", Section.MATHS, "Equation solver", "quadratic linear simultaneous roots x y",
        { v ->
            val type = Field.Choice("type", "Equation", listOf("ax + b = c", "ax² + bx + c = 0", "Two unknowns"))
            listOf(type) + when (v["type"] ?: "ax + b = c") {
                "Two unknowns" -> listOf(signed("a", "a in ax + by = c"), signed("b", "b"), signed("c", "c"),
                    signed("d", "d in dx + ey = f"), signed("e", "e"), signed("f", "f"))
                else -> listOf(signed("a", "a"), signed("b", "b"), signed("c", "c"))
            }
        },
    ) {
        val a = number("a")
        val b = number("b")
        val c = number("c")
        fun s(x: BigDecimal) = ctx.show(x, 12)
        fun linear(p: BigDecimal, q: BigDecimal): ToolResult { // px = q
            if (p.signum() == 0) return ToolResult("Solution", if (q.signum() == 0) "Any value of x" else "No solution")
            return (q / p).let { ToolResult("x", s(it), number = it) }
        }
        when (text("type")) {
            "ax + b = c" -> linear(a, c - b)
            "Two unknowns" -> {
                val d = number("d")
                val e = number("e")
                val f = number("f")
                val det = a.multiply(e) - b.multiply(d)
                val dx = c.multiply(e) - b.multiply(f)
                val dy = a.multiply(f) - c.multiply(d)
                if (det.signum() == 0) {
                    val impossible = dx.signum() != 0 || dy.signum() != 0 ||
                        (a.signum() == 0 && b.signum() == 0 && c.signum() != 0) || (d.signum() == 0 && e.signum() == 0 && f.signum() != 0)
                    ToolResult("Solution", if (impossible) "No solution" else "Many solutions")
                } else {
                    val x = dx / det
                    val y = dy / det
                    ToolResult("Solution", "x = ${s(x)}, y = ${s(y)}", number = x)
                }
            }
            else -> if (a.signum() == 0) linear(b, c.negate()) else {
                val disc = b.multiply(b) - big(4).multiply(a).multiply(c)
                val two = a * big(2)
                val rows = listOf("Discriminant" to s(disc))
                when (disc.signum()) {
                    0 -> (b.negate() / two).let { ToolResult("One root", "x = ${s(it)}", rows, number = it) }
                    1 -> {
                        // Adding numbers of the same sign first keeps accuracy when the roots differ greatly.
                        val q = (b + if (b.signum() < 0) BigMath.sqrt(disc).negate() else BigMath.sqrt(disc)) / big(-2)
                        val (x, y) = listOf(q / a, c / q).sorted()
                        ToolResult("Two roots", "x = ${s(x)} or ${s(y)}", rows, number = x)
                    }
                    else -> {
                        val re = b.negate() / two
                        val im = BigMath.sqrt(disc.negate()) / two.abs()
                        val real = if (re.signum() == 0) "" else "${s(re)} "
                        ToolResult("No real roots", "x = $real± ${s(im)}i", rows, "These are complex roots, where i is √(−1).")
                    }
                }
            }
        }
    }

    private val statistics = Tool("statistics", Section.MATHS, "Statistics", "mean median mode average standard deviation",
        fixed(Field.Text("data", "Numbers, separated by spaces or commas")),
    ) {
        val x = text("data").split(Regex("[\\s,;]+")).filter { it.isNotEmpty() }.map {
            it.replace('−', '-').toBigDecimalOrNull()?.takeIf { v -> BigMath.exponentOf(v) in -100..100 } ?: fail("“$it” isn't a number")
        }.sorted()
        if (x.isEmpty()) unfinished("Enter some numbers")
        if (x.size > 10_000) fail("Use up to 10,000 numbers")
        val n = big(x.size.toLong())
        val sum = x.fold(ZERO) { a, b -> a + b }
        val mean = sum / n
        val mid = x.size / 2
        val median = if (x.size % 2 == 1) x[mid] else (x[mid - 1] + x[mid]) / big(2)
        val counts = x.groupingBy { it.stripTrailingZeros() }.eachCount()
        val top = counts.values.max()
        val modes = counts.filterValues { it == top }.keys
        val squares = x.fold(ZERO) { a, b -> a + (b - mean).let { d -> d * d } }
        fun s(v: BigDecimal) = ctx.show(v)
        ToolResult("Average", s(mean), listOf(
            "Median" to s(median),
            "Mode" to if (top == 1) "None" else modes.sorted().take(5).joinToString { s(it) } + if (modes.size > 5) "…" else "",
            "Sum" to s(sum), "Count" to "${x.size}", "Smallest" to s(x.first()), "Largest" to s(x.last()),
            "Standard deviation, sample" to if (x.size < 2) "Needs 2 numbers" else s(BigMath.sqrt(squares / big(x.size - 1L))),
            "Standard deviation, population" to s(BigMath.sqrt(squares / n)),
        ), number = mean)
    }

    private val ratio = Tool("ratio", Section.MATHS, "Ratio", "proportion simplify rule of three",
        { v ->
            val mode = Field.Choice("mode", "Find", listOf("Missing value", "Simplest form"))
            listOf(mode, number("a", "a in a : b"), number("b", "b")) +
                if ((v["mode"] ?: "Missing value") == "Missing value") listOf(number("c", "c in c : x")) else emptyList()
        },
    ) {
        val a = positive("a")
        val b = positive("b")
        if (text("mode") == "Missing value") {
            val x = b * number("c") / a
            ToolResult("x", ctx.show(x), listOf("Proportion" to "${ctx.show(a)} : ${ctx.show(b)} = ${ctx.show(number("c"))} : ${ctx.show(x)}"), number = x)
        } else {
            val scale = maxOf(a.stripTrailingZeros().scale(), b.stripTrailingZeros().scale(), 0)
            if (scale > 100) fail("These numbers are too small to compare")
            val (n, d) = fraction(a.movePointRight(scale).toBigInteger(), b.movePointRight(scale).toBigInteger())
            ToolResult("Simplest form", "${ctx.show(BigDecimal(n), 14)} : ${ctx.show(BigDecimal(d), 14)}", listOf("As 1 to" to ctx.show(b / a)), number = a / b)
        }
    }

    private val bases = linkedMapOf("Decimal" to 10, "Binary" to 2, "Octal" to 8, "Hexadecimal" to 16)
    private val numberBases = Tool("bases", Section.MATHS, "Number bases", "binary hex octal decimal programmer",
        fixed(Field.Choice("from", "Number is in", bases.keys.toList()), Field.Text("value", "Number")),
    ) {
        val t = text("value").replace(" ", "").replace('−', '-')
        val from = text("from")
        if (t.isEmpty()) unfinished("Enter a whole number")
        if (t.length > 128) fail("Use up to 128 digits")
        val n = t.toBigIntegerOrNull(bases.getValue(from)) ?: fail("“$t” isn't a whole ${from.lowercase()} number")
        fun show(base: Int) = n.toString(base).uppercase().replace('-', '−')
        val main = if (from == "Decimal") "Binary" else "Decimal"
        ToolResult(main, show(bases.getValue(main)), bases.filterKeys { it != main && it != from }.map { (k, b) -> k to show(b) },
            number = BigDecimal(n))
    }

    val all = listOf(
        cgpa, sgpa, cgpaPercent, attendance, marks,
        emi, gst, discount, sip, interest, profit, split, fuel, currency,
        natural, age, dates, units, time, percentage, bmi,
        fractions, equations, statistics, ratio, numberBases,
    )

    fun byId(id: String) = all.firstOrNull { it.id == id }
}
