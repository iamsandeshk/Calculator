package com.iamsandeshk.calculator.engine

import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode

/**
 * Decimal functions computed from series with guard digits, then rounded to [RESULT] (34 digits).
 * Nothing passes through binary floating point except initial guesses that are never returned.
 */
object BigMath {
    val RESULT = MathContext(34, RoundingMode.HALF_EVEN)
    private val WORK = MathContext(60, RoundingMode.HALF_EVEN)
    private val EPS = BigDecimal.ONE.movePointLeft(62)
    private val TWO = BigDecimal(2)
    private val HALF = BigDecimal("0.5")
    private val D180 = BigDecimal(180)
    private val D360 = BigDecimal(360)
    private val D90 = BigDecimal(90)

    /** Results outside 10^±[MAX_EXPONENT] are reported as too large, or treated as zero. */
    const val MAX_EXPONENT = 9999
    const val MAX_FACTORIAL = 3000

    // Enough digits to reduce angles up to 10^40 without losing accuracy.
    private const val PI_TEXT =
        "3.14159265358979323846264338327950288419716939937510582097494459230781640628620899862803482534211706798214808651"
    val PI = BigDecimal(PI_TEXT)
    private val TWO_PI = PI.multiply(TWO)
    private val HALF_PI = PI.multiply(HALF)
    val E: BigDecimal = expSeries(BigDecimal.ONE)
    private val LN2 = lnNearOne(TWO)
    private val LN10 = lnNearOne(BigDecimal("1.25")).add(LN2.multiply(BigDecimal(3)))

    fun round(x: BigDecimal): BigDecimal {
        if (x.signum() == 0) return BigDecimal.ZERO
        val exponent = exponentOf(x)
        if (exponent > MAX_EXPONENT) fail("The result is too large")
        if (exponent < -MAX_EXPONENT) return BigDecimal.ZERO
        return x.round(RESULT)
    }

    fun exponentOf(x: BigDecimal): Long = x.precision().toLong() - x.scale() - 1

    fun divide(a: BigDecimal, b: BigDecimal): BigDecimal {
        if (b.signum() == 0) fail("Can't divide by zero")
        return round(a.divide(b, WORK))
    }

    fun isInteger(x: BigDecimal): Boolean =
        x.signum() == 0 || x.scale() <= 0 || x.stripTrailingZeros().scale() <= 0

    // ---- exponentials and logarithms ----

    private fun expSeries(x: BigDecimal): BigDecimal {
        var term = BigDecimal.ONE
        var sum = BigDecimal.ONE
        var n = 1
        while (true) {
            term = term.multiply(x, WORK).divide(BigDecimal(n++), WORK)
            if (term.abs() < EPS) return sum
            sum = sum.add(term, WORK)
        }
    }

    private fun expWork(x: BigDecimal): BigDecimal {
        if (x.signum() == 0) return BigDecimal.ONE
        if (x > BigDecimal(23100)) fail("The result is too large")
        if (x < BigDecimal(-23100)) return BigDecimal.ZERO
        val k = x.divide(LN10, 0, RoundingMode.HALF_EVEN)
        val r = x.subtract(k.multiply(LN10, MathContext(70)))
        // Halve the argument three times so the series converges quickly.
        var y = expSeries(r.divide(BigDecimal(8), WORK))
        repeat(3) { y = y.multiply(y, WORK) }
        return y.scaleByPowerOfTen(k.toInt())
    }

    fun exp(x: BigDecimal): BigDecimal = round(expWork(x))

    /** ln(x) = 2·atanh((x−1)/(x+1)), for x close to 1. */
    private fun lnNearOne(x: BigDecimal): BigDecimal {
        val z = x.subtract(BigDecimal.ONE).divide(x.add(BigDecimal.ONE), WORK)
        val z2 = z.multiply(z, WORK)
        var power = z
        var sum = z
        var n = 3
        while (true) {
            power = power.multiply(z2, WORK)
            val term = power.divide(BigDecimal(n), WORK)
            if (term.abs() < EPS.multiply(BigDecimal("0.001"))) return sum.multiply(TWO, WORK)
            sum = sum.add(term, WORK)
            n += 2
        }
    }

