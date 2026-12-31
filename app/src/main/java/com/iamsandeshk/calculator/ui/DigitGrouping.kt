package com.iamsandeshk.calculator.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.iamsandeshk.calculator.CalculatorViewModel
import com.iamsandeshk.calculator.engine.Grouping
import com.iamsandeshk.calculator.engine.NumberFormatter

/** Text with separators added, and where each cursor position moves to. */
class Grouped(val text: String, val shown: IntArray, val original: IntArray)

private val number = Regex("(?<![\\dL.,])\\d{4,}")
private val word = Regex("[A-Za-z]+")

/** Adds separators to long numbers in a calculation. Sentences are left alone, as they may hold dates. */
fun groupDigits(text: String, grouping: Grouping): Grouped {
    val sentence = word.findAll(text).any { it.value !in CalculatorViewModel.functions && it.value !in setOf("L", "e", "g", "E", "ans") }
    val out = StringBuilder()
    val shown = IntArray(text.length + 1)
    val original = ArrayList<Int>()
    val starts = if (sentence) emptyMap() else number.findAll(text).associateBy { it.range.first }
    var i = 0
    fun add(c: Char, from: Int) { out.append(c); original += from }
    while (i < text.length) {
        val run = starts[i]?.value
        if (run == null) {
            shown[i] = out.length
            add(text[i], i++)
        } else for (c in NumberFormatter.group(run, grouping)) {
            if (c == ',') add(c, i) else { shown[i] = out.length; add(c, i++) }
        }
    }
    shown[text.length] = out.length
    original += text.length
    return Grouped(out.toString(), shown, original.toIntArray())
}

class DigitGrouping(private val grouping: Grouping) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val g = groupDigits(text.text, grouping)
        return TransformedText(AnnotatedString(g.text), object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = g.shown[offset]
            override fun transformedToOriginal(offset: Int) = g.original[offset]
        })
    }
}
