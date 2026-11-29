package com.example.domain

import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

enum class AngleMode {
    DEG, RAD
}

sealed interface EvalResult {
    data class Success(val value: Double, val formatted: String) : EvalResult
    data class Error(val message: String) : EvalResult
}

object ScientificCalculatorEngine {

    private sealed interface Token {
        data class Number(val value: Double) : Token
        data class Identifier(val name: String) : Token
        data class Operator(val symbol: Char) : Token
        data object LeftParen : Token
        data object RightParen : Token
        data object Factorial : Token
        data object Percent : Token
    }

    fun evaluate(
        expression: String,
        angleMode: AngleMode,
        lastAnswer: Double = 0.0
    ): EvalResult {
        val trimmed = expression.trim()
        if (trimmed.isEmpty()) return EvalResult.Error("Empty expression")

        return try {
            val rawTokens = tokenize(trimmed)
            val tokens = insertImplicitMultiplication(rawTokens)
            val parser = Parser(tokens, angleMode, lastAnswer)
            val value = parser.parseExpression()
            if (!parser.isAtEnd()) {
                return EvalResult.Error("Unexpected syntax")
            }
            if (value.isNaN() || value.isInfinite()) {
                return EvalResult.Error("Math domain error")
            }
            val cleaned = if (abs(value) < 1e-13) 0.0 else value
            EvalResult.Success(cleaned, formatResult(cleaned))
        } catch (e: ArithmeticException) {
            EvalResult.Error(e.message ?: "Math error")
        } catch (e: IllegalArgumentException) {
            EvalResult.Error(e.message ?: "Syntax error")
        }
    }

    fun formatResult(value: Double): String {
        if (value.isNaN()) return "Error"
        if (value.isInfinite()) return "Infinity"
        val normalized = if (abs(value) < 1e-13) 0.0 else value
        if (normalized == 0.0) return "0"

        val absVal = abs(normalized)
        if (absVal >= 1e12 || (absVal > 0.0 && absVal < 1e-8)) {
            val bd = BigDecimal(normalized, MathContext(10)).stripTrailingZeros()
            return bd.toString()
        }

        val bd = BigDecimal(normalized, MathContext(12)).stripTrailingZeros()
        val plain = bd.toPlainString()
        return if (plain.length > 16) {
            BigDecimal(normalized, MathContext(9)).stripTrailingZeros().toString()
        } else {
            plain
        }
    }

    private fun tokenize(input: String): List<Token> {
        val tokens = mutableListOf<Token>()
        var i = 0
        while (i < input.length) {
            val c = input[i]
            when {
                c.isWhitespace() -> i++
                c.isDigit() || c == '.' -> {
                    val start = i
                    var hasDot = c == '.'
                    i++
                    while (i < input.length) {
                        val ch = input[i]
                        if (ch.isDigit()) {
                            i++
                        } else if (ch == '.' && !hasDot) {
                            hasDot = true
                            i++
                        } else if ((ch == 'E' || ch == 'e') && i + 1 < input.length &&
                            (input[i + 1].isDigit() || input[i + 1] == '+' || input[i + 1] == '-')
                        ) {
                            // Scientific notation literal like 1.5E-4
                            val nextAfterE = input[i + 1]
                            if (nextAfterE == '+' || nextAfterE == '-') {
                                if (i + 2 < input.length && input[i + 2].isDigit()) {
                                    i += 2
                                    while (i < input.length && input[i].isDigit()) i++
                                } else {
                                    break
                                }
                            } else {
                                i++
                                while (i < input.length && input[i].isDigit()) i++
                            }
                            break
                        } else {
                            break
                        }
                    }
                    val numStr = input.substring(start, i)
                    val parsed = numStr.toDoubleOrNull()
                        ?: throw IllegalArgumentException("Invalid number: $numStr")
                    tokens.add(Token.Number(parsed))
                }
                c == 'π' -> {
                    tokens.add(Token.Identifier("pi"))
                    i++
                }
                c == '√' -> {
                    tokens.add(Token.Identifier("sqrt"))
                    i++
                }
                c == '∛' -> {
                    tokens.add(Token.Identifier("cbrt"))
                    i++
                }
                c.isLetter() -> {
                    val start = i
                    i++
                    while (i < input.length && (input[i].isLetter() || input[i].isDigit())) {
                        i++
                    }
                    tokens.add(Token.Identifier(input.substring(start, i)))
                }
                c == '+' || c == '−' || c == '-' -> {
                    val op = if (c == '−') '-' else c
                    tokens.add(Token.Operator(op))
                    i++
                }
                c == '×' || c == '*' -> {
                    tokens.add(Token.Operator('*'))
                    i++
                }
                c == '÷' || c == '/' -> {
                    tokens.add(Token.Operator('/'))
                    i++
                }
                c == '^' -> {
                    tokens.add(Token.Operator('^'))
                    i++
                }
                c == '(' -> {
                    tokens.add(Token.LeftParen)
                    i++
                }
                c == ')' -> {
                    tokens.add(Token.RightParen)
                    i++
                }
                c == '!' -> {
                    tokens.add(Token.Factorial)
                    i++
                }
                c == '%' -> {
                    tokens.add(Token.Percent)
                    i++
                }
                else -> throw IllegalArgumentException("Unexpected character: $c")
            }
        }
        return tokens
    }

