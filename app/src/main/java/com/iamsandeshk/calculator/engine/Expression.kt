package com.iamsandeshk.calculator.engine

import java.math.BigDecimal

internal sealed interface Token {
    val at: Int

    data class Num(val value: BigDecimal, override val at: Int) : Token
    data class Name(val text: String, override val at: Int) : Token
    data class Line(val id: Int, override val at: Int) : Token
    data class Sym(val c: Char, override val at: Int) : Token
}

internal object Lexer {
    private const val SUPERSCRIPTS = "⁰¹²³⁴⁵⁶⁷⁸⁹"
    val functions = setOf(
        "sin", "cos", "tan", "asin", "acos", "atan", "sinh", "cosh", "tanh",
        "asinh", "acosh", "atanh", "ln", "log", "sqrt",
    )
    val constants = setOf("pi", "e", "g", "ans")
    private val words = (functions + constants).sortedByDescending { it.length }

    fun read(source: String): List<Token> {
        val out = ArrayList<Token>()
        var i = 0
        while (i < source.length) {
            val c = source[i]
            when {
                c.isWhitespace() || c == ',' -> i++
                c.isDigit() || c == '.' -> i = number(source, i, out)
                c == 'L' && source.getOrNull(i + 1)?.isDigit() == true -> {
                    var j = i + 1
                    while (j < source.length && source[j].isDigit()) j++
                    val id = source.substring(i + 1, j).toIntOrNull() ?: fail("There is no line ${source.substring(i, j)}")
                    out += Token.Line(id, i)
                    i = j
                }
                c.isLetter() && c != 'π' -> {
                    var j = i
                    while (j < source.length && source[j].isLetter() && source[j] != 'π') j++
                    names(source.substring(i, j), i, out)
                    i = j
                }
                c == 'π' -> { out += Token.Name("pi", i); i++ }
                c == '√' -> { out += Token.Name("sqrt", i); i++ }
                c in SUPERSCRIPTS -> {
                    var j = i
                    val digits = StringBuilder()
                    while (j < source.length && source[j] in SUPERSCRIPTS) digits.append(SUPERSCRIPTS.indexOf(source[j++]))
                    out += Token.Sym('^', i)
                    out += Token.Num(BigDecimal(digits.toString()), i)
                    i = j
                }
                else -> {
                    val s = when (c) {
                        '+', '*', '/', '^', '%', '!', '(', ')' -> c
                        '-', '−', '–' -> '-'
                        '×', '·' -> '*'
                        '÷', ':' -> '/'
                        '[', '{' -> '('
                        ']', '}' -> ')'
                        else -> fail("“$c” can't be used in a calculation")
                    }
                    out += Token.Sym(s, i)
                    i++
                }
            }
        }
        return out
    }

    private fun number(s: String, start: Int, out: MutableList<Token>): Int {
        var i = start
        val digits = StringBuilder()
        var dots = 0
        while (i < s.length) {
            val c = s[i]
            if (c.isDigit()) digits.append(Character.digit(c, 10))
            else if (c == '.') { dots++; digits.append('.') }
            else if (c == ',' && s.getOrNull(i + 1)?.isDigit() == true) Unit
            else break
            i++
        }
        if (dots > 1) fail("A number can have only one decimal point")
        if (digits.toString() == ".") unfinished("Finish the number after the decimal point")
        // 1.5E10 and 1.5E−10 are scientific notation; a lower-case e is always the constant.
        if (s.getOrNull(i) == 'E') {
            var j = i + 1
            val negative = s.getOrNull(j) == '-' || s.getOrNull(j) == '−'
            if (negative || s.getOrNull(j) == '+') j++
            val from = j
            while (j < s.length && s[j].isDigit()) j++
            if (j > from) {
                val power = s.substring(from, j).toIntOrNull()?.takeIf { it <= BigMath.MAX_EXPONENT }
                    ?: fail("The number is too large")
                val base = BigDecimal(digits.toString())
                out += Token.Num(base.scaleByPowerOfTen(if (negative) -power else power), start)
                return j
            }
        }
        out += Token.Num(BigDecimal(digits.toString()), start)
        return i
    }

