package com.iamsandeshk.calculator

import com.iamsandeshk.calculator.tools.Field
import com.iamsandeshk.calculator.tools.Section
import com.iamsandeshk.calculator.tools.Tool
import com.iamsandeshk.calculator.tools.ToolContext
import com.iamsandeshk.calculator.tools.ToolResult
import com.iamsandeshk.calculator.tools.Tools
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ToolsTest {
    private val ctx = ToolContext(LocalDate.of(2026, 12, 31))
    private fun raw(id: String, vararg v: Pair<String, String>) = Tools.byId(id)!!.run(v.toMap(), ctx)
    private fun run(id: String, vararg v: Pair<String, String>): ToolResult =
        when (val o = raw(id, *v)) { is Tool.Outcome.Done -> o.result; else -> throw AssertionError("$id: $o") }
    private fun ToolResult.row(name: String) = rows.first { it.first == name }.second
    private fun wrong(message: String, id: String, vararg v: Pair<String, String>) =
        assertEquals(Tool.Outcome.Wrong(message), raw(id, *v))

    @Test fun thereAre26ToolsInFourSections() {
        assertEquals(26, Tools.all.size)
        assertEquals(26, Tools.all.map { it.id }.toSet().size)
        assertEquals(listOf(5, 9, 7, 5), Section.entries.map { s -> Tools.all.count { it.section == s } })
    }

    @Test fun study() {
        val c = run("cgpa", "rows" to "8.2\t20\n8.6\t22\n9\t20\n\t")
        assertEquals("8.60", c.value); assertEquals("81.7%", c.row("Percentage")); assertEquals("62", c.row("Total credits"))
        wrong("Semester 1 sgpa must be from 0 to 10", "cgpa", "rows" to "11\t20")
        assertEquals("7.75", run("sgpa", "rows" to "10\t4\n7\t4\n6\t4\n8\t4").value)
        assertEquals("76%", run("cgpa_percent", "cgpa" to "8").value)
        assertEquals("2 classes", run("attendance", "held" to "40", "attended" to "32").value)
        assertEquals("20 classes", run("attendance", "held" to "40", "attended" to "25").value)
        assertEquals("0 classes", run("attendance", "held" to "4", "attended" to "3").value)
        assertEquals("Out of reach", run("attendance", "held" to "4", "attended" to "3", "target" to "100").value)
        assertEquals("Not possible", run("attendance", "held" to "40", "attended" to "10", "left" to "10").row("To finish on target"))
        assertEquals("Attend 10 of 10", run("attendance", "held" to "30", "attended" to "20", "left" to "10").row("To finish on target"))
        wrong("Classes attended can't be more than classes held", "attendance", "held" to "4", "attended" to "5")
        assertEquals("40 of 100", run("marks", "got" to "20", "outOf" to "50").value)
        assertEquals("Out of reach", run("marks", "got" to "0", "outOf" to "100", "target" to "90").value)
        assertEquals("0 marks", run("marks", "got" to "50", "outOf" to "50", "final" to "50").value)
    }

    @Test fun attendancePromiseHolds() {
        for (held in 1..60) for (attended in 0..held) {
            val r = run("attendance", "held" to "$held", "attended" to "$attended")
            val n = r.value.substringBefore(' ').toInt()
            fun ok(a: Int, h: Int) = a * 100 >= 75 * h
            if (r.title == "You can miss") assertTrue(ok(attended, held + n) && !ok(attended, held + n + 1))
            else assertTrue(ok(attended + n, held + n) && !ok(attended + n - 1, held + n - 1))
        }
    }

    @Test fun money() {
        val e = run("emi", "loan" to "1000000", "rate" to "8.5", "term" to "20")
        assertEquals("₹8,678.23", e.value); assertEquals("240", e.row("Payments"))
        assertEquals("₹1,000.00", run("emi", "loan" to "12000", "rate" to "0", "term" to "12", "unit" to "Months").value)
        val g = run("gst", "amount" to "1200")
        assertEquals("₹1,416.00", g.value); assertEquals("₹108.00", g.row("CGST 9%"))
        assertEquals("₹1,000.00", run("gst", "amount" to "1180", "mode" to "Including GST").value)
        assertEquals("₹216.00", run("gst", "amount" to "1200", "place" to "Other state").row("IGST 18%"))
        val d = run("discount", "price" to "1500", "off" to "20", "extra" to "10")
        assertEquals("₹1,080.00", d.value); assertEquals("28%", d.row("Total discount"))
        assertEquals("₹11,61,695.38", run("sip", "monthly" to "5000", "rate" to "12", "years" to "10").value)
        assertEquals("₹1,000.00", run("interest", "principal" to "10000", "rate" to "5", "years" to "2").value)
        assertEquals("₹1,025.00", run("interest", "type" to "Compound", "principal" to "10000", "rate" to "5", "years" to "2").value)
        val p = run("profit", "cost" to "80", "sale" to "100")
        assertEquals("20%", p.row("Margin on selling price")); assertEquals("25%", p.row("Markup on cost"))
        assertEquals("Loss", run("profit", "cost" to "100", "sale" to "80").title)
        assertEquals("₹550.00", run("split", "bill" to "2000", "tip" to "10", "people" to "4").value)
        assertEquals("₹1,000.00", run("fuel", "distance" to "100", "mileage" to "20", "price" to "100", "trip" to "Round trip").value)
        assertEquals("8,350.00", run("currency", "amount" to "100", "rate" to "83.5").value)
    }

    @Test fun everyday() {
        val a = run("age", "birth" to "14 Aug 2004")
        assertEquals("22 years", a.value); assertEquals("22 years, 4 months and 17 days", a.row("Exact age"))
        assertEquals("8,174", a.row("Total days")); assertEquals("14 Aug 2027, in 226 days", a.row("Next birthday"))
        assertEquals("28 Feb 2027, in 59 days", run("age", "birth" to "29 Feb 2004").row("Next birthday"))
        assertEquals("29 Feb 2028, in 365 days", run("age", "birth" to "29 Feb 2004", "on" to "1 Mar 2027").row("Next birthday"))
        assertEquals("365 days", run("dates", "from" to "1 Jan 2026", "to" to "1 Jan 2027").value)
        assertEquals("30 Jan 2027", run("dates", "mode" to "Add days", "days" to "30").value)
        assertEquals("0.001 km", run("units").value)
        assertEquals("98.6 °F", run("units", "group" to "Temperature", "value" to "37").value)
        wrong("Temperatures can't go below absolute zero", "units", "group" to "Temperature", "value" to "-300")
        assertEquals("3 h 15 min 0 s", run("time", "rows" to "1\t45\t0\n1\t30\t0").value)
        assertEquals("−0 h 30 min 0 s", run("time", "mode" to "First minus the rest", "rows" to "1\t0\t0\n1\t30\t0").value)
        assertEquals("96", run("percentage", "a" to "15", "b" to "640").value)
        assertEquals("25%", run("percentage", "mode" to "Percent", "a" to "30", "b" to "120").value)
        assertEquals("20%", run("percentage", "mode" to "Change", "a" to "100", "b" to "80").value)
        val b = run("bmi", "weight" to "70", "height" to "175")
        assertEquals("22.9", b.value); assertEquals("Normal", b.row("WHO range"))
        assertEquals("1,416", run("natural", "question" to "18% GST on 1200").value)
    }

    @Test fun maths() {
        val f = run("fractions", "a" to "3", "b" to "4", "c" to "5", "d" to "6")
        assertEquals("19/12", f.value); assertEquals("1 7/12", f.row("Mixed number"))
        assertEquals("−1/2", run("fractions", "a" to "1", "b" to "2", "op" to "−", "c" to "1", "d" to "1").value)
        wrong("A denominator can't be 0", "fractions", "a" to "1", "b" to "0", "c" to "1", "d" to "1")
        val q = "ax² + bx + c = 0"
        assertEquals("x = 2 or 3", run("equations", "type" to q, "a" to "1", "b" to "-5", "c" to "6").value)
        assertEquals("x = −3 or 0", run("equations", "type" to q, "a" to "1", "b" to "3", "c" to "0").value)
        assertEquals("x = −2 or 2", run("equations", "type" to q, "a" to "1", "b" to "0", "c" to "-4").value)
        assertEquals("x = −1", run("equations", "type" to q, "a" to "1", "b" to "2", "c" to "1").value)
        assertEquals("x = −1 ± 2i", run("equations", "type" to q, "a" to "1", "b" to "2", "c" to "5").value)
        assertEquals("4", run("equations", "a" to "2", "b" to "1", "c" to "9").value)
        assertEquals("No solution", run("equations", "a" to "0", "b" to "1", "c" to "9").value)
        assertEquals("x = 2, y = 1", run("equations", "type" to "Two unknowns", "a" to "1", "b" to "1", "c" to "3", "d" to "1", "e" to "-1", "f" to "1").value)
        val s = run("statistics", "data" to "2, 4 4 4 5 5 7 9")
        assertEquals("5", s.value); assertEquals("4.5", s.row("Median")); assertEquals("4", s.row("Mode"))
        assertEquals("2", s.row("Standard deviation, population")); assertEquals("2.138089935", s.row("Standard deviation, sample"))
        assertEquals("7.5", run("ratio", "a" to "2", "b" to "3", "c" to "5").value)
        assertEquals("3 : 4", run("ratio", "mode" to "Simplest form", "a" to "1.5", "b" to "2").value)
        val h = run("bases", "value" to "255")
        assertEquals("11111111", h.value); assertEquals("FF", h.row("Hexadecimal"))
        assertEquals("−10", run("bases", "from" to "Hexadecimal", "value" to "-a").value)
        wrong("“12” isn't a whole binary number", "bases", "from" to "Binary", "value" to "12")
    }

    /** Whatever is typed, a tool answers or explains; it never throws. */
    @Test fun oddInputNeverCrashes() {
        val odd = listOf("", "0", "-1", "abc", "1E9999", "-1E9999", "1E-9999", "1÷0", "0.5", "99999999999999999999", "\t\n", "5\t5\t5", "31 Feb 2024", "999999999")
        for (tool in Tools.all) {
            val choices = tool.fields(emptyMap()).filterIsInstance<Field.Choice>().firstOrNull()
            for (option in choices?.options ?: listOf(null)) {
                val base = if (option != null) mapOf(choices!!.key to option) else emptyMap()
                val fields = tool.fields(base).filter { it !is Field.Choice }
                for (v in odd) {
                    tool.run(base + fields.associate { it.key to v }, ctx)
                    for (f in fields) tool.run(base + fields.associate { it.key to if (it == f) v else "5" }, ctx)
                }
            }
        }
    }

    @Test fun searchFindsByNameAndMeaning() {
        assertTrue(Tools.byId("emi")!!.matches("loan"))
        assertTrue(Tools.byId("units")!!.matches("Temp"))
        assertTrue(Tools.all.none { it.matches("zzz") || it.matches(" ") })
    }
}
