package com.iamsandeshk.calculator

import com.iamsandeshk.calculator.engine.BigMath
import com.iamsandeshk.calculator.engine.CalcError
import com.iamsandeshk.calculator.engine.Calculator
import com.iamsandeshk.calculator.engine.Grouping
import com.iamsandeshk.calculator.engine.NumberFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.math.BigDecimal
import kotlin.math.abs
import kotlin.random.Random

class CalculatorTest {
    private fun deg(s: String) = NumberFormatter.format(Calculator(true).evaluate(s), Grouping.NONE).replace('−', '-')
    private fun rad(s: String) = NumberFormatter.format(Calculator(false).evaluate(s), Grouping.NONE).replace('−', '-')
    private fun check(vararg cases: Pair<String, String>) = cases.forEach { (s, r) -> assertEquals(s, r, deg(s)) }
    private fun error(s: String, message: String, incomplete: Boolean = false, degrees: Boolean = true) {
        try {
            val r = Calculator(degrees).evaluate(s)
            fail("$s gave $r")
        } catch (e: CalcError) {
            assertEquals(s, message, e.message)
            assertEquals(s, incomplete, e.incomplete)
        }
    }

    @Test fun decimalArithmeticIsExact() {
        assertEquals(0, BigDecimal("0.3").compareTo(Calculator().evaluate("0.1+0.2")))
        check("1.1×3" to "3.3", "0.3−0.1" to "0.2", "1÷3×3" to "1", "2÷3" to "0.66666666666667",
            "99999999999999×1" to "99999999999999", "5." to "5", ".5" to "0.5", "1,234+1" to "1235")
    }

    @Test fun precedence() = check(
        "2+3×4" to "14", "(2+3)×4" to "20", "-2^2" to "-4", "(-2)^2" to "4", "2^3^2" to "512",
        "2^-1" to "0.5", "8÷4÷2" to "1", "6÷2(1+2)" to "9", "10-3-2" to "5", "2×-3" to "-6", "5--3" to "8",
        "3!^2" to "36", "2^3!" to "64", "-3!" to "-6",
    )

    @Test fun implicitMultiplication() = check(
        "2(3)" to "6", "(2)(3)" to "6", "(2)3" to "6", "2√(9)" to "6", "2sin(30)" to "1", "3!2" to "12",
    )

    @Test fun brackets() {
        check("(1+2" to "3", "((4" to "4", "√(16" to "4", "[2+{3}]" to "5")
        error("1+2)", "There is a closing bracket with no opening one")
        error("()", "The brackets are empty")
        error(")", "There is nothing before the closing bracket")
        error("(".repeat(500) + "1", "There are too many brackets")
        error("-".repeat(900) + "1", "The calculation is too deeply nested")
    }

    @Test fun percentage() = check(
        "200+10%" to "220", "200−10%" to "180", "200×10%" to "20", "200÷10%" to "2000", "10%" to "0.1",
        "100+10%+10%" to "121", "50+10%×2" to "50.2", "50+20+10%" to "77", "(50+50)−5%" to "95", "50%%" to "0.005",
    )

    @Test fun powersAndRoots() {
        check("2^10" to "1024", "9^0.5" to "3", "√(2)^2" to "2", "8^(1÷3)" to "2", "27^(2÷3)" to "9", "2^0.5" to "1.4142135623731",
            "(-8)^3" to "-512", "4^-0.5" to "0.5", "0^5" to "0", "5^0" to "1", "√(0)" to "0", "√(0.0001)" to "0.01",
            "√(1E-9000)" to "1E-4500", "√(144E40)" to "1.2E21", "2³" to "8")
        error("√(-1)", "Can't take the square root of a negative number")
        error("(-8)^0.5", "A negative number can't have a fractional power")
        error("0^0", "0^0 is undefined")
        error("0^-1", "Can't divide by zero")
        error("9^9^9", "The result is too large")
    }

    @Test fun factorial() {
        check("0!" to "1", "5!" to "120", "20!" to "2.4329020081766E18")
        error("2.5!", "Factorial needs a whole number, 0 or more")
        error("(-1)!", "Factorial needs a whole number, 0 or more")
        error("3001!", "Factorial works up to 3000")
    }

    @Test fun trigonometryInDegrees() {
        check("sin(30)" to "0.5", "sin(180)" to "0", "cos(60)" to "0.5", "cos(90)" to "0", "tan(45)" to "1", "tan(135)" to "-1",
            "sin(-30)" to "-0.5", "sin(750)" to "0.5", "tan(180)" to "0", "asin(0.5)" to "30", "acos(0.5)" to "60",
            "atan(1)" to "45", "acos(-1)" to "180", "asin(-1)" to "-90", "sin30+1" to "1.5", "acos(1)" to "0")
        error("tan(90)", "tan is undefined at 90°")
        error("tan(-270)", "tan is undefined at −270°")
        error("asin(2)", "asin needs a number from −1 to 1")
    }

    @Test fun trigonometryInRadians() {
        listOf("sin(π)" to "0", "sin(100π)" to "0", "cos(π)" to "-1", "sin(π÷2)" to "1", "cos(π÷2)" to "0",
            "tan(π÷4)" to "1", "sin(1)" to "0.8414709848079", "atan(1)×4÷π" to "1").forEach { (s, r) -> assertEquals(s, r, rad(s)) }
        error("tan(π÷2)", "tan is undefined at this angle", degrees = false)
        error("sin(1E50)", "The angle is too large", degrees = false)
    }

