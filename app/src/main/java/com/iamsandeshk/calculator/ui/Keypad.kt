package com.iamsandeshk.calculator.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.min

private val basicRows = listOf(
    listOf("(", ")", "%", "÷"), listOf("7", "8", "9", "×"), listOf("4", "5", "6", "−"), listOf("1", "2", "3", "+"), listOf("0", ".", "="),
)
private val scientificRows = listOf(
    listOf("sin", "cos", "tan", "^"), listOf("asin", "acos", "atan", "!"), listOf("sinh", "cosh", "tanh", "√"),
    listOf("asinh", "acosh", "atanh", "π"), listOf("ln", "log", "g", "e"),
)

private val spoken = mapOf(
    "(" to "open bracket", ")" to "close bracket", "%" to "percent", "÷" to "divide", "×" to "multiply", "−" to "minus", "+" to "plus",
    "." to "decimal point", "=" to "equals", "^" to "to the power of", "!" to "factorial", "√" to "square root", "π" to "pi",
    "sin" to "sine", "cos" to "cosine", "tan" to "tangent", "asin" to "inverse sine", "acos" to "inverse cosine", "atan" to "inverse tangent",
    "sinh" to "hyperbolic sine", "cosh" to "hyperbolic cosine", "tanh" to "hyperbolic tangent", "asinh" to "inverse hyperbolic sine",
    "acosh" to "inverse hyperbolic cosine", "atanh" to "inverse hyperbolic tangent", "ln" to "natural logarithm", "log" to "logarithm base 10",
    "g" to "standard gravity, 9.80665", "e" to "Euler's number",
)

/** Fits 4 by 5 keys into whatever space there is: round when it can be, wide pills when height is short. */
@Composable
fun Keypad(scientific: Boolean, onKey: (String) -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.semantics { isTraversalGroup = true }) {
        val cellW = maxWidth / 4
        val cellH = min(maxHeight / 5, cellW)
        val gap = min(cellW, cellH) * 0.13f
        val high = cellH - gap
        val wide = (cellW - gap).let { if (it < high * 1.25f) min(it, high) else it }
        val top = (maxHeight - cellH * 5) / 2
        (if (scientific) scientificRows else basicRows).forEachIndexed { r, row ->
            var column = 0
            for (label in row) {
                val span = if (label == "0") 2 else 1
                val x = cellW * column + (cellW - wide) / 2
                column += span
                Key(
                    spoken[label] ?: label,
                    { onKey(label) },
                    {
                        when {
                            label == "=" -> equalsKey
                            label in "÷×−+" -> operatorKey
                            scientific -> functionKey
                            else -> plainKey
                        }
                    },
                    Modifier.absoluteOffset(x, top + cellH * r + gap / 2).size(wide + cellW * (span - 1), high),
                ) {
                    val size = when {
                        label.length >= 5 -> min(high * 0.3f, wide * 0.235f)
                        label.length == 4 -> min(high * 0.33f, wide * 0.255f)
                        label.length > 1 -> high * 0.33f
                        else -> high * 0.42f
                    }
                    KeyText(
                        label, size,
                        { if (label == "=" || label in "÷×−+") operatorKey.text else if (scientific) functionKey.text else plainKey.text },
                        if (span == 2) Modifier.align(BiasAlignment(-1f, 0f)).padding(start = wide / 2 - size * 0.3f) else Modifier,
                    )
                }
            }
        }
    }
}