    private fun lnWork(x: BigDecimal): BigDecimal {
        if (x.signum() <= 0) fail("Logarithms need a number above 0")
        val near = x.subtract(BigDecimal.ONE).abs() < BigDecimal("0.1")
        if (near) return lnNearOne(x)
        val k = exponentOf(x).toInt()
        var m = x.scaleByPowerOfTen(-k) // 1 <= m < 10
        var twos = 0
        while (m > BigDecimal("1.42")) {
            m = m.divide(TWO, WORK)
            twos++
        }
        return LN10.multiply(BigDecimal(k)).add(LN2.multiply(BigDecimal(twos))).add(lnNearOne(m), WORK)
    }

    fun ln(x: BigDecimal): BigDecimal = round(lnWork(x))

    fun log10(x: BigDecimal): BigDecimal {
        if (x.signum() <= 0) fail("Logarithms need a number above 0")
        val stripped = x.stripTrailingZeros()
        if (stripped.unscaledValue() == BigInteger.ONE) return BigDecimal(-stripped.scale())
        return round(lnWork(x).divide(LN10, WORK))
    }

    // ---- powers and roots ----

    private fun sqrtWork(x: BigDecimal): BigDecimal {
        if (x.signum() < 0) fail("Can't take the square root of a negative number")
        if (x.signum() == 0) return BigDecimal.ZERO
        return rootOf(x)
    }

    fun sqrt(x: BigDecimal): BigDecimal = round(sqrtWork(x))

    /** Integer square root on scaled digits; BigDecimal.sqrt needs a newer Android than minSdk. */
    private fun rootOf(x: BigDecimal): BigDecimal {
        var shift = 2 * (WORK.precision + 2) - x.precision()
        if ((x.scale() + shift) % 2 != 0) shift++
        val n = if (shift >= 0) x.unscaledValue().multiply(BigInteger.TEN.pow(shift))
        else x.unscaledValue().divide(BigInteger.TEN.pow(-shift))
        return BigDecimal(isqrt(n), (x.scale() + shift) / 2).round(WORK)
    }

    private fun isqrt(n: BigInteger): BigInteger {
        if (n.signum() == 0) return n
        var r = BigInteger.ONE.shiftLeft((n.bitLength() + 1) / 2)
        while (true) {
            val next = r.add(n.divide(r)).shiftRight(1)
            if (next >= r) return r
            r = next
        }
    }

    private fun intPower(base: BigDecimal, n: Int): BigDecimal {
        var result = BigDecimal.ONE
        var b = base
        var e = n
        while (e > 0) {
            if (e and 1 == 1) result = result.multiply(b, WORK)
            e = e shr 1
            if (e > 0) b = b.multiply(b, WORK)
        }
        return result
    }

    fun pow(base: BigDecimal, exponent: BigDecimal): BigDecimal {
        if (exponent.signum() == 0) {
            if (base.signum() == 0) fail("0^0 is undefined")
            return BigDecimal.ONE
        }
        if (base.signum() == 0) {
            if (exponent.signum() < 0) fail("Can't divide by zero")
            return BigDecimal.ZERO
        }
        if (base.compareTo(BigDecimal.ONE) == 0) return BigDecimal.ONE
        val whole = isInteger(exponent)
        val limit = BigDecimal(100_000)
        if (whole && exponent.abs() <= limit) {
            val estimate = log10Estimate(base.abs()) * exponent.toDouble()
            if (estimate > MAX_EXPONENT + 1) fail("The result is too large")
            if (estimate < -MAX_EXPONENT - 1) return BigDecimal.ZERO
            val p = intPower(base, exponent.abs().toInt())
            return if (exponent.signum() > 0) round(p) else divide(BigDecimal.ONE, p)
        }
        var negative = false
        if (base.signum() < 0) {
            if (!whole) fail("A negative number can't have a fractional power")
            negative = exponent.toBigInteger().testBit(0)
        }
        if (exponent.compareTo(HALF) == 0) return sqrt(base)
        val r = round(expWork(exponent.multiply(lnWork(base.abs()), WORK)))
        // e^(b ln a) can miss an exact answer by the last digit, such as 8^(1/3); snap that away.
        return snap(if (negative) r.negate() else r)
    }

