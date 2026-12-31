package com.iamsandeshk.calculator.tools

import com.iamsandeshk.calculator.engine.BigMath
import com.iamsandeshk.calculator.engine.CalcError
import com.iamsandeshk.calculator.engine.Calculator
import com.iamsandeshk.calculator.engine.Dates
import com.iamsandeshk.calculator.engine.Grouping
import com.iamsandeshk.calculator.engine.NumberFormatter
import com.iamsandeshk.calculator.engine.fail
import com.iamsandeshk.calculator.engine.unfinished
import java.math.BigDecimal
import java.time.LocalDate

enum class Section(val title: String) { STUDY("Study"), MONEY("Money"), EVERYDAY("Everyday"), MATHS("Maths") }

sealed interface Field {
    val key: String
    val label: String
    val default: String

    data class Number(
        override val key: String,
        override val label: String,
        override val default: String = "",
        val presets: List<String> = emptyList(),
        val optional: Boolean = false,
        /** Shows a ± button, since number keyboards often have no minus key. */
        val signed: Boolean = false,
    ) : Field

    data class Choice(
        override val key: String,
        override val label: String,
        val options: List<String>,
        override val default: String = options.first(),
    ) : Field

    data class Date(override val key: String, override val label: String, override val default: String = "") : Field

    data class Text(
        override val key: String,
        override val label: String,
        override val default: String = "",
        val examples: List<String> = emptyList(),
    ) : Field

    /** Rows of numbers. Cells are joined with tabs and rows with new lines. */
    data class Table(
        override val key: String,
        override val label: String,
        val rowName: String,
        val columns: List<String>,
        override val default: String,
    ) : Field {
        fun rows(text: String): List<List<String>> =
            text.split("\n").map { row -> row.split("\t").let { c -> List(columns.size) { c.getOrElse(it) { "" } } } }

        fun join(rows: List<List<String>>): String = rows.joinToString("\n") { it.joinToString("\t") }
    }
}

data class ToolResult(
    val title: String,
    val value: String,
    val rows: List<Pair<String, String>> = emptyList(),
    val note: String? = null,
    /** The number that goes to the tape; null when the answer isn't a single number. */
    val number: BigDecimal? = null,
)

class ToolContext(
    val today: LocalDate,
    val degrees: Boolean = true,
    val grouping: Grouping = Grouping.INDIAN,
    val currency: String = "₹",
) {
    fun show(x: BigDecimal, digits: Int = 10) = NumberFormatter.format(x, grouping, digits)
    fun money(x: BigDecimal): String {
        val text = NumberFormatter.fixed(x.abs(), 2, grouping)
        return (if (x.signum() < 0 && text != "0.00") "−" else "") + currency + text
    }
    fun percent(x: BigDecimal, places: Int = 2) =
        NumberFormatter.format(x.setScale(places, java.math.RoundingMode.HALF_UP), grouping) + "%"
}

class ToolInput(private val fields: List<Field>, private val values: Map<String, String>, val ctx: ToolContext) {
    private fun field(key: String) = fields.first { it.key == key }
    fun text(key: String): String = values[key] ?: field(key).default

    /** Boxes accept small calculations too, such as 1200+350. */
    private fun parse(text: String, label: String): BigDecimal {
        if (text.isBlank()) unfinished("Enter ${label.replaceFirstChar { it.lowercase() }}")
        return try {
            Calculator(ctx.degrees).evaluate(text)
        } catch (e: CalcError) {
            throw CalcError("$label: ${e.message}", e.incomplete)
        }
    }

    fun number(key: String, min: BigDecimal? = null, max: BigDecimal? = null): BigDecimal {
        val f = field(key)
        return check(parse(text(key), f.label), f.label, min, max)
    }

    fun optional(key: String): BigDecimal? = if (text(key).isBlank()) null else number(key, BigDecimal.ZERO)

    /** More than zero. */
    fun positive(key: String): BigDecimal =
        number(key).also { if (it.signum() <= 0) fail("${field(key).label} must be more than 0") }

    fun amount(key: String) = number(key, BigDecimal.ZERO)

    fun whole(key: String, min: Long = 0, max: Long = 1_000_000_000): Long {
        val n = number(key, BigDecimal(min), BigDecimal(max))
        if (!BigMath.isInteger(n)) fail("${field(key).label} must be a whole number")
        return n.toLong()
    }

    fun date(key: String): LocalDate {
        val t = text(key)
        if (t.isBlank()) unfinished("Choose ${field(key).label.replaceFirstChar { it.lowercase() }}")
        return Dates.parse(t, ctx.today) ?: fail("${field(key).label}: write the date like 14 Aug 2004")
    }

    /** Rows with every cell filled in; blank rows are skipped. */
    fun table(key: String, limits: List<BigDecimal?>): List<List<BigDecimal>> {
        val f = field(key) as Field.Table
        val rows = f.rows(text(key)).mapIndexedNotNull { i, cells ->
            if (cells.all { it.isBlank() }) return@mapIndexedNotNull null
            cells.mapIndexed { c, cell ->
                val label = "${f.rowName} ${i + 1} ${f.columns[c].lowercase()}"
                check(parse(cell, label), label, BigDecimal.ZERO, limits[c])
            }
        }
        if (rows.isEmpty()) unfinished("Fill in ${f.rowName.lowercase()} 1")
        return rows
    }

    private fun check(n: BigDecimal, label: String, min: BigDecimal?, max: BigDecimal?): BigDecimal {
        val low = min?.let { NumberFormatter.format(it, ctx.grouping) }
        val high = max?.let { NumberFormatter.format(it, ctx.grouping) }
        if (min != null && n < min) fail(if (max != null) "$label must be from $low to $high" else "$label can't be below $low")
        if (max != null && n > max) fail(if (min != null) "$label must be from $low to $high" else "$label can't be above $high")
        return n
    }
}

class Tool(
    val id: String,
    val section: Section,
    val title: String,
    val keywords: String = "",
    /** Some tools show different fields depending on an earlier choice. */
    val fields: (Map<String, String>) -> List<Field>,
    private val compute: ToolInput.() -> ToolResult,
) {
    sealed interface Outcome {
        data class Done(val result: ToolResult) : Outcome
        data class Waiting(val message: String) : Outcome
        data class Wrong(val message: String) : Outcome
    }

    fun run(values: Map<String, String>, ctx: ToolContext): Outcome = try {
        Outcome.Done(ToolInput(fields(values), values, ctx).compute())
    } catch (e: CalcError) {
        if (e.incomplete) Outcome.Waiting(e.message) else Outcome.Wrong(e.message)
    } catch (_: ArithmeticException) {
        Outcome.Wrong("These numbers are too large")
    } catch (_: java.time.DateTimeException) {
        Outcome.Wrong("That date is out of range")
    }

    fun matches(query: String): Boolean {
        val q = query.trim()
        return q.isNotEmpty() && (title.contains(q, true) || keywords.contains(q, true) || section.title.contains(q, true))
    }
}