    /** Splits run-together names such as "pie" into π·e, preferring the longest known name. */
    private fun names(text: String, at: Int, out: MutableList<Token>) {
        val lower = text.lowercase()
        var i = 0
        while (i < lower.length) {
            val rest = lower.substring(i)
            val word = words.firstOrNull { rest.startsWith(it) }
            if (word == null) {
                if (rest == "x") { out += Token.Sym('*', at + i); return }
                fail("“$text” isn't a known function")
            }
            out += Token.Name(word, at + i)
            i += word.length
        }
    }
}

internal sealed interface Node {
    data class Num(val value: BigDecimal) : Node
    data class Const(val name: String) : Node
    data class Line(val id: Int) : Node
    data class Neg(val x: Node) : Node
    data class Percent(val x: Node) : Node
    data class Factorial(val x: Node) : Node
    data class Binary(val op: Char, val a: Node, val b: Node) : Node
    data class Call(val name: String, val x: Node) : Node
}

/**
 * Recursive descent parser.
 *
 *     sum     = product (("+" | "-") product)*
 *     product = unary (("*" | "/" | nothing) unary)*
 *     unary   = ("-" | "+") unary | power
 *     power   = postfix ("^" unary)?          right to left, so 2^3^2 = 512 and -2^2 = -4
 *     postfix = primary ("%" | "!")*
 */
internal class Parser(private val tokens: List<Token>) {
    private var i = 0
    private var depth = 0

    fun parse(): Node {
        if (tokens.isEmpty()) unfinished("Enter a calculation")
        val node = sum()
        if (i < tokens.size) {
            if (isSym(')')) fail("There is a closing bracket with no opening one")
            fail("Check the calculation near “${describe(tokens[i])}”")
        }
        return node
    }

    private fun isSym(c: Char) = (tokens.getOrNull(i) as? Token.Sym)?.c == c
    private fun take(c: Char): Boolean = isSym(c).also { if (it) i++ }

    private fun sum(): Node {
        if (++depth > 200) fail("There are too many brackets")
        var a = product()
        while (true) {
            a = when {
                take('+') -> Node.Binary('+', a, product())
                take('-') -> Node.Binary('-', a, product())
                else -> { depth--; return a }
            }
        }
    }

    private fun product(): Node {
        var a = unary()
        while (true) {
            a = when {
                take('*') -> Node.Binary('*', a, unary())
                take('/') -> Node.Binary('/', a, unary())
                startsValue() -> {
                    if (tokens[i] is Token.Num && tokens[i - 1] is Token.Num) fail("Add an operator between the numbers")
                    Node.Binary('*', a, unary())
                }
                else -> return a
            }
        }
    }

    private fun startsValue() = when (val t = tokens.getOrNull(i)) {
        is Token.Num, is Token.Name, is Token.Line -> true
        is Token.Sym -> t.c == '('
        null -> false
    }

    private fun unary(): Node {
        if (++depth > 200) fail("The calculation is too deeply nested")
        val r = when {
            take('-') -> Node.Neg(unary())
            take('+') -> unary()
            else -> power()
        }
        depth--
        return r
    }

    private fun power(): Node {
        val base = postfix()
        return if (take('^')) Node.Binary('^', base, unary()) else base
    }

    private fun postfix(): Node {
        var x = primary()
        while (true) {
            x = when {
                take('%') -> Node.Percent(x)
                take('!') -> Node.Factorial(x)
                else -> return x
            }
        }
    }

    private fun primary(): Node {
        val t = tokens.getOrNull(i++) ?: run {
            when (val last = tokens.last()) {
                is Token.Name -> unfinished("${last.text} needs a number")
                else -> unfinished("Add a number after “${describe(last)}”")
            }
        }
        return when (t) {
            is Token.Num -> Node.Num(t.value)
            is Token.Line -> Node.Line(t.id)
            is Token.Name -> when (t.text) {
                in Lexer.constants -> Node.Const(t.text)
                // Without brackets a function takes the value next to it: sin30+1 is sin(30)+1.
                else -> Node.Call(t.text, if (isSym('(')) primary() else unaryArgument(t.text))
            }
            is Token.Sym -> {
                if (t.c != '(') {
                    if (t.c == ')') fail("There is nothing before the closing bracket")
                    fail("A number is missing before “${describe(t)}”")
                }
                if (i >= tokens.size) unfinished("Add a number after the bracket")
                if (isSym(')')) fail("The brackets are empty")
                val x = sum()
                if (!take(')') && i < tokens.size) fail("Check the calculation near “${describe(tokens[i])}”")
                x // Missing closing brackets at the end are assumed.
            }
        }
    }