    private fun log10Estimate(x: BigDecimal): Double {
        val e = exponentOf(x)
        return e + kotlin.math.log10(x.scaleByPowerOfTen(-e.toInt()).toDouble())
    }

    private fun snap(x: BigDecimal): BigDecimal {
        val short = x.round(MathContext(30)).stripTrailingZeros()
        return if (short.precision() <= 20) short else x
    }

    fun factorial(x: BigDecimal): BigDecimal {
        if (x.signum() < 0 || !isInteger(x)) fail("Factorial needs a whole number, 0 or more")
        if (x > BigDecimal(MAX_FACTORIAL)) fail("Factorial works up to $MAX_FACTORIAL")
        var r = BigInteger.ONE
        for (i in 2..x.toInt()) r = r.multiply(BigInteger.valueOf(i.toLong()))
        return round(BigDecimal(r))
    }

    // ---- trigonometry ----

    private fun sinSeries(x: BigDecimal): BigDecimal {
        val x2 = x.multiply(x, WORK).negate()
        var term = x
        var sum = x
        var n = 2
        while (term.abs() >= EPS) {
            term = term.multiply(x2, WORK).divide(BigDecimal(n * (n + 1)), WORK)
            sum = sum.add(term, WORK)
            n += 2
        }
        return sum
    }

    private fun cosSeries(x: BigDecimal): BigDecimal = sinSeries(HALF_PI.subtract(x.abs()))

    private fun checkAngle(x: BigDecimal) {
        if (x.signum() != 0 && exponentOf(x) > 40) fail("The angle is too large")
    }

    private fun reduce(x: BigDecimal): BigDecimal {
        checkAngle(x)
        val turns = x.divide(TWO_PI, 0, RoundingMode.HALF_EVEN)
        return x.subtract(turns.multiply(TWO_PI))
    }

    /** π has been rounded to 34 digits, so what is left of sin(100π) is noise in proportion to [x]. */
    private fun clean(residue: BigDecimal, x: BigDecimal): BigDecimal =
        if (residue.abs() < x.abs().max(BigDecimal.ONE).multiply(BigDecimal("2E-33"))) BigDecimal.ZERO else residue

    fun sin(x: BigDecimal, degrees: Boolean): BigDecimal {
        if (!degrees) {
            if (x.signum() != 0 && exponentOf(x) < -20) return round(x)
            return round(clean(sinSeries(reduce(x)), x))
        }
        checkAngle(x)
        var d = x.remainder(D360)
        if (d.signum() < 0) d = d.add(D360)
        val negative = d >= D180
        if (negative) d = d.subtract(D180)
        if (d > D90) d = D180.subtract(d)
        val r = when {
            d.signum() == 0 -> BigDecimal.ZERO
            d.compareTo(BigDecimal(30)) == 0 -> HALF
            d.compareTo(D90) == 0 -> BigDecimal.ONE
            else -> round(sinSeries(toRadians(d)))
        }
        return if (negative) r.negate() else r
    }

    fun cos(x: BigDecimal, degrees: Boolean): BigDecimal =
        if (degrees) sin(x.add(D90), true) else round(clean(cosSeries(reduce(x)), x))

    fun tan(x: BigDecimal, degrees: Boolean): BigDecimal {
        if (degrees) {
            if (cos(x, true).signum() == 0) fail("tan is undefined at ${NumberFormatter.format(x)}°")
            if (x.remainder(BigDecimal(45)).signum() == 0) {
                return divide(sin(x, true), cos(x, true)).let { snapUnit(it) }
            }
            val r = toRadians(x.remainder(D360))
            return round(sinSeries(r).divide(cosSeries(r), WORK))
        }
        val r = reduce(x)
        val c = clean(cosSeries(r), x)
        if (c.signum() == 0) fail("tan is undefined at this angle")
        return round(clean(sinSeries(r), x).divide(c, WORK))
    }

    private fun snapUnit(x: BigDecimal) = x.setScale(0, RoundingMode.HALF_EVEN)

    private fun toRadians(d: BigDecimal) = d.multiply(PI).divide(D180, WORK)

    private fun fromRadians(r: BigDecimal, degrees: Boolean): BigDecimal =
        if (degrees) snap(round(r.multiply(D180).divide(PI, WORK))) else round(r)