    private fun insertImplicitMultiplication(raw: List<Token>): List<Token> {
        if (raw.isEmpty()) return raw
        val result = mutableListOf<Token>()
        for (idx in raw.indices) {
            val curr = raw[idx]
            if (idx > 0) {
                val prev = raw[idx - 1]
                val prevEndsOperand = prev is Token.Number ||
                    prev is Token.RightParen ||
                    prev is Token.Factorial ||
                    prev is Token.Percent ||
                    (prev is Token.Identifier && isConstantOrAns(prev.name))
                val currStartsOperand = curr is Token.Number ||
                    curr is Token.LeftParen ||
                    curr is Token.Identifier
                if (prevEndsOperand && currStartsOperand) {
                    result.add(Token.Operator('*'))
                }
            }
            result.add(curr)
        }
        return result
    }

    private fun isConstantOrAns(name: String): Boolean {
        return when (name.lowercase()) {
            "pi", "e", "ans" -> true
            else -> false
        }
    }

    private class Parser(
        private val tokens: List<Token>,
        private val angleMode: AngleMode,
        private val lastAnswer: Double
    ) {
        private data class TermValue(
            val value: Double,
            val isDirectPercent: Boolean = false
        )

        private var pos = 0

        fun isAtEnd(): Boolean = pos >= tokens.size

        private fun peek(): Token? = tokens.getOrNull(pos)

        private fun consume(): Token = tokens[pos++]

        fun parseExpression(): Double {
            var left = parseTermWithPercent().value
            while (true) {
                val op = (peek() as? Token.Operator)?.symbol
                if (op == '+' || op == '-') {
                    consume()
                    val term = parseTermWithPercent()
                    val right = if (term.isDirectPercent) {
                        left * term.value
                    } else {
                        term.value
                    }
                    left = if (op == '+') left + right else left - right
                } else {
                    break
                }
            }
            return left
        }

        private fun parseTermWithPercent(): TermValue {
            var current = parseUnaryWithPercent()
            while (true) {
                val op = (peek() as? Token.Operator)?.symbol
                if (op == '*' || op == '/') {
                    consume()
                    val right = parseUnaryWithPercent().value
                    val combined = if (op == '*') {
                        current.value * right
                    } else {
                        if (abs(right) == 0.0) throw ArithmeticException("Cannot divide by zero")
                        current.value / right
                    }
                    current = TermValue(combined, isDirectPercent = false)
                } else {
                    break
                }
            }
            return current
        }

        private fun parseUnaryWithPercent(): TermValue {
            val op = (peek() as? Token.Operator)?.symbol
            if (op == '+' || op == '-') {
                consume()
                val inner = parseUnaryWithPercent()
                return TermValue(
                    value = if (op == '-') -inner.value else inner.value,
                    isDirectPercent = inner.isDirectPercent
                )
            }
            return parsePowerWithPercent()
        }

        private fun parsePowerWithPercent(): TermValue {
            val base = parsePostfixWithPercent()
            val op = (peek() as? Token.Operator)?.symbol
            if (op == '^') {
                consume()
                val exponent = parseUnaryWithPercent().value
                val res = base.value.pow(exponent)
                if (res.isNaN() || res.isInfinite()) throw ArithmeticException("Math domain error")
                return TermValue(res, isDirectPercent = false)
            }
            return base
        }

        private fun parsePostfixWithPercent(): TermValue {
            var value = parsePrimary()
            var directPercent = false
            while (true) {
                when (peek()) {
                    is Token.Factorial -> {
                        consume()
                        value = factorial(value)
                        directPercent = false
                    }
                    is Token.Percent -> {
                        consume()
                        value /= 100.0
                        directPercent = true
                    }
                    else -> break
                }
            }
            return TermValue(value, directPercent)
        }

        private fun parsePrimary(): Double {
            return when (val token = peek()) {
                is Token.Number -> {
                    consume()
                    token.value
                }
                is Token.LeftParen -> {
                    consume()
                    val value = parseExpression()
                    if (peek() !is Token.RightParen) {
                        throw IllegalArgumentException("Missing closing parenthesis")
                    }
                    consume()
                    value
                }
                is Token.Identifier -> {
                    consume()
                    val name = token.name.lowercase()
                    when (name) {
                        "pi" -> PI
                        "e" -> Math.E
                        "ans" -> lastAnswer
                        else -> {
                            val arg = if (peek() is Token.LeftParen) {
                                consume()
                                val inside = parseExpression()
                                if (peek() !is Token.RightParen) {
                                    throw IllegalArgumentException("Missing closing parenthesis")
                                }
                                consume()
                                inside
                            } else {
                                parseUnaryWithPercent().value
                            }
                            applyFunction(name, arg)
                        }
                    }
                }
                else -> throw IllegalArgumentException("Incomplete expression")
            }
        }

        private fun applyFunction(name: String, arg: Double): Double {
            return when (name) {
                "sin" -> {
                    val rad = if (angleMode == AngleMode.DEG) Math.toRadians(arg) else arg
                    sin(rad)
                }
                "cos" -> {
                    val rad = if (angleMode == AngleMode.DEG) Math.toRadians(arg) else arg
                    cos(rad)
                }
                "tan" -> {
                    val rad = if (angleMode == AngleMode.DEG) Math.toRadians(arg) else arg
                    if (abs(cos(rad)) < 1e-15) throw ArithmeticException("Undefined tangent")
                    tan(rad)
                }
                "asin" -> {
                    if (arg < -1.0 || arg > 1.0) throw ArithmeticException("Domain [-1, 1] for asin")
                    val res = asin(arg)
                    if (angleMode == AngleMode.DEG) Math.toDegrees(res) else res
                }
                "acos" -> {
                    if (arg < -1.0 || arg > 1.0) throw ArithmeticException("Domain [-1, 1] for acos")
                    val res = acos(arg)
                    if (angleMode == AngleMode.DEG) Math.toDegrees(res) else res
                }
                "atan" -> {
                    val res = atan(arg)
                    if (angleMode == AngleMode.DEG) Math.toDegrees(res) else res
                }
                "ln" -> {
                    if (arg <= 0.0) throw ArithmeticException("ln requires positive input")
                    ln(arg)
                }
                "log", "log10" -> {
                    if (arg <= 0.0) throw ArithmeticException("log requires positive input")
                    log10(arg)
                }
                "sqrt" -> {
                    if (arg < 0.0) throw ArithmeticException("Square root of negative")
                    sqrt(arg)
                }
                "cbrt" -> cbrt(arg)
                "abs" -> abs(arg)
                "exp" -> exp(arg)
                else -> throw IllegalArgumentException("Unknown function: $name")
            }
        }

        private fun factorial(value: Double): Double {
            val rounded = value.roundToLong()
            if (value < 0.0 || abs(value - rounded) > 1e-9) {
                throw ArithmeticException("Factorial requires non-negative integer")
            }
            if (rounded > 170) throw ArithmeticException("Factorial overflow")
            var acc = 1.0
            for (i in 2..rounded.toInt()) {
                acc *= i
            }
            return acc
        }
    }
}
