package com.example.domain

import kotlin.math.abs
import kotlin.math.sqrt

enum class UnitCategory(val label: String) {
    LENGTH("Length"),
    WEIGHT("Weight"),
    TEMPERATURE("Temp")
}

data class MeasureUnit(
    val id: String,
    val label: String,
    val symbol: String,
    val category: UnitCategory,
    val toBaseFactor: Double // Length -> meter, Weight -> gram
)

data class EquationSolution(
    val answerSummary: String,
    val steps: List<String>,
    val isError: Boolean = false
)

object StudentToolsEngine {

    val LENGTH_UNITS = listOf(
        MeasureUnit("mm", "Millimeter", "mm", UnitCategory.LENGTH, 0.001),
        MeasureUnit("cm", "Centimeter", "cm", UnitCategory.LENGTH, 0.01),
        MeasureUnit("m", "Meter", "m", UnitCategory.LENGTH, 1.0),
        MeasureUnit("km", "Kilometer", "km", UnitCategory.LENGTH, 1000.0),
        MeasureUnit("in", "Inch", "in", UnitCategory.LENGTH, 0.0254),
        MeasureUnit("ft", "Foot", "ft", UnitCategory.LENGTH, 0.3048),
        MeasureUnit("yd", "Yard", "yd", UnitCategory.LENGTH, 0.9144),
        MeasureUnit("mi", "Mile", "mi", UnitCategory.LENGTH, 1609.344)
    )

    val WEIGHT_UNITS = listOf(
        MeasureUnit("mg", "Milligram", "mg", UnitCategory.WEIGHT, 0.001),
        MeasureUnit("g", "Gram", "g", UnitCategory.WEIGHT, 1.0),
        MeasureUnit("kg", "Kilogram", "kg", UnitCategory.WEIGHT, 1000.0),
        MeasureUnit("qtl", "Quintal", "qtl", UnitCategory.WEIGHT, 100_000.0),
        MeasureUnit("ton", "Metric Ton", "t", UnitCategory.WEIGHT, 1_000_000.0),
        MeasureUnit("oz", "Ounce", "oz", UnitCategory.WEIGHT, 28.349523125),
        MeasureUnit("lb", "Pound", "lb", UnitCategory.WEIGHT, 453.59237)
    )

    val TEMP_UNITS = listOf(
        MeasureUnit("c", "Celsius", "°C", UnitCategory.TEMPERATURE, 1.0),
        MeasureUnit("f", "Fahrenheit", "°F", UnitCategory.TEMPERATURE, 1.0),
        MeasureUnit("k", "Kelvin", "K", UnitCategory.TEMPERATURE, 1.0)
    )

    fun unitsFor(category: UnitCategory): List<MeasureUnit> = when (category) {
        UnitCategory.LENGTH -> LENGTH_UNITS
        UnitCategory.WEIGHT -> WEIGHT_UNITS
        UnitCategory.TEMPERATURE -> TEMP_UNITS
    }

    fun convertUnit(value: Double, from: MeasureUnit, to: MeasureUnit): Double {
        if (from.category != to.category) return value
        if (from.id == to.id) return value
        return when (from.category) {
            UnitCategory.LENGTH, UnitCategory.WEIGHT -> {
                val base = value * from.toBaseFactor
                base / to.toBaseFactor
            }
            UnitCategory.TEMPERATURE -> {
                val celsius = when (from.id) {
                    "c" -> value
                    "f" -> (value - 32.0) * 5.0 / 9.0
                    "k" -> value - 273.15
                    else -> value
                }
                when (to.id) {
                    "c" -> celsius
                    "f" -> celsius * 9.0 / 5.0 + 32.0
                    "k" -> celsius + 273.15
                    else -> celsius
                }
            }
        }
    }

    fun percentOf(percent: Double, base: Double): Double = (percent / 100.0) * base

    fun whatPercent(part: Double, total: Double): Double? =
        if (total == 0.0) null else (part / total) * 100.0

    fun percentChange(fromValue: Double, toValue: Double): Double? =
        if (fromValue == 0.0) null else ((toValue - fromValue) / abs(fromValue)) * 100.0

