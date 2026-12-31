package com.iamsandeshk.calculator.tape

import com.iamsandeshk.calculator.engine.Answer
import com.iamsandeshk.calculator.engine.CalcError
import com.iamsandeshk.calculator.engine.Calculator
import com.iamsandeshk.calculator.engine.Natural
import com.iamsandeshk.calculator.engine.NumberFormatter
import kotlinx.serialization.Serializable
import java.math.BigDecimal
import java.time.LocalDate

@Serializable
data class TapeLine(val id: Int, val text: String, val label: String = "")

/** An ordered list of calculations. A line may use the result of any line above it, written L1, L2… */
@Serializable
data class Tape(val lines: List<TapeLine> = emptyList(), val nextId: Int = 1) {
    fun add(text: String, label: String = "") =
        Tape(lines + TapeLine(nextId, text, label), nextId + 1)

    fun edit(id: Int, text: String) = copy(lines = lines.map { if (it.id == id) it.copy(text = text) else it })
    fun label(id: Int, label: String) = copy(lines = lines.map { if (it.id == id) it.copy(label = label.trim()) else it })

    /** Ids are never reused, so a reference to a deleted line reports an error instead of changing meaning. */
    fun remove(id: Int) = copy(lines = lines.filter { it.id != id })
}

sealed interface LineResult {
    data class Ok(val answer: Answer) : LineResult
    data class Error(val message: String, val incomplete: Boolean = false) : LineResult
}

class TapeEngine(private val degrees: Boolean, private val today: LocalDate) {

    fun evaluate(tape: Tape): Map<Int, LineResult> {
        val done = LinkedHashMap<Int, LineResult>()
        val all = tape.lines.map { it.id }.toSet()
        for (line in tape.lines) done[line.id] = run(line.text, done, all)
        return done
    }

    /** Evaluates text being typed. When [editing] an earlier line only the lines above it are visible. */
    fun preview(text: String, tape: Tape, results: Map<Int, LineResult>, editing: Int? = null): LineResult {
        val above = if (editing == null) tape.lines else tape.lines.takeWhile { it.id != editing }
        val visible = above.associate { it.id to results.getValue(it.id) }
        return run(text, visible, tape.lines.map { it.id }.toSet())
    }

    private fun run(text: String, above: Map<Int, LineResult>, all: Set<Int>): LineResult = try {
        val last = (above.values.lastOrNull() as? LineResult.Ok)?.answer?.value
        val calc = Calculator(degrees, last) { id ->
            when (val r = above[id]) {
                is LineResult.Ok -> r.answer.value
                is LineResult.Error -> throw CalcError("Fix line L$id first")
                null -> throw CalcError(if (id in all) "L$id must be above this line" else "There is no line L$id")
            }
        }
        LineResult.Ok(Natural(calc, today).answer(text))
    } catch (e: CalcError) {
        LineResult.Error(e.message, e.incomplete)
    } catch (_: ArithmeticException) {
        LineResult.Error("The result is too large")
    }

    companion object {
        /** Replaces references by their values, for history and sharing. */
        fun resolve(text: String, results: Map<Int, LineResult>): String =
            Regex("L(\\d+)").replace(text) { m ->
                val value: BigDecimal? = m.groupValues[1].toIntOrNull()
                    ?.let { (results[it] as? LineResult.Ok)?.answer?.value }
                when {
                    value == null -> m.value
                    value.signum() < 0 -> "(${NumberFormatter.exact(value)})"
                    else -> NumberFormatter.exact(value)
                }
            }
    }
}