    @Test fun hyperbolicAndLogs() {
        check("sinh(0)" to "0", "cosh(0)" to "1", "tanh(500)" to "1", "asinh(sinh(2))" to "2", "acosh(cosh(3))" to "3",
            "atanh(tanh(0.5))" to "0.5", "ln(e)" to "1", "ln(e^5)" to "5", "log(1000)" to "3", "log(0.001)" to "-3",
            "log(2)" to "0.30102999566398", "ln(10)" to "2.302585092994", "acosh(1)" to "0")
        error("ln(0)", "Logarithms need a number above 0")
        error("log(-5)", "Logarithms need a number above 0")
        error("acosh(0.5)", "acosh needs a number of 1 or more")
        error("atanh(1)", "atanh needs a number between −1 and 1")
    }

    @Test fun constants() = check("π" to "3.1415926535898", "e" to "2.718281828459", "g" to "9.80665", "2π" to "6.2831853071796", "πe" to "8.5397342226736")

    /** Published reference digits. */
    @Test fun thirtyDigitAccuracy() {
        fun digits(s: String, expected: String) {
            val r = Calculator(false).evaluate(s)
            assertTrue("$s = $r", r.subtract(BigDecimal(expected)).abs() < BigDecimal("1E-30"))
        }
        digits("e", "2.71828182845904523536028747135266")
        digits("ln(2)", "0.693147180559945309417232121458176")
        digits("√(2)", "1.41421356237309504880168872420970")
        digits("4×atan(1)", "3.14159265358979323846264338327950")
        digits("sin(1)", "0.841470984807896506652502321630299")
    }

    /** An independent check against the platform's floating point library. */
    @Test fun agreesWithPlatformMaths() {
        val r = Random(7)
        repeat(300) {
            val x = r.nextDouble(-9.0, 9.0)
            val d = BigDecimal(x.toString())
            fun near(name: String, a: BigDecimal, b: Double) =
                assertTrue("$name($x) = $a, not $b", abs(a.toDouble() - b) <= 1e-9 * maxOf(1.0, abs(b)))
            near("sin", BigMath.sin(d, false), kotlin.math.sin(x))
            near("cos", BigMath.cos(d, false), kotlin.math.cos(x))
            near("sinDeg", BigMath.sin(d.movePointRight(2), true), kotlin.math.sin(Math.toRadians(x * 100)))
            if (abs(kotlin.math.cos(x)) > 0.01) near("tan", BigMath.tan(d, false), kotlin.math.tan(x))
            near("exp", BigMath.exp(d), kotlin.math.exp(x))
            near("sinh", BigMath.sinh(d), kotlin.math.sinh(x))
            near("cosh", BigMath.cosh(d), kotlin.math.cosh(x))
            near("tanh", BigMath.tanh(d), kotlin.math.tanh(x))
            near("atan", BigMath.atan(d, false), kotlin.math.atan(x))
            near("asinh", BigMath.asinh(d), kotlin.math.asinh(x))
            near("asin", BigMath.asin(d.movePointLeft(1), false), kotlin.math.asin(x / 10))
            near("acos", BigMath.acos(d.movePointLeft(1), false), kotlin.math.acos(x / 10))
            near("atanh", BigMath.atanh(d.movePointLeft(1)), kotlin.math.atanh(x / 10))
            near("ln", BigMath.ln(d.abs()), kotlin.math.ln(abs(x)))
            near("log", BigMath.log10(d.abs()), kotlin.math.log10(abs(x)))
            near("sqrt", BigMath.sqrt(d.abs()), kotlin.math.sqrt(abs(x)))
            near("pow", BigMath.pow(d.abs(), d.movePointLeft(1)), Math.pow(abs(x), x / 10))
        }
    }

    @Test fun invalidInputHasClearErrors() {
        error("", "Enter a calculation", true)
        error("5+", "Add a number after “+”", true)
        error("sin", "sin needs a number", true)
        error("sin(", "Add a number after the bracket", true)
        error("5÷0", "Can't divide by zero")
        error("1.2.3", "A number can have only one decimal point")
        error("2 3", "Add an operator between the numbers")
        error("5×÷2", "A number is missing before “÷”")
        error("foo(2)", "“foo” isn't a known function")
        error("5#2", "“#” can't be used in a calculation")
        error("ans+1", "There is no previous answer")
        error("L4", "There is no line L4")
        error("1".repeat(1001), "The calculation is too long")
        error("1E99999", "The number is too large")
    }

    @Test fun formatting() {
        val n = BigDecimal("12345678.5")
        assertEquals("1,23,45,678.5", NumberFormatter.format(n, Grouping.INDIAN))
        assertEquals("12,345,678.5", NumberFormatter.format(n, Grouping.WESTERN))
        assertEquals("−1,234", NumberFormatter.format(BigDecimal(-1234)))
        assertEquals("1E15", NumberFormatter.format(BigDecimal("1E15")))
        assertEquals("1.5E−10", NumberFormatter.format(BigDecimal("0.00000000015")))
        assertEquals("1,00,000.50", NumberFormatter.fixed(BigDecimal("100000.499"), 2, Grouping.INDIAN))
    }

    @Test fun randomTextNeverCrashes() {
        val parts = "0 1 9 . + − × ÷ ^ % ! ( ) √ π e g sin( ln( acosh( L1 E ans , ²".split(" ")
        val r = Random(1)
        repeat(20000) {
            val s = (0..r.nextInt(9)).joinToString("") { parts.random(r) }
            try {
                val v = Calculator().evaluate(s)
                assertEquals(s, 0, v.compareTo(Calculator().evaluate(NumberFormatter.exact(v))))
            } catch (_: CalcError) {
            }
        }
    }
}
