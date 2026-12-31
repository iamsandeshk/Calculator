package com.iamsandeshk.calculator.widget

import com.iamsandeshk.calculator.engine.CalcError
import com.iamsandeshk.calculator.engine.Calculator
import com.iamsandeshk.calculator.engine.Grouping
import com.iamsandeshk.calculator.engine.NumberFormatter

/** What the widget shows. [finished] means "=" was just pressed, so a digit starts a new sum. */
data class WidgetState(val expression: String = "", val finished: Boolean = false, val lastAnswer: String = "") {

    fun press(key: String): WidgetState = when (key) {
        "C" -> WidgetState()
        "⌫" -> if (finished) WidgetState() else copy(expression = expression.dropLast(1))
        "=" -> evaluate().getOrNull()?.takeIf { !finished }?.let { copy(finished = true, lastAnswer = NumberFormatter.exact(it)) } ?: this
        in OPERATORS -> when {
            finished -> WidgetState((if (lastAnswer.startsWith("-")) "($lastAnswer)" else lastAnswer) + key)
            expression.isEmpty() -> if (key == "−") WidgetState(key) else this
            expression == "−" -> this
            expression.last().toString() in OPERATORS -> copy(expression = expression.dropLast(1) + key)
            else -> copy(expression = expression + key)
        }
        else -> if (finished) WidgetState(key) else if (expression.length < 60) copy(expression = expression + key) else this
    }

    private fun evaluate() = runCatching { Calculator().evaluate(expression) }

    fun answer(grouping: Grouping): String {
        if (expression.isEmpty()) return "0"
        val r = evaluate()
        val e = r.exceptionOrNull()
        return when {
            e == null -> NumberFormatter.format(r.getOrThrow(), grouping, 11)
            e is CalcError && !e.incomplete -> e.message
            // Part way through a sum, keep showing the value so far.
            else -> runCatching { Calculator().evaluate(expression.dropLast(1)) }.getOrNull()?.let { NumberFormatter.format(it, grouping, 11) } ?: "0"
        }
    }

    companion object { val OPERATORS = setOf("+", "−", "×", "÷") }
}