    private fun unaryArgument(name: String): Node {
        if (i >= tokens.size) unfinished("$name needs a number")
        return if (take('-')) Node.Neg(unaryArgument(name)) else power()
    }

    private fun describe(t: Token) = when (t) {
        is Token.Num -> NumberFormatter.format(t.value)
        is Token.Name -> when (t.text) { "pi" -> "π"; "sqrt" -> "√"; else -> t.text }
        is Token.Line -> "L${t.id}"
        is Token.Sym -> when (t.c) { '*' -> "×"; '/' -> "÷"; '-' -> "−"; else -> t.c.toString() }
    }
}

/** Evaluates expressions. [line] supplies tape values and [ans] the previous result. */
class Calculator(
    private val degrees: Boolean = true,
    private val ans: BigDecimal? = null,
    private val line: (Int) -> BigDecimal = { fail("There is no line L$it") },
) {
    fun evaluate(source: String): BigDecimal {
        if (source.length > MAX_LENGTH) fail("The calculation is too long")
        return BigMath.round(eval(Parser(Lexer.read(source)).parse()))
    }

    private fun eval(n: Node): BigDecimal = when (n) {
        is Node.Num -> n.value
        is Node.Const -> when (n.name) {
            "pi" -> BigMath.round(BigMath.PI)
            "e" -> BigMath.round(BigMath.E)
            "g" -> GRAVITY
            else -> ans ?: fail("There is no previous answer")
        }
        is Node.Line -> line(n.id)
        is Node.Neg -> eval(n.x).negate()
        is Node.Percent -> eval(n.x).movePointLeft(2)
        is Node.Factorial -> BigMath.factorial(eval(n.x))
        is Node.Binary -> binary(n)
        is Node.Call -> call(n.name, eval(n.x))
    }

    private fun binary(n: Node.Binary): BigDecimal {
        val a = eval(n.a)
        // "A + B%" and "A − B%" take the percentage of A. Everywhere else B% is simply B ÷ 100.
        if ((n.op == '+' || n.op == '-') && n.b is Node.Percent) {
            val part = a.multiply(eval(n.b.x)).movePointLeft(2)
            return BigMath.round(if (n.op == '+') a.add(part) else a.subtract(part))
        }
        val b = eval(n.b)
        return when (n.op) {
            '+' -> add(a, b)
            '-' -> add(a, b.negate())
            '*' -> BigMath.round(a.multiply(b))
            '/' -> BigMath.divide(a, b)
            else -> BigMath.pow(a, b)
        }
    }

    private fun add(a: BigDecimal, b: BigDecimal): BigDecimal {
        // Aligning wildly different sizes would build huge numbers for no visible effect.
        if (a.signum() != 0 && b.signum() != 0) {
            val gap = BigMath.exponentOf(a) - BigMath.exponentOf(b)
            if (gap > 80) return a
            if (gap < -80) return b
        }
        return BigMath.round(a.add(b))
    }

    private fun call(name: String, x: BigDecimal): BigDecimal = when (name) {
        "sin" -> BigMath.sin(x, degrees)
        "cos" -> BigMath.cos(x, degrees)
        "tan" -> BigMath.tan(x, degrees)
        "asin" -> BigMath.asin(x, degrees)
        "acos" -> BigMath.acos(x, degrees)
        "atan" -> BigMath.atan(x, degrees)
        "sinh" -> BigMath.sinh(x)
        "cosh" -> BigMath.cosh(x)
        "tanh" -> BigMath.tanh(x)
        "asinh" -> BigMath.asinh(x)
        "acosh" -> BigMath.acosh(x)
        "atanh" -> BigMath.atanh(x)
        "ln" -> BigMath.ln(x)
        "log" -> BigMath.log10(x)
        "sqrt" -> BigMath.sqrt(x)
        else -> fail("“$name” isn't a known function")
    }

    companion object {
        val GRAVITY = BigDecimal("9.80665")
        const val MAX_LENGTH = 1000

        /** Ids of the tape lines an expression mentions. */
        fun references(source: String): Set<Int> =
            Regex("L(\\d+)").findAll(source).mapNotNull { it.groupValues[1].toIntOrNull() }.toSet()
    }
}