    private fun atanWork(x: BigDecimal): BigDecimal {
        if (x.signum() < 0) return atanWork(x.negate()).negate()
        if (x > BigDecimal.ONE) return HALF_PI.subtract(atanWork(BigDecimal.ONE.divide(x, WORK)), WORK)
        // atan(x) = 2·atan(x / (1 + sqrt(1 + x²))), applied until the series is fast.
        var y = x
        var doubles = 0
        while (y > BigDecimal("0.1")) {
            y = y.divide(BigDecimal.ONE.add(sqrtWork(BigDecimal.ONE.add(y.multiply(y, WORK)))), WORK)
            doubles++
        }
        val y2 = y.multiply(y, WORK).negate()
        var power = y
        var sum = y
        var n = 3
        while (power.abs() >= EPS) {
            power = power.multiply(y2, WORK)
            sum = sum.add(power.divide(BigDecimal(n), WORK), WORK)
            n += 2
        }
        return sum.multiply(BigDecimal.ONE.shiftLeft(doubles), WORK)
    }

    private fun BigDecimal.shiftLeft(n: Int) = multiply(BigDecimal(BigInteger.ONE.shiftLeft(n)))

    fun atan(x: BigDecimal, degrees: Boolean) = fromRadians(atanWork(x), degrees)

    private fun asinWork(x: BigDecimal, name: String): BigDecimal {
        val c = x.abs().compareTo(BigDecimal.ONE)
        if (c > 0) fail("$name needs a number from −1 to 1")
        if (c == 0) return if (x.signum() > 0) HALF_PI else HALF_PI.negate()
        val root = sqrtWork(BigDecimal.ONE.subtract(x).multiply(BigDecimal.ONE.add(x)))
        return atanWork(x.divide(root, WORK))
    }

    fun asin(x: BigDecimal, degrees: Boolean) = fromRadians(asinWork(x, "asin"), degrees)
    fun acos(x: BigDecimal, degrees: Boolean) =
        fromRadians(clean(HALF_PI.subtract(asinWork(x, "acos"), WORK), BigDecimal.ONE), degrees)

    // ---- hyperbolic ----

    fun sinh(x: BigDecimal): BigDecimal {
        if (x.abs() < BigDecimal("0.5")) {
            // Direct series: subtracting two exponentials would lose digits near zero.
            val x2 = x.multiply(x, WORK)
            var term = x
            var sum = x
            var n = 2
            while (term.signum() != 0 && term.abs() >= EPS.multiply(x.abs(), WORK)) {
                term = term.multiply(x2, WORK).divide(BigDecimal(n * (n + 1)), WORK)
                sum = sum.add(term, WORK)
                n += 2
            }
            return round(sum)
        }
        return round(expWork(x).subtract(expWork(x.negate())).divide(TWO, WORK))
    }

    fun cosh(x: BigDecimal): BigDecimal = round(expWork(x).add(expWork(x.negate())).divide(TWO, WORK))

    fun tanh(x: BigDecimal): BigDecimal =
        if (x.abs() > BigDecimal(100)) BigDecimal(x.signum()) else divide(sinh(x), cosh(x))

    fun asinh(x: BigDecimal): BigDecimal {
        if (x.signum() < 0) return asinh(x.negate()).negate()
        if (x.signum() != 0 && exponentOf(x) < -15) return round(x)
        return round(lnWork(x.add(sqrtWork(x.multiply(x).add(BigDecimal.ONE)))))
    }

    fun acosh(x: BigDecimal): BigDecimal {
        if (x < BigDecimal.ONE) fail("acosh needs a number of 1 or more")
        return round(lnWork(x.add(sqrtWork(x.multiply(x).subtract(BigDecimal.ONE)))))
    }

    fun atanh(x: BigDecimal): BigDecimal {
        if (x.abs() >= BigDecimal.ONE) fail("atanh needs a number between −1 and 1")
        if (x.signum() != 0 && exponentOf(x) < -15) return round(x)
        return round(
            lnWork(BigDecimal.ONE.add(x).divide(BigDecimal.ONE.subtract(x), WORK)).divide(TWO, WORK),
        )
    }
}
