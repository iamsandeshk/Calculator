package com.iamsandeshk.calculator

import com.iamsandeshk.calculator.engine.CalcError
import com.iamsandeshk.calculator.engine.Calculator
import com.iamsandeshk.calculator.engine.Natural
import com.iamsandeshk.calculator.engine.NumberFormatter
import com.iamsandeshk.calculator.engine.Units
import com.iamsandeshk.calculator.tape.LineResult
import com.iamsandeshk.calculator.tape.Tape
import com.iamsandeshk.calculator.tape.TapeEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class TapeAndNaturalTest {
    private val today = LocalDate.of(2026, 12, 31)
    private val engine = TapeEngine(true, today)

    private fun show(tape: Tape) = engine.evaluate(tape).values.map {
        when (it) {
            is LineResult.Ok -> NumberFormatter.format(it.answer.value)
            is LineResult.Error -> it.message
        }
    }

    private val sample = Tape().add("1240+360", "Groceries").add("18% GST on L1").add("split L2 by 4")

    @Test fun editingALineUpdatesDependents() {
        assertEquals(listOf("1,600", "1,888", "472"), show(sample))
        assertEquals(listOf("2,000", "2,360", "590"), show(sample.edit(1, "2000")))
    }

    @Test fun errorsFollowReferences() {
        assertEquals(listOf("Can't divide by zero", "Fix line L1 first", "Fix line L2 first"), show(sample.edit(1, "1÷0")))
        assertEquals(listOf("There is no line L1", "Fix line L2 first"), show(sample.remove(1)))
        assertEquals("L3 must be above this line", show(sample.edit(1, "L3+1"))[0])
        assertEquals("L1 must be above this line", show(sample.edit(1, "L1"))[0])
    }

    @Test fun idsAreNotReused() = assertEquals(4, sample.remove(3).add("1").lines.last().id)

    @Test fun ansIsThePreviousLine() = assertEquals(listOf("5", "10"), show(Tape().add("5").add("ans×2")))

    @Test fun previewSeesOnlyLinesAbove() {
        val r = engine.evaluate(sample)
        assertEquals("L2 must be above this line", (engine.preview("L2", sample, r, editing = 1) as LineResult.Error).message)
        assertEquals("1600+(-5)", TapeEngine.resolve("L1+L2", engine.evaluate(Tape().add("1600").add("-5"))))
    }

    private fun ask(s: String): String {
        val a = Natural(Calculator(true), today).answer(s)
        return NumberFormatter.format(a.value) + (a.note?.let { " | $it" } ?: "")
    }

    @Test fun phrases() {
        mapOf(
            "18% GST on 1200" to "1,416 | with GST of 216",
            "add 18% gst to 1200" to "1,416 | with GST of 216",
            "gst 18% on 1200" to "1,416 | with GST of 216",
            "1180 including 18% GST" to "1,000 | before GST of 180",
            "remove 18% GST from 1180" to "1,000 | before GST of 180",
            "split 2400 by 5" to "480 | each",
            "Split ₹2,400 between 5 people" to "480 | each",
            "split 1000 by 4 with 10% tip" to "275 | each, from 1,100 with tip",
            "20% off 1500" to "1,200 | you save 300",
            "what is 15% of 640?" to "96",
            "15 percent of 640" to "96",
            "30 as % of 120" to "25 | percent",
            "what percent of 120 is 30" to "25 | percent",
            "increase 500 by 12%" to "560",
            "decrease 500 by 12%" to "440",
            "10% tip on 500" to "550 | with tip of 50",
            "5 km in miles" to "3.1068559611867 | mi",
            "5km to m" to "5,000 | m",
            "100 F in C" to "37.777777777778 | °C",
            "-40 c to f" to "−40 | °F",
            "12 inches in cm" to "30.48 | cm",
            "2 hours in minutes" to "120 | min",
            "days until 14 Aug 2027" to "226 | days",
            "days since 30 Dec 2026" to "1 | day",
            "days between 1/1/2026 and 1/1/2027" to "365 | days",
            "age born 14 Aug 2004" to "22 | years, 4 months and 17 days",
            "2.5 lakh plus 40000" to "290,000",
            "3 crore" to "30,000,000",
            "5 plus 3 times 2" to "11",
            "12 squared" to "144",
            "square root of 81" to "9",
            "100 divided by 8" to "12.5",
            "sin(30)" to "0.5",
        ).forEach { (q, a) -> assertEquals(q, a, ask(q)) }
    }

    @Test fun unknownPhrasesAreRefused() {
        listOf("hello there", "5 km in kg", "days until someday", "split 100 by 0", "days until 31 Feb 2027", "age born 1 Jan 2030")
            .forEach { q -> assertThrows(q, CalcError::class.java) { ask(q) } }
    }

    @Test fun everyUnitConvertsThereAndBack() {
        for (g in Units.groups) for (a in g.units) for (b in g.units) {
            val back = Units.convert(Units.convert(BigDecimal(500), a, b), b, a)
            assertEquals("${a.name} to ${b.name}", "500", NumberFormatter.format(back))
        }
    }
}