    /**
     * Solves single-variable linear equations such as:
     *   2x + 5 = 15
     *   3(x - 2) = 12
     *   5x - 4 = 2x + 11
     */
    fun solveLinearEquation(raw: String): EquationSolution {
        val cleaned = raw.trim().replace(" ", "").replace("×", "*").replace("−", "-")
        if (cleaned.isEmpty()) {
            return EquationSolution("Enter an equation like 2x + 5 = 15", emptyList(), isError = true)
        }
        val sides = cleaned.split("=")
        if (sides.size != 2 || sides[0].isEmpty() || sides[1].isEmpty()) {
            return EquationSolution("Equation must have one '=' sign (e.g., 2x + 5 = 15)", emptyList(), isError = true)
        }

        val variable = cleaned.firstOrNull { it.isLetter() }?.lowercaseChar() ?: 'x'
        val leftExpr = sides[0].replace(variable.uppercaseChar(), variable)
        val rightExpr = sides[1].replace(variable.uppercaseChar(), variable)

        // Evaluate f(x) = LHS - RHS at x=0 and x=1 (since linear: f(x) = m*x + c)
        val f0 = evalLinearSide(leftExpr, variable, 0.0) - evalLinearSide(rightExpr, variable, 0.0)
        val f1 = evalLinearSide(leftExpr, variable, 1.0) - evalLinearSide(rightExpr, variable, 1.0)
        val f2 = evalLinearSide(leftExpr, variable, 2.0) - evalLinearSide(rightExpr, variable, 2.0)

        if (f0.isNaN() || f1.isNaN() || f2.isNaN()) {
            return EquationSolution("Could not parse equation. Use numbers, +, -, *, parentheses, and '$variable'.", emptyList(), isError = true)
        }

        val slope1 = f1 - f0
        val slope2 = f2 - f1
        if (abs(slope1 - slope2) > 1e-6) {
            return EquationSolution("Only 1st-degree linear equations are supported in quick solver. Use Quadratic mode for x².", emptyList(), isError = true)
        }

        val a = slope1
        val b = f0
        if (abs(a) < 1e-10) {
            return if (abs(b) < 1e-10) {
                EquationSolution("Infinite solutions (Identity)", listOf("$leftExpr = $rightExpr holds for all $variable"))
            } else {
                EquationSolution("No solution", listOf("Variable terms cancel out leaving ${fmt(b)} = 0"))
            }
        }

        val root = -b / a
        val rootFormatted = fmt(root)
        val steps = listOf(
            "Equation: ${sides[0]} = ${sides[1]}",
            "Collect terms to standard form: ${fmt(a)}$variable + (${fmt(b)}) = 0",
            "Isolate $variable: ${fmt(a)}$variable = ${fmt(-b)}",
            "Divide by ${fmt(a)}: $variable = ${fmt(-b)} / ${fmt(a)} = $rootFormatted"
        )
        return EquationSolution(
            answerSummary = "$variable = $rootFormatted",
            steps = steps
        )
    }

    fun solveQuadratic(a: Double, b: Double, c: Double): EquationSolution {
        if (abs(a) < 1e-12) {
            if (abs(b) < 1e-12) {
                return EquationSolution(
                    if (abs(c) < 1e-12) "Infinite solutions (0 = 0)" else "No solution (${fmt(c)} = 0)",
                    emptyList(),
                    isError = abs(c) >= 1e-12
                )
            }
            val x = -c / b
            return EquationSolution(
                "Linear root: x = ${fmt(x)}",
                listOf("Since a = 0: ${fmt(b)}x + (${fmt(c)}) = 0", "x = ${fmt(x)}")
            )
        }

        val disc = b * b - 4.0 * a * c
        val steps = mutableListOf(
            "Equation: ${fmt(a)}x² + (${fmt(b)})x + (${fmt(c)}) = 0",
            "Discriminant D = b² - 4ac = (${fmt(b)})² - 4(${fmt(a)})(${fmt(c)}) = ${fmt(disc)}"
        )

        return when {
            disc > 1e-10 -> {
                val sqrtD = sqrt(disc)
                val x1 = (-b + sqrtD) / (2.0 * a)
                val x2 = (-b - sqrtD) / (2.0 * a)
                steps.add("Two distinct real roots: x = (-b ± √D) / 2a")
                steps.add("x₁ = ${fmt(x1)},  x₂ = ${fmt(x2)}")
                EquationSolution("x₁ = ${fmt(x1)},  x₂ = ${fmt(x2)}", steps)
            }
            abs(disc) <= 1e-10 -> {
                val x = -b / (2.0 * a)
                steps.add("D = 0 → One repeated real root: x = -b / 2a = ${fmt(x)}")
                EquationSolution("x = ${fmt(x)} (repeated)", steps)
            }
            else -> {
                val real = -b / (2.0 * a)
                val imag = sqrt(-disc) / (2.0 * a)
                val rStr = fmt(real)
                val iStr = fmt(abs(imag))
                steps.add("D < 0 → Complex conjugate roots")
                steps.add("x₁ = $rStr + ${iStr}i,  x₂ = $rStr - ${iStr}i")
                EquationSolution("x = $rStr ± ${iStr}i", steps)
            }
        }
    }

    private fun evalLinearSide(expr: String, variable: Char, xVal: Double): Double {
        // Replace occurrences of variable with (xVal), inserting implicit '*' where needed
        val sb = StringBuilder()
        for (i in expr.indices) {
            val ch = expr[i]
            if (ch == variable) {
                if (i > 0) {
                    val prev = expr[i - 1]
                    if (prev.isDigit() || prev == ')' || prev == variable) {
                        sb.append('*')
                    }
                }
                sb.append('(').append(xVal).append(')')
                if (i + 1 < expr.length && expr[i + 1] == '(') {
                    sb.append('*')
                }
            } else {
                sb.append(ch)
            }
        }
        return when (val res = ScientificCalculatorEngine.evaluate(sb.toString(), AngleMode.DEG)) {
            is EvalResult.Success -> res.value
            is EvalResult.Error -> Double.NaN
        }
    }

    fun fmt(v: Double): String = ScientificCalculatorEngine.formatResult(v)
}
