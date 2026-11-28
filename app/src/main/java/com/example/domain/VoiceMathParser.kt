package com.example.domain

data class VoiceCalcResult(
    val interpretedFormula: String,
    val answerText: String,
    val numericAnswer: Double?,
    val detailNote: String,
    val isError: Boolean = false
)

object VoiceMathParser {

    fun parseAndEvaluate(spokenRaw: String): VoiceCalcResult {
        val original = spokenRaw.trim()
        if (original.isEmpty()) {
            return VoiceCalcResult("", "", null, "Say or type something like \"1200 ka 10% discount\"", isError = true)
        }

        val lower = normalizeSpokenText(original)

        // Pattern 1: "<amount> ka/par/on <pct>% discount/chhoot/off" or "<amount> minus <pct>%"
        val discountRegex = Regex(
            """(\d+(?:\.\d+)?)\s*(?:ka|ke|ki|par|on|minus|less|-)?\s*(\d+(?:\.\d+)?)\s*(?:%|percent|pratishat)\s*(?:discount|off|chhoot|less|kam)"""
        )
        discountRegex.find(lower)?.let { match ->
            val base = match.groupValues[1].toDoubleOrNull()
            val pct = match.groupValues[2].toDoubleOrNull()
            if (base != null && pct != null) {
                val res = FinanceCalculatorsEngine.calculateDiscount(base, pct)
                val finalFmt = ScientificCalculatorEngine.formatResult(res.finalPrice)
                val savedFmt = ScientificCalculatorEngine.formatResult(res.savedAmount)
                return VoiceCalcResult(
                    interpretedFormula = "${ScientificCalculatorEngine.formatResult(base)} − ${ScientificCalculatorEngine.formatResult(pct)}%",
                    answerText = finalFmt,
                    numericAnswer = res.finalPrice,
                    detailNote = "Discount saved: $savedFmt"
                )
            }
        }

        // Pattern 2: "<amount> me/plus <pct>% gst" or "<pct>% gst on <amount>"
        val gstAddRegex = Regex(
            """(\d+(?:\.\d+)?)\s*(?:me|mein|plus|\+|with|ka|par)?\s*(\d+(?:\.\d+)?)\s*(?:%|percent|pratishat)\s*(?:gst|tax|extra|jodo|add)"""
        )
        gstAddRegex.find(lower)?.let { match ->
            val base = match.groupValues[1].toDoubleOrNull()
            val pct = match.groupValues[2].toDoubleOrNull()
            if (base != null && pct != null) {
                val res = FinanceCalculatorsEngine.calculateGst(base, pct, addGst = true)
                val totalFmt = ScientificCalculatorEngine.formatResult(res.totalAmount)
                val gstFmt = ScientificCalculatorEngine.formatResult(res.gstAmount)
                return VoiceCalcResult(
                    interpretedFormula = "${ScientificCalculatorEngine.formatResult(base)} + ${ScientificCalculatorEngine.formatResult(pct)}% GST",
                    answerText = totalFmt,
                    numericAnswer = res.totalAmount,
                    detailNote = "GST added: $gstFmt"
                )
            }
        }

        // Pattern 3: "<amount> ka <pct>%" -> percentage of amount
        val pctOfRegex = Regex("""(\d+(?:\.\d+)?)\s*(?:ka|ke|ki|of)\s*(\d+(?:\.\d+)?)\s*(?:%|percent|pratishat)\b""")
        pctOfRegex.find(lower)?.let { match ->
            val base = match.groupValues[1].toDoubleOrNull()
            val pct = match.groupValues[2].toDoubleOrNull()
            if (base != null && pct != null) {
                val ans = (base * pct) / 100.0
                val fmt = ScientificCalculatorEngine.formatResult(ans)
                return VoiceCalcResult(
                    interpretedFormula = "${ScientificCalculatorEngine.formatResult(pct)}% of ${ScientificCalculatorEngine.formatResult(base)}",
                    answerText = fmt,
                    numericAnswer = ans,
                    detailNote = "Percentage calculation"
                )
            }
        }

        // Pattern 4: "<pct>% of <amount>"
        val pctOfReverseRegex = Regex("""(\d+(?:\.\d+)?)\s*(?:%|percent|pratishat)\s*(?:of|ka)\s*(\d+(?:\.\d+)?)""")
        pctOfReverseRegex.find(lower)?.let { match ->
            val pct = match.groupValues[1].toDoubleOrNull()
            val base = match.groupValues[2].toDoubleOrNull()
            if (base != null && pct != null) {
                val ans = (base * pct) / 100.0
                val fmt = ScientificCalculatorEngine.formatResult(ans)
                return VoiceCalcResult(
                    interpretedFormula = "${ScientificCalculatorEngine.formatResult(pct)}% of ${ScientificCalculatorEngine.formatResult(base)}",
                    answerText = fmt,
                    numericAnswer = ans,
                    detailNote = "Percentage calculation"
                )
            }
        }

        // General arithmetic expression from spoken words
        val expr = buildArithmeticExpression(lower)
        if (expr.isNotBlank()) {
            when (val res = ScientificCalculatorEngine.evaluate(expr, AngleMode.DEG)) {
                is EvalResult.Success -> {
                    return VoiceCalcResult(
                        interpretedFormula = expr,
                        answerText = res.formatted,
                        numericAnswer = res.value,
                        detailNote = "Evaluated expression"
                    )
                }
                is EvalResult.Error -> {
                    return VoiceCalcResult(
                        interpretedFormula = expr,
                        answerText = res.message,
                        numericAnswer = null,
                        detailNote = "Try phrasing like \"1200 ka 10% discount\" or \"450 + 280\"",
                        isError = true
                    )
                }
            }
        }

        return VoiceCalcResult(
            interpretedFormula = original,
            answerText = "Could not understand math expression",
            numericAnswer = null,
            detailNote = "Example: \"1200 ka 10% discount\", \"500 + 18% gst\", \"250 guna 4\"",
            isError = true
        )
    }

    private fun normalizeSpokenText(raw: String): String {
        return raw.lowercase()
            .replace(",", "")
            .replace("₹", "")
            .replace("rs.", "")
            .replace("rs", "")
            .replace("rupees", "")
            .replace("rupaye", "")
            .replace("percent", "%")
            .replace("pratishat", "%")
            .replace("percentage", "%")
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .trim()
    }

    private fun buildArithmeticExpression(normalized: String): String {
        var s = " $normalized "
        val replacements = listOf(
            " multiplied by " to "*",
            " divided by " to "/",
            " into " to "*",
            " guna " to "*",
            " times " to "*",
            " bhag " to "/",
            " divide " to "/",
            " plus " to "+",
            " jodo " to "+",
            " add " to "+",
            " aur " to "+",
            " minus " to "-",
            " ghatao " to "-",
            " less " to "-",
            " kam " to "-",
            " x " to "*",
            "%" to "%"
        )
        replacements.forEach { (k, v) ->
            s = s.replace(k, " $v ")
        }
        // Keep only math tokens
        val filtered = s.filter { it.isDigit() || it in setOf('.', '+', '-', '*', '/', '%', '(', ')') }
        return filtered
    }
}
